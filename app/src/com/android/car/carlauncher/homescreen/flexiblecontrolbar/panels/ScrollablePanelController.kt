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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels

import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.R

/**
 * Base controller for scrollable list panels (such as media queue and history).
 * Manages touch interception to prevent list scrolling from triggering drawer close gestures.
 */
abstract class ScrollablePanelController(
    override val panelId: Int,
    override val toggleButtonId: Int,
    override val containerViewId: Int,
    private val recyclerViewId: Int
) : ControlBarPanel {

    protected var boundRecyclerView: RecyclerView? = null
    private var toggleButton: View? = null

    override var onCloseRequested: (() -> Unit)? = null
    override var onContentUpdatedWhileOpen: (() -> Unit)? = null

    override var isEnabled: Boolean = false
        set(value) {
            field = value
            updateButtonState()
            if (!value) {
                onCloseRequested?.invoke()
            }
        }

    private val disallowInterceptListener = object : RecyclerView.OnItemTouchListener {
        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            if (e.action == MotionEvent.ACTION_DOWN) {
                rv.parent.requestDisallowInterceptTouchEvent(true)
            }
            return false
        }

        override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {}
        override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}
    }

    override fun bindToggleButton(rootView: View) {
        toggleButton = rootView.findViewById(toggleButtonId)
        updateButtonState()
    }

    override fun getTargetSizePx(
        context: Context,
        totalWidth: Int,
        totalHeight: Int,
        isPortrait: Boolean
    ): Int {
        val maxPercentage = context.resources.getFloat(R.dimen.control_bar_panel_max_percentage)
        return (if (isPortrait) totalHeight * maxPercentage else totalWidth * maxPercentage).toInt()
    }

    override fun onPanelOpened(context: Context, container: View, isPortrait: Boolean) {
        val recyclerView = container.findViewById<CarUiRecyclerViewNoScrollbar>(
            recyclerViewId
        )?.recyclerView ?: return

        boundRecyclerView = recyclerView
        recyclerView.removeOnItemTouchListener(disallowInterceptListener)
        recyclerView.addOnItemTouchListener(disallowInterceptListener)
    }

    override fun onPanelClosed() {
        boundRecyclerView?.removeOnItemTouchListener(disallowInterceptListener)
        boundRecyclerView = null
    }

    private fun updateButtonState() {
        val button = toggleButton ?: return
        button.isEnabled = isEnabled
        val enabledAlpha = button.resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
        val disabledAlpha = button.resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
        button.alpha = if (isEnabled) enabledAlpha else disabledAlpha
    }
}
