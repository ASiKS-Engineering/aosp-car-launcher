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

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.WidgetConstants;
import com.android.car.carlauncher.widgets.WidgetRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * ViewModel for WidgetPickerActivity.
 * Handles loading, filtering, and preparing widget data for the UI.
 */
public class WidgetPickerViewModel extends AndroidViewModel {
    private static final String TAG = "WidgetPickerViewModel";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    private static final String VEHICLE_CATEGORY_KEY =
            "com.android.car.carlauncher.category.VEHICLE";

    private final AppWidgetManager mAppWidgetManager;
    private final PackageManager mPackageManager;
    private final WidgetRepository mRepository;
    private final ExecutorService mBackgroundExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<List<WidgetFilterItem>> mFilterItems =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<WidgetPreviewItem>> mPreviewItems =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<ComponentName> mCreateActivityComponent =
            new MutableLiveData<>(null);

    // Map to store widgets grouped by package name
    private volatile Map<String, List<AppWidgetProviderInfo>> mWidgetMap = new HashMap<>();
    private volatile Map<String, List<WidgetPreviewItem>> mPreviewMap = new HashMap<>();
    // Map to store providers by their configuration activity component
    private volatile Map<ComponentName, AppWidgetProviderInfo> mConfigToProviderMap =
            new HashMap<>();

    public WidgetPickerViewModel(@NonNull Application application) {
        super(application);
        mAppWidgetManager = AppWidgetManager.getInstance(application);
        mPackageManager = application.getPackageManager();
        mRepository = WidgetRepository.getInstance(application);
    }

    public LiveData<List<WidgetFilterItem>> getFilterItems() {
        return mFilterItems;
    }

    public LiveData<List<WidgetPreviewItem>> getPreviewItems() {
        return mPreviewItems;
    }

    public LiveData<ComponentName> getCreateActivityComponent() {
        return mCreateActivityComponent;
    }

    /**
     * Refreshes the list of widget providers.
     */
    public void refresh() {
        mBackgroundExecutor.execute(() -> {
            if (DEBUG) {
                Log.d(TAG, "Started background thread widgets load");
            }

            Set<ComponentName> vehicleWidgetComponents = Collections.emptySet();
            String vehicleCategoryLabel = null;
            Drawable vehicleCategoryIcon = null;
            if (Flags.systemWidgets()) {
                String[] vehicleWidgetsArray = getApplication().getResources()
                        .getStringArray(R.array.config_vehicle_widget_providers);
                vehicleWidgetComponents = Arrays.stream(vehicleWidgetsArray)
                        .map(ComponentName::unflattenFromString)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                vehicleCategoryLabel = getApplication().getString(R.string.widget_category_vehicle);
                vehicleCategoryIcon = getApplication().getDrawable(R.drawable.ic_car);
            }

            // Query activities handling ACTION_CREATE
            Intent createIntent = new Intent(WidgetConstants.ACTION_CREATE);
            List<ResolveInfo> createActivitiesInfo = mPackageManager.queryIntentActivities(
                    createIntent, PackageManager.MATCH_SYSTEM_ONLY);
            Set<ComponentName> createActivities = createActivitiesInfo.stream()
                    .map(r -> new ComponentName(r.activityInfo.packageName, r.activityInfo.name))
                    .collect(Collectors.toSet());
            ComponentName createComponent = createActivities.isEmpty()
                    ? null : createActivities.iterator().next();

            List<AppWidgetProviderInfo> providers = new ArrayList<>();
            try {
                providers.addAll(mAppWidgetManager.getInstalledProviders());
            } catch (Exception e) {
                Log.e(TAG, "Error calling getInstalledProviders", e);
            }

            // Local copies to avoid thread safety issues
            Map<String, List<AppWidgetProviderInfo>> widgetMap = new HashMap<>();
            Map<String, List<WidgetPreviewItem>> previewMap = new HashMap<>();
            List<WidgetFilterItem> widgetFilterItems = new ArrayList<>();
            Map<ComponentName, AppWidgetProviderInfo> configToProviderMap = new HashMap<>();

            for (AppWidgetProviderInfo provider : providers) {
                if (provider.provider == null) {
                    continue;
                }
                if (provider.configure != null) {
                    configToProviderMap.put(provider.configure, provider);
                }
                // Filter out providers that have a configure activity which handles ACTION_CREATE
                if (provider.configure != null && createActivities.contains(provider.configure)) {
                    if (DEBUG) {
                        Log.d(TAG, "Filtering out provider with ACTION_CREATE config: "
                                 + provider.provider);
                    }
                    continue;
                }

                ComponentName componentName = provider.provider;
                if (componentName == null) {
                    continue;
                }
                boolean isVehicleWidget = Flags.systemWidgets()
                        && vehicleWidgetComponents.contains(componentName);
                String categoryKey = isVehicleWidget ? VEHICLE_CATEGORY_KEY
                        : componentName.getPackageName();

                if (!widgetMap.containsKey(categoryKey)) {
                    widgetMap.put(categoryKey, new ArrayList<>());
                    previewMap.put(categoryKey, new ArrayList<>());
                }
                widgetMap.get(categoryKey).add(provider);

                String label = provider.loadLabel(mPackageManager);
                WidgetPreviewItem previewItem = new WidgetPreviewItem(label, provider);
                previewMap.get(categoryKey).add(previewItem);
            }

            // Load application labels and icons / special categories
            for (String key : widgetMap.keySet()) {
                if (Flags.systemWidgets() && VEHICLE_CATEGORY_KEY.equals(key)) {
                    widgetFilterItems.add(new WidgetFilterItem(
                            vehicleCategoryLabel, vehicleCategoryIcon, key));
                } else {
                    try {
                        ApplicationInfo appInfo = mPackageManager.getApplicationInfo(key, 0);
                        String label = mPackageManager.getApplicationLabel(appInfo).toString();
                        Drawable icon = mPackageManager.getApplicationIcon(appInfo);
                        widgetFilterItems.add(new WidgetFilterItem(label, icon, key));
                    } catch (PackageManager.NameNotFoundException e) {
                        Log.w(TAG, "Failed to load app assets for key: " + key, e);
                        Drawable defaultIcon = mPackageManager.getDefaultActivityIcon();
                        widgetFilterItems.add(new WidgetFilterItem(key, defaultIcon, key));
                    }
                }
            }

            widgetFilterItems.sort((f1, f2) -> f1.getLabel().compareToIgnoreCase(f2.getLabel()));

            // Update LiveData on the main thread
            // We use postValue to safely update from background thread
            mWidgetMap = widgetMap;
            mPreviewMap = previewMap;
            mConfigToProviderMap = configToProviderMap;

            mFilterItems.postValue(widgetFilterItems);
            mCreateActivityComponent.postValue(createComponent);

            if (widgetFilterItems.isEmpty()) {
                mPreviewItems.postValue(new ArrayList<>());
            }
        });
    }

    /**
     * Selects a filter item and updates the preview items.
     */
    public void selectFilter(@NonNull WidgetFilterItem widgetFilterItem) {
        List<WidgetPreviewItem> previewItems = mPreviewMap.get(widgetFilterItem.getPackageName());
        mPreviewItems.setValue(previewItems != null ? previewItems : new ArrayList<>());
    }

    /**
     * Adds a widget to the repository.
     */
    public void addWidget(@NonNull ComponentName provider) {
        mRepository.addWidget(provider);
    }

    /**
     * Adds a widget to the repository with a specific appWidgetId.
     */
    public void addWidget(@NonNull ComponentName provider, int appWidgetId) {
        mRepository.addWidget(provider, appWidgetId);
    }

    @Override
    protected void onCleared() {
        mBackgroundExecutor.shutdown();
    }

    /**
     * Finds the {@link AppWidgetProviderInfo} corresponding to the given config activity component.
     */
    @Nullable
    public AppWidgetProviderInfo getProviderForConfig(@NonNull ComponentName configComponent) {
        return mConfigToProviderMap.get(configComponent);
    }
}
