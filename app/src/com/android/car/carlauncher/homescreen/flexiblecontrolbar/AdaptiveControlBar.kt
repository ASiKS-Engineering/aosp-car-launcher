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
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.android.car.carlauncher.R

/**
 * Custom root view container for the Flexible Control Bar.
 * Acts as a switcher between Media and Dialer layouts.
 */
class AdaptiveControlBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    val mediaView: AdaptiveMediaControlBarView
    val dialerView: AdaptiveDialerControlBarView

    init {
        // Apply standard background
        setBackgroundResource(R.drawable.control_bar_background)
        clipToOutline = true

        mediaView = AdaptiveMediaControlBarView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        dialerView = AdaptiveDialerControlBarView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            visibility = View.GONE
        }

        addView(mediaView)
        addView(dialerView)
    }

    private fun logInfo(msg: String) {
        if (INFO) {
            Log.i(TAG, msg)
        }
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    /**
     * Switches the active view between Media and Dialer.
     */
    fun setDialerMode(isDialer: Boolean) {
        val targetDialerVisibility = if (isDialer) View.VISIBLE else View.GONE
        if (dialerView.visibility == targetDialerVisibility) return

        logInfo("setDialerMode: $isDialer. Updating panel visibility.")
        dialerView.visibility = targetDialerVisibility
        mediaView.visibility = if (isDialer) View.GONE else View.VISIBLE
    }

    companion object {
        private const val TAG = "AdaptiveControlBar"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private val INFO = Log.isLoggable(TAG, Log.INFO)
    }
}
