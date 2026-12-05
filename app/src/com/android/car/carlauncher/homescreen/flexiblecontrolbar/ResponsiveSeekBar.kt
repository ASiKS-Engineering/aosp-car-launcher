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

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import androidx.constraintlayout.widget.ConstraintLayout
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackProgress
import kotlin.math.abs

/**
 * A responsive seek bar component that encapsulates playback progress tracking,
 * timer display, touch gesture handling, and layout visibility transitions.
 */
class ResponsiveSeekBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    override fun dispatchSetPressed(pressed: Boolean) {
        // Do not dispatch pressed state to prevent thumb highlight on parent card press.
    }

    val seekBar: SeekBar
    val timerText: TextView
    val squigglyProgress: SquigglyProgress

    @VisibleForTesting
    var timeProvider: () -> Long = { SystemClock.elapsedRealtime() }

    private var isTrackingTouch: Boolean = false
    private var lastSeekTimestamp: Long = 0L
    private var currentDurationMs: Long = 0L
    private var onSeekBarChangeListener: SeekBar.OnSeekBarChangeListener? = null

    var isPlaying: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            squigglyProgress.animate = value
        }

    var isInteractive: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            seekBar.isEnabled = value
            seekBar.splitTrack = value
            seekBar.thumbOffset = 0
            seekBar.thumb?.alpha = if (value) THUMB_ALPHA_OPAQUE else THUMB_ALPHA_TRANSPARENT
            squigglyProgress.thumbWidth = seekBar.thumb?.intrinsicWidth?.toFloat() ?: 0f
            squigglyProgress.transitionEnabled = !value
        }

    init {
        clipChildren = false
        clipToPadding = false
        LayoutInflater.from(context).inflate(R.layout.responsive_seek_bar, this, true)
        seekBar = findViewById(R.id.playback_seek_bar_child)
        seekBar.max = SEEK_BAR_MAX_PROGRESS
        seekBar.thumbOffset = 0
        seekBar.splitTrack = isInteractive
        timerText = findViewById(R.id.playback_timer)
        val res = context.resources
        squigglyProgress = SquigglyProgress().apply {
            waveLength = res.getDimension(R.dimen.control_bar_seekbar_progress_wavelength)
            lineAmplitude = res.getDimension(R.dimen.control_bar_seekbar_progress_amplitude)
            phaseSpeed = res.getDimension(R.dimen.control_bar_seekbar_progress_phase)
            strokeWidth = res.getDimension(R.dimen.control_bar_seekbar_progress_stroke_width)
            thumbWidth = seekBar.thumb?.intrinsicWidth?.toFloat() ?: 0f

            val activeColor = resolveColor(context, R.attr.oemColorPrimary, Color.WHITE)
            val inactiveColor =
                resolveColor(context, R.attr.oemColorSecondaryContainer, Color.DKGRAY)
            setColors(activeColor, inactiveColor)
            transitionEnabled = !isInteractive
        }
        seekBar.progressDrawable = squigglyProgress
        seekBar.thumb?.alpha = if (isInteractive) THUMB_ALPHA_OPAQUE else THUMB_ALPHA_TRANSPARENT

        // Allow parent vertical scrolling while locking horizontal seek gestures.
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var initialTouchX = 0f
        var initialTouchY = 0f

        @SuppressLint("ClickableViewAccessibility")
        val touchListener = View.OnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialTouchX = event.x
                    initialTouchY = event.y
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(event.x - initialTouchX)
                    val dy = abs(event.y - initialTouchY)
                    if (dy > dx && dy > touchSlop) {
                        // Yield touch back to parent card on vertical scroll.
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        return@OnTouchListener false
                    }
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            false
        }
        seekBar.setOnTouchListener(touchListener)

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    lastSeekTimestamp = timeProvider()
                }
                if ((fromUser || isTrackingTouch) && currentDurationMs > 0) {
                    val fraction = progress.toDouble() / SEEK_BAR_MAX_PROGRESS
                    val scrubbedMs = (currentDurationMs * fraction).toLong()
                    timerText.text = formatTimerText(scrubbedMs, currentDurationMs)
                }
                onSeekBarChangeListener?.onProgressChanged(sb, progress, fromUser)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {
                isTrackingTouch = true
                onSeekBarChangeListener?.onStartTrackingTouch(sb)
            }

            override fun onStopTrackingTouch(sb: SeekBar?) {
                isTrackingTouch = false
                lastSeekTimestamp = timeProvider()
                onSeekBarChangeListener?.onStopTrackingTouch(sb)
            }
        })
    }

    fun setOnSeekBarChangeListener(listener: SeekBar.OnSeekBarChangeListener) {
        onSeekBarChangeListener = listener
    }

    fun updateProgress(progress: PlaybackProgress?) {
        if (progress == null) return

        currentDurationMs = progress.maxProgress
        val now = timeProvider()
        if (isTrackingTouch || (lastSeekTimestamp > 0 &&
                (now - lastSeekTimestamp < POST_SEEK_IGNORE_DURATION_MS))) {
            return
        }

        seekBar.max = SEEK_BAR_MAX_PROGRESS

        val clampedFraction = progress.progressFraction.coerceIn(0.0, 1.0)
        seekBar.progress = (SEEK_BAR_MAX_PROGRESS * clampedFraction).toInt()

        val currentProgressMs = (currentDurationMs * clampedFraction).toLong()
        val formattedTime = formatTimerText(currentProgressMs, currentDurationMs)
        timerText.text = formattedTime
        seekBar.contentDescription = formattedTime
    }

    private fun formatTime(millis: Long, showHours: Boolean): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = if (showHours) (totalSeconds % 3600) / 60 else totalSeconds / 60
        val seconds = totalSeconds % 60
        val secondsPadded = seconds.toString().padStart(2, '0')
        return if (showHours) {
            val minutesPadded = minutes.toString().padStart(2, '0')
            "$hours:$minutesPadded:$secondsPadded"
        } else {
            "$minutes:$secondsPadded"
        }
    }

    private fun formatTimerText(currentMs: Long, durationMs: Long): String {
        if (durationMs <= 0) return DEFAULT_TIMER_TEXT
        val showHours = durationMs >= ONE_HOUR_IN_MS
        val currentStr = formatTime(currentMs, showHours)
        val durationStr = formatTime(durationMs, showHours)
        return "$currentStr / $durationStr"
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = View.MeasureSpec.getSize(widthMeasureSpec)
        val h = View.MeasureSpec.getSize(heightMeasureSpec)

        if (w > 0 && h > 0) {
            val timerWidthThresholdPx = resources.getDimensionPixelSize(
                R.dimen.control_bar_seekbar_timer_width_threshold
            )
            val showTimer = w >= timerWidthThresholdPx
            val targetVisibility = if (showTimer) View.VISIBLE else View.GONE

            if (timerText.visibility != targetVisibility) {
                timerText.visibility = targetVisibility
            }
            squigglyProgress.thumbWidth = seekBar.thumb?.intrinsicWidth?.toFloat() ?: 0f
        }

        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun resolveColor(context: Context, attrResId: Int, defaultColor: Int): Int {
        val typedValue = TypedValue()
        if (!context.theme.resolveAttribute(attrResId, typedValue, true)) {
            return defaultColor
        }
        return if (typedValue.resourceId != 0) {
            context.getColor(typedValue.resourceId)
        } else {
            typedValue.data
        }
    }

    companion object {
        private const val SEEK_BAR_MAX_PROGRESS = 1000
        private const val POST_SEEK_IGNORE_DURATION_MS = 400L
        private const val ONE_HOUR_IN_MS = 3600_000L
        private const val DEFAULT_TIMER_TEXT = "0:00 / 0:00"
        private const val THUMB_ALPHA_OPAQUE = 255
        private const val THUMB_ALPHA_TRANSPARENT = 0
    }
}
