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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels

import android.content.Context
import android.view.View

/**
 * Extensible interface representing an additional panel hosted within the Control Bar sliding drawer.
 * Allows OEMs and platform developers to register new panels declaratively.
 */
interface ControlBarPanel {
    /** Unique identifier for this panel. */
    val panelId: Int

    /** Resource ID of the toggle button associated with this panel. */
    val toggleButtonId: Int

    /** Resource ID of the container view hosting this panel's content. */
    val containerViewId: Int

    /** Whether this panel is currently enabled. */
    var isEnabled: Boolean

    /** Optional callback invoked when the panel requests to close itself (e.g. content became empty while open). */
    var onCloseRequested: (() -> Unit)?

    /** Optional callback invoked when content is updated while the panel is open (to trigger bounds relayout). */
    var onContentUpdatedWhileOpen: (() -> Unit)?

    /**
     * Binds the toggle button associated with this panel from the layout root view.
     */
    fun bindToggleButton(rootView: View)

    /**
     * Returns the target size in pixels (width in landscape, height in portrait) for this panel.
     *
     * @param context the application context to retrieve sizing resources
     * @param totalWidth the total width of the host card in pixels
     * @param totalHeight the total height of the host card in pixels
     * @param isPortrait true if the layout is in portrait mode
     */
    fun getTargetSizePx(
        context: Context,
        totalWidth: Int,
        totalHeight: Int,
        isPortrait: Boolean
    ): Int

    /**
     * Called when this panel is opened inside the sliding sheet.
     *
     * @param context the application context
     * @param container the root view hosting this panel's content
     * @param isPortrait true if the layout is in portrait mode
     */
    fun onPanelOpened(context: Context, container: View, isPortrait: Boolean)

    /**
     * Called when this panel is closed.
     */
    fun onPanelClosed()
}
