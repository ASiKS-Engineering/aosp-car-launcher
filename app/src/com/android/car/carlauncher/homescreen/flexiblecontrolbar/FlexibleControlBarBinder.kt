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

import android.content.Context
import android.telecom.Call
import android.util.Log
import androidx.lifecycle.LifecycleOwner
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * Clean binder class responsible for wire-up between the reactive ViewModels
 * and the switcher view (AdaptiveControlBar).
 */
class FlexibleControlBarBinder(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val view: AdaptiveControlBar,
    private val mediaViewModel: MediaViewModel,
    private val dialerViewModel: DialerViewModel,
    private val playbackViewModel: PlaybackViewModel,
    private val playbackCardViewModel: PlaybackCardViewModel
) {

    /**
     * No-op lifecycle cleanup method.
     *
     * LiveData observers and view subscriptions are automatically scoped to and unbound by
     * the [androidx.lifecycle.LifecycleOwner] passed during [bind], so no manual unregistration is performed here.
     */
    fun destroy() {
        // No-op: Observers are tied to fragment's viewLifecycleOwner.
    }

    /**
     * Binds the ViewModels streams and user interaction listeners to the views.
     */
    fun bind() {
        setupMediaBindings()
        setupDialerBindings()
        setupQueueAndHistory()
    }

    private fun setupMediaBindings() {
        // Observe Media UI State and Progress
        mediaViewModel.mediaUiStateLiveData.observe(lifecycleOwner) { state ->
            if (state != null) {
                view.mediaView.setMediaUiState(state)
            }
        }
        mediaViewModel.progressLiveData.observe(lifecycleOwner) { progress ->
            if (progress != null) {
                view.mediaView.setMediaProgress(progress)
            }
        }

        // Bind Media interaction callbacks
        view.mediaView.onPlayPauseClickListener = { mediaViewModel.playPause() }
        view.mediaView.onSkipNextClickListener = { mediaViewModel.skipNext() }
        view.mediaView.onSkipPrevClickListener = { mediaViewModel.skipPrev() }
        view.mediaView.onCardClickListener = { mediaViewModel.openMediaApp(context) }
        view.mediaView.onSeekListener = { fraction -> mediaViewModel.seekTo(fraction) }
        view.mediaView.onCustomActionClickListener = { action ->
            mediaViewModel.doCustomAction(action)
        }
    }

    private fun setupDialerBindings() {
        val dialerView = view.dialerView

        dialerView.onHangUpClickListener = { dialerViewModel.disconnectCall() }
        dialerView.onMuteClickListener = {
            // Optimistic UI update: toggle the visual state immediately to mask IPC latency
            dialerView.setCallAudioState(!dialerView.isMuted)
            dialerViewModel.toggleMute()
        }
        val launchDialpad: () -> Unit = {
            dialerViewModel.openDialpad(context)
        }
        dialerView.onDialpadClickListener = launchDialpad
        dialerView.onAppIconClickListener = { dialerViewModel.openInCallApp(context) }
        dialerView.onCardClickListener = { dialerViewModel.openInCallApp(context) }

        dialerViewModel.dialerUiStateLiveData.observe(lifecycleOwner) { state ->
            if (state != null) dialerView.setDialerUiState(state)
        }

        dialerViewModel.isMutedLiveData.observe(lifecycleOwner) { isMuted ->
            @Suppress("DEPRECATION")
            dialerView.setCallAudioState(isMuted)
        }

        // Observe Dialer Primary Call stream to switch active layouts.
        dialerViewModel.primaryCallLiveData.observe(lifecycleOwner) { call ->
            val state = call?.details?.state
            val shouldShowDialer = call != null && (
                state == Call.STATE_ACTIVE ||
                state == Call.STATE_DIALING ||
                state == Call.STATE_CONNECTING ||
                state == Call.STATE_HOLDING
            )
            view.setDialerMode(shouldShowDialer)
        }
    }

    private fun setupQueueAndHistory() {
        view.mediaView.onContainersChangedListener = {
            bindQueueAndHistoryControllers()
        }

        // Bind initially
        bindQueueAndHistoryControllers()
    }

    private fun bindQueueAndHistoryControllers() {
        val additionalControlsView = view.mediaView.getAdditionalControlsView()
        additionalControlsView?.bindMediaPanels(
            lifecycleOwner,
            playbackViewModel,
            playbackCardViewModel
        )
    }

    private fun logError(msg: String, e: Throwable? = null) {
        Log.e(TAG, msg, e)
    }

    companion object {
        private const val TAG = "FlexibleControlBarBinder"
    }
}
