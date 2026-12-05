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

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * An OnItemTouchListener for RecyclerView that intercepts touch events landing on resize handles
 * (even if outside child bounds) and dispatches them directly to the handle views, preventing
 * neighbor views from consuming the touches and causing scrolls.
 */
public class WidgetResizeItemTouchListener implements RecyclerView.OnItemTouchListener {
    private static final String TAG = "WidgetResizeItemTouch";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    private View mActiveHandle;
    private long mLastDispatchedTime = -1;
    private int mLastDispatchedAction = -1;

    @Override
    public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
        float rawX = e.getRawX();
        float rawY = e.getRawY();
        int action = e.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            mActiveHandle = null;
            for (int i = rv.getChildCount() - 1; i >= 0; i--) {
                View child = rv.getChildAt(i);
                RecyclerView.ViewHolder holder = rv.getChildViewHolder(child);
                if (!(holder instanceof OverlayViewHolder)) {
                    continue;
                }
                OverlayViewHolder ovh = (OverlayViewHolder) holder;
                mActiveHandle = findTouchedHandle(ovh, rawX, rawY);
                if (mActiveHandle == null) {
                    continue;
                }
                if (DEBUG) {
                    Log.d(
                            TAG,
                            "onInterceptTouchEvent ACTION_DOWN: Found touched handle "
                                    + mActiveHandle
                                            .getResources()
                                            .getResourceEntryName(mActiveHandle.getId()));
                }
                dispatchToHandle(mActiveHandle, e);
                return true;
            }
        } else if (mActiveHandle != null) {
            dispatchToHandle(mActiveHandle, e);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                mActiveHandle = null;
            }
            return true;
        }
        return false;
    }

    @Override
    public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
        if (mActiveHandle == null) {
            return;
        }
        dispatchToHandle(mActiveHandle, event);

        if (event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            if (DEBUG) {
                Log.d(
                        TAG,
                        "onTouchEvent: Ending gesture for handle "
                                + mActiveHandle
                                        .getResources()
                                        .getResourceEntryName(mActiveHandle.getId()));
            }
            mActiveHandle = null;
        }
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        // No-op. We are the ones intercepting, we don't need to respect disallow from others
        // for the resize handles.
    }

    private void dispatchToHandle(View handle, MotionEvent event) {
        if (event.getEventTime() == mLastDispatchedTime
                && event.getAction() == mLastDispatchedAction) {
            return; // Already dispatched in this cycle
        }
        mLastDispatchedTime = event.getEventTime();
        mLastDispatchedAction = event.getAction();

        MotionEvent transformedEvent = MotionEvent.obtain(event);
        int[] location = new int[2];
        handle.getLocationOnScreen(location);
        transformedEvent.setLocation(event.getRawX() - location[0], event.getRawY() - location[1]);
        handle.dispatchTouchEvent(transformedEvent);
        transformedEvent.recycle();
    }

    private View findTouchedHandle(OverlayViewHolder ovh, float rawX, float rawY) {
        if (isPointInsideView(rawX, rawY, ovh.mLeftHandle)) return ovh.mLeftHandle;
        if (isPointInsideView(rawX, rawY, ovh.mRightHandle)) return ovh.mRightHandle;
        if (isPointInsideView(rawX, rawY, ovh.mTopHandle)) return ovh.mTopHandle;
        if (isPointInsideView(rawX, rawY, ovh.mBottomHandle)) return ovh.mBottomHandle;
        return null;
    }

    private boolean isPointInsideView(float x, float y, View view) {
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return false;
        }
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        int viewX = location[0];
        int viewY = location[1];
        return (x >= viewX && x < (viewX + view.getWidth()))
                && (y >= viewY && y < (viewY + view.getHeight()));
    }
}
