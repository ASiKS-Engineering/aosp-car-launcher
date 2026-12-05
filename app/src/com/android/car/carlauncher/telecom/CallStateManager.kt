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

package com.android.car.carlauncher.telecom

import android.net.Uri
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.telecom.extensions.LocalCallSilenceExtensionRemote
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manages the local telecom state for Car Launcher.
 *
 * Coordinates active calls, determines the primary active call, tracks Core-Telecom
 * extension remotes, and synchronizes mute states.
 */
object CallStateManager {

    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _primaryCallLiveData = MutableLiveData<Call?>()
    val primaryCallLiveData: LiveData<Call?> get() = _primaryCallLiveData

    private val _callAudioStateLiveData = MutableLiveData<CallAudioState?>()
    val callAudioStateLiveData: LiveData<CallAudioState?> get() = _callAudioStateLiveData

    private val _isMutedLiveData = MutableLiveData<Boolean>(false)
    val isMutedLiveData: LiveData<Boolean> get() = _isMutedLiveData

    private val _isMuteSupportedLiveData = MutableLiveData<Boolean>(true)
    val isMuteSupportedLiveData: LiveData<Boolean> get() = _isMuteSupportedLiveData

    private val _callIconUriLiveData = MutableLiveData<Uri?>()
    val callIconUriLiveData: LiveData<Uri?> get() = _callIconUriLiveData

    private val activeCalls = mutableListOf<Call>()

    // Map to store the silence remote for each call
    private val silenceRemotes = mutableMapOf<Call, LocalCallSilenceExtensionRemote>()
    private val localSilenceStates = mutableMapOf<Call, Boolean>()
    private val canUserUpdateSilenceStates = mutableMapOf<Call, Boolean>()
    private val callIconUris = mutableMapOf<Call, Uri>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            logDebug("onStateChanged: $call to state $state")
            updatePrimaryCall(forceUpdate = true)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            logDebug("onDetailsChanged: $call")
            updatePrimaryCall(forceUpdate = true)
        }
    }

    private var inCallServiceRef: WeakReference<InCallServiceImpl>? = null
    var inCallService: InCallServiceImpl?
        get() = inCallServiceRef?.get()
        set(value) {
            inCallServiceRef = value?.let { WeakReference(it) }
        }

    /** Handles registration and primary call arbitration when a new call is added. */
    fun onCallAdded(call: Call) {
        logDebug("onCallAdded: $call")
        if (!activeCalls.contains(call)) {
            activeCalls.add(call)
            call.registerCallback(callCallback)
            updatePrimaryCall()
        }
    }

    /** Handles cleanup and primary call arbitration when a call is removed or disconnected. */
    fun onCallRemoved(call: Call) {
        logDebug("onCallRemoved: $call")
        activeCalls.remove(call)
        silenceRemotes.remove(call)
        localSilenceStates.remove(call)
        canUserUpdateSilenceStates.remove(call)
        callIconUris.remove(call)
        call.unregisterCallback(callCallback)
        updatePrimaryCall()
    }

    /** Updates audio routing and fallback mute state on audio state changes. */
    fun onCallAudioStateChanged(audioState: CallAudioState?) {
        _callAudioStateLiveData.value = audioState
        // Fallback: if the primary call doesn't support local silence, use global audio state
        val primaryCall = _primaryCallLiveData.value
        val remote = primaryCall?.let { silenceRemotes[it] }
        if (remote?.isSupported != true) {
            _isMutedLiveData.value = audioState?.isMuted ?: false
        }
    }

    /** Registers a LocalCallSilenceExtensionRemote associated with an active call. */
    fun registerLocalCallSilenceRemote(call: Call, remote: LocalCallSilenceExtensionRemote) {
        if (activeCalls.contains(call)) {
            silenceRemotes[call] = remote
            if (_primaryCallLiveData.value == call) {
                updateMuteSupportedState(call)
            }
        }
    }

    /** Updates whether the user is allowed to toggle local silence on a call. */
    fun updateCanUserUpdateSilence(call: Call, canUpdate: Boolean) {
        if (!activeCalls.contains(call)) return
        canUserUpdateSilenceStates[call] = canUpdate
        if (_primaryCallLiveData.value == call) {
            _isMuteSupportedLiveData.postValue(canUpdate)
        }
    }

    /** Updates the local silence state for a call. */
    fun updateLocalSilenceState(call: Call, isSilenced: Boolean) {
        if (!activeCalls.contains(call)) return
        localSilenceStates[call] = isSilenced
        if (_primaryCallLiveData.value == call) {
            _isMutedLiveData.postValue(isSilenced)
        }
    }

    /** Updates the call icon URI for a call. */
    fun updateCallIconUri(call: Call, uri: Uri?) {
        if (!activeCalls.contains(call)) return
        if (uri != null) {
            callIconUris[call] = uri
        } else {
            callIconUris.remove(call)
        }
        if (_primaryCallLiveData.value == call) {
            _callIconUriLiveData.postValue(uri)
        }
    }

    /** Sets the active audio route for the underlying InCallService. */
    @Suppress("DEPRECATION")
    fun setAudioRoute(audioRoute: Int) {
        (inCallService as? InCallService)?.setAudioRoute(audioRoute)
    }

    /** Sets global hardware mute state. */
    fun setMuted(muted: Boolean) {
        (inCallService as? InCallService)?.setMuted(muted)
    }

    /**
     * Toggles mute state for the primary active call.
     *
     * Dispatches application-level silence for VoIP calls, or falls back to global hardware mute.
     */
    fun toggleMute() {
        val primaryCall = _primaryCallLiveData.value ?: return
        val remote = silenceRemotes[primaryCall]
        val currentMuted = _isMutedLiveData.value ?: false

        if (remote != null && remote.isSupported) {
            if (canUserUpdateSilenceStates[primaryCall] == false) {
                logDebug("User is not allowed to toggle silence on this call")
                return
            }
            logDebug("Toggling local call silence to ${!currentMuted}")
            localSilenceStates[primaryCall] = !currentMuted
            _isMutedLiveData.value = !currentMuted
            requestLocalCallSilence(remote, primaryCall, currentMuted)
        } else {
            logDebug("Toggling global hardware mute to ${!currentMuted}")
            (inCallService as? InCallService)?.setMuted(!currentMuted)
        }
    }

    private fun requestLocalCallSilence(
        remote: LocalCallSilenceExtensionRemote,
        call: Call,
        rollbackMuteState: Boolean
    ) {
        coroutineScope.launch {
            try {
                remote.requestLocalCallSilenceUpdate(!rollbackMuteState)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to request local call silence update", e)
                localSilenceStates[call] = rollbackMuteState
                if (_primaryCallLiveData.value == call) {
                    _isMutedLiveData.postValue(rollbackMuteState)
                }
            }
        }
    }

    private fun updateMuteSupportedState(primary: Call?) {
        if (primary == null) {
            _isMuteSupportedLiveData.value = true
            return
        }
        val remote = silenceRemotes[primary]
        if (remote != null && remote.isSupported) {
            _isMuteSupportedLiveData.value = canUserUpdateSilenceStates[primary] ?: true
        } else {
            _isMuteSupportedLiveData.value = true
        }
    }

    private fun updatePrimaryCall(forceUpdate: Boolean = false) {
        val primary = activeCalls.firstOrNull { it.details?.state == Call.STATE_ACTIVE }
            ?: activeCalls.firstOrNull { it.details?.state == Call.STATE_DIALING }
            ?: activeCalls.firstOrNull { it.details?.state == Call.STATE_CONNECTING }
            ?: activeCalls.firstOrNull { it.details?.state == Call.STATE_HOLDING }
            ?: activeCalls.firstOrNull { it.details?.state == Call.STATE_RINGING }
            ?: activeCalls.firstOrNull()

        val oldPrimary = _primaryCallLiveData.value
        if (oldPrimary != primary || forceUpdate) {
            // Update icon URI and mute state before updating primary call to prevent race conditions.
            _callIconUriLiveData.value = primary?.let { callIconUris[it] }

            val localSilence = primary?.let { localSilenceStates[it] }
            if (localSilence != null) {
                _isMutedLiveData.value = localSilence
            } else {
                _isMutedLiveData.value = _callAudioStateLiveData.value?.isMuted ?: false
            }

            updateMuteSupportedState(primary)

            _primaryCallLiveData.value = primary
        }
    }

    @VisibleForTesting
    fun clearForTest() {
        activeCalls.clear()
        silenceRemotes.clear()
        localSilenceStates.clear()
        canUserUpdateSilenceStates.clear()
        callIconUris.clear()
        _primaryCallLiveData.value = null
        _callAudioStateLiveData.value = null
        _isMutedLiveData.value = false
        _isMuteSupportedLiveData.value = true
        _callIconUriLiveData.value = null
        inCallService = null
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    private const val TAG = "CallStateManager"
    private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
}
