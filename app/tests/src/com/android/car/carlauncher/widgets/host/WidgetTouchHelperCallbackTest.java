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

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import android.graphics.Canvas;
import android.view.View;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetTouchHelperCallbackTest {
    private static final int MIN_DRAG_SCROLL_VELOCITY = 2;
    private static final int MAX_DRAG_SCROLL_VELOCITY = 12;

    private WidgetHostAdapter mMockAdapter;
    private WidgetTouchHelperCallback.WidgetDragListener mMockDragListener;
    private WidgetTouchHelperCallback mCallback;
    private float mMoveThreshold = 0.15f;

    @Before
    public void setUp() {
        mMockAdapter = mock(WidgetHostAdapter.class);
        mMockDragListener = mock(WidgetTouchHelperCallback.WidgetDragListener.class);
        mCallback = new WidgetTouchHelperCallback(mMockAdapter, mMockDragListener,
                mMoveThreshold, MIN_DRAG_SCROLL_VELOCITY, MAX_DRAG_SCROLL_VELOCITY);
    }

    private TestViewHolder createViewHolder(int viewType, int position) {
        View mockView = mock(View.class);
        doReturn(0).when(mockView).getLeft();
        doReturn(100).when(mockView).getWidth();
        doReturn(100).when(mockView).getRight();
        doReturn(0).when(mockView).getTop();
        doReturn(100).when(mockView).getHeight();
        doReturn(100).when(mockView).getBottom();
        TestViewHolder holder = spy(new TestViewHolder(mockView));
        doReturn(viewType).when(holder).getItemViewType();
        doReturn(position).when(holder).getBindingAdapterPosition();
        return holder;
    }

    @Test
    public void testIsLongPressDragEnabled_returnsFalse() {
        assertThat(mCallback.isLongPressDragEnabled()).isFalse();
    }

    @Test
    public void testIsItemViewSwipeEnabled_returnsFalse() {
        assertThat(mCallback.isItemViewSwipeEnabled()).isFalse();
    }

    @Test
    public void testGetMoveThreshold_returnsValueFromConstructor() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        assertThat(mCallback.getMoveThreshold(viewHolder)).isEqualTo(mMoveThreshold);
    }

    @Test
    public void testGetMovementFlags_widgetType_returnsDragFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN
                        | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testGetMovementFlags_homeCardType_returnsDragFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_HOME_CARD, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN
                        | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testGetMovementFlags_otherType_returnsZeroFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_ADD_WIDGET_BUTTON, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(0, 0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testOnMove_validTarget_callsAdapterOnItemMovedAndReturnsTrue() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isTrue();
        verify(mMockAdapter).onItemMoved(1, 2);
    }

    @Test
    public void testOnMove_invalidTarget_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_ADD_WIDGET_BUTTON, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnMove_sourceNoPosition_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnMove_targetNoPosition_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnSelectedChanged_dragState_callsActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 3);

        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        verify(mMockAdapter).activateOverlay(3);
    }

    @Test
    public void testOnSelectedChanged_nonDragState_doesNotCallActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 3);
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_IDLE);
        verify(mMockAdapter, never()).activateOverlay(anyInt());
    }

    @Test
    public void testOnSelectedChanged_dragState_noPosition_doesNotCallActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);

        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        verify(mMockAdapter, never()).activateOverlay(anyInt());
    }

    @Test
    public void testClearView_moved_callsDragListenerWithTrue() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(0);
            runnable.run();
            return true;
        }).when(recyclerView).post(any(Runnable.class));
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);

        // Simulate drag start at 1
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        // Simulate move to 2
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);
        mCallback.onMove(recyclerView, viewHolder, target);

        // Clear view (drag finished)
        mCallback.clearView(recyclerView, viewHolder);

        verify(mMockDragListener).onDragDropped(true);
    }

    @Test
    public void testClearView_notMoved_callsDragListenerWithFalse() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(0);
            runnable.run();
            return true;
        }).when(recyclerView).post(any(Runnable.class));
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);

        // Simulate drag start at 1
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        // Clear view without moving
        mCallback.clearView(recyclerView, viewHolder);

        verify(mMockDragListener).onDragDropped(false);
    }

    @Test
    public void testChooseDropTarget_horizontal_dragRight_crossesTargetCenter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected view holder: position 0, width 100, left 0, right 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target view holder: position 1, width 200, left 150, right 350.
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(350).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Drag selected.
        // First call to set mPrevX. curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Move right a little (no overlap). curX = 40.
        // Selected [40, 140], Target [150, 350]. Overlap = 0.
        // dx = 40 > 3 (forward)
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 40, 0);
        assertThat(chosen).isNull();

        // Move right more (overlap exists). curX = 160.
        // Selected [160, 260], Target [150, 350]. Overlap = 100.
        chosen = mCallback.chooseDropTarget(selected, targets, 160, 0);
        assertThat(chosen).isEqualTo(target);
    }

    @Test
    public void testChooseDropTarget_horizontal_dragLeft_crossesTargetCenter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected view holder: position 1, width 100, left 200, right 300.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(200).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(300).when(selectedView).getRight();

        // Target view holder: position 0, width 200, left 50, right 250.
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View targetView = target.itemView;
        doReturn(50).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(250).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Drag selected.
        // First call to set mPrevX. curX = 200.
        mCallback.chooseDropTarget(selected, targets, 200, 0);

        // Move left. curX = 110. Overlap exists.
        // dx = 110 - 200 = -90 < -3 (backward)
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 110, 0);
        assertThat(chosen).isEqualTo(target);
    }

    @Test
    public void testChooseDropTarget_vertical_dragDown_crossesTargetCenter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.VERTICAL).when(layoutManager).getOrientation();

        // Selected view holder: position 0, height 100, top 0, bottom 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getTop();
        doReturn(100).when(selectedView).getHeight();
        doReturn(100).when(selectedView).getBottom();

        // Target view holder: position 1, height 200, top 150, bottom 350.
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getTop();
        doReturn(200).when(targetView).getHeight();
        doReturn(350).when(targetView).getBottom();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Drag selected.
        // First call to set mPrevY. curY = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Move down a little (no overlap). curY = 40.
        // Selected [40, 140], Target [150, 350]. Overlap = 0.
        // dy = 40 > 3 (forward)
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 0, 40);
        assertThat(chosen).isNull();

        // Move down more (overlap exists). curY = 160.
        // Selected [160, 260], Target [150, 350]. Overlap = 110.
        chosen = mCallback.chooseDropTarget(selected, targets, 0, 160);
        assertThat(chosen).isEqualTo(target);
    }

    @Test
    public void testChooseDropTarget_prefersMoreOverlap() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected: position 0, width 100, left 0, right 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target 1: position 1, width 100, left 120 -> right 220.
        TestViewHolder target1 = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView1 = target1.itemView;
        doReturn(120).when(targetView1).getLeft();
        doReturn(100).when(targetView1).getWidth();
        doReturn(220).when(targetView1).getRight();

        // Target 2: position 2, width 100, left 240 -> right 340.
        TestViewHolder target2 = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);
        View targetView2 = target2.itemView;
        doReturn(240).when(targetView2).getLeft();
        doReturn(100).when(targetView2).getWidth();
        doReturn(340).when(targetView2).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target1, target2);

        // Drag selected.
        // First call to set mPrevX. curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Move right. curX = 250. curX + width = 350.
        // Target 1: [120, 220], Overlap = 0.
        // Target 2: [240, 340], Overlap = 90.
        // Target 2 has more overlap.
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 250, 0);
        assertThat(chosen).isEqualTo(target2);
    }

    @Test
    public void testInterpolateOutOfBoundsScroll_scalesWithDistance() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        int viewSize = 1000;
        int totalSize = 5000;
        long msSinceStartScroll = 1000; // Full ramp-up

        // 10% out of bounds -> velocity range 10 * 0.01 = 0.1 -> velocity = 2
        int scroll1 = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, 100, totalSize, msSinceStartScroll);

        // 50% out of bounds -> velocity range 10 * 0.25 = 2.5 -> velocity = 4
        int scroll2 = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, 500, totalSize, msSinceStartScroll);

        assertThat(scroll1).isEqualTo(2);
        assertThat(scroll2).isEqualTo(4);
    }

    @Test
    public void testInterpolateOutOfBoundsScroll_rampsUpWithTime() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        int viewSize = 1000;
        int viewSizeOutOfBounds = 500;
        int totalSize = 5000;

        // 100ms since start (early ramp: 100/350 = ~0.28) -> velocity 4 * 0.28 = 1
        int scroll1 = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, viewSizeOutOfBounds, totalSize, 100);

        // 350ms since start (full ramp: 1.0) -> velocity 4 * 1.0 = 4
        int scroll2 = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, viewSizeOutOfBounds, totalSize, 350);

        assertThat(scroll1).isEqualTo(1);
        assertThat(scroll2).isEqualTo(4);
    }

    @Test
    public void testInterpolateOutOfBoundsScroll_respectsDirection() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        int viewSize = 1000;
        int totalSize = 5000;
        long msSinceStartScroll = 1000;

        int scrollForward = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, 100, totalSize, msSinceStartScroll);

        int scrollBackward = mCallback.interpolateOutOfBoundsScroll(
                recyclerView, viewSize, -100, totalSize, msSinceStartScroll);

        assertThat(scrollForward).isEqualTo(2);
        assertThat(scrollBackward).isEqualTo(-2);
    }

    @Test
    public void testChooseDropTarget_stationaryFinger_listScrollsForward() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected: position 0, width 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target: position 1, width 200, left 150.
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(350).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Baseline call: curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Simulate list scroll left (views move left).
        // Selected moves from 0 to -160.
        doReturn(-160).when(selectedView).getLeft();
        // Target moves from 150 to -10.
        doReturn(-10).when(targetView).getLeft();
        doReturn(190).when(targetView).getRight();

        // Call again with same curX = 0 (finger stationary on screen).
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 0, 0);

        assertThat(chosen).isEqualTo(target);
    }

    @Test
    public void testChooseDropTarget_justSwapped_ignoresLayoutShift() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected: position 0, width 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target: position 1, width 200, left 150.
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(350).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Baseline call: curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Simulate swap occurred.
        mCallback.onMove(recyclerView, selected, target);

        // After swap, selected item's layout position jumps.
        doReturn(150).when(selectedView).getLeft();
        doReturn(350).when(selectedView).getRight();

        // Call chooseDropTarget. Layout jump should be ignored.
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 0, 0);

        assertThat(chosen).isNull();
    }

    @Test
    public void testChooseDropTarget_overlapLessThanThreshold_returnsNull() {
        // Arrange
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected: width 100, height 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target: width 200, height 100 (area 20000).
        // Threshold = 15% (3000 overlap required).
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(350).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Baseline call: curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Act: Drag to curX = 70.
        // Selected [70, 170]. Target [150, 350].
        // Overlap: [150, 170] -> width 20. Height 100. Overlap area = 2000.
        // 2000 < 3000 (15% of 20000).
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 70, 0);

        // Assert
        assertThat(chosen).isNull();
    }

    @Test
    public void testChooseDropTarget_overlapGreaterThanOrEqualToThreshold_returnsTarget() {
        // Arrange
        RecyclerView recyclerView = mock(RecyclerView.class);
        LinearLayoutManager layoutManager = mock(LinearLayoutManager.class);
        doReturn(layoutManager).when(recyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(layoutManager).getOrientation();

        // Selected: width 100, height 100.
        TestViewHolder selected = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View selectedView = selected.itemView;
        doReturn(recyclerView).when(selectedView).getParent();
        doReturn(0).when(selectedView).getLeft();
        doReturn(100).when(selectedView).getWidth();
        doReturn(100).when(selectedView).getRight();

        // Target: width 200, height 100 (area 20000).
        // Threshold = 15% (3000 overlap required).
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        View targetView = target.itemView;
        doReturn(150).when(targetView).getLeft();
        doReturn(200).when(targetView).getWidth();
        doReturn(350).when(targetView).getRight();

        List<RecyclerView.ViewHolder> targets = List.of(target);

        // Baseline call: curX = 0.
        mCallback.chooseDropTarget(selected, targets, 0, 0);

        // Act: Drag to curX = 90.
        // Selected [90, 190]. Target [150, 350].
        // Overlap: [150, 190] -> width 40. Height 100. Overlap area = 4000.
        // 4000 >= 3000.
        RecyclerView.ViewHolder chosen = mCallback.chooseDropTarget(selected, targets, 90, 0);

        // Assert
        assertThat(chosen).isEqualTo(target);
    }

    @Test
    public void testOnChildDraw_vertical_constrainsHorizontal() {
        // Arrange
        Canvas mockCanvas = mock(Canvas.class);
        RecyclerView mockRecyclerView = mock(RecyclerView.class);
        LinearLayoutManager mockLayoutManager = mock(LinearLayoutManager.class);
        doReturn(mockLayoutManager).when(mockRecyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.VERTICAL).when(mockLayoutManager).getOrientation();

        TestViewHolder holder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View mockView = holder.itemView;

        // Act: call onChildDraw with dX = 50, dY = 100
        mCallback.onChildDraw(mockCanvas, mockRecyclerView, holder, 50f, 100f,
                ItemTouchHelper.ACTION_STATE_DRAG, true);

        // Assert: dX should be constrained to 0, dY should be 100
        verify(mockView).setTranslationX(0f);
        verify(mockView).setTranslationY(100f);
    }

    @Test
    public void testOnChildDraw_horizontal_constrainsVertical() {
        // Arrange
        Canvas mockCanvas = mock(Canvas.class);
        RecyclerView mockRecyclerView = mock(RecyclerView.class);
        LinearLayoutManager mockLayoutManager = mock(LinearLayoutManager.class);
        doReturn(mockLayoutManager).when(mockRecyclerView).getLayoutManager();
        doReturn(LinearLayoutManager.HORIZONTAL).when(mockLayoutManager).getOrientation();

        TestViewHolder holder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        View mockView = holder.itemView;

        // Act: call onChildDraw with dX = 50, dY = 100
        mCallback.onChildDraw(mockCanvas, mockRecyclerView, holder, 50f, 100f,
                ItemTouchHelper.ACTION_STATE_DRAG, true);

        // Assert: dX should be 50, dY should be constrained to 0
        verify(mockView).setTranslationX(50f);
        verify(mockView).setTranslationY(0f);
    }

    private static class TestViewHolder extends RecyclerView.ViewHolder {
        TestViewHolder(View itemView) {
            super(itemView);
        }
    }
}
