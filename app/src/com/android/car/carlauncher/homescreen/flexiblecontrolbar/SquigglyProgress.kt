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
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.animation.DecelerateInterpolator
import androidx.annotation.VisibleForTesting

/**
 * A progress drawable that renders a squiggly wave progress bar with smooth
 * transition decay and amplitude animations for media playback.
 *
 * Ported from Core Android SystemUI's SquigglyProgress
 * (`frameworks/base/packages/SystemUI/src/com/android/systemui/media/controls/ui/drawable/SquigglyProgress.kt`)
 * with enhancements for car launcher media controls, non-interactive decay, and
 * seamless end cap geometry.
 */
class SquigglyProgress : Drawable() {

    private val wavePaint = Paint()
    private val linePaint = Paint()
    private val path = Path()

    @VisibleForTesting internal var heightFraction = 0f
    private var heightAnimator: ValueAnimator? = null
    private var phaseOffset = 0f
    private var lastFrameTime = -1L

    // Distance over which amplitude drops to zero, in wavelengths.
    private val transitionPeriods = 1.5f

    // Wave endpoint fraction when playback is at start.
    private val minWaveEndpoint = 0.2f

    // Wave endpoint fraction when playback matches wave endpoint.
    private val matchedWaveEndpoint = 0.6f

    // Horizontal length of the sine wave
    var waveLength = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidateSelf()
        }

    // Height of each peak of the sine wave
    var lineAmplitude = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidateSelf()
        }

    // Line speed in px per second
    var phaseSpeed = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidateSelf()
        }

    // Progress stroke width, both for wave and solid line
    var strokeWidth = 0f
        set(value) {
            if (field == value) return
            field = value
            wavePaint.strokeWidth = value
            linePaint.strokeWidth = value
            invalidateSelf()
        }

    // Width of the seekbar thumb to align interactive track endpoints
    var thumbWidth = 0f
        set(value) {
            val clamped = value.coerceAtLeast(0f)
            if (field == clamped) return
            field = clamped
            invalidateSelf()
        }

    // Enables a transition region where wave amplitude decays linearly.
    var transitionEnabled = true
        set(value) {
            field = value
            invalidateSelf()
        }

    init {
        wavePaint.strokeCap = Paint.Cap.ROUND
        linePaint.strokeCap = Paint.Cap.ROUND
        linePaint.style = Paint.Style.STROKE
        wavePaint.style = Paint.Style.STROKE
        setColors(Color.WHITE, Color.DKGRAY)
    }

    var animate: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (field) {
                lastFrameTime = SystemClock.uptimeMillis()
            }
            heightAnimator?.cancel()
            heightAnimator = ValueAnimator.ofFloat(heightFraction, if (value) 1f else 0f).apply {
                if (value) {
                    startDelay = 60
                    duration = ANIMATION_DURATION_START_MS
                } else {
                    duration = ANIMATION_DURATION_STOP_MS
                }
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    heightFraction = it.animatedValue as Float
                    invalidateSelf()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        heightAnimator = null
                    }
                })
                start()
            }
            invalidateSelf()
        }

    override fun draw(canvas: Canvas) {
        if (animate) {
            invalidateSelf()
            val now = SystemClock.uptimeMillis()
            if (lastFrameTime != -1L) {
                phaseOffset += (now - lastFrameTime) / 1000f * phaseSpeed
                phaseOffset %= waveLength
            }
            lastFrameTime = now
        }

        val progress = level / 10_000f
        val totalWidth = bounds.width().toFloat()
        if (totalWidth <= 0f) return

        // In interactive mode, compute thumb position to match AbsSeekBar with thumbOffset = 0
        val available = (totalWidth - thumbWidth).coerceAtLeast(0f)
        val thumbPos = (progress * available + 0.5f).toInt().toFloat()
        val thumbCenter = thumbPos + thumbWidth / 2f

        val totalProgressPx = if (transitionEnabled) totalWidth * progress else thumbCenter
        val waveProgressPx =
            totalWidth *
                if (!transitionEnabled || progress > matchedWaveEndpoint) {
                    progress
                } else {
                    lerp(
                        minWaveEndpoint,
                        matchedWaveEndpoint,
                        lerpInv(0f, matchedWaveEndpoint, progress)
                    )
                }

        // Build continuous wavy path past totalWidth to avoid boundary fold-backs
        val waveStart = -phaseOffset - waveLength / 2f
        val waveEnd = totalWidth + waveLength

        // Computes amplitude for a wave segment
        val computeAmplitude: (Float, Float) -> Float = { x, sign ->
            if (transitionEnabled) {
                val length = transitionPeriods * waveLength
                val coeff =
                    lerpInvSat(waveProgressPx + length / 2f, waveProgressPx - length / 2f, x)
                sign * heightFraction * lineAmplitude * coeff
            } else {
                sign * heightFraction * lineAmplitude
            }
        }

        // Reset path object to start position
        path.rewind()
        path.moveTo(waveStart, 0f)

        // Build the wave by half-wavelength steps
        var currentX = waveStart
        var waveSign = 1f
        var currentAmp = computeAmplitude(currentX, waveSign)
        val dist = waveLength / 2f
        while (currentX < waveEnd) {
            waveSign = -waveSign
            val nextX = currentX + dist
            val midX = currentX + dist / 2f
            val nextAmp = computeAmplitude(nextX, waveSign)
            path.cubicTo(midX, currentAmp, midX, nextAmp, nextX, nextAmp)
            currentAmp = nextAmp
            currentX = nextX
        }

        // Translate canvas to vertical center of progress bar
        val clipTop = lineAmplitude + strokeWidth
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.centerY().toFloat())

        // 1. Draw active wave portion
        if (progress > 0f) {
            canvas.save()
            canvas.clipRect(0f, -1f * clipTop, totalProgressPx, clipTop)
            canvas.drawPath(path, wavePaint)
            canvas.restore()

            // Draw round start cap for active wave
            val exactY = computeExactYAtX(0f, waveStart, waveLength, computeAmplitude)
            canvas.save()
            canvas.clipRect(-1f * clipTop, -1f * clipTop, 0f, clipTop)
            canvas.drawPoint(0f, exactY, wavePaint)
            canvas.restore()
        }

        // 2. Draw remaining track
        if (transitionEnabled) {
            if (totalProgressPx < totalWidth) {
                canvas.save()
                canvas.clipRect(totalProgressPx, -1f * clipTop, totalWidth, clipTop)
                canvas.drawPath(path, linePaint)
                canvas.restore()
            }

            // Draw start cap for inactive track when at 0% progress
            if (progress == 0f) {
                val exactY = computeExactYAtX(0f, waveStart, waveLength, computeAmplitude)
                canvas.save()
                canvas.clipRect(-1f * clipTop, -1f * clipTop, 0f, clipTop)
                canvas.drawPoint(0f, exactY, linePaint)
                canvas.restore()
            }

            // Draw round end cap at totalWidth matching wave/line position and state
            val endExactY = computeExactYAtX(totalWidth, waveStart, waveLength, computeAmplitude)
            val endPaint = if (totalProgressPx >= totalWidth) wavePaint else linePaint
            canvas.save()
            canvas.clipRect(totalWidth, -1f * clipTop, totalWidth + clipTop, clipTop)
            canvas.drawPoint(totalWidth, endExactY, endPaint)
            canvas.restore()
        } else {
            if (progress < 1f) {
                canvas.drawLine(thumbCenter, 0f, totalWidth, 0f, linePaint)
            }
        }

        canvas.restore()
    }

    private fun computeExactYAtX(
        targetX: Float,
        waveStart: Float,
        waveLength: Float,
        computeAmplitude: (Float, Float) -> Float
    ): Float {
        if (waveLength <= 0f) return 0f

        val dist = waveLength / 2f
        var currentX = waveStart
        var waveSign = 1f

        // Find the bezier segment that spans across targetX
        while (currentX <= targetX) {
            waveSign = -waveSign
            val nextX = currentX + dist
            if (nextX > targetX) {
                val a0 = computeAmplitude(currentX, -waveSign)
                val a1 = computeAmplitude(nextX, waveSign)
                val k = (targetX - currentX) / dist

                // Solve f(t) = t^3 - 1.5*t^2 + 1.5*t - k = 0 using Newton-Raphson
                var t = k
                for (i in 0 until 4) {
                    val f = t * t * t - 1.5f * t * t + 1.5f * t - k
                    val fPrime = 3f * t * t - 3f * t + 1.5f
                    t -= f / fPrime
                }
                val sT = 3f * t * t - 2f * t * t * t
                return a0 + (a1 - a0) * sT
            }
            currentX = nextX
        }
        return 0f
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun setColorFilter(colorFilter: ColorFilter?) {
        wavePaint.colorFilter = colorFilter
        linePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun setAlpha(alpha: Int) {
        wavePaint.alpha = alpha
        linePaint.alpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = wavePaint.alpha

    override fun setTint(tintColor: Int) {
        wavePaint.color = tintColor
        invalidateSelf()
    }

    override fun setTintList(tint: ColorStateList?) {
        if (tint == null) return
        wavePaint.color = tint.defaultColor
        invalidateSelf()
    }

    override fun onLevelChange(level: Int): Boolean {
        invalidateSelf()
        return true
    }

    fun setColors(activeColor: Int, inactiveColor: Int) {
        wavePaint.color = activeColor
        linePaint.color = inactiveColor
        invalidateSelf()
    }

    private fun lerp(start: Float, stop: Float, amount: Float): Float =
        start + (stop - start) * amount

    private fun lerpInv(start: Float, stop: Float, value: Float): Float =
        if (start != stop) (value - start) / (stop - start) else 0f

    private fun lerpInvSat(start: Float, stop: Float, value: Float): Float =
        lerpInv(start, stop, value).coerceIn(0f, 1f)

    companion object {
        private const val ANIMATION_DURATION_START_MS = 800L
        private const val ANIMATION_DURATION_STOP_MS = 550L
    }
}
