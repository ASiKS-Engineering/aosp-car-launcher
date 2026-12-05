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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.graphics.PointF;
import android.view.MotionEvent;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetResizeItemTouchListenerTest {

    private WidgetResizeItemTouchListener mListener;

    @Mock private RecyclerView mRecyclerView;
    @Mock private View mChildView;

    private View mLeftHandle;
    private View mRightHandle;
    private View mTopHandle;
    private View mBottomHandle;

    private TestViewHolder mViewHolder;
    private final List<Integer> mDispatchedActions = new ArrayList<>();
    private final List<PointF> mDispatchedLocations = new ArrayList<>();

    private static class TestViewHolder extends OverlayViewHolder {
        TestViewHolder(View itemView) {
            super(itemView);
        }
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mListener = new WidgetResizeItemTouchListener();

        View itemView = mock(View.class);
        View overlayCard = mock(View.class);

        mLeftHandle = mock(View.class);
        mRightHandle = mock(View.class);
        mTopHandle = mock(View.class);
        mBottomHandle = mock(View.class);

        when(itemView.findViewById(R.id.widget_overlay)).thenReturn(overlayCard);
        when(overlayCard.findViewById(R.id.resize_handle_left)).thenReturn(mLeftHandle);
        when(overlayCard.findViewById(R.id.resize_handle_right)).thenReturn(mRightHandle);
        when(overlayCard.findViewById(R.id.resize_handle_top)).thenReturn(mTopHandle);
        when(overlayCard.findViewById(R.id.resize_handle_bottom)).thenReturn(mBottomHandle);

        mViewHolder = new TestViewHolder(itemView);

        when(mRecyclerView.getChildCount()).thenReturn(1);
        when(mRecyclerView.getChildAt(0)).thenReturn(mChildView);
        when(mRecyclerView.getChildViewHolder(mChildView)).thenReturn(mViewHolder);

        setupMockHandle(mLeftHandle, 10, 10, 50, 50);
        setupMockHandle(mRightHandle, 100, 10, 50, 50);
        setupMockHandle(mTopHandle, 10, 100, 50, 50);
        setupMockHandle(mBottomHandle, 100, 100, 50, 50);
    }

    private void setupMockHandle(View handle, int x, int y, int w, int h) {
        when(handle.getVisibility()).thenReturn(View.VISIBLE);
        when(handle.getWidth()).thenReturn(w);
        when(handle.getHeight()).thenReturn(h);
        doAnswer(invocation -> {
            int[] loc = invocation.getArgument(0);
            loc[0] = x;
            loc[1] = y;
            return null;
        }).when(handle).getLocationOnScreen(any(int[].class));

        doAnswer(invocation -> {
            MotionEvent ev = invocation.getArgument(0);
            mDispatchedActions.add(ev.getActionMasked());
            mDispatchedLocations.add(new PointF(ev.getX(), ev.getY()));
            return true;
        }).when(handle).dispatchTouchEvent(any(MotionEvent.class));
    }

    @Test
    public void testIntercept_ActionDown_TouchesLeftHandle_Intercepts() {
        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 20f, 20f, 0);

        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, event);

        assertTrue(intercepted);
        verify(mLeftHandle).dispatchTouchEvent(any(MotionEvent.class));
        verify(mRightHandle, never()).dispatchTouchEvent(any(MotionEvent.class));
        assertEquals(1, mDispatchedLocations.size());
        // Handle location on screen is (10, 10), raw event is at (20, 20).
        // Transformed local coordinate should be (20 - 10, 20 - 10) = (10, 10).
        assertEquals(10f, mDispatchedLocations.get(0).x, 0.001f);
        assertEquals(10f, mDispatchedLocations.get(0).y, 0.001f);

        event.recycle();
    }

    @Test
    public void testIntercept_ActionDown_TouchesOutsideHandles_DoesNotIntercept() {
        MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 80f, 80f, 0);

        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, event);

        assertFalse(intercepted);
        verify(mLeftHandle, never()).dispatchTouchEvent(any(MotionEvent.class));
        verify(mRightHandle, never()).dispatchTouchEvent(any(MotionEvent.class));

        event.recycle();
    }

    @Test
    public void testIntercept_ActionMove_AfterIntercept_InterceptsAndDispatches() {
        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 20f, 20f, 0);
        mListener.onInterceptTouchEvent(mRecyclerView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 30f, 20f, 0);
        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, moveEvent);

        assertTrue(intercepted);
        assertEquals(2, mDispatchedActions.size());
        assertEquals(Integer.valueOf(MotionEvent.ACTION_DOWN), mDispatchedActions.get(0));
        assertEquals(Integer.valueOf(MotionEvent.ACTION_MOVE), mDispatchedActions.get(1));

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testIntercept_ActionUp_ClearsActiveHandle() {
        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 20f, 20f, 0);
        mListener.onInterceptTouchEvent(mRecyclerView, downEvent);

        MotionEvent upEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, 20f, 20f, 0);
        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, upEvent);

        assertTrue(intercepted);
        assertEquals(2, mDispatchedActions.size());
        assertEquals(Integer.valueOf(MotionEvent.ACTION_DOWN), mDispatchedActions.get(0));
        assertEquals(Integer.valueOf(MotionEvent.ACTION_UP), mDispatchedActions.get(1));

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 30f, 20f, 0);
        boolean intercepted2 = mListener.onInterceptTouchEvent(mRecyclerView, moveEvent);

        assertFalse(intercepted2);

        downEvent.recycle();
        upEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testOnTouchEvent_DispatchesToActiveHandle() {
        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 20f, 20f, 0);
        mListener.onInterceptTouchEvent(mRecyclerView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 30f, 20f, 0);
        mListener.onTouchEvent(mRecyclerView, moveEvent);

        assertEquals(2, mDispatchedActions.size());
        assertEquals(Integer.valueOf(MotionEvent.ACTION_DOWN), mDispatchedActions.get(0));
        assertEquals(Integer.valueOf(MotionEvent.ACTION_MOVE), mDispatchedActions.get(1));

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testDuplicateEvent_dispatchedOnlyOnce() {
        MotionEvent event = MotionEvent.obtain(100, 100, MotionEvent.ACTION_DOWN, 20f, 20f, 0);

        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, event);
        assertTrue(intercepted);
        assertEquals(1, mDispatchedActions.size());

        // Calling onTouchEvent with the exact same event timestamp and action should not
        // re-dispatch to the handle.
        mListener.onTouchEvent(mRecyclerView, event);
        assertEquals(1, mDispatchedActions.size());

        event.recycle();
    }
}
