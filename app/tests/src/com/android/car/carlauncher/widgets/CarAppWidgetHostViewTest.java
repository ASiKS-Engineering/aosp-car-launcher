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

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;
import static com.android.dx.mockito.inline.extended.ExtendedMockito.verify;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.car.widget.remotecompose.CarRemoteComposeApplier;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RemoteViews;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Tests for {@link CarAppWidgetHostView} to verify LayoutParams handling and dimension
 * calculations.
 */
@RunWith(AndroidJUnit4.class)
public class CarAppWidgetHostViewTest extends AbstractExtendedMockitoTestCase {

    @Rule public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private Context mContext;
    private CarAppWidgetHostView mCarAppWidgetHostView;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(CarRemoteComposeApplier.class);
        session.spyStatic(WidgetSizingCalculator.class);
    }

    @Before
    public void setUp() {
        mContext = spy(ApplicationProvider.getApplicationContext());
        doReturn(mContext).when(mContext).createWindowContext(anyInt(), any());
        doReturn(mContext).when(mContext).createDisplayContext(any());
        mCarAppWidgetHostView = new CarAppWidgetHostView(mContext);
    }

    @Test
    public void testUpdateAppWidget_withNullLayoutParams_setsExpectedParams() {
        assertThat(mCarAppWidgetHostView.getLayoutParams()).isNull();
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams((FrameLayout.LayoutParams) lp, defaultWidth, defaultHeight);
    }

    @Test
    public void testUpdateAppWidget_withExistingLayoutParams_setsExpectedParams() {
        FrameLayout.LayoutParams existingLp = new FrameLayout.LayoutParams(10, 10);
        mCarAppWidgetHostView.setLayoutParams(existingLp);
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams((FrameLayout.LayoutParams) lp, defaultWidth, defaultHeight);
    }

    @Test
    public void testUpdateAppWidget_callsRemoteComposeApplier() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        verify(
                () ->
                        CarRemoteComposeApplier.createContext(
                                any(Context.class), eq("com.example.widget")));
    }

    @Test
    public void testBind_horizontal_maxConstraintsEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        info.maxResizeWidth = 80;
        info.maxResizeHeight = 60;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ 80,
                /* unscaledHeight= */ 60);
    }

    @Test
    public void testBind_horizontal_minWidthEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        int maxSystemWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_width);
        int targetMinWidth = defaultWidth + (maxSystemWidth - defaultWidth) / 2;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = targetMinWidth;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ targetMinWidth,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_vertical_minHeightEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        int maxSystemHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_height);
        int targetMinHeight = defaultHeight + (maxSystemHeight - defaultHeight) / 2;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minHeight = targetMinHeight;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ defaultWidth,
                /* unscaledHeight= */ targetMinHeight);
    }

    @Test
    public void testBind_horizontal_minWidthExceedsMaxSystemWidth_cappedAtMaxSystemWidth() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = 2000; // Exceeds maxSystemWidth

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int maxSystemWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_width);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ maxSystemWidth,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_vertical_minHeightExceedsMaxSystemHeight_cappedAtMaxSystemHeight() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);

        AppWidgetProviderInfo info = createProviderInfo();
        info.minHeight = 2000; // Exceeds maxSystemHeight

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int maxSystemHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.max_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ defaultWidth,
                /* unscaledHeight= */ maxSystemHeight);
    }

    @Test
    public void testBind_containerDimensionsOverrideCrossAxis() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* containerWidth= */ 500, /* containerHeight= */ 250, -1, -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ defaultWidth,
                /* unscaledHeight= */ 250);
    }

    @Test
    public void testBind_setsWidgetWidthAndHeightGetters() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);

        bindWidget(/* width= */ 0, /* height= */ 0);

        assertThat(mCarAppWidgetHostView.getWidgetWidth()).isEqualTo(defaultWidth);
        assertThat(mCarAppWidgetHostView.getWidgetHeight()).isEqualTo(defaultHeight);
    }

    @Test
    public void testReinflateRemoteViews_preservesCalculatedDimensions() {
        bindWidget(/* width= */ 100, /* height= */ 100);
        int expectedWidth = mCarAppWidgetHostView.getWidgetWidth();
        int expectedHeight = mCarAppWidgetHostView.getWidgetHeight();

        mCarAppWidgetHostView.reinflateRemoteViews();

        assertThat(mCarAppWidgetHostView.getWidgetWidth()).isEqualTo(expectedWidth);
        assertThat(mCarAppWidgetHostView.getWidgetHeight()).isEqualTo(expectedHeight);
    }

    private AppWidgetProviderInfo createProviderInfo() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = new ComponentName("com.example.widget", "com.example.widget.Provider");
        info.providerInfo = new ActivityInfo();
        info.providerInfo.applicationInfo = new ApplicationInfo();
        return info;
    }

    private void bindWidget(int width, int height) {
        bindWidget(width, height, -1, -1);
    }

    private void bindWidget(int width, int height, int customWidth, int customHeight) {
        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(width, height, customWidth, customHeight);
    }

    @Test
    public void testUpdateAppWidget_usesWrappedContextForRemoteCompose() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        org.mockito.ArgumentCaptor<Context> contextCaptor =
                org.mockito.ArgumentCaptor.forClass(Context.class);
        verify(() -> CarRemoteComposeApplier.createContext(
                contextCaptor.capture(), eq("com.example.widget")));

        Context capturedContext = contextCaptor.getValue();
        assertThat(capturedContext).isNotNull();

        assertThat(capturedContext).isInstanceOf(ContextWrapper.class);

        Context baseContext = ((ContextWrapper) capturedContext).getBaseContext();
        assertThat(baseContext).isInstanceOf(android.view.ContextThemeWrapper.class);

        LayoutInflater inflater = capturedContext.getSystemService(LayoutInflater.class);
        assertThat(inflater).isNotNull();
        assertThat(inflater.getContext()).isEqualTo(capturedContext);
    }

    private RemoteViews createMockRemoteViews() {
        RemoteViews mockRemoteViews = mock(RemoteViews.class);
        View dummyView = new View(mContext);
        when(mockRemoteViews.apply(any(Context.class), any(ViewGroup.class))).thenReturn(dummyView);
        return mockRemoteViews;
    }

    @Test
    public void testBind_resizingFlagEnabled_customWidthAppliedInLandscape() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(
                /* width= */ 0, /* height= */ 0, /* customWidth= */ 500, /* customHeight= */ -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ 500,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_resizingFlagEnabled_customHeightAppliedInPortrait() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(
                /* width= */ 0, /* height= */ 0, /* customWidth= */ -1, /* customHeight= */ 350);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ defaultWidth,
                /* unscaledHeight= */ 350);
    }

    @Test
    public void testBind_resizingFlagDisabled_customSizesIgnored() {
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(
                /* width= */ 0, /* height= */ 0, /* customWidth= */ 300, /* customHeight= */ 350);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                defaultWidth,
                defaultHeight);
    }

    @Test
    public void testBind_resizingFlagEnabled_customWidthClampedToMin() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        mCarAppWidgetHostView.bind(
                /* width= */ 0,
                /* height= */ 0,
                /* customWidth= */ resourceMin - 50,
                /* customHeight= */ -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ resourceMin,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_resizingFlagEnabled_customWidthClampedToMax() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        int resourceMax =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_max_width);
        mCarAppWidgetHostView.bind(
                /* width= */ 0,
                /* height= */ 0,
                /* customWidth= */ resourceMax + 100,
                /* customHeight= */ -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ resourceMax,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_resizingFlagEnabled_widgetMinWins() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        int widgetMin = resourceMin + 50;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = widgetMin;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(
                /* width= */ 0,
                /* height= */ 0,
                /* customWidth= */ resourceMin,
                /* customHeight= */ -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ widgetMin,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_resizingFlagEnabled_resourceMinWins() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        int widgetMin = resourceMin - 50;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = widgetMin;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(
                /* width= */ 0,
                /* height= */ 0,
                /* customWidth= */ widgetMin,
                /* customHeight= */ -1);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertThat(lp).isNotNull();
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        verifyLayoutParams(
                (FrameLayout.LayoutParams) lp,
                /* unscaledWidth= */ resourceMin,
                /* unscaledHeight= */ defaultHeight);
    }

    @Test
    public void testBind_redundantCallsSkipped() {
        CarAppWidgetHostView spyView = spy(mCarAppWidgetHostView);
        AppWidgetProviderInfo info = createProviderInfo();
        spyView.setAppWidget(1, info);

        // First bind
        spyView.bind(
                /* containerWidth= */ 100,
                /* containerHeight= */ 100,
                /* customWidth= */ -1,
                /* customHeight= */ -1);

        // Second bind with same dimensions
        spyView.bind(
                /* containerWidth= */ 100,
                /* containerHeight= */ 100,
                /* customWidth= */ -1,
                /* customHeight= */ -1);

        // Verify updateAppWidgetSize was only called once
        org.mockito.Mockito.verify(spyView, org.mockito.Mockito.times(1))
                .updateAppWidgetSize(any(android.os.Bundle.class), any(java.util.List.class));
    }

    @Test
    public void testOnInterceptTouchEvent_actionDown_doesNotInterceptImmediately() {
        MotionEvent downEvent = MotionEvent.obtain(
                0, 0, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        boolean intercepted = mCarAppWidgetHostView.onInterceptTouchEvent(downEvent);
        assertThat(intercepted).isFalse();
        downEvent.recycle();
    }

    @Test
    public void testOnInterceptTouchEvent_afterLongPressPerformed_returnsTrue() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        when(mockDetector.hasPerformedLongPress()).thenReturn(true);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);

        MotionEvent moveEvent = MotionEvent.obtain(
                0, 0, MotionEvent.ACTION_MOVE, 10f, 10f, 0);
        boolean intercepted = hostView.onInterceptTouchEvent(moveEvent);
        assertThat(intercepted).isTrue();
        moveEvent.recycle();
    }

    @Test
    public void testOnTouchEvent_clickable_returnsTrue() {
        MotionEvent downEvent = MotionEvent.obtain(
                0, 0, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        mCarAppWidgetHostView.setClickable(true);
        boolean handled = mCarAppWidgetHostView.onTouchEvent(downEvent);
        assertThat(handled).isTrue();
        downEvent.recycle();
    }

    @Test
    public void testOnTouchEvent_actionDownUnhandled_cancelsLongPress() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);
        hostView.setClickable(false);
        hostView.setLongClickable(false);

        MotionEvent downEvent = MotionEvent.obtain(
                0, 0, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        boolean handled = hostView.onTouchEvent(downEvent);
        assertThat(handled).isFalse();
        verify(mockDetector).cancelLongPress();
        downEvent.recycle();
    }

    @Test
    public void testOnTouchEvent_actionDownHandled_doesNotCancelLongPress() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);
        hostView.setClickable(true);

        MotionEvent downEvent = MotionEvent.obtain(
                0, 0, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        boolean handled = hostView.onTouchEvent(downEvent);
        assertThat(handled).isTrue();
        verify(mockDetector, never()).cancelLongPress();
        downEvent.recycle();
    }

    @Test
    public void testOnDetachedFromWindow_cancelsLongPress() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);

        hostView.onDetachedFromWindow();

        verify(mockDetector).cancelLongPress();
    }

    @Test
    public void testRequestDisallowInterceptTouchEvent_true_cancelsLongPress() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);

        hostView.requestDisallowInterceptTouchEvent(true);

        verify(mockDetector).cancelLongPress();
    }

    @Test
    public void testRequestDisallowInterceptTouchEvent_false_doesNotCancelLongPress() {
        LongPressDetector mockDetector = mock(LongPressDetector.class);
        CarAppWidgetHostView hostView = new CarAppWidgetHostView(mContext, mockDetector);

        hostView.requestDisallowInterceptTouchEvent(false);

        verify(mockDetector, never()).cancelLongPress();
    }

    /**
     * Verifies that LayoutParams matches the expected scaled dimensions. Note: LayoutParams in
     * CarAppWidgetHostView hold scaled dimensions (mScaledWidth/mScaledHeight), which are
     * calculated by dividing unscaled pixel dimensions by widget_scale_factor.
     */
    private void verifyLayoutParams(
            FrameLayout.LayoutParams lp, int unscaledWidth, int unscaledHeight) {
        float scaleFactor = mContext.getResources().getFloat(R.dimen.widget_scale_factor);
        int expectedScaledWidth = Math.round(unscaledWidth / scaleFactor);
        int expectedScaledHeight = Math.round(unscaledHeight / scaleFactor);

        assertThat(lp.width).isEqualTo(expectedScaledWidth);
        assertThat(lp.height).isEqualTo(expectedScaledHeight);
        assertThat(lp.gravity).isEqualTo(Gravity.CENTER);
    }
}
