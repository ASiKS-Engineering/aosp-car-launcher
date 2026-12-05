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

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.telecom.Call
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.lifecycle.Observer
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.espresso.intent.matcher.IntentMatchers.hasFlag
import androidx.test.espresso.intent.matcher.IntentMatchers.hasPackage
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.InstantTaskExecutorRule
import com.android.car.carlauncher.telecom.CallStateManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.mockito.Mockito.spy
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DialerViewModelTest {

    @get:Rule
    val rule: TestRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Mock
    private lateinit var mockCall: Call
    @Mock
    private lateinit var mockDetails: Call.Details
    @Mock
    private lateinit var mockTelecomManager: TelecomManager

    private lateinit var viewModel: DialerViewModel
    private lateinit var context: Application
    private var uiStateObserver: Observer<DialerUiState>? = null

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        Dispatchers.setMain(testDispatcher)

        val realContext = ApplicationProvider.getApplicationContext<Application>()
        context = spy(realContext)
        doReturn(mockTelecomManager).`when`(context).getSystemService(Context.TELECOM_SERVICE)
        doReturn(mockTelecomManager).`when`(context).getSystemService(TelecomManager::class.java)

        // Reset CallStateManager state
        CallStateManager.clearForTest()

        viewModel = DialerViewModel(context, testDispatcher)
    }

    @After
    fun tearDown() {
        uiStateObserver?.let {
            viewModel.dialerUiStateLiveData.removeObserver(it)
        }
        Dispatchers.resetMain()
    }

    @Test
    fun init_defaultStateIsEmpty() {
        uiStateObserver = Observer { state ->
            assertNotNull(state)
            assertEquals("", state.name)
            assertEquals("", state.status)
            assertNull(state.avatar)
            assertNull(state.call)
            assertFalse(state.isSelfManaged)
        }
        viewModel.dialerUiStateLiveData.observeForever(uiStateObserver!!)
    }

    @Test
    fun onCallActive_updatesUiStateWithName() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)

        val latch = CountDownLatch(1)
        uiStateObserver = Observer { state ->
            if (state.call == mockCall && state.name == testName) {
                latch.countDown()
            }
        }
        viewModel.dialerUiStateLiveData.observeForever(uiStateObserver!!)

        CallStateManager.onCallAdded(mockCall)

        assertTrue(
            "Timeout waiting for contact details resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun onCallActive_unknownCaller_clearsUiName() {
        val testNumber = "5551234"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(null)
        `when`(mockDetails.contactDisplayName).thenReturn(null)

        val latch = CountDownLatch(1)
        uiStateObserver = Observer { state ->
            // Since name matches number (or is empty), name should map to "" for layout shift
            if (state.call == mockCall && state.name == "") {
                latch.countDown()
            }
        }
        viewModel.dialerUiStateLiveData.observeForever(uiStateObserver!!)

        CallStateManager.onCallAdded(mockCall)

        assertTrue(
            "Timeout waiting for unknown contact details resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun onCallDisconnected_resetsUiState() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)

        val activeLatch = CountDownLatch(1)
        val resetLatch = CountDownLatch(1)

        uiStateObserver = Observer { state ->
            if (state.call == mockCall && state.name == testName) {
                activeLatch.countDown()
            } else if (state.call == null && state.name == "") {
                // Confirm it has reset back to default empty state
                resetLatch.countDown()
            }
        }
        viewModel.dialerUiStateLiveData.observeForever(uiStateObserver!!)

        // Push active call
        CallStateManager.onCallAdded(mockCall)
        assertTrue(
            "Timeout waiting for active call resolution",
            activeLatch.await(2, TimeUnit.SECONDS)
        )

        // Push null (disconnected)
        CallStateManager.onCallRemoved(mockCall)
        assertTrue(
            "Timeout waiting for disconnected state reset",
            resetLatch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun toggleMute_noCrashWhenNoCallActive() {
        viewModel.toggleMute()
    }

    @Test
    fun disconnectCall_noCrashWhenNoCallActive() {
        viewModel.disconnectCall()
    }

    @Test
    fun onCallActive_selfManagedCall_updatesUiStateWithIsSelfManagedTrue() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)
        `when`(mockDetails.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)).thenReturn(true)

        val latch = CountDownLatch(1)
        viewModel.dialerUiStateLiveData.observeForever { state ->
            if (state.call == mockCall && state.isSelfManaged) {
                latch.countDown()
            }
        }

        CallStateManager.onCallAdded(mockCall)

        assertTrue(
            "Timeout waiting for self-managed call resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun onCallActive_standardCall_updatesUiStateWithIsSelfManagedFalse() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)
        `when`(mockDetails.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)).thenReturn(false)

        val latch = CountDownLatch(1)
        viewModel.dialerUiStateLiveData.observeForever { state ->
            if (state.call == mockCall && !state.isSelfManaged) {
                latch.countDown()
            }
        }

        CallStateManager.onCallAdded(mockCall)

        assertTrue(
            "Timeout waiting for standard call resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun openDialpad_inCall_startsInCallActivity() {
        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        CallStateManager.onCallAdded(mockCall)
        `when`(mockTelecomManager.defaultDialerPackage).thenReturn("com.android.car.dialer")

        Intents.init()
        try {
            viewModel.openDialpad(context)

            Intents.intended(
                allOf(
                    hasComponent(
                        ComponentName(
                            "com.android.car.dialer",
                            "com.android.car.dialer.ui.activecall.InCallActivity"
                        )
                    ),
                    hasExtra("show_dialpad", true),
                    hasFlag(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            )
        } finally {
            Intents.release()
        }
    }

    @Test
    fun openDialpad_notInCall_startsActivity() {
        CallStateManager.clearForTest()
        `when`(mockTelecomManager.defaultDialerPackage).thenReturn("com.android.car.dialer")

        Intents.init()
        try {
            viewModel.openDialpad(context)

            Intents.intended(
                allOf(
                    hasAction(Intent.ACTION_DIAL),
                    hasPackage("com.android.car.dialer"),
                    hasExtra("show_dialpad", true),
                    hasFlag(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            )
        } finally {
            Intents.release()
        }
    }

    @Test
    fun getCallingAppIcon_managedCall_returnsDefaultDialerIcon() {
        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)).thenReturn(false)
        `when`(mockTelecomManager.defaultDialerPackage).thenReturn("com.android.car.dialer")

        val mockPackageManager = mock(PackageManager::class.java)
        val mockDrawable = mock(Drawable::class.java)
        doReturn(mockPackageManager).`when`(context).packageManager
        `when`(mockPackageManager.getApplicationIcon("com.android.car.dialer"))
            .thenReturn(mockDrawable)

        val icon = viewModel.getCallingAppIcon(context, mockCall)

        assertEquals(mockDrawable, icon)
    }

    @Test
    fun getCallingAppIcon_selfManagedCall_returnsCallingAppIcon() {
        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)).thenReturn(true)

        val mockAccountHandle = mock(PhoneAccountHandle::class.java)
        val mockComponentName = ComponentName("com.example.callingapp", "SomeService")
        `when`(mockDetails.accountHandle).thenReturn(mockAccountHandle)
        `when`(mockAccountHandle.componentName).thenReturn(mockComponentName)

        val mockPackageManager = mock(PackageManager::class.java)
        val mockDrawable = mock(Drawable::class.java)
        doReturn(mockPackageManager).`when`(context).packageManager
        `when`(mockPackageManager.getApplicationIcon("com.example.callingapp"))
            .thenReturn(mockDrawable)

        val icon = viewModel.getCallingAppIcon(context, mockCall)

        assertEquals(mockDrawable, icon)
    }

    @Test
    fun isSafeVoipAvatarUri_nullUri_returnsFalse() {
        assertFalse(viewModel.isSafeVoipAvatarUri(context, null, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_nullCallingPackage_failsClosed_returnsFalse() {
        val contentUri = Uri.parse("content://com.android.contacts/contacts/1")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, contentUri, null))
    }

    @Test
    fun isSafeVoipAvatarUri_emptyCallingPackage_failsClosed_returnsFalse() {
        val contentUri = Uri.parse("content://com.android.contacts/contacts/1")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, contentUri, ""))
    }

    @Test
    fun isSafeVoipAvatarUri_fileScheme_returnsFalse() {
        val fileUri = Uri.parse("file:///data/system/users/0/photo.png")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, fileUri, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_httpScheme_returnsFalse() {
        val httpUri = Uri.parse("https://example.com/avatar.png")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, httpUri, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_androidResource_matchingPackage_returnsTrue() {
        val resUri = Uri.parse("android.resource://com.example.voip/drawable/avatar")
        assertTrue(viewModel.isSafeVoipAvatarUri(context, resUri, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_androidResource_mismatchedPackage_returnsFalse() {
        val resUri = Uri.parse("android.resource://com.other.app/drawable/avatar")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, resUri, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_contentUri_matchingProviderPackage_returnsTrue() {
        val mockPackageManager = mock(PackageManager::class.java)
        val mockProviderInfo = ProviderInfo().apply { packageName = "com.example.voip" }
        doReturn(mockPackageManager).`when`(context).packageManager
        `when`(mockPackageManager.resolveContentProvider("com.example.voip.provider", 0))
            .thenReturn(mockProviderInfo)

        val contentUri = Uri.parse("content://com.example.voip.provider/avatar")
        assertTrue(viewModel.isSafeVoipAvatarUri(context, contentUri, "com.example.voip"))
    }

    @Test
    fun isSafeVoipAvatarUri_contentUri_mismatchedProviderPackage_returnsFalse() {
        val mockPackageManager = mock(PackageManager::class.java)
        val mockProviderInfo = ProviderInfo().apply { packageName = "com.android.contacts" }
        doReturn(mockPackageManager).`when`(context).packageManager
        `when`(mockPackageManager.resolveContentProvider("com.android.contacts", 0))
            .thenReturn(mockProviderInfo)

        val contentUri = Uri.parse("content://com.android.contacts/contacts/1")
        assertFalse(viewModel.isSafeVoipAvatarUri(context, contentUri, "com.example.voip"))
    }

    @Test
    fun isSafeContactsAvatarUri_contactsContract_returnsTrue() {
        val contentUri = Uri.parse("content://com.android.contacts/contacts/1")
        assertTrue(viewModel.isSafeContactsAvatarUri(contentUri))
    }

    @Test
    fun isSafeContactsAvatarUri_nonContactsProvider_returnsFalse() {
        val contentUri = Uri.parse("content://com.other.provider/data")
        assertFalse(viewModel.isSafeContactsAvatarUri(contentUri))
    }

    @Test
    fun isSafeContactsAvatarUri_nullUri_returnsFalse() {
        assertFalse(viewModel.isSafeContactsAvatarUri(null))
    }
}
