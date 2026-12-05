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

import android.view.View;

import androidx.annotation.NonNull;

/**
 * Data model representing an item in the widget host RecyclerView.
 * Can be either a Media Card, an App Widget, or an Add Widget button.
 */
public sealed interface WidgetItem permits WidgetItem.HomeCardItem,
        WidgetItem.AppWidgetItem, WidgetItem.AddWidgetButtonItem {

    /** Returns a copy of this item with its overlay state set to {@code shown}. */
    WidgetItem withOverlay(boolean shown);

    /** Represents the Home Card item. */
    record HomeCardItem(
            boolean showOverlay,
            int width,
            int height
    ) implements WidgetItem {
        public HomeCardItem() {
            this(false, -1, -1);
        }

        @Override
        public WidgetItem withOverlay(boolean shown) {
            return showOverlay == shown ? this : new HomeCardItem(shown, width, height);
        }
    }

    /** Represents a live App Widget item. */
    record AppWidgetItem(
            @NonNull String widgetConfigId,
            int appWidgetId,
            @NonNull View widgetView,
            boolean showOverlay,
            int width,
            int height
    ) implements WidgetItem {
        public AppWidgetItem(
                @NonNull String widgetConfigId, int appWidgetId, @NonNull View widgetView) {
            this(widgetConfigId, appWidgetId, widgetView, false, -1, -1);
        }

        public AppWidgetItem(
                @NonNull String widgetConfigId, int appWidgetId, @NonNull View widgetView,
                int width, int height) {
            this(widgetConfigId, appWidgetId, widgetView, false, width, height);
        }

        @Override
        public WidgetItem withOverlay(boolean shown) {
            return showOverlay == shown
                    ? this
                    : new AppWidgetItem(widgetConfigId, appWidgetId, widgetView, shown,
                            width, height);
        }
    }

    /** Represents the "Add Widget" button item. */
    record AddWidgetButtonItem() implements WidgetItem {
        @Override
        public WidgetItem withOverlay(boolean shown) {
            return this;
        }
    }
}
