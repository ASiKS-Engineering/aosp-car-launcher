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

import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * A custom RecyclerView LayoutManager that flows items horizontally across rows,
 * wrapping to a new row whenever an item exceeds the available container width,
 * and centering items both horizontally and vertically within each row.
 */
public class FlowLayoutManager extends RecyclerView.LayoutManager {

    private int mVerticalOffset = 0;
    private int mTotalHeight = 0;

    @Override
    public RecyclerView.LayoutParams generateDefaultLayoutParams() {
        return new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    public boolean isAutoMeasureEnabled() {
        return true;
    }

    @Override
    public boolean canScrollVertically() {
        return true;
    }

    /**
     * TODO(b/535695189): Implement viewport windowing and view recycling.
     * Note: Currently iterates through all adapter items and adds views immediately.
     * This bypasses viewport view recycling, keeping all item views in memory at once.
     * While acceptable for small widget picker lists, large datasets could cause
     * performance degradation or memory pressure.
     */
    @Override
    public void onLayoutChildren(RecyclerView.Recycler recycler, RecyclerView.State state) {
        if (getItemCount() == 0) {
            detachAndScrapAttachedViews(recycler);
            mTotalHeight = 0;
            mVerticalOffset = 0;
            return;
        }

        if (state.isPreLayout()) {
            return;
        }

        if (state.didStructureChange()) {
            mVerticalOffset = 0;
        }

        detachAndScrapAttachedViews(recycler);

        int parentWidth = getWidth();
        int leftPadding = getPaddingLeft();
        int rightPadding = getPaddingRight();
        int topPadding = getPaddingTop();
        int availableWidth = parentWidth - leftPadding - rightPadding;

        int curTop = topPadding;
        int curRowWidth = 0;
        int maxRowHeight = 0;
        List<View> currentRowViews = new ArrayList<>();

        for (int i = 0; i < getItemCount(); i++) {
            View view = recycler.getViewForPosition(i);
            addView(view);
            measureChildWithMargins(view, 0, 0);

            int childWidth = getDecoratedMeasuredWidth(view);
            int childHeight = getDecoratedMeasuredHeight(view);
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (params instanceof RecyclerView.LayoutParams) {
                RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) params;
                childWidth += lp.leftMargin + lp.rightMargin;
                childHeight += lp.topMargin + lp.bottomMargin;
            }

            if (curRowWidth + childWidth > availableWidth && !currentRowViews.isEmpty()) {
                curTop = layoutRow(currentRowViews, curTop, availableWidth, leftPadding,
                        maxRowHeight);
                currentRowViews.clear();
                curRowWidth = 0;
                maxRowHeight = 0;
            }

            currentRowViews.add(view);
            curRowWidth += childWidth;
            maxRowHeight = Math.max(maxRowHeight, childHeight);
        }

        if (!currentRowViews.isEmpty()) {
            curTop = layoutRow(currentRowViews, curTop, availableWidth, leftPadding,
                    maxRowHeight);
        }

        mTotalHeight = curTop + getPaddingBottom();
        int maxScroll = Math.max(0, mTotalHeight - getHeight());
        int prevOffset = mVerticalOffset;
        mVerticalOffset = Math.max(0, Math.min(mVerticalOffset, maxScroll));
        if (mVerticalOffset != prevOffset) {
            offsetChildrenVertical(prevOffset - mVerticalOffset);
        }
    }

    /**
     * Lays out a single horizontal row of item views, centering them horizontally within
     * the available width and vertically within the row's maximum item height.
     */
    private int layoutRow(List<View> rowViews, int top, int availableWidth, int leftPadding,
            int maxRowHeight) {
        // Compute total width of all item views in this row (including layout margins)
        int totalRowWidth = 0;
        for (View view : rowViews) {
            int w = getDecoratedMeasuredWidth(view);
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (params instanceof RecyclerView.LayoutParams) {
                RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) params;
                w += lp.leftMargin + lp.rightMargin;
            }
            totalRowWidth += w;
        }

        // Calculate horizontal offset to center the entire row within the container width
        int sideMargin = Math.max(0, (availableWidth - totalRowWidth) / 2);
        boolean isRtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int curLeft =
                isRtl ? (getWidth() - getPaddingRight() - sideMargin) : (leftPadding + sideMargin);

        // Position and layout each child view in the row
        for (View view : rowViews) {
            int childWidth = getDecoratedMeasuredWidth(view);
            int childHeight = getDecoratedMeasuredHeight(view);
            ViewGroup.LayoutParams params = view.getLayoutParams();
            if (params instanceof RecyclerView.LayoutParams) {
                RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) params;
                childWidth += lp.leftMargin + lp.rightMargin;
                childHeight += lp.topMargin + lp.bottomMargin;
            }

            // Vertically center the view within the row's tallest item height
            int topOffset = (maxRowHeight - childHeight) / 2;

            int viewTop = top + topOffset - mVerticalOffset;
            int viewBottom = viewTop + childHeight;

            if (isRtl) {
                layoutDecoratedWithMargins(view, curLeft - childWidth, viewTop, curLeft,
                        viewBottom);
                curLeft -= childWidth;
            } else {
                layoutDecoratedWithMargins(view, curLeft, viewTop, curLeft + childWidth,
                        viewBottom);
                curLeft += childWidth;
            }
        }

        return top + maxRowHeight;
    }

    @Override
    public int scrollVerticallyBy(int dy, RecyclerView.Recycler recycler,
            RecyclerView.State state) {
        if (getItemCount() == 0 || dy == 0) {
            return 0;
        }

        int maxScroll = mTotalHeight - getHeight();
        if (maxScroll <= 0) {
            return 0;
        }

        int scrolled = dy;
        if (mVerticalOffset + dy < 0) {
            scrolled = -mVerticalOffset;
        } else if (mVerticalOffset + dy > maxScroll) {
            scrolled = maxScroll - mVerticalOffset;
        }

        mVerticalOffset += scrolled;
        offsetChildrenVertical(-scrolled);
        return scrolled;
    }
}
