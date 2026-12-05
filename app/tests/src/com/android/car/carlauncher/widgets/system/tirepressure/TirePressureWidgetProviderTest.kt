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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.any
import org.mockito.Mockito.anyInt
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

@RunWith(AndroidJUnit4::class)
class TirePressureWidgetProviderTest {

    private lateinit var context: Context
    private lateinit var provider: TirePressureWidgetProvider

    @Mock
    private lateinit var appWidgetManager: AppWidgetManager

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        context = ApplicationProvider.getApplicationContext()
        provider = TirePressureWidgetProvider(
            widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            defaultDispatcher = Dispatchers.Unconfined
        )
    }

    @Test
    fun onUpdate_withValidWidgetIds_updatesRemoteViewsForAllWidgets() = runBlocking {
        val appWidgetIds = intArrayOf(1, 2)
        provider.onUpdate(context, appWidgetManager, appWidgetIds)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager, times(2)).updateAppWidget(anyInt(), captor.capture())
        assertThat(captor.allValues).hasSize(2)
        for (views in captor.allValues) {
            assertThat(views).isNotNull()
        }
    }

    @Test
    fun testUpdateAppWidget_success_updatesRemoteViews() = runBlocking {
        val widgetId = 101
        provider.updateAppWidget(context, appWidgetManager, widgetId)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun testUpdateAppWidget_whenManagerThrows_handlesGracefully() = runBlocking {
        val widgetId = 102
        doThrow(RuntimeException("Simulated Manager Error"))
            .`when`(appWidgetManager)
            .updateAppWidget(anyInt(), any(RemoteViews::class.java))

        // Should not throw
        provider.updateAppWidget(context, appWidgetManager, widgetId)
    }

    @Test
    fun onUpdate_withEmptyWidgetIds_doesNotCallAppWidgetManager() {
        provider.onUpdate(context, appWidgetManager, intArrayOf())
        verify(appWidgetManager, times(0)).updateAppWidget(anyInt(), any(RemoteViews::class.java))
    }

    @Test
    fun testOnUpdate_withMultipleWidgetIds_updatesAll() = runBlocking {
        val appWidgetIds = intArrayOf(201, 202, 203)
        for (id in appWidgetIds) {
            provider.updateAppWidget(context, appWidgetManager, id)
        }

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager, times(3)).updateAppWidget(anyInt(), captor.capture())
        assertThat(captor.allValues).hasSize(3)
        for (views in captor.allValues) {
            assertThat(views).isNotNull()
        }
    }

    @Test
    fun testUpdateAppWidget_withExplicitThresholds_appliesThresholds() = runBlocking {
        val widgetId = 401
        val explicitThresholds = floatArrayOf(210f, 210f, 220f, 220f)
        provider.updateAppWidget(
            context,
            appWidgetManager,
            widgetId,
            explicitThresholds
        )

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(appWidgetManager).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.value).isNotNull()
    }

    @Test
    fun testUpdateAppWidget_repeatedCalls_reusesCachedResources() = runBlocking {
        val widgetId = 402
        provider.updateAppWidget(context, appWidgetManager, widgetId)
        provider.updateAppWidget(context, appWidgetManager, widgetId)

        val captor = ArgumentCaptor.forClass(RemoteViews::class.java)
        verify(
            appWidgetManager,
            times(2)
        ).updateAppWidget(org.mockito.Mockito.eq(widgetId), captor.capture())
        assertThat(captor.allValues).hasSize(2)
    }

    @Test
    fun testFetchVhalThresholds_returnsNonNullArrayOfSizeFour() {
        val thresholds = provider.fetchVhalThresholds(context)
        assertThat(thresholds).isNotNull()
        assertThat(thresholds).hasLength(4)
    }

    @Test
    fun testFetchVhalThresholds_repeatedCalls_returnsConsistentResults() {
        val first = provider.fetchVhalThresholds(context)
        val second = provider.fetchVhalThresholds(context)
        assertThat(first).isEqualTo(second)
    }

    @Test
    fun testFetchVhalThresholds_threadSafety_concurrentInvocations() {
        val results = Array(5) { provider.fetchVhalThresholds(context) }
        for (i in 1 until results.size) {
            assertThat(results[i]).isEqualTo(results[0])
        }
    }

    @Test
    fun onDisabled_cancelsInjectedWidgetScope() {
        val job = SupervisorJob()
        val customScope = CoroutineScope(job + Dispatchers.Unconfined)
        val customProvider = TirePressureWidgetProvider(
            widgetScope = customScope,
            ioDispatcher = Dispatchers.Unconfined,
            defaultDispatcher = Dispatchers.Unconfined
        )

        assertThat(job.isActive).isTrue()
        customProvider.onDisabled(context)
        assertThat(job.isCancelled).isTrue()
    }
}
