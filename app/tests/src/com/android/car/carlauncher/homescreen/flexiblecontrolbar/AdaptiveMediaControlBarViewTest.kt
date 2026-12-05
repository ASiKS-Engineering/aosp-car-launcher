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

import android.util.TypedValue
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarPanel
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class AdaptiveMediaControlBarViewTest {

    @Test
    fun testInitialization_doesNotInflateUntilMeasured() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val mediaView = AdaptiveMediaControlBarView(activity)
                assertNull(mediaView.findViewById<View>(R.id.title))
            }
        }
    }

    @Test
    fun testOnMeasure_withPortraitDimensions_inflatesPortraitLayout() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val heightPx = 400
                val widthPx = (heightPx * (aspectRatioThreshold - 0.2f)).toInt()

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                assertNotNull(mediaView.findViewById<View>(R.id.play_pause_button))
                assertNotNull(mediaView.findViewById<View>(R.id.title))
                assertNull(mediaView.findViewById<View>(R.id.left_column))
            }
        }
    }

    @Test
    fun testOnMeasure_withLandscapeDimensions_inflatesLandscapeLayout() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val heightPx = 200
                val widthPx = (heightPx * (aspectRatioThreshold + 0.5f)).toInt()

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                assertNotNull(additionalControls)
                assertNotNull(mediaView.findViewById<View>(R.id.left_column))
            }
        }
    }

    @Test
    fun testProgressiveReflow_portrait_small() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val smallThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_small_height_threshold
                )
                val heightPx = (smallThresholdPx - 10 * density).toInt()
                val widthPx = 400

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.GONE, albumArt?.visibility)
                assertEquals(View.GONE, additionalControls?.visibility)
                assertEquals(false, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testProgressiveReflow_portrait_medium() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val smallThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_small_height_threshold
                )
                val mediumThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_medium_height_threshold
                )
                val heightPx = ((smallThresholdPx + mediumThresholdPx) / 2).toInt()
                val widthPx = 400

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.VISIBLE, albumArt?.visibility)
                assertEquals(View.GONE, additionalControls?.visibility)
                assertEquals(true, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testProgressiveReflow_portrait_large() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val mediumThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_medium_height_threshold
                )
                val heightPx = (mediumThresholdPx + 50 * density).toInt()
                val widthPx = 400

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.VISIBLE, albumArt?.visibility)
                assertEquals(View.VISIBLE, additionalControls?.visibility)
                assertEquals(true, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testProgressiveReflow_landscape_narrow() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val narrowThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_landscape_narrow_width_threshold
                )
                val widthPx = (narrowThresholdPx - 10 * density).toInt()

                // Choose height to guarantee Landscape aspect ratio >= threshold
                val widthDp = widthPx / density
                val heightDp = widthDp / (aspectRatioThreshold + 0.1f)
                val heightPx = (heightDp * density).toInt()

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.GONE, albumArt?.visibility)
                assertEquals(View.GONE, additionalControls?.visibility)
                assertEquals(false, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testProgressiveReflow_landscape_medium() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val narrowThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_landscape_narrow_width_threshold
                )
                val mediumThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_landscape_medium_width_threshold
                )
                val widthPx = ((narrowThresholdPx + mediumThresholdPx) / 2).toInt()

                // Choose height to guarantee Landscape aspect ratio >= threshold
                val widthDp = widthPx / density
                val heightDp = widthDp / (aspectRatioThreshold + 0.1f)
                val heightPx = (heightDp * density).toInt()

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.VISIBLE, albumArt?.visibility)
                assertEquals(View.GONE, additionalControls?.visibility)
                assertEquals(true, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testProgressiveReflow_landscape_large() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val mediumThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_landscape_medium_width_threshold
                )
                val widthPx = (mediumThresholdPx + 50 * density).toInt()

                // Choose height to guarantee Landscape aspect ratio >= threshold
                val widthDp = widthPx / density
                val heightDp = widthDp / (aspectRatioThreshold + 0.1f)
                val heightPx = (heightDp * density).toInt()

                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val albumArt = mediaView.findViewById<View>(R.id.album_art)
                val additionalControls = mediaView.findViewById<View>(R.id.additional_controls)
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)

                assertEquals(View.VISIBLE, albumArt?.visibility)
                assertEquals(View.VISIBLE, additionalControls?.visibility)
                assertEquals(true, seekbar?.isInteractive)
            }
        }
    }

    @Test
    fun testSetMediaUiState_updatesMetadata() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null
                )
                mediaView.setMediaUiState(state)
            }

            scenario.onActivity {
                val titleView = mediaView.findViewById<TextView>(R.id.title)
                val subtitleView = mediaView.findViewById<TextView>(R.id.subtitle)

                assertEquals("Test Song", titleView.text.toString())
                assertEquals("Test Artist", subtitleView.text.toString())
            }
        }
    }

    @Test
    fun testSetMediaUiState_updatesButtonEnablementAndAlpha() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = false,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null
                )
                mediaView.setMediaUiState(state)

                val skipNextBtn = mediaView.findViewById<View>(R.id.playback_action_id2)
                val skipPrevBtn = mediaView.findViewById<View>(R.id.playback_action_id1)

                assertEquals(false, skipNextBtn.isEnabled)
                assertEquals(
                    mediaView.resources.getFloat(R.dimen.control_bar_disabled_button_alpha),
                    skipNextBtn.alpha,
                    0.01f
                )

                assertEquals(true, skipPrevBtn.isEnabled)
                assertEquals(
                    mediaView.resources.getFloat(R.dimen.control_bar_enabled_button_alpha),
                    skipPrevBtn.alpha,
                    0.01f
                )
            }
        }
    }

    @Test
    fun testSetMediaUiState_updatesQueueButtonEnablementAndAlpha() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val density = activity.resources.displayMetrics.density
                val mediumThreshold = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_medium_height_threshold
                )
                val heightPx = (mediumThreshold + 100 * density).toInt()
                val params = FrameLayout.LayoutParams(400, heightPx)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            // 1. Set state with queue
            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    hasQueue = true
                )
                mediaView.setMediaUiState(state)
            }
            scenario.onActivity {
                val queueBtn = mediaView.findViewById<View>(R.id.queue_button)
                assertEquals(true, queueBtn.isEnabled)
                assertEquals(1.0f, queueBtn.alpha, 0.01f)
            }

            // 2. Set state without queue
            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    hasQueue = false
                )
                mediaView.setMediaUiState(state)
            }
            scenario.onActivity {
                val queueBtn = mediaView.findViewById<View>(R.id.queue_button)
                assertEquals(false, queueBtn.isEnabled)
                assertEquals(
                    mediaView.resources.getFloat(R.dimen.control_bar_disabled_button_alpha),
                    queueBtn.alpha,
                    0.01f
                )
            }
        }
    }

    @Test
    fun testSetMediaUiState_updatesOverflowButtonEnablementAndAlpha() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val density = activity.resources.displayMetrics.density
                val mediumThreshold = activity.resources.getDimension(
                    R.dimen.control_bar_portrait_medium_height_threshold
                )
                val heightPx = (mediumThreshold + 100 * density).toInt()
                val params = FrameLayout.LayoutParams(400, heightPx)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            // 1. Set state with custom actions -> overflow button enabled
            scenario.onActivity {
                val action = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    customActions = listOf(action)
                )
                mediaView.setMediaUiState(state)

                val overflowBtn = mediaView.findViewById<View>(R.id.overflow_button)
                assertEquals(true, overflowBtn.isEnabled)
                assertEquals(1.0f, overflowBtn.alpha, 0.01f)
            }

            // 2. Set state without custom actions -> overflow button disabled & greyed out
            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    customActions = emptyList()
                )
                mediaView.setMediaUiState(state)

                val overflowBtn = mediaView.findViewById<View>(R.id.overflow_button)
                assertEquals(false, overflowBtn.isEnabled)
                assertEquals(
                    mediaView.resources.getFloat(R.dimen.control_bar_disabled_button_alpha),
                    overflowBtn.alpha,
                    0.01f
                )
            }
        }
    }

    @Test
    fun testSetMediaUiState_nonSeekable_makesSeekBarNonInteractive() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(600, 300)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Track Title",
                    subtitle = "Artist Name",
                    isPlaying = true,
                    canSkipNext = false,
                    canSkipPrev = false,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    isSeekable = false
                )
                mediaView.setMediaUiState(state)

                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)
                assertEquals(View.VISIBLE, seekbar.visibility)
                assertEquals(false, seekbar.isInteractive)
                seekbar.isPlaying = false
            }
        }
    }

    @Test
    fun testSetMediaProgress_noTime_hidesSeekBar() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(600, 300)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val progress = mock(PlaybackProgress::class.java)
                `when`(progress.hasTime()).thenReturn(false)
                mediaView.setMediaProgress(progress)
            }

            scenario.onActivity {
                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)
                assertEquals(View.INVISIBLE, seekbar.visibility)
            }
        }
    }

    @Test
    fun testSetMediaUiState_loadsArtworkViaMediaSource() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(600, 300)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockSource = mock(MediaSource::class.java)
            val mockArtworkRef = mock(MediaItemMetadata.ArtworkRef::class.java)

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = mockArtworkRef,
                    appIcon = null,
                    mediaSource = mockSource
                )
                mediaView.setMediaUiState(state)
            }

            verify(mockSource).loadImage(
                any(),
                any(),
                eq(mockArtworkRef)
            )
        }
    }

    @Test
    fun testSetMediaUiState_nullMediaSource_handlesGracefully() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(600, 300)
                activity.setContentView(mediaView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null,
                    mediaSource = null
                )
                mediaView.setMediaUiState(state)
            }
        }
    }

    @Test
    fun testRegisterAuxiliaryPanel_retainsAcrossLayoutReflow() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView
            val customPanel = mock(ControlBarPanel::class.java)

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val ratioThreshold = mediaView.resources.getFloat(
                    R.dimen.control_bar_aspect_ratio_threshold
                )
                val heightPx = 400
                val portraitWidth = (heightPx * (ratioThreshold * 0.5f)).toInt()
                val params = FrameLayout.LayoutParams(portraitWidth, heightPx)
                activity.setContentView(mediaView, params)
                mediaView.registerAuxiliaryPanel(customPanel)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val additionalControlsView = mediaView.getAdditionalControlsView()
                assertNotNull(additionalControlsView)
                assertTrue(additionalControlsView!!.panelControllers.contains(customPanel))

                val heightPx = 400
                val ratioThreshold = mediaView.resources.getFloat(
                    R.dimen.control_bar_aspect_ratio_threshold
                )
                val landscapeWidth = (heightPx * (ratioThreshold * 2.0f)).toInt()
                mediaView.measure(
                    View.MeasureSpec.makeMeasureSpec(landscapeWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
                )
                mediaView.layout(0, 0, landscapeWidth, heightPx)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val newAdditionalControlsView = mediaView.getAdditionalControlsView()
                assertNotNull(newAdditionalControlsView)
                assertTrue(newAdditionalControlsView!!.panelControllers.contains(customPanel))
            }
        }
    }

    @Test
    fun testUnregisterAuxiliaryPanel_notReRegisteredAcrossLayoutReflow() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView
            val customPanel = mock(ControlBarPanel::class.java)

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val ratioThreshold = mediaView.resources.getFloat(
                    R.dimen.control_bar_aspect_ratio_threshold
                )
                val heightPx = 400
                val portraitWidth = (heightPx * (ratioThreshold * 0.5f)).toInt()
                val params = FrameLayout.LayoutParams(portraitWidth, heightPx)
                activity.setContentView(mediaView, params)
                mediaView.registerAuxiliaryPanel(customPanel)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val additionalControlsView = mediaView.getAdditionalControlsView()
                assertNotNull(additionalControlsView)
                assertTrue(additionalControlsView!!.panelControllers.contains(customPanel))

                mediaView.unregisterAuxiliaryPanel(customPanel)
                assertFalse(additionalControlsView.panelControllers.contains(customPanel))

                val heightPx = 400
                val ratioThreshold = mediaView.resources.getFloat(
                    R.dimen.control_bar_aspect_ratio_threshold
                )
                val landscapeWidth = (heightPx * (ratioThreshold * 2.0f)).toInt()
                mediaView.measure(
                    View.MeasureSpec.makeMeasureSpec(landscapeWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
                )
                mediaView.layout(0, 0, landscapeWidth, heightPx)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val newAdditionalControlsView = mediaView.getAdditionalControlsView()
                assertNotNull(newAdditionalControlsView)
                assertFalse(newAdditionalControlsView!!.panelControllers.contains(customPanel))
            }
        }
    }

    @Test
    fun testSetMediaUiState_isPlaying_updatesSeekBarIsPlaying() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView

            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                val params = FrameLayout.LayoutParams(600, 300)
                activity.setContentView(mediaView, params)
            }

            scenario.onActivity {
                val state = MediaUiState(
                    title = "Title",
                    subtitle = "Artist",
                    isPlaying = true,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null
                )
                mediaView.setMediaUiState(state)

                val seekbar = mediaView.findViewById<ResponsiveSeekBar>(R.id.playback_seek_bar)
                assertEquals(true, seekbar.isPlaying)
                seekbar.isPlaying = false
            }
        }
    }

    @Test
    fun testAdjustPortraitLayout_withExtremeDimensions_handlesNegativeUsableSpaceSafely() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var mediaView: AdaptiveMediaControlBarView
            scenario.onActivity { activity ->
                mediaView = AdaptiveMediaControlBarView(activity)
                // Attach with 1x1 px bounds where layout margins exceed container bounds
                val params = FrameLayout.LayoutParams(1, 1)
                activity.setContentView(mediaView, params)
            }
            scenario.onActivity {
                // Verify view measured and inflated without throwing IllegalArgumentException
                assertNotNull(mediaView.findViewById<View>(R.id.title))
            }
        }
    }
}
