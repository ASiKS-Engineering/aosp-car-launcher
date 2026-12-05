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

package com.android.car.carlauncher.homescreen;

import static com.google.common.truth.Truth.assertThat;

import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import android.car.Car;
import android.car.media.CarMediaManager;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.WidgetHostActivity;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

@RunWith(AndroidJUnit4.class)
public final class HomeCardManagerTest extends AbstractExtendedMockitoTestCase {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Mock
    private Car mMockCar;
    @Mock
    private CarMediaManager mMockCarMediaManager;

    @Override
    protected void onSessionBuilder(@NonNull CustomMockitoSessionBuilder builder) {
        builder.mockStatic(Car.class);
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        when(Car.createCar(any())).thenReturn(mMockCar);
        when(mMockCar.getCarManager(Car.CAR_MEDIA_SERVICE)).thenReturn(mMockCarMediaManager);
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testInitialize_withFlexibleControlBarDisabled_loadsLegacyCardsAndShowsContainers() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                // Force RecyclerView layout to bind and attach the Media Card view
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                assertNotNull("RecyclerView should exist", recyclerView);
                recyclerView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                recyclerView.layout(0, 0, 1000, 1000);

                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Legacy fragment must be loaded in bottom_card when flag is disabled",
                        fragment);

                View bottomCard = activity.findViewById(R.id.bottom_card);
                assertNotNull("bottom_card View should exist after layout", bottomCard);
                assertThat(bottomCard.getVisibility()).isEqualTo(View.VISIBLE);
            });
        }
    }
}
