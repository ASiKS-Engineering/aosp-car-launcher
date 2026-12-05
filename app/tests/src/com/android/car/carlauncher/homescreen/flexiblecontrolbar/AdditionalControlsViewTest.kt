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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.MutableLiveData
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarPanel
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.MediaDataConsumerPanel
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class AdditionalControlsViewTest {

    private class TestCustomPanel(
        override val panelId: Int = View.generateViewId(),
        override val toggleButtonId: Int = R.id.overflow_button,
        override val containerViewId: Int = R.id.overflow_container
    ) : ControlBarPanel {
        override var isEnabled: Boolean = true
        override var onCloseRequested: (() -> Unit)? = null
        override var onContentUpdatedWhileOpen: (() -> Unit)? = null
        var closed = false

        override fun bindToggleButton(rootView: View) {}
        override fun getTargetSizePx(
            context: Context,
            totalWidth: Int,
            totalHeight: Int,
            isPortrait: Boolean
        ): Int = 0

        override fun onPanelOpened(
            context: Context,
            container: View,
            isPortrait: Boolean
        ) {}
        override fun onPanelClosed() {
            closed = true
        }
    }

    private class TestMediaConsumerPanel(
        override val panelId: Int = View.generateViewId(),
        override val toggleButtonId: Int = View.generateViewId(),
        override val containerViewId: Int = View.generateViewId()
    ) : MediaDataConsumerPanel {
        override var isEnabled: Boolean = true
        override var onCloseRequested: (() -> Unit)? = null
        override var onContentUpdatedWhileOpen: (() -> Unit)? = null
        var boundLifecycleOwner: LifecycleOwner? = null
        var boundPlaybackViewModel: PlaybackViewModel? = null
        var boundPlaybackCardViewModel: PlaybackCardViewModel? = null

        override fun bindToggleButton(rootView: View) {}
        override fun getTargetSizePx(
            context: Context,
            totalWidth: Int,
            totalHeight: Int,
            isPortrait: Boolean
        ): Int = 0

        override fun onPanelOpened(
            context: Context,
            container: View,
            isPortrait: Boolean
        ) {}
        override fun onPanelClosed() {}

        override fun bindMediaData(
            parentView: View,
            lifecycleOwner: LifecycleOwner,
            playbackViewModel: PlaybackViewModel,
            playbackCardViewModel: PlaybackCardViewModel
        ) {
            boundLifecycleOwner = lifecycleOwner
            boundPlaybackViewModel = playbackViewModel
            boundPlaybackCardViewModel = playbackCardViewModel
        }
    }

    @Test
    fun testInitialization_viewsAreConfigured() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
            }

            scenario.onActivity {
                assertNotNull(scrim)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(panelView.isPanelOpen)
            }
        }
    }

    @Test
    fun testButtonClick_opensPanelAndSelectsButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null
            var queueBtn: ImageButton? = null
            var historyBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                queueBtn = rootView.findViewById(R.id.queue_button)
                historyBtn = rootView.findViewById(R.id.history_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick()
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                assertEquals(View.VISIBLE, scrim?.visibility)
                assertTrue(overflowBtn?.isSelected ?: false)
                assertFalse(queueBtn?.isSelected ?: true)
                assertFalse(historyBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testActiveButtonClick_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open
                overflowBtn?.performClick() // close
            }

            scenario.onActivity {
                assertFalse(panelView.isPanelOpen)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testScrimClick_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open
                scrim?.performClick() // close
            }

            scenario.onActivity {
                assertFalse(panelView.isPanelOpen)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testButtonClick_switchesActiveButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null
            var queueBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                queueBtn = rootView.findViewById(R.id.queue_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open with overflow
                queueBtn?.performClick() // switch to queue
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                assertEquals(View.VISIBLE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
                assertTrue(queueBtn?.isSelected ?: false)
            }
        }
    }

    @Test
    fun testPanelControllers_containsDefaultPanels() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                val panelView = rootView.findViewById<AdditionalControlsView>(
                    R.id.additional_controls_view
                )
                assertNotNull(panelView.panelControllers)
                assertTrue(panelView.panelControllers.isNotEmpty())

                val ids = panelView.panelControllers.map { it.panelId }
                assertTrue(ids.contains(R.id.overflow_button))
                assertTrue(ids.contains(R.id.queue_button))
                assertTrue(ids.contains(R.id.history_button))
            }
        }
    }

    @Test
    fun testSetPanelVisibility_gone_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_media_portrait, null, false)
                val overflowBtn = rootView.findViewById<ImageButton>(R.id.overflow_button)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick()
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                panelView.visibility = View.GONE
                assertFalse(panelView.isPanelOpen)
            }
        }
    }

    @Test
    fun testRegisterPanelController_addsCustomPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val panelView = AdditionalControlsView(activity)
                val initialCount = panelView.panelControllers.size
                val customPanel = TestCustomPanel()

                panelView.registerPanelController(customPanel)

                assertEquals(initialCount + 1, panelView.panelControllers.size)
                assertTrue(panelView.panelControllers.contains(customPanel))
            }
        }
    }

    @Test
    fun testRegisterPanelController_idempotent_duplicateRegistrationIgnored() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val panelView = AdditionalControlsView(activity)
                val customPanel = TestCustomPanel()

                panelView.registerPanelController(customPanel)
                val countAfterFirst = panelView.panelControllers.size

                panelView.registerPanelController(customPanel)
                val countAfterSecond = panelView.panelControllers.size

                assertEquals(countAfterFirst, countAfterSecond)
                assertEquals(1, panelView.panelControllers.count { it == customPanel })
            }
        }
    }

    @Test
    fun testUnregisterPanelController_removesCustomPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val panelView = AdditionalControlsView(activity)
                val initialCount = panelView.panelControllers.size
                val customPanel = TestCustomPanel()

                panelView.registerPanelController(customPanel)
                panelView.unregisterPanelController(customPanel)

                assertEquals(initialCount, panelView.panelControllers.size)
                assertFalse(panelView.panelControllers.contains(customPanel))
            }
        }
    }

    @Test
    fun testUnregisterPanelController_whenOpen_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(activity)
                    .inflate(R.layout.control_bar_media_portrait, null, false)
                val additionalControls = rootView.findViewById<ViewGroup>(R.id.additional_controls)
                val customBtn = ImageButton(activity).apply {
                    id = View.generateViewId()
                }
                additionalControls.addView(customBtn)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                val panelView = rootView.findViewById<AdditionalControlsView>(
                    R.id.additional_controls_view
                )
                val customPanel = TestCustomPanel(
                    toggleButtonId = customBtn.id,
                    containerViewId = R.id.overflow_container
                )
                panelView.registerPanelController(customPanel)

                customBtn.performClick()
                assertTrue(panelView.isPanelOpen)

                panelView.unregisterPanelController(customPanel)
                assertFalse(panelView.isPanelOpen)
                assertTrue(customPanel.closed)
            }
        }
    }

    @Test
    fun testRegisterPanelController_mediaDataConsumerPanel_autoBindsIfModelsPresent() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val panelView = AdditionalControlsView(activity)
                val mockPlaybackVM = mock(PlaybackViewModel::class.java)
                val mockPlaybackCardVM = mock(PlaybackCardViewModel::class.java)
                `when`(mockPlaybackVM.queue).thenReturn(MutableLiveData())
                `when`(mockPlaybackVM.playbackStateWrapper).thenReturn(MutableLiveData())
                `when`(mockPlaybackCardVM.historyList).thenReturn(MutableLiveData())
                panelView.bindMediaPanels(activity, mockPlaybackVM, mockPlaybackCardVM)

                val mediaConsumer = TestMediaConsumerPanel()
                panelView.registerPanelController(mediaConsumer)

                assertEquals(activity, mediaConsumer.boundLifecycleOwner)
                assertEquals(mockPlaybackVM, mediaConsumer.boundPlaybackViewModel)
                assertEquals(mockPlaybackCardVM, mediaConsumer.boundPlaybackCardViewModel)
            }
        }
    }

    @Test
    fun testUnregisterPanelController_clearsButtonClickListener() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(activity)
                    .inflate(R.layout.control_bar_media_portrait, null, false)
                val additionalControls = rootView.findViewById<ViewGroup>(R.id.additional_controls)
                val customBtn = ImageButton(activity).apply {
                    id = View.generateViewId()
                }
                additionalControls.addView(customBtn)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                val panelView = rootView.findViewById<AdditionalControlsView>(
                    R.id.additional_controls_view
                )
                val customPanel = TestCustomPanel(
                    toggleButtonId = customBtn.id,
                    containerViewId = R.id.overflow_container
                )
                panelView.registerPanelController(customPanel)
                panelView.unregisterPanelController(customPanel)

                customBtn.performClick()
                assertFalse(panelView.isPanelOpen)
            }
        }
    }
}
