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

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.car.carlauncher.R;
import com.android.car.ui.AlertDialogBuilder;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * Helper class that handles the manual widget pinning flow for CarLauncher,
 * including showing the OEM confirmation dialog and coordinating with PinForwarderActivity.
 */
public class RequestPinFlowHandler extends BroadcastReceiver {
    private static final String TAG = "RequestPinFlowHandler";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private static final String ACTION_MANUAL_PIN_SUFFIX = ".ACTION_MANUAL_PIN_WIDGET";
    private static final String EXTRA_RESPONSE_ACCEPTED = "response_accepted";
    private static final String EXTRA_APPWIDGET_PROVIDER = "appwidget_provider";
    private static final String EXTRA_REPLY_PENDING_INTENT = "reply_pending_intent";

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    static final String PERMISSION_REQUEST_PIN_WIDGET =
            "com.android.car.carlauncher.permission.REQUEST_PIN_WIDGET";

    private final Activity mActivity;
    private final AppWidgetManager mAppWidgetManager;
    private final AppWidgetHost mAppWidgetHost;
    private final WidgetRepository mRepository;
    private final String mDialogTitle;
    private final String mDialogAddButtonText;
    private final String mDialogCancelButtonText;

    private static class PinRequest {
        final ComponentName mProvider;
        final PendingIntent mReplyIntent;
        int mAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

        PinRequest(ComponentName provider, PendingIntent replyIntent) {
            mProvider = provider;
            mReplyIntent = replyIntent;
        }
    }

    private final Queue<PinRequest> mQueue = new ArrayDeque<>();
    private PinRequest mActiveRequest = null;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String actionManualPin = context.getPackageName() + ACTION_MANUAL_PIN_SUFFIX;
        String action = intent.getAction();
        if (actionManualPin.equals(action)) {
            ComponentName provider = intent.getParcelableExtra(EXTRA_APPWIDGET_PROVIDER,
                    ComponentName.class);
            if (provider == null) {
                return;
            }
            PendingIntent replyIntent = intent.getParcelableExtra(EXTRA_REPLY_PENDING_INTENT,
                    PendingIntent.class);
            if (DEBUG) {
                Log.d(TAG, "Received manual pin request for: " + provider
                        + ", replyIntent=" + replyIntent);
            }

            PinRequest request = new PinRequest(provider, replyIntent);
            if (mActiveRequest == null) {
                startFlow(request);
            } else {
                if (DEBUG) {
                    Log.d(TAG, "Flow in progress, queuing request for " + provider);
                }
                mQueue.offer(request);
            }
        }
    }

    public RequestPinFlowHandler(Activity activity, AppWidgetManager appWidgetManager,
                                AppWidgetHost appWidgetHost) {
        mActivity = activity;
        mAppWidgetManager = appWidgetManager;
        mAppWidgetHost = appWidgetHost;
        mRepository = WidgetRepository.getInstance(activity);
        mDialogTitle = activity.getString(R.string.widget_pinning_dialog_title);
        mDialogAddButtonText = activity.getString(R.string.widget_pinning_dialog_add);
        mDialogCancelButtonText = activity.getString(R.string.widget_pinning_dialog_cancel);
    }

    /**
     * Registers the broadcast receiver to listen for manual pinning requests.
     */
    public void register() {
        String actionManualPin = mActivity.getPackageName() + ACTION_MANUAL_PIN_SUFFIX;
        IntentFilter manualPinFilter = new IntentFilter(actionManualPin);
        mActivity.registerReceiver(this,
                manualPinFilter,
                PERMISSION_REQUEST_PIN_WIDGET,
                null,
                Context.RECEIVER_EXPORTED);
    }

    /**
     * Unregisters the broadcast receiver.
     */
    public void unregister() {
        try {
            mActivity.unregisterReceiver(this);
        } catch (Exception e) {
            // ignore
        }
    }

    private void startFlow(PinRequest request) {
        mActiveRequest = request;
        List<AppWidgetProviderInfo> providers = mAppWidgetManager.getInstalledProviders();
        AppWidgetProviderInfo targetInfo = null;
        for (AppWidgetProviderInfo info : providers) {
            if (request.mProvider.equals(info.provider)) {
                targetInfo = info;
                break;
            }
        }
        if (targetInfo != null) {
            showConfirmationDialog(targetInfo);
        } else {
            Log.e(TAG, "Provider not found: " + request.mProvider);
            sendResponse(request.mReplyIntent, false);
            checkQueue();
        }
    }

    private void showConfirmationDialog(AppWidgetProviderInfo targetInfo) {
        // Get user-friendly App Name and Widget Label
        PackageManager pm = mActivity.getPackageManager();
        CharSequence widgetLabel = targetInfo.loadLabel(pm);
        CharSequence appLabel = "";
        try {
            appLabel = pm.getApplicationLabel(
                    pm.getApplicationInfo(mActiveRequest.mProvider.getPackageName(), 0));
        } catch (PackageManager.NameNotFoundException e) {
            appLabel = mActiveRequest.mProvider.getPackageName();
        }

        String message = mActivity.getString(R.string.widget_pinning_dialog_text,
                widgetLabel, appLabel);

        createAlertDialogBuilder()
                .setTitle(mDialogTitle)
                .setMessage(message)
                .setPositiveButton(mDialogAddButtonText, (dialog, which) ->
                        onConfirmationAccepted(targetInfo))
                .setNegativeButton(mDialogCancelButtonText, (dialog, which) -> {
                    if (DEBUG) {
                        Log.d(TAG, "Manual pin request rejected by user");
                    }
                    sendResponse(mActiveRequest.mReplyIntent, false);
                    checkQueue();
                })
                .setOnCancelListener(dialog -> {
                    if (DEBUG) {
                        Log.d(TAG, "Manual pin request dialog cancelled");
                    }
                    sendResponse(mActiveRequest.mReplyIntent, false);
                    checkQueue();
                })
                .show();
    }

    private void onConfirmationAccepted(AppWidgetProviderInfo targetInfo) {
        if (DEBUG) {
            Log.d(TAG, "Manual pin request accepted by user for: " + mActiveRequest.mProvider);
        }
        mRepository.addWidget(mActiveRequest.mProvider);
        sendResponse(mActiveRequest.mReplyIntent, true);
        checkQueue();
    }

    @VisibleForTesting
    static final String KEY_PROVIDERS = "providers";
    @VisibleForTesting
    static final String KEY_REPLY_INTENTS = "reply_intents";
    @VisibleForTesting
    static final String KEY_IDS = "ids";

    /**
     * Saves the current state of the pin request queue and active request.
     */
    public void saveState(@NonNull Bundle outState) {
        ArrayList<ComponentName> providers = new ArrayList<>();
        ArrayList<PendingIntent> replyIntents = new ArrayList<>();
        ArrayList<Integer> ids = new ArrayList<>();

        if (mActiveRequest != null) {
            providers.add(mActiveRequest.mProvider);
            replyIntents.add(mActiveRequest.mReplyIntent);
            ids.add(mActiveRequest.mAppWidgetId);
        }
        for (PinRequest item : mQueue) {
            providers.add(item.mProvider);
            replyIntents.add(item.mReplyIntent);
            ids.add(item.mAppWidgetId);
        }

        outState.putParcelableArrayList(KEY_PROVIDERS, providers);
        outState.putParcelableArrayList(KEY_REPLY_INTENTS, replyIntents);
        outState.putIntegerArrayList(KEY_IDS, ids);
    }

    /**
     * Restores the state of the pin request queue and active request.
     */
    public void restoreState(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }
        ArrayList<ComponentName> providers =
                savedInstanceState.getParcelableArrayList(KEY_PROVIDERS, ComponentName.class);
        ArrayList<PendingIntent> replyIntents =
                savedInstanceState.getParcelableArrayList(KEY_REPLY_INTENTS, PendingIntent.class);
        ArrayList<Integer> ids = savedInstanceState.getIntegerArrayList(KEY_IDS);

        if (providers == null || replyIntents == null || ids == null) {
            return;
        }
        if (providers.size() != replyIntents.size() || providers.size() != ids.size()) {
            Log.e(TAG, "Mismatched state sizes in restoreState");
            return;
        }

        mQueue.clear();
        mActiveRequest = null;

        for (int i = 0; i < providers.size(); i++) {
            PinRequest item = new PinRequest(providers.get(i), replyIntents.get(i));
            item.mAppWidgetId = ids.get(i);
            if (i == 0) {
                mActiveRequest = item;
            } else {
                mQueue.add(item);
            }
        }
        if (mActiveRequest != null
                && mActiveRequest.mAppWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            startFlow(mActiveRequest);
        }
    }

    private void checkQueue() {
        mActiveRequest = null;
        PinRequest nextRequest = mQueue.poll();
        if (nextRequest == null) {
            return;
        }
        if (DEBUG) {
            Log.d(TAG, "Processing next queued request for " + nextRequest.mProvider);
        }
        startFlow(nextRequest);
    }

    @VisibleForTesting
    AlertDialogBuilder createAlertDialogBuilder() {
        return new AlertDialogBuilder(mActivity);
    }

    private void sendResponse(PendingIntent replyIntent, boolean accepted) {
        if (replyIntent == null) {
            Log.e(TAG, "No reply Intent found to send response");
            return;
        }

        Intent response = new Intent();
        response.putExtra(EXTRA_RESPONSE_ACCEPTED, accepted);
        try {
            replyIntent.send(mActivity, 0, response);
            if (DEBUG) {
                Log.d(TAG, "Sent response via PendingIntent: accepted=" + accepted);
            }
        } catch (PendingIntent.CanceledException e) {
            Log.e(TAG, "Reply PendingIntent cancelled", e);
        }
    }


}
