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

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock

@RunWith(AndroidJUnit4::class)
class SquigglyProgressTest {

    private lateinit var drawable: SquigglyProgress

    @Before
    fun setUp() {
        drawable = SquigglyProgress().apply {
            waveLength = TEST_WAVELENGTH
            lineAmplitude = TEST_AMPLITUDE
            phaseSpeed = TEST_PHASE_SPEED
            strokeWidth = TEST_STROKE_WIDTH
            thumbWidth = TEST_THUMB_WIDTH
        }
    }

    @Test
    fun testInitialProperties() {
        assertEquals(PixelFormat.TRANSLUCENT, drawable.opacity)
        assertFalse(drawable.animate)
        assertEquals(ALPHA_OPAQUE, drawable.alpha)
    }

    @Test
    fun testAnimate_true_setsAnimate() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            drawable.animate = true
            assertTrue(drawable.animate)
        }
    }

    @Test
    fun testAnimate_false_setsAnimate() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            drawable.animate = true
            drawable.animate = false
            assertFalse(drawable.animate)
        }
    }

    @Test
    fun testOnLevelChange() {
        assertTrue(drawable.setLevel(TEST_LEVEL_HALF))
        assertTrue(drawable.setLevel(TEST_LEVEL_FOUR_THOUSAND))
    }

    @Test
    fun testSetColors_updatesAlphaAndDrawsWithoutError() {
        drawable.setColors(Color.RED, Color.BLUE)
        drawable.alpha = TEST_ALPHA
        assertEquals(TEST_ALPHA, drawable.alpha)

        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_HALF)
        drawable.draw(canvas)
    }

    @Test
    fun testSetTint_updatesTintAndDrawsWithoutError() {
        drawable.setTint(Color.GREEN)
        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_HALF)
        drawable.draw(canvas)
    }

    @Test
    fun testDraw_withZeroProgress_drawsBackgroundTrack() {
        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_ZERO)
        drawable.draw(canvas)
    }

    @Test
    fun testDraw_withZeroProgress_interactiveMode_drawsFlatLineWithoutError() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_ZERO)
        drawable.draw(canvas)
    }

    @Test
    fun testDraw_withSmallProgress_drawsActiveAndBackground() {
        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_SMALL)
        drawable.draw(canvas)
    }

    @Test
    fun testDraw_withMaxProgress_interactiveMode_drawsWaveWithoutError() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_MAX)
        drawable.draw(canvas)
    }

    @Test
    fun testDraw_interactive_zeroProgress_startsLineAtThumbCenterAndSkipsWave() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.thumbWidth = TEST_THUMB_WIDTH
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_ZERO)

        drawable.draw(canvas)

        val expectedThumbCenter = TEST_THUMB_WIDTH / 2f
        val expectedTotalWidth = TEST_BOUND_WIDTH.toFloat()

        org.mockito.Mockito.verify(canvas).drawLine(
            org.mockito.Mockito.eq(expectedThumbCenter),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.any()
        )
        org.mockito.Mockito.verify(canvas, org.mockito.Mockito.never()).drawPath(
            org.mockito.Mockito.any(),
            org.mockito.Mockito.any()
        )
    }

    @Test
    fun testDraw_interactive_maxProgress_endsWaveAtThumbCenterAndSkipsLine() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.thumbWidth = TEST_THUMB_WIDTH
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_MAX)

        drawable.draw(canvas)

        val expectedThumbCenter = TEST_BOUND_WIDTH.toFloat() - TEST_THUMB_WIDTH / 2f

        org.mockito.Mockito.verify(canvas).clipRect(
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.eq(expectedThumbCenter),
            org.mockito.Mockito.anyFloat()
        )
        org.mockito.Mockito.verify(canvas, org.mockito.Mockito.never()).drawLine(
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.any()
        )
    }

    @Test
    fun testDraw_interactive_midProgress_splitsAtThumbCenter() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.thumbWidth = TEST_THUMB_WIDTH
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_HALF)

        drawable.draw(canvas)

        val progress = TEST_LEVEL_HALF / 10_000f
        val available = (TEST_BOUND_WIDTH - TEST_THUMB_WIDTH).coerceAtLeast(0f)
        val expectedThumbCenter = (progress * available + 0.5f).toInt() + TEST_THUMB_WIDTH / 2f
        val expectedTotalWidth = TEST_BOUND_WIDTH.toFloat()

        org.mockito.Mockito.verify(canvas).clipRect(
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.eq(expectedThumbCenter),
            org.mockito.Mockito.anyFloat()
        )
        org.mockito.Mockito.verify(canvas).drawLine(
            org.mockito.Mockito.eq(expectedThumbCenter),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.any()
        )
    }

    @Test
    fun testDraw_interactive_customThumbWidth_adaptsEndpointsAccurately() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = false
        drawable.thumbWidth = TEST_CUSTOM_THUMB_WIDTH
        drawable.setBounds(0, 0, TEST_CUSTOM_BOUND_WIDTH, TEST_BOUND_HEIGHT)

        val expectedZeroCenter = TEST_CUSTOM_THUMB_WIDTH / 2f
        val expectedMaxCenter = TEST_CUSTOM_BOUND_WIDTH.toFloat() - TEST_CUSTOM_THUMB_WIDTH / 2f

        drawable.setLevel(TEST_LEVEL_ZERO)
        drawable.draw(canvas)
        org.mockito.Mockito.verify(canvas).drawLine(
            org.mockito.Mockito.eq(expectedZeroCenter),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.eq(TEST_CUSTOM_BOUND_WIDTH.toFloat()),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.any()
        )

        val canvas2 = mock(Canvas::class.java)
        drawable.setLevel(TEST_LEVEL_MAX)
        drawable.draw(canvas2)
        org.mockito.Mockito.verify(canvas2).clipRect(
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.eq(expectedMaxCenter),
            org.mockito.Mockito.anyFloat()
        )
    }

    @Test
    fun testDraw_nonInteractive_zeroProgress_drawsFullTrackAndCaps() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = true
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_ZERO)

        drawable.draw(canvas)

        val expectedTotalWidth = TEST_BOUND_WIDTH.toFloat()

        org.mockito.Mockito.verify(canvas).clipRect(
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.anyFloat()
        )
        org.mockito.Mockito.verify(canvas).drawPoint(
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.any()
        )
    }

    @Test
    fun testDraw_nonInteractive_maxProgress_drawsEndCapAtTotalWidth() {
        val canvas = mock(Canvas::class.java)
        drawable.transitionEnabled = true
        drawable.setBounds(0, 0, TEST_BOUND_WIDTH, TEST_BOUND_HEIGHT)
        drawable.setLevel(TEST_LEVEL_MAX)

        drawable.draw(canvas)

        val expectedTotalWidth = TEST_BOUND_WIDTH.toFloat()

        org.mockito.Mockito.verify(canvas).clipRect(
            org.mockito.Mockito.eq(0f),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.anyFloat()
        )
        org.mockito.Mockito.verify(canvas).drawPoint(
            org.mockito.Mockito.eq(expectedTotalWidth),
            org.mockito.Mockito.anyFloat(),
            org.mockito.Mockito.any()
        )
    }

    @Test
    fun testThumbWidth_negativeValue_coercedToZero() {
        drawable.thumbWidth = -10f
        assertEquals(0f, drawable.thumbWidth)
    }

    companion object {
        private const val ALPHA_OPAQUE = 255
        private const val TEST_ALPHA = 200
        private const val TEST_BOUND_WIDTH = 500
        private const val TEST_BOUND_HEIGHT = 50
        private const val TEST_CUSTOM_BOUND_WIDTH = 400
        private const val TEST_CUSTOM_THUMB_WIDTH = 40f
        private const val TEST_LEVEL_ZERO = 0
        private const val TEST_LEVEL_SMALL = 400
        private const val TEST_LEVEL_FOUR_THOUSAND = 4000
        private const val TEST_LEVEL_HALF = 5000
        private const val TEST_LEVEL_MAX = 10000
        private const val TEST_WAVELENGTH = 100f
        private const val TEST_AMPLITUDE = 16f
        private const val TEST_PHASE_SPEED = 8f
        private const val TEST_STROKE_WIDTH = 4f
        private const val TEST_THUMB_WIDTH = 20f
    }
}
