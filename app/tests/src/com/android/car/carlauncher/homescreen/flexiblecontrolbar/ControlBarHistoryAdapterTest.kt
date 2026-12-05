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

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarHistoryAdapter
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.HistoryItemDiffCallback
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.HistoryItemUiState
import com.android.car.media.common.source.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class ControlBarHistoryAdapterTest {

    private companion object {
        private const val TEST_PACKAGE_1 = "com.test.app1"
        private const val TEST_PACKAGE_2 = "com.test.app2"
        private const val TEST_TRACK_TITLE = "Test Song Title"
        private const val TEST_ARTIST_NAME = "Test Artist"
        private const val TEST_FALLBACK_TITLE = "Open Test App"
    }

    private fun createMockSource(packageName: String): MediaSource {
        val mockSource = mock(MediaSource::class.java)
        `when`(mockSource.packageName).thenReturn(packageName)
        return mockSource
    }

    @Test
    fun testOnCreateViewHolder_portrait_appliesPortraitDimensions() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val adapter = ControlBarHistoryAdapter()
                val holder = adapter.onCreateViewHolder(recyclerView, 0)

                val expectedWidth = ViewGroup.LayoutParams.MATCH_PARENT
                val expectedHeight = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_history_item_height_portrait
                )

                assertEquals(expectedWidth, holder.itemView.layoutParams.width)
                assertEquals(expectedHeight, holder.itemView.layoutParams.height)
            }
        }
    }

    @Test
    fun testOnCreateViewHolder_landscape_appliesLandscapeDimensions() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
                }
                val adapter = ControlBarHistoryAdapter()
                val holder = adapter.onCreateViewHolder(recyclerView, 0)

                val expectedWidth = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_history_item_width_landscape
                )
                val expectedHeight = ViewGroup.LayoutParams.MATCH_PARENT

                assertEquals(expectedWidth, holder.itemView.layoutParams.width)
                assertEquals(expectedHeight, holder.itemView.layoutParams.height)
            }
        }
    }

    @Test
    fun testOnBindViewHolder_activeItem_bindsActiveViews() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val adapter = ControlBarHistoryAdapter()
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val holder = adapter.onCreateViewHolder(recyclerView, 0)
                val mockSource = createMockSource(TEST_PACKAGE_1)
                val activeItem = HistoryItemUiState(
                    mediaSource = mockSource,
                    isPlaybackActive = true,
                    title = TEST_TRACK_TITLE,
                    subtitle = TEST_ARTIST_NAME
                )

                holder.bind(activeItem)

                val containerActive = holder.itemView.findViewById<View>(
                    R.id.history_card_container_active
                )
                val containerInactive = holder.itemView.findViewById<View>(
                    R.id.history_card_container_inactive
                )
                val titleActive = holder.itemView.findViewById<TextView>(
                    R.id.history_card_title_active
                )
                val subtitleActive = holder.itemView.findViewById<TextView>(
                    R.id.history_card_subtitle_active
                )

                assertTrue(containerActive.isVisible)
                assertFalse(containerInactive.isVisible)
                assertEquals(TEST_TRACK_TITLE, titleActive.text)
                assertEquals(TEST_ARTIST_NAME, subtitleActive.text)
            }
        }
    }

    @Test
    fun testOnBindViewHolder_inactiveItem_bindsInactiveViews() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val adapter = ControlBarHistoryAdapter()
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val holder = adapter.onCreateViewHolder(recyclerView, 0)
                val mockSource = createMockSource(TEST_PACKAGE_1)
                val inactiveItem = HistoryItemUiState(
                    mediaSource = mockSource,
                    isPlaybackActive = false,
                    fallbackAppTitle = TEST_FALLBACK_TITLE
                )

                holder.bind(inactiveItem)

                val containerActive = holder.itemView.findViewById<View>(
                    R.id.history_card_container_active
                )
                val containerInactive = holder.itemView.findViewById<View>(
                    R.id.history_card_container_inactive
                )
                val titleInactive = holder.itemView.findViewById<TextView>(
                    R.id.history_card_app_title_inactive
                )

                assertFalse(containerActive.isVisible)
                assertTrue(containerInactive.isVisible)
                assertEquals(TEST_FALLBACK_TITLE, titleInactive.text)
            }
        }
    }

    @Test
    fun testOnBindViewHolder_click_invokesCallback() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                var clickedItem: HistoryItemUiState? = null
                val adapter = ControlBarHistoryAdapter { item ->
                    clickedItem = item
                }
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val holder = adapter.onCreateViewHolder(recyclerView, 0)
                val mockSource = createMockSource(TEST_PACKAGE_1)
                val testItem = HistoryItemUiState(
                    mediaSource = mockSource,
                    isPlaybackActive = true,
                    title = TEST_TRACK_TITLE,
                    subtitle = TEST_ARTIST_NAME
                )

                holder.bind(testItem) { item -> clickedItem = item }
                holder.itemView.performClick()

                assertEquals(testItem, clickedItem)
            }
        }
    }

    @Test
    fun testDiffCallback_identifiesItemAndContentEquality() {
        val diffCallback = HistoryItemDiffCallback
        val mockSource1 = createMockSource(TEST_PACKAGE_1)
        val mockSource1OtherInstance = createMockSource(TEST_PACKAGE_1)
        val mockSource2 = createMockSource(TEST_PACKAGE_2)

        val item1 = HistoryItemUiState(
            mediaSource = mockSource1,
            isPlaybackActive = true,
            title = TEST_TRACK_TITLE,
            subtitle = TEST_ARTIST_NAME
        )
        val item1SamePkgDifferentInstance = HistoryItemUiState(
            mediaSource = mockSource1OtherInstance,
            isPlaybackActive = true,
            title = TEST_TRACK_TITLE,
            subtitle = TEST_ARTIST_NAME
        )
        val item1SameContent = HistoryItemUiState(
            mediaSource = mockSource1,
            isPlaybackActive = true,
            title = TEST_TRACK_TITLE,
            subtitle = TEST_ARTIST_NAME
        )
        val item1ContentChanged = HistoryItemUiState(
            mediaSource = mockSource1,
            isPlaybackActive = false,
            fallbackAppTitle = TEST_FALLBACK_TITLE
        )
        val item2 = HistoryItemUiState(
            mediaSource = mockSource2,
            isPlaybackActive = true,
            title = TEST_TRACK_TITLE,
            subtitle = TEST_ARTIST_NAME
        )

        // Same package name means same item identity even if source instances differ
        assertTrue(diffCallback.areItemsTheSame(item1, item1SamePkgDifferentInstance))
        assertFalse(diffCallback.areItemsTheSame(item1, item2))

        // Content equality checks data class field equality
        assertTrue(diffCallback.areContentsTheSame(item1, item1SameContent))
        assertFalse(diffCallback.areContentsTheSame(item1, item1ContentChanged))
    }

    @Test
    fun testSubmitList_updatesAdapterItems() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val adapter = ControlBarHistoryAdapter()
                val mockSource1 = createMockSource(TEST_PACKAGE_1)
                val mockSource2 = createMockSource(TEST_PACKAGE_2)

                val item1 = HistoryItemUiState(
                    mediaSource = mockSource1,
                    isPlaybackActive = true,
                    title = TEST_TRACK_TITLE,
                    subtitle = TEST_ARTIST_NAME
                )
                val item2 = HistoryItemUiState(
                    mediaSource = mockSource2,
                    isPlaybackActive = false,
                    fallbackAppTitle = TEST_FALLBACK_TITLE
                )

                adapter.submitList(listOf(item1, item2))
                assertEquals(2, adapter.itemCount)
            }
        }
    }

    @Test
    fun testOnViewRecycled_callsUnbindWithoutCrashing() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val adapter = ControlBarHistoryAdapter()
                val holder = adapter.onCreateViewHolder(recyclerView, 0)
                adapter.onViewRecycled(holder)
            }
        }
    }
}
