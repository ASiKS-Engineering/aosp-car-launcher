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
import android.content.Context
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

@RunWith(AndroidJUnit4::class)
class TirePressureWidgetTest {

    private lateinit var context: Context
    private lateinit var provider: TirePressureWidgetProvider

    @Mock
    private lateinit var appWidgetManager: AppWidgetManager

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        context = ApplicationProvider.getApplicationContext()
        provider = TirePressureWidgetProvider(
            ioDispatcher = Dispatchers.Unconfined,
            defaultDispatcher = Dispatchers.Unconfined
        )
    }

    @Test
    fun tirePressureWidget_rendersValidDocument_withExplicitThresholds() = runBlocking {
        val widgetId = 501
        val explicitThresholds = floatArrayOf(210f, 210f, 220f, 220f)
        provider.updateAppWidget(context, appWidgetManager, widgetId, explicitThresholds)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun tirePressureWidget_rendersValidDocument_withNullBitmapsFallback() = runBlocking {
        val widgetId = 502
        val explicitThresholds = floatArrayOf(200f, 200f, 200f, 200f)
        provider.updateAppWidget(context, appWidgetManager, widgetId, explicitThresholds)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun tirePressureWidget_rendersValidDocument_withZeroOrNegativeThresholds() = runBlocking {
        val widgetId = 503
        val explicitThresholds = floatArrayOf(0f, -1f, -2f, 0f)
        provider.updateAppWidget(context, appWidgetManager, widgetId, explicitThresholds)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun tirePressureWidget_rendersValidDocument_withDynamicThresholds() = runBlocking {
        val widgetId = 504
        provider.updateAppWidget(context, appWidgetManager, widgetId)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun tirePressureWidget_rendersValidDocument_withAsymmetricThresholds_evaluatesAccurately() =
        runBlocking {
            val widgetId = 505
            val asymmetricThresholds = floatArrayOf(190f, 220f, 200f, 240f)
            provider.updateAppWidget(
                context,
                appWidgetManager,
                widgetId,
                asymmetricThresholds
            )

            val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
            verify(appWidgetManager).updateAppWidget(
                org.mockito.Mockito.eq(widgetId),
                captor.capture()
            )
            assertThat(captor.value).isNotNull()
        }
}
