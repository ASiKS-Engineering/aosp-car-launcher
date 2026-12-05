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

/**
 * Constants used by Car Launcher widgets.
 */
public final class WidgetConstants {
    private WidgetConstants() {}

    /**
     * Intent action to launch a configuration activity for creating a custom widget.
     */
    public static final String ACTION_CREATE = "com.android.car.widgets.ACTION_CREATE";

    /** Extra key for host default widget width dimension. */
    public static final String EXTRA_DEFAULT_WIDGET_WIDTH = "extra_default_widget_width";

    /** Extra key for host default widget height dimension. */
    public static final String EXTRA_DEFAULT_WIDGET_HEIGHT = "extra_default_widget_height";

    /** Extra key for host max widget width dimension. */
    public static final String EXTRA_MAX_WIDGET_WIDTH = "extra_max_widget_width";

    /** Extra key for host max widget height dimension. */
    public static final String EXTRA_MAX_WIDGET_HEIGHT = "extra_max_widget_height";
}
