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

import android.content.Context;
import android.content.Intent;
import android.os.ResultReceiver;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;

/**
 * Manager to handle widget configuration flows.
 */
@MainThread
public class WidgetConfigManager extends BaseWidgetManager {

    public WidgetConfigManager(@NonNull Context context, @NonNull Callback callback) {
        super(context, callback);
    }


    @NonNull
    @Override
    protected Intent createTrampolineIntent(@NonNull Context context,
            @NonNull PendingWidgetRequest request, @NonNull ResultReceiver resultReceiver) {
        return WidgetTrampolineActivity.createConfigIntent(context, request.mWidgetId,
                resultReceiver);
    }
}
