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

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarPanel
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.HistoryPanelController
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.MediaDataConsumerPanel
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.OverflowPanelController
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.QueuePanelController
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

/**
 * Custom view that encapsulates the sliding action panel, scrim, and action buttons.
 * Handles touch gestures, visibility toggling, button selection states, and dynamic
 * auxiliary panel registrations.
 */
class AdditionalControlsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val isPortrait: Boolean

    private var slidingPanel: View? = null
    private var dragHandle: View? = null
    private var scrim: View? = null
    private var additionalControls: View? = null

    private var _isPanelOpen = false
    val isPanelOpen: Boolean
        get() = _isPanelOpen

    val toggleBarSize: Int
        get() = if (additionalControls?.visibility == View.VISIBLE) {
            resources.getDimensionPixelSize(R.dimen.control_bar_additional_panel_size)
        } else {
            0
        }

    /** ID of the active toggle button ([View.NO_ID] if closed). Panel drawers are mutually exclusive. */
    private var activeButtonId: Int = View.NO_ID
    private var startTouchCoord = 0f
    private var startTranslation = 0f
    private var velocityTracker: VelocityTracker? = null
    private var isDragging = false
    private var boundsAnimator: ValueAnimator? = null
    private var layoutChangeListener: View.OnLayoutChangeListener? = null

    val overflowPanelController = OverflowPanelController()
    val queuePanelController = QueuePanelController()
    val historyPanelController = HistoryPanelController()

    private val _panelControllers = CopyOnWriteArrayList<ControlBarPanel>()

    val panelControllers: List<ControlBarPanel>
        get() = _panelControllers

    var onCustomActionClicked: ((PlaybackViewModel.RawCustomPlaybackAction) -> Unit)?
        get() = overflowPanelController.onCustomActionClicked
        set(value) {
            overflowPanelController.onCustomActionClicked = value
        }

    private var activeLifecycleOwner: LifecycleOwner? = null
    private var activePlaybackViewModel: PlaybackViewModel? = null
    private var activePlaybackCardViewModel: PlaybackCardViewModel? = null

    init {
        val typedArray = context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.AdditionalControlsView,
            defStyleAttr,
            0
        )
        isPortrait = try {
            typedArray.getBoolean(R.styleable.AdditionalControlsView_isPortrait, false)
        } finally {
            typedArray.recycle()
        }

        _panelControllers.addAll(
            listOf(overflowPanelController, queuePanelController, historyPanelController)
        )
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        logDebug("onFinishInflate called")

        slidingPanel = findViewById(R.id.sliding_panel)
        dragHandle = findViewById(R.id.panel_drag_handle)
        scrim = findViewById(R.id.panel_scrim)

        logDebug("Views bound. slidingPanel: $slidingPanel, scrim: $scrim")

        setupItemDecorations()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        (parent as? View)?.let { parentView ->
            bindControls(parentView)
            setupListeners()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        layoutChangeListener?.let { slidingPanel?.removeOnLayoutChangeListener(it) }
        layoutChangeListener = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw || h != oldh) {
            updatePanelBounds(animate = false, forceWidth = w, forceHeight = h)
        }
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        additionalControls?.visibility = visibility
        if (visibility == View.GONE) {
            closePanel()
        }
    }

    /**
     * Registers an auxiliary panel controller into the sliding drawer.
     * Automatically wires callbacks, binds toggle button if attached, and forwards media models.
     */
    fun registerPanelController(panel: ControlBarPanel) {
        if (_panelControllers.contains(panel)) return
        _panelControllers.add(panel)

        wirePanelCallbacks(panel)

        (parent as? View)?.let { parentView ->
            panel.bindToggleButton(parentView)
            setupPanelButtonListener(parentView, panel)
        }

        if (panel is MediaDataConsumerPanel) {
            val lifecycleOwner = activeLifecycleOwner
            val playbackViewModel = activePlaybackViewModel
            val playbackCardViewModel = activePlaybackCardViewModel
            if (lifecycleOwner != null &&
                playbackViewModel != null &&
                playbackCardViewModel != null
            ) {
                panel.bindMediaData(
                    this,
                    lifecycleOwner,
                    playbackViewModel,
                    playbackCardViewModel
                )
            }
        }
    }

    /**
     * Unregisters an auxiliary panel controller from the sliding drawer.
     * Closes the drawer if the unregistered panel is currently open.
     */
    fun unregisterPanelController(panel: ControlBarPanel) {
        if (!_panelControllers.contains(panel)) return

        if (activeButtonId == panel.toggleButtonId) {
            if (_isPanelOpen) {
                closePanel()
            }
            clearButtonSelection()
        }

        findViewInContainerOrSelf(panel.toggleButtonId)?.setOnClickListener(null)
        panel.onCloseRequested = null
        panel.onContentUpdatedWhileOpen = null
        _panelControllers.remove(panel)
    }

    fun bindMediaPanels(
        lifecycleOwner: LifecycleOwner,
        playbackViewModel: PlaybackViewModel,
        playbackCardViewModel: PlaybackCardViewModel
    ) {
        activeLifecycleOwner = lifecycleOwner
        activePlaybackViewModel = playbackViewModel
        activePlaybackCardViewModel = playbackCardViewModel

        panelControllers.filterIsInstance<MediaDataConsumerPanel>().forEach {
            it.bindMediaData(this, lifecycleOwner, playbackViewModel, playbackCardViewModel)
        }
    }

    fun openPanel() {
        val panel = slidingPanel ?: return
        val portrait = isPortrait
        val isFullyOpen = if (portrait) {
            panel.translationY == 0f
        } else {
            panel.translationX == 0f
        }

        if (_isPanelOpen && isFullyOpen) return

        logDebug("openPanel called")
        _isPanelOpen = true
        val activePanel = panelControllers.find { it.toggleButtonId == activeButtonId }
        if (activePanel != null) {
            val container = findViewById<View>(activePanel.containerViewId)
            if (container != null) {
                activePanel.onPanelOpened(context, container, isPortrait)
            }
        }
        panel.visibility = View.VISIBLE
        scrim?.apply {
            if (visibility != View.VISIBLE) {
                alpha = 0f
            }
            val animDuration = getAnimationDurationMs()
            visibility = View.VISIBLE
            animate()
                .alpha(1f)
                .setDuration(animDuration)
                .start()
        }

        val animDuration = getAnimationDurationMs()
        if (portrait) {
            panel.animate()
                .translationY(0f)
                .setDuration(animDuration)
                .setListener(null)
                .start()
        } else {
            panel.animate()
                .translationX(0f)
                .setDuration(animDuration)
                .setListener(null)
                .start()
        }
    }

    fun closePanel() {
        val panel = slidingPanel ?: return
        val portrait = isPortrait
        val isFullyClosed = if (portrait) {
            panel.translationY == panel.height.toFloat()
        } else {
            panel.translationX == -panel.width.toFloat()
        }

        if (!_isPanelOpen && isFullyClosed) return

        logDebug("closePanel called")
        _isPanelOpen = false

        val animDuration = getAnimationDurationMs()
        scrim?.animate()
            ?.alpha(0f)
            ?.setDuration(animDuration)
            ?.setListener(null)
            ?.start()

        for (registered in _panelControllers) {
            setButtonSelected(registered.toggleButtonId, false)
        }

        val listener = object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (!_isPanelOpen) {
                    panel.visibility = View.GONE
                    scrim?.visibility = View.GONE
                    clearButtonSelection()
                }
            }
        }

        if (portrait) {
            panel.animate()
                .translationY(panel.height.toFloat())
                .setDuration(animDuration)
                .setListener(listener)
                .start()
        } else {
            panel.animate()
                .translationX(-panel.width.toFloat())
                .setDuration(animDuration)
                .setListener(listener)
                .start()
        }
    }

    private fun bindControls(container: View) {
        val newAdditional =
            container.findViewById<View>(R.id.additional_controls) ?: additionalControls

        additionalControls = newAdditional
        additionalControls?.visibility = this.visibility

        _panelControllers.forEach { panel ->
            panel.bindToggleButton(container)
            wirePanelCallbacks(panel)
            setupPanelButtonListener(container, panel)
        }
    }

    private fun wirePanelCallbacks(panel: ControlBarPanel) {
        panel.onCloseRequested = {
            if (activeButtonId == panel.toggleButtonId && _isPanelOpen) {
                closePanel()
            }
        }
        panel.onContentUpdatedWhileOpen = {
            if (activeButtonId == panel.toggleButtonId && _isPanelOpen) {
                updatePanelBounds(animate = true)
                val contentContainer = findViewById<View>(panel.containerViewId)
                if (contentContainer != null) {
                    panel.onPanelOpened(context, contentContainer, isPortrait)
                }
            }
        }
    }

    private fun setupPanelButtonListener(container: View, panel: ControlBarPanel) {
        val button = container.findViewById<View>(panel.toggleButtonId)
            ?: findViewInContainerOrSelf(panel.toggleButtonId)
            ?: return

        button.setOnClickListener {
            logDebug("Panel button clicked: ID = ${panel.toggleButtonId}")
            if (_isPanelOpen && activeButtonId == panel.toggleButtonId) {
                closePanel()
            } else {
                selectButton(panel.toggleButtonId)
                openPanel()
            }
        }
    }

    private fun setupItemDecorations() {
        val queueList = findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.queue_list
        )?.recyclerView
        val historyList = findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.history_list
        )?.recyclerView

        val spacing = resources.getDimensionPixelSize(
            R.dimen.control_bar_action_panel_item_spacing
        )
        val isLandscape = !isPortrait

        queueList?.addItemDecoration(SpaceItemDecoration(spacing, isLandscape))
        historyList?.addItemDecoration(SpaceItemDecoration(spacing, isLandscape))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        scrim?.setOnClickListener {
            logDebug("Scrim clicked, closing panel")
            closePanel()
        }

        dragHandle?.setOnTouchListener { v, event ->
            handlePanelTouchEvent(v, event)
        }

        layoutChangeListener?.let { slidingPanel?.removeOnLayoutChangeListener(it) }
        layoutChangeListener =
            View.OnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
                val w = right - left
                val h = bottom - top
                if (!_isPanelOpen) {
                    if (isPortrait) {
                        slidingPanel?.translationY = h.toFloat()
                        slidingPanel?.translationX = 0f
                    } else {
                        slidingPanel?.translationX = -w.toFloat()
                        slidingPanel?.translationY = 0f
                    }
                    slidingPanel?.visibility = View.INVISIBLE
                    scrim?.visibility = View.GONE
                }
            }.also { listener ->
                slidingPanel?.addOnLayoutChangeListener(listener)
            }
    }

    private fun handlePanelTouchEvent(v: View, event: MotionEvent): Boolean {
        val portrait = isPortrait
        val panel = slidingPanel ?: return false
        fun addMovementRaw(e: MotionEvent) {
            val copy = MotionEvent.obtain(e)
            copy.setLocation(e.rawX, e.rawY)
            velocityTracker?.addMovement(copy)
            copy.recycle()
        }
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                v.parent?.requestDisallowInterceptTouchEvent(true)
                startTouchCoord = if (portrait) event.rawY else event.rawX
                startTranslation = if (portrait) panel.translationY else panel.translationX
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                addMovementRaw(event)
                isDragging = false
                true
            }
            MotionEvent.ACTION_MOVE -> {
                addMovementRaw(event)
                val currentCoord = if (portrait) event.rawY else event.rawX
                val diff = currentCoord - startTouchCoord
                val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
                if (abs(diff) > touchSlop) {
                    isDragging = true
                }
                if (portrait) {
                    panel.translationY =
                        (startTranslation + diff).coerceIn(0f, panel.height.toFloat())
                } else {
                    panel.translationX =
                        (startTranslation + diff).coerceIn(-panel.width.toFloat(), 0f)
                }
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                addMovementRaw(event)
                velocityTracker?.computeCurrentVelocity(VELOCITY_UNITS_PIXELS_PER_SECOND)
                val vc = ViewConfiguration.get(context)
                val minFling = vc.scaledMinimumFlingVelocity.toFloat()

                if (!isDragging && event.action == MotionEvent.ACTION_UP) {
                    if (_isPanelOpen) closePanel() else openPanel()
                    v.performClick()
                } else {
                    val dragCloseThreshold = resources.getFloat(
                        R.dimen.control_bar_panel_drag_close_threshold_percentage
                    )
                    val shouldClose = if (portrait) {
                        val yVel = velocityTracker?.yVelocity ?: 0f
                        if (yVel > minFling) {
                            true
                        } else if (yVel < -minFling) {
                            false
                        } else {
                            panel.translationY > panel.height * dragCloseThreshold
                        }
                    } else {
                        val xVel = velocityTracker?.xVelocity ?: 0f
                        if (xVel < -minFling) {
                            true
                        } else if (xVel > minFling) {
                            false
                        } else {
                            panel.translationX < -panel.width * dragCloseThreshold
                        }
                    }
                    if (shouldClose) {
                        closePanel()
                    } else {
                        openPanel()
                    }
                }
                velocityTracker?.recycle()
                velocityTracker = null
                isDragging = false
                true
            }
            else -> false
        }
    }

    private fun findViewInContainerOrSelf(id: Int): View? {
        return (parent as? View)?.findViewById(id) ?: findViewById(id)
    }

    private fun setButtonSelected(buttonId: Int, isSelected: Boolean) {
        findViewInContainerOrSelf(buttonId)?.isSelected = isSelected
    }

    private fun selectButton(buttonId: Int) {
        if (_isPanelOpen && activeButtonId != buttonId && activeButtonId != View.NO_ID) {
            val oldPanel = _panelControllers.find { it.toggleButtonId == activeButtonId }
            oldPanel?.onPanelClosed()
        }
        activeButtonId = buttonId

        for (panel in _panelControllers) {
            setButtonSelected(panel.toggleButtonId, panel.toggleButtonId == buttonId)
        }
        updateContainersVisibility()
        updatePanelBounds(animate = _isPanelOpen)

        val activePanel = _panelControllers.find { it.toggleButtonId == buttonId }
        if (activePanel != null && _isPanelOpen) {
            val container = findViewById<View>(activePanel.containerViewId)
            if (container != null) {
                activePanel.onPanelOpened(context, container, isPortrait)
            }
        }
    }

    private fun clearButtonSelection() {
        val activePanel = _panelControllers.find { it.toggleButtonId == activeButtonId }
        activePanel?.onPanelClosed()
        activeButtonId = View.NO_ID
        for (panel in _panelControllers) {
            setButtonSelected(panel.toggleButtonId, false)
        }
        updateContainersVisibility()
    }

    private fun updatePanelBounds(animate: Boolean, forceWidth: Int = -1, forceHeight: Int = -1) {
        val panel = slidingPanel ?: return
        val layoutParams = panel.layoutParams ?: return
        val portrait = isPortrait

        val totalWidth = if (forceWidth > 0) {
            forceWidth
        } else {
            width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        }
        val totalHeight = if (forceHeight > 0) {
            forceHeight
        } else {
            height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        }
        val maxPercentage = resources.getFloat(R.dimen.control_bar_panel_max_percentage)

        val targetWidthPx: Int
        val targetHeightPx: Int

        val activePanel = _panelControllers.find { it.toggleButtonId == activeButtonId }
        val defaultSize = ((if (portrait) totalHeight else totalWidth) * maxPercentage).toInt()
        val calculatedPx = activePanel?.getTargetSizePx(context, totalWidth, totalHeight, portrait)
            ?: defaultSize

        if (portrait) {
            targetHeightPx = calculatedPx
            targetWidthPx = ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            targetWidthPx = calculatedPx
            targetHeightPx = ViewGroup.LayoutParams.MATCH_PARENT
        }

        fun applyFinalSize(params: ViewGroup.LayoutParams) {
            params.width = targetWidthPx
            params.height = targetHeightPx
        }

        boundsAnimator?.cancel()
        boundsAnimator = null

        val currentWidth = panel.width
        val currentHeight = panel.height

        val shouldAnimate = animate && _isPanelOpen && (
            (!portrait && currentWidth > 0 && targetWidthPx > 0 &&
                currentWidth != targetWidthPx) ||
            (portrait && currentHeight > 0 && targetHeightPx > 0 &&
                currentHeight != targetHeightPx)
        )

        if (shouldAnimate) {
            val animator = if (portrait) {
                ValueAnimator.ofInt(currentHeight, targetHeightPx)
            } else {
                ValueAnimator.ofInt(currentWidth, targetWidthPx)
            }
            animator.duration = getAnimationDurationMs()
            animator.addUpdateListener { anim ->
                val animatedVal = anim.animatedValue as Int
                val params = panel.layoutParams ?: return@addUpdateListener
                if (portrait) {
                    params.height = animatedVal
                    if (params is ConstraintLayout.LayoutParams) {
                        params.matchConstraintPercentHeight = 0f
                    }
                } else {
                    params.width = animatedVal
                    if (params is ConstraintLayout.LayoutParams) {
                        params.matchConstraintPercentWidth = 0f
                    }
                }
                panel.layoutParams = params
                panel.requestLayout()
            }
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    val params = panel.layoutParams ?: return
                    applyFinalSize(params)
                    panel.layoutParams = params
                    panel.requestLayout()
                }
            })
            animator.start()
            boundsAnimator = animator
        } else {
            applyFinalSize(layoutParams)
            panel.layoutParams = layoutParams
            panel.requestLayout()

            if (!_isPanelOpen) {
                if (portrait && targetHeightPx > 0) {
                    panel.translationY = targetHeightPx.toFloat()
                } else if (!portrait && targetWidthPx > 0) {
                    panel.translationX = -targetWidthPx.toFloat()
                }
            }
        }
    }

    private fun updateContainersVisibility() {
        for (panel in _panelControllers) {
            val container = findViewById<View>(panel.containerViewId)
            container?.visibility =
                if (activeButtonId == panel.toggleButtonId) View.VISIBLE else View.GONE
        }
    }

    private fun getAnimationDurationMs(): Long =
        resources.getInteger(R.integer.control_bar_side_panel_animation_duration).toLong()

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    companion object {
        private const val TAG = "AdditionalControlsView"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private const val VELOCITY_UNITS_PIXELS_PER_SECOND = 1000
    }
}

/**
 * ItemDecoration to add spacing between items in the queue and history lists.
 * This replaces layout margins to avoid measurement conflicts with fading edges (b/503116008).
 */
private class SpaceItemDecoration(
    private val space: Int,
    private val isHorizontal: Boolean
) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(
        outRect: android.graphics.Rect,
        view: android.view.View,
        parent: RecyclerView,
        state: RecyclerView.State
    ) {
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION || position >= state.itemCount - 1) return
        if (isHorizontal) {
            if (parent.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                outRect.left = space
            } else {
                outRect.right = space
            }
        } else {
            outRect.bottom = space
        }
    }
}
