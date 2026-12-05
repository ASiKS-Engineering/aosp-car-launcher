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
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdaptiveControlBarTest {

    @Test
    fun testInitialization_defaultMediaMode() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = AdaptiveControlBar(activity)
                assertEquals(View.VISIBLE, controlBar.mediaView.visibility)
                assertEquals(View.GONE, controlBar.dialerView.visibility)
            }
        }
    }

    @Test
    fun testSetDialerMode_true_showsDialerHidesMedia() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = AdaptiveControlBar(activity)
                controlBar.setDialerMode(true)
                assertEquals(View.GONE, controlBar.mediaView.visibility)
                assertEquals(View.VISIBLE, controlBar.dialerView.visibility)
            }
        }
    }

    @Test
    fun testSetDialerMode_false_showsMediaHidesDialer() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = AdaptiveControlBar(activity)
                controlBar.setDialerMode(true)
                controlBar.setDialerMode(false)
                assertEquals(View.VISIBLE, controlBar.mediaView.visibility)
                assertEquals(View.GONE, controlBar.dialerView.visibility)
            }
        }
    }
}
