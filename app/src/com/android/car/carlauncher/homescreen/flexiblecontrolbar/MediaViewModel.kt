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
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.media3.session.CommandButton
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.ui.PlaybackCardControllerUtilities.getFirstCustomActionInSet
import com.android.car.media.common.ui.PlaybackCardControllerUtilities.skipBackStandardActions
import com.android.car.media.common.ui.PlaybackCardControllerUtilities.skipForwardStandardActions

data class MediaUiState(
    val title: CharSequence?,
    val subtitle: CharSequence?,
    val isPlaying: Boolean,
    val canSkipNext: Boolean,
    val canSkipPrev: Boolean,
    val hasError: Boolean,
    val artworkRef: MediaItemMetadata.ArtworkRef?,
    val appIcon: Drawable?,
    val customActions: List<PlaybackViewModel.RawCustomPlaybackAction> = emptyList(),
    val hasQueue: Boolean = false,
    val isSeekable: Boolean = true,
    val mediaSource: MediaSource? = null
)

/**
 * Pure Reactive MVVM Engine for Media Controls.
 * Directly observes the car-media-common PlaybackViewModel to produce a clean MediaUiState.
 * Ensures perfect architectural consistency with the DialerViewModel.
 */
class MediaViewModel(
    application: Application,
    val playbackViewModel: PlaybackViewModel
) : AndroidViewModel(application) {

    private var currentSource: MediaSource? = playbackViewModel.mediaSource.value
    private var customSkipNextAction: PlaybackViewModel.RawCustomPlaybackAction? = null
    private var customSkipPrevAction: PlaybackViewModel.RawCustomPlaybackAction? = null

    val mediaUiStateLiveData = MediatorLiveData<MediaUiState>().apply {
        var currentMetadata: MediaItemMetadata? = playbackViewModel.metadata.value
        var currentPlaybackState: PlaybackViewModel.PlaybackStateWrapper? =
            playbackViewModel.playbackStateWrapper.value
        var currentQueue: List<MediaItemMetadata>? = playbackViewModel.getQueue().value
        var hasQueueState: Boolean? = playbackViewModel.hasQueue().value

        val updateState = {
            val rawActions = currentPlaybackState?.customActions ?: emptyList()

            val customSkipNext = getFirstCustomActionInSet(rawActions, skipForwardStandardActions)
            val customSkipPrev = getFirstCustomActionInSet(rawActions, skipBackStandardActions)

            customSkipNextAction = customSkipNext
            customSkipPrevAction = customSkipPrev

            val filteredActions = rawActions.filter { action ->
                val standardIconId = action.mExtras?.getInt(CUSTOM_ACTION_ICON_KEY, 0) ?: 0
                val isSkipAction = action == customSkipNext || action == customSkipPrev
                !isSkipAction &&
                standardIconId != CommandButton.ICON_PLAY &&
                standardIconId != CommandButton.ICON_PAUSE &&
                standardIconId != CommandButton.ICON_NEXT &&
                standardIconId != CommandButton.ICON_PREVIOUS
            }
            // Limit slots as per the design requirements. We ignore any extra actions for now.
            val limitedActions = filteredActions.take(MAX_CUSTOM_ACTIONS_COUNT)

            val newState = MediaUiState(
                title = currentMetadata?.title,
                subtitle = currentMetadata?.subtitle,
                isPlaying = currentPlaybackState?.isPlaying ?: false,
                canSkipNext = currentPlaybackState?.isSkipNextEnabled == true ||
                        customSkipNext != null,
                canSkipPrev = currentPlaybackState?.isSkipPreviousEnabled == true ||
                        customSkipPrev != null,
                hasError = currentPlaybackState?.errorMessage != null,
                artworkRef = currentMetadata?.artworkKey,
                appIcon = currentSource?.icon,
                customActions = limitedActions,
                hasQueue = hasQueueState == true || !currentQueue.isNullOrEmpty(),
                isSeekable = currentPlaybackState?.isSeekToEnabled ?: true,
                mediaSource = currentSource
            )
            logDebug("Emitting new MediaUiState: $newState")
            value = newState
        }

        addSource(playbackViewModel.metadata) { metadata ->
            currentMetadata = metadata
            updateState()
        }

        addSource(playbackViewModel.playbackStateWrapper) { stateWrapper ->
            currentPlaybackState = stateWrapper
            updateState()
        }

        addSource(playbackViewModel.getQueue()) { queue ->
            currentQueue = queue
            updateState()
        }

        addSource(playbackViewModel.hasQueue()) { hasQueue ->
            hasQueueState = hasQueue
            updateState()
        }

        addSource(playbackViewModel.mediaSource) { source ->
            currentSource = source
            updateState()
        }

        updateState()
    }

    fun playPause() {
        logInfo("playPause() invoked")
        val controller = playbackViewModel.playbackController.value ?: run {
            logWarn("playPause failed: controller is null")
            return
        }
        val state = playbackViewModel.playbackStateWrapper.value ?: run {
            logWarn("playPause failed: state is null")
            return
        }
        when (state.mainAction) {
            PlaybackViewModel.ACTION_PLAY -> {
                logInfo("Executing play()")
                controller.play()
            }
            PlaybackViewModel.ACTION_PAUSE -> {
                logInfo("Executing pause()")
                controller.pause()
            }
            PlaybackViewModel.ACTION_STOP -> {
                logInfo("Executing stop()")
                controller.stop()
            }
            else -> {
                logWarn("playPause ignored: mainAction is DISABLED")
            }
        }
    }

    fun skipNext() {
        logInfo("skipNext() invoked")
        val controller = playbackViewModel.playbackController.value ?: run {
            logWarn("Cannot skip next: playbackController is null")
            return
        }
        val customAction = customSkipNextAction
        if (customAction != null) {
            logInfo("Skipping next via custom action: ${customAction.mAction}")
            controller.doCustomAction(customAction.mAction, customAction.mExtras)
        } else {
            logInfo("Skipping next via standard action")
            controller.skipToNext()
        }
    }

    fun skipPrev() {
        logInfo("skipPrev() invoked")
        val controller = playbackViewModel.playbackController.value ?: run {
            logWarn("Cannot skip previous: playbackController is null")
            return
        }
        val customAction = customSkipPrevAction
        if (customAction != null) {
            logInfo("Skipping previous via custom action: ${customAction.mAction}")
            controller.doCustomAction(customAction.mAction, customAction.mExtras)
        } else {
            logInfo("Skipping previous via standard action")
            controller.skipToPrevious()
        }
    }

    fun openMediaApp(context: Context) {
        logInfo("openMediaApp() invoked to launch active media source")
        val source = currentSource

        if (source != null) {
            val options = ActivityOptions.makeBasic()
            context.display?.let { options.setLaunchDisplayId(it.displayId) }
            source.launchActivity(context, options)
            logDebug("Launched active media source via MediaSource.launchActivity.")
        } else {
            // Fallback to default system media player.
            logWarn("MediaSource is null! Falling back to system media player.")
            val mediaIntent = context.packageManager
                .getLaunchIntentForPackage(DEFAULT_MEDIA_PACKAGE)
            mediaIntent?.let { fallbackIntent ->
                val options = ActivityOptions.makeBasic()
                context.display?.let { options.setLaunchDisplayId(it.displayId) }
                context.startActivity(fallbackIntent, options.toBundle())
            } ?: Log.e(TAG, "Failed to resolve fallback media launch intent!")
        }
    }

    val progressLiveData: LiveData<PlaybackProgress>
        get() = playbackViewModel.progress

    fun seekTo(fraction: Double) {
        logInfo("seekTo() invoked with fraction: $fraction")
        val controller = playbackViewModel.playbackController.value ?: run {
            logWarn("Cannot seek: playbackController is null")
            return
        }
        val progress = playbackViewModel.progress.value ?: run {
            logWarn("Cannot seek: progress is null")
            return
        }
        val maxProgress = progress.maxProgress
        if (maxProgress > 0) {
            val realPos = (maxProgress * fraction).toLong()
            logInfo("Executing seekTo: $realPos ms / $maxProgress ms")
            controller.seekTo(realPos)
        } else {
            logWarn("Cannot seek: maxProgress is 0 or negative")
        }
    }

    fun doCustomAction(action: PlaybackViewModel.RawCustomPlaybackAction) {
        logInfo("doCustomAction() invoked for: ${action.mAction}")
        val controller = playbackViewModel.playbackController.value ?: run {
            logWarn("doCustomAction failed: controller is null")
            return
        }
        controller.doCustomAction(action.mAction, action.mExtras)
    }

    private fun logInfo(msg: String) {
        if (INFO) {
            Log.i(TAG, msg)
        }
    }

    private fun logWarn(msg: String) {
        Log.w(TAG, msg)
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    class Factory(
        private val application: Application,
        private val playbackViewModel: PlaybackViewModel
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MediaViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MediaViewModel(
                    application,
                    playbackViewModel
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    companion object {
        private const val TAG = "MediaViewModel"
        private const val DEFAULT_MEDIA_PACKAGE = "com.android.car.media"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private val INFO = Log.isLoggable(TAG, Log.INFO)
        private const val CUSTOM_ACTION_ICON_KEY = "androidx.media.utils.extras.CUSTOM_ACTION_ICON"

        /** Maximum custom actions allowed in the control bar overflow grid */
        const val MAX_CUSTOM_ACTIONS_COUNT = 9
    }
}
