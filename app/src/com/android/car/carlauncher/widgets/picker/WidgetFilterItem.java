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

import android.graphics.drawable.Drawable;

/**
 * Represents an application item in the widget picker.
 *
 * TODO: b/515446214 - Migrate this class to Kotlin.
 */
public class WidgetFilterItem {
    private final String mLabel;
    private final Drawable mIcon;
    private final String mPackageName;

    /**
     * @param label The label of the app.
     * @param icon The icon of the app.
     * @param packageName The package name of the app.
     */
    public WidgetFilterItem(String label, Drawable icon, String packageName) {
        mLabel = label;
        mIcon = icon;
        mPackageName = packageName;
    }

    /**
     * Returns the label of the app.
     */
    public String getLabel() {
        return mLabel;
    }

    /**
     * Returns the icon of the app.
     */
    public Drawable getIcon() {
        return mIcon;
    }

    /**
     * Returns the package name of the app.
     */
    public String getPackageName() {
        return mPackageName;
    }
}
