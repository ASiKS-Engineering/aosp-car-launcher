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

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Adapter for displaying a list of widget filters.
 *
 * TODO: b/515446214 - Migrate this class to Kotlin.
 */
public class WidgetFilterAdapter extends RecyclerView.Adapter<WidgetFilterViewHolder> {
    private static final String TAG = "Widgets.WFAdapter";
    private static final int DEFAULT_SELECTED_POS = 0;
    private static final String PAYLOAD_SELECTION_CHANGE = "PAYLOAD_SELECTION_CHANGE";

    private final List<WidgetFilterItem> mFilterItems = new ArrayList<>();
    private final Consumer<WidgetFilterItem> mItemSelectedCallback;
    private int mSelectedPosition = -1;

    /**
     * @param itemSelectedCallback The callback invoked when an item is selected.
     */
    public WidgetFilterAdapter(@Nullable Consumer<WidgetFilterItem> itemSelectedCallback) {
        mItemSelectedCallback = itemSelectedCallback;
    }

    /**
     * Sets up the filter items for this adapter and updates the data set.
     *
     * @param items The list of {@link WidgetFilterItem} to display.
     */
    public void setupFilterItems(@NonNull List<WidgetFilterItem> items) {
        mFilterItems.clear();
        mFilterItems.addAll(items);
        if (!mFilterItems.isEmpty()) {
            mSelectedPosition = DEFAULT_SELECTED_POS;
            if (mItemSelectedCallback != null) {
                mItemSelectedCallback.accept(items.get(DEFAULT_SELECTED_POS));
            }
        } else {
            mSelectedPosition = -1;
        }
        // TODO: b/514436678 - Implement diffutils to update the adapter
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public WidgetFilterViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.widget_picker_filter_item, parent, false);
        return new WidgetFilterViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WidgetFilterViewHolder holder, int position) {
        WidgetFilterItem widgetFilterItem = mFilterItems.get(position);
        if (isDebugLoggable()) {
            Log.d(TAG, "onBindViewHolder: Binding position " + position
                    + ", label=" + widgetFilterItem.getLabel());
        }
        holder.bind(widgetFilterItem.getIcon(), widgetFilterItem.getLabel(),
                position == mSelectedPosition);
        holder.itemView.setOnClickListener(v -> selectFilter(widgetFilterItem, position));
    }

    @Override
    public void onBindViewHolder(@NonNull WidgetFilterViewHolder holder, int position,
            @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_SELECTION_CHANGE)) {
            holder.setSelected(position == mSelectedPosition);
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public int getItemCount() {
        return mFilterItems.size();
    }

    private void selectFilter(WidgetFilterItem widgetFilterItem, int position) {
        if (mSelectedPosition == position) {
            return;
        }
        if (isDebugLoggable()) {
            Log.d(TAG, "Selected filter item: " + widgetFilterItem.getLabel());
        }
        int prev = mSelectedPosition;
        mSelectedPosition = position;
        if (isValidPosition(prev)) {
            notifyItemChanged(prev, PAYLOAD_SELECTION_CHANGE);
        }
        if (isValidPosition(mSelectedPosition)) {
            notifyItemChanged(mSelectedPosition, PAYLOAD_SELECTION_CHANGE);
        }
        if (mItemSelectedCallback != null) {
            mItemSelectedCallback.accept(widgetFilterItem);
        }
    }

    private boolean isValidPosition(int position) {
        return position >= 0 && position < mFilterItems.size();
    }

    private static boolean isDebugLoggable() {
        return Log.isLoggable(TAG, Log.DEBUG);
    }
}
