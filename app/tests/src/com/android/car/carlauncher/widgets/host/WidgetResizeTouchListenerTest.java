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

import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

@RunWith(AndroidJUnit4.class)
public final class WidgetResizeTouchListenerTest {

    private Context mContext;
    private View mTargetView;
    private FrameLayout mParentView;

    @Mock
    private WidgetResizeTouchListener.OnResizeListener mListener;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mContext = ApplicationProvider.getApplicationContext();
        mParentView = spy(new FrameLayout(mContext));
        mTargetView = new View(mContext);
        mTargetView.setLayoutParams(new ViewGroup.LayoutParams(200, 200));
        mParentView.addView(mTargetView);

        // Force layout to set width/height
        mParentView.measure(
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY)
        );
        mParentView.layout(0, 0, 1000, 1000);
    }

    @Test
    public void testTouchDown_disallowsParentIntercept() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.END,
                100,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 0f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        verify(mParentView).requestDisallowInterceptTouchEvent(true);
        downEvent.recycle();
    }

    @Test
    public void testHorizontal_dragRight_increasesWidth() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.END,
                100,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 100f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 250f, 0f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(350);

        MotionEvent upEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, 250f, 0f, 0);
        listener.onTouch(mTargetView, upEvent);

        verify(mListener).onResizeComplete(350);

        downEvent.recycle();
        moveEvent.recycle();
        upEvent.recycle();
    }

    @Test
    public void testHorizontal_dragLeft_decreasesWidth() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.END,
                100,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 250f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 150f, 0f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(100);

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testHorizontal_dragRight_clampsToMaxLimit() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.END,
                100,
                300,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 100f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 300f, 0f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(300);

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testHorizontal_dragLeft_clampsToMinLimit() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.END,
                150,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 200f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 100f, 0f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(150);

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testHorizontal_dragLeft_withStartDirection_increasesWidth() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.HORIZONTAL,
                WidgetResizeTouchListener.Direction.START,
                100,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 200f, 0f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 100f, 0f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(300);

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testVertical_dragDown_increasesHeight() {
        WidgetResizeTouchListener listener = new WidgetResizeTouchListener(
                mTargetView,
                WidgetResizeTouchListener.Axis.VERTICAL,
                WidgetResizeTouchListener.Direction.END,
                100,
                500,
                mListener
        );

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 0f, 100f, 0);
        listener.onTouch(mTargetView, downEvent);

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 0f, 250f, 0);
        listener.onTouch(mTargetView, moveEvent);

        verify(mListener).onResize(350);

        downEvent.recycle();
        moveEvent.recycle();
    }
}
