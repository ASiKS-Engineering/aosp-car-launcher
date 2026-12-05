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

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.car.Car
import android.car.VehicleAreaWheel
import android.car.VehiclePropertyIds
import android.car.hardware.property.CarPropertyManager
import android.content.Context
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.VisibleForTesting
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.android.car.carlauncher.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AppWidgetProvider for the Tire Pressure Monitoring System (TPMS) widget.
 *
 * Fetches critically low tire pressure thresholds from VHAL (CarPropertyManager) on initialization,
 * decodes and caches car body bitmaps, and compiles the RemoteCompose document for display.
 */
class TirePressureWidgetProvider(
    private val widgetScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val thresholds = withContext(ioDispatcher) {
                    fetchVhalThresholds(context)
                }
                for (appWidgetId in appWidgetIds) {
                    updateAppWidget(context, appWidgetManager, appWidgetId, thresholds)
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        widgetScope.cancel()
        synchronized(bitmapsLock) {
            cachedShadowBitmap = null
            cachedBodyBitmap = null
        }
        synchronized(thresholdsLock) {
            cachedThresholds = null
        }
    }

    /**
     * Decodes and caches car body and shadow drawables as ImageBitmaps.
     */
    private fun initBitmaps(context: Context) {
        if (cachedShadowBitmap == null || cachedBodyBitmap == null) {
            synchronized(bitmapsLock) {
                if (cachedShadowBitmap == null) {
                    cachedShadowBitmap = context.getDrawable(R.drawable.widget_car_shadow)
                        ?.toBitmap()?.asImageBitmap()
                }
                if (cachedBodyBitmap == null) {
                    cachedBodyBitmap = context.getDrawable(R.drawable.widget_car_body)
                        ?.toBitmap()?.asImageBitmap()
                }
            }
        }
    }

    /**
     * Queries critically low tire pressure thresholds per wheel from CarPropertyManager.
     *
     * Returns a FloatArray indexed by [FL, FR, RL, RR] containing threshold in kPa,
     * or [UNSUPPORTED_THRESHOLD_KPA] if the property is not supported on that wheel.
     */
    @VisibleForTesting
    fun fetchVhalThresholds(context: Context): FloatArray {
        cachedThresholds?.takeIf { it.none(Float::isNaN) }?.let { return it.clone() }

        synchronized(thresholdsLock) {
            val cached = cachedThresholds
            if (cached != null && cached.none(Float::isNaN)) {
                return cached.clone()
            }

            val results = cached?.clone() ?: FloatArray(NUM_WHEELS) { Float.NaN }
            var car: Car? = null
            try {
                car = Car.createCar(context.applicationContext)
                val manager = car?.getCarManager(CarPropertyManager::class.java)
                if (manager != null) {
                    for (i in WHEEL_AREAS.indices) {
                        if (results[i].isNaN()) {
                            results[i] = getWheelThreshold(manager, WHEEL_AREAS[i])
                        }
                    }
                    cachedThresholds = results
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to connect to Car service", e)
            } finally {
                car?.disconnect()
            }

            return results.clone()
        }
    }

    private fun getWheelThreshold(manager: CarPropertyManager, areaId: Int): Float = runCatching {
        if (manager.isPropertyAvailable(VehiclePropertyIds.CRITICALLY_LOW_TIRE_PRESSURE, areaId)) {
            manager.getFloatProperty(VehiclePropertyIds.CRITICALLY_LOW_TIRE_PRESSURE, areaId)
        } else {
            UNSUPPORTED_THRESHOLD_KPA
        }
    }.getOrElse { e ->
        Log.w(TAG, "Failed to fetch threshold for area $areaId", e)
        UNSUPPORTED_THRESHOLD_KPA
    }

    /**
     * Compiles the RemoteCompose tire pressure document and applies it to [appWidgetId].
     */
    @VisibleForTesting
    suspend fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        thresholds: FloatArray? = null
    ) {
        try {
            withContext(ioDispatcher) {
                initBitmaps(context)
            }
            val resources = context.resources
            val density = resources.displayMetrics.density
            val carWidthDp = resources.getDimension(R.dimen.widget_car_width) / density
            val carHeightDp = resources.getDimension(R.dimen.widget_car_height) / density
            val conversionFactor = resources.getFloat(
                R.dimen.config_tire_pressure_conversion_factor
            )
            val unitText = context.getString(R.string.widget_tire_pressure_unit)
            val errorText = context.getString(R.string.widget_tire_pressure_error)

            val effectiveThresholds = thresholds ?: withContext(ioDispatcher) {
                fetchVhalThresholds(context)
            }

            val doc = withContext(defaultDispatcher) {
                captureSingleRemoteDocument(context) {
                    TirePressureWidget(
                        flThresholdVal = effectiveThresholds[0],
                        frThresholdVal = effectiveThresholds[1],
                        rlThresholdVal = effectiveThresholds[2],
                        rrThresholdVal = effectiveThresholds[3],
                        carShadowBitmap = cachedShadowBitmap,
                        carBodyBitmap = cachedBodyBitmap,
                        carWidthDp = carWidthDp,
                        carHeightDp = carHeightDp,
                        conversionFactor = conversionFactor,
                        unitText = unitText,
                        errorText = errorText
                    )
                }
            }

            val instructions = RemoteViews.DrawInstructions.Builder(
                listOf(doc.bytes)
            ).build()

            val views = RemoteViews(instructions)

            withContext(ioDispatcher) {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
            if (DEBUG) {
                Log.d(TAG, "Tire pressure widget $appWidgetId updated successfully")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Failed to update widget $appWidgetId", e)
        }
    }

    companion object {
        private const val TAG = "TirePressureWidgetProv"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private const val NUM_WHEELS = 4
        private const val UNSUPPORTED_THRESHOLD_KPA = -2.0f

        private val WHEEL_AREAS = intArrayOf(
            VehicleAreaWheel.WHEEL_LEFT_FRONT,
            VehicleAreaWheel.WHEEL_RIGHT_FRONT,
            VehicleAreaWheel.WHEEL_LEFT_REAR,
            VehicleAreaWheel.WHEEL_RIGHT_REAR
        )

        @Volatile private var cachedShadowBitmap: ImageBitmap? = null
        @Volatile private var cachedBodyBitmap: ImageBitmap? = null
        @Volatile private var cachedThresholds: FloatArray? = null
        private val thresholdsLock = Any()
        private val bitmapsLock = Any()
    }
}
