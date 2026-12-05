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
import android.graphics.Outline
import android.util.AttributeSet
import android.util.Log
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import com.android.car.apps.common.imaging.ImageBinder
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarPanel
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel

/**
 * Size-aware custom layout panel displaying Media updates.
 *
 * Core layout implementation: Inflates control_bar_media_core.xml by default
 * and binds metadata and seek progress streams. Null-safely binds buttons
 * and album art to remain compatible with parent orientation containers.
 */
class AdaptiveMediaControlBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private class LayoutViewHolder(val root: View) {
        val coreControls: View? = root.findViewById(R.id.core_controls)

        val titleView: TextView? = root.findViewById(R.id.title)
        val subtitleView: TextView? = root.findViewById(R.id.subtitle)
        val albumArtView: ImageView? = root.findViewById(R.id.album_art)
        val appIconView: ImageView? = root.findViewById(R.id.app_icon)
        val playPauseBtn: ImageButton? = root.findViewById(R.id.play_pause_button)
        val skipPrevBtn: ImageButton? = root.findViewById(R.id.playback_action_id1)
        val skipNextBtn: ImageButton? = root.findViewById(R.id.playback_action_id2)
        val responsiveSeekBar: ResponsiveSeekBar? = root.findViewById(R.id.playback_seek_bar)
        val additionalControlsView: AdditionalControlsView? = root.findViewById(
            R.id.additional_controls_view
        )
    }

    private val enabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
    }
    private val disabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
    }

    private var activeHolder: LayoutViewHolder? = null
    private var albumArtBinder: ImageBinder<MediaItemMetadata.ArtworkRef>? = null

    private var currentLayoutResId: Int = 0
    private var stableWidth: Int = 0
    private var stableHeight: Int = 0
    private var lastMediaUiState: MediaUiState? = null
    private var lastPlaybackProgress: PlaybackProgress? = null
    private val customAuxiliaryPanels = LinkedHashSet<ControlBarPanel>()

    var onPlayPauseClickListener: (() -> Unit)? = null
    var onSkipNextClickListener: (() -> Unit)? = null
    var onSkipPrevClickListener: (() -> Unit)? = null
    var onSeekListener: ((Double) -> Unit)? = null
    var onCardClickListener: (() -> Unit)? = null
    var onCustomActionClickListener: ((PlaybackViewModel.RawCustomPlaybackAction) -> Unit)? = null
    var onContainersChangedListener: (() -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            stableWidth = w
            stableHeight = h

            val aspectRatioThreshold =
                resources.getFloat(R.dimen.control_bar_aspect_ratio_threshold)

            val isPortrait = (w.toFloat() / h.toFloat()) < aspectRatioThreshold
            val targetLayoutResId = if (isPortrait) {
                R.layout.control_bar_media_portrait
            } else {
                R.layout.control_bar_media_landscape
            }

            val updateLayout = {
                if (isPortrait) {
                    applyPortraitThresholds(h.toFloat())
                    adjustPortraitLayout(h, w)
                } else {
                    applyLandscapeThresholds(w.toFloat())
                }

                updateSeekBarState()
            }

            if (currentLayoutResId != targetLayoutResId) {
                if (isAttachedToWindow) {
                    // Post inflation to the main thread to avoid IllegalStateException,
                    // as modifying the view hierarchy during an active layout pass is forbidden.
                    post {
                        if (currentLayoutResId != targetLayoutResId) {
                            setLayoutResource(targetLayoutResId)
                            currentLayoutResId = targetLayoutResId
                        }
                        updateLayout()
                    }
                } else {
                    setLayoutResource(targetLayoutResId)
                    currentLayoutResId = targetLayoutResId
                    updateLayout()
                }
            } else {
                if (isAttachedToWindow) {
                    post { updateLayout() }
                } else {
                    updateLayout()
                }
            }
        }
    }

    fun setMediaUiState(uiState: MediaUiState) {
        lastMediaUiState = uiState
        val holder = activeHolder ?: return
        updateHolderData(holder, uiState)
    }

    fun setMediaProgress(progress: PlaybackProgress) {
        lastPlaybackProgress = progress
        val holder = activeHolder ?: return
        if (progress.hasTime()) {
            holder.responsiveSeekBar?.updateProgress(progress)
        }
        updateSeekBarState()
    }

    fun getAdditionalControlsView(): AdditionalControlsView? {
        return activeHolder?.additionalControlsView
    }

    /**
     * Registers a custom auxiliary panel controller into the active additional controls view
     * and preserves it across responsive layout reflows (e.g. portrait/landscape switches).
     */
    fun registerAuxiliaryPanel(panel: ControlBarPanel) {
        customAuxiliaryPanels.add(panel)
        getAdditionalControlsView()?.registerPanelController(panel)
    }

    /**
     * Unregisters a custom auxiliary panel controller.
     */
    fun unregisterAuxiliaryPanel(panel: ControlBarPanel) {
        customAuxiliaryPanels.remove(panel)
        getAdditionalControlsView()?.unregisterPanelController(panel)
    }

    /**
     * Set the active layout resource dynamically, performing lazy inflation.
     */
    private fun setLayoutResource(layoutResId: Int) {
        if (currentLayoutResId == layoutResId) return
        logDebug("setLayoutResource: Inflating layout $layoutResId")

        removeAllViews()
        activeHolder = null
        albumArtBinder = null

        val view = LayoutInflater.from(context).inflate(layoutResId, this, false)
        addView(view)

        val holder = LayoutViewHolder(view)
        activeHolder = holder

        holder.albumArtView?.let { artView ->
            val max = resources.getInteger(
                com.android.car.media.common.R.integer.media_items_bitmap_max_size_px
            )
            albumArtBinder = ImageBinder(
                ImageBinder.PlaceholderType.FOREGROUND,
                Size(max, max)
            ) { drawable ->
                artView.setImageDrawable(drawable)
            }
        }

        holder.appIconView?.let { iconView ->
            iconView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            iconView.clipToOutline = true
        }

        holder.additionalControlsView?.let { additionalControlsView ->
            for (customPanel in customAuxiliaryPanels) {
                additionalControlsView.registerPanelController(customPanel)
            }
        }

        executeInteractiveBindings(holder)

        lastMediaUiState?.let { updateHolderData(holder, it) }
        lastPlaybackProgress?.let { progress ->
            if (progress.hasTime()) {
                holder.responsiveSeekBar?.updateProgress(progress)
            }
        }

        updateSeekBarState()

        onContainersChangedListener?.invoke()
    }

    private fun executeInteractiveBindings(holder: LayoutViewHolder) {
        holder.skipNextBtn?.setOnClickListener { onSkipNextClickListener?.invoke() }
        holder.skipPrevBtn?.setOnClickListener { onSkipPrevClickListener?.invoke() }
        holder.playPauseBtn?.setOnClickListener { onPlayPauseClickListener?.invoke() }
        this.setOnClickListener { onCardClickListener?.invoke() }
        holder.additionalControlsView?.onCustomActionClicked = { action ->
            onCustomActionClickListener?.invoke(action)
        }

        holder.responsiveSeekBar?.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {}
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    seekBar?.parent?.requestDisallowInterceptTouchEvent(true)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val progressVal = seekBar?.progress ?: return
                    val maxVal = seekBar.max
                    if (maxVal > 0) {
                        val fraction = progressVal.toDouble() / maxVal.toDouble()
                        onSeekListener?.invoke(fraction)
                    }
                }
            }
        )
    }

    private fun updateHolderData(holder: LayoutViewHolder, uiState: MediaUiState) {
        val hasTitle = !uiState.title.isNullOrEmpty()
        holder.titleView?.text = if (hasTitle) {
            uiState.title
        } else {
            context.getString(R.string.flexible_control_bar_default_song_title)
        }
        holder.subtitleView?.text = if (hasTitle) {
            uiState.subtitle
        } else {
            context.getString(R.string.flexible_control_bar_default_song_subtitle)
        }

        albumArtBinder?.let { binder ->
            uiState.mediaSource?.loadImage(binder, context, uiState.artworkRef)
                ?: binder.setImage(context, uiState.artworkRef)
        }

        holder.appIconView?.let { iconView ->
            val defaultIcon = context.getDrawable(R.drawable.ic_media)
            iconView.setImageDrawable(uiState.appIcon ?: defaultIcon)
        }

        holder.skipNextBtn?.let { setButtonEnabled(it, uiState.canSkipNext) }
        holder.skipPrevBtn?.let { setButtonEnabled(it, uiState.canSkipPrev) }
        holder.playPauseBtn?.isSelected = uiState.isPlaying
        holder.additionalControlsView?.overflowPanelController?.setCustomActions(
            uiState.customActions
        )
        holder.additionalControlsView?.queuePanelController?.isEnabled = uiState.hasQueue
        updateSeekBarState()
    }

    private fun updateSeekBarState() {
        val seekBar = activeHolder?.responsiveSeekBar ?: return
        val progress = lastPlaybackProgress
        val hasTime = progress?.hasTime() ?: true
        val isSeekable = lastMediaUiState?.isSeekable ?: true

        if (!hasTime) {
            seekBar.visibility = View.INVISIBLE
            seekBar.isPlaying = false
            return
        }

        seekBar.visibility = View.VISIBLE
        val smallHeightThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_small_height_threshold
        )
        val isHeightSufficient = stableHeight.toFloat() >= smallHeightThreshold
        seekBar.isInteractive = isSeekable && isHeightSufficient
        seekBar.isPlaying = lastMediaUiState?.isPlaying ?: false
    }

    /**
     * Adjusts album art and core controls height in portrait mode to protect core controls
     * minimum content height while scaling album art within allowable dimension bounds.
     */
    private fun adjustPortraitLayout(totalHeight: Int, totalWidth: Int) {
        val holder = activeHolder ?: return
        val artView = holder.albumArtView ?: return
        val coreView = holder.coreControls ?: return
        val artParams = artView.layoutParams as? ConstraintLayout.LayoutParams
        val coreParams = coreView.layoutParams as? ConstraintLayout.LayoutParams

        val isArtVisible = artView.isVisible
        val artMarginTop = if (isArtVisible) (artParams?.topMargin ?: 0) else 0
        val coreMarginTop = if (isArtVisible) {
            coreParams?.topMargin ?: 0
        } else {
            coreParams?.goneTopMargin?.takeIf { it != ConstraintLayout.LayoutParams.UNSET }
                ?: (coreParams?.topMargin ?: 0)
        }
        val coreMarginBottom = coreParams?.bottomMargin ?: 0
        val toggleBarSize = holder.additionalControlsView?.toggleBarSize ?: 0

        val nonContentHeight = artMarginTop + coreMarginTop + coreMarginBottom + toggleBarSize
        val usableHeight = maxOf(0, totalHeight - nonContentHeight)

        // Measure core controls minimum height
        val coreMarginStart = coreParams?.leftMargin ?: 0
        val coreMarginEnd = coreParams?.rightMargin ?: 0
        val coreWidth = maxOf(0, totalWidth - coreMarginStart - coreMarginEnd)

        val widthSpec = MeasureSpec.makeMeasureSpec(coreWidth, MeasureSpec.EXACTLY)
        val heightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        coreView.measure(widthSpec, heightSpec)
        val minCoreHeight = coreView.measuredHeight

        // Calculate target album art height
        val targetArtHeight = if (isArtVisible) {
            val maxArt = resources.getDimensionPixelSize(R.dimen.control_bar_album_art_max_height)
            val minArt = resources.getDimensionPixelSize(R.dimen.control_bar_album_art_min_height)
            (usableHeight - minCoreHeight).coerceIn(minArt, maxArt)
        } else {
            0
        }

        // Apply calculated heights
        if (artParams != null && artParams.height != targetArtHeight) {
            artParams.height = targetArtHeight
            artView.layoutParams = artParams
        }

        if (coreParams != null) {
            val targetCoreHeight = maxOf(0, usableHeight - targetArtHeight)
            if (coreParams.height != targetCoreHeight) {
                coreParams.height = targetCoreHeight
                coreView.layoutParams = coreParams
            }
        }
    }

    private fun applyPortraitThresholds(heightPx: Float) {
        val holder = activeHolder ?: return

        val smallThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_small_height_threshold
        )
        val mediumThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_medium_height_threshold
        )

        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        when {
            heightPx < smallThreshold -> {
                holder.albumArtView?.visibility = View.GONE
                holder.additionalControlsView?.visibility = View.GONE
                appIconSpace?.visibility = View.VISIBLE
            }
            heightPx < mediumThreshold -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.additionalControlsView?.visibility = View.GONE
                appIconSpace?.visibility = View.GONE
            }
            else -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.additionalControlsView?.visibility = View.VISIBLE
                appIconSpace?.visibility = View.GONE
            }
        }
    }

    private fun applyLandscapeThresholds(widthPx: Float) {
        val holder = activeHolder ?: return
        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        appIconSpace?.visibility = View.VISIBLE

        val narrowThreshold = resources.getDimension(
            R.dimen.control_bar_landscape_narrow_width_threshold
        )
        val mediumThreshold = resources.getDimension(
            R.dimen.control_bar_landscape_medium_width_threshold
        )

        when {
            widthPx < narrowThreshold -> {
                holder.albumArtView?.visibility = View.GONE
                holder.additionalControlsView?.visibility = View.GONE
            }
            widthPx < mediumThreshold -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.additionalControlsView?.visibility = View.GONE
            }
            else -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.additionalControlsView?.visibility = View.VISIBLE
            }
        }
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    private fun setButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) enabledButtonAlpha else disabledButtonAlpha
    }

    companion object {
        private const val TAG = "AdaptiveMediaControlBar"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
}
