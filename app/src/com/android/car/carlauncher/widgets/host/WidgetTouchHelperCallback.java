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

import android.graphics.Canvas;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * ItemTouchHelper Callback for handling drag and drop reordering of widgets.
 */
public class WidgetTouchHelperCallback extends ItemTouchHelper.Callback {
    private static final String TAG = "WidgetTouchHelperCb";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    /** Listener for drag and drop events. */
    public interface WidgetDragListener {
        /** Called when a drag gesture is completed. */
        void onDragDropped(boolean moved);
    }

    private final WidgetHostAdapter mAdapter;
    private final WidgetDragListener mDragListener;
    private final float mMoveThreshold;
    private final int mMinDragScrollVelocity;
    private final int mMaxDragScrollVelocity;

    private int mStartPosition = RecyclerView.NO_POSITION;
    private int mCurrentPosition = RecyclerView.NO_POSITION;
    private int mPrevX = Integer.MIN_VALUE;
    private int mPrevY = Integer.MIN_VALUE;
    private int mPrevSelectedTop = Integer.MIN_VALUE;
    private int mPrevSelectedLeft = Integer.MIN_VALUE;
    private boolean mJustSwapped = false;

    public WidgetTouchHelperCallback(WidgetHostAdapter adapter, WidgetDragListener dragListener,
            float moveThreshold, int minDragScrollVelocity, int maxDragScrollVelocity) {
        mAdapter = adapter;
        mDragListener = dragListener;
        mMoveThreshold = moveThreshold;
        mMinDragScrollVelocity = minDragScrollVelocity;
        mMaxDragScrollVelocity = maxDragScrollVelocity;
    }

    @Override
    public boolean isLongPressDragEnabled() {
        return false; // We trigger drag manually on long press
    }

    @Override
    public boolean isItemViewSwipeEnabled() {
        return false;
    }

    @Override
    public float getMoveThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
        return mMoveThreshold;
    }

    @Override
    public RecyclerView.ViewHolder chooseDropTarget(
            @NonNull RecyclerView.ViewHolder selected,
            @NonNull List<RecyclerView.ViewHolder> dropTargets,
            int curX, int curY) {
        int selectedPos = selected.getBindingAdapterPosition();
        if (selectedPos == RecyclerView.NO_POSITION) {
            return super.chooseDropTarget(selected, dropTargets, curX, curY);
        }

        Object parent = selected.itemView.getParent();
        if (!(parent instanceof RecyclerView)) {
            return super.chooseDropTarget(selected, dropTargets, curX, curY);
        }
        RecyclerView recyclerView = (RecyclerView) parent;
        if (recyclerView.hasPendingAdapterUpdates()) {
            if (DEBUG) {
                Log.d(TAG, "chooseDropTarget: pending adapter updates, returning null");
            }
            return null;
        }

        // Calculate absolute touch movement since last frame.
        int dx = (mPrevX != Integer.MIN_VALUE) ? (curX - mPrevX) : 0;
        int dy = (mPrevY != Integer.MIN_VALUE) ? (curY - mPrevY) : 0;
        mPrevX = curX;
        mPrevY = curY;

        int selectedTop = selected.itemView.getTop();
        int selectedLeft = selected.itemView.getLeft();

        int dSelectedTop = 0;
        int dSelectedLeft = 0;

        // If a swap just occurred in the previous frame, the selected item's layout position
        // will jump instantly. We skip relative calculation for this frame and reset the baseline
        // to prevent this layout jump from being interpreted as a large user drag.
        if (mJustSwapped) {
            mJustSwapped = false;
            mPrevSelectedTop = selectedTop;
            mPrevSelectedLeft = selectedLeft;
        } else {
            // Calculate how much the selected item's layout shifted (e.g. due to auto-scroll).
            if (mPrevSelectedTop != Integer.MIN_VALUE) {
                dSelectedTop = selectedTop - mPrevSelectedTop;
            }
            if (mPrevSelectedLeft != Integer.MIN_VALUE) {
                dSelectedLeft = selectedLeft - mPrevSelectedLeft;
            }
            mPrevSelectedTop = selectedTop;
            mPrevSelectedLeft = selectedLeft;
        }

        // Relative drag delta = absolute touch movement - layout shift of the dragged item.
        // If the finger is still (dy=0) but list scrolled up (dSelectedTop is negative),
        // relDy becomes positive, detecting the relative downward movement of the finger
        // over the list.
        int relDx = dx - dSelectedLeft;
        int relDy = dy - dSelectedTop;

        RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
        boolean isHorizontal = true;
        if (lm instanceof LinearLayoutManager) {
            isHorizontal = ((LinearLayoutManager) lm).getOrientation()
                    == LinearLayoutManager.HORIZONTAL;
        }

        boolean isRtl = isHorizontal
                && recyclerView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        boolean isForward;
        boolean isBackward;
        if (isHorizontal) {
            if (isRtl) {
                isForward = relDx < 0;
                isBackward = relDx > 0;
            } else {
                isForward = relDx > 0;
                isBackward = relDx < 0;
            }
        } else {
            isForward = relDy > 0;
            isBackward = relDy < 0;
        }

        if (!isForward && !isBackward) {
            return null;
        }

        List<RecyclerView.ViewHolder> filteredTargets = new ArrayList<>();
        for (RecyclerView.ViewHolder target : dropTargets) {
            if (target.getItemViewType() != WidgetHostAdapter.TYPE_WIDGET
                    && target.getItemViewType() != WidgetHostAdapter.TYPE_HOME_CARD) {
                continue;
            }
            int targetPos = target.getBindingAdapterPosition();
            if (targetPos == RecyclerView.NO_POSITION) {
                continue;
            }
            if (isForward && targetPos < selectedPos) {
                // skip
            } else if (isBackward && targetPos > selectedPos) {
                // skip
            } else {
                filteredTargets.add(target);
            }
        }

        RecyclerView.ViewHolder bestMatch = null;
        int maxOverlap = 0;

        int draggedLeft = curX;
        int draggedRight = curX + selected.itemView.getWidth();
        int draggedTop = curY;
        int draggedBottom = curY + selected.itemView.getHeight();

        for (RecyclerView.ViewHolder target : filteredTargets) {
            View targetView = target.itemView;
            int targetLeft = targetView.getLeft();
            int targetRight = targetView.getRight();
            int targetTop = targetView.getTop();
            int targetBottom = targetView.getBottom();

            // Calculate overlap area
            int overlapX = Math.max(0,
                    Math.min(draggedRight, targetRight) - Math.max(draggedLeft, targetLeft));
            int overlapY = Math.max(0,
                    Math.min(draggedBottom, targetBottom) - Math.max(draggedTop, targetTop));
            int overlapArea = overlapX * overlapY;

            int targetArea = targetView.getWidth() * targetView.getHeight();
            if (targetArea > 0
                    && overlapArea >= targetArea * mMoveThreshold
                    && overlapArea > maxOverlap) {
                maxOverlap = overlapArea;
                bestMatch = target;
            }
        }
        RecyclerView.ViewHolder chosen = bestMatch;
        if (DEBUG && chosen != null) {
            Log.d(TAG, "chooseDropTarget: selectedPos=" + selectedPos
                    + ", chosenPos=" + chosen.getBindingAdapterPosition()
                    + ", relDy=" + relDy);
        }
        return chosen;
    }

    @Override
    public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
            int actionState, boolean isCurrentlyActive) {
        if (actionState != ItemTouchHelper.ACTION_STATE_DRAG) {
            super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            return;
        }
        RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
        if (!(lm instanceof LinearLayoutManager llm)) {
            super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            return;
        }
        // Constrain translation to the scroll orientation
        if (llm.getOrientation() == LinearLayoutManager.HORIZONTAL) {
            dY = 0f;
        } else {
            dX = 0f;
        }
        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
    }

    @Override
    public int getMovementFlags(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder) {
        if (viewHolder.getItemViewType() == WidgetHostAdapter.TYPE_WIDGET
                || viewHolder.getItemViewType() == WidgetHostAdapter.TYPE_HOME_CARD) {
            int dragFlags = ItemTouchHelper.UP | ItemTouchHelper.DOWN
                    | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT;
            return makeMovementFlags(dragFlags, 0);
        }

        return makeMovementFlags(0, 0);
    }

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder,
            @NonNull RecyclerView.ViewHolder target) {
        if (target.getItemViewType() != WidgetHostAdapter.TYPE_WIDGET
                && target.getItemViewType() != WidgetHostAdapter.TYPE_HOME_CARD) {
            return false;
        }

        int from = viewHolder.getBindingAdapterPosition();
        int to = target.getBindingAdapterPosition();

        if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
            return false;
        }

        if (DEBUG) {
            Log.d(TAG, "onMove: from=" + from + ", to=" + to);
        }

        mAdapter.onItemMoved(from, to);
        mCurrentPosition = to;
        mJustSwapped = true;
        return true;
    }

    @Override
    public int interpolateOutOfBoundsScroll(@NonNull RecyclerView recyclerView,
            int viewSize, int viewSizeOutOfBounds,
            int totalSize, long msSinceStartScroll) {
        int direction = (int) Math.signum(viewSizeOutOfBounds);
        if (direction == 0) {
            return 0;
        }

        // Scale velocity exponentially with out-of-bounds distance
        float outOfBoundsRatio = Math.min(1.0f, (float) Math.abs(viewSizeOutOfBounds) / viewSize);
        int velocityRange = mMaxDragScrollVelocity - mMinDragScrollVelocity;
        int velocity = mMinDragScrollVelocity
                + (int) (velocityRange * outOfBoundsRatio * outOfBoundsRatio);

        // Apply time-based ramp-up (reaches full speed after 350ms)
        // to prevent sudden velocity jumps.
        float timeRamp = Math.min(1.0f, msSinceStartScroll / 350f);
        int finalScroll = Math.max(1, (int) (velocity * timeRamp)) * direction;
        return finalScroll;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        // Swipe to dismiss is not supported
    }

    @Override
    public void onSelectedChanged(@Nullable RecyclerView.ViewHolder viewHolder, int actionState) {
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            // Activate overlay when drag starts
            int position = viewHolder.getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                mAdapter.activateOverlay(position);
                mStartPosition = position;
                mCurrentPosition = mStartPosition;
                mPrevX = Integer.MIN_VALUE;
                mPrevY = Integer.MIN_VALUE;
                mPrevSelectedTop = Integer.MIN_VALUE;
                mPrevSelectedLeft = Integer.MIN_VALUE;
                mJustSwapped = false;
                if (DEBUG) {
                    Log.d(TAG, "drag start: position=" + position);
                }
            }
        }
        super.onSelectedChanged(viewHolder, actionState);
    }

    @Override
    public void clearView(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder) {
        super.clearView(recyclerView, viewHolder);
        // Drag finished, persist order if moved
        boolean moved = mCurrentPosition != mStartPosition
                && mCurrentPosition != RecyclerView.NO_POSITION;

        if (DEBUG) {
            Log.d(TAG, "clearView: start=" + mStartPosition
                    + ", current=" + mCurrentPosition + ", moved=" + moved);
        }

        recyclerView.post(() -> mDragListener.onDragDropped(moved));
        mStartPosition = RecyclerView.NO_POSITION;
        mCurrentPosition = RecyclerView.NO_POSITION;
        mPrevX = Integer.MIN_VALUE;
        mPrevY = Integer.MIN_VALUE;
        mPrevSelectedTop = Integer.MIN_VALUE;
        mPrevSelectedLeft = Integer.MIN_VALUE;
        mJustSwapped = false;
    }
}
