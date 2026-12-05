/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.car.carlauncher.homescreen.flexiblecontrolbar

import android.app.ActivityOptions
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.car.carlauncher.R
import com.android.car.carlauncher.telecom.CallStateManager
import com.android.car.telephony.common.TelecomUtils
import java.util.Locale
import java.util.concurrent.CompletableFuture
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class DialerUiState(
    val name: String,
    val status: String,
    val avatar: Bitmap?,
    val call: Call?,
    val isSelfManaged: Boolean,
    val appIcon: Drawable? = null,
    val isMuteSupported: Boolean = true
)

/**
 * ViewModel for the Dialer Control Bar.
 * Exposes live data streams related to ongoing calls by wrapping CallStateManager.
 */
class DialerViewModel(
    application: Application,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    val primaryCallLiveData: LiveData<Call?>
        get() = CallStateManager.primaryCallLiveData

    val callAudioStateLiveData: LiveData<CallAudioState?>
        get() = CallStateManager.callAudioStateLiveData

    val isMutedLiveData: LiveData<Boolean>
        get() = CallStateManager.isMutedLiveData

    val isMuteSupportedLiveData: LiveData<Boolean>
        get() = CallStateManager.isMuteSupportedLiveData

    private var resolveJob: Job? = null

    val dialerUiStateLiveData = MediatorLiveData<DialerUiState>().apply {
        addSource(primaryCallLiveData) { call ->
            updateUiState(
                call,
                CallStateManager.callIconUriLiveData.value,
                CallStateManager.isMuteSupportedLiveData.value ?: true
            )
        }
        addSource(CallStateManager.callIconUriLiveData) { uri ->
            updateUiState(
                primaryCallLiveData.value,
                uri,
                CallStateManager.isMuteSupportedLiveData.value ?: true
            )
        }
        addSource(CallStateManager.isMuteSupportedLiveData) { isMuteSupported ->
            updateUiState(
                primaryCallLiveData.value,
                CallStateManager.callIconUriLiveData.value,
                isMuteSupported ?: true
            )
        }
    }

    private fun updateUiState(call: Call?, iconUri: Uri?, isMuteSupported: Boolean) {
        call?.let { nonNullCall ->
            resolveContactDetailsAsync(nonNullCall, iconUri, isMuteSupported)
        } ?: run {
            resolveJob?.cancel()
            dialerUiStateLiveData.value = DialerUiState("", "", null, null, false, null, true)
        }
    }

    /**
     * Internal data holder for resolved caller metadata.
     */
    private data class ResolvedContactDetails(
        val displayName: String,
        val avatar: Bitmap?,
        val appIcon: Drawable?
    )

    /**
     * Resolves caller metadata asynchronously for the given call.
     */
    private fun resolveContactDetailsAsync(
        call: Call,
        iconUri: Uri?,
        isMuteSupported: Boolean
    ) {
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            val context = getApplication<Application>()
            val resolved = withContext(backgroundDispatcher) {
                resolveCallMetadata(context, call, iconUri)
            }

            // Verify that the call is still the current primary call before applying UI state.
            if (call == primaryCallLiveData.value) {
                val statusStr = TelecomUtils.callStateToUiString(
                    context,
                    call.details?.state ?: Call.STATE_NEW
                )
                dialerUiStateLiveData.postValue(
                    DialerUiState(
                        name = resolved.displayName,
                        status = statusStr,
                        avatar = resolved.avatar,
                        call = call,
                        isSelfManaged = call.details?.hasProperty(
                            Call.Details.PROPERTY_SELF_MANAGED
                        ) ?: false,
                        appIcon = resolved.appIcon,
                        isMuteSupported = isMuteSupported
                    )
                )
            }
        }
    }

    /**
     * Routes call metadata resolution to either the VoIP path or the standard call path.
     */
    private suspend fun resolveCallMetadata(
        context: Context,
        call: Call,
        iconUri: Uri?
    ): ResolvedContactDetails {
        val isSelfManaged = call.details?.hasProperty(
            Call.Details.PROPERTY_SELF_MANAGED
        ) == true
        val appIcon = getCallingAppIcon(context, call)

        return if (isSelfManaged) {
            resolveVoipCallDetails(context, call, iconUri, appIcon)
        } else {
            resolveStandardCallDetails(context, call, appIcon)
        }
    }

    /**
     * Resolves metadata for VoIP (self-managed) calls using Core-Telecom extensions.
     */
    private fun resolveVoipCallDetails(
        context: Context,
        call: Call,
        iconUri: Uri?,
        appIcon: Drawable?
    ): ResolvedContactDetails {
        val callerName = call.details?.callerDisplayName
        val contactName = call.details?.contactDisplayName
        val number = call.details?.handle?.schemeSpecificPart

        val initialName = callerName.takeIf { !it.isNullOrEmpty() }
            ?: contactName.takeIf { !it.isNullOrEmpty() }
            ?: number

        val displayName = if (initialName.isNullOrEmpty()) {
            context.getString(R.string.unknown)
        } else {
            initialName
        }

        val callingPackage = call.details?.accountHandle?.componentName?.packageName
        val avatar = decodeVoipAvatarBitmap(context, iconUri, callingPackage)
        return ResolvedContactDetails(displayName, avatar, appIcon)
    }

    /**
     * Resolves metadata for standard Bluetooth (HFP) or cellular calls.
     */
    private suspend fun resolveStandardCallDetails(
        context: Context,
        call: Call,
        appIcon: Drawable?
    ): ResolvedContactDetails {
        val number = call.details?.handle?.schemeSpecificPart
        if (number.isNullOrEmpty()) {
            return ResolvedContactDetails(context.getString(R.string.unknown), null, appIcon)
        }

        val info = try {
            TelecomUtils.getPhoneNumberInfo(context, number).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get phone number info from TelecomUtils", e)
            null
        }

        val displayName = resolveStandardDisplayName(context, call, number, info)
        val avatar = decodeContactsAvatarBitmap(context, info?.avatarUri)
        return ResolvedContactDetails(displayName, avatar, appIcon)
    }

    /**
     * Decodes an avatar bitmap from an untrusted VoIP app's URI after strict ownership validation.
     * Fails closed: strictly denies access if callingPackage is null or cannot be verified.
     */
    private fun decodeVoipAvatarBitmap(
        context: Context,
        uri: Uri?,
        callingPackage: String?
    ): Bitmap? {
        if (uri == null || callingPackage.isNullOrEmpty()) return null
        if (!isSafeVoipAvatarUri(context, uri, callingPackage)) {
            return null
        }
        return decodeBitmapFromUri(context, uri)
    }

    /**
     * Decodes a contact avatar bitmap from an internal trusted ContactsProvider URI.
     */
    private fun decodeContactsAvatarBitmap(
        context: Context,
        uri: Uri?
    ): Bitmap? {
        if (uri == null || !isSafeContactsAvatarUri(uri)) {
            return null
        }
        return decodeBitmapFromUri(context, uri)
    }

    private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.e(TAG, "Failed to decode avatar from URI: $uri", t)
            null
        }
    }

    /**
     * Validates that an avatar URI provided by an untrusted VoIP app is safe to decode.
     *
     * Fails closed: strictly denies access if callingPackage is null or cannot be verified.
     */
    @VisibleForTesting
    fun isSafeVoipAvatarUri(
        context: Context,
        uri: Uri?,
        callingPackage: String?
    ): Boolean {
        if (uri == null || callingPackage.isNullOrEmpty()) return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val isAllowedScheme = scheme == ContentResolver.SCHEME_CONTENT ||
            scheme == ContentResolver.SCHEME_ANDROID_RESOURCE
        if (!isAllowedScheme) {
            Log.w(TAG, "Rejected unsafe VoIP avatar URI scheme '$scheme': $uri")
            return false
        }
        val authority = uri.authority
        if (authority.isNullOrEmpty()) {
            Log.w(TAG, "Rejected VoIP avatar URI with empty authority: $uri")
            return false
        }
        if (scheme == ContentResolver.SCHEME_ANDROID_RESOURCE) {
            if (authority != callingPackage) {
                Log.w(
                    TAG,
                    "Rejected android.resource authority '$authority' != " +
                        "calling package '$callingPackage'"
                )
                return false
            }
        } else if (scheme == ContentResolver.SCHEME_CONTENT) {
            val providerInfo = context.packageManager.resolveContentProvider(authority, 0)
            if (providerInfo == null || providerInfo.packageName != callingPackage) {
                Log.w(
                    TAG,
                    "Confused Deputy check failed: authority '$authority' " +
                        "(package: ${providerInfo?.packageName}) is not owned by " +
                        "calling package '$callingPackage'"
                )
                return false
            }
        }
        return true
    }

    /**
     * Validates that a contact avatar URI from TelecomUtils originates from a trusted ContactsProvider.
     */
    @VisibleForTesting
    fun isSafeContactsAvatarUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val isAllowedScheme = scheme == ContentResolver.SCHEME_CONTENT ||
            scheme == ContentResolver.SCHEME_ANDROID_RESOURCE
        if (!isAllowedScheme) {
            Log.w(TAG, "Rejected unsafe contacts avatar URI scheme '$scheme': $uri")
            return false
        }
        val authority = uri.authority
        if (authority.isNullOrEmpty()) {
            Log.w(TAG, "Rejected contacts avatar URI with empty authority: $uri")
            return false
        }
        return authority == ContactsContract.AUTHORITY ||
            authority == "contacts" ||
            authority == ContactsContract.Directory.PACKAGE_NAME
    }

    /**
     * Resolves the display name for a standard phone call.
     */
    private fun resolveStandardDisplayName(
        context: Context,
        call: Call,
        number: String,
        info: TelecomUtils.PhoneNumberInfo?
    ): String {
        val callerName = call.details?.callerDisplayName
        val telecomName = info?.displayName
        val contactName = call.details?.contactDisplayName

        val initialName = callerName.takeIf { !it.isNullOrEmpty() }
            ?: telecomName.takeIf { !it.isNullOrEmpty() }
            ?: contactName.takeIf { !it.isNullOrEmpty() }
            ?: number

        val enterpriseName = resolveEnterpriseName(context, number, initialName) ?: ""

        val tm = context.getSystemService(TelephonyManager::class.java)
        val countryIso = tm?.networkCountryIso?.takeIf { it.isNotEmpty() }
            ?: Locale.getDefault().country

        return enterpriseName.takeUnless {
            it == context.getString(R.string.unknown) ||
            PhoneNumberUtils.areSamePhoneNumber(it, number, countryIso)
        } ?: ""
    }

    /**
     * Resolves caller name from Enterprise Contacts for work profile calls.
     */
    private fun resolveEnterpriseName(
        context: Context,
        number: String,
        currentName: String?
    ): String? {
        if (currentName != number && !currentName.isNullOrEmpty()) return currentName
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return try {
            context.contentResolver.query(
                uri,
                ENTERPRISE_PROJECTION,
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    currentName
                }
            } ?: currentName
        } catch (e: SecurityException) {
            Log.w(TAG, "Contact provider query denied: missing READ_CONTACTS permission", e)
            currentName
        }
    }

    /** Toggles mute state for the active primary call. */
    fun toggleMute() {
        CallStateManager.toggleMute()
    }

    /** Disconnects the active primary call if one exists. */
    fun disconnectCall() {
        val currentCall = primaryCallLiveData.value ?: return
        currentCall.disconnect()
    }

    private fun isCarAppCallingService(context: Context, packageName: String): Boolean {
        val intent = Intent(CAR_APP_SERVICE_INTERFACE).apply {
            setPackage(packageName)
            addCategory(CAR_APP_CATEGORY_CALLING)
        }
        return context.packageManager.queryIntentServices(
            intent,
            PackageManager.GET_RESOLVED_FILTER
        ).isNotEmpty()
    }

    /** Returns the launch intent for the active call's in-call app. */
    private fun getIntent(context: Context): Intent? {
        val detail = primaryCallLiveData.value?.details ?: return getDefaultDialerIntent(context)

        if (!detail.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)) {
            return getDefaultDialerIntent(context)
        }

        val packageName = detail.accountHandle?.componentName?.packageName
        if (packageName.isNullOrEmpty()) {
            return null
        }

        if (isCarAppCallingService(context, packageName)) {
            return Intent().apply {
                component = ComponentName(packageName, CAR_APP_ACTIVITY_INTERFACE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }

        return context.packageManager.getLaunchIntentForPackage(packageName)
    }

    /** Returns the package name of the default dialer. */
    fun getDefaultDialerPackage(context: Context): String? {
        val telecomManager = context.getSystemService(TelecomManager::class.java)
        return telecomManager?.defaultDialerPackage ?: telecomManager?.systemDialerPackage
    }

    private fun getDefaultDialerIntent(context: Context): Intent? {
        val defaultDialerPackage = getDefaultDialerPackage(context)
        return defaultDialerPackage?.let {
            context.packageManager.getLaunchIntentForPackage(it)
        }
    }

    /** Opens the in-call dialpad or dialer activity for DTMF input. */
    fun openDialpad(context: Context) {
        val hasActiveCall = primaryCallLiveData.value != null
        if (!hasActiveCall) {
            fallbackOpenDialpad(context)
            return
        }

        val carDialerPackage = context.getString(R.string.config_carDialerPackage)
        if (getDefaultDialerPackage(context) == carDialerPackage &&
            launchCarDialerInCallActivity(context)
        ) {
            return
        }

        if (!showTelecomInCallScreen(context)) {
            fallbackOpenDialpad(context)
        }
    }

    private fun launchCarDialerInCallActivity(context: Context): Boolean {
        val carDialerPackage = context.getString(R.string.config_carDialerPackage)
        val carDialerInCallActivity = context.getString(R.string.config_carDialerInCallActivity)
        val intent = Intent().apply {
            component = ComponentName(carDialerPackage, carDialerInCallActivity)
            putExtra(EXTRA_SHOW_DIALPAD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val options = ActivityOptions.makeBasic()
        getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
        return try {
            context.startActivity(intent, options.toBundle())
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "InCallActivity not found, falling back", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch InCallActivity directly", e)
            false
        }
    }

    private fun showTelecomInCallScreen(context: Context): Boolean {
        return try {
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            telecomManager?.showInCallScreen(true)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show in-call screen with dialpad", e)
            false
        }
    }

    private fun getLaunchDisplayIdSafely(context: Context): Int? {
        return try {
            context.display?.displayId
        } catch (e: UnsupportedOperationException) {
            null
        }
    }

    private fun fallbackOpenDialpad(context: Context) {
        val defaultDialerPackage = getDefaultDialerPackage(context)
        val intent = Intent(Intent.ACTION_DIAL).apply {
            if (defaultDialerPackage != null) {
                setPackage(defaultDialerPackage)
            }
            putExtra(EXTRA_SHOW_DIALPAD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val options = ActivityOptions.makeBasic()
        getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
        try {
            context.startActivity(intent, options.toBundle())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Activity not found to launch dialpad", e)
        } catch (e: Exception) {
            Log.e(TAG, "Exception caught during startActivity!", e)
        }
    }

    /**
     * Resolves the application icon for the call, or falls back to the default dialer icon.
     */
    fun getCallingAppIcon(context: Context, call: Call?): Drawable? {
        val detail = call?.details ?: return getDefaultDialerIcon(context)
        if (!detail.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)) {
            return getDefaultDialerIcon(context)
        }
        val packageName = detail.accountHandle?.componentName?.packageName
            ?: return getDefaultDialerIcon(context)
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Package icon not found for package: $packageName", e)
            getDefaultDialerIcon(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get application icon for package: $packageName", e)
            getDefaultDialerIcon(context)
        }
    }

    private fun getDefaultDialerIcon(context: Context): Drawable? {
        val defaultPkg = getDefaultDialerPackage(context) ?: return null
        return try {
            context.packageManager.getApplicationIcon(defaultPkg)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Failed to get default dialer app icon for package: $defaultPkg", e)
            null
        }
    }

    /** Launches the in-call application for the active call. */
    fun openInCallApp(context: Context) {
        val intent = getIntent(context) ?: return
        val options = ActivityOptions.makeBasic()
        getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
        try {
            context.startActivity(intent, options.toBundle())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Activity not found to launch in-call app", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch in-call activity", e)
        }
    }

    /** Factory for creating instances of [DialerViewModel]. */
    class Factory(
        private val application: Application
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DialerViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return DialerViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        private const val TAG = "DialerViewModel"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private const val EXTRA_SHOW_DIALPAD = "show_dialpad"
        private const val CAR_APP_SERVICE_INTERFACE = "androidx.car.app.CarAppService"
        private const val CAR_APP_ACTIVITY_INTERFACE = "androidx.car.app.activity.CarAppActivity"
        private const val CAR_APP_CATEGORY_CALLING = "androidx.car.app.category.CALLING"

        private val ENTERPRISE_PROJECTION = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
    }
}

/**
 * Bridges Java's [CompletableFuture] to Kotlin coroutines via non-blocking suspension.
 */
suspend fun <T> CompletableFuture<T>.await(): T = suspendCancellableCoroutine { cont ->
    whenComplete { result, ex ->
        if (ex != null) {
            if (cont.isActive) {
                cont.resumeWithException(ex.cause ?: ex)
            }
        } else {
            if (cont.isActive) {
                cont.resume(result)
            }
        }
    }

    cont.invokeOnCancellation {
        cancel(true)
    }
}
