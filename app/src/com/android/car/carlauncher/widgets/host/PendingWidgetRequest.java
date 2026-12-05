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

import android.appwidget.AppWidgetProviderInfo;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data class representing an active widget host request.
 */
final class PendingWidgetRequest {
    @NonNull final String mConfigId;
    final int mWidgetId;
    @NonNull final AppWidgetProviderInfo mInfo;
    final long mRequestTimestamp;

    PendingWidgetRequest(@NonNull String configId, int widgetId,
            @NonNull AppWidgetProviderInfo info) {
        this(configId, widgetId, info, 0L);
    }

    PendingWidgetRequest(@NonNull String configId, int widgetId,
            @NonNull AppWidgetProviderInfo info, long requestTimestamp) {
        mConfigId = Objects.requireNonNull(configId, "configId cannot be null");
        mWidgetId = widgetId;
        mInfo = Objects.requireNonNull(info, "info cannot be null");
        mRequestTimestamp = requestTimestamp;
    }
}
