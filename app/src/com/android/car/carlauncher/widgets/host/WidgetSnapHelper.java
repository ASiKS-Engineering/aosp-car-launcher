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

import android.content.Context;
import android.util.DisplayMetrics;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.OrientationHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

/**
 * {@link LinearSnapHelper} extension that snaps RecyclerView widgets to the top/start edge,
 * and only snaps to the last item (Add Button) if scrolled all the way to the end.
 */
public class WidgetSnapHelper extends LinearSnapHelper {
    private static final float MILLISECONDS_PER_INCH = 25f;
    private final float mFlingMomentumMultiplier;
    private final float mSnapThreshold;
    private final float mScrollSpeedFactor;

    @Nullable
    private OrientationHelper mVerticalHelper;
    @Nullable
    private OrientationHelper mHorizontalHelper;

    public WidgetSnapHelper(@NonNull Context context) {
        mFlingMomentumMultiplier = context.getResources().getFloat(
                R.dimen.config_fling_momentum_multiplier);
        mSnapThreshold = context.getResources().getFloat(
                R.dimen.config_widget_snap_threshold);
        mScrollSpeedFactor = context.getResources().getFloat(
                R.dimen.config_fling_scroll_speed_factor);
    }

    private RecyclerView mRecyclerView;
    private int mScrollDirection = 0;

    private final RecyclerView.OnScrollListener mScrollListener =
            new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
                    if (lm == null) {
                        return;
                    }
                    if (lm.canScrollVertically() && dy != 0) {
                        mScrollDirection = dy;
                    } else if (lm.canScrollHorizontally() && dx != 0) {
                        mScrollDirection = dx;
                    }
                }

                @Override
                public void onScrollStateChanged(@NonNull RecyclerView recyclerView,
                        int newState) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        mScrollDirection = 0;
                    }
                }
            };

    @Override
    public void attachToRecyclerView(@Nullable RecyclerView recyclerView)
            throws IllegalStateException {
        if (mRecyclerView == recyclerView) {
            return;
        }
        if (mRecyclerView != null) {
            mRecyclerView.removeOnScrollListener(mScrollListener);
        }
        mRecyclerView = recyclerView;
        super.attachToRecyclerView(recyclerView);
        if (mRecyclerView != null) {
            mRecyclerView.addOnScrollListener(mScrollListener);
        }
    }

    /**
     * Triggers an explicit smooth snap to the nearest target view to resolve any layout drift.
     */
    public void snapToTargetView() {
        if (mRecyclerView == null) {
            return;
        }
        RecyclerView.LayoutManager layoutManager = mRecyclerView.getLayoutManager();
        if (layoutManager == null) {
            return;
        }
        View snapView = findSnapView(layoutManager);
        if (snapView == null) {
            return;
        }
        int[] snapDistance = calculateDistanceToFinalSnap(layoutManager, snapView);
        if (snapDistance[0] != 0 || snapDistance[1] != 0) {
            mRecyclerView.smoothScrollBy(snapDistance[0], snapDistance[1]);
        }
    }

    @Override
    public boolean onFling(int velocityX, int velocityY) {
        return super.onFling(
                (int) (velocityX * mFlingMomentumMultiplier),
                (int) (velocityY * mFlingMomentumMultiplier));
    }

    @Nullable
    @Override
    protected LinearSmoothScroller createScroller(RecyclerView.LayoutManager layoutManager) {
        if (!(layoutManager instanceof RecyclerView.SmoothScroller.ScrollVectorProvider)) {
            return null;
        }
        return new LinearSmoothScroller(mRecyclerView.getContext()) {
            @Override
            protected void onTargetFound(View targetView, RecyclerView.State state, Action action) {
                if (mRecyclerView == null || mRecyclerView.getLayoutManager() == null) {
                    return;
                }
                int[] snapDistances = calculateDistanceToFinalSnap(mRecyclerView.getLayoutManager(),
                        targetView);
                int dx = snapDistances[0];
                int dy = snapDistances[1];
                int distance = (int) Math.sqrt(dx * dx + dy * dy);
                int time = calculateTimeForDeceleration(distance);
                if (time > 0) {
                    action.update(dx, dy, time, mDecelerateInterpolator);
                }
            }

            @Override
            protected float calculateSpeedPerPixel(DisplayMetrics displayMetrics) {
                return (MILLISECONDS_PER_INCH * mScrollSpeedFactor) / displayMetrics.densityDpi;
            }
        };
    }

    @Override
    public int[] calculateDistanceToFinalSnap(@NonNull RecyclerView.LayoutManager layoutManager,
            @NonNull View targetView) {
        int[] out = new int[2];
        if (layoutManager.canScrollHorizontally()) {
            out[0] = distanceToSnap(layoutManager, targetView, getHorizontalHelper(layoutManager));
        } else {
            out[0] = 0;
        }

        if (layoutManager.canScrollVertically()) {
            out[1] = distanceToSnap(layoutManager, targetView, getVerticalHelper(layoutManager));
        } else {
            out[1] = 0;
        }
        return out;
    }

    private int distanceToSnap(@NonNull RecyclerView.LayoutManager layoutManager,
            @NonNull View targetView, @NonNull OrientationHelper helper) {
        int targetPosition = layoutManager.getPosition(targetView);
        int itemCount = layoutManager.getItemCount();
        boolean isRtl = layoutManager.canScrollHorizontally()
                && layoutManager.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        // If target view is the last item in the list and scrolled all the way to the bottom/end,
        // snap the end (bottom/right) of the last item to the end padding.
        if (targetPosition == itemCount - 1) {
            int endDistance = isRtl
                    ? helper.getStartAfterPadding() - helper.getDecoratedStart(targetView)
                    : helper.getDecoratedEnd(targetView) - helper.getEndAfterPadding();
            if (endDistance <= 0) {
                return endDistance;
            }
        }

        return isRtl
                ? helper.getEndAfterPadding() - helper.getDecoratedEnd(targetView)
                : helper.getDecoratedStart(targetView) - helper.getStartAfterPadding();
    }

    @Override
    public View findSnapView(RecyclerView.LayoutManager layoutManager) {
        if (layoutManager.canScrollVertically()) {
            return findSnapViewForOrientation(layoutManager, getVerticalHelper(layoutManager));
        } else if (layoutManager.canScrollHorizontally()) {
            return findSnapViewForOrientation(layoutManager, getHorizontalHelper(layoutManager));
        }
        return super.findSnapView(layoutManager);
    }

    @Nullable
    private View findSnapViewForOrientation(RecyclerView.LayoutManager layoutManager,
            OrientationHelper helper) {
        int childCount = layoutManager.getChildCount();
        if (childCount == 0) {
            return null;
        }

        boolean isRtl = layoutManager.canScrollHorizontally()
                && layoutManager.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        int itemCount = layoutManager.getItemCount();
        View lastChild = layoutManager.getChildAt(childCount - 1);
        if (lastChild != null && layoutManager.getPosition(lastChild) == itemCount - 1) {
            if (isRtl) {
                int lastChildStart = helper.getDecoratedStart(lastChild);
                int startPadding = helper.getStartAfterPadding();
                // In RTL, the last item is on the left;
                // check if scrolled all the way to the end.
                if (lastChildStart >= startPadding) {
                    return lastChild;
                }
            } else {
                int lastChildEnd = helper.getDecoratedEnd(lastChild);
                int endPadding = helper.getEndAfterPadding();
                // Only snap to the last item if the user has
                // scrolled all the way to the bottom/end.
                if (lastChildEnd <= endPadding) {
                    return lastChild;
                }
            }
        }

        View candidateA = null;
        View candidateB = null;
        int distA = Integer.MAX_VALUE;
        int distB = Integer.MAX_VALUE;
        int start = isRtl ? helper.getEndAfterPadding() : helper.getStartAfterPadding();

        for (int i = 0; i < childCount; i++) {
            final View child = layoutManager.getChildAt(i);
            if (child == null) {
                continue;
            }
            int childStart = isRtl
                    ? helper.getDecoratedEnd(child)
                    : helper.getDecoratedStart(child);

            int distance = isRtl ? start - childStart : childStart - start;

            if (distance <= 0) {
                int absDist = Math.abs(distance);
                if (absDist < distA) {
                    distA = absDist;
                    candidateA = child;
                }
            } else {
                if (distance < distB) {
                    distB = distance;
                    candidateB = child;
                }
            }
        }

        if (candidateA == null) {
            return candidateB;
        }
        if (candidateB == null) {
            return candidateA;
        }

        int measurementA = helper.getDecoratedMeasurement(candidateA);
        int threshold = (int) (measurementA * mSnapThreshold);

        int normalizedScrollDirection = mScrollDirection;
        if (mRecyclerView != null && mRecyclerView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                && layoutManager.canScrollHorizontally()) {
            normalizedScrollDirection = -mScrollDirection;
        }

        if (normalizedScrollDirection > 0) {
            // Scrolling towards end (down/right/left-in-RTL)
            // Snap to the next item (candidateB) if we've scrolled past the threshold
            // of the current item (candidateA).
            if (distA > threshold) {
                return candidateB;
            } else {
                return candidateA;
            }
        } else if (normalizedScrollDirection < 0) {
            // Scrolling towards start (up/left/right-in-RTL)
            // Snap to the previous item (candidateA) if we've revealed enough of it
            // (greater than threshold) as we scroll back towards the start.
            int visibleA = measurementA - distA;
            if (visibleA > threshold) {
                return candidateA;
            } else {
                return candidateB;
            }
        } else {
            // Fallback to closest when direction is not available
            return distA < distB ? candidateA : candidateB;
        }
    }

    @NonNull
    private OrientationHelper getVerticalHelper(@NonNull RecyclerView.LayoutManager layoutManager) {
        if (mVerticalHelper == null || mVerticalHelper.getLayoutManager() != layoutManager) {
            mVerticalHelper = OrientationHelper.createVerticalHelper(layoutManager);
        }
        return mVerticalHelper;
    }

    @NonNull
    private OrientationHelper getHorizontalHelper(
            @NonNull RecyclerView.LayoutManager layoutManager) {
        if (mHorizontalHelper == null || mHorizontalHelper.getLayoutManager() != layoutManager) {
            mHorizontalHelper = OrientationHelper.createHorizontalHelper(layoutManager);
        }
        return mHorizontalHelper;
    }
}
