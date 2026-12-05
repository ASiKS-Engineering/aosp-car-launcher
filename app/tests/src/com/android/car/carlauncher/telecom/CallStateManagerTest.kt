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
import androidx.core.telecom.extensions.LocalCallSilenceExtensionRemote
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.InstantTaskExecutorRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.Mock
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CallStateManagerTest {

    @get:Rule
    var rule: TestRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Mock
    private lateinit var mockCall1: Call

    @Mock
    private lateinit var mockDetails1: Call.Details

    @Mock
    private lateinit var mockCall2: Call

    @Mock
    private lateinit var mockDetails2: Call.Details

    @Mock
    private lateinit var mockInCallService: InCallServiceImpl

    @Mock
    private lateinit var mockSilenceRemote: LocalCallSilenceExtensionRemote

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        Dispatchers.setMain(testDispatcher)
        CallStateManager.clearForTest()
        CallStateManager.inCallService = mockInCallService

        doReturn(mockDetails1).`when`(mockCall1).details
        doReturn(mockDetails2).`when`(mockCall2).details
        doReturn(true).`when`(mockSilenceRemote).isSupported
    }

    @After
    fun tearDown() {
        CallStateManager.clearForTest()
        Dispatchers.resetMain()
    }

    @Test
    fun onCallAdded_singleCall_electsPrimaryCall() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state

        CallStateManager.onCallAdded(mockCall1)

        assertEquals(mockCall1, CallStateManager.primaryCallLiveData.value)
        verify(mockCall1).registerCallback(any())
    }

    @Test
    fun onCallAdded_multipleCalls_electsPrimaryCallInPriorityOrder() {
        doReturn(Call.STATE_HOLDING).`when`(mockDetails1).state
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails2).state

        CallStateManager.onCallAdded(mockCall1)
        assertEquals(mockCall1, CallStateManager.primaryCallLiveData.value)

        // Adding an active call should preempt the holding call
        CallStateManager.onCallAdded(mockCall2)
        assertEquals(mockCall2, CallStateManager.primaryCallLiveData.value)
    }

    @Test
    fun onCallRemoved_promotesNextCallAndCleansUp() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        doReturn(Call.STATE_HOLDING).`when`(mockDetails2).state

        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.onCallAdded(mockCall2)
        assertEquals(mockCall1, CallStateManager.primaryCallLiveData.value)

        CallStateManager.onCallRemoved(mockCall1)

        assertEquals(mockCall2, CallStateManager.primaryCallLiveData.value)
        verify(mockCall1).unregisterCallback(any())
    }

    @Test
    fun updateLocalSilenceState_updatesPrimaryMuteState() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)

        CallStateManager.updateLocalSilenceState(mockCall1, true)
        assertTrue(CallStateManager.isMutedLiveData.value == true)

        CallStateManager.updateLocalSilenceState(mockCall1, false)
        assertFalse(CallStateManager.isMutedLiveData.value == true)
    }

    @Test
    fun updateLocalSilenceState_disconnectedCall_ignored() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.onCallRemoved(mockCall1)

        CallStateManager.updateLocalSilenceState(mockCall1, true)
        assertFalse(CallStateManager.isMutedLiveData.value == true)
    }

    @Test
    fun updateCallIconUri_updatesPrimaryCallIcon() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        val testUri = Uri.parse("content://com.test.app/icon.png")

        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.updateCallIconUri(mockCall1, testUri)

        assertEquals(testUri, CallStateManager.callIconUriLiveData.value)

        CallStateManager.updateCallIconUri(mockCall1, null)
        assertNull(CallStateManager.callIconUriLiveData.value)
    }

    @Test
    fun updateCanUserUpdateSilence_voipCall_updatesMuteSupportedLiveData() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.registerLocalCallSilenceRemote(mockCall1, mockSilenceRemote)

        CallStateManager.updateCanUserUpdateSilence(mockCall1, false)
        assertFalse(CallStateManager.isMuteSupportedLiveData.value == true)

        CallStateManager.updateCanUserUpdateSilence(mockCall1, true)
        assertTrue(CallStateManager.isMuteSupportedLiveData.value == true)
    }

    @Test
    fun toggleMute_voipRemoteSupported_invokesRemoteSilenceUpdate() = runTest {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.registerLocalCallSilenceRemote(mockCall1, mockSilenceRemote)

        CallStateManager.toggleMute()

        assertTrue(CallStateManager.isMutedLiveData.value == true)
        verify(mockSilenceRemote).requestLocalCallSilenceUpdate(true)
    }

    @Test
    fun toggleMute_voipSilenceDisabled_doesNotToggleMute() = runTest {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)
        CallStateManager.registerLocalCallSilenceRemote(mockCall1, mockSilenceRemote)
        CallStateManager.updateCanUserUpdateSilence(mockCall1, false)

        CallStateManager.toggleMute()

        assertFalse(CallStateManager.isMutedLiveData.value == true)
        verify(mockSilenceRemote, never()).requestLocalCallSilenceUpdate(anyBoolean())
    }

    @Test
    fun toggleMute_hardwareFallback_invokesInCallServiceSetMuted() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)

        CallStateManager.toggleMute()

        verify(mockInCallService).setMuted(true)
    }

    @Test
    fun onCallAudioStateChanged_hardwareCall_updatesAudioStateAndMute() {
        doReturn(Call.STATE_ACTIVE).`when`(mockDetails1).state
        CallStateManager.onCallAdded(mockCall1)

        val audioState = mock(CallAudioState::class.java)
        doReturn(true).`when`(audioState).isMuted

        CallStateManager.onCallAudioStateChanged(audioState)

        assertEquals(audioState, CallStateManager.callAudioStateLiveData.value)
        assertTrue(CallStateManager.isMutedLiveData.value == true)
    }
}
