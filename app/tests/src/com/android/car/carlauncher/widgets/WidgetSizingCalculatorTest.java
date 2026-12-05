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

import static org.junit.Assert.assertEquals;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.res.Configuration;
import android.platform.test.flag.junit.SetFlagsRule;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class WidgetSizingCalculatorTest {
    @Rule public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private Context mContext;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void testCalculatePreviewDimensions_usesMainAxisForBothWidthAndHeight() {
        mContext.getResources().getConfiguration().orientation = Configuration.ORIENTATION_PORTRAIT;

        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        float scaleFactor = mContext.getResources().getFloat(R.dimen.widget_scale_factor);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 0;
        info.minHeight = 0;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(
                        mContext,
                        info,
                        defaultWidth,
                        defaultHeight,
                        Integer.MAX_VALUE,
                        Integer.MAX_VALUE);

        assertEquals(defaultWidth, dims.width);
        assertEquals(defaultHeight, dims.height);
        assertEquals(Math.round(defaultWidth / scaleFactor), dims.scaledWidth);
        assertEquals(Math.round(defaultHeight / scaleFactor), dims.scaledHeight);
    }

    @Test
    public void testCalculateHostDimensions_landscape() {
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0, -1, -1);

        assertEquals(defaultWidth, dims.width);
        assertEquals(defaultHeight, dims.height);
    }

    @Test
    public void testCalculatePreviewDimensions_withMinWidthAndHeight_calculatesBoundedDimensions() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 300;
        info.minHeight = 200;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(
                        mContext, info, 100, 100, 500, 500);

        assertEquals(300, dims.width);
        assertEquals(200, dims.height);
    }

    @Test
    public void testCalculatePreviewDimensions_exceedsMaxWidthAndHeight_capsAtMaxDimensions() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 800;
        info.minHeight = 800;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(
                        mContext, info, 100, 100, 400, 400);

        assertEquals(400, dims.width);
        assertEquals(400, dims.height);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_customWidthAppliedInLandscape() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0, 500, -1);

        assertEquals(500, dims.width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        assertEquals(defaultHeight, dims.height);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_customHeightAppliedInPortrait() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation = Configuration.ORIENTATION_PORTRAIT;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0, -1, 350);

        assertEquals(350, dims.height);
        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        assertEquals(defaultWidth, dims.width);
    }

    @Test
    public void testCalculateHostDimensions_flagDisabled_customSizesIgnored() {
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0, 300, 350);

        int defaultWidth =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_width);
        int defaultHeight =
                mContext.getResources().getDimensionPixelSize(R.dimen.default_widget_height);
        assertEquals(defaultWidth, dims.width);
        assertEquals(defaultHeight, dims.height);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_customWidthClampedToMin() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(
                        mContext, info, 0, 0, resourceMin - 50, -1);

        assertEquals(resourceMin, dims.width);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_customWidthClampedToMax() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        int resourceMax =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_max_width);
        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(
                        mContext, info, 0, 0, resourceMax + 100, -1);

        assertEquals(resourceMax, dims.width);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_widgetMinWins() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        int widgetMin = resourceMin + 50;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = widgetMin;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(
                        mContext, info, 0, 0, resourceMin, -1);

        assertEquals(widgetMin, dims.width);
    }

    @Test
    public void testCalculateHostDimensions_flagEnabled_resourceMinWins() {
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGET_RESIZING);
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        int resourceMin =
                mContext.getResources().getDimensionPixelSize(R.dimen.widget_resize_min_width);
        int widgetMin = resourceMin - 50;

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = widgetMin;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0, widgetMin, -1);

        assertEquals(resourceMin, dims.width);
    }
}
