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

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.internal.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Repository that manages the list of active widget configurations.
 * Persists the configurations to Device-Protected SharedPreferences.
 */
public class WidgetRepository {
    private static final String TAG = "WidgetRepository";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    private static WidgetRepository sInstance;

    private static final String PREF_FILE_NAME = "widget_repository_prefs";
    private static final String KEY_WIDGETS = "persisted_widgets";
    private static final String KEY_HOME_CARD_INDEX = "home_card_index";
    private static final String KEY_HOME_CARD_WIDTH = "home_card_width";
    private static final String KEY_HOME_CARD_HEIGHT = "home_card_height";
    private static final String WIDGET_DELIMITER = "\n";
    private static final String FIELD_DELIMITER = ";";
    private static final long DEBOUNCE_SAVE_DELAY_MS = 300;
    private static final int DEFAULT_HOME_CARD_INDEX = 0;

    private final Context mContext;
    private final SharedPreferences mPrefs;
    private final Map<String, WidgetConfiguration> mWidgetIdToConfigMap = new LinkedHashMap<>();
    private final MutableLiveData<List<WidgetConfiguration>> mWidgets =
            new MutableLiveData<>(new ArrayList<>());
    private final ScheduledExecutorService mSaveExecutor =
            Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> mPendingSaveFuture;
    private ScheduledFuture<?> mPendingHomeCardSaveFuture;
    private ScheduledFuture<?> mPendingHomeCardSizeSaveFuture;
    private int mHomeCardIndex;
    private int mHomeCardWidth;
    private int mHomeCardHeight;

    private WidgetRepository(@NonNull Context context) {
        mContext = context.getApplicationContext();
        Context deContext = mContext.createDeviceProtectedStorageContext();
        mPrefs = deContext.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE);
        loadWidgetsFromStorage();
        mHomeCardIndex = mPrefs.getInt(KEY_HOME_CARD_INDEX, DEFAULT_HOME_CARD_INDEX);
        mHomeCardWidth = mPrefs.getInt(KEY_HOME_CARD_WIDTH, -1);
        mHomeCardHeight = mPrefs.getInt(KEY_HOME_CARD_HEIGHT, -1);
    }

    /**
     * Gets the singleton instance of WidgetRepository.
     */
    public static synchronized WidgetRepository getInstance(@NonNull Context context) {
        if (sInstance == null) {
            sInstance = new WidgetRepository(context);
        }
        return sInstance;
    }

    /**
     * Gets the list of active widget configurations.
     */
    @NonNull
    public synchronized List<WidgetConfiguration> getWidgets() {
        if (!Flags.widgetResizing()) {
            return mWidgetIdToConfigMap.values().stream()
                    .map(config -> new WidgetConfiguration(
                            config.id(), config.provider(), config.appWidgetId(), -1, -1))
                    .collect(Collectors.toList());
        }
        return new ArrayList<>(mWidgetIdToConfigMap.values());
    }

    /**
     * Gets the LiveData holding the list of active widget configurations.
     */
    @NonNull
    public LiveData<List<WidgetConfiguration>> getWidgetsLiveData() {
        return mWidgets;
    }

    /**
     * Gets the widget configuration for a given configuration ID.
     */
    public synchronized WidgetConfiguration getWidgetConfig(@NonNull String configId) {
        WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
        if (config != null && !Flags.widgetResizing()) {
            return new WidgetConfiguration(
                    config.id(), config.provider(), config.appWidgetId(), -1, -1);
        }
        return config;
    }

    /**
     * Gets the persisted index of the Home Card in the widget layout list.
     */
    public synchronized int getHomeCardIndex() {
        return mHomeCardIndex;
    }

    /**
     * Updates and persists the index of the Home Card.
     */
    public synchronized void setHomeCardIndex(int index) {
        if (mHomeCardIndex == index) {
            return;
        }
        mHomeCardIndex = index;
        scheduleSaveHomeCardIndex();
    }

    /**
     * Gets the persisted width of the Home Card.
     */
    public synchronized int getHomeCardWidth() {
        if (!Flags.widgetResizing()) {
            return -1;
        }
        return mHomeCardWidth;
    }

    /**
     * Gets the persisted height of the Home Card.
     */
    public synchronized int getHomeCardHeight() {
        if (!Flags.widgetResizing()) {
            return -1;
        }
        return mHomeCardHeight;
    }

    /**
     * Updates and persists the size of the Home Card.
     */
    public synchronized void setHomeCardSize(int width, int height) {
        if (!Flags.widgetResizing()) {
            return;
        }
        if (mHomeCardWidth == width && mHomeCardHeight == height) {
            return;
        }
        mHomeCardWidth = width;
        mHomeCardHeight = height;
        scheduleSaveHomeCardSize();
    }

    /**
     * Adds a newly pinned widget configuration.
     */
    public synchronized void addPinnedWidget(@NonNull ComponentName provider, int appWidgetId) {
        String id = UUID.randomUUID().toString();
        mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                id, provider, appWidgetId, -1, -1));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        cancelPendingSaveAndSaveToStorage();
    }

    /**
     * Removes a widget configuration.
     */
    public synchronized void removeWidget(@NonNull String configId) {
        if (mWidgetIdToConfigMap.remove(configId) != null) {
            setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
            cancelPendingSaveAndSaveToStorage();
        }
    }

    /**
     * Adds a new widget configuration.
     */
    public synchronized void addWidget(@NonNull ComponentName provider) {
        addWidget(provider, AppWidgetManager.INVALID_APPWIDGET_ID);
    }

    /**
     * Adds a new widget configuration with a specific appWidgetId.
     */
    public synchronized void addWidget(@NonNull ComponentName provider, int appWidgetId) {
        String id = UUID.randomUUID().toString();
        mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                id, provider, appWidgetId, -1, -1));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        cancelPendingSaveAndSaveToStorage();
    }

    /**
     * Updates the appWidgetId for a given configuration.
     */
    public synchronized void updateWidgetId(@NonNull String configId, int appWidgetId) {
        WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
        if (config == null) {
            return;
        }
        mWidgetIdToConfigMap.put(configId, new WidgetConfiguration(
                config.id(), config.provider(), appWidgetId, config.width(), config.height()));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        cancelPendingSaveAndSaveToStorage();
    }

    /**
     * Updates and persists the size of a widget configuration.
     */
    public synchronized void updateWidgetSize(@NonNull String configId, int width, int height) {
        if (!Flags.widgetResizing()) {
            return;
        }
        WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
        if (config == null) {
            return;
        }
        if (config.width() == width && config.height() == height) {
            return;
        }
        mWidgetIdToConfigMap.put(configId, new WidgetConfiguration(
                config.id(), config.provider(), config.appWidgetId(), width, height));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        scheduleSave();
    }

    /**
     * Reorders the persisted widget configurations based on the provided list of config IDs.
     * Updates in-memory map immediately, notifies LiveData observers, and debounces background
     * storage writes by 300ms.
     */
    public synchronized void reorderWidgets(@NonNull List<String> orderedConfigIds) {
        if (DEBUG) {
            Log.d(TAG, "reorderWidgets: input=" + orderedConfigIds);
            Log.d(TAG, "reorderWidgets: current map keys=" + mWidgetIdToConfigMap.keySet());
        }
        Map<String, WidgetConfiguration> newMap = new LinkedHashMap<>();
        for (String configId : orderedConfigIds) {
            WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
            if (config != null) {
                newMap.put(configId, config);
            } else if (DEBUG) {
                Log.w(TAG, "reorderWidgets: configId not found in map: " + configId);
            }
        }
        for (Map.Entry<String, WidgetConfiguration> entry : mWidgetIdToConfigMap.entrySet()) {
            if (!newMap.containsKey(entry.getKey())) {
                newMap.put(entry.getKey(), entry.getValue());
                if (DEBUG) {
                    Log.d(TAG, "reorderWidgets: keeping missing key: " + entry.getKey());
                }
            }
        }
        mWidgetIdToConfigMap.clear();
        mWidgetIdToConfigMap.putAll(newMap);
        if (DEBUG) {
            Log.d(TAG, "reorderWidgets: new map keys=" + mWidgetIdToConfigMap.keySet());
        }
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));

        scheduleSave();
    }


    private void loadInitialWidgets() {
        String[] initialWidgets = mContext.getResources()
                .getStringArray(R.array.config_initialAppWidgets);
        mWidgetIdToConfigMap.clear();
        for (String componentString : initialWidgets) {
            ComponentName componentName = ComponentName.unflattenFromString(componentString);
            if (componentName != null) {
                String id = UUID.randomUUID().toString();
                mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                        id, componentName, AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1));
            }
        }
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        saveWidgetsToStorage();
    }

    private synchronized void loadWidgetsFromStorage() {
        String persisted = mPrefs.getString(KEY_WIDGETS, null);
        if (persisted == null) {
            loadInitialWidgets();
            return;
        }
        mWidgetIdToConfigMap.clear();
        Arrays.stream(persisted.split(WIDGET_DELIMITER))
                .filter(line -> !line.isEmpty())
                .map(this::deserialize)
                .filter(Objects::nonNull)
                .forEach(config -> mWidgetIdToConfigMap.put(config.id(), config));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
    }

    private synchronized void cancelPendingSaveAndSaveToStorage() {
        cancelPendingSave();
        saveWidgetsToStorage();
    }

    private synchronized void saveWidgetsToStorage() {
        String joined = mWidgetIdToConfigMap.values().stream()
                .map(this::serialize)
                .collect(Collectors.joining(WIDGET_DELIMITER));
        mPrefs.edit().putString(KEY_WIDGETS, joined).apply();
    }

    private String serialize(WidgetConfiguration config) {
        return config.id() + FIELD_DELIMITER + config.provider().flattenToString()
                + FIELD_DELIMITER + config.appWidgetId()
                + FIELD_DELIMITER + config.width()
                + FIELD_DELIMITER + config.height();
    }

    private WidgetConfiguration deserialize(String serialized) {
        String[] parts = serialized.split(FIELD_DELIMITER);
        if (parts.length < 3) {
            return null;
        }
        ComponentName provider = ComponentName.unflattenFromString(parts[1]);
        if (provider == null) {
            return null;
        }
        try {
            int appWidgetId = Integer.parseInt(parts[2]);
            int width = -1;
            int height = -1;
            if (parts.length >= 5) {
                width = Integer.parseInt(parts[3]);
                height = Integer.parseInt(parts[4]);
            }
            return new WidgetConfiguration(parts[0], provider, appWidgetId, width, height);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private synchronized void scheduleSave() {
        cancelPendingSave();
        mPendingSaveFuture = mSaveExecutor.schedule(
                this::saveWidgetsToStorage, DEBOUNCE_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void cancelPendingSave() {
        if (mPendingSaveFuture == null || mPendingSaveFuture.isDone()) {
            return;
        }
        mPendingSaveFuture.cancel(/* mayInterruptIfRunning= */ false);
        mPendingSaveFuture = null;
    }

    private synchronized void scheduleSaveHomeCardIndex() {
        cancelPendingHomeCardSave();
        mPendingHomeCardSaveFuture = mSaveExecutor.schedule(
                this::saveHomeCardIndexToStorage, DEBOUNCE_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void cancelPendingHomeCardSave() {
        if (mPendingHomeCardSaveFuture == null || mPendingHomeCardSaveFuture.isDone()) {
            return;
        }
        mPendingHomeCardSaveFuture.cancel(/* mayInterruptIfRunning= */ false);
        mPendingHomeCardSaveFuture = null;
    }

    private synchronized void saveHomeCardIndexToStorage() {
        mPrefs.edit().putInt(KEY_HOME_CARD_INDEX, mHomeCardIndex).apply();
    }

    private synchronized void scheduleSaveHomeCardSize() {
        cancelPendingHomeCardSizeSave();
        mPendingHomeCardSizeSaveFuture = mSaveExecutor.schedule(
                this::saveHomeCardSizeToStorage, DEBOUNCE_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void cancelPendingHomeCardSizeSave() {
        if (mPendingHomeCardSizeSaveFuture == null || mPendingHomeCardSizeSaveFuture.isDone()) {
            return;
        }
        mPendingHomeCardSizeSaveFuture.cancel(/* mayInterruptIfRunning= */ false);
        mPendingHomeCardSizeSaveFuture = null;
    }

    private synchronized void saveHomeCardSizeToStorage() {
        mPrefs.edit()
                .putInt(KEY_HOME_CARD_WIDTH, mHomeCardWidth)
                .putInt(KEY_HOME_CARD_HEIGHT, mHomeCardHeight)
                .apply();
    }

    /**
     * Resets the singleton instance. Used for testing.
     */
    @VisibleForTesting
    public static synchronized void resetInstance() {
        if (sInstance == null) {
            return;
        }
        sInstance.cancelPendingSave();
        sInstance.cancelPendingHomeCardSave();
        sInstance.cancelPendingHomeCardSizeSave();
        sInstance.mSaveExecutor.shutdownNow();
        sInstance = null;
    }

    private void setWidgetsValue(@NonNull List<WidgetConfiguration> value) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            mWidgets.setValue(value);
        } else {
            mWidgets.postValue(value);
        }
    }
}
