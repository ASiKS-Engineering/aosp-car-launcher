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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetProviderInfo;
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

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link WidgetViewHolder} binding and view-hierarchy safety logic.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetViewHolderTest {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private Context mContext;

    @Before
    public void setUp() {
        Context appContext = ApplicationProvider.getApplicationContext();
        mContext = new ContextThemeWrapper(appContext,
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
    }

    private View inflateItemView() {
        return inflateItemView(mContext);
    }

    private View inflateItemView(Context context) {
        return LayoutInflater.from(context).inflate(R.layout.widget_container_item, null, false);
    }

    @Test
    public void testConstructor_succeeds() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        assertThat(holder.itemView).isSameInstanceAs(itemView);
    }

    @Test
    public void testBind_addsWidgetViewToContainer() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        View widgetView = new View(mContext);
        WidgetItem.AppWidgetItem appWidget = new WidgetItem.AppWidgetItem("config", 1, widgetView);

        holder.bind(appWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);
        assertThat(widgetContainer.getChildCount()).isEqualTo(1);
        assertThat(widgetContainer.getChildAt(0)).isSameInstanceAs(widgetView);
        assertThat(widgetView.getParent()).isSameInstanceAs(widgetContainer);
    }

    @Test
    public void testBind_removesPreviousWidgetViewsFromContainer() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);

        View oldWidget = new View(mContext);
        WidgetItem.AppWidgetItem oldAppWidget =
                new WidgetItem.AppWidgetItem("config1", 1, oldWidget);
        holder.bind(oldAppWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        View newWidget = new View(mContext);
        WidgetItem.AppWidgetItem newAppWidget =
                new WidgetItem.AppWidgetItem("config2", 2, newWidget);
        holder.bind(newAppWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        assertThat(widgetContainer.getChildCount()).isEqualTo(1);
        assertThat(widgetContainer.getChildAt(0)).isSameInstanceAs(newWidget);
        assertThat(oldWidget.getParent()).isNull();
    }

    @Test
    public void testBind_detachesWidgetViewFromPreviousParent() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);

        FrameLayout previousParent = new FrameLayout(mContext);
        View widgetView = new View(mContext);
        previousParent.addView(widgetView);
        WidgetItem.AppWidgetItem appWidget = new WidgetItem.AppWidgetItem("config", 1, widgetView);

        holder.bind(appWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        // Verify it was detached from previous parent
        assertThat(previousParent.getChildCount()).isEqualTo(0);

        // Verify it was attached to the widget container
        assertThat(widgetContainer.getChildCount()).isEqualTo(1);
        assertThat(widgetContainer.getChildAt(0)).isSameInstanceAs(widgetView);
    }

    @Test
    public void testBind_withAppWidgetItem_configuresOverlayAndListeners() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        View widgetView = new View(mContext);
        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, widgetView);
        WidgetInteractionListener interactionListener = mock(WidgetInteractionListener.class);
        WidgetViewHolder.OverlayStateListener overlayListener =
                mock(WidgetViewHolder.OverlayStateListener.class);

        holder.bind(appWidget, /* showOverlay= */ true, interactionListener, overlayListener);

        // Overlay should be visible
        View overlayContainer = itemView.findViewById(R.id.widget_overlay);
        assertThat(overlayContainer.getVisibility()).isEqualTo(View.VISIBLE);

        // Click on remove button -> onRemoveWidgetClicked
        View removeButton = itemView.findViewById(R.id.widget_remove_button);
        removeButton.performClick();
        verify(interactionListener).onRemoveWidgetClicked("config_123");

        // Click on overlay container -> onOverlayDismissed
        overlayContainer.performClick();
        verify(overlayListener).onOverlayDismissed();
    }

    @Test
    public void testBind_clickAddButton_triggersOverlayDismissedAndAddWidgetClicked() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        View widgetView = new View(mContext);
        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, widgetView);
        WidgetInteractionListener interactionListener = mock(WidgetInteractionListener.class);
        WidgetViewHolder.OverlayStateListener overlayListener =
                mock(WidgetViewHolder.OverlayStateListener.class);

        holder.bind(appWidget, /* showRemoveOverlay= */ true, interactionListener, overlayListener);

        View addButton = itemView.findViewById(R.id.widget_add_button);
        addButton.performClick();

        verify(overlayListener).onOverlayDismissed();
        verify(interactionListener).onAddWidgetClicked();
    }

    @Test
    public void testUnbind_removesLayoutChangeListener() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);
        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);

        holder.bind(appWidget, /* showOverlay= */ false, null,
                mock(WidgetViewHolder.OverlayStateListener.class));

        holder.unbind();

        verify(mockHostView, never()).bind(anyInt(), anyInt(), anyInt(), anyInt());
    }

    @Test
    public void testBind_removesPreviousLayoutChangeListener() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        CarAppWidgetHostView mockHostView1 = mock(CarAppWidgetHostView.class);
        WidgetItem.AppWidgetItem appWidget1 =
                new WidgetItem.AppWidgetItem("config_1", 1, mockHostView1);

        CarAppWidgetHostView mockHostView2 = mock(CarAppWidgetHostView.class);
        WidgetItem.AppWidgetItem appWidget2 =
                new WidgetItem.AppWidgetItem("config_2", 2, mockHostView2);

        holder.bind(appWidget1, false, null, mock(WidgetViewHolder.OverlayStateListener.class));
        holder.bind(appWidget2, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        verify(mockHostView1, never()).bind(anyInt(), anyInt(), anyInt(), anyInt());
    }

    @Test
    public void testBind_updatesWidgetContainerHeightFromHostView() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);
        widgetContainer.layout(0, 0, 300, 300);

        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);
        when(mockHostView.getWidgetHeight()).thenReturn(500);

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);
        holder.bind(appWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        assertThat(widgetContainer.getLayoutParams().height).isEqualTo(500);
    }

    @Test
    public void testBind_onLayoutChange_postsRequestLayoutWhenMeasuredHeightIsZero() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);

        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);
        when(mockHostView.getWidgetHeight()).thenReturn(400);
        when(mockHostView.getLayoutParams())
                .thenReturn(new FrameLayout.LayoutParams(300, 400));

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);
        holder.bind(appWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        // Trigger layout change pass with height = 0
        widgetContainer.layout(0, 0, 300, 0);

        verify(mockHostView).bind(300, 0, -1, -1);
        assertThat(widgetContainer.getLayoutParams().height).isEqualTo(400);
    }

    @Test
    public void testBind_callsBindWithCustomSizes() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);
        widgetContainer.layout(0, 0, 300, 300);

        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);
        when(mockHostView.getWidgetHeight()).thenReturn(500);
        when(mockHostView.getWidgetWidth()).thenReturn(300);

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView, 400, 350);
        holder.bind(appWidget, false, null, mock(WidgetViewHolder.OverlayStateListener.class));

        verify(mockHostView).bind(300, 300, 400, 350);
        assertThat(widgetContainer.getLayoutParams().height).isEqualTo(500);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_resizingEnabled_landscape_showsHorizontalHandles() {
        Configuration config = new Configuration(mContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_LANDSCAPE;
        Context landscapeContext = new ContextThemeWrapper(
                mContext.createConfigurationContext(config),
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(landscapeContext);

        View itemView = inflateItemView(landscapeContext);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 200;
        info.minHeight = 200;
        when(mockHostView.getAppWidgetInfo()).thenReturn(info);

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);

        holder.bind(appWidget, /* showOverlay= */ true, null,
                mock(WidgetViewHolder.OverlayStateListener.class));

        assertThat(itemView.findViewById(R.id.resize_handle_left).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_right).getVisibility())
                .isEqualTo(View.VISIBLE);
        assertThat(itemView.findViewById(R.id.resize_handle_top).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_bottom).getVisibility())
                .isEqualTo(View.GONE);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_resizingEnabled_portrait_showsVerticalHandles() {
        Configuration config = new Configuration(mContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_PORTRAIT;
        Context portraitContext = new ContextThemeWrapper(
                mContext.createConfigurationContext(config),
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(portraitContext);

        View itemView = inflateItemView(portraitContext);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 200;
        info.minHeight = 200;
        when(mockHostView.getAppWidgetInfo()).thenReturn(info);

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);

        holder.bind(appWidget, /* showOverlay= */ true, null,
                mock(WidgetViewHolder.OverlayStateListener.class));

        assertThat(itemView.findViewById(R.id.resize_handle_left).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_right).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_top).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_bottom).getVisibility())
                .isEqualTo(View.VISIBLE);
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_resizingDisabled_hidesAllHandles() {
        View itemView = inflateItemView();
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        CarAppWidgetHostView mockHostView = mock(CarAppWidgetHostView.class);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        when(mockHostView.getAppWidgetInfo()).thenReturn(info);

        WidgetItem.AppWidgetItem appWidget =
                new WidgetItem.AppWidgetItem("config_123", 1, mockHostView);

        holder.bind(appWidget, /* showOverlay= */ true, null,
                mock(WidgetViewHolder.OverlayStateListener.class));

        assertThat(itemView.findViewById(R.id.resize_handle_left).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_right).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_top).getVisibility())
                .isEqualTo(View.GONE);
        assertThat(itemView.findViewById(R.id.resize_handle_bottom).getVisibility())
                .isEqualTo(View.GONE);
    }
}
