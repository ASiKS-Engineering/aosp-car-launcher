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

package com.android.car.carlauncher.widgets;

import android.content.ComponentName;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Represents the configuration of a widget hosted by the launcher.
 *
 * @param id          The unique ID of the widget configuration.
 * @param provider    The ComponentName of the widget provider.
 * @param appWidgetId The system-allocated app widget ID, or INVALID_APPWIDGET_ID.
 */
public record WidgetConfiguration(
        @NonNull String id,
        @NonNull ComponentName provider,
        int appWidgetId,
        int width,
        int height) {

    /**
     * Compact constructor to enforce null checks.
     */
    public WidgetConfiguration {
        Objects.requireNonNull(id, "id cannot be null");
        Objects.requireNonNull(provider, "provider cannot be null");
    }
}
