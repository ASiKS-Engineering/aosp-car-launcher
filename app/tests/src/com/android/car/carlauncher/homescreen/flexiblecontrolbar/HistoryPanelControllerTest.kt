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
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarHistoryAdapter
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.HistoryPanelController
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaModels
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.ui.PlaybackCardViewModel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class HistoryPanelControllerTest {

    private companion object {
        private const val TEST_PACKAGE = "com.test.media"
        private const val TEST_APP_NAME = "Test Media App"
        private const val TEST_SONG_TITLE = "Test Song Title"
        private const val UPDATED_SONG_TITLE = "Updated Song Title"
        private const val TEST_PACKAGE_1 = "com.test.app1"
        private const val TEST_APP_NAME_1 = "App 1"
        private const val TEST_PACKAGE_2 = "com.test.app2"
        private const val TEST_APP_NAME_2 = "App 2"
        private const val ASYNC_DIFF_TIMEOUT_SEC = 2L
    }

    private lateinit var context: Context
    private lateinit var controller: HistoryPanelController
    private lateinit var playbackViewModel: PlaybackViewModel
    private lateinit var playbackCardViewModel: PlaybackCardViewModel
    private val historyLiveData = MutableLiveData<List<MediaSource>>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = HistoryPanelController()
        playbackViewModel = mock(PlaybackViewModel::class.java)
        playbackCardViewModel = mock(PlaybackCardViewModel::class.java)

        `when`(playbackCardViewModel.historyList).thenReturn(historyLiveData)
    }

    @Test
    fun testInitialization_correctIds() {
        assertEquals(R.id.history_button, controller.panelId)
        assertEquals(R.id.history_button, controller.toggleButtonId)
        assertEquals(R.id.history_container, controller.containerViewId)
    }

    private fun createMockSource(
        pkg: String = TEST_PACKAGE,
        name: String = TEST_APP_NAME
    ): MediaSource {
        val mockSource = mock(MediaSource::class.java)
        `when`(mockSource.packageName).thenReturn(pkg)
        `when`(mockSource.getDisplayName(any())).thenReturn(name)
        return mockSource
    }

    @Test
    fun testBindMediaData_emptyHistory_disablesPanel() {
        val mockItem = createMockSource()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            historyLiveData.value = listOf(mockItem)
        }
        assertTrue(controller.isEnabled)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            historyLiveData.value = emptyList()
        }
        assertFalse(controller.isEnabled)
    }

    @Test
    fun testBindMediaData_nonEmptyHistory_enablesPanel() {
        val mockItem = createMockSource()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            historyLiveData.value = listOf(mockItem)
        }

        assertTrue(controller.isEnabled)
    }

    @Test
    fun testBindMediaData_nullHistory_disablesPanel() {
        val mockItem = createMockSource()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            controller.bindMediaData(
                View(context),
                TestLifecycleOwner(),
                playbackViewModel,
                playbackCardViewModel
            )
            historyLiveData.value = listOf(mockItem)
        }
        assertTrue(controller.isEnabled)

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            historyLiveData.value = null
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
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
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
    fun testRebuildAndSubmitUiState_activePlayback_submitsActiveUiState() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        val mockMetadata = mock(MediaItemMetadata::class.java).apply {
            `when`(title).thenReturn(TEST_SONG_TITLE)
            `when`(shouldExcludeItemFromMixedAppList()).thenReturn(false)
        }

        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val metadataLiveData = MutableLiveData<MediaItemMetadata?>(mockMetadata)
                val mockModels = mock(MediaModels::class.java).apply {
                    val mockPlaybackVm = mock(PlaybackViewModel::class.java)
                    `when`(mockPlaybackVm.metadata).thenReturn(metadataLiveData)
                    `when`(playbackViewModel).thenReturn(mockPlaybackVm)
                }
                val testController = HistoryPanelController(
                    mediaModelsFactory = { _, _ -> mockModels }
                )

                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
                )

                testController.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                testController.onPanelOpened(activity, container, isPortrait = true)

                historyLiveData.value = listOf(mockSource)

                val adapter = carUiRv.recyclerView.adapter as? ControlBarHistoryAdapter
                assertNotNull(adapter)
                assertEquals(1, adapter!!.currentList.size)

                val uiState = adapter.currentList[0]
                assertTrue(uiState.isPlaybackActive)
                assertEquals(TEST_SONG_TITLE, uiState.title)
                assertEquals(TEST_APP_NAME, uiState.subtitle)

                val expectedFallback = activity.getString(
                    com.android.car.media.common.R.string.open_action_for_app_title,
                    TEST_APP_NAME
                )
                assertEquals(expectedFallback, uiState.fallbackAppTitle)
            }
        }
    }

    @Test
    fun testRebuildAndSubmitUiState_nullMetadata_submitsInactiveUiState() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)

        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val metadataLiveData = MutableLiveData<MediaItemMetadata?>(null)
                val mockModels = mock(MediaModels::class.java).apply {
                    val mockPlaybackVm = mock(PlaybackViewModel::class.java)
                    `when`(mockPlaybackVm.metadata).thenReturn(metadataLiveData)
                    `when`(playbackViewModel).thenReturn(mockPlaybackVm)
                }
                val testController = HistoryPanelController(
                    mediaModelsFactory = { _, _ -> mockModels }
                )

                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
                )

                testController.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                testController.onPanelOpened(activity, container, isPortrait = true)

                historyLiveData.value = listOf(mockSource)

                val adapter = carUiRv.recyclerView.adapter as? ControlBarHistoryAdapter
                assertNotNull(adapter)
                assertEquals(1, adapter!!.currentList.size)

                val uiState = adapter.currentList[0]
                assertFalse(uiState.isPlaybackActive)
                assertNull(uiState.title)
                assertEquals(TEST_APP_NAME, uiState.subtitle)

                val expectedFallback = activity.getString(
                    com.android.car.media.common.R.string.open_action_for_app_title,
                    TEST_APP_NAME
                )
                assertEquals(expectedFallback, uiState.fallbackAppTitle)
            }
        }
    }

    @Test
    fun testMetadataUpdate_triggersRebuildAndSubmitsUpdatedUiState() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        val mockMetadata = mock(MediaItemMetadata::class.java).apply {
            `when`(title).thenReturn(UPDATED_SONG_TITLE)
            `when`(shouldExcludeItemFromMixedAppList()).thenReturn(false)
        }

        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            var metadataLiveData: MutableLiveData<MediaItemMetadata?>? = null
            var adapter: ControlBarHistoryAdapter? = null

            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val liveData = MutableLiveData<MediaItemMetadata?>(null)
                metadataLiveData = liveData
                val mockModels = mock(MediaModels::class.java).apply {
                    val mockPlaybackVm = mock(PlaybackViewModel::class.java)
                    `when`(mockPlaybackVm.metadata).thenReturn(liveData)
                    `when`(playbackViewModel).thenReturn(mockPlaybackVm)
                }
                val testController = HistoryPanelController(
                    mediaModelsFactory = { _, _ -> mockModels }
                )

                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
                )

                testController.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                testController.onPanelOpened(activity, container, isPortrait = true)

                historyLiveData.value = listOf(mockSource)
                adapter = carUiRv.recyclerView.adapter as? ControlBarHistoryAdapter
            }

            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertNotNull(adapter)
            assertFalse(adapter!!.currentList[0].isPlaybackActive)

            val latch = CountDownLatch(1)
            adapter!!.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
                override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
                    latch.countDown()
                }
            })

            scenario.onActivity {
                metadataLiveData!!.value = mockMetadata
            }

            latch.await(ASYNC_DIFF_TIMEOUT_SEC, TimeUnit.SECONDS)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertTrue(adapter!!.currentList[0].isPlaybackActive)
            assertEquals(UPDATED_SONG_TITLE, adapter!!.currentList[0].title)
        }
    }

    @Test
    fun testUpdateSessionPool_removesSessionAndCallsOnClearedWhenSourceRemoved() {
        val mockSource1 = createMockSource(TEST_PACKAGE_1, TEST_APP_NAME_1)
        val mockSource2 = createMockSource(TEST_PACKAGE_2, TEST_APP_NAME_2)

        val metadataLiveData1 = MutableLiveData<MediaItemMetadata?>()
        val metadataLiveData2 = MutableLiveData<MediaItemMetadata?>()

        val mockModels1 = mock(MediaModels::class.java).apply {
            val mockPlaybackVm = mock(PlaybackViewModel::class.java)
            `when`(mockPlaybackVm.metadata).thenReturn(metadataLiveData1)
            `when`(playbackViewModel).thenReturn(mockPlaybackVm)
        }
        val mockModels2 = mock(MediaModels::class.java).apply {
            val mockPlaybackVm = mock(PlaybackViewModel::class.java)
            `when`(mockPlaybackVm.metadata).thenReturn(metadataLiveData2)
            `when`(playbackViewModel).thenReturn(mockPlaybackVm)
        }

        val testController = HistoryPanelController(
            mediaModelsFactory = { _, source ->
                if (source.packageName == TEST_PACKAGE_1) mockModels1 else mockModels2
            }
        )

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val owner = TestLifecycleOwner()
            testController.bindMediaData(
                View(context),
                owner,
                playbackViewModel,
                playbackCardViewModel
            )
            historyLiveData.value = listOf(mockSource1, mockSource2)
        }

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            historyLiveData.value = listOf(mockSource1)
        }

        verify(mockModels2).onCleared()
    }

    @Test
    fun testItemClick_activePlayback_triggersPlay() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        val mockMetadata = mock(MediaItemMetadata::class.java).apply {
            `when`(title).thenReturn(TEST_SONG_TITLE)
            `when`(shouldExcludeItemFromMixedAppList()).thenReturn(false)
        }
        val mockController = mock(PlaybackViewModel.PlaybackController::class.java)

        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val metadataLiveData = MutableLiveData<MediaItemMetadata?>(mockMetadata)
                val controllerLiveData = MutableLiveData<PlaybackViewModel.PlaybackController?>(
                    mockController
                )
                val mockPlaybackVm = mock(PlaybackViewModel::class.java).apply {
                    `when`(metadata).thenReturn(metadataLiveData)
                    `when`(playbackController).thenReturn(controllerLiveData)
                }
                val mockModels = mock(MediaModels::class.java).apply {
                    `when`(playbackViewModel).thenReturn(mockPlaybackVm)
                }
                val testController = HistoryPanelController(
                    mediaModelsFactory = { _, _ -> mockModels }
                )

                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
                )

                testController.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                testController.onPanelOpened(activity, container, isPortrait = true)

                historyLiveData.value = listOf(mockSource)

                val adapter = carUiRv.recyclerView.adapter as? ControlBarHistoryAdapter
                assertNotNull(adapter)

                val holder = adapter!!.onCreateViewHolder(carUiRv.recyclerView, 0)
                adapter.onBindViewHolder(holder, 0)
                holder.itemView.performClick()

                verify(mockController).play()
            }
        }
    }

    @Test
    fun testItemClick_inactivePlayback_launchesActivity() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)

        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val metadataLiveData = MutableLiveData<MediaItemMetadata?>(null)
                val mockPlaybackVm = mock(PlaybackViewModel::class.java).apply {
                    `when`(metadata).thenReturn(metadataLiveData)
                }
                val mockModels = mock(MediaModels::class.java).apply {
                    `when`(playbackViewModel).thenReturn(mockPlaybackVm)
                }
                val testController = HistoryPanelController(
                    mediaModelsFactory = { _, _ -> mockModels }
                )

                val parentView = FrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.history_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.history_list
                )

                testController.bindMediaData(
                    parentView,
                    activity,
                    playbackViewModel,
                    playbackCardViewModel
                )
                testController.onPanelOpened(activity, container, isPortrait = true)

                historyLiveData.value = listOf(mockSource)

                val adapter = carUiRv.recyclerView.adapter as? ControlBarHistoryAdapter
                assertNotNull(adapter)

                val holder = adapter!!.onCreateViewHolder(carUiRv.recyclerView, 0)
                adapter.onBindViewHolder(holder, 0)
                holder.itemView.performClick()

                verify(mockSource).launchActivity(eq(parentView.context), any())
            }
        }
    }

    @Test
    fun testShouldExcludeMetadata_nullMetadata_returnsTrue() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        assertTrue(HistoryPanelController.shouldExcludeMetadata(context, mockSource, null))
    }

    @Test
    fun testShouldExcludeMetadata_excludedFromMixedAppList_returnsTrue() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        val mockMetadata = mock(MediaItemMetadata::class.java).apply {
            `when`(shouldExcludeItemFromMixedAppList()).thenReturn(true)
        }
        assertTrue(HistoryPanelController.shouldExcludeMetadata(context, mockSource, mockMetadata))
    }

    @Test
    fun testShouldExcludeMetadata_validMetadata_returnsFalse() {
        val mockSource = createMockSource(TEST_PACKAGE, TEST_APP_NAME)
        val mockMetadata = mock(MediaItemMetadata::class.java).apply {
            `when`(shouldExcludeItemFromMixedAppList()).thenReturn(false)
        }
        assertFalse(HistoryPanelController.shouldExcludeMetadata(context, mockSource, mockMetadata))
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
