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
import android.content.Context;
import android.content.pm.PackageManager;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.android.car.carlauncher.R;

/**
 * A placeholder view displayed when a widget requires user action (binding or configuration)
 * to be fully loaded. Tapping this view triggers the corresponding setup flow.
 */
public class PendingWidgetView extends FrameLayout {
    /**
     * Enum representing the pending state of the widget.
     */
    public enum State {
        /** Widget requires user bind permission. */
        NEEDS_BIND,
        /** Widget requires user configuration. */
        NEEDS_CONFIG
    }

    private final int mWidgetId;
    private final String mWidgetConfigId;
    private final AppWidgetProviderInfo mProviderInfo;
    private final State mState;

    /**
     * Constructs a new PendingWidgetView.
     *
     * @param context The context.
     * @param widgetId The app widget ID.
     * @param widgetConfigId The widget configuration ID.
     * @param providerInfo The provider info of the widget.
     * @param state The state of the pending widget.
     */
    public PendingWidgetView(@NonNull Context context, int widgetId, @NonNull String widgetConfigId,
            @NonNull AppWidgetProviderInfo providerInfo, @NonNull State state) {
        super(context);
        mWidgetId = widgetId;
        mWidgetConfigId = widgetConfigId;
        mProviderInfo = providerInfo;
        mState = state;

        LayoutInflater.from(context).inflate(R.layout.widget_placeholder, this, true);
        setFocusable(true);
        setupUI();
    }

    /**
     * Returns the app widget ID.
     */
    public int getWidgetId() {
        return mWidgetId;
    }

    /**
     * Returns the widget configuration ID.
     */
    @NonNull
    public String getWidgetConfigId() {
        return mWidgetConfigId;
    }

    /**
     * Returns the provider info of the widget.
     */
    @NonNull
    public AppWidgetProviderInfo getProviderInfo() {
        return mProviderInfo;
    }

    /**
     * Returns the state of the pending widget.
     */
    @NonNull
    public State getState() {
        return mState;
    }

    private void setupUI() {
        TextView title = findViewById(R.id.placeholder_title);
        TextView subtitle = findViewById(R.id.placeholder_subtitle);
        ImageView icon = findViewById(R.id.placeholder_icon);

        PackageManager packageManager = getContext().getPackageManager();

        // Set title to widget label
        CharSequence label = mProviderInfo.loadLabel(packageManager);
        title.setText(label != null ? label : mProviderInfo.provider.getPackageName());

        // Set subtitle based on state
        subtitle.setText(mState == State.NEEDS_BIND
                ? R.string.tap_to_bind_widget
                : R.string.tap_to_configure_widget);

        // Try to load the app icon
        try {
            icon.setImageDrawable(packageManager.getApplicationIcon(
                    mProviderInfo.provider.getPackageName()));
        } catch (PackageManager.NameNotFoundException e) {
            icon.setImageDrawable(packageManager.getDefaultActivityIcon());
        }
    }
}
