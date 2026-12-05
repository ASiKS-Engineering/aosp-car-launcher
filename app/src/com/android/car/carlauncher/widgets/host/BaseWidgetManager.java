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

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.Objects;

/**
 * Base class to manage a single active widget host request (bind or configure).
 * Launches a {@link WidgetTrampolineActivity} in a new task to handle intents
 * and collect results asynchronously via a {@link ResultReceiver}.
 */
@MainThread
public abstract class BaseWidgetManager {
    private static final String TAG = "BaseWidgetManager";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final int STATUS_STARTED = 100;
    public static final String EXTRA_TASK_ID = "extra_task_id";
    private static final long DEBOUNCE_INTERVAL_MS = 500L;

    /**
     * Callback interface for the results of the widget operation.
     */
    public interface Callback {
        /**
         * Called when the widget operation (bind or configure) succeeds.
         */
        void onSuccess(int widgetId, @NonNull AppWidgetProviderInfo info, @NonNull String configId);

        /**
         * Called when the widget operation (bind or configure) fails or is canceled.
         */
        void onFailure(int widgetId, @NonNull String configId);
    }

    @VisibleForTesting
    interface Clock {
        long uptimeMillis();
    }

    private final Context mContext;
    private final Callback mCallback;
    private final Clock mClock;

    @Nullable
    private PendingWidgetRequest mActiveRequest;

    protected BaseWidgetManager(@NonNull Context context, @NonNull Callback callback) {
        this(context, callback, SystemClock::uptimeMillis);
    }

    @VisibleForTesting
    BaseWidgetManager(@NonNull Context context, @NonNull Callback callback, @NonNull Clock clock) {
        mContext = Objects.requireNonNull(context, "context cannot be null")
                .getApplicationContext();
        mCallback = Objects.requireNonNull(callback, "callback cannot be null");
        mClock = Objects.requireNonNull(clock, "clock cannot be null");
    }

    /**
     * Starts the widget operation. Cancels any active request for a different widget first,
     * or replaces the active request if retrying for the same widget.
     */
    public final void start(@NonNull String configId, int widgetId,
            @NonNull AppWidgetProviderInfo info) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            throw new IllegalArgumentException("widgetId cannot be INVALID_APPWIDGET_ID");
        }
        Objects.requireNonNull(configId, "configId cannot be null");
        Objects.requireNonNull(info, "info cannot be null");

        if (mActiveRequest != null) {
            if (!mActiveRequest.mConfigId.equals(configId)
                    || mActiveRequest.mWidgetId != widgetId) {
                if (DEBUG) {
                    Log.d(TAG, "New request for diff widget (configId: " + configId
                            + ", widgetId: " + widgetId + "). Canceling active widgetId: "
                            + mActiveRequest.mWidgetId);
                }
                cancelActiveRequest();
            } else if (mClock.uptimeMillis() - mActiveRequest.mRequestTimestamp
                    < DEBOUNCE_INTERVAL_MS) {
                if (DEBUG) {
                    Log.d(TAG, "Request debounced for configId: " + configId);
                }
                return;
            }
        }

        PendingWidgetRequest request = new PendingWidgetRequest(configId, widgetId, info,
                mClock.uptimeMillis());
        mActiveRequest = request;

        if (DEBUG) {
            Log.d(TAG, "Launching trampoline for widgetId: " + request.mWidgetId);
        }

        // TODO(b/529455107): Configuration change like day/night might destroy the host and
        // not pass the update back correctly. Investigate and fix it.
        ResultReceiver resultReceiver = new ResultReceiver(new Handler(Looper.getMainLooper())) {
            @Override
            protected void onReceiveResult(int resultCode, Bundle resultData) {
                if (resultCode == STATUS_STARTED) {
                    if (DEBUG) {
                        Log.d(TAG, "Trampoline started for widgetId: " + request.mWidgetId);
                    }
                } else {
                    handleTrampolineResult(request, resultCode, resultData);
                }
            }
        };

        Intent trampolineIntent = createTrampolineIntent(mContext, request, resultReceiver);
        trampolineIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);

        try {
            mContext.startActivity(trampolineIntent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch trampoline activity for widgetId: "
                    + request.mWidgetId, e);
            PendingWidgetRequest abandoned = mActiveRequest;
            mActiveRequest = null;
            mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
        }
    }

    /**
     * Cancels the currently active request.
     */
    public final void cancelActiveRequest() {
        if (mActiveRequest == null) {
            return;
        }
        if (DEBUG) {
            Log.w(TAG, "Explicitly canceling active request for widgetId: "
                    + mActiveRequest.mWidgetId);
        }
        PendingWidgetRequest abandoned = mActiveRequest;
        mActiveRequest = null;
        mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
    }

    @NonNull
    protected Intent createIntent(@NonNull PendingWidgetRequest request) {
        throw new UnsupportedOperationException(
                "Subclasses must implement createIntent() if they use the default"
                        + " createTrampolineIntent() implementation.");
    }

    /**
     * Creates the intent to launch the {@link WidgetTrampolineActivity}.
     * Default implementation launches in target intent mode.
     */
    @NonNull
    protected Intent createTrampolineIntent(@NonNull Context context,
            @NonNull PendingWidgetRequest request, @NonNull ResultReceiver resultReceiver) {
        Intent targetIntent = createIntent(request);
        return WidgetTrampolineActivity.createIntent(context, targetIntent, resultReceiver);
    }

    private void handleTrampolineResult(@NonNull PendingWidgetRequest request, int resultCode,
            @Nullable Bundle resultData) {
        if (mActiveRequest != request) {
            Log.w(TAG, "Received result for a stale request. Ignoring.");
            return;
        }

        PendingWidgetRequest current = mActiveRequest;

        Intent data = resultData != null
                ? resultData.getParcelable(Intent.EXTRA_INTENT, Intent.class)
                : null;

        if (resultCode == Activity.RESULT_OK && data == null) {
            Log.w(TAG, "Trampoline returned RESULT_OK but data was null");
        }

        boolean success = resultCode == Activity.RESULT_OK && data != null;

        int returnedWidgetId = data != null
                ? data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID)
                : AppWidgetManager.INVALID_APPWIDGET_ID;

        if (returnedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                && returnedWidgetId != current.mWidgetId) {
            Log.w(TAG, "Received result for widgetId " + returnedWidgetId
                    + " but expected " + current.mWidgetId + ". Ignoring late result.");
            return;
        }

        mActiveRequest = null;

        if (DEBUG) {
            Log.d(TAG, "Trampoline result for widgetId: " + current.mWidgetId
                    + ", success: " + success);
        }

        if (success) {
            mCallback.onSuccess(current.mWidgetId, current.mInfo, current.mConfigId);
        } else {
            mCallback.onFailure(current.mWidgetId, current.mConfigId);
        }
    }
}
