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

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class FlowLayoutManagerTest {

    private FlowLayoutManager mFlowLayoutManager;
    private RecyclerView.Recycler mMockRecycler;
    private RecyclerView.State mMockState;

    @Before
    public void setUp() {
        mFlowLayoutManager = spy(new FlowLayoutManager());
        mMockRecycler = mock(RecyclerView.Recycler.class);
        mMockState = mock(RecyclerView.State.class);
    }

    @Test
    public void testCanScrollVertically_returnsTrue() {
        assertTrue(mFlowLayoutManager.canScrollVertically());
    }

    @Test
    public void testIsAutoMeasureEnabled_returnsTrue() {
        assertTrue(mFlowLayoutManager.isAutoMeasureEnabled());
    }

    @Test
    public void testGenerateDefaultLayoutParams_returnsNotNull() {
        assertNotNull(mFlowLayoutManager.generateDefaultLayoutParams());
    }

    @Test
    public void testOnLayoutChildren_whenItemCountZero_clearsViewsAndResetsHeight() {
        doReturn(0).when(mFlowLayoutManager).getItemCount();

        mFlowLayoutManager.onLayoutChildren(mMockRecycler, mMockState);

        verify(mFlowLayoutManager).detachAndScrapAttachedViews(mMockRecycler);
    }

    @Test
    public void testOnLayoutChildren_whenIsPreLayout_returnsEarly() {
        doReturn(2).when(mFlowLayoutManager).getItemCount();
        when(mMockState.isPreLayout()).thenReturn(true);

        mFlowLayoutManager.onLayoutChildren(mMockRecycler, mMockState);

        verify(mMockRecycler, never()).getViewForPosition(anyInt());
    }

    @Test
    public void testScrollVerticallyBy_whenDyZero_returnsZero() {
        assertThat(mFlowLayoutManager.scrollVerticallyBy(0, mMockRecycler, mMockState))
                .isEqualTo(0);
    }

    @Test
    public void testScrollVerticallyBy_whenItemCountZero_returnsZero() {
        doReturn(0).when(mFlowLayoutManager).getItemCount();
        assertThat(mFlowLayoutManager.scrollVerticallyBy(100, mMockRecycler, mMockState))
                .isEqualTo(0);
    }

    @Test
    public void testScrollVerticallyBy_whenEmptyList_returnsZero() {
        doReturn(0).when(mFlowLayoutManager).getItemCount();
        assertThat(mFlowLayoutManager.scrollVerticallyBy(50, mMockRecycler, mMockState))
                .isEqualTo(0);
    }
}
