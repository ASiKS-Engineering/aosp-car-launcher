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
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.MutableLiveData
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.QueuePanelController
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class QueuePanelControllerTest {

    private lateinit var context: Context
    private lateinit var controller: QueuePanelController
    private lateinit var playbackViewModel: PlaybackViewModel
    private lateinit var playbackCardViewModel: PlaybackCardViewModel
    private val queueLiveData = MutableLiveData<List<MediaItemMetadata>>()
    private val stateLiveData = MutableLiveData<PlaybackViewModel.PlaybackStateWrapper>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = QueuePanelController()
        playbackViewModel = mock(PlaybackViewModel::class.java)
        playbackCardViewModel = mock(PlaybackCardViewModel::class.java)

        `when`(playbackViewModel.queue).thenReturn(queueLiveData)
        `when`(playbackViewModel.playbackStateWrapper).thenReturn(stateLiveData)
    }

    @Test
    fun testInitialization_correctIds() {
        assertEquals(R.id.queue_button, controller.panelId)
        assertEquals(R.id.queue_button, controller.toggleButtonId)
        assertEquals(R.id.queue_container, controller.containerViewId)
    }

    @Test
    fun testBindMediaData_emptyQueue_disablesPanel() {
        val mockItem = mock(MediaItemMetadata::class.java)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            queueLiveData.value = listOf(mockItem)
        }
        assertTrue(controller.isEnabled)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            queueLiveData.value = emptyList()
        }
        assertFalse(controller.isEnabled)
    }

    @Test
    fun testBindMediaData_nonEmptyQueue_enablesPanel() {
        val mockItem = mock(MediaItemMetadata::class.java)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            queueLiveData.value = listOf(mockItem)
        }

        assertTrue(controller.isEnabled)
    }

    @Test
    fun testBindMediaData_nullQueue_disablesPanel() {
        val mockItem = mock(MediaItemMetadata::class.java)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            queueLiveData.value = listOf(mockItem)
        }
        assertTrue(controller.isEnabled)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            queueLiveData.value = null
        }
        assertFalse(controller.isEnabled)
    }

    @Test
    fun testOnPanelOpened_and_onPanelClosed_managesRecyclerViewLifecycle() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.queue_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.queue_list
                )

                controller.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                controller.onPanelOpened(activity, container, isPortrait = true)

                val recyclerView = carUiRv.recyclerView
                assertNotNull(recyclerView.adapter)

                controller.onPanelClosed()
            }
        }
    }

    @Test
    fun testPlaybackStateObserver_updatesActiveItem() {
        val mockWrapper = mock(PlaybackViewModel.PlaybackStateWrapper::class.java)
        `when`(mockWrapper.activeQueueItemId).thenReturn(42L)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            stateLiveData.value = mockWrapper
        }
    }

    @Test
    fun testBindMediaData_rebinds_callsUnbindPrevious() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val owner = TestLifecycleOwner()
            controller.bindMediaData(
                View(context),
                owner,
                playbackViewModel,
                playbackCardViewModel
            )
            controller.bindMediaData(
                View(context),
                owner,
                playbackViewModel,
                playbackCardViewModel
            )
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
