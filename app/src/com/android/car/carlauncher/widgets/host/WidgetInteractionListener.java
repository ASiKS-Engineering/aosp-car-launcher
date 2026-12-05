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

/**
 * Unified listener interface for handling widget-related user interactions
 * from the host view/adapter layer.
 */
public interface WidgetInteractionListener {
    /**
     * Called when the user clicks the "Add Widget" button item.
     */
    void onAddWidgetClicked();

    /**
     * Called when the user clicks the remove button inside a widget's overlay.
     *
     * @param widgetConfigId the configuration ID of the widget to remove.
     */
    void onRemoveWidgetClicked(String widgetConfigId);

    /**
     * Called when the user starts resizing a widget or the Home Card.
     */
    void onResizeStart();

    /**
     * Called when a widget is resized.
     *
     * @param widgetConfigId the configuration ID of the widget.
     * @param width the new width of the widget in pixels.
     * @param height the new height of the widget in pixels.
     */
    void onWidgetResize(String widgetConfigId, int width, int height);

    /**
     * Called when the Home Card is resized.
     *
     * @param width the new width of the Home Card in pixels.
     * @param height the new height of the Home Card in pixels.
     */
    void onHomeCardResize(int width, int height);
}
