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

import android.net.Uri
import android.telecom.Call
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.mockito.junit.MockitoJUnit
import org.mockito.junit.MockitoRule

@RunWith(AndroidJUnit4::class)
class AdaptiveDialerControlBarViewTest {

    @get:Rule
    val mockitoRule: MockitoRule = MockitoJUnit.rule()

    @Test
    fun testInitialization_doesNotInflateUntilMeasured() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialerView = AdaptiveDialerControlBarView(activity)
                assertNull(dialerView.findViewById<View>(R.id.caller_name))
            }
        }
    }

    @Test
    fun testOnMeasure_withPortraitDimensions_inflatesPortraitLayout() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_dialer_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val heightPx = 400
                val widthPx = (heightPx * (aspectRatioThreshold - 0.2f)).toInt()

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                assertNotNull(dialerView.findViewById<View>(R.id.buttons_container))
                assertNotNull(dialerView.findViewById<View>(R.id.caller_name))
                assertNull(dialerView.findViewById<View>(R.id.left_column))
            }
        }
    }

    @Test
    fun testOnMeasure_withLandscapeDimensions_inflatesLandscapeLayout() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_dialer_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val heightPx = 200
                val widthPx = (heightPx * (aspectRatioThreshold + 0.5f)).toInt()

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                assertNotNull(dialerView.findViewById<View>(R.id.buttons_container))
                assertNotNull(dialerView.findViewById<View>(R.id.left_column))
                assertNotNull(dialerView.findViewById<View>(R.id.profile_avatar))
            }
        }
    }

    @Test
    fun testProgressiveReflow_portrait_small() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val smallThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_dialer_portrait_small_height_threshold
                )
                val heightPx = (smallThresholdPx - 10 * density).toInt()
                val widthPx = 400

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val avatarView = dialerView.findViewById<View>(R.id.profile_avatar)
                assertNotNull(avatarView)
                assertEquals(View.GONE, avatarView.visibility)
            }
        }
    }

    @Test
    fun testProgressiveReflow_portrait_large() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val smallThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_dialer_portrait_small_height_threshold
                )
                val heightPx = (smallThresholdPx + 50 * density).toInt()
                val widthPx = 400

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val avatarView = dialerView.findViewById<View>(R.id.profile_avatar)
                assertNotNull(avatarView)
                assertEquals(View.VISIBLE, avatarView.visibility)
            }
        }
    }

    @Test
    fun testProgressiveReflow_landscape_narrow() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_dialer_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val narrowThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_dialer_landscape_narrow_width_threshold
                )
                val widthPx = (narrowThresholdPx - 10 * density).toInt()

                val widthDp = widthPx / density
                val heightDp = widthDp / (aspectRatioThreshold + 0.1f)
                val heightPx = (heightDp * density).toInt()

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val avatarView = dialerView.findViewById<View>(R.id.profile_avatar)
                assertNotNull(avatarView)
                assertEquals(View.GONE, avatarView.visibility)
            }
        }
    }

    @Test
    fun testProgressiveReflow_landscape_medium() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val ratioTypedVal = TypedValue()
                activity.resources.getValue(
                    R.dimen.control_bar_dialer_aspect_ratio_threshold,
                    ratioTypedVal,
                    true
                )
                val aspectRatioThreshold = ratioTypedVal.float

                val narrowThresholdPx = activity.resources.getDimension(
                    R.dimen.control_bar_dialer_landscape_narrow_width_threshold
                )
                val widthPx = (narrowThresholdPx + 50 * density).toInt()

                val widthDp = widthPx / density
                val heightDp = widthDp / (aspectRatioThreshold + 0.1f)
                val heightPx = (heightDp * density).toInt()

                dialerView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(widthPx, heightPx)
                activity.setContentView(dialerView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val avatarView = dialerView.findViewById<View>(R.id.profile_avatar)
                assertNotNull(avatarView)
                assertEquals(View.VISIBLE, avatarView.visibility)
            }
        }
    }

    @Test
    fun testDialerBinding_displaysCallerDetails_inPortrait() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            val uri = Uri.fromParts("tel", "5551234", null)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.handle).thenReturn(uri)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = false
                    )
                )

                val nameTextView = dialerControlBarView.findViewById<TextView>(R.id.caller_name)
                val numberTextView = dialerControlBarView.findViewById<TextView>(R.id.phone_number)
                val durationView = dialerControlBarView.findViewById<View>(R.id.call_duration)

                assertNotNull(nameTextView)
                assertEquals("Alice Smith", nameTextView.text.toString())
                assertEquals(View.VISIBLE, nameTextView.visibility)

                assertNotNull(numberTextView)
                assertEquals("555-1234", numberTextView.text.toString())
                assertEquals(View.VISIBLE, numberTextView.visibility)

                assertNotNull(durationView)
                assertEquals(View.VISIBLE, durationView.visibility)
            }
        }
    }

    @Test
    fun testDialerBinding_inactiveCallDuration_staysGone() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            val uri = Uri.fromParts("tel", "5551234", null)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.handle).thenReturn(uri)
            `when`(mockDetails.state).thenReturn(Call.STATE_DIALING)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Dialing...",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = false
                    )
                )

                val durationView = dialerControlBarView.findViewById<View>(R.id.call_duration)
                assertNotNull(durationView)
                assertEquals(View.GONE, durationView.visibility)
            }
        }
    }

    @Test
    fun testDialerBinding_displaysCallerDetails_inLandscape() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(800, 300)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            val uri = Uri.fromParts("tel", "5551234", null)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.handle).thenReturn(uri)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Bob Jones",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = false
                    )
                )

                val nameTextView = dialerControlBarView.findViewById<TextView>(R.id.caller_name)
                val numberTextView = dialerControlBarView.findViewById<TextView>(R.id.phone_number)

                assertNotNull(nameTextView)
                assertEquals("Bob Jones", nameTextView.text.toString())
                assertEquals(View.VISIBLE, nameTextView.visibility)

                assertNotNull(numberTextView)
                assertEquals("555-1234", numberTextView.text.toString())
                assertEquals(View.VISIBLE, numberTextView.visibility)
            }
        }
    }

    @Test
    fun testDialerBinding_selfManagedCall_disablesDialpad() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = true
                    )
                )

                val dialpadButton = dialerControlBarView.findViewById<View>(R.id.button_dialpad)
                assertNotNull(dialpadButton)
                assertFalse(dialpadButton.isEnabled)
            }
        }
    }

    @Test
    fun testDialerBinding_standardCall_enablesDialpad() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = false
                    )
                )

                val dialpadButton = dialerControlBarView.findViewById<View>(R.id.button_dialpad)
                assertNotNull(dialpadButton)
                assertTrue(dialpadButton.isEnabled)
            }
        }
    }

    @Test
    fun testDialerButtons_hangUpHasDynamicConstraintsAndSecondaryAreConfigured() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            scenario.onActivity {
                val hangUpButton = dialerControlBarView.findViewById<View>(R.id.button_hang_up)
                val muteButton = dialerControlBarView.findViewById<View>(R.id.button_mute)
                val dialpadButton = dialerControlBarView.findViewById<View>(R.id.button_dialpad)

                assertNotNull(hangUpButton)
                assertNotNull(muteButton)
                assertNotNull(dialpadButton)

                val hangUpParams = hangUpButton.layoutParams as ConstraintLayout.LayoutParams
                assertEquals(0, hangUpParams.width)
                assertEquals(1f, hangUpParams.horizontalWeight, 0.001f)

                val expectedSecondarySize = dialerControlBarView.resources.getDimensionPixelSize(
                    R.dimen.control_bar_dialer_secondary_button_size
                )
                assertEquals(expectedSecondarySize, muteButton.layoutParams.width)
                assertEquals(expectedSecondarySize, muteButton.layoutParams.height)
                assertEquals(expectedSecondarySize, dialpadButton.layoutParams.width)
                assertEquals(expectedSecondarySize, dialpadButton.layoutParams.height)
            }
        }
    }

    @Test
    fun testStatePreservation_acrossLayoutSwitches() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(400, 500)
                activity.setContentView(dialerControlBarView, params)
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Charlie Brown",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = false
                    )
                )
                dialerControlBarView.setCallAudioState(isMuted = true)
            }

            // Switch to landscape layout
            scenario.onActivity {
                val params = dialerControlBarView.layoutParams
                params.width = 800
                params.height = 300
                dialerControlBarView.layoutParams = params
                dialerControlBarView.requestLayout()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()

            // Verify state is preserved in the newly inflated landscape layout
            scenario.onActivity {
                val nameTextView = dialerControlBarView.findViewById<TextView>(R.id.caller_name)
                val muteButton = dialerControlBarView.findViewById<View>(R.id.button_mute)

                assertNotNull(nameTextView)
                assertEquals("Charlie Brown", nameTextView.text.toString())
                assertTrue(dialerControlBarView.isMuted)
                assertTrue(muteButton.isSelected)
            }
        }
    }

    @Test
    fun testExtremelySmallDimensions_doesNotThrowMeasureException() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(10, 10)
                activity.setContentView(dialerControlBarView, params)
                assertNotNull(dialerControlBarView)
            }
        }
    }

    @Test
    fun testDialerBinding_muteSupportedFalse_disablesMuteButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(dialerControlBarView, params)
            }

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = true,
                        isMuteSupported = false
                    )
                )
            }

            scenario.onActivity {
                val muteButton = dialerControlBarView.findViewById<View>(R.id.button_mute)
                assertNotNull(muteButton)
                assertFalse(muteButton.isEnabled)
            }
        }
    }

    @Test
    fun testDialerBinding_muteSupportedTrue_enablesMuteButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(dialerControlBarView, params)
            }

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(
                    DialerUiState(
                        name = "Alice Smith",
                        status = "Ongoing Call",
                        avatar = null,
                        call = mockCall,
                        isSelfManaged = true,
                        isMuteSupported = true
                    )
                )
            }

            scenario.onActivity {
                val muteButton = dialerControlBarView.findViewById<View>(R.id.button_mute)
                assertNotNull(muteButton)
                assertTrue(muteButton.isEnabled)
            }
        }
    }

    private class TestLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = Lifecycle.State.RESUMED
        }

        override val lifecycle: Lifecycle
            get() = registry
    }
}
