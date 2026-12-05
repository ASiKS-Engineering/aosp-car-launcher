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

package com.android.car.carlauncher.widgets.host;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.Mockito.mock;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.os.ResultReceiver;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class WidgetConfigManagerTest {
    private AppWidgetProviderInfo mInfo;
    private WidgetConfigManager mManager;

    @Before
    public void setUp() {
        mManager = new WidgetConfigManager(ApplicationProvider.getApplicationContext(),
                mock(BaseWidgetManager.Callback.class));

        mInfo = new AppWidgetProviderInfo();
        mInfo.provider = new ComponentName("com.android.car.carlauncher", "FakeProvider");
        mInfo.configure = new ComponentName("com.android.car.carlauncher", "FakeConfigActivity");
    }


    @Test
    public void testCreateTrampolineIntent_buildsCorrectConfigIntent() {
        String configId = "config_1";
        int widgetId = 100;
        PendingWidgetRequest request = new PendingWidgetRequest(configId, widgetId, mInfo);
        ResultReceiver receiver = new ResultReceiver(null);

        Intent intent = mManager.createTrampolineIntent(
                ApplicationProvider.getApplicationContext(), request, receiver);

        assertThat(intent).isNotNull();
        assertThat(intent.getComponent().getClassName())
                .isEqualTo(WidgetTrampolineActivity.class.getName());
        assertThat(intent.getIntExtra(WidgetTrampolineActivity.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID)).isEqualTo(widgetId);
        assertThat(intent.getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                ResultReceiver.class)).isEqualTo(receiver);
    }
}
