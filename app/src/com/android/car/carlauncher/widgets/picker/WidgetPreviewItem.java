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

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Represents a widget preview item to be displayed in the widget picker.
 */
public class WidgetPreviewItem {
    private final String mLabel;
    private final AppWidgetProviderInfo mInfo;

    /**
     * @param label The label for the widget preview.
     * @param info  The AppWidgetProviderInfo of the widget provider.
     */
    public WidgetPreviewItem(@Nullable String label, @NonNull AppWidgetProviderInfo info) {
        mLabel = label;
        mInfo = info;
    }

    /**
     * Returns the label for the widget preview.
     */
    @Nullable
    public String getLabel() {
        return mLabel;
    }

    /**
     * Returns the package name of the widget.
     */
    @NonNull
    public String getPackageName() {
        return mInfo.provider.getPackageName();
    }

    /**
     * Returns the ComponentName of the widget provider.
     */
    @NonNull
    public ComponentName getComponentName() {
        return mInfo.provider;
    }

    /**
     * Returns the AppWidgetProviderInfo of the widget provider.
     */
    @NonNull
    public AppWidgetProviderInfo getInfo() {
        return mInfo;
    }
}
