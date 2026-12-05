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

import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.BadParcelableException;
import android.os.Bundle;
import android.os.ResultReceiver;
import android.os.UserHandle;
import android.util.Log;
import android.view.Display;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.IntentSanitizer;

import com.android.car.carlauncher.AppGridActivity;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.WidgetConstants;

import java.util.List;

/**
 * An invisible trampoline activity launched in a new task to handle widget bind and configuration
 * requests, returning results to the calling manager via a {@link ResultReceiver}.
 */
public class WidgetTrampolineActivity extends ComponentActivity {
    private static final String TAG = "WidgetTrampolineAct";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final String EXTRA_TARGET_INTENT = "extra_target_intent";
    public static final String EXTRA_RESULT_RECEIVER = "extra_result_receiver";
    public static final String EXTRA_RESULT_PENDING_INTENT = "extra_result_pending_intent";
    public static final String EXTRA_APPWIDGET_ID = "extra_appwidget_id";
    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    public static final String EXTRA_LAUNCHER_TASK_ID = "extra_launcher_task_id";
    /**
     * Optional boolean extra allowing callers to override whether successful widget configuration
     * should send a broadcast to close the AppGrid. If omitted, defaults to the layout's
     * {@code R.bool.config_widget_save_closes_app_grid} configuration resource.
     */
    public static final String EXTRA_CLOSE_APP_GRID = "extra_close_app_grid";

    private static final int REQUEST_CONFIGURE = 1;

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in launch intent mode
     * with ResultReceiver.
     */
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Intent targetIntent,
            @NonNull ResultReceiver resultReceiver) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(EXTRA_RESULT_RECEIVER, resultReceiver);
        return intent;
    }

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in launch intent mode
     * with PendingIntent.
     */
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Intent targetIntent,
            @NonNull PendingIntent resultPendingIntent) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(EXTRA_RESULT_PENDING_INTENT, resultPendingIntent);
        return intent;
    }

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in config widget mode.
     */
    @NonNull
    public static Intent createConfigIntent(@NonNull Context context, int appWidgetId,
            @NonNull PendingIntent resultPendingIntent) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_APPWIDGET_ID, appWidgetId);
        intent.putExtra(EXTRA_RESULT_PENDING_INTENT, resultPendingIntent);
        return intent;
    }

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in config widget mode
     * with ResultReceiver.
     */
    @NonNull
    public static Intent createConfigIntent(@NonNull Context context, int appWidgetId,
            @NonNull ResultReceiver resultReceiver) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_APPWIDGET_ID, appWidgetId);
        intent.putExtra(EXTRA_RESULT_RECEIVER, resultReceiver);
        return intent;
    }

    @Nullable private ResultReceiver mResultReceiver;
    @Nullable private PendingIntent mResultPendingIntent;
    private boolean mResultSent = false;

    private final ActivityResultLauncher<Intent> mLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            this::handleActivityResult
    );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        if (intent == null) {
            Log.e(TAG, "Trampoline started with null intent!");
            finish();
            return;
        }

        mResultReceiver = intent.getParcelableExtra(EXTRA_RESULT_RECEIVER, ResultReceiver.class);
        mResultPendingIntent = intent.getParcelableExtra(EXTRA_RESULT_PENDING_INTENT,
                PendingIntent.class);
        Intent targetIntent = intent.getParcelableExtra(EXTRA_TARGET_INTENT, Intent.class);
        int appWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);

        boolean isConfigMode = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID;

        if (mResultReceiver == null && mResultPendingIntent == null) {
            Log.e(TAG, "Missing result delivery destination!");
            finish();
            return;
        }

        if (mResultReceiver != null) {
            Bundle statusData = new Bundle();
            statusData.putInt(BaseWidgetManager.EXTRA_TASK_ID, getTaskId());
            mResultReceiver.send(BaseWidgetManager.STATUS_STARTED, statusData);
        }

        if (!isConfigMode && targetIntent == null) {
            Log.e(TAG, "Missing target intent in launch mode!");
            sendResultAndFinish(RESULT_CANCELED, null);
            return;
        }

        if (savedInstanceState != null) {
            if (DEBUG) {
                Log.d(TAG, "Recreated instance, skipping launch");
            }
            return;
        }

        if (isConfigMode) {
            if (DEBUG) {
                Log.d(TAG, "Starting widget configuration for ID: " + appWidgetId);
            }
            int hostId = getResources().getInteger(R.integer.config_appwidget_host_id);
            AppWidgetHost host = new AppWidgetHost(this, hostId);
            try {
                Bundle options = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                        .toBundle();
                host.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0,
                        REQUEST_CONFIGURE, options);
            } catch (Exception e) {
                Log.e(TAG, "Failed to start widget configuration activity", e);
                sendResultAndFinish(RESULT_CANCELED, null);
            }
        } else {
            if (DEBUG) {
                Log.d(TAG, "Launching target intent: " + targetIntent);
            }
            try {
                Intent intentToSanitize = targetIntent;
                if (targetIntent.getComponent() == null) {
                    ComponentName resolvedComponent =
                            targetIntent.resolveActivity(getPackageManager());
                    if (resolvedComponent != null) {
                        intentToSanitize = new Intent(targetIntent);
                        intentToSanitize.setComponent(resolvedComponent);
                    }
                }

                Intent sanitizedIntent = new IntentSanitizer.Builder()
                        .allowComponent(componentName -> {
                            // Allow any component in our own package (includes
                            // WidgetPickerActivity and test stubs)
                            if (componentName.getPackageName().equals(getPackageName())) {
                                return true;
                            }

                            // If it's explicit configure intent
                            if (AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(
                                    targetIntent.getAction())) {
                                int appWidgetIdForConfig = targetIntent.getIntExtra(
                                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                                        AppWidgetManager.INVALID_APPWIDGET_ID);
                                if (appWidgetIdForConfig != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                    AppWidgetProviderInfo info = AppWidgetManager.getInstance(this)
                                            .getAppWidgetInfo(appWidgetIdForConfig);
                                    if (info != null && info.configure != null) {
                                        return info.configure.equals(componentName);
                                    }
                                }
                                return false;
                            }

                            // If it's bind intent (resolved to explicit)
                            if (AppWidgetManager.ACTION_APPWIDGET_BIND.equals(
                                    targetIntent.getAction())) {
                                return isSystemPackage(componentName.getPackageName());
                            }
                            return false;
                        })
                        .allowAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .allowAction(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, Integer.class)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                                ComponentName.class)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,
                                UserHandle.class)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, Bundle.class)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, int[].class)
                        .allowExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS, int[].class)
                        .allowExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_WIDTH, Integer.class)
                        .allowExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_HEIGHT, Integer.class)
                        .allowExtra(WidgetConstants.EXTRA_MAX_WIDGET_WIDTH, Integer.class)
                        .allowExtra(WidgetConstants.EXTRA_MAX_WIDGET_HEIGHT, Integer.class)
                        .allowHistoryStackFlags()
                        .build()
                        .sanitizeByFiltering(intentToSanitize);
                mLauncher.launch(sanitizedIntent);
            } catch (Exception e) {
                Log.e(TAG, "Failed to launch target intent", e);
                sendResultAndFinish(RESULT_CANCELED, null);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode == REQUEST_CONFIGURE) {
            if (DEBUG) {
                Log.d(TAG, "Received config activity result: " + resultCode);
            }
            sendResultAndFinish(resultCode, data);
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void handleActivityResult(@NonNull ActivityResult result) {
        if (DEBUG) {
            Log.d(TAG, "Received target activity result: " + result);
        }
        sendResultAndFinish(result.getResultCode(), result.getData());
    }

    private void sendResultAndFinish(int resultCode, @Nullable Intent data) {
        if (mResultSent) {
            if (DEBUG) {
                Log.d(TAG, "Result already sent, ignoring duplicate call");
            }
            return;
        }
        mResultSent = true;
        if (mResultReceiver != null) {
            Bundle bundle = new Bundle();
            if (data != null) {
                bundle.putParcelable(Intent.EXTRA_INTENT, data);
            }
            mResultReceiver.send(resultCode, bundle);
        } else if (mResultPendingIntent != null) {
            Intent resultIntent = new Intent();
            resultIntent.putExtra(EXTRA_RESULT_CODE, resultCode);
            if (data != null) {
                resultIntent.putExtra(Intent.EXTRA_INTENT, data);
            }
            try {
                mResultPendingIntent.send(this, 0, resultIntent);
            } catch (PendingIntent.CanceledException e) {
                Log.e(TAG, "PendingIntent cancelled", e);
            }
        }

        boolean defaultCloseAppGrid = getResources()
                .getBoolean(R.bool.config_widget_save_closes_app_grid);
        boolean closeAppGrid = defaultCloseAppGrid;
        try {
            if (data != null && data.hasExtra(EXTRA_CLOSE_APP_GRID)) {
                closeAppGrid = data.getBooleanExtra(EXTRA_CLOSE_APP_GRID, defaultCloseAppGrid);
            } else if (getIntent().hasExtra(EXTRA_CLOSE_APP_GRID)) {
                closeAppGrid = getIntent().getBooleanExtra(
                        EXTRA_CLOSE_APP_GRID, defaultCloseAppGrid);
            }
        } catch (BadParcelableException e) {
            Log.e(TAG, "Failed to parse close app grid extra", e);
            closeAppGrid = defaultCloseAppGrid;
        }

        if (resultCode == RESULT_OK && closeAppGrid) {
            if (DEBUG) {
                Log.d(TAG, "Widget configuration successful; sending close AppGrid broadcast");
            }
            Intent closeAppGridIntent = new Intent(AppGridActivity.ACTION_CLOSE_APP_GRID);
            closeAppGridIntent.setPackage(getPackageName());
            int displayId = getDisplay() != null
                    ? getDisplay().getDisplayId() : Display.DEFAULT_DISPLAY;
            closeAppGridIntent.putExtra(AppGridActivity.EXTRA_DISPLAY_ID, displayId);
            sendBroadcast(closeAppGridIntent);
        }

        int launcherTaskId = getIntent().getIntExtra(EXTRA_LAUNCHER_TASK_ID, -1);
        if (launcherTaskId != -1 && isOwnTask(launcherTaskId)) {
            if (DEBUG) {
                Log.d(TAG, "Bringing launcher task to front: " + launcherTaskId);
            }
            try {
                ActivityManager am = getSystemService(ActivityManager.class);
                if (am != null) {
                    am.moveTaskToFront(launcherTaskId, 0);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to bring launcher task to front", e);
            }
        }
        finish();
    }

    private boolean isSystemPackage(@NonNull String packageName) {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(packageName, 0);
            return info != null && info.applicationInfo != null
                    && (info.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean isOwnTask(int taskId) {
        ActivityManager am = getSystemService(ActivityManager.class);
        if (am == null) {
            return false;
        }
        List<ActivityManager.AppTask> tasks = am.getAppTasks();
        if (tasks == null) {
            return false;
        }
        for (ActivityManager.AppTask task : tasks) {
            try {
                ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                if (info != null && info.taskId == taskId) {
                    return true;
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to get task info", e);
            }
        }
        return false;
    }
}
