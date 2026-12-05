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

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import android.content.Context;
import android.content.res.Configuration;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;


@RunWith(AndroidJUnit4.class)
public final class WidgetHostAdapterTest {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private Context mContext;
    @Mock
    private HomeCardManager mMockHomeCardManager;
    @Mock
    private WidgetInteractionListener mMockInteractionListener;

    private WidgetHostAdapter mAdapter;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        Context appContext = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(appContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_LANDSCAPE;
        Context limitContext = appContext.createConfigurationContext(config);
        mContext = new ContextThemeWrapper(limitContext,
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
        mAdapter = new WidgetHostAdapter(mContext, mMockHomeCardManager);
        mAdapter.setInteractionListener(mMockInteractionListener);
    }

    @Test
    public void testSetItems_updatesCurrentList() {
        List<WidgetItem> list = List.of(new WidgetItem.HomeCardItem());
        mAdapter.setItems(list);
        assertThat(mAdapter.getCurrentList()).isEqualTo(list);
    }

    @Test
    public void testGetItemCount_andItemViewTypes() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem();
        WidgetItem widget1 = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        WidgetItem widget2 = new WidgetItem.AppWidgetItem("config_2", 34, new View(mContext));

        List<WidgetItem> list = Arrays.asList(homeCard, widget1, widget2);
        mAdapter.setItems(list);

        assertThat(mAdapter.getItemCount()).isEqualTo(3);
        assertThat(mAdapter.getItemViewType(0)).isEqualTo(0); // TYPE_HOME_CARD
        assertThat(mAdapter.getItemViewType(1)).isEqualTo(1); // TYPE_WIDGET
        assertThat(mAdapter.getItemViewType(2)).isEqualTo(1); // TYPE_WIDGET
    }

    @Test
    public void testOnCreateViewHolder_inflatesCorrectLayouts() {
        FrameLayout parent = new FrameLayout(mContext);

        // Verify Home Card ViewHolder inflation
        RecyclerView.ViewHolder homeHolder = mAdapter.onCreateViewHolder(parent, 0);
        assertThat(homeHolder).isInstanceOf(HomeCardViewHolder.class);
        View controlBarArea = homeHolder.itemView.findViewById(R.id.control_bar_area);
        assertThat(controlBarArea).isNotNull();

        // Verify Widget ViewHolder inflation
        RecyclerView.ViewHolder widgetHolder = mAdapter.onCreateViewHolder(parent, 1);
        assertThat(widgetHolder).isInstanceOf(WidgetViewHolder.class);
        assertThat(widgetHolder.itemView)
                .isInstanceOf(androidx.constraintlayout.widget.ConstraintLayout.class);
    }

    @Test
    public void testOnBindViewHolder_bindsWidgetView() {
        View widgetView = new View(mContext);
        WidgetItem widgetItem = new WidgetItem.AppWidgetItem("config_1", 12, widgetView);

        mAdapter.setItems(Collections.singletonList(widgetItem));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);
        assertThat(widgetContainer.getChildCount()).isEqualTo(1);
        assertThat(widgetContainer.getChildAt(0)).isEqualTo(widgetView);
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testOnViewAttachedToWindow_bindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        HomeCardViewHolder holder = new HomeCardViewHolder(container);
        assertThat(holder.isInitialized()).isFalse();

        mAdapter.onViewAttachedToWindow(holder);

        assertThat(holder.isInitialized()).isTrue();
        verify(mMockHomeCardManager).bindContainer(container);
    }

    @Test
    public void testOnViewAttachedToWindow_ignoresNonHomeCardViewHolders() {
        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onViewAttachedToWindow(holder);

        verify(mMockHomeCardManager, never()).bindContainer(any());
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testOnViewDetachedFromWindow_unbindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        HomeCardViewHolder holder = new HomeCardViewHolder(container);
        holder.setInitialized(true);

        mAdapter.onViewDetachedFromWindow(holder);

        assertThat(holder.isInitialized()).isFalse();
        verify(mMockHomeCardManager).unbindContainer();
    }

    @Test
    public void testOnViewDetachedFromWindow_ignoresNonHomeCardViewHolders() {
        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onViewDetachedFromWindow(holder);

        verify(mMockHomeCardManager, never()).unbindContainer();
    }

    @Test
    public void testGetItemViewType_returnsAddWidgetButton() {
        WidgetItem addButton = new WidgetItem.AddWidgetButtonItem();
        mAdapter.setItems(Collections.singletonList(addButton));

        assertThat(mAdapter.getItemViewType(0)).isEqualTo(2); // TYPE_ADD_WIDGET_BUTTON
    }

    @Test
    public void testOnCreateViewHolder_inflatesAddWidgetButton() {
        FrameLayout parent = new FrameLayout(mContext);

        RecyclerView.ViewHolder holder = mAdapter.onCreateViewHolder(parent, 2);
        // TYPE_ADD_WIDGET_BUTTON
        assertThat(holder).isInstanceOf(AddWidgetViewHolder.class);
    }

    @Test
    public void testOnBindViewHolder_bindsAddWidgetButtonClick() {
        WidgetItem addButton = new WidgetItem.AddWidgetButtonItem();
        mAdapter.setItems(Collections.singletonList(addButton));

        FrameLayout itemView = new FrameLayout(mContext);
        AddWidgetViewHolder holder = new AddWidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Perform click on the item view
        itemView.performClick();

        // Verify that the listener was triggered
        verify(mMockInteractionListener).onAddWidgetClicked();
    }



    @Test
    public void testActivateOverlay_updatesCurrentList() {
        View widgetView = new View(mContext);
        WidgetItem widgetItem = new WidgetItem.AppWidgetItem("config_1", 12, widgetView);
        mAdapter.setItems(Collections.singletonList(widgetItem));

        mAdapter.activateOverlay(0);

        List<WidgetItem> currentList = mAdapter.getCurrentList();
        assertThat(currentList).hasSize(1);
        assertThat(currentList.get(0)).isInstanceOf(WidgetItem.AppWidgetItem.class);
        assertThat(((WidgetItem.AppWidgetItem) currentList.get(0)).showOverlay()).isTrue();
    }

    @Test
    public void testActivateOverlay_dismissesPreviousOverlay() {
        WidgetItem widget1 = new WidgetItem.AppWidgetItem(
                "config_1", 12, new View(mContext), true, -1, -1); // Active
        WidgetItem widget2 = new WidgetItem.AppWidgetItem(
                "config_2", 34, new View(mContext), false, -1, -1); // Inactive
        mAdapter.setItems(Arrays.asList(widget1, widget2));

        // Activate overlay on widget2 (position 1)
        mAdapter.activateOverlay(1);

        List<WidgetItem> currentList = mAdapter.getCurrentList();
        assertThat(currentList).hasSize(2);

        // Widget1 should be inactive
        assertThat(currentList.get(0)).isInstanceOf(WidgetItem.AppWidgetItem.class);
        assertThat(((WidgetItem.AppWidgetItem) currentList.get(0)).showOverlay()).isFalse();

        // Widget2 should be active
        assertThat(currentList.get(1)).isInstanceOf(WidgetItem.AppWidgetItem.class);
        assertThat(((WidgetItem.AppWidgetItem) currentList.get(1)).showOverlay()).isTrue();
    }

    @Test
    public void testSetItems_toggleOverlay_producesToggleOverlayPayload() {
        // Arrange
        View widgetView = new View(mContext);
        WidgetItem widget1 = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, false, -1, -1);
        mAdapter.setItems(Collections.singletonList(widget1));

        // Register observer to capture payloads
        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        // Act: Update the item to toggle showOverlay to true
        WidgetItem widget1WithOverlay =
                new WidgetItem.AppWidgetItem("config_1", 12, widgetView, true, -1, -1);
        mAdapter.setItems(Collections.singletonList(widget1WithOverlay));

        // Assert: Verify onItemRangeChanged was called with PAYLOAD_TOGGLE_OVERLAY
        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY));

        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }

    @Test
    public void testSetItems_preservesHomeCardOverlayState() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true, -1, -1); // Active overlay
        WidgetItem widget = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        mAdapter.setItems(Arrays.asList(homeCard, widget));

        // New list from controller (without overlay state)
        WidgetItem newHomeCard = new WidgetItem.HomeCardItem(false, -1, -1);
        WidgetItem newWidget = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        List<WidgetItem> newList = Arrays.asList(newHomeCard, newWidget);

        mAdapter.setItems(newList);

        // Verify that the list has HomeCard overlay active
        List<WidgetItem> currentList = mAdapter.getCurrentList();
        assertThat(currentList).hasSize(2);
        assertThat(currentList.get(0)).isInstanceOf(WidgetItem.HomeCardItem.class);
        assertThat(((WidgetItem.HomeCardItem) currentList.get(0)).showOverlay()).isTrue();
        assertThat(currentList.get(1)).isInstanceOf(WidgetItem.AppWidgetItem.class);
        assertThat(((WidgetItem.AppWidgetItem) currentList.get(1)).showOverlay()).isFalse();
    }

    @Test
    public void testOnBindViewHolder_bindsHomeCardViewHolder_listeners() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true, -1, -1); // showOverlay = true
        mAdapter.setItems(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        itemView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Verify overlay is visible
        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertThat(overlay.getVisibility()).isEqualTo(View.VISIBLE);
    }

    @Test
    public void testHomeCardOverlayClick_dismissesOverlay() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true, -1, -1); // Active overlay
        mAdapter.setItems(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        itemView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertThat(overlay).isNotNull();
        assertThat(overlay.getVisibility()).isEqualTo(View.VISIBLE);

        // Click on overlay to dismiss
        overlay.performClick();

        // Verify updated list (with showOverlay=false)
        List<WidgetItem> currentList = mAdapter.getCurrentList();
        assertThat(currentList).hasSize(1);
        assertThat(currentList.get(0)).isInstanceOf(WidgetItem.HomeCardItem.class);
        assertThat(((WidgetItem.HomeCardItem) currentList.get(0)).showOverlay()).isFalse();
    }

    @Test
    public void testHomeCardOverlay_hasCorrectSizeAfterLayout() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true, -1, -1); // showOverlay = true
        mAdapter.setItems(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        itemView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Force layout
        itemView.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        itemView.layout(0, 0, 1000, 1000);

        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertThat(overlay).isNotNull();
        assertThat(overlay.getVisibility()).isEqualTo(View.VISIBLE);
        assertThat(overlay.getWidth()).isEqualTo(1000);
        assertThat(overlay.getHeight()).isEqualTo(1000);
    }

    @Test
    public void testOnItemMoved_shiftsItemsCorrectly() {
        WidgetItem item0 = new WidgetItem.HomeCardItem();
        WidgetItem item1 = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        WidgetItem item2 = new WidgetItem.AppWidgetItem("config_2", 34, new View(mContext));
        List<WidgetItem> originalList = Arrays.asList(item0, item1, item2);
        mAdapter.setItems(originalList);

        // Move item from 0 to 2
        mAdapter.onItemMoved(0, 2);

        // Expected list: item1, item2, item0
        assertThat(mAdapter.getCurrentList()).containsExactly(item1, item2, item0).inOrder();
    }

    @Test
    public void testOnItemMoved_moveBack_shiftsItemsCorrectly() {
        WidgetItem item0 = new WidgetItem.HomeCardItem();
        WidgetItem item1 = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        WidgetItem item2 = new WidgetItem.AppWidgetItem("config_2", 34, new View(mContext));
        List<WidgetItem> originalList = Arrays.asList(item0, item1, item2);
        mAdapter.setItems(originalList);

        // Move item from 2 to 0
        mAdapter.onItemMoved(2, 0);

        // Expected list: item2, item0, item1
        assertThat(mAdapter.getCurrentList()).containsExactly(item2, item0, item1).inOrder();
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testOnViewAttached_flexibleControlBar_doesNotBindHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.flexible_control_bar_container, itemView);

        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onViewAttachedToWindow(holder);

        verify(mMockHomeCardManager, never()).bindContainer(any());
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testOnViewDetached_flexibleControlBar_doesNotUnbindHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.flexible_control_bar_container, itemView);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onViewDetachedFromWindow(holder);

        verify(mMockHomeCardManager, never()).unbindContainer();
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testOnViewRecycled_withFlexibleControlBarEnabled_unbindsViewHolder() {
        HomeCardViewHolder mockHolder = org.mockito.Mockito.mock(HomeCardViewHolder.class);

        mAdapter.onViewRecycled(mockHolder);

        verify(mockHolder).unbind();
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnBindViewHolder_payloadResize_homeCardViewHolder_callsUpdateSize() {
        HomeCardViewHolder mockHolder = mock(HomeCardViewHolder.class);
        WidgetItem.HomeCardItem homeCard = new WidgetItem.HomeCardItem(false, 400, 300);
        mAdapter.setItems(Collections.singletonList(homeCard));

        mAdapter.onBindViewHolder(mockHolder, 0,
                Collections.singletonList(WidgetHostAdapter.PAYLOAD_RESIZE));

        verify(mockHolder).updateSize(homeCard);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnBindViewHolder_payloadListWithResize_homeCard_updates() {
        HomeCardViewHolder mockHolder = mock(HomeCardViewHolder.class);
        WidgetItem.HomeCardItem homeCard = new WidgetItem.HomeCardItem(true, 400, 300);
        mAdapter.setItems(Collections.singletonList(homeCard));

        List<Object> payloads = List.of(
                List.of(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY,
                        WidgetHostAdapter.PAYLOAD_RESIZE));
        mAdapter.onBindViewHolder(mockHolder, 0, payloads);

        verify(mockHolder).updateOverlayState(eq(true), any());
        verify(mockHolder).updateSize(homeCard);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnBindViewHolder_payloadResize_widgetViewHolder_callsUpdateSize() {
        WidgetViewHolder mockHolder = mock(WidgetViewHolder.class);
        View widgetView = new View(mContext);
        WidgetItem.AppWidgetItem appWidget = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, false, 400, 300);
        mAdapter.setItems(Collections.singletonList(appWidget));

        mAdapter.onBindViewHolder(mockHolder, 0,
                Collections.singletonList(WidgetHostAdapter.PAYLOAD_RESIZE));

        verify(mockHolder).updateSize(appWidget);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnBindViewHolder_payloadListWithResize_widget_updates() {
        WidgetViewHolder mockHolder = mock(WidgetViewHolder.class);
        View widgetView = new View(mContext);
        WidgetItem.AppWidgetItem appWidget = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, true, 400, 300);
        mAdapter.setItems(Collections.singletonList(appWidget));

        List<Object> payloads = List.of(
                List.of(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY,
                        WidgetHostAdapter.PAYLOAD_RESIZE));
        mAdapter.onBindViewHolder(mockHolder, 0, payloads);

        verify(mockHolder).updateOverlayState(eq(true), eq(appWidget), any());
        verify(mockHolder).updateSize(appWidget);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testSetItems_appWidgetItem_sizeChange_producesResizePayload() {
        View widgetView = new View(mContext);
        WidgetItem widget1 = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, false, 300, 200);
        mAdapter.setItems(Collections.singletonList(widget1));

        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        WidgetItem widget1Resized = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, false, 400, 200);
        mAdapter.setItems(Collections.singletonList(widget1Resized));

        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(WidgetHostAdapter.PAYLOAD_RESIZE));
        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testSetItems_appWidgetItem_sizeAndOverlayChange_producesListPayload() {
        View widgetView = new View(mContext);
        WidgetItem widget1 = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, false, 300, 200);
        mAdapter.setItems(Collections.singletonList(widget1));

        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        WidgetItem widget1Updated = new WidgetItem.AppWidgetItem(
                "config_1", 12, widgetView, true, 400, 200);
        mAdapter.setItems(Collections.singletonList(widget1Updated));

        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(List.of(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY,
                        WidgetHostAdapter.PAYLOAD_RESIZE)));
        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testSetItems_homeCardItem_sizeChange_producesResizePayload() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(false, 300, 200);
        mAdapter.setItems(Collections.singletonList(homeCard));

        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        WidgetItem homeCardResized = new WidgetItem.HomeCardItem(false, 400, 200);
        mAdapter.setItems(Collections.singletonList(homeCardResized));

        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(WidgetHostAdapter.PAYLOAD_RESIZE));
        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testSetItems_homeCardItem_sizeAndOverlayChange_producesListPayload() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(false, 300, 200);
        mAdapter.setItems(Collections.singletonList(homeCard));

        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        WidgetItem homeCardUpdated = new WidgetItem.HomeCardItem(true, 400, 200);
        mAdapter.setItems(Collections.singletonList(homeCardUpdated));

        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(List.of(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY,
                        WidgetHostAdapter.PAYLOAD_RESIZE)));
        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }

    @Test
    public void testSetItems_homeCardItem_overlayChange_producesToggleOverlayPayload() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(false, 300, 200);
        mAdapter.setItems(Collections.singletonList(homeCard));

        RecyclerView.AdapterDataObserver mockObserver =
                mock(RecyclerView.AdapterDataObserver.class);
        mAdapter.registerAdapterDataObserver(mockObserver);

        WidgetItem homeCardUpdated = new WidgetItem.HomeCardItem(true, 300, 200);
        mAdapter.setItems(Collections.singletonList(homeCardUpdated));

        verify(mockObserver).onItemRangeChanged(
                eq(0), eq(1), eq(WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY));
        mAdapter.unregisterAdapterDataObserver(mockObserver);
    }
}
