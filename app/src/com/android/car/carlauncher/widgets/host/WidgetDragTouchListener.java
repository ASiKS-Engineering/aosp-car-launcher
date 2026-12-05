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

import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

/**
 * A RecyclerView OnItemTouchListener that detects long-press gestures to initiate dragging
 * via ItemTouchHelper, while respecting requestDisallowInterceptTouchEvent.
 */
public class WidgetDragTouchListener implements RecyclerView.OnItemTouchListener {
    private final RecyclerView mRecyclerView;
    private final ItemTouchHelper mTouchHelper;
    private final GestureDetector mGestureDetector;
    private boolean mDisallowIntercept = false;
    private boolean mLongPressHandled = false;

    @VisibleForTesting
    final GestureDetector.SimpleOnGestureListener mGestureListener =
            new GestureDetector.SimpleOnGestureListener() {
                @Override
                public void onLongPress(@NonNull MotionEvent e) {
                    if (!mDisallowIntercept) {
                        View child = mRecyclerView.findChildViewUnder(e.getX(), e.getY());
                        if (child != null) {
                            RecyclerView.ViewHolder holder =
                                    mRecyclerView.getChildViewHolder(child);
                            if (holder != null) {
                                mLongPressHandled = true;
                                mTouchHelper.startDrag(holder);
                            }
                        }
                    }
                }
            };

    public WidgetDragTouchListener(@NonNull RecyclerView recyclerView,
            @NonNull ItemTouchHelper touchHelper) {
        mRecyclerView = recyclerView;
        mTouchHelper = touchHelper;
        mGestureDetector = new GestureDetector(recyclerView.getContext(), mGestureListener);
    }

    @VisibleForTesting
    WidgetDragTouchListener(@NonNull RecyclerView recyclerView,
            @NonNull ItemTouchHelper touchHelper,
            @NonNull GestureDetector gestureDetector) {
        mRecyclerView = recyclerView;
        mTouchHelper = touchHelper;
        mGestureDetector = gestureDetector;
    }

    @Override
    public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            mDisallowIntercept = false;
            mLongPressHandled = false;
        }
        mGestureDetector.onTouchEvent(e);
        return mLongPressHandled;
    }

    @Override
    public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mLongPressHandled = false;
        }
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        mDisallowIntercept = disallowIntercept;
        if (disallowIntercept) {
            // Cancel the gesture detector to prevent false long-presses
            long now = SystemClock.uptimeMillis();
            MotionEvent cancelEvent = MotionEvent.obtain(
                    now, now, MotionEvent.ACTION_CANCEL, 0.0f, 0.0f, 0);
            mGestureDetector.onTouchEvent(cancelEvent);
            cancelEvent.recycle();
        }
    }

    @VisibleForTesting
    boolean isDisallowIntercept() {
        return mDisallowIntercept;
    }

    @VisibleForTesting
    void setDisallowIntercept(boolean disallowIntercept) {
        mDisallowIntercept = disallowIntercept;
    }
}
