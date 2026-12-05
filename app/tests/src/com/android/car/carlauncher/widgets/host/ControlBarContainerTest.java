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

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.test.R;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public final class ControlBarContainerTest {

    private Context mContext;
    private ControlBarContainer mContainer;

    @Before
    public void setUp() {
        Context appContext = ApplicationProvider.getApplicationContext();
        mContext = new ContextThemeWrapper(appContext, R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
        mContainer = new ControlBarContainer(mContext);
    }

    @Test
    public void testLongPress_triggersLongClick() {
        View.OnLongClickListener listener = mock(View.OnLongClickListener.class);
        when(listener.onLongClick(any())).thenReturn(true);
        mContainer.setOnLongClickListener(listener);

        long downTime = SystemClock.uptimeMillis();
        MotionEvent downEvent = MotionEvent.obtain(downTime, downTime,
                MotionEvent.ACTION_DOWN, 100, 100, 0);
        mContainer.dispatchTouchEvent(downEvent);

        CountDownLatch latch = new CountDownLatch(1);
        try {
            latch.await(ViewConfiguration.getLongPressTimeout() + 100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            // ignore
        }

        verify(listener).onLongClick(mContainer);
    }

    @Test
    public void testDisallowIntercept_cancelsLongPress() {
        View.OnLongClickListener listener = mock(View.OnLongClickListener.class);
        when(listener.onLongClick(any())).thenReturn(true);
        mContainer.setOnLongClickListener(listener);

        long downTime = SystemClock.uptimeMillis();
        MotionEvent downEvent = MotionEvent.obtain(downTime, downTime,
                MotionEvent.ACTION_DOWN, 100, 100, 0);
        mContainer.dispatchTouchEvent(downEvent);

        mContainer.requestDisallowInterceptTouchEvent(true);

        CountDownLatch latch = new CountDownLatch(1);
        try {
            latch.await(ViewConfiguration.getLongPressTimeout() + 100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            // ignore
        }

        verify(listener, never()).onLongClick(mContainer);
    }

    @Test
    public void testInterceptsTouchEvents_afterLongPress() {
        mContainer.setOnLongClickListener(v -> true);

        long downTime = SystemClock.uptimeMillis();
        MotionEvent downEvent = MotionEvent.obtain(downTime, downTime,
                MotionEvent.ACTION_DOWN, 100, 100, 0);
        mContainer.dispatchTouchEvent(downEvent);

        CountDownLatch latch = new CountDownLatch(1);
        try {
            latch.await(ViewConfiguration.getLongPressTimeout() + 100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            // ignore
        }

        MotionEvent moveEvent = MotionEvent.obtain(downTime, downTime + 600,
                MotionEvent.ACTION_MOVE, 110, 110, 0);

        assertTrue(mContainer.onInterceptTouchEvent(moveEvent));
    }
}
