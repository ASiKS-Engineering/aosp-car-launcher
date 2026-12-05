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

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Shared utility functions for managing and launching flexible control bar debug entry points.
 */
object ControlBarDebugUtils {

    /**
     * Enables the ControlBarDebugActivity component programmatically if the build is debuggable.
     */
    @JvmStatic
    fun enableDebugActivityIfDebuggable(context: Context) {
        if (!Build.IS_DEBUGGABLE) {
            return
        }
        val pm = context.packageManager
        val debugActivity = ComponentName(context, ControlBarDebugActivity::class.java)
        if (pm.getComponentEnabledSetting(debugActivity) !=
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ) {
            pm.setComponentEnabledSetting(
                debugActivity,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
