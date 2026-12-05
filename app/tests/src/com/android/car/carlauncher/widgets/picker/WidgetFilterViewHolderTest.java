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
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

@RunWith(AndroidJUnit4.class)
public class WidgetFilterViewHolderTest {
    @Mock
    private Drawable mMockDrawable;

    @Mock
    private View mMockItemView;

    @Mock
    private ImageView mMockIconView;

    @Mock
    private TextView mMockNameView;

    private WidgetFilterViewHolder mViewHolder;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        when(mMockItemView.findViewById(R.id.filter_icon)).thenReturn(mMockIconView);
        when(mMockItemView.findViewById(R.id.filter_name)).thenReturn(mMockNameView);
        mViewHolder = new WidgetFilterViewHolder(mMockItemView);
    }

    @Test
    public void testBind_selected() {
        String filterName = "Test App";

        mViewHolder.bind(mMockDrawable, filterName, true);

        verify(mMockNameView).setText(filterName);
        verify(mMockIconView).setImageDrawable(mMockDrawable);
        verify(mMockItemView).setSelected(true);
    }

    @Test
    public void testBind_unselected() {
        mViewHolder.bind(mMockDrawable, "App", false);

        verify(mMockItemView).setSelected(false);
    }
}
