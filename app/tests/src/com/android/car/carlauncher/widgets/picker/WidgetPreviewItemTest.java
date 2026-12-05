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

package com.android.car.carlauncher.widgets.picker;

import static com.google.common.truth.Truth.assertThat;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class WidgetPreviewItemTest {
    @Test
    public void testWidgetPreviewItemStateManagement() {
        String label = "Preview Label";
        int layoutId = 123;
        int imageId = 456;
        ComponentName componentName = new ComponentName("com.test.package", "com.test.Class");

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = layoutId;
        info.previewImage = imageId;
        info.provider = componentName;

        WidgetPreviewItem item = new WidgetPreviewItem(label, info);

        assertThat(item.getLabel()).isEqualTo(label);
        assertThat(item.getInfo().previewLayout).isEqualTo(layoutId);
        assertThat(item.getInfo().previewImage).isEqualTo(imageId);
        assertThat(item.getPackageName()).isEqualTo("com.test.package");
        assertThat(item.getComponentName()).isEqualTo(componentName);
    }

    @Test
    public void testWidgetPreviewItem_nullLabel() {
        ComponentName componentName = new ComponentName("pkg", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = 1;
        info.previewImage = 2;
        info.provider = componentName;

        WidgetPreviewItem item = new WidgetPreviewItem(null, info);
        assertThat(item.getLabel()).isNull();
        assertThat(item.getPackageName()).isEqualTo("pkg");
        assertThat(item.getComponentName()).isEqualTo(componentName);
    }
}
