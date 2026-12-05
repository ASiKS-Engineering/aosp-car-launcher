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
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.WidgetHostActivity;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetConstants;
import com.android.car.carlauncher.widgets.WidgetRepository;
import com.android.car.carlauncher.widgets.picker.WidgetPickerActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Controller that manages the AppWidget hosting lifecycle, binding permissions,
 * and widget configuration flows.
 *
 * This controller interacts with {@link WidgetRepository} to retrieve the list of
 * persistent widget configurations. It orchestrates the binding of widget IDs through the
 * {@link WidgetBindManager} and runs the corresponding widget configuration activities
 * via {@link WidgetConfigManager}. Ultimately, it updates the {@link WidgetHostAdapter}
 * with the ordered list of active host views or placeholders.
 */
public class WidgetFlowController implements DefaultLifecycleObserver, WidgetInteractionListener,
        WidgetTouchHelperCallback.WidgetDragListener {
    private static final String TAG = "WidgetFlowController";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final Context mContext;
    private final WidgetHostAdapter mAdapter;
    private final CarAppWidgetHost mAppWidgetHost;
    private final AppWidgetManager mAppWidgetManager;
    private final WidgetRepository mWidgetRepository;
    private final WidgetBindManager mBindManager;
    private final WidgetConfigManager mConfigManager;

    /**
     * Cache of active WidgetItems mapped by their configuration ID.
     * Can contain either real CarAppWidgetHostView or PendingWidgetView placeholders.
     */
    private final Map<String, WidgetItem> mActiveWidgets = new HashMap<>();
    private final WidgetItem mAddWidgetButtonItem = new WidgetItem.AddWidgetButtonItem();

    final BaseWidgetManager.Callback mBindCallback = new BaseWidgetManager.Callback() {
        @Override
        public void onSuccess(int appWidgetId, @NonNull AppWidgetProviderInfo info,
                @NonNull String widgetConfigId) {
            setupAndConfigureWidget(appWidgetId, info, widgetConfigId, /* isNewWidget= */ true);
        }

        @Override
        public void onFailure(int appWidgetId, @NonNull String widgetConfigId) {
            cleanUpFailedWidget(appWidgetId, widgetConfigId);
        }
    };

    final BaseWidgetManager.Callback mConfigCallback = new BaseWidgetManager.Callback() {
        @Override
        public void onSuccess(int appWidgetId, @NonNull AppWidgetProviderInfo info,
                @NonNull String widgetConfigId) {
            if (mWidgetRepository.getWidgetConfig(widgetConfigId) == null) {
                mAppWidgetHost.deleteAppWidgetId(appWidgetId);
                return;
            }
            inflateAndRenderHostView(appWidgetId, info, widgetConfigId);
            mWidgetRepository.updateWidgetId(widgetConfigId, appWidgetId);
        }

        @Override
        public void onFailure(int appWidgetId, @NonNull String widgetConfigId) {
            if (mWidgetRepository.getWidgetConfig(widgetConfigId) == null) {
                mAppWidgetHost.deleteAppWidgetId(appWidgetId);
                return;
            }
            if (DEBUG) {
                Log.d(TAG, "Widget configuration failed or was cancelled for ID: " + appWidgetId
                        + ", retaining placeholder.");
            }
        }
    };



    /**
     * Constructs a new WidgetFlowController, initializing the internal bind and config managers,
     * registering itself as a lifecycle observer on the activity, and observing the active widgets.
     */
    public WidgetFlowController(@NonNull FragmentActivity activity,
            @NonNull WidgetHostAdapter adapter,
            @NonNull CarAppWidgetHost appWidgetHost) {
        mContext = activity;
        mAdapter = adapter;
        mAppWidgetHost = appWidgetHost;
        mAppWidgetManager = AppWidgetManager.getInstance(activity);
        mWidgetRepository = WidgetRepository.getInstance(activity);

        mBindManager = new WidgetBindManager(activity, mBindCallback);
        mConfigManager = new WidgetConfigManager(activity, mConfigCallback);

        // Automatically wire up lifecycle and viewmodel observations
        activity.getLifecycle().addObserver(this);
    }

    @VisibleForTesting
    WidgetFlowController(Context context, WidgetHostAdapter adapter,
            CarAppWidgetHost appWidgetHost, AppWidgetManager appWidgetManager,
            WidgetRepository widgetRepository, WidgetBindManager bindManager,
            WidgetConfigManager configManager) {
        mContext = context;
        mAdapter = adapter;
        mAppWidgetHost = appWidgetHost;
        mAppWidgetManager = appWidgetManager;
        mWidgetRepository = widgetRepository;
        mBindManager = bindManager;
        mConfigManager = configManager;
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mAppWidgetHost.startListening();
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        mAppWidgetHost.stopListening();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        mActiveWidgets.clear();
        owner.getLifecycle().removeObserver(this);
    }

    private boolean mIsInitialSync = true;

    /**
     * Synchronizes the active layouts with the provided list of widget configurations.
     * Obsolete widgets not present in the new configuration list will be removed,
     * and missing widgets will be bound, configured, or loaded.
     *
     * @param newConfigs the updated list of widget configurations to display.
     */
    public void syncWidgets(List<WidgetConfiguration> newConfigs) {
        removeObsoleteWidgets(newConfigs);
        processAndAllocateNewWidgets(newConfigs, mIsInitialSync);
        if (Flags.widgetResizing()) {
            updateWidgetSizesInCache(newConfigs);
        }
        publishOrderedItems(newConfigs);
        mIsInitialSync = false;
    }

    private void updateWidgetSizesInCache(List<WidgetConfiguration> newConfigs) {
        for (WidgetConfiguration config : newConfigs) {
            WidgetItem item = mActiveWidgets.get(config.id());
            if (item instanceof WidgetItem.AppWidgetItem appWidget) {
                if (appWidget.width() != config.width() || appWidget.height() != config.height()) {
                    mActiveWidgets.put(config.id(), new WidgetItem.AppWidgetItem(
                            appWidget.widgetConfigId(),
                            appWidget.appWidgetId(),
                            appWidget.widgetView(),
                            appWidget.showOverlay(),
                            config.width(),
                            config.height()));
                }
            }
        }
    }

    /**
     * Identifies and removes active widgets that are no longer requested.
     */
    private void removeObsoleteWidgets(List<WidgetConfiguration> newConfigs) {
        Set<String> newConfigIds = newConfigs.stream()
                .map(WidgetConfiguration::id)
                .collect(Collectors.toSet());

        Set<String> obsoleteConfigIds = mActiveWidgets.keySet().stream()
                .filter(id -> !newConfigIds.contains(id))
                .collect(Collectors.toSet());

        for (String configId : obsoleteConfigIds) {
            WidgetItem item = mActiveWidgets.remove(configId);
            if (item instanceof WidgetItem.AppWidgetItem appWidget) {
                mAppWidgetHost.deleteAppWidgetId(appWidget.appWidgetId());
            }
        }
    }

    /**
     * Processes new configurations, allocating and binding system resources for any new widgets.
     */
    private void processAndAllocateNewWidgets(List<WidgetConfiguration> newConfigs,
            boolean isInitialSync) {
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = getInstalledProviders();

        for (WidgetConfiguration config : newConfigs) {
            if (mActiveWidgets.containsKey(config.id())) {
                continue;
            }
            ComponentName providerCmp = config.provider();
            AppWidgetProviderInfo info = providerCmpToInfoMap.get(providerCmp);
            if (info == null) {
                Log.e(TAG, "AppWidget not found for provider component: " + providerCmp);
                continue;
            }

            int appWidgetId = config.appWidgetId();
            boolean isNewWidget = (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID);
            if (isNewWidget) {
                appWidgetId = mAppWidgetHost.allocateAppWidgetId();
            }

            setupNewWidget(appWidgetId, info, config.id(), isNewWidget, isInitialSync);
        }
    }

    /**
     * Attempts to load or bind a widget. If the widget is already bound, it proceeds directly to
     * configuration checking. If binding permission is missing, it triggers the binder flow.
     *
     * @param appWidgetId    the system-allocated widget ID.
     * @param info           metadata of the widget provider.
     * @param widgetConfigId the configuration ID associated with the widget.
     * @param isNewWidget    whether the widget is newly added or restored without a valid ID.
     * @param isInitialSync  whether this setup is triggered by the initial startup sync.
     */
    private void setupNewWidget(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId, boolean isNewWidget, boolean isInitialSync) {
        if (DEBUG) {
            Log.d(TAG, "setupNewWidget: appWidgetId=" + appWidgetId + ", configId=" + widgetConfigId
                    + ", isNewWidget=" + isNewWidget + ", provider=" + info.provider);
        }
        if (!isNewWidget) {
            AppWidgetProviderInfo boundInfo = mAppWidgetManager.getAppWidgetInfo(appWidgetId);
            if (boundInfo != null && boundInfo.provider.equals(info.provider)) {
                if (DEBUG) {
                    Log.d(TAG, "Widget ID: " + appWidgetId + " is already bound to "
                            + boundInfo.provider);
                }
                setupAndConfigureWidget(appWidgetId, info, widgetConfigId, isNewWidget,
                        isInitialSync);
                return;
            }
        }

        boolean isBound = mAppWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider);
        if (!isBound) {
            if (DEBUG) {
                Log.d(TAG, "Widget bind not allowed; rendering placeholder for ID: "
                        + appWidgetId);
            }
            inflateAndRenderPlaceholder(appWidgetId, info, widgetConfigId,
                    PendingWidgetView.State.NEEDS_BIND);
            return;
        }

        setupAndConfigureWidget(appWidgetId, info, widgetConfigId, isNewWidget, isInitialSync);
    }

    /**
     * Completes widget binding, updates persistent repository configuration, and auto-launches
     * the widget configuration activity if required. Otherwise proceeds to render the widget view.
     *
     * @param appWidgetId    the system-allocated widget ID.
     * @param info           metadata of the widget provider.
     * @param widgetConfigId the configuration ID associated with the widget.
     * @param isNewWidget    whether the widget is newly added.
     */
    public void setupAndConfigureWidget(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId, boolean isNewWidget) {
        setupAndConfigureWidget(appWidgetId, info, widgetConfigId, isNewWidget,
                /* isInitialSync= */ false);
    }

    /**
     * Completes widget binding, updates persistent repository configuration, and auto-launches
     * the widget configuration activity if required. Otherwise proceeds to render the widget view.
     *
     * @param appWidgetId    the system-allocated widget ID.
     * @param info           metadata of the widget provider.
     * @param widgetConfigId the configuration ID associated with the widget.
     * @param isNewWidget    whether the widget is newly added.
     * @param isInitialSync  whether this setup is triggered by the initial startup sync.
     */
    public void setupAndConfigureWidget(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId, boolean isNewWidget, boolean isInitialSync) {
        if (DEBUG) {
            Log.d(TAG, "setupAndConfigureWidget: appWidgetId=" + appWidgetId + ", configId="
                    + widgetConfigId + ", isNewWidget=" + isNewWidget + ", isInitialSync="
                    + isInitialSync);
        }
        if (info.configure != null && isNewWidget) {
            inflateAndRenderPlaceholder(appWidgetId, info, widgetConfigId,
                    PendingWidgetView.State.NEEDS_CONFIG);
            if (!isInitialSync) {
                mConfigManager.start(widgetConfigId, appWidgetId, info);
            }
            return;
        }
        inflateAndRenderHostView(appWidgetId, info, widgetConfigId);
        mWidgetRepository.updateWidgetId(widgetConfigId, appWidgetId);
    }

    /**
     * Inflates and renders the actual AppWidgetHostView, caching it in the active widgets map.
     */
    public void inflateAndRenderHostView(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId) {
        if (DEBUG) {
            Log.d(TAG, "inflateAndRenderHostView: appWidgetId=" + appWidgetId + ", configId="
                    + widgetConfigId + ", provider=" + info.provider);
        }
        CarAppWidgetHostView hostView = (CarAppWidgetHostView) mAppWidgetHost.createView(
                mContext, appWidgetId, info);
        if (hostView == null) {
            Log.w(TAG, "inflateAndRenderHostView: mAppWidgetHost.createView returned null!");
            return;
        }
        cacheAndPublishWidgetItem(widgetConfigId, appWidgetId, hostView);
    }

    /**
     * Inflates and renders a PendingWidgetView placeholder, caching it in the active widgets map.
     */
    private void inflateAndRenderPlaceholder(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId, PendingWidgetView.State state) {
        PendingWidgetView placeholder = new PendingWidgetView(mContext, appWidgetId, widgetConfigId,
                info, state);
        placeholder.setOnClickListener(v -> handlePlaceholderClick(placeholder));
        cacheAndPublishWidgetItem(widgetConfigId, appWidgetId, placeholder);
    }

    private void cacheAndPublishWidgetItem(
            String widgetConfigId, int appWidgetId, View view) {
        WidgetConfiguration config = mWidgetRepository.getWidgetConfig(widgetConfigId);
        int width = config != null ? config.width() : -1;
        int height = config != null ? config.height() : -1;
        mActiveWidgets.put(
                widgetConfigId,
                new WidgetItem.AppWidgetItem(widgetConfigId, appWidgetId, view, width, height));
        publishOrderedItems(mWidgetRepository.getWidgets());
    }

    private void handlePlaceholderClick(PendingWidgetView placeholder) {
        PendingWidgetView.State state = placeholder.getState();
        int widgetId = placeholder.getWidgetId();
        String configId = placeholder.getWidgetConfigId();
        AppWidgetProviderInfo info = placeholder.getProviderInfo();

        if (state == PendingWidgetView.State.NEEDS_BIND) {
            if (DEBUG) {
                Log.d(TAG, "Placeholder clicked: Launching bind flow for widgetId=" + widgetId);
            }
            mBindManager.start(configId, widgetId, info);
        } else if (state == PendingWidgetView.State.NEEDS_CONFIG) {
            if (DEBUG) {
                Log.d(TAG, "Placeholder clicked: Launching config flow for widgetId=" + widgetId);
            }
            mConfigManager.start(configId, widgetId, info);
        }
    }

    /**
     * Builds a unified, ordered list of active WidgetItems and publishes it to the adapter.
     */
    private void publishOrderedItems(List<WidgetConfiguration> newConfigs) {
        List<WidgetItem> appWidgetItems = new ArrayList<>();
        for (WidgetConfiguration config : newConfigs) {
            WidgetItem item = mActiveWidgets.get(config.id());
            if (item != null) {
                appWidgetItems.add(item);
            }
        }
        int homeCardIndex = mWidgetRepository.getHomeCardIndex();
        int clampedIndex = Math.max(0, Math.min(homeCardIndex, appWidgetItems.size()));

        List<WidgetItem> combinedList = new ArrayList<>(appWidgetItems);
        int hcWidth = mWidgetRepository.getHomeCardWidth();
        int hcHeight = mWidgetRepository.getHomeCardHeight();
        combinedList.add(clampedIndex, new WidgetItem.HomeCardItem(false, hcWidth, hcHeight));
        combinedList.add(mAddWidgetButtonItem);

        if (DEBUG) {
            Log.d(TAG, "publishOrderedItems: homeCardIndex=" + homeCardIndex
                    + ", clampedIndex=" + clampedIndex
                    + ", list=" + combinedList.stream().map(Object::toString)
                    .collect(java.util.stream.Collectors.joining(", ")));
        }
        mAdapter.setItems(combinedList);
    }

    /**
     * Cleans up a failed widget by removing it from the repository and host.
     */
    public void cleanUpFailedWidget(int appWidgetId, String widgetConfigId) {
        if (widgetConfigId != null) {
            removeWidgetAndAdjustHomeCardIndex(widgetConfigId);
            mActiveWidgets.remove(widgetConfigId);
            publishOrderedItems(mWidgetRepository.getWidgets());
        }
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            mAppWidgetHost.deleteAppWidgetId(appWidgetId);
        }
    }

    // WidgetInteractionListener Implementation:
    @Override
    public void onAddWidgetClicked() {
        Intent pickerIntent = new Intent(mContext, WidgetPickerActivity.class);
        pickerIntent.putExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_WIDTH,
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width));
        pickerIntent.putExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_HEIGHT,
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height));
        pickerIntent.putExtra(WidgetConstants.EXTRA_MAX_WIDGET_WIDTH,
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_width));
        pickerIntent.putExtra(WidgetConstants.EXTRA_MAX_WIDGET_HEIGHT,
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_height));
        Intent resultIntent = new Intent(WidgetHostActivity.ACTION_WIDGET_PICK_RESULT);
        resultIntent.setPackage(mContext.getPackageName());
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                mContext,
                0,
                resultIntent,
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_MUTABLE
        );
        Intent trampolineIntent = WidgetTrampolineActivity.createIntent(
                mContext, pickerIntent, pendingIntent);
        Activity activity = findActivity(mContext);
        if (activity != null) {
            trampolineIntent.putExtra(WidgetTrampolineActivity.EXTRA_LAUNCHER_TASK_ID,
                    activity.getTaskId());
        }
        // Launch in a new task to ensure the configuration/picker activity runs in its own
        // task stack, preventing it from overtaking the launcher's task space in multi-panel
        // displays.
        trampolineIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        mContext.startActivity(trampolineIntent);
    }

    @Nullable
    @VisibleForTesting
    static Activity findActivity(@Nullable Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    @Override
    public void onRemoveWidgetClicked(String widgetConfigId) {
        removeWidgetAndAdjustHomeCardIndex(widgetConfigId);
    }

    @Override
    public void onResizeStart() {
        if (Flags.widgetResizing()) {
            if (DEBUG) {
                Log.d(TAG, "onResizeStart: cancelling auto-dismiss");
            }
            mAdapter.cancelScheduledDismiss();
        }
    }

    @Override
    public void onWidgetResize(String widgetConfigId, int width, int height) {
        mWidgetRepository.updateWidgetSize(widgetConfigId, width, height);
        if (Flags.widgetResizing()) {
            mAdapter.scheduleDismissAllOverlays();
        }
    }

    @Override
    public void onHomeCardResize(int width, int height) {
        mWidgetRepository.setHomeCardSize(width, height);
        if (Flags.widgetResizing()) {
            mAdapter.scheduleDismissAllOverlays();
        }
    }

    @Override
    public void onDragDropped(boolean moved) {
        if (DEBUG) {
            Log.d(TAG, "onDragDropped: moved=" + moved);
        }
        if (!moved) {
            mAdapter.scheduleDismissAllOverlays();
            return;
        }
        mAdapter.dismissAllOverlays();
        List<WidgetItem> currentList = mAdapter.getCurrentList();
        if (currentList == null) {
            return;
        }
        int newHomeCardIndex = -1;
        for (int i = 0; i < currentList.size(); i++) {
            if (currentList.get(i) instanceof WidgetItem.HomeCardItem) {
                newHomeCardIndex = i;
                break;
            }
        }
        if (newHomeCardIndex != -1) {
            mWidgetRepository.setHomeCardIndex(newHomeCardIndex);
        }
        List<String> orderedConfigIds = currentList.stream()
                .filter(WidgetItem.AppWidgetItem.class::isInstance)
                .map(WidgetItem.AppWidgetItem.class::cast)
                .map(WidgetItem.AppWidgetItem::widgetConfigId)
                .collect(Collectors.toList());
        if (DEBUG) {
            Log.d(TAG, "onDragDropped: orderedConfigIds=" + orderedConfigIds);
        }
        mWidgetRepository.reorderWidgets(orderedConfigIds);
    }



    private void removeWidgetAndAdjustHomeCardIndex(String widgetConfigId) {
        List<WidgetConfiguration> currentConfigs = mWidgetRepository.getWidgets();
        int index = -1;
        for (int i = 0; i < currentConfigs.size(); i++) {
            if (currentConfigs.get(i).id().equals(widgetConfigId)) {
                index = i;
                break;
            }
        }
        if (index != -1) {
            int homeCardIndex = mWidgetRepository.getHomeCardIndex();
            if (index < homeCardIndex) {
                mWidgetRepository.setHomeCardIndex(homeCardIndex - 1);
            }
        }
        mWidgetRepository.removeWidget(widgetConfigId);
    }

    /**
     * Handles configuration changes by re-inflating active CarAppWidgetHostViews to apply
     * updated themes.
     */
    public void onConfigurationChanged() {
        for (WidgetItem item : mActiveWidgets.values()) {
            if (item instanceof WidgetItem.AppWidgetItem appWidgetItem) {
                View widgetView = appWidgetItem.widgetView();
                if (widgetView instanceof CarAppWidgetHostView hostView) {
                    hostView.reinflateRemoteViews();
                }
            }
        }
    }

    private Map<ComponentName, AppWidgetProviderInfo> getInstalledProviders() {
        List<AppWidgetProviderInfo> installedProviders = mAppWidgetManager.getInstalledProviders();
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = new HashMap<>();
        for (AppWidgetProviderInfo provider : installedProviders) {
            providerCmpToInfoMap.put(provider.provider, provider);
        }
        return providerCmpToInfoMap;
    }
}
