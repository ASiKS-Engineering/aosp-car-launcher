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
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/**
 * ViewHolder for rendering the Add Widget button.
 */
public class AddWidgetViewHolder extends RecyclerView.ViewHolder {

    public AddWidgetViewHolder(@NonNull View itemView) {
        super(itemView);
    }

    /**
     * Binds the interaction listener to the Add Widget button view.
     */
    public void bind(@Nullable WidgetInteractionListener listener) {
        itemView.setOnClickListener(listener != null ? v -> listener.onAddWidgetClicked() : null);
    }
}
