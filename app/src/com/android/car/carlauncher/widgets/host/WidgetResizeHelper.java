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

import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;

import com.android.car.carlauncher.R;

/** Helper class to manage resize handles for widget and home card view holders. */
public class WidgetResizeHelper {
    private static final String TAG = "WidgetResizeHelper";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final View mLeftHandle;
    private final View mRightHandle;
    private final View mTopHandle;
    private final View mBottomHandle;
    private final View mTargetView;

    public WidgetResizeHelper(@NonNull View root, @NonNull View targetView) {
        mTargetView = targetView;
        mLeftHandle = root.findViewById(R.id.resize_handle_left);
        mRightHandle = root.findViewById(R.id.resize_handle_right);
        mTopHandle = root.findViewById(R.id.resize_handle_top);
        mBottomHandle = root.findViewById(R.id.resize_handle_bottom);
    }

    /** Sets up the resize handles based on orientation and limits. */
    public void setupResizeHandles(
            boolean showOverlay,
            boolean isLandscape,
            int minSize,
            int maxSize,
            @NonNull WidgetResizeTouchListener.OnResizeListener resizeListener) {

        hideResizeHandles();

        if (!showOverlay) {
            return;
        }

        boolean isRtl = (mTargetView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        if (DEBUG) {
            Log.d(TAG, "setupResizeHandles: isLandscape=" + isLandscape + ", isRtl=" + isRtl);
        }

        if (isLandscape) {
            if (mRightHandle != null) {
                mRightHandle.setVisibility(View.VISIBLE);
                WidgetResizeTouchListener.Direction direction = isRtl
                        ? WidgetResizeTouchListener.Direction.START
                        : WidgetResizeTouchListener.Direction.END;
                mRightHandle.setOnTouchListener(new WidgetResizeTouchListener(
                        mTargetView,
                        WidgetResizeTouchListener.Axis.HORIZONTAL,
                        direction,
                        minSize,
                        maxSize,
                        resizeListener
                ));
            }
        } else {
            if (mBottomHandle != null) {
                mBottomHandle.setVisibility(View.VISIBLE);
                mBottomHandle.setOnTouchListener(new WidgetResizeTouchListener(
                        mTargetView,
                        WidgetResizeTouchListener.Axis.VERTICAL,
                        WidgetResizeTouchListener.Direction.END,
                        minSize,
                        maxSize,
                        resizeListener
                ));
            }
        }
    }

    /** Hides all resize handles. */
    public void hideResizeHandles() {
        if (mLeftHandle != null) mLeftHandle.setVisibility(View.GONE);
        if (mRightHandle != null) mRightHandle.setVisibility(View.GONE);
        if (mTopHandle != null) mTopHandle.setVisibility(View.GONE);
        if (mBottomHandle != null) mBottomHandle.setVisibility(View.GONE);
    }
}
