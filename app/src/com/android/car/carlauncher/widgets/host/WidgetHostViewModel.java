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

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.UserManager;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import com.google.common.annotations.VisibleForTesting;

import java.util.List;
import java.util.Objects;

/**
 * ViewModel for WidgetHostActivity.
 * Coordinates user unlock and layout completion states before exposing active widgets.
 */
public class WidgetHostViewModel extends AndroidViewModel {
    private static final String TAG = "WidgetHostViewModel";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final WidgetRepository mRepository;
    private final MutableLiveData<Boolean> mUserUnlocked = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> mIsLayoutComplete = new MutableLiveData<>(false);
    private final MediatorLiveData<List<WidgetConfiguration>> mActiveWidgets =
            new MediatorLiveData<>();

    private boolean mReceiverRegistered = false;
    private final BroadcastReceiver mUserUnlockedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_USER_UNLOCKED.equals(intent.getAction())) {
                if (DEBUG) {
                    Log.d(TAG, "User unlocked broadcast received");
                }
                setUserUnlocked(true);
                if (mReceiverRegistered) {
                    try {
                        getApplication().unregisterReceiver(this);
                    } catch (IllegalArgumentException e) {
                        Log.w(TAG, "Failed to unregister receiver", e);
                    }
                    mReceiverRegistered = false;
                }
            }
        }
    };

    public WidgetHostViewModel(@NonNull Application application) {
        super(application);
        mRepository = WidgetRepository.getInstance(application);

        mActiveWidgets.addSource(mRepository.getWidgetsLiveData(),
                widgets -> updateActiveWidgets());
        mActiveWidgets.addSource(mUserUnlocked, unlocked -> updateActiveWidgets());
        mActiveWidgets.addSource(mIsLayoutComplete, complete -> updateActiveWidgets());

        UserManager userManager = application.getSystemService(UserManager.class);
        boolean userUnlocked = userManager != null && userManager.isUserUnlocked();
        setUserUnlocked(userUnlocked);
        if (!userUnlocked) {
            if (DEBUG) {
                Log.d(TAG, "User locked, registering receiver");
            }
            application.registerReceiver(mUserUnlockedReceiver,
                    new IntentFilter(Intent.ACTION_USER_UNLOCKED));
            mReceiverRegistered = true;
        }
    }

    /**
     * Returns the LiveData for active widgets, which only emits when safe.
     */
    public LiveData<List<WidgetConfiguration>> getActiveWidgets() {
        return mActiveWidgets;
    }

    /**
     * Returns the LiveData for user unlock state.
     */
    public LiveData<Boolean> getUserUnlocked() {
        return mUserUnlocked;
    }

    /**
     * Updates the user unlock state.
     */
    public void setUserUnlocked(boolean unlocked) {
        if (!Objects.equals(mUserUnlocked.getValue(), unlocked)) {
            mUserUnlocked.setValue(unlocked);
        }
    }

    /**
     * Updates the layout completion state.
     */
    public void setLayoutComplete(boolean complete) {
        if (!Objects.equals(mIsLayoutComplete.getValue(), complete)) {
            mIsLayoutComplete.setValue(complete);
        }
    }

    private void updateActiveWidgets() {
        List<WidgetConfiguration> widgets = mRepository.getWidgets();
        if (Boolean.TRUE.equals(mUserUnlocked.getValue())
                && Boolean.TRUE.equals(mIsLayoutComplete.getValue())) {
            mActiveWidgets.setValue(widgets);
        }
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (mReceiverRegistered) {
            try {
                getApplication().unregisterReceiver(mUserUnlockedReceiver);
            } catch (IllegalArgumentException e) {
                if (DEBUG) {
                    Log.d(TAG, "Receiver already unregistered");
                }
            }
        }
    }

    @VisibleForTesting
    WidgetRepository getRepository() {
        return mRepository;
    }
}
