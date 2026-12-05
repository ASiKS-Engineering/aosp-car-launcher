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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

@RunWith(AndroidJUnit4.class)
public class WidgetPreviewViewHolderTest extends AbstractExtendedMockitoTestCase {
    @Mock
    private View mMockItemView;
    @Mock
    private View mMockCardView;
    @Mock
    private ImageView mMockPreviewImage;
    @Mock
    private FrameLayout mMockPreviewContainer;
    @Mock
    private TextView mMockWidgetLabel;
    @Mock
    private Context mMockContext;
    @Mock
    private Context mMockRemoteContext;
    @Mock
    private Resources mMockResources;
    @Mock
    private Drawable mMockDrawable;
    @Mock
    private LayoutInflater mMockLayoutInflater;
    @Mock
    private View mMockInflatedLayout;
    @Mock
    private View mMockClickOverlay;
    @Mock
    private WidgetPreviewAdapter.OnWidgetPreviewClickListener mMockListener;

    private WidgetPreviewViewHolder mViewHolder;

    @Before
    public void setUp() throws Exception {
        when(mMockItemView.findViewById(R.id.preview_item_root)).thenReturn(mMockCardView);
        when(mMockItemView.findViewById(R.id.widget_preview_image)).thenReturn(mMockPreviewImage);
        when(mMockItemView.findViewById(R.id.widget_preview_container))
                .thenReturn(mMockPreviewContainer);
        when(mMockItemView.findViewById(R.id.widget_label)).thenReturn(mMockWidgetLabel);
        when(mMockItemView.findViewById(R.id.widget_preview_click_overlay))
                .thenReturn(mMockClickOverlay);
        when(mMockItemView.getContext()).thenReturn(mMockContext);
        when(mMockContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getFloat(R.dimen.widget_scale_factor)).thenReturn(1.0f);

        when(mMockContext.getPackageName()).thenReturn("com.android.car.carlauncher");
        when(mMockRemoteContext.getPackageName()).thenReturn("com.test");
        when(mMockContext.getSystemService(Context.LAYOUT_INFLATER_SERVICE))
                .thenReturn(mMockLayoutInflater);
        when(mMockRemoteContext.getSystemService(Context.LAYOUT_INFLATER_SERVICE))
                .thenReturn(mMockLayoutInflater);
        when(mMockLayoutInflater.cloneInContext(any()))
                .thenReturn(mMockLayoutInflater);

        mViewHolder = new WidgetPreviewViewHolder(mMockItemView);
    }

    @Test
    public void testBind_fallbackToDefault_whenContextFails() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenThrow(new PackageManager.NameNotFoundException());

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewImage).setImageResource(android.R.drawable.ic_menu_gallery);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validLayoutId() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockLayoutInflater.inflate(anyInt(), any(ViewGroup.class), anyBoolean()))
                .thenReturn(mMockInflatedLayout);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = 123;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewContainer).removeAllViews();
        verify(mMockPreviewContainer).addView(mMockInflatedLayout);
        verify(mMockPreviewContainer).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validLayoutId_whenHostPackage_inflatesWithHostTheme() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockContext);
        when(mMockLayoutInflater.inflate(anyInt(), any(ViewGroup.class), anyBoolean()))
                .thenReturn(mMockInflatedLayout);

        ComponentName componentName = new ComponentName("com.android.car.carlauncher", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = 123;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewContainer).removeAllViews();
        verify(mMockPreviewContainer).addView(mMockInflatedLayout);
        verify(mMockPreviewContainer).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validImageId() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockRemoteContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDrawableForDensity(anyInt(), anyInt(), any()))
                .thenReturn(mMockDrawable);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewImage = 456;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewImage).setImageDrawable(mMockDrawable);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_labelVisibility() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = componentName;

        WidgetPreviewItem itemWithLabel = new WidgetPreviewItem("Label", info);
        mViewHolder.bind(itemWithLabel, mMockListener, 0, 0, Integer.MAX_VALUE,
                Integer.MAX_VALUE);
        verify(mMockWidgetLabel).setVisibility(View.VISIBLE);
        verify(mMockWidgetLabel).setText("Label");

        WidgetPreviewItem itemWithoutLabel = new WidgetPreviewItem(null, info);
        mViewHolder.bind(itemWithoutLabel, mMockListener, 0, 0, Integer.MAX_VALUE,
                Integer.MAX_VALUE);
        verify(mMockWidgetLabel, atLeastOnce()).setVisibility(View.GONE);
    }

    @Test
    public void testBind_setsOnClickListener_onCardAndOverlay() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        // Capture click listener on CardView
        ArgumentCaptor<View.OnClickListener> cardClickCaptor =
                ArgumentCaptor.forClass(View.OnClickListener.class);
        verify(mMockCardView).setOnClickListener(cardClickCaptor.capture());
        assertNotNull(cardClickCaptor.getValue());

        // Capture click listener on ClickOverlay
        ArgumentCaptor<View.OnClickListener> overlayClickCaptor =
                ArgumentCaptor.forClass(View.OnClickListener.class);
        verify(mMockClickOverlay).setOnClickListener(overlayClickCaptor.capture());
        assertNotNull(overlayClickCaptor.getValue());

        // Trigger click on CardView and verify listener is called
        cardClickCaptor.getValue().onClick(mMockCardView);
        verify(mMockListener).onWidgetPreviewClick(item);

        // Trigger click on ClickOverlay and verify listener is called
        overlayClickCaptor.getValue().onClick(mMockClickOverlay);
        verify(mMockListener, times(2)).onWidgetPreviewClick(item);
    }

    @Test
    public void testBind_validInitialLayout_whenPreviewLayoutAndImageAreZero() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockLayoutInflater.inflate(anyInt(), any(ViewGroup.class), anyBoolean()))
                .thenReturn(mMockInflatedLayout);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = 0;
        info.previewImage = 0;
        info.initialLayout = 789;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewContainer).removeAllViews();
        verify(mMockPreviewContainer).addView(mMockInflatedLayout);
        verify(mMockPreviewContainer).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_previewImagePrecedenceOverInitialLayout() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockRemoteContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDrawableForDensity(anyInt(), anyInt(), any()))
                .thenReturn(mMockDrawable);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewLayout = 0;
        info.previewImage = 456;
        info.initialLayout = 789;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);
        mViewHolder.bind(item, mMockListener, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockPreviewImage).setImageDrawable(mMockDrawable);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validImageId_calculatesAspectScaledDimensions() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockRemoteContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDrawableForDensity(anyInt(), anyInt(), any()))
                .thenReturn(mMockDrawable);

        // Intrinsic width 200, height 100 (2:1 aspect ratio)
        when(mMockDrawable.getIntrinsicWidth()).thenReturn(200);
        when(mMockDrawable.getIntrinsicHeight()).thenReturn(100);

        ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        when(mMockPreviewImage.getLayoutParams()).thenReturn(lp);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewImage = 456;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);

        // Pass dims width 100, height 100. Scaled dimensions should be 100x50.
        mViewHolder.bind(item, mMockListener, 100, 100, 100, 100);

        verify(mMockPreviewImage).setScaleType(ImageView.ScaleType.FIT_CENTER);
        verify(mMockPreviewImage).setImageDrawable(mMockDrawable);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
        assertEquals(100, lp.width);
        assertEquals(50, lp.height);
    }

    @Test
    public void testBind_validImage_fallbackToDims_whenIntrinsicDimsZero() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockRemoteContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDrawableForDensity(anyInt(), anyInt(), any()))
                .thenReturn(mMockDrawable);

        when(mMockDrawable.getIntrinsicWidth()).thenReturn(0);
        when(mMockDrawable.getIntrinsicHeight()).thenReturn(0);

        ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        when(mMockPreviewImage.getLayoutParams()).thenReturn(lp);

        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.previewImage = 456;
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);

        mViewHolder.bind(item, mMockListener, 100, 100, 100, 100);

        verify(mMockPreviewImage).setScaleType(ImageView.ScaleType.FIT_CENTER);
        verify(mMockPreviewImage).setImageDrawable(mMockDrawable);
        assertEquals(100, lp.width);
        assertEquals(100, lp.height);
    }

    @Test
    public void testBind_withNullInteractionListener_doesNotCrash() throws Exception {
        ComponentName componentName = new ComponentName("com.test", "cls");
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = componentName;
        WidgetPreviewItem item = new WidgetPreviewItem("Test", info);

        mViewHolder.bind(item, null, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);

        verify(mMockCardView).setOnClickListener(any());
        verify(mMockClickOverlay).setOnClickListener(any());
    }
}
