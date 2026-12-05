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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import android.content.Context;
import android.content.res.Configuration;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class HomeCardViewHolderTest {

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
        View view = LayoutInflater.from(context)
                .inflate(R.layout.control_bar_container, null, false);
        view.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testConstructor_flexibleControlBarDisabled_setsRecyclableToFalse() {
        View itemView = inflateItemView();
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        assertEquals(Flags.flexibleControlBar(), holder.isRecyclable());
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testConstructor_flexibleControlBarEnabled_keepsRecyclableTrue() {
        View itemView = inflateItemView();
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        assertTrue(holder.isRecyclable());
    }

    @Test
    public void testInitializedState() {
        View itemView = inflateItemView();
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        assertFalse(holder.isInitialized());
        holder.setInitialized(true);
        assertTrue(holder.isInitialized());
    }

    @Test
    public void testBind_setsUpOverlayAndListeners() {
        View itemView = inflateItemView();
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, -1, -1);
        WidgetInteractionListener interactionListener = mock(WidgetInteractionListener.class);
        OverlayViewHolder.OverlayStateListener overlayListener =
                mock(OverlayViewHolder.OverlayStateListener.class);

        holder.bind(homeCardItem, /* showOverlay= */ true, interactionListener, overlayListener);

        View overlayCard = itemView.findViewById(R.id.widget_overlay);
        assertNotNull(overlayCard);
        assertEquals(View.VISIBLE, overlayCard.getVisibility());

        assertNull(itemView.findViewById(R.id.widget_remove_button));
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
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, -1, -1);

        holder.bind(homeCardItem, /* showOverlay= */ true, null,
                mock(OverlayViewHolder.OverlayStateListener.class));

        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_left).getVisibility());
        assertEquals(View.VISIBLE,
                itemView.findViewById(R.id.resize_handle_right).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_top).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_bottom).getVisibility());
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
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, -1, -1);

        holder.bind(homeCardItem, /* showOverlay= */ true, null,
                mock(OverlayViewHolder.OverlayStateListener.class));

        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_left).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_right).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_top).getVisibility());
        assertEquals(View.VISIBLE,
                itemView.findViewById(R.id.resize_handle_bottom).getVisibility());
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_resizingDisabled_hidesAllHandles() {
        View itemView = inflateItemView();
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, -1, -1);

        holder.bind(homeCardItem, /* showOverlay= */ true, null,
                mock(OverlayViewHolder.OverlayStateListener.class));

        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_left).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_right).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_top).getVisibility());
        assertEquals(View.GONE, itemView.findViewById(R.id.resize_handle_bottom).getVisibility());
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_appliesCustomWidth_inLandscape() {
        Configuration config = new Configuration(mContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_LANDSCAPE;
        Context landscapeContext = new ContextThemeWrapper(
                mContext.createConfigurationContext(config),
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(landscapeContext);

        View itemView = inflateItemView(landscapeContext);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, 500, -1);

        holder.bind(homeCardItem, /* showOverlay= */ false, null,
                mock(OverlayViewHolder.OverlayStateListener.class));

        assertEquals(500, itemView.getLayoutParams().width);
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, itemView.getLayoutParams().height);
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testBind_appliesCustomHeight_inPortrait() {
        Configuration config = new Configuration(mContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_PORTRAIT;
        Context portraitContext = new ContextThemeWrapper(
                mContext.createConfigurationContext(config),
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(portraitContext);

        View itemView = inflateItemView(portraitContext);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);
        WidgetItem.HomeCardItem homeCardItem = new WidgetItem.HomeCardItem(false, -1, 400);

        holder.bind(homeCardItem, /* showOverlay= */ false, null,
                mock(OverlayViewHolder.OverlayStateListener.class));

        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, itemView.getLayoutParams().width);
        assertEquals(400, itemView.getLayoutParams().height);
    }
}
