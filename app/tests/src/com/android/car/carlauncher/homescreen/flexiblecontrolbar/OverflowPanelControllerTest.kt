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
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.OverflowPanelController
import com.android.car.media.common.CustomPlaybackAction
import com.android.car.media.common.playback.PlaybackViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class OverflowPanelControllerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private class CustomGridOverflowPanelController(
        private val portraitCols: Int,
        private val portraitRows: Int,
        private val landscapeCols: Int,
        private val landscapeRows: Int
    ) : OverflowPanelController() {
        override fun getGridColumns(context: Context, isPortrait: Boolean): Int =
            if (isPortrait) portraitCols else landscapeCols

        override fun getGridRows(context: Context, isPortrait: Boolean): Int =
            if (isPortrait) portraitRows else landscapeRows
    }

    private fun createMockAction(): PlaybackViewModel.RawCustomPlaybackAction {
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)
        val mockCustomAction = mock(CustomPlaybackAction::class.java)
        `when`(mockAction.fetchDrawable(any(Context::class.java))).thenReturn(mockCustomAction)
        return mockAction
    }

    @Test
    fun testInitialization_correctIds() {
        val controller = OverflowPanelController()
        assertEquals(R.id.overflow_button, controller.panelId)
        assertEquals(R.id.overflow_button, controller.toggleButtonId)
        assertEquals(R.id.overflow_container, controller.containerViewId)
    }

    @Test
    fun testSetCustomActions_updatesActionsAndEnablement() {
        val controller = OverflowPanelController()
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)

        controller.setCustomActions(listOf(mockAction))
        assertEquals(1, controller.getCustomActions().size)
        assertTrue(controller.isEnabled)
    }

    @Test
    fun testGetTargetSizePx_proportionalScaling_increasesWithActionCount() {
        val controller = OverflowPanelController()
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)
        val cols = controller.getGridColumns(context, isPortrait = true)

        // 1 action -> 1 grid row
        controller.setCustomActions(listOf(mockAction))
        val height1Action = controller.getTargetSizePx(context, 1000, 1000, true)

        // cols + 1 actions -> 2 grid rows
        controller.setCustomActions(List(cols + 1) { mockAction })
        val heightMoreRows = controller.getTargetSizePx(context, 1000, 1000, true)

        assertTrue(
            "Height for ${cols + 1} actions ($heightMoreRows) " +
                "should exceed 1 action ($height1Action)",
            heightMoreRows > height1Action
        )

        val maxPercentage = context.resources.getFloat(
            R.dimen.control_bar_panel_max_percentage
        )
        val maxHeightPx = (1000 * maxPercentage).toInt()
        assertTrue(
            "Calculated height should never exceed max percentage",
            heightMoreRows <= maxHeightPx
        )
    }

    @Test
    fun testGetTargetSizePx_steppedRowSizing() {
        val controller = OverflowPanelController()
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)
        val cols = controller.getGridColumns(context, isPortrait = true)

        controller.setCustomActions(List(1) { mockAction })
        val height1 = controller.getTargetSizePx(
            context,
            totalWidth = 1000,
            totalHeight = 1000,
            isPortrait = true
        )

        controller.setCustomActions(List(cols) { mockAction })
        val heightOneRowMax = controller.getTargetSizePx(
            context,
            totalWidth = 1000,
            totalHeight = 1000,
            isPortrait = true
        )

        controller.setCustomActions(List(cols + 1) { mockAction })
        val heightTwoRows = controller.getTargetSizePx(
            context,
            totalWidth = 1000,
            totalHeight = 1000,
            isPortrait = true
        )

        assertEquals(
            "1 action and $cols actions should occupy exactly 1 row (same height)",
            height1,
            heightOneRowMax
        )
        assertTrue(
            "${cols + 1} actions should step up to 2 rows (greater height)",
            heightTwoRows > heightOneRowMax
        )
    }

    @Test
    fun testConfigurableGrid_portrait_sizingScenarios() {
        // Configure OEM portrait grid: 4 columns x 2 rows (maxCapacity = 8 slots)
        val controller = CustomGridOverflowPanelController(
            portraitCols = 4,
            portraitRows = 2,
            landscapeCols = 3,
            landscapeRows = 3
        )
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)

        // 1. No action
        controller.setCustomActions(emptyList())
        assertFalse(controller.isEnabled)

        // 2. Actions fill up 1 row (1..4 actions)
        controller.setCustomActions(List(1) { mockAction })
        val height1 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = true)
        controller.setCustomActions(List(4) { mockAction })
        val height4 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = true)
        assertEquals("1 and 4 actions should both occupy exactly 1 row", height1, height4)

        // 3. Actions fill up multiple rows with empty space left
        controller.setCustomActions(List(5) { mockAction })
        val height5 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = true)
        assertTrue("5 actions should occupy 2 rows", height5 > height4)

        // 4. Provided actions greater than available slots (15 actions > maxCapacity 8) -> capped at max 2 rows
        controller.setCustomActions(List(8) { mockAction })
        val height8 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = true)
        controller.setCustomActions(List(15) { mockAction })
        val height15 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = true)
        assertEquals(
            "15 actions should be capped at supported max capacity height",
            height8,
            height15
        )
    }

    @Test
    fun testConfigurableGrid_landscape_sizingScenarios() {
        // Configure OEM landscape grid: 2 rows x 5 columns (maxCapacity = 10 slots)
        val controller = CustomGridOverflowPanelController(
            portraitCols = 3,
            portraitRows = 3,
            landscapeCols = 5,
            landscapeRows = 2
        )
        val mockAction = mock(PlaybackViewModel.RawCustomPlaybackAction::class.java)

        // 1. No action
        controller.setCustomActions(emptyList())
        assertFalse(controller.isEnabled)

        // 2. Actions fill up 1 column (1..2 actions, since spanCount = rows = 2 in landscape)
        controller.setCustomActions(List(1) { mockAction })
        val width1 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = false)
        controller.setCustomActions(List(2) { mockAction })
        val width2 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = false)
        assertEquals("1 and 2 actions should both occupy exactly 1 column", width1, width2)

        // 3. Actions fill up multiple columns with empty space left
        controller.setCustomActions(List(7) { mockAction })
        val width7 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = false)
        assertTrue("7 actions should occupy 4 columns (greater width)", width7 > width2)

        // 4. Provided actions greater than available slots (15 actions > maxCapacity 10) -> capped at max 5 columns
        controller.setCustomActions(List(10) { mockAction })
        val width10 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = false)
        controller.setCustomActions(List(15) { mockAction })
        val width15 = controller.getTargetSizePx(context, 1000, 1000, isPortrait = false)
        assertEquals(
            "15 actions should be capped at supported max capacity width",
            width10,
            width15
        )
    }

    @Test
    fun testConfigurableGrid_rebuildGrid_capsAtMaxCapacityAndFillsPlaceholders() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                // Configure 2x2 grid (maxCapacity = 4)
                val controller = CustomGridOverflowPanelController(
                    portraitCols = 2,
                    portraitRows = 2,
                    landscapeCols = 2,
                    landscapeRows = 2
                )
                val mockAction = createMockAction()
                val frameLayout = FrameLayout(activity)

                // Scenario A: Provided 10 actions (> available 4 slots) -> should show exactly 4 actions
                controller.setCustomActions(List(10) { mockAction })
                controller.rebuildGrid(activity, frameLayout, isPortrait = true)
                assertEquals(
                    "Grid should inflate and bind exactly maxCapacity (4) buttons",
                    4,
                    controller.gridButtons.size
                )
                assertTrue(
                    "All 4 slots should be enabled for actions",
                    controller.gridButtons.all { it.isEnabled }
                )

                // Scenario B: Provided 1 action in 2x2 grid (< available 4 slots)
                // -> Slot 0 is enabled action, Slot 1 is disabled placeholder in active row,
                // Slots 2 & 3 in inactive row are GONE
                controller.setCustomActions(List(1) { mockAction })
                controller.rebuildGrid(activity, frameLayout, isPortrait = true)
                assertEquals(
                    "Grid should still inflate 4 slots",
                    4,
                    controller.gridButtons.size
                )
                assertTrue(
                    "Slot 0 should be enabled action",
                    controller.gridButtons[0].isEnabled
                )
                assertEquals(
                    "Slot 0 should be VISIBLE",
                    View.VISIBLE,
                    controller.gridButtons[0].visibility
                )
                assertFalse(
                    "Slot 1 should be disabled placeholder",
                    controller.gridButtons[1].isEnabled
                )
                assertEquals(
                    "Slot 1 should be VISIBLE",
                    View.VISIBLE,
                    controller.gridButtons[1].visibility
                )
                assertEquals(
                    "Slot 2 should be GONE",
                    View.GONE,
                    controller.gridButtons[2].visibility
                )
                assertEquals(
                    "Slot 3 should be GONE",
                    View.GONE,
                    controller.gridButtons[3].visibility
                )
            }
        }
    }

    @Test
    fun testConfigurableGrid_oemOverridesExceedingDefaultCapacity_inflatesDynamically() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                // OEM configures 4x3 = 12 slots (> default 9 capacity)
                val controller = CustomGridOverflowPanelController(
                    portraitCols = 4,
                    portraitRows = 3,
                    landscapeCols = 4,
                    landscapeRows = 3
                )
                val mockAction = createMockAction()
                val frameLayout = FrameLayout(activity)

                controller.setCustomActions(List(15) { mockAction })
                controller.rebuildGrid(activity, frameLayout, isPortrait = true)

                assertEquals(
                    "Grid should dynamically inflate all 12 OEM-configured slots without crashing",
                    12,
                    controller.gridButtons.size
                )
                assertTrue(
                    "All 12 slots should be enabled actions",
                    controller.gridButtons.all { it.isEnabled }
                )
            }
        }
    }
}
