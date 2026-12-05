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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;

import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@link WidgetSnapHelper}.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetSnapHelperTest {

    private WidgetSnapHelper mSnapHelper;
    private RecyclerView.LayoutManager mLayoutManager;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        mSnapHelper = new WidgetSnapHelper(context);
        mLayoutManager = mock(RecyclerView.LayoutManager.class);
    }

    private View createMockChildView() {
        View view = mock(View.class);
        RecyclerView.LayoutParams lp = mock(RecyclerView.LayoutParams.class);
        when(view.getLayoutParams()).thenReturn(lp);
        return view;
    }

    @Test
    public void testFindSnapView_emptyLayoutManager_returnsNull() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.getChildCount()).thenReturn(0);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNull(snapView);
    }

    @Test
    public void testFindSnapView_vertical_snapsToClosestToTop() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 decorated top = 10, child2 decorated top = 300
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(10);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(250);
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(300);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(550);
        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNotNull(snapView);
        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_horizontal_snapsToClosestToStart() {
        when(mLayoutManager.canScrollVertically()).thenReturn(false);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(true);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 decorated left = 15, child2 decorated left = 350
        when(mLayoutManager.getDecoratedLeft(child1)).thenReturn(15);
        when(mLayoutManager.getDecoratedRight(child1)).thenReturn(300);
        when(mLayoutManager.getDecoratedLeft(child2)).thenReturn(350);
        when(mLayoutManager.getDecoratedRight(child2)).thenReturn(600);
        when(mLayoutManager.getPaddingLeft()).thenReturn(0);
        when(mLayoutManager.getWidth()).thenReturn(1200);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNotNull(snapView);
        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_vertical_scrolledToBottom_snapsToLastChild() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(2);

        View child1 = createMockChildView();
        View lastChild = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(lastChild);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(lastChild)).thenReturn(1);

        when(mLayoutManager.getHeight()).thenReturn(800);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);
        // lastChild end = 750 <= 800 (scrolled all the way to bottom)
        when(mLayoutManager.getDecoratedBottom(lastChild)).thenReturn(750);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(lastChild, snapView);
    }

    @Test
    public void testCalculateDistanceToFinalSnap_vertical_returnsTopSnapDistance() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View targetView = createMockChildView();
        when(mLayoutManager.getPosition(targetView)).thenReturn(1);
        when(mLayoutManager.getDecoratedTop(targetView)).thenReturn(150);
        when(mLayoutManager.getPaddingTop()).thenReturn(50);

        int[] distance = mSnapHelper.calculateDistanceToFinalSnap(mLayoutManager, targetView);

        assertEquals(0, distance[0]);
        assertEquals(100, distance[1]); // 150 - 50 = 100
    }

    @Test
    public void testCalculateDistanceToFinalSnap_horizontal_returnsStartSnapDistance() {
        when(mLayoutManager.canScrollVertically()).thenReturn(false);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(true);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View targetView = createMockChildView();
        when(mLayoutManager.getPosition(targetView)).thenReturn(1);
        when(mLayoutManager.getDecoratedLeft(targetView)).thenReturn(200);
        when(mLayoutManager.getPaddingLeft()).thenReturn(40);

        int[] distance = mSnapHelper.calculateDistanceToFinalSnap(mLayoutManager, targetView);

        assertEquals(160, distance[0]); // 200 - 40 = 160
        assertEquals(0, distance[1]);
    }

    @Test
    public void testFindSnapView_vertical_scrollForward_pastThreshold_snapsToNext() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        Context context = ApplicationProvider.getApplicationContext();
        when(recyclerView.getContext()).thenReturn(context);
        when(recyclerView.getLayoutManager()).thenReturn(null);
        mSnapHelper.attachToRecyclerView(recyclerView);

        ArgumentCaptor<RecyclerView.OnScrollListener> captor =
                ArgumentCaptor.forClass(RecyclerView.OnScrollListener.class);
        verify(recyclerView, times(2)).addOnScrollListener(captor.capture());
        RecyclerView.OnScrollListener listener = captor.getAllValues().get(1);

        when(recyclerView.getLayoutManager()).thenReturn(mLayoutManager);
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();
        when(mLayoutManager.getDecoratedMeasuredHeight(child1)).thenReturn(200);
        when(mLayoutManager.getDecoratedMeasuredHeight(child2)).thenReturn(200);
        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 (candidateA) height = 200, top = -60, bottom = 140
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(-60);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(140);
        // child2 (candidateB) height = 200, top = 140, bottom = 340
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(140);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(340);

        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);

        // Trigger scroll forward (dy = 10 > 0)
        listener.onScrolled(recyclerView, 0, 10);

        // Threshold = 200 * 0.2 = 40.
        // distA = abs(-60) = 60.
        // distA (60) > threshold (40) -> should snap to child2
        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(child2, snapView);
    }

    @Test
    public void testFindSnapView_vertical_scrollForward_beforeThreshold_snapsToCurrent() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        Context context = ApplicationProvider.getApplicationContext();
        when(recyclerView.getContext()).thenReturn(context);
        when(recyclerView.getLayoutManager()).thenReturn(null);
        mSnapHelper.attachToRecyclerView(recyclerView);

        ArgumentCaptor<RecyclerView.OnScrollListener> captor =
                ArgumentCaptor.forClass(RecyclerView.OnScrollListener.class);
        verify(recyclerView, times(2)).addOnScrollListener(captor.capture());
        RecyclerView.OnScrollListener listener = captor.getAllValues().get(1);

        when(recyclerView.getLayoutManager()).thenReturn(mLayoutManager);
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();
        when(mLayoutManager.getDecoratedMeasuredHeight(child1)).thenReturn(200);
        when(mLayoutManager.getDecoratedMeasuredHeight(child2)).thenReturn(200);
        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 (candidateA) height = 200, top = -30, bottom = 170
        // distA = 30
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(-30);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(170);
        // child2 (candidateB) height = 200, top = 170, bottom = 370
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(170);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(370);

        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);

        // Trigger scroll forward (dy = 10 > 0)
        listener.onScrolled(recyclerView, 0, 10);

        // Threshold = 200 * 0.2 = 40.
        // distA = abs(-30) = 30.
        // distA (30) < threshold (40) -> should snap to child1
        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_vertical_scrollBackward_pastThreshold_snapsToPrevious() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        Context context = ApplicationProvider.getApplicationContext();
        when(recyclerView.getContext()).thenReturn(context);
        when(recyclerView.getLayoutManager()).thenReturn(null);
        mSnapHelper.attachToRecyclerView(recyclerView);

        ArgumentCaptor<RecyclerView.OnScrollListener> captor =
                ArgumentCaptor.forClass(RecyclerView.OnScrollListener.class);
        verify(recyclerView, times(2)).addOnScrollListener(captor.capture());
        RecyclerView.OnScrollListener listener = captor.getAllValues().get(1);

        when(recyclerView.getLayoutManager()).thenReturn(mLayoutManager);
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();
        when(mLayoutManager.getDecoratedMeasuredHeight(child1)).thenReturn(200);
        when(mLayoutManager.getDecoratedMeasuredHeight(child2)).thenReturn(200);
        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 (candidateA) height = 200, top = -150, bottom = 50
        // distA = 150, visibleA = 50
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(-150);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(50);
        // child2 (candidateB) height = 200, top = 50, bottom = 250
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(50);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(250);

        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);

        // Trigger scroll backward (dy = -10 < 0)
        listener.onScrolled(recyclerView, 0, -10);

        // Threshold = 200 * 0.2 = 40.
        // visibleA = 200 - 150 = 50.
        // visibleA (50) > threshold (40) -> should snap to child1
        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_vertical_scrollBackward_beforeThreshold_snapsToCurrent() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        Context context = ApplicationProvider.getApplicationContext();
        when(recyclerView.getContext()).thenReturn(context);
        when(recyclerView.getLayoutManager()).thenReturn(null);
        mSnapHelper.attachToRecyclerView(recyclerView);

        ArgumentCaptor<RecyclerView.OnScrollListener> captor =
                ArgumentCaptor.forClass(RecyclerView.OnScrollListener.class);
        verify(recyclerView, times(2)).addOnScrollListener(captor.capture());
        RecyclerView.OnScrollListener listener = captor.getAllValues().get(1);

        when(recyclerView.getLayoutManager()).thenReturn(mLayoutManager);
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();
        when(mLayoutManager.getDecoratedMeasuredHeight(child1)).thenReturn(200);
        when(mLayoutManager.getDecoratedMeasuredHeight(child2)).thenReturn(200);
        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 (candidateA) height = 200, top = -170, bottom = 30
        // distA = 170, visibleA = 30
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(-170);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(30);
        // child2 (candidateB) height = 200, top = 30, bottom = 230
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(30);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(230);

        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);

        // Trigger scroll backward (dy = -10 < 0)
        listener.onScrolled(recyclerView, 0, -10);

        // Threshold = 200 * 0.2 = 40.
        // visibleA = 200 - 170 = 30.
        // visibleA (30) < threshold (40) -> should snap to child2
        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(child2, snapView);
    }

    @Test
    public void testOnFling_multipliesVelocities() {
        // Arrange
        Context realContext = ApplicationProvider.getApplicationContext();
        Context spyContext = spy(realContext);
        Resources spyResources = spy(realContext.getResources());
        when(spyContext.getResources()).thenReturn(spyResources);
        doReturn(2.5f).when(spyResources).getFloat(R.dimen.config_fling_momentum_multiplier);
        doReturn(0.2f).when(spyResources).getFloat(R.dimen.config_widget_snap_threshold);
        doReturn(1.0f).when(spyResources).getFloat(R.dimen.config_fling_scroll_speed_factor);

        WidgetSnapHelper snapHelper = new WidgetSnapHelper(spyContext);
        WidgetSnapHelper spySnapHelper = spy(snapHelper);

        RecyclerView recyclerView = mock(RecyclerView.class);
        when(recyclerView.getContext()).thenReturn(spyContext);
        TestLayoutManager layoutManager = mock(TestLayoutManager.class);
        RecyclerView.Adapter adapter = mock(RecyclerView.Adapter.class);

        when(recyclerView.getLayoutManager()).thenReturn(layoutManager);
        when(recyclerView.getAdapter()).thenReturn(adapter);
        when(recyclerView.getMinFlingVelocity()).thenReturn(50);

        spySnapHelper.attachToRecyclerView(recyclerView);

        // Stub findTargetSnapPosition on spy to prevent real logic call
        doReturn(1).when(spySnapHelper).findTargetSnapPosition(any(), anyInt(), anyInt());

        // Act: call onFling with velocities that will exceed minFlingVelocity after multiplication
        // minFlingVelocity is 50.
        // Input: velocityY = 30. 30 * 2.5 = 75 > 50.
        spySnapHelper.onFling(0, 30);

        // Assert: Verify findTargetSnapPosition was called with multiplied velocityY (75)
        verify(spySnapHelper).findTargetSnapPosition(eq(layoutManager), eq(0), eq(75));
    }

    @Test
    public void testCreateScroller_speedPerPixel_usesFactor() throws Exception {
        // Arrange
        Context realContext = ApplicationProvider.getApplicationContext();
        Context spyContext = spy(realContext);
        Resources spyResources = spy(realContext.getResources());
        when(spyContext.getResources()).thenReturn(spyResources);
        doReturn(1.0f).when(spyResources).getFloat(R.dimen.config_fling_momentum_multiplier);
        doReturn(0.2f).when(spyResources).getFloat(R.dimen.config_widget_snap_threshold);
        doReturn(2.5f).when(spyResources)
                .getFloat(R.dimen.config_fling_scroll_speed_factor); // Factor = 2.5

        WidgetSnapHelper snapHelper = new WidgetSnapHelper(spyContext);

        RecyclerView recyclerView = mock(RecyclerView.class);
        when(recyclerView.getContext()).thenReturn(spyContext);
        snapHelper.attachToRecyclerView(recyclerView);

        TestLayoutManager layoutManager = mock(TestLayoutManager.class);

        // Act
        RecyclerView.SmoothScroller scroller = snapHelper.createScroller(layoutManager);

        // Assert
        assertNotNull(scroller);
        assertTrue(scroller instanceof LinearSmoothScroller);

        // Call calculateSpeedPerPixel via reflection
        java.lang.reflect.Method method = LinearSmoothScroller.class.getDeclaredMethod(
                "calculateSpeedPerPixel", DisplayMetrics.class);
        method.setAccessible(true);

        DisplayMetrics dm = new DisplayMetrics();
        dm.densityDpi = 160; // 160 dpi means 1 inch = 160 pixels

        float speed = (float) method.invoke(scroller, dm);

        // Expected: (MILLISECONDS_PER_INCH * mScrollSpeedFactor) / densityDpi
        // MILLISECONDS_PER_INCH = 25f.
        // Factor = 2.5.
        // DensityDpi = 160.
        // Expected = (25f * 2.5f) / 160 = 62.5 / 160 = 0.390625f.
        float expected = (25f * 2.5f) / 160f;
        assertEquals(expected, speed, 0.0001f);
    }

    @Test
    public void testSnapToTargetView_smoothScrollsWhenDistanceNonZero() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        when(recyclerView.getContext()).thenReturn(ApplicationProvider.getApplicationContext());
        when(recyclerView.getLayoutManager()).thenReturn(mLayoutManager);
        mSnapHelper.attachToRecyclerView(recyclerView);

        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(1);
        when(mLayoutManager.getItemCount()).thenReturn(2);

        View child = createMockChildView();
        when(mLayoutManager.getChildAt(0)).thenReturn(child);
        when(mLayoutManager.getPosition(child)).thenReturn(0);
        when(mLayoutManager.getDecoratedTop(child)).thenReturn(30);
        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);

        mSnapHelper.snapToTargetView();

        verify(recyclerView).smoothScrollBy(eq(0), eq(30));
    }

    private abstract static class TestLayoutManager extends RecyclerView.LayoutManager
            implements RecyclerView.SmoothScroller.ScrollVectorProvider {
    }
}
