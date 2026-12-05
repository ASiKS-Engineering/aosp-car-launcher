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

package com.android.car.carlauncher.widgets;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

/**
 * Utility class to detect long press gestures on a view, allowing touch interception
 * before child views consume or complete click actions.
 */
public class LongPressDetector {

    private final View mView;
    private final View.OnLongClickListener mListener;
    private final float mSlop;

    private boolean mHasPerformedLongPress;
    private Runnable mPendingCheckForLongPress;
    private float mDownX;
    private float mDownY;

    public LongPressDetector(@NonNull View v) {
        this(v, null);
    }

    public LongPressDetector(@NonNull View v, @Nullable View.OnLongClickListener listener) {
        mView = v;
        mListener = listener;
        mSlop = ViewConfiguration.get(mView.getContext()).getScaledTouchSlop();
    }

    /**
     * Handles touch events to schedule or cancel long-press checks.
     *
     * @param ev The MotionEvent being processed.
     */
    public void onTouchEvent(@NonNull MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                cancelLongPress();
                mDownX = ev.getX();
                mDownY = ev.getY();
                postCheckForLongPress();
                break;
            }
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                clearCallbacks();
                break;
            case MotionEvent.ACTION_MOVE: {
                if (mHasPerformedLongPress) {
                    break;
                }
                float dx = ev.getX() - mDownX;
                float dy = ev.getY() - mDownY;
                // Compare squared distance to avoid expensive Math.hypot / sqrt on touch streams.
                if (dx * dx + dy * dy > mSlop * mSlop) {
                    cancelLongPress();
                }
                break;
            }
            default:
                break;
        }
    }

    /**
     * Schedules a long-press timeout check on the view's handler.
     */
    private void postCheckForLongPress() {
        mHasPerformedLongPress = false;

        if (mPendingCheckForLongPress == null) {
            mPendingCheckForLongPress = this::triggerLongPress;
        }
        mView.postDelayed(mPendingCheckForLongPress, ViewConfiguration.getLongPressTimeout());
    }

    /**
     * Cancels any pending long press.
     */
    public void cancelLongPress() {
        mHasPerformedLongPress = false;
        clearCallbacks();
    }

    /**
     * Returns true if long press has been performed in the current touch gesture.
     */
    public boolean hasPerformedLongPress() {
        return mHasPerformedLongPress;
    }

    @VisibleForTesting
    void setHasPerformedLongPress(boolean hasPerformed) {
        mHasPerformedLongPress = hasPerformed;
    }

    /**
     * Executes the long-click action when the timeout runnable fires, updating the
     * long-press state if the listener or view consumes the long click.
     */
    private void triggerLongPress() {
        if (mView.getParent() == null
                || !mView.hasWindowFocus()
                || mHasPerformedLongPress) {
            return;
        }
        boolean handled = (mListener != null)
                ? mListener.onLongClick(mView)
                : mView.performLongClick();
        if (handled) {
            mHasPerformedLongPress = true;
            mView.setPressed(false);
        }
        clearCallbacks();
    }

    /**
     * Clears any scheduled long-press callback from the view's handler queue.
     */
    private void clearCallbacks() {
        if (mPendingCheckForLongPress != null) {
            mView.removeCallbacks(mPendingCheckForLongPress);
        }
    }
}
