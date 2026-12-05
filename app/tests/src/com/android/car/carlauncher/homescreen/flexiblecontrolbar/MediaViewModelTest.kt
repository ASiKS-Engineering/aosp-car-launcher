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
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import androidx.media3.session.CommandButton
import com.android.car.carlauncher.InstantTaskExecutorRule
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.playback.PlaybackViewModel.PlaybackController
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.ui.PlaybackCardControllerUtilities
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mock
import org.mockito.Mockito.clearInvocations
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@RunWith(JUnit4::class)
class MediaViewModelTest {

    @get:Rule
    var rule: TestRule = InstantTaskExecutorRule()

    @Mock
    private lateinit var application: Application

    @Mock
    private lateinit var playbackViewModel: PlaybackViewModel

    @Mock
    private lateinit var playbackController: PlaybackController

    @Mock
    private lateinit var context: Context

    @Mock
    private lateinit var packageManager: PackageManager

    @Mock
    private lateinit var mockIntent: Intent

    private val metadataLiveData = MutableLiveData<MediaItemMetadata?>()
    private val playbackStateLiveData = MutableLiveData<PlaybackViewModel.PlaybackStateWrapper?>()
    private val playbackControllerLiveData = MutableLiveData<PlaybackController?>()
    private val progressLiveData = MutableLiveData<PlaybackProgress?>()
    private val primarySourceLiveData = MutableLiveData<MediaSource?>()
    private val queueLiveData = MutableLiveData<List<MediaItemMetadata>?>()
    private val hasQueueLiveData = MutableLiveData<Boolean?>()

    private lateinit var viewModel: MediaViewModel

    @Before
    fun setUp() {
        MockitoAnnotations.initMocks(this)

        `when`(playbackViewModel.metadata).thenReturn(metadataLiveData)
        `when`(playbackViewModel.playbackStateWrapper).thenReturn(playbackStateLiveData)
        `when`(playbackViewModel.playbackController).thenReturn(playbackControllerLiveData)
        `when`(playbackViewModel.progress).thenReturn(progressLiveData)
        `when`(playbackViewModel.mediaSource).thenReturn(primarySourceLiveData)
        `when`(playbackViewModel.getQueue()).thenReturn(queueLiveData)
        `when`(playbackViewModel.hasQueue()).thenReturn(hasQueueLiveData)

        viewModel = MediaViewModel(application, playbackViewModel)
    }

    @Test
    fun testMediaUiState_updatesOnMetadataChange() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val metadata = mockMetadata("Song Title", "Artist Name")
        metadataLiveData.value = metadata

        val expected = MediaUiState(
            title = "Song Title",
            subtitle = "Artist Name",
            isPlaying = false,
            canSkipNext = false,
            canSkipPrev = false,
            hasError = false,
            artworkRef = null,
            appIcon = null
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testMediaUiState_updatesOnPlaybackStateChange() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val state = mockPlaybackState(
            isPlaying = true,
            isSkipNextEnabled = true,
            isSkipPreviousEnabled = true,
            errorMessage = null
        )
        playbackStateLiveData.value = state

        val expected = MediaUiState(
            title = null,
            subtitle = null,
            isPlaying = true,
            canSkipNext = true,
            canSkipPrev = true,
            hasError = false,
            artworkRef = null,
            appIcon = null
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testPlayPause_executesPlay() {
        playbackControllerLiveData.value = playbackController
        val state = mockPlaybackState(isPlaying = false)
        playbackStateLiveData.value = state

        viewModel.playPause()

        verify(playbackController).play()
    }

    @Test
    fun testPlayPause_executesPause() {
        playbackControllerLiveData.value = playbackController
        val state = mockPlaybackState(isPlaying = true, mainAction = PlaybackViewModel.ACTION_PAUSE)
        playbackStateLiveData.value = state

        viewModel.playPause()

        verify(playbackController).pause()
    }

    @Test
    fun testPlayPause_executesStop() {
        playbackControllerLiveData.value = playbackController
        val state = mockPlaybackState(isPlaying = true, mainAction = PlaybackViewModel.ACTION_STOP)
        playbackStateLiveData.value = state

        viewModel.playPause()

        verify(playbackController).stop()
    }

    @Test
    fun testSkipNext() {
        playbackControllerLiveData.value = playbackController
        viewModel.skipNext()
        verify(playbackController).skipToNext()
    }

    @Test
    fun testSkipPrev() {
        playbackControllerLiveData.value = playbackController
        viewModel.skipPrev()
        verify(playbackController).skipToPrevious()
    }

    @Test
    fun testSeekTo() {
        playbackControllerLiveData.value = playbackController
        val progress = mockProgress(maxProgress = 100000L)
        progressLiveData.value = progress

        viewModel.seekTo(0.5)

        verify(playbackController).seekTo(50000L)
    }

    @Test
    fun testMediaUiState_customActionsFilteredAndLimited() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val actions = mutableListOf<PlaybackViewModel.RawCustomPlaybackAction>()

        // Add a standard action to be filtered
        val playExtras = org.mockito.Mockito.mock(Bundle::class.java)
        `when`(
            playExtras.getInt("androidx.media.utils.extras.CUSTOM_ACTION_ICON", 0)
        ).thenReturn(CommandButton.ICON_PLAY)
        val playAction = PlaybackViewModel.RawCustomPlaybackAction(
            CommandButton.ICON_PLAY,
            "package",
            "action_play",
            playExtras
        )
        actions.add(playAction)

        // Add 10 valid custom actions (only 9 should be kept)
        for (i in 0 until 10) {
            val validExtras = org.mockito.Mockito.mock(Bundle::class.java)
            `when`(
                validExtras.getInt("androidx.media.utils.extras.CUSTOM_ACTION_ICON", 0)
            ).thenReturn(100 + i)
            val validAction = PlaybackViewModel.RawCustomPlaybackAction(
                100 + i,
                "package",
                "action_$i",
                validExtras
            )
            actions.add(validAction)
        }

        val state = mockPlaybackState(customActions = actions)
        playbackStateLiveData.value = state

        val uiState = viewModel.mediaUiStateLiveData.value
        assertEquals(9, uiState?.customActions?.size)
    }

    @Test
    fun testDoCustomAction_executesAction() {
        playbackControllerLiveData.value = playbackController
        val extras = org.mockito.Mockito.mock(Bundle::class.java)
        val actionName = "com.test.ACTION"
        val action = PlaybackViewModel.RawCustomPlaybackAction(
            123,
            "package",
            actionName,
            extras
        )

        viewModel.doCustomAction(action)
        verify(playbackController).doCustomAction(actionName, extras)
    }

    @Test
    fun testMediaUiState_updatesOnQueueChange() {
        viewModel.mediaUiStateLiveData.observeForever(mockObserver())

        // 1. Non-empty queue -> hasQueue = true
        val queue = listOf(org.mockito.Mockito.mock(MediaItemMetadata::class.java))
        queueLiveData.value = queue
        assertEquals(true, viewModel.mediaUiStateLiveData.value?.hasQueue)

        // 2. Empty queue -> hasQueue = false (queue is empty)
        queueLiveData.value = emptyList()
        assertEquals(false, viewModel.mediaUiStateLiveData.value?.hasQueue)

        // 3. Null queue -> hasQueue = false (not supported)
        queueLiveData.value = null
        assertEquals(false, viewModel.mediaUiStateLiveData.value?.hasQueue)

        // 4. hasQueueLiveData emits true -> hasQueue = true
        hasQueueLiveData.value = true
        assertEquals(true, viewModel.mediaUiStateLiveData.value?.hasQueue)
    }

    @Test
    fun testMediaUiState_initialStatePrePopulatedFromPlaybackViewModel() {
        val state = mockPlaybackState(isPlaying = true)
        playbackStateLiveData.value = state
        hasQueueLiveData.value = true
        val mockSource = mock(MediaSource::class.java)
        primarySourceLiveData.value = mockSource

        val newViewModel = MediaViewModel(application, playbackViewModel)
        val observer = mockObserver<MediaUiState>()
        newViewModel.mediaUiStateLiveData.observeForever(observer)

        assertEquals(true, newViewModel.mediaUiStateLiveData.value?.isPlaying)
        assertEquals(true, newViewModel.mediaUiStateLiveData.value?.hasQueue)
        assertEquals(mockSource, newViewModel.mediaUiStateLiveData.value?.mediaSource)
    }

    @Test
    fun testMediaUiState_updatesOnCustomSkipActions() {
        val originalForward = PlaybackCardControllerUtilities.skipForwardStandardActions
        val originalBack = PlaybackCardControllerUtilities.skipBackStandardActions
        try {
            val nextIconId = 123
            val prevIconId = 456
            PlaybackCardControllerUtilities.skipForwardStandardActions = setOf(nextIconId)
            PlaybackCardControllerUtilities.skipBackStandardActions = setOf(prevIconId)

            val observer = mockObserver<MediaUiState>()
            viewModel.mediaUiStateLiveData.observeForever(observer)

            val nextActionName = "custom_skip_next"
            val prevActionName = "custom_skip_prev"

            val nextExtras = Bundle().apply {
                putInt("androidx.media3.session.EXTRAS_KEY_COMMAND_BUTTON_ICON_COMPAT", nextIconId)
            }
            val prevExtras = Bundle().apply {
                putInt("androidx.media3.session.EXTRAS_KEY_COMMAND_BUTTON_ICON_COMPAT", prevIconId)
            }

            val customNextAction = PlaybackViewModel.RawCustomPlaybackAction(
                nextIconId,
                "pkg",
                nextActionName,
                nextExtras
            )
            val customPrevAction = PlaybackViewModel.RawCustomPlaybackAction(
                prevIconId,
                "pkg",
                prevActionName,
                prevExtras
            )

            val state = mockPlaybackState(
                isPlaying = false,
                isSkipNextEnabled = false,
                isSkipPreviousEnabled = false,
                customActions = listOf(customNextAction, customPrevAction)
            )
            playbackStateLiveData.value = state

            val expected = MediaUiState(
                title = null,
                subtitle = null,
                isPlaying = false,
                canSkipNext = true,
                canSkipPrev = true,
                hasError = false,
                artworkRef = null,
                appIcon = null,
                customActions = emptyList(),
                hasQueue = false
            )
            verify(observer).onChanged(expected)

            val playbackController = org.mockito.Mockito.mock(PlaybackController::class.java)
            playbackControllerLiveData.value = playbackController

            viewModel.skipNext()
            verify(playbackController).doCustomAction(nextActionName, nextExtras)

            viewModel.skipPrev()
            verify(playbackController).doCustomAction(prevActionName, prevExtras)
        } finally {
            PlaybackCardControllerUtilities.skipForwardStandardActions = originalForward
            PlaybackCardControllerUtilities.skipBackStandardActions = originalBack
        }
    }

    // Helper functions
    private fun <T> mockObserver(): Observer<T> {
        @Suppress("UNCHECKED_CAST")
        return org.mockito.Mockito.mock(Observer::class.java) as Observer<T>
    }

    @Test
    fun testOpenMediaApp_launchesCurrentSource() {
        viewModel.mediaUiStateLiveData.observeForever(mockObserver())
        val ytmSource = org.mockito.Mockito.mock(MediaSource::class.java)
        `when`(ytmSource.packageName).thenReturn("com.google.android.apps.youtube.music")

        // Simulate YTM playing
        primarySourceLiveData.value = ytmSource
        metadataLiveData.value = mockMetadata("Song", "Artist")

        viewModel.openMediaApp(context)

        verify(ytmSource).launchActivity(
            org.mockito.ArgumentMatchers.eq(context),
            org.mockito.ArgumentMatchers.any()
        )
    }

    @Test
    fun testOpenMediaApp_launchesNewSourceImmediately() {
        viewModel.mediaUiStateLiveData.observeForever(mockObserver())
        val ytmSource = org.mockito.Mockito.mock(MediaSource::class.java)
        `when`(ytmSource.packageName).thenReturn("com.google.android.apps.youtube.music")

        val spotifySource = org.mockito.Mockito.mock(MediaSource::class.java)
        `when`(spotifySource.packageName).thenReturn("com.spotify.music")

        // 1. Simulate YTM playing
        primarySourceLiveData.value = ytmSource
        metadataLiveData.value = mockMetadata("Song", "Artist")

        // 2. Simulate opening Spotify (mediaSource updates)
        primarySourceLiveData.value = spotifySource

        // 3. Click control bar
        viewModel.openMediaApp(context)

        // It should launch Spotify because mediaSource has updated to Spotify
        verify(spotifySource).launchActivity(
            org.mockito.ArgumentMatchers.eq(context),
            org.mockito.ArgumentMatchers.any()
        )
    }

    private fun mockMetadata(title: String, subtitle: String): MediaItemMetadata {
        val metadata = org.mockito.Mockito.mock(MediaItemMetadata::class.java)
        `when`(metadata.title).thenReturn(title)
        `when`(metadata.subtitle).thenReturn(subtitle)
        return metadata
    }

    private fun mockPlaybackState(
        isPlaying: Boolean = false,
        isSkipNextEnabled: Boolean = false,
        isSkipPreviousEnabled: Boolean = false,
        errorMessage: String? = null,
        customActions: List<PlaybackViewModel.RawCustomPlaybackAction> = emptyList(),
        isSeekToEnabled: Boolean = true,
        mainAction: Int = if (isPlaying) {
            PlaybackViewModel.ACTION_PAUSE
        } else {
            PlaybackViewModel.ACTION_PLAY
        }
    ): PlaybackViewModel.PlaybackStateWrapper {
        val state = org.mockito.Mockito.mock(PlaybackViewModel.PlaybackStateWrapper::class.java)
        `when`(state.isPlaying).thenReturn(isPlaying)
        `when`(state.isSkipNextEnabled).thenReturn(isSkipNextEnabled)
        `when`(state.isSkipPreviousEnabled).thenReturn(isSkipPreviousEnabled)
        `when`(state.errorMessage).thenReturn(errorMessage)
        `when`(state.customActions).thenReturn(customActions)
        `when`(state.isSeekToEnabled).thenReturn(isSeekToEnabled)
        `when`(state.mainAction).thenReturn(mainAction)
        return state
    }

    @Test
    fun testMediaUiState_isSeekable_false_whenSeekDisabled() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val playbackState = mockPlaybackState(isSeekToEnabled = false)
        playbackStateLiveData.value = playbackState

        val expected = MediaUiState(
            title = null,
            subtitle = null,
            isPlaying = false,
            canSkipNext = false,
            canSkipPrev = false,
            hasError = false,
            artworkRef = null,
            appIcon = null,
            isSeekable = false
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testMediaUiState_updatesOnMediaSourceChange() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val mockSource = mock(MediaSource::class.java)
        val mockIcon = mock(Drawable::class.java)
        `when`(mockSource.icon).thenReturn(mockIcon)

        primarySourceLiveData.value = mockSource

        val expected = MediaUiState(
            title = null,
            subtitle = null,
            isPlaying = false,
            canSkipNext = false,
            canSkipPrev = false,
            hasError = false,
            artworkRef = null,
            appIcon = mockIcon,
            mediaSource = mockSource
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testMediaUiState_updatesOnMediaSourceChange_nullSource() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val mockSource = mock(MediaSource::class.java)
        primarySourceLiveData.value = mockSource
        clearInvocations(observer)

        primarySourceLiveData.value = null

        val expected = MediaUiState(
            title = null,
            subtitle = null,
            isPlaying = false,
            canSkipNext = false,
            canSkipPrev = false,
            hasError = false,
            artworkRef = null,
            appIcon = null,
            mediaSource = null
        )
        verify(observer).onChanged(expected)
    }

    private fun mockProgress(maxProgress: Long): PlaybackProgress {
        val progress = mock(PlaybackProgress::class.java)
        `when`(progress.maxProgress).thenReturn(maxProgress)
        return progress
    }
}
