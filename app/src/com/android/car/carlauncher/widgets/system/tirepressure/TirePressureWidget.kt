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

package com.android.car.carlauncher.widgets.system.tirepressure

import android.annotation.SuppressLint
import android.graphics.Bitmap
import androidx.compose.remote.creation.compose.ExperimentalRemoteCreationComposeApi
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteImage
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.layout.RemoteText
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clip
import androidx.compose.remote.creation.compose.modifier.fillMaxHeight
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.fillMaxWidth
import androidx.compose.remote.creation.compose.modifier.height
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.modifier.width
import androidx.compose.remote.creation.compose.shapes.RemoteRoundedCornerShape
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemoteState
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rememberMutableRemoteString
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteColor
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteFloat
import androidx.compose.remote.creation.compose.state.rememberNamedRemoteImageBitmap
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.compose.state.rsp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.createBitmap
import java.text.DecimalFormat

@OptIn(ExperimentalRemoteCreationComposeApi::class)
@SuppressLint("RestrictedApiAndroidX", "RestrictedApi")
@RemoteComposable
@Composable
fun TirePressureWidget(
    flThresholdVal: Float,
    frThresholdVal: Float,
    rlThresholdVal: Float,
    rrThresholdVal: Float,
    carShadowBitmap: ImageBitmap?,
    carBodyBitmap: ImageBitmap?,
    carWidthDp: Float = 408f,
    carHeightDp: Float = 260f,
    conversionFactor: Float = 0.1450377f,
    unitText: String = "PSI",
    errorText: String = "Unable to communicate with Car"
) {
    // 1. Resolve Theme Colors & Corner Shape (Mapped by OemTokenSupport on Host side)
    val backgroundColor = rememberNamedRemoteColor(
        "color.car.surface_container_highest",
        Color(0xFFE2E7EE),
        RemoteState.Domain.None
    )
    val cornerRadius = rememberNamedRemoteFloat(
        "car.shape.corner.large",
        RemoteState.Domain.None
    ) { 24f.rf }
    val primaryColor = rememberNamedRemoteColor(
        "color.car.primary",
        Color(0xFF0B57D0),
        RemoteState.Domain.None
    )
    val onSurfaceVariantColor = rememberNamedRemoteColor(
        "color.car.on_surface_variant",
        Color(0xFF444746),
        RemoteState.Domain.None
    )
    val errorColor = rememberNamedRemoteColor(
        "color.car.error",
        Color.Red,
        RemoteState.Domain.None
    )

    // 2. Define Named Bitmaps (Allows Host to inject RRO-resolved bitmaps)
    val carShadow = rememberNamedRemoteImageBitmap("car_shadow", RemoteState.Domain.None) {
        carShadowBitmap ?: createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    val carBody = rememberNamedRemoteImageBitmap("car_body", RemoteState.Domain.None) {
        carBodyBitmap ?: createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    // 3. Define Named Layout Dimensions & Offsets (Host resolves local dimens and injects)
    val carWidth = rememberNamedRemoteFloat("car_width", RemoteState.Domain.None) { carWidthDp.rf }
    val carHeight =
        rememberNamedRemoteFloat("car_height", RemoteState.Domain.None) { carHeightDp.rf }

    // 4. Define VHAL dynamic inputs (Pressure in kPa) - default to negative for error detection
    val flKpa =
        rememberNamedRemoteFloat(
            "car.vhal.tire_pressure.front_left",
            RemoteState.Domain.None
        ) { (-1f).rf }
    val frKpa =
        rememberNamedRemoteFloat(
            "car.vhal.tire_pressure.front_right",
            RemoteState.Domain.None
        ) { (-1f).rf }
    val rlKpa =
        rememberNamedRemoteFloat(
            "car.vhal.tire_pressure.rear_left",
            RemoteState.Domain.None
        ) { (-1f).rf }
    val rrKpa =
        rememberNamedRemoteFloat(
            "car.vhal.tire_pressure.rear_right",
            RemoteState.Domain.None
        ) { (-1f).rf }

    // 5. Define static thresholds as constants baked into the layout (0f if vehicle provides no threshold)
    val flThreshold = RemoteFloat(if (flThresholdVal > 0f) flThresholdVal else 0f)
    val frThreshold = RemoteFloat(if (frThresholdVal > 0f) frThresholdVal else 0f)
    val rlThreshold = RemoteFloat(if (rlThresholdVal > 0f) rlThresholdVal else 0f)
    val rrThreshold = RemoteFloat(if (rrThresholdVal > 0f) rrThresholdVal else 0f)

    // 6. Perform pressure conversion (e.g. kPa to PSI = kPa * conversionFactor)
    val kpaToTargetUnit = RemoteFloat(conversionFactor)

    val df = DecimalFormat("0")
    val flPsiStr = (flKpa * kpaToTargetUnit).toRemoteString(df)
    val frPsiStr = (frKpa * kpaToTargetUnit).toRemoteString(df)
    val rlPsiStr = (rlKpa * kpaToTargetUnit).toRemoteString(df)
    val rrPsiStr = (rrKpa * kpaToTargetUnit).toRemoteString(df)

    // 7. Define comparison conditions (Checks if current pressure is below threshold)
    val flIsLow = flKpa.isLessThan(flThreshold)
    val frIsLow = frKpa.isLessThan(frThreshold)
    val rlIsLow = rlKpa.isLessThan(rlThreshold)
    val rrIsLow = rrKpa.isLessThan(rrThreshold)

    // 7a. Error conditions (negative pressure means unable to communicate with VHAL)
    val zero = 0f.rf
    val flIsError = flKpa.isLessThan(zero)
    val frIsError = frKpa.isLessThan(zero)
    val rlIsError = rlKpa.isLessThan(zero)
    val rrIsError = rrKpa.isLessThan(zero)
    val isError = flIsError or frIsError or rlIsError or rrIsError

    val errorTextStr = isError.select(ifTrue = errorText.rs, ifFalse = "".rs)
    val psiUnitText = isError.select(ifTrue = "".rs, ifFalse = unitText.rs)

    // Override layout dimensions to 0 if error to collapse the car layout
    val finalCarWidth = isError.select(ifTrue = 0f.rf, ifFalse = carWidth)
    val finalCarHeight = isError.select(ifTrue = 0f.rf, ifFalse = carHeight)

    // Override tire pressure texts to empty if error
    val finalFlPsiStr = isError.select(ifTrue = "".rs, ifFalse = flPsiStr)
    val finalFrPsiStr = isError.select(ifTrue = "".rs, ifFalse = frPsiStr)
    val finalRlPsiStr = isError.select(ifTrue = "".rs, ifFalse = rlPsiStr)
    val finalRrPsiStr = isError.select(ifTrue = "".rs, ifFalse = rrPsiStr)

    // 8. Select Colors dynamically using RemoteBoolean.select
    val flColor = flIsLow.select(ifTrue = errorColor, ifFalse = primaryColor)
    val frColor = frIsLow.select(ifTrue = errorColor, ifFalse = primaryColor)
    val rlColor = rlIsLow.select(ifTrue = errorColor, ifFalse = primaryColor)
    val rrColor = rrIsLow.select(ifTrue = errorColor, ifFalse = primaryColor)

    val emptyDesc = rememberMutableRemoteString("")

    // Workaround to force VHAL property and Color token serialization. RemoteCompose compiler
    // prunes named variables that are only used in conversions/text unless tied to drawing/backgrounds.
    RemoteBox(modifier = RemoteModifier.width(flKpa).height(0.rdp).background(backgroundColor))
    RemoteBox(modifier = RemoteModifier.width(frKpa).height(0.rdp).background(backgroundColor))
    RemoteBox(modifier = RemoteModifier.width(rlKpa).height(0.rdp).background(backgroundColor))
    RemoteBox(modifier = RemoteModifier.width(rrKpa).height(0.rdp).background(backgroundColor))
    RemoteBox(modifier = RemoteModifier.width(0.rdp).height(0.rdp).background(primaryColor))
    RemoteBox(
        modifier = RemoteModifier.width(0.rdp).height(0.rdp).background(onSurfaceVariantColor)
    )
    RemoteBox(modifier = RemoteModifier.width(0.rdp).height(0.rdp).background(errorColor))

    // Container Card with background token and corner radius
    val containerModifier = RemoteModifier.fillMaxSize()
        .clip(RemoteRoundedCornerShape(cornerRadius))
        .background(backgroundColor)
        .padding(20.rdp)

    RemoteBox(
        modifier = containerModifier,
        contentAlignment = RemoteAlignment.Center
    ) {
        // 1. Center Car Body Graphic (from resources)
        RemoteBox(
            modifier = RemoteModifier.width(finalCarWidth).height(finalCarHeight),
            contentAlignment = RemoteAlignment.Center
        ) {
            RemoteImage(carShadow, emptyDesc, RemoteModifier.fillMaxSize(), ContentScale.Fit)
            RemoteImage(carBody, emptyDesc, RemoteModifier.fillMaxSize(), ContentScale.Fit)
        }

        // 2. Tire Pressure Readings Overlay (2x2 weighted grid)
        RemoteRow(
            modifier = RemoteModifier.fillMaxSize(),
            verticalAlignment = RemoteAlignment.CenterVertically
        ) {
            // Left Column (50% width, 100% height)
            RemoteColumn(
                modifier = RemoteModifier.weight(1f.rf).fillMaxHeight(),
                horizontalAlignment = RemoteAlignment.CenterHorizontally
            ) {
                // FL Reading (Top-Left quadrant, centered)
                RemoteColumn(
                    modifier = RemoteModifier.weight(1f.rf).fillMaxWidth(),
                    horizontalAlignment = RemoteAlignment.CenterHorizontally,
                    verticalArrangement = RemoteArrangement.Center
                ) {
                    RemoteText(finalFlPsiStr, color = flColor, fontSize = 27.rsp)
                    RemoteText(psiUnitText, color = onSurfaceVariantColor, fontSize = 18.rsp)
                }
                // RL Reading (Bottom-Left quadrant, centered)
                RemoteColumn(
                    modifier = RemoteModifier.weight(1f.rf).fillMaxWidth(),
                    horizontalAlignment = RemoteAlignment.CenterHorizontally,
                    verticalArrangement = RemoteArrangement.Center
                ) {
                    RemoteText(finalRlPsiStr, color = rlColor, fontSize = 27.rsp)
                    RemoteText(psiUnitText, color = onSurfaceVariantColor, fontSize = 18.rsp)
                }
            }

            // Right Column (50% width, 100% height)
            RemoteColumn(
                modifier = RemoteModifier.weight(1f.rf).fillMaxHeight(),
                horizontalAlignment = RemoteAlignment.CenterHorizontally
            ) {
                // FR Reading (Top-Right quadrant, centered)
                RemoteColumn(
                    modifier = RemoteModifier.weight(1f.rf).fillMaxWidth(),
                    horizontalAlignment = RemoteAlignment.CenterHorizontally,
                    verticalArrangement = RemoteArrangement.Center
                ) {
                    RemoteText(finalFrPsiStr, color = frColor, fontSize = 27.rsp)
                    RemoteText(psiUnitText, color = onSurfaceVariantColor, fontSize = 18.rsp)
                }
                // RR Reading (Bottom-Right quadrant, centered)
                RemoteColumn(
                    modifier = RemoteModifier.weight(1f.rf).fillMaxWidth(),
                    horizontalAlignment = RemoteAlignment.CenterHorizontally,
                    verticalArrangement = RemoteArrangement.Center
                ) {
                    RemoteText(finalRrPsiStr, color = rrColor, fontSize = 27.rsp)
                    RemoteText(psiUnitText, color = onSurfaceVariantColor, fontSize = 18.rsp)
                }
            }
        }

        // Error message overlay
        RemoteText(
            text = errorTextStr,
            color = errorColor,
            fontSize = 20.rsp,
        )
    }
}
