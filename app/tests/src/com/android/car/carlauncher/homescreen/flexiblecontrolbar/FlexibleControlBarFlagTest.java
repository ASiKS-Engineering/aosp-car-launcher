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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.View;
import android.view.ViewGroup;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.CarLauncher;
import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.WidgetHostActivity;
import com.android.car.carlauncher.widgets.host.HomeCardViewHolder;
import com.android.car.carlauncher.widgets.host.WidgetHostAdapter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented unit test to verify that the flexible_control_bar feature flag
 * successfully gates view inflation/fragment injection inside the Launcher's bottom slot.
 */
@RunWith(AndroidJUnit4.class)
public final class FlexibleControlBarFlagTest {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testViewLoadedWhenFlagEnabled() {
        try (ActivityScenario<CarLauncher> scenario = ActivityScenario.launch(CarLauncher.class)) {
            scenario.onActivity(activity -> {
                ViewGroup bottomCardContainer = activity.findViewById(R.id.bottom_card);
                assertNotNull("bottom_card container should exist", bottomCardContainer);
                View controlBar = bottomCardContainer.findViewById(R.id.adaptive_control_bar);
                assertNotNull("AdaptiveControlBar should be loaded in bottom_card slot",
                        controlBar);
                assertTrue("Loaded view must be an instance of AdaptiveControlBar",
                        controlBar instanceof AdaptiveControlBar);
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testLegacyCardsLoadedWhenFlagDisabled() {
        try (ActivityScenario<CarLauncher> scenario = ActivityScenario.launch(CarLauncher.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull(
                        "Legacy fragment must be loaded in bottom_card when flag is disabled",
                        fragment);
            });
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testViewLoadedInWidgetHostWhenFlagEnabled() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                assertNotNull("RecyclerView should exist", recyclerView);
                // Force layout to bind views
                recyclerView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                recyclerView.layout(0, 0, 1000, 1000);

                WidgetHostAdapter adapter = (WidgetHostAdapter) recyclerView.getAdapter();
                assertNotNull("Adapter should exist", adapter);

                for (int i = 0; i < adapter.getItemCount(); i++) {
                    if (adapter.getItemViewType(i) == WidgetHostAdapter.TYPE_HOME_CARD) {
                        RecyclerView.ViewHolder holder = recyclerView
                                .findViewHolderForAdapterPosition(i);
                        if (holder instanceof HomeCardViewHolder) {
                            View controlBar = holder.itemView
                                    .findViewById(R.id.adaptive_control_bar);
                            assertNotNull("AdaptiveControlBar should be loaded in ViewHolder",
                                    controlBar);
                            assertTrue(controlBar instanceof AdaptiveControlBar);
                            return;
                        }
                    }
                }
                fail("HomeCardViewHolder containing AdaptiveControlBar not found");
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testLegacyCardsLoadedInWidgetHostWhenFlagDisabled() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                // Force layout to bind views
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                assertNotNull("RecyclerView should exist", recyclerView);
                recyclerView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                recyclerView.layout(0, 0, 1000, 1000);

                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Legacy fragment must be loaded in WidgetHost", fragment);
            });
        }
    }
}
