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

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.WidgetConstants;
import com.android.car.carlauncher.widgets.host.WidgetTrampolineActivity;

import java.util.ArrayList;

/**
 * Activity displaying a list of available widgets and their previews.
 *
 * TODO: b/515446214 - Migrate this class to Kotlin.
 */
public class WidgetPickerActivity extends AppCompatActivity {
    private static final String TAG = "Widgets.WPActivity";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    private static final String KEY_ALLOCATED_WIDGET_ID = "state_allocated_widget_id";
    private static final String KEY_SELECTED_PROVIDER = "state_selected_provider";

    @VisibleForTesting
    static ViewModelProvider.Factory sTestFactory = null;

    @VisibleForTesting
    static AppWidgetHost sTestAppWidgetHost = null;

    private WidgetPickerViewModel mViewModel;
    private RecyclerView mFilterRecyclerView;
    private RecyclerView mWidgetsRecyclerView;
    private Button mCreateButton;
    private AppWidgetManager mAppWidgetManager;
    private AppWidgetHost mAppWidgetHost;
    private int mAllocatedAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private ComponentName mSelectedProvider;
    private WidgetFilterAdapter mWidgetFilterAdapter;
    private WidgetPreviewAdapter mWidgetPreviewAdapter;
    private ActivityResultLauncher<Intent> mCreateWidgetLauncher;
    private boolean mReceiverRegistered = false;

    private final BroadcastReceiver mPackageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (DEBUG) {
                Log.d(TAG, "onReceive: Package change detected, reloading widgets");
            }
            mViewModel.refresh();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Flags.widgets()) {
            finish();
            return;
        }
        if (savedInstanceState != null) {
            mAllocatedAppWidgetId = savedInstanceState.getInt(KEY_ALLOCATED_WIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            mSelectedProvider = savedInstanceState.getParcelable(KEY_SELECTED_PROVIDER,
                    ComponentName.class);
        }
        setContentView(R.layout.widget_picker_activity);

        ViewModelProvider.Factory factory = sTestFactory != null
                ? sTestFactory
                : getDefaultViewModelProviderFactory();
        mViewModel = new ViewModelProvider(this, factory).get(WidgetPickerViewModel.class);

        mAppWidgetManager = AppWidgetManager.getInstance(this);
        if (sTestAppWidgetHost != null) {
            mAppWidgetHost = sTestAppWidgetHost;
        } else {
            int hostId = getResources().getInteger(R.integer.config_appwidget_host_id);
            mAppWidgetHost = new AppWidgetHost(this, hostId);
        }

        mCreateWidgetLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        if (mSelectedProvider != null
                                && mAllocatedAppWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            mViewModel.addWidget(mSelectedProvider, mAllocatedAppWidgetId);
                            setResult(RESULT_OK);
                            finish();
                        } else {
                            Log.e(TAG, "Invalid state on activity result: provider="
                                    + mSelectedProvider + ", id=" + mAllocatedAppWidgetId);
                            cleanupAllocatedWidget();
                        }
                    } else {
                        if (DEBUG) {
                            Log.d(TAG, "Widget creation cancelled or failed");
                        }
                        cleanupAllocatedWidget();
                    }
                    mSelectedProvider = null;
                    mAllocatedAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
                }
        );

        mFilterRecyclerView = findViewById(R.id.widget_category_list);
        mWidgetsRecyclerView = findViewById(R.id.widget_preview_list);
        mCreateButton = findViewById(R.id.create_button);
        Intent hostIntent = getIntent();
        int fallbackWidth = getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int fallbackHeight = getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        int defaultWidgetWidth = hostIntent != null ? hostIntent.getIntExtra(
                WidgetConstants.EXTRA_DEFAULT_WIDGET_WIDTH, fallbackWidth) : fallbackWidth;
        int defaultWidgetHeight = hostIntent != null ? hostIntent.getIntExtra(
                WidgetConstants.EXTRA_DEFAULT_WIDGET_HEIGHT, fallbackHeight) : fallbackHeight;
        int maxWidgetWidth = hostIntent != null ? hostIntent.getIntExtra(
                WidgetConstants.EXTRA_MAX_WIDGET_WIDTH, Integer.MAX_VALUE) : Integer.MAX_VALUE;
        int maxWidgetHeight = hostIntent != null ? hostIntent.getIntExtra(
                WidgetConstants.EXTRA_MAX_WIDGET_HEIGHT, Integer.MAX_VALUE) : Integer.MAX_VALUE;

        mWidgetPreviewAdapter = new WidgetPreviewAdapter(this::handleWidgetSelected,
                defaultWidgetWidth, defaultWidgetHeight, maxWidgetWidth, maxWidgetHeight);
        mWidgetsRecyclerView.setLayoutManager(new FlowLayoutManager());
        mWidgetsRecyclerView.setAdapter(mWidgetPreviewAdapter);

        mWidgetFilterAdapter = new WidgetFilterAdapter(
                widgetFilterItem -> mViewModel.selectFilter(widgetFilterItem));
        mFilterRecyclerView.setAdapter(mWidgetFilterAdapter);

        // Observe ViewModel LiveData
        mViewModel.getFilterItems().observe(this, items -> {
            mWidgetFilterAdapter.setupFilterItems(items);
        });

        mViewModel.getPreviewItems().observe(this, items -> {
            mWidgetPreviewAdapter.setupNewPreviews(new ArrayList<>(items));
        });

        mViewModel.getCreateActivityComponent().observe(this, component -> {
            if (mCreateButton == null) {
                return;
            }
            if (component != null) {
                mCreateButton.setVisibility(View.VISIBLE);
                mCreateButton.setOnClickListener(v -> {
                    if (mAllocatedAppWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        return;
                    }
                    AppWidgetProviderInfo providerInfo = mViewModel.getProviderForConfig(component);
                    if (providerInfo != null) {
                        mSelectedProvider = providerInfo.provider;
                        mAllocatedAppWidgetId = mAppWidgetHost.allocateAppWidgetId();
                        boolean bound = mAppWidgetManager.bindAppWidgetIdIfAllowed(
                                mAllocatedAppWidgetId, mSelectedProvider);
                        if (bound) {
                            Intent intent = new Intent(WidgetConstants.ACTION_CREATE);
                            intent.setComponent(component);
                            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                                    mAllocatedAppWidgetId);
                            mCreateWidgetLauncher.launch(intent);
                        } else {
                            Log.e(TAG, "Failed to bind widget " + mSelectedProvider);
                            cleanupAllocatedWidget();
                            mSelectedProvider = null;
                        }
                    } else {
                        Log.e(TAG, "Could not find provider for config component: " + component);
                    }
                });
            } else {
                mCreateButton.setVisibility(View.GONE);
            }
        });

        mViewModel.refresh();
        setupPackageReceiver();
    }

    @VisibleForTesting
    void handleWidgetSelected(WidgetPreviewItem item) {
        Intent result = new Intent();
        result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, item.getComponentName());
        boolean hasConfigure = item.getInfo() != null && item.getInfo().configure != null;
        if (hasConfigure) {
            result.putExtra(WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, false);
        }
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mReceiverRegistered) {
            unregisterReceiver(mPackageReceiver);
            mReceiverRegistered = false;
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_ALLOCATED_WIDGET_ID, mAllocatedAppWidgetId);
        outState.putParcelable(KEY_SELECTED_PROVIDER, mSelectedProvider);
    }

    private void setupPackageReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(mPackageReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        mReceiverRegistered = true;
    }

    private void cleanupAllocatedWidget() {
        if (mAllocatedAppWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            if (DEBUG) {
                Log.d(TAG, "Deleting allocated widget ID: " + mAllocatedAppWidgetId);
            }
            mAppWidgetHost.deleteAppWidgetId(mAllocatedAppWidgetId);
            mAllocatedAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        }

    }
}
