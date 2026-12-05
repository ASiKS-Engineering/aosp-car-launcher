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

import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

/**
 * View holder for a widget filter item.
 */
public class WidgetFilterViewHolder extends RecyclerView.ViewHolder {
    private final ImageView mFilterIcon;
    private final TextView mFilterName;

    public WidgetFilterViewHolder(@NonNull View itemView) {
        super(itemView);
        mFilterIcon = itemView.findViewById(R.id.filter_icon);
        mFilterName = itemView.findViewById(R.id.filter_name);
    }

    /**
     * Sets the filter content for this view holder.
     *
     * @param filterIcon The icon of the filter.
     * @param filterName The name of the filter.
     * @param isSelected True if the item is selected, false otherwise.
     */
    public void bind(@NonNull Drawable filterIcon, @NonNull String filterName, boolean isSelected) {
        mFilterIcon.setImageDrawable(filterIcon);
        mFilterName.setText(filterName);
        setSelected(isSelected);
    }

    /**
     * Updates the selection state and typeface weight of this filter item view holder.
     *
     * @param isSelected Whether the filter item is selected.
     */
    public void setSelected(boolean isSelected) {
        itemView.setSelected(isSelected);
        mFilterName.setTypeface(null,
                isSelected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }
}
