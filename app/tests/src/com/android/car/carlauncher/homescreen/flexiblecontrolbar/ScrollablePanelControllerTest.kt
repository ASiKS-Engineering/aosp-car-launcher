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
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.QueuePanelController
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollablePanelControllerTest {

    private lateinit var controller: QueuePanelController

    @Before
    fun setUp() {
        if (Looper.myLooper() == null) {
            Looper.prepare()
        }
        controller = QueuePanelController()
    }

    class TestInterceptFrameLayout(context: Context) : FrameLayout(context) {
        var disallowInterceptRequested = false

        override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            super.requestDisallowInterceptTouchEvent(disallowIntercept)
            if (disallowIntercept) {
                disallowInterceptRequested = true
            }
        }
    }

    @Test
    fun testOnInterceptTouchEvent_actionDown_disallowsInterceptTouchEvent() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val parentView = TestInterceptFrameLayout(activity)
                val actionPanel = LayoutInflater.from(activity)
                    .inflate(R.layout.action_panel_portrait, parentView, true)
                val container = actionPanel.findViewById<View>(R.id.queue_container)
                val carUiRv = actionPanel.findViewById<CarUiRecyclerViewNoScrollbar>(
                    R.id.queue_list
                )
                val recyclerView = carUiRv.recyclerView

                controller.onPanelOpened(activity, container, isPortrait = true)

                val event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 0f, 0f, 0)
                recyclerView.dispatchTouchEvent(event)

                assertTrue(parentView.disallowInterceptRequested)
                event.recycle()
            }
        }
    }
}
