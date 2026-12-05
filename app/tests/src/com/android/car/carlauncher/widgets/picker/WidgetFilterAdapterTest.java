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

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

@RunWith(AndroidJUnit4.class)
public class WidgetFilterAdapterTest {

    private WidgetFilterAdapter mAdapter;

    @Mock
    private Consumer<WidgetFilterItem> mItemSelectionCallback;

    @Captor
    private ArgumentCaptor<WidgetFilterItem> mItemCaptor;

    @Captor
    private ArgumentCaptor<View.OnClickListener> mClickListenerCaptor;

    @Mock
    private Drawable mMockDrawable1;

    @Mock
    private Drawable mMockDrawable2;

    @Mock
    private View mMockView;

    @Mock
    private ImageView mMockImageView;

    @Mock
    private TextView mMockTextView;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mAdapter = new WidgetFilterAdapter(mItemSelectionCallback);
    }

    @Test
    public void testSetupFilterItems_updatesCountAndTriggersCallbackForFirstItem() {
        WidgetFilterItem item1 = new WidgetFilterItem("App1", mMockDrawable1, "pkg1");
        WidgetFilterItem item2 = new WidgetFilterItem("App2", mMockDrawable2, "pkg2");
        List<WidgetFilterItem> items = Arrays.asList(item1, item2);

        mAdapter.setupFilterItems(items);

        assertThat(mAdapter.getItemCount()).isEqualTo(2);

        verify(mItemSelectionCallback).accept(mItemCaptor.capture());
        assertThat(mItemCaptor.getValue()).isEqualTo(item1);
    }

    @Test
    public void testItemSelection_triggersCallback() {
        WidgetFilterItem item1 = new WidgetFilterItem("App1", mMockDrawable1, "pkg1");
        WidgetFilterItem item2 = new WidgetFilterItem("App2", mMockDrawable2, "pkg2");
        List<WidgetFilterItem> items = Arrays.asList(item1, item2);
        mAdapter.setupFilterItems(items);

        when(mMockView.findViewById(R.id.filter_icon)).thenReturn(mMockImageView);
        when(mMockView.findViewById(R.id.filter_name)).thenReturn(mMockTextView);
        WidgetFilterViewHolder holder = new WidgetFilterViewHolder(mMockView);

        mAdapter.onBindViewHolder(holder, 1);

        verify(mMockView).setOnClickListener(mClickListenerCaptor.capture());
        mClickListenerCaptor.getValue().onClick(mMockView);

        // 1st time during setup, 2nd time on click
        verify(mItemSelectionCallback, times(2)).accept(mItemCaptor.capture());
        assertThat(mItemCaptor.getValue()).isEqualTo(item2);
    }
}
