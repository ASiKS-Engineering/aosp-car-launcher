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
import static org.mockito.Mockito.verify;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

@RunWith(AndroidJUnit4.class)
public final class WidgetResizeHelperTest {

    private Context mContext;
    private FrameLayout mRootView;
    private View mTargetView;
    private View mLeftHandle;
    private View mRightHandle;
    private View mTopHandle;
    private View mBottomHandle;
    private WidgetResizeHelper mHelper;

    @Mock
    private WidgetResizeTouchListener.OnResizeListener mListener;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mContext = ApplicationProvider.getApplicationContext();

        mRootView = new FrameLayout(mContext);
        mTargetView = new View(mContext);
        mRootView.addView(mTargetView);

        mLeftHandle = new View(mContext);
        mLeftHandle.setId(R.id.resize_handle_left);
        mRootView.addView(mLeftHandle);

        mRightHandle = new View(mContext);
        mRightHandle.setId(R.id.resize_handle_right);
        mRootView.addView(mRightHandle);

        mTopHandle = new View(mContext);
        mTopHandle.setId(R.id.resize_handle_top);
        mRootView.addView(mTopHandle);

        mBottomHandle = new View(mContext);
        mBottomHandle.setId(R.id.resize_handle_bottom);
        mRootView.addView(mBottomHandle);

        mHelper = new WidgetResizeHelper(mRootView, mTargetView);
    }

    @Test
    public void testHideResizeHandles_hidesAll() {
        mLeftHandle.setVisibility(View.VISIBLE);
        mRightHandle.setVisibility(View.VISIBLE);
        mTopHandle.setVisibility(View.VISIBLE);
        mBottomHandle.setVisibility(View.VISIBLE);

        mHelper.hideResizeHandles();

        assertEquals(View.GONE, mLeftHandle.getVisibility());
        assertEquals(View.GONE, mRightHandle.getVisibility());
        assertEquals(View.GONE, mTopHandle.getVisibility());
        assertEquals(View.GONE, mBottomHandle.getVisibility());
    }

    @Test
    public void testSetupResizeHandles_showOverlayFalse_hidesAll() {
        mLeftHandle.setVisibility(View.VISIBLE);
        mRightHandle.setVisibility(View.VISIBLE);

        mHelper.setupResizeHandles(
                /* showOverlay= */ false,
                /* isLandscape= */ true,
                /* minSize= */ 100,
                /* maxSize= */ 500,
                mListener
        );

        assertEquals(View.GONE, mLeftHandle.getVisibility());
        assertEquals(View.GONE, mRightHandle.getVisibility());
        assertEquals(View.GONE, mTopHandle.getVisibility());
        assertEquals(View.GONE, mBottomHandle.getVisibility());
    }

    @Test
    public void testSetupResizeHandles_landscape_ltr_showsRightHandle() {
        mTargetView.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        mHelper.setupResizeHandles(
                /* showOverlay= */ true,
                /* isLandscape= */ true,
                /* minSize= */ 100,
                /* maxSize= */ 500,
                mListener
        );

        assertEquals(View.GONE, mLeftHandle.getVisibility());
        assertEquals(View.VISIBLE, mRightHandle.getVisibility());
        assertEquals(View.GONE, mTopHandle.getVisibility());
        assertEquals(View.GONE, mBottomHandle.getVisibility());

        // Verify touch listener is attached by sending a touch event
        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 0f, 0f, 0);
        mRightHandle.dispatchTouchEvent(downEvent);
        verify(mListener).onResizeStart();
        downEvent.recycle();
    }

    @Test
    public void testSetupResizeHandles_landscape_rtl_showsRightHandle() {
        mTargetView.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        mHelper.setupResizeHandles(
                /* showOverlay= */ true,
                /* isLandscape= */ true,
                /* minSize= */ 100,
                /* maxSize= */ 500,
                mListener
        );

        assertEquals(View.GONE, mLeftHandle.getVisibility());
        assertEquals(View.VISIBLE, mRightHandle.getVisibility());
        assertEquals(View.GONE, mTopHandle.getVisibility());
        assertEquals(View.GONE, mBottomHandle.getVisibility());

        // Verify touch listener is attached and has correct direction multiplier (RTL Right handle
        // uses START which is -1)
        mTargetView.layout(0, 0, 200, 200); // Set initial size for target view

        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 200f, 0f, 0);
        mRightHandle.dispatchTouchEvent(downEvent);
        verify(mListener).onResizeStart();

        MotionEvent moveEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 100f, 0f, 0);
        mRightHandle.dispatchTouchEvent(moveEvent);
        // delta = 100 - 200 = -100
        // sizeDelta = -100 * -1 (Direction.START multiplier) = 100
        // newSize = 200 + 100 = 300
        verify(mListener).onResize(300);

        downEvent.recycle();
        moveEvent.recycle();
    }

    @Test
    public void testSetupResizeHandles_portrait_showsBottomHandle() {
        mHelper.setupResizeHandles(
                /* showOverlay= */ true,
                /* isLandscape= */ false,
                /* minSize= */ 100,
                /* maxSize= */ 500,
                mListener
        );

        assertEquals(View.GONE, mLeftHandle.getVisibility());
        assertEquals(View.GONE, mRightHandle.getVisibility());
        assertEquals(View.GONE, mTopHandle.getVisibility());
        assertEquals(View.VISIBLE, mBottomHandle.getVisibility());

        // Verify touch listener is attached
        MotionEvent downEvent = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 0f, 0f, 0);
        mBottomHandle.dispatchTouchEvent(downEvent);
        verify(mListener).onResizeStart();
        downEvent.recycle();
    }
}
