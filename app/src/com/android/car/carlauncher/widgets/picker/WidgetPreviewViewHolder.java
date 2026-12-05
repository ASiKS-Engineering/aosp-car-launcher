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

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.WidgetSizingCalculator;

/**
 * View holder for a widget preview item.
 */
public class WidgetPreviewViewHolder extends RecyclerView.ViewHolder {
    private static final String TAG = "Widgets.WPViewHolder";
    private final View mCardView;
    private final ImageView mPreviewImage;
    private final FrameLayout mPreviewContainer;
    private final TextView mWidgetLabel;
    private final View mClickOverlay;

    public WidgetPreviewViewHolder(@NonNull View view) {
        super(view);
        mCardView = view.findViewById(R.id.preview_item_root);
        mPreviewImage = view.findViewById(R.id.widget_preview_image);
        mPreviewContainer = view.findViewById(R.id.widget_preview_container);
        mWidgetLabel = view.findViewById(R.id.widget_label);
        mClickOverlay = view.findViewById(R.id.widget_preview_click_overlay);
    }

    /**
     * Binds the widget preview item to this view holder.
     *
     * @param widgetPreviewItem The item to bind.
     * @param listener          The listener to trigger when the item is clicked.
     * @param defaultWidth      Host default widget width.
     * @param defaultHeight     Host default widget height.
     * @param maxWidth          Host max widget width.
     * @param maxHeight         Host max widget height.
     */
    public void bind(WidgetPreviewItem widgetPreviewItem,
            WidgetPreviewAdapter.OnWidgetPreviewClickListener listener,
            int defaultWidth, int defaultHeight, int maxWidth, int maxHeight) {
        mWidgetLabel.setVisibility(View.GONE);
        mPreviewImage.setVisibility(View.GONE);
        mPreviewContainer.setVisibility(View.GONE);
        mPreviewContainer.removeAllViews();

        if (widgetPreviewItem.getLabel() != null) {
            mWidgetLabel.setText(widgetPreviewItem.getLabel());
            mWidgetLabel.setVisibility(View.VISIBLE);
        }

        View.OnClickListener clickListener = v -> {
            if (listener != null) {
                listener.onWidgetPreviewClick(widgetPreviewItem);
            }
        };

        mCardView.setOnClickListener(clickListener);
        if (mClickOverlay != null) {
            mClickOverlay.setOnClickListener(clickListener);
        }

        Context remoteContext = null;
        try {
            remoteContext = itemView.getContext().createPackageContext(
                    widgetPreviewItem.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Package not found for context: " + widgetPreviewItem.getPackageName());
        }

        if (remoteContext == null) {
            // Fallback to default preview
            setupDefaultPreview();
            return;
        }

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(
                        itemView.getContext(), widgetPreviewItem.getInfo(),
                        defaultWidth, defaultHeight, maxWidth, maxHeight);
        ViewGroup.LayoutParams containerLp = mPreviewContainer.getLayoutParams();
        if (containerLp != null) {
            containerLp.width = dims.width;
            containerLp.height = dims.height;
            mPreviewContainer.setLayoutParams(containerLp);
        }

        float scaleFactor = itemView.getContext().getResources()
                .getFloat(R.dimen.widget_scale_factor);

        if (setupPreviewLayout(remoteContext, widgetPreviewItem, dims, scaleFactor)) {
            // successfully setup preview layout
            return;
        }

        if (setupPreviewImage(remoteContext, widgetPreviewItem, dims)) {
            // successfully setup preview image
            return;
        }

        if (setupInitialLayout(remoteContext, widgetPreviewItem, dims, scaleFactor)) {
            // successfully setup initial layout fallback
            return;
        }

        // Fallback to default preview
        setupDefaultPreview();
    }

    private boolean setupInitialLayout(Context remoteContext,
            WidgetPreviewItem widgetPreviewItem,
            WidgetSizingCalculator.WidgetDimensions dims,
            float scaleFactor) {
        return setupWidgetLayout(remoteContext, widgetPreviewItem, dims, scaleFactor,
                widgetPreviewItem.getInfo().initialLayout);
    }

    private boolean setupPreviewLayout(Context remoteContext,
            WidgetPreviewItem widgetPreviewItem,
            WidgetSizingCalculator.WidgetDimensions dims,
            float scaleFactor) {
        return setupWidgetLayout(remoteContext, widgetPreviewItem, dims, scaleFactor,
                widgetPreviewItem.getInfo().previewLayout);
    }

    private boolean setupWidgetLayout(Context remoteContext,
            WidgetPreviewItem widgetPreviewItem,
            WidgetSizingCalculator.WidgetDimensions dims,
            float scaleFactor, @IdRes int layoutId) {
        if (layoutId == 0) {
            return false;
        }
        View previewLayoutView = null;

        try {
            // TODO: b/514463818 - load preview layout on background thread
            String remotePackage = remoteContext.getPackageName();
            String hostPackage = itemView.getContext().getPackageName();
            boolean isHostPackage = remotePackage != null && remotePackage.equals(hostPackage);
            Context contextToUse = isHostPackage
                    ? new ContextThemeWrapper(remoteContext, itemView.getContext().getTheme())
                    : remoteContext;
            previewLayoutView = LayoutInflater.from(contextToUse).inflate(
                    layoutId, mPreviewContainer, false);

        } catch (Exception e) {
            Log.w(TAG, "Error inflating layout " + layoutId + " for "
                    + widgetPreviewItem.getLabel(), e);
        }
        if (previewLayoutView == null) {
            return false;

        }
        previewLayoutView.setScaleX(scaleFactor);
        previewLayoutView.setScaleY(scaleFactor);

        FrameLayout.LayoutParams childLp = new FrameLayout.LayoutParams(
                dims.scaledWidth, dims.scaledHeight);
        childLp.gravity = Gravity.CENTER;
        previewLayoutView.setLayoutParams(childLp);

        mPreviewContainer.addView(previewLayoutView);
        mPreviewContainer.setVisibility(View.VISIBLE);
        return true;
    }

    private boolean setupPreviewImage(Context remoteContext,
            WidgetPreviewItem widgetPreviewItem,
            WidgetSizingCalculator.WidgetDimensions dims) {
        if (widgetPreviewItem.getInfo().previewImage == 0) {
            return false;
        }
        Drawable previewImageDrawable = null;
        try {
            // TODO: b/514463818 - load preview image on background thread
            previewImageDrawable = remoteContext.getResources().getDrawableForDensity(
                    widgetPreviewItem.getInfo().previewImage, /* density= */ 0, /* theme= */ null);
        } catch (Exception e) {
            Log.e(TAG, "Error loading previewImage for " + widgetPreviewItem.getLabel(), e);
        }
        if (previewImageDrawable == null) {
            return false;
        }
        int intrinsicWidth = previewImageDrawable.getIntrinsicWidth();
        int intrinsicHeight = previewImageDrawable.getIntrinsicHeight();
        ViewGroup.LayoutParams imageLp = mPreviewImage.getLayoutParams();
        if (imageLp != null) {
            if (intrinsicWidth > 0 && intrinsicHeight > 0) {
                float scale = Math.min((float) dims.width / intrinsicWidth,
                        (float) dims.height / intrinsicHeight);
                imageLp.width = Math.round(intrinsicWidth * scale);
                imageLp.height = Math.round(intrinsicHeight * scale);
            } else {
                imageLp.width = dims.width;
                imageLp.height = dims.height;
            }
            mPreviewImage.setLayoutParams(imageLp);
        }
        mPreviewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mPreviewImage.setImageDrawable(previewImageDrawable);
        mPreviewImage.setVisibility(View.VISIBLE);
        return true;
    }


    private void setupDefaultPreview() {
        mPreviewImage.setImageResource(android.R.drawable.ic_menu_gallery);
        mPreviewImage.setVisibility(View.VISIBLE);
    }
}
