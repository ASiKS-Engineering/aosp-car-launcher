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
import android.view.MotionEvent;
import android.view.View;

/** Touch listener for resizing widgets by dragging handles. */
public class WidgetResizeTouchListener implements View.OnTouchListener {
    private static final String TAG = "WidgetResizeTouch";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public enum Axis {
        HORIZONTAL,
        VERTICAL
    }

    public enum Direction {
        START(-1),
        END(1);

        final int mMultiplier;

        Direction(int multiplier) {
            this.mMultiplier = multiplier;
        }
    }

    /** Callback for resize events. */
    public interface OnResizeListener {
        /** Called when the user starts dragging the resize handle. */
        void onResizeStart();

        /** Called dynamically as the user drags the resize handle. */
        void onResize(int newSize);

        /** Called when the user releases the resize handle. */
        void onResizeComplete(int finalSize);
    }

    private final View mTargetView;
    private final Axis mAxis;
    private final Direction mDirection;
    private final int mMinLimit;
    private final int mMaxLimit;
    private final OnResizeListener mListener;

    private float mInitialTouchVal;
    private int mInitialSize;
    private int mCurrentClampedSize;

    public WidgetResizeTouchListener(
            View targetView,
            Axis axis,
            Direction direction,
            int minLimit,
            int maxLimit,
            OnResizeListener listener) {
        mTargetView = targetView;
        mAxis = axis;
        mDirection = direction;
        mMinLimit = minLimit;
        mMaxLimit = maxLimit;
        mListener = listener;
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        return switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                if (v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                mListener.onResizeStart();
                mInitialTouchVal = (mAxis == Axis.HORIZONTAL) ? event.getRawX() : event.getRawY();
                mInitialSize =
                        (mAxis == Axis.HORIZONTAL)
                                ? mTargetView.getWidth()
                                : mTargetView.getHeight();
                mCurrentClampedSize = mInitialSize;
                yield true;
            }
            case MotionEvent.ACTION_MOVE -> {
                float currentTouchVal =
                        (mAxis == Axis.HORIZONTAL) ? event.getRawX() : event.getRawY();
                float delta = currentTouchVal - mInitialTouchVal;
                int sizeDelta = Math.round(delta * mDirection.mMultiplier);
                int newSize = mInitialSize + sizeDelta;
                mCurrentClampedSize = Math.max(mMinLimit, Math.min(mMaxLimit, newSize));
                if (DEBUG) {
                    String viewId =
                            v.getId() != View.NO_ID
                                    ? v.getResources().getResourceEntryName(v.getId())
                                    : "no_id";
                    Log.d(
                            TAG,
                            "onTouch MOVE: view="
                                    + viewId
                                    + ", delta="
                                    + delta
                                    + ", sizeDelta="
                                    + sizeDelta
                                    + ", newSize="
                                    + newSize
                                    + ", clamped="
                                    + mCurrentClampedSize
                                    + ", min="
                                    + mMinLimit
                                    + ", max="
                                    + mMaxLimit);
                }
                mListener.onResize(mCurrentClampedSize);
                yield true;
            }
            case MotionEvent.ACTION_UP -> {
                v.performClick();
                mListener.onResizeComplete(mCurrentClampedSize);
                yield true;
            }
            case MotionEvent.ACTION_CANCEL -> {
                mListener.onResizeComplete(mCurrentClampedSize);
                yield true;
            }
            default -> false;
        };
    }
}
