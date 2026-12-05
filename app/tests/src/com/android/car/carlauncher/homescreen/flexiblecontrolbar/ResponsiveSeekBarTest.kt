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

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.SeekBar
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.anyBoolean
import org.mockito.Mockito.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class ResponsiveSeekBarTest {

    @Test
    fun testInitialization_defaultsToInteractive() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                assertTrue(responsiveSeekBar.isInteractive)
                assertTrue(responsiveSeekBar.seekBar.isEnabled)
                assertTrue(responsiveSeekBar.seekBar.splitTrack)
                assertNotNull(responsiveSeekBar.seekBar.thumb)
                assertEquals(ALPHA_OPAQUE, responsiveSeekBar.seekBar.thumb?.alpha)
                assertEquals(0, responsiveSeekBar.seekBar.thumbOffset)
            }
        }
    }

    @Test
    fun testSetIsInteractive_false_disablesSeekBarAndClearsThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = false

                assertFalse(responsiveSeekBar.isInteractive)
                assertFalse(responsiveSeekBar.seekBar.isEnabled)
                assertFalse(responsiveSeekBar.seekBar.splitTrack)
                assertEquals(ALPHA_TRANSPARENT, responsiveSeekBar.seekBar.thumb?.alpha)
            }
        }
    }

    @Test
    fun testSetIsInteractive_true_enablesSeekBarAndRestoresThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = false
                responsiveSeekBar.isInteractive = true

                assertTrue(responsiveSeekBar.isInteractive)
                assertTrue(responsiveSeekBar.seekBar.isEnabled)
                assertTrue(responsiveSeekBar.seekBar.splitTrack)
                assertNotNull(responsiveSeekBar.seekBar.thumb)
                assertEquals(ALPHA_OPAQUE, responsiveSeekBar.seekBar.thumb?.alpha)
                assertEquals(0, responsiveSeekBar.seekBar.thumbOffset)
            }
        }
    }

    @Test
    fun testOnMeasure_widthBelowThreshold_hidesTimer() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val thresholdPx = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_seekbar_timer_width_threshold
                )
                val testWidth = thresholdPx - MEASURE_WIDTH_OFFSET
                val testHeight = MEASURE_HEIGHT

                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    testWidth,
                    View.MeasureSpec.EXACTLY
                )
                val heightSpec = View.MeasureSpec.makeMeasureSpec(
                    testHeight,
                    View.MeasureSpec.EXACTLY
                )

                responsiveSeekBar.measure(widthSpec, heightSpec)

                assertEquals(View.GONE, responsiveSeekBar.timerText.visibility)
            }
        }
    }

    @Test
    fun testOnMeasure_widthAboveThreshold_showsTimer() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val thresholdPx = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_seekbar_timer_width_threshold
                )
                val testWidth = thresholdPx + MEASURE_WIDTH_OFFSET
                val testHeight = MEASURE_HEIGHT

                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    testWidth,
                    View.MeasureSpec.EXACTLY
                )
                val heightSpec = View.MeasureSpec.makeMeasureSpec(
                    testHeight,
                    View.MeasureSpec.EXACTLY
                )

                responsiveSeekBar.measure(widthSpec, heightSpec)

                assertEquals(View.VISIBLE, responsiveSeekBar.timerText.visibility)
            }
        }
    }

    @Test
    fun testUpdateProgress_updatesSeekBarAndTimerText() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val playbackProgress = mock(PlaybackProgress::class.java)
                `when`(playbackProgress.progressFraction).thenReturn(TEST_FRACTION_MID)
                `when`(playbackProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                // Force timerText to be visible so it gets updated
                responsiveSeekBar.timerText.visibility = View.VISIBLE

                responsiveSeekBar.updateProgress(playbackProgress)

                val expectedProgress = (responsiveSeekBar.seekBar.max * TEST_FRACTION_MID).toInt()
                assertEquals(expectedProgress, responsiveSeekBar.seekBar.progress)
                assertEquals("1:30 / 3:20", responsiveSeekBar.timerText.text.toString())
                assertEquals(
                    "1:30 / 3:20",
                    responsiveSeekBar.seekBar.contentDescription.toString()
                )
            }
        }
    }

    @Test
    fun testInitialization_hasSquigglyProgress() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                assertNotNull(responsiveSeekBar.squigglyProgress)
                assertEquals(
                    responsiveSeekBar.squigglyProgress,
                    responsiveSeekBar.seekBar.progressDrawable
                )
            }
        }
    }

    @Test
    fun testSetIsPlaying_true_enablesWaveAnimation() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = true
                responsiveSeekBar.isPlaying = true

                assertTrue(responsiveSeekBar.isPlaying)
                assertTrue(responsiveSeekBar.squigglyProgress.animate)
            }
        }
    }

    @Test
    fun testSetIsPlaying_false_disablesWaveAnimation() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = true
                responsiveSeekBar.isPlaying = true
                responsiveSeekBar.isPlaying = false

                assertFalse(responsiveSeekBar.isPlaying)
                assertFalse(responsiveSeekBar.squigglyProgress.animate)
            }
        }
    }

    @Test
    fun testSetIsInteractive_false_enablesTransitionAndHidesThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isPlaying = true
                responsiveSeekBar.isInteractive = false

                assertFalse(responsiveSeekBar.isInteractive)
                assertFalse(responsiveSeekBar.seekBar.isEnabled)
                assertEquals(ALPHA_TRANSPARENT, responsiveSeekBar.seekBar.thumb?.alpha)
                assertTrue(responsiveSeekBar.squigglyProgress.transitionEnabled)
                assertTrue(responsiveSeekBar.squigglyProgress.animate)
            }
        }
    }

    @Test
    fun testUpdateProgress_ignoredWhileTrackingTouch() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val initialProgress = mock(PlaybackProgress::class.java)
                `when`(initialProgress.progressFraction).thenReturn(TEST_FRACTION_MID_LOW)
                `when`(initialProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                responsiveSeekBar.updateProgress(initialProgress)
                assertEquals(TEST_PROGRESS_MID_LOW, responsiveSeekBar.seekBar.progress)

                // Trigger touch start and drag movement on the internal seek bar
                val motionEventDown = MotionEvent.obtain(
                    0L,
                    0L,
                    MotionEvent.ACTION_DOWN,
                    100f,
                    10f,
                    0
                )
                val motionEventMove = MotionEvent.obtain(
                    0L,
                    10L,
                    MotionEvent.ACTION_MOVE,
                    120f,
                    10f,
                    0
                )
                responsiveSeekBar.seekBar.dispatchTouchEvent(motionEventDown)
                responsiveSeekBar.seekBar.dispatchTouchEvent(motionEventMove)

                // While tracking, user drags thumb to target progress
                responsiveSeekBar.seekBar.progress = TEST_PROGRESS_HIGH

                // Background update arrives during active drag
                val backgroundProgress = mock(PlaybackProgress::class.java)
                `when`(backgroundProgress.progressFraction).thenReturn(TEST_FRACTION_BACKGROUND)
                `when`(backgroundProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                responsiveSeekBar.updateProgress(backgroundProgress)

                // Verify that seekBar.progress was not overwritten by the background update
                assertEquals(TEST_PROGRESS_HIGH, responsiveSeekBar.seekBar.progress)

                motionEventDown.recycle()
                motionEventMove.recycle()
            }
        }
    }

    @Test
    fun testOnProgressChanged_fromUser_updatesTimerTextDynamically() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val initialProgress = mock(PlaybackProgress::class.java)
                `when`(initialProgress.progressFraction).thenReturn(0.0)
                `when`(initialProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                responsiveSeekBar.updateProgress(initialProgress)

                // User scrubs to 50%
                val motionEventDown = MotionEvent.obtain(
                    0L,
                    0L,
                    MotionEvent.ACTION_DOWN,
                    50f,
                    10f,
                    0
                )
                responsiveSeekBar.seekBar.dispatchTouchEvent(motionEventDown)
                responsiveSeekBar.seekBar.progress = TEST_PROGRESS_MID

                // Verify dynamic text calculation with M:SS format
                assertEquals("1:40 / 3:20", responsiveSeekBar.timerText.text.toString())

                motionEventDown.recycle()
            }
        }
    }

    @Test
    fun testOnProgressChanged_fromUser_handlesDurationsLongerThanOneHour() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val initialProgress = mock(PlaybackProgress::class.java)
                `when`(initialProgress.progressFraction).thenReturn(0.0)
                `when`(initialProgress.maxProgress).thenReturn(TEST_DURATION_LONG_MS)

                responsiveSeekBar.updateProgress(initialProgress)

                // User scrubs to 50%
                val motionEventDown = MotionEvent.obtain(
                    0L,
                    0L,
                    MotionEvent.ACTION_DOWN,
                    50f,
                    10f,
                    0
                )
                responsiveSeekBar.seekBar.dispatchTouchEvent(motionEventDown)
                responsiveSeekBar.seekBar.progress = TEST_PROGRESS_MID

                // Verify dynamic text calculation with hours structure (0:45:00 / 1:30:00)
                assertEquals("0:45:00 / 1:30:00", responsiveSeekBar.timerText.text.toString())
                assertEquals(
                    "0:00:00 / 1:30:00",
                    responsiveSeekBar.seekBar.contentDescription.toString()
                )

                motionEventDown.recycle()
            }
        }
    }

    @Test
    fun testUpdateProgress_rotarySeekDebounceAndExpiration() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                var fakeTime = 0L
                responsiveSeekBar.timeProvider = { fakeTime }

                val initialProgress = mock(PlaybackProgress::class.java)
                `when`(initialProgress.progressFraction).thenReturn(TEST_FRACTION_LOW)
                `when`(initialProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                responsiveSeekBar.updateProgress(initialProgress)
                assertEquals(TEST_PROGRESS_START, responsiveSeekBar.seekBar.progress)

                // Simulate rotary seek at t = 100ms
                fakeTime = TEST_TIME_START_MS
                responsiveSeekBar.seekBar.dispatchKeyEvent(
                    KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
                )
                val keyIncrement = responsiveSeekBar.seekBar.keyProgressIncrement
                val expectedProgress = TEST_PROGRESS_START + keyIncrement
                assertEquals(expectedProgress, responsiveSeekBar.seekBar.progress)

                // Background update arrives within debounce window
                fakeTime = TEST_TIME_DEBOUNCE_ACTIVE_MS
                val backgroundProgress = mock(PlaybackProgress::class.java)
                `when`(backgroundProgress.progressFraction).thenReturn(TEST_FRACTION_BACKGROUND)
                `when`(backgroundProgress.maxProgress).thenReturn(TEST_DURATION_MS)

                responsiveSeekBar.updateProgress(backgroundProgress)
                // Verify background update is ignored
                assertEquals(expectedProgress, responsiveSeekBar.seekBar.progress)

                // Background update arrives after debounce window expired
                fakeTime = TEST_TIME_DEBOUNCE_EXPIRED_MS
                responsiveSeekBar.updateProgress(backgroundProgress)
                // Verify background update is now accepted
                assertEquals(TEST_PROGRESS_BACKGROUND, responsiveSeekBar.seekBar.progress)
            }
        }
    }

    @Test
    fun testUpdateProgress_clampsInvalidFractions() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val progress = mock(PlaybackProgress::class.java)
                `when`(progress.maxProgress).thenReturn(TEST_DURATION_SHORT_MS)

                // Test negative fraction clamping
                `when`(progress.progressFraction).thenReturn(TEST_FRACTION_NEGATIVE)
                responsiveSeekBar.updateProgress(progress)
                assertEquals(0, responsiveSeekBar.seekBar.progress)

                // Test fraction > 1.0 clamping
                `when`(progress.progressFraction).thenReturn(TEST_FRACTION_EXCEEDED)
                responsiveSeekBar.updateProgress(progress)
                assertEquals(responsiveSeekBar.seekBar.max, responsiveSeekBar.seekBar.progress)
            }
        }
    }

    @Test
    fun testLayoutProperties_disableClipping() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                assertFalse(responsiveSeekBar.clipChildren)
                assertFalse(responsiveSeekBar.clipToPadding)
            }
        }
    }

    @Test
    fun testSetOnSeekBarChangeListener_proxiesCallbacks() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val mockListener = mock(SeekBar.OnSeekBarChangeListener::class.java)
                responsiveSeekBar.setOnSeekBarChangeListener(mockListener)

                // Trigger progress change on the internal seek bar
                responsiveSeekBar.seekBar.progress = TEST_PROGRESS_MID

                // Verify the external listener was notified with matching parameters
                verify(mockListener).onProgressChanged(
                    eq(responsiveSeekBar.seekBar),
                    eq(TEST_PROGRESS_MID),
                    anyBoolean()
                )
            }
        }
    }

    @Test
    fun testScrubbing_withZeroDuration_doesNotUpdateText() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val initialText = responsiveSeekBar.timerText.text.toString()

                // Simulate user interaction with zero duration
                responsiveSeekBar.seekBar.progress = TEST_PROGRESS_MID

                // Verify timerText was not updated
                assertEquals(initialText, responsiveSeekBar.timerText.text.toString())
            }
        }
    }

    @Test
    fun testThumbWidth_synchronizedWithSeekBarThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val expectedWidth = (responsiveSeekBar.seekBar.thumb?.intrinsicWidth ?: 0)
                    .coerceAtLeast(0)
                    .toFloat()
                assertEquals(
                    expectedWidth,
                    responsiveSeekBar.squigglyProgress.thumbWidth,
                    0.001f
                )

                // Toggle interactivity and verify synchronization
                responsiveSeekBar.isInteractive = false
                assertEquals(
                    expectedWidth,
                    responsiveSeekBar.squigglyProgress.thumbWidth,
                    0.001f
                )

                responsiveSeekBar.isInteractive = true
                assertEquals(
                    expectedWidth,
                    responsiveSeekBar.squigglyProgress.thumbWidth,
                    0.001f
                )
            }
        }
    }

    companion object {
        private const val ALPHA_OPAQUE = 255
        private const val ALPHA_TRANSPARENT = 0
        private const val MEASURE_WIDTH_OFFSET = 10
        private const val MEASURE_HEIGHT = 100
        private const val TEST_DURATION_MS = 200_000L
        private const val TEST_DURATION_LONG_MS = 5_400_000L
        private const val TEST_DURATION_SHORT_MS = 100_000L
        private const val TEST_FRACTION_MID = 0.45
        private const val TEST_FRACTION_LOW = 0.10
        private const val TEST_FRACTION_MID_LOW = 0.20
        private const val TEST_FRACTION_BACKGROUND = 0.25
        private const val TEST_FRACTION_NEGATIVE = -0.5
        private const val TEST_FRACTION_EXCEEDED = 1.5
        private const val TEST_PROGRESS_START = 100
        private const val TEST_PROGRESS_MID_LOW = 200
        private const val TEST_PROGRESS_MID = 500
        private const val TEST_PROGRESS_HIGH = 800
        private const val TEST_PROGRESS_BACKGROUND = 250
        private const val TEST_TIME_START_MS = 100L
        private const val TEST_TIME_DEBOUNCE_ACTIVE_MS = 200L
        private const val TEST_TIME_DEBOUNCE_EXPIRED_MS = 600L
    }
}
