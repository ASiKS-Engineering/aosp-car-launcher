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

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying widget previews in a RecyclerView.
 */
public class WidgetPreviewAdapter extends RecyclerView.Adapter<WidgetPreviewViewHolder> {
    /** Listener for widget preview clicks. */
    public interface OnWidgetPreviewClickListener {
        /** Called when a widget preview is clicked. */
        void onWidgetPreviewClick(WidgetPreviewItem item);
    }

    private final List<WidgetPreviewItem> mWidgetPreviews = new ArrayList<>();
    private final OnWidgetPreviewClickListener mListener;
    private final int mDefaultWidgetWidth;
    private final int mDefaultWidgetHeight;
    private final int mMaxWidgetWidth;
    private final int mMaxWidgetHeight;

    public WidgetPreviewAdapter(@NonNull OnWidgetPreviewClickListener listener,
            int defaultWidgetWidth, int defaultWidgetHeight,
            int maxWidgetWidth, int maxWidgetHeight) {
        mListener = listener;
        mDefaultWidgetWidth = defaultWidgetWidth;
        mDefaultWidgetHeight = defaultWidgetHeight;
        mMaxWidgetWidth = maxWidgetWidth;
        mMaxWidgetHeight = maxWidgetHeight;
    }

    @NonNull
    @Override
    public WidgetPreviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.widget_picker_preview_item, parent, false);
        return new WidgetPreviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WidgetPreviewViewHolder holder, int position) {
        holder.bind(mWidgetPreviews.get(position), mListener,
                mDefaultWidgetWidth, mDefaultWidgetHeight,
                mMaxWidgetWidth, mMaxWidgetHeight);
    }

    @Override
    public int getItemCount() {
        return mWidgetPreviews.size();
    }

    /**
     * Sets up new widget previews for this adapter and updates the data set.
     *
     * @param previews The list of {@link WidgetPreviewItem} to display.
     */
    public void setupNewPreviews(@NonNull List<WidgetPreviewItem> previews) {
        mWidgetPreviews.clear();
        mWidgetPreviews.addAll(previews);
        // TODO: b/514436678 - Implement diffutils to update the adapter
        notifyDataSetChanged();
    }
}
