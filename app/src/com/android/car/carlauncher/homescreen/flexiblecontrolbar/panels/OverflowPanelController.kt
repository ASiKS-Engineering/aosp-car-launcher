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
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.ImageView
import androidx.annotation.VisibleForTesting
import androidx.core.view.isNotEmpty
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel

/**
 * Controls the custom actions overflow panel in the flexible control bar.
 * Handles dynamic grid sizing, layout inflation, and action binding.
 */
open class OverflowPanelController : ControlBarPanel {
    override val panelId: Int = R.id.overflow_button
    override val toggleButtonId: Int = R.id.overflow_button
    override val containerViewId: Int = R.id.overflow_container

    private var toggleButton: View? = null
    override var onCloseRequested: (() -> Unit)? = null
    override var onContentUpdatedWhileOpen: (() -> Unit)? = null
    override var isEnabled: Boolean = false

    @VisibleForTesting
    val gridButtons = mutableListOf<ImageButton>()
    private var customActions: List<PlaybackViewModel.RawCustomPlaybackAction> = emptyList()
    var onCustomActionClicked: ((PlaybackViewModel.RawCustomPlaybackAction) -> Unit)? = null
    private var needsGridRebuild = true
    private var lastBuiltPortrait: Boolean? = null

    override fun bindToggleButton(rootView: View) {
        toggleButton = rootView.findViewById(toggleButtonId)
        updateButtonState()
    }

    private fun updateButtonState() {
        val button = toggleButton ?: return
        button.isEnabled = isEnabled
        val enabledAlpha = button.resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
        val disabledAlpha = button.resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
        button.alpha = if (isEnabled) enabledAlpha else disabledAlpha
    }

    fun getCustomActions(): List<PlaybackViewModel.RawCustomPlaybackAction> = customActions

    fun setCustomActions(actions: List<PlaybackViewModel.RawCustomPlaybackAction>) {
        if (this.customActions != actions) {
            this.customActions = actions
            needsGridRebuild = true
        }
        val hasActions = actions.isNotEmpty()
        isEnabled = hasActions
        updateButtonState()
        if (!hasActions) {
            onCloseRequested?.invoke()
        } else {
            onContentUpdatedWhileOpen?.invoke()
        }
    }

    override fun getTargetSizePx(
        context: Context,
        totalWidth: Int,
        totalHeight: Int,
        isPortrait: Boolean
    ): Int {
        val cols = getGridColumns(context, isPortrait)
        val rows = getGridRows(context, isPortrait)
        val maxCapacity = cols * rows
        val count = customActions.size.coerceIn(1, maxCapacity)
        val maxPercentage = context.resources.getFloat(R.dimen.control_bar_panel_max_percentage)

        val toggleBarOffset =
            context.resources.getDimensionPixelSize(
                R.dimen.control_bar_additional_panel_size
            )
        val dragHandleOffset =
            context.resources.getDimensionPixelSize(
                R.dimen.control_bar_panel_drag_handle_size
            )

        return if (isPortrait) {
            val activeRows = (count + cols - 1) / cols
            val maxPanelHeight = totalHeight * maxPercentage
            val actionAreaHeight = (maxPanelHeight - toggleBarOffset - dragHandleOffset)
                .coerceAtLeast(0f)
            val calculatedHeight = toggleBarOffset +
                (activeRows / rows.toFloat()) * actionAreaHeight + dragHandleOffset
            calculatedHeight.toInt().coerceAtMost(maxPanelHeight.toInt())
        } else {
            val activeCols = (count + rows - 1) / rows
            val maxPanelWidth = totalWidth * maxPercentage
            val actionAreaWidth = (maxPanelWidth - toggleBarOffset - dragHandleOffset)
                .coerceAtLeast(0f)
            val calculatedWidth = toggleBarOffset +
                (activeCols / cols.toFloat()) * actionAreaWidth + dragHandleOffset
            calculatedWidth.toInt().coerceAtMost(maxPanelWidth.toInt())
        }
    }

    override fun onPanelOpened(context: Context, container: View, isPortrait: Boolean) {
        rebuildGrid(context, container, isPortrait)
    }

    override fun onPanelClosed() {
        // No-op
    }

    fun rebuildGrid(context: Context, container: View, isPortrait: Boolean) {
        val frameLayout = container as? FrameLayout ?: return
        if (!needsGridRebuild && lastBuiltPortrait == isPortrait && frameLayout.isNotEmpty()) {
            return
        }
        frameLayout.removeAllViews()
        gridButtons.clear()

        val cols = getGridColumns(context, isPortrait)
        val rows = getGridRows(context, isPortrait)
        val maxCapacity = cols * rows
        val count = customActions.size.coerceIn(1, maxCapacity)

        val gridLayout = GridLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (!isPortrait) {
                val paddingVert = resources.getDimensionPixelSize(
                    R.dimen.control_bar_edge_margin
                )
                setPadding(0, paddingVert, 0, paddingVert)
            }
            columnCount = cols
            rowCount = rows
        }
        frameLayout.addView(gridLayout)

        for (i in 0 until maxCapacity) {
            val r = if (isPortrait) i / cols else i % rows
            val cIndex = if (isPortrait) i % cols else i / rows
            val c = if (isPortrait) cIndex else cols - 1 - cIndex
            val wrapper = FrameLayout(context).apply {
                layoutParams = GridLayout.LayoutParams(
                    GridLayout.spec(r, 1, GridLayout.FILL, 1f),
                    GridLayout.spec(c, 1, GridLayout.FILL, 1f)
                ).apply {
                    width = 0
                    height = 0
                }
            }
            val button = createActionButton(context)
            wrapper.addView(button)
            gridLayout.addView(wrapper)
            gridButtons.add(button)
        }

        bindActions(context, isPortrait, cols, rows)
    }

    private fun createActionButton(context: Context): ImageButton {
        val buttonSize = context.resources.getDimensionPixelSize(
            R.dimen.control_bar_additional_button_size
        )
        return ImageButton(context, null, 0, R.style.ActionPanelGridButton).apply {
            id = View.generateViewId()
            layoutParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.CENTER)
            setBackgroundResource(R.drawable.bg_control_bar_icon_button)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
    }

    private fun bindActions(
        context: Context,
        isPortrait: Boolean,
        cols: Int,
        rows: Int
    ) {
        val foregroundTint = ColorStateList.valueOf(
            context.getColor(R.color.control_bar_media_card_panel_button_foreground)
        )
        val maxCapacity = cols * rows
        val count = customActions.size.coerceIn(1, maxCapacity)
        val activeRows = if (isPortrait) (count + cols - 1) / cols else rows
        val activeCols = if (isPortrait) cols else (count + rows - 1) / rows

        for (i in 0 until maxCapacity) {
            val button = gridButtons.getOrNull(i) ?: continue
            val wrapper = button.parent as? View

            val r = if (isPortrait) i / cols else i % rows
            val cIndex = if (isPortrait) i % cols else i / rows
            val isSlotVisible = (r < activeRows) && (cIndex < activeCols)

            wrapper?.visibility = if (isSlotVisible) View.VISIBLE else View.GONE
            button.visibility = if (isSlotVisible) View.VISIBLE else View.GONE

            if (isSlotVisible && wrapper != null) {
                val params = wrapper.layoutParams as? GridLayout.LayoutParams
                if (params != null) {
                    val c = if (isPortrait) cIndex else cols - 1 - cIndex
                    params.rowSpec = GridLayout.spec(r, 1, GridLayout.FILL, 1f)
                    params.columnSpec = GridLayout.spec(c, 1, GridLayout.FILL, 1f)
                    wrapper.layoutParams = params
                }
            }

            if (!isSlotVisible) {
                continue
            }

            val action = customActions.getOrNull(i)
            if (action != null) {
                val customAction = action.fetchDrawable(context)
                if (customAction != null) {
                    button.imageTintList = foregroundTint
                    button.setImageDrawable(customAction.mIcon)
                    button.isEnabled = true
                    button.alpha = context.resources.getFloat(
                        R.dimen.control_bar_enabled_button_alpha
                    )
                    button.setOnClickListener {
                        onCustomActionClicked?.invoke(action)
                    }
                } else {
                    bindPlaceholder(button)
                }
            } else {
                bindPlaceholder(button)
            }
        }
        needsGridRebuild = false
        lastBuiltPortrait = isPortrait
    }

    @VisibleForTesting
    open fun getGridColumns(context: Context, isPortrait: Boolean): Int {
        return if (isPortrait) {
            context.resources.getInteger(R.integer.control_bar_overflow_portrait_columns)
        } else {
            context.resources.getInteger(R.integer.control_bar_overflow_landscape_max_columns)
        }
    }

    @VisibleForTesting
    open fun getGridRows(context: Context, isPortrait: Boolean): Int {
        return if (isPortrait) {
            context.resources.getInteger(R.integer.control_bar_overflow_portrait_max_rows)
        } else {
            context.resources.getInteger(R.integer.control_bar_overflow_landscape_rows)
        }
    }

    private fun bindPlaceholder(button: ImageButton) {
        button.setImageResource(R.drawable.action_placeholder)
        button.imageTintList = null
        button.isEnabled = false
        button.alpha = button.context.resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
        button.setOnClickListener(null)
    }
}
