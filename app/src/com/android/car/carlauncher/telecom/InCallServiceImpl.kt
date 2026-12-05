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

import android.telecom.Call
import android.telecom.CallAudioState
import android.util.Log
import androidx.core.telecom.InCallServiceCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Implementation of [InCallServiceCompat] that manages phone calls directly in the Launcher.
 * This service is bound by Android Telecom and negotiates extensions with VoIP apps.
 */
class InCallServiceImpl : InCallServiceCompat() {

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        logDebug("onCreate")
        CallStateManager.inCallService = this
        InCallServiceManagerProvider.get().inCallService = this
    }

    @Suppress("DEPRECATION")
    override fun onDestroy() {
        logDebug("onDestroy")
        CallStateManager.inCallService = null
        InCallServiceManagerProvider.get().inCallService = null
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        logDebug("onCallAdded: ${call.details?.handle}")

        CallStateManager.onCallAdded(call)

        lifecycleScope.launch {
            logDebug("Establishing Jetpack Extensions for Call: ${call.details?.handle}")

            connectExtensions(call) {
                // 1. Register Local Call Silence (App-layer mute)
                val silenceRemote = addLocalCallSilenceExtension(
                    onIsLocallySilencedUpdated = { isSilenced ->
                        logDebug("VoIP App changed local silence state to: $isSilenced")
                        CallStateManager.updateLocalSilenceState(call, isSilenced)
                    },
                    onCanUserUpdateSilence = { canUpdate ->
                        logDebug("VoIP App changed user silence toggle capability to: $canUpdate")
                        CallStateManager.updateCanUserUpdateSilence(call, canUpdate)
                    }
                )

                // 2. Register Call Icon Extension (Profile/Group avatars)
                val iconRemote = addCallIconSupport { iconUri ->
                    logDebug("VoIP App provided/updated call icon URI: $iconUri")
                    CallStateManager.updateCallIconUri(call, iconUri)
                }

                onConnected {
                    logDebug("Extensions handshake completed successfully!")
                    CallStateManager.registerLocalCallSilenceRemote(call, silenceRemote)

                    if (silenceRemote.isSupported) {
                        logDebug("Call silence supported for call $call")
                        // The initial state should be pushed via the callback, but we can also
                        // trigger an update if necessary.
                    }
                }
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        logDebug("onCallRemoved: ${call.details?.handle}")
        CallStateManager.onCallRemoved(call)
    }

    @Deprecated(
        message = "Deprecated in InCallService",
        replaceWith = ReplaceWith("onCallEndpointChanged(endpoint)")
    )
    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        logDebug("onCallAudioStateChanged: $audioState")
        CallStateManager.onCallAudioStateChanged(audioState)
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    companion object {
        private const val TAG = "Launcher.InCallService"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
}
