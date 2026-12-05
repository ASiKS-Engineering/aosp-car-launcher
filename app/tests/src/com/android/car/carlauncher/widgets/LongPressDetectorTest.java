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

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;

@RunWith(AndroidJUnit4.class)
public class LongPressDetectorTest {

    private View mView;
    private View.OnLongClickListener mListener;
    private LongPressDetector mDetector;

    @Before
    public void setUp() {
        mView = mock(View.class);
        ViewParent parent = mock(ViewParent.class);
        when(mView.getParent()).thenReturn(parent);
        when(mView.hasWindowFocus()).thenReturn(true);
        Context context = ApplicationProvider.getApplicationContext();
        when(mView.getContext()).thenReturn(context);

        mListener = mock(View.OnLongClickListener.class);
        mDetector = new LongPressDetector(mView, mListener);
    }

    @Test
    public void testOnTouchEvent_actionDown_postsCheckForLongPress() {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);

        mDetector.onTouchEvent(event);

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mView).postDelayed(any(Runnable.class), anyLong());
    }

    @Test
    public void testOnTouchEvent_actionUp_cancelsLongPress() {
        MotionEvent downEvent = mock(MotionEvent.class);
        when(downEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);
        mDetector.onTouchEvent(downEvent);

        MotionEvent upEvent = mock(MotionEvent.class);
        when(upEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_UP);
        mDetector.onTouchEvent(upEvent);

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mView).removeCallbacks(any(Runnable.class));
    }

    @Test
    public void testOnTouchEvent_actionCancel_cancelsLongPress() {
        MotionEvent downEvent = mock(MotionEvent.class);
        when(downEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);
        mDetector.onTouchEvent(downEvent);

        MotionEvent cancelEvent = mock(MotionEvent.class);
        when(cancelEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_CANCEL);
        mDetector.onTouchEvent(cancelEvent);

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mView).removeCallbacks(any(Runnable.class));
    }

    @Test
    public void testOnTouchEvent_actionMoveBeyondSlop_cancelsLongPress() {
        MotionEvent downEvent = mock(MotionEvent.class);
        when(downEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);
        when(downEvent.getX()).thenReturn(0f);
        when(downEvent.getY()).thenReturn(0f);
        mDetector.onTouchEvent(downEvent);

        MotionEvent moveEvent = mock(MotionEvent.class);
        when(moveEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_MOVE);
        when(moveEvent.getX()).thenReturn(500f);
        when(moveEvent.getY()).thenReturn(500f);
        mDetector.onTouchEvent(moveEvent);

        verify(mView).removeCallbacks(any(Runnable.class));
    }

    @Test
    public void testOnTouchEvent_actionMoveWithinSlop_doesNotCancelLongPress() {
        MotionEvent downEvent = mock(MotionEvent.class);
        when(downEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);
        when(downEvent.getX()).thenReturn(10f);
        when(downEvent.getY()).thenReturn(10f);
        mDetector.onTouchEvent(downEvent);

        MotionEvent moveEvent = mock(MotionEvent.class);
        when(moveEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_MOVE);
        when(moveEvent.getX()).thenReturn(10.1f);
        when(moveEvent.getY()).thenReturn(10.1f);
        mDetector.onTouchEvent(moveEvent);

        verify(mView, never()).removeCallbacks(any(Runnable.class));
    }

    @Test
    public void testOnTouchEvent_actionMoveAfterLongPressPerformed_doesNotCancelLongPress() {
        mDetector.setHasPerformedLongPress(true);

        MotionEvent moveEvent = mock(MotionEvent.class);
        when(moveEvent.getActionMasked()).thenReturn(MotionEvent.ACTION_MOVE);
        when(moveEvent.getX()).thenReturn(500f);
        when(moveEvent.getY()).thenReturn(500f);
        mDetector.onTouchEvent(moveEvent);

        assertThat(mDetector.hasPerformedLongPress()).isTrue();
        verify(mView, never()).removeCallbacks(any(Runnable.class));
    }

    @Test
    public void testHasPerformedLongPress_setAndGet() {
        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        mDetector.setHasPerformedLongPress(true);
        assertThat(mDetector.hasPerformedLongPress()).isTrue();
        mDetector.cancelLongPress();
        assertThat(mDetector.hasPerformedLongPress()).isFalse();
    }

    @Test
    public void testTriggerLongPress_withListener_setsPerformedAndClearsPressed() {
        when(mListener.onLongClick(mView)).thenReturn(true);
        mDetector.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        captor.getValue().run();

        assertThat(mDetector.hasPerformedLongPress()).isTrue();
        verify(mListener).onLongClick(mView);
        verify(mView).setPressed(false);
    }

    @Test
    public void testTriggerLongPress_listenerReturnsFalse_doesNotSetPerformed() {
        when(mListener.onLongClick(mView)).thenReturn(false);
        mDetector.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        captor.getValue().run();

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mListener).onLongClick(mView);
        verify(mView, never()).setPressed(false);
    }

    @Test
    public void testTriggerLongPress_withoutListener_performsLongClick() {
        LongPressDetector detectorWithoutListener = new LongPressDetector(mView);
        when(mView.performLongClick()).thenReturn(true);
        detectorWithoutListener.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        captor.getValue().run();

        assertThat(detectorWithoutListener.hasPerformedLongPress()).isTrue();
        verify(mView).performLongClick();
        verify(mView).setPressed(false);
    }

    @Test
    public void testTriggerLongPress_withoutParent_doesNotTrigger() {
        when(mView.getParent()).thenReturn(null);
        mDetector.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        captor.getValue().run();

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mListener, never()).onLongClick(any());
    }

    @Test
    public void testTriggerLongPress_withoutWindowFocus_doesNotTrigger() {
        when(mView.hasWindowFocus()).thenReturn(false);
        mDetector.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        captor.getValue().run();

        assertThat(mDetector.hasPerformedLongPress()).isFalse();
        verify(mListener, never()).onLongClick(any());
    }

    @Test
    public void testTriggerLongPress_alreadyPerformed_doesNotTriggerAgain() {
        mDetector.setHasPerformedLongPress(true);
        mDetector.onTouchEvent(createMotionEvent(MotionEvent.ACTION_DOWN, 0f, 0f));

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(mView).postDelayed(captor.capture(), anyLong());

        // Reset so we verify no further interaction if run while already performed
        mDetector.setHasPerformedLongPress(true);
        captor.getValue().run();

        verify(mListener, never()).onLongClick(any());
    }

    private MotionEvent createMotionEvent(int action, float x, float y) {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getActionMasked()).thenReturn(action);
        when(event.getX()).thenReturn(x);
        when(event.getY()).thenReturn(y);
        return event;
    }
}
