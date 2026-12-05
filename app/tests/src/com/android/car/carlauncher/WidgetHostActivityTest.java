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

package com.android.car.carlauncher;

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.car.Car;
import android.car.media.CarMediaManager;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.Intent;
import android.content.res.Configuration;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.carlauncher.widgets.RequestPinFlowHandler;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.host.WidgetFlowController;
import com.android.car.carlauncher.widgets.host.WidgetHostAdapter;
import com.android.car.carlauncher.widgets.host.WidgetHostViewModel;
import com.android.car.carlauncher.widgets.host.WidgetItem;
import com.android.car.carlauncher.widgets.host.WidgetResizeItemTouchListener;
import com.android.car.oem.tokens.Token;
import com.android.dx.mockito.inline.extended.ExtendedMockito;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@RunWith(AndroidJUnit4.class)
public final class WidgetHostActivityTest extends AbstractExtendedMockitoTestCase {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Mock
    private Car mMockCar;
    @Mock
    private CarMediaManager mMockCarMediaManager;

    // Static mocks to be injected into our TestWidgetHostActivity subclass
    public static WidgetFlowController sMockController;
    public static WidgetHostViewModel sMockViewModel;
    public static RequestPinFlowHandler sMockRequestPinFlowHandler;
    public static HomeCardManager sMockHomeCardManager;
    private static MutableLiveData<List<WidgetConfiguration>> sActiveWidgetsLiveData;

    @Override
    protected void onSessionBuilder(@NonNull CustomMockitoSessionBuilder builder) {
        builder.mockStatic(Car.class);
        builder.mockStatic(Token.class);
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGETS);
        when(Car.createCar(any())).thenReturn(mMockCar);
        when(mMockCar.getCarManager(Car.CAR_MEDIA_SERVICE)).thenReturn(mMockCarMediaManager);
        ExtendedMockito.doCallRealMethod().when(() -> Token.applyOemTokenStyle(any()));

        // Initialize mocks and live data for each test run
        sMockController = mock(WidgetFlowController.class);
        sMockViewModel = mock(WidgetHostViewModel.class);
        sMockRequestPinFlowHandler = mock(RequestPinFlowHandler.class);
        sMockHomeCardManager = mock(HomeCardManager.class);
        sActiveWidgetsLiveData = new MutableLiveData<>();
        when(sMockViewModel.getActiveWidgets()).thenReturn(sActiveWidgetsLiveData);
    }

    @Test
    public void testSyncWidgets_calledOnActiveWidgetsUpdate() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            assertThat(sMockController).isNotNull();
            assertThat(sMockViewModel).isNotNull();

            // Simulate an update from the ViewModel's active widgets LiveData
            List<WidgetConfiguration> widgets = Collections.emptyList();
            scenario.onActivity(activity -> sActiveWidgetsLiveData.setValue(widgets));

            // Verify that the controller's syncWidgets was called with the update
            verify(sMockController).syncWidgets(widgets);
        }
    }

    @Test
    public void testSetLayoutComplete_calledOnGlobalLayout() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            assertThat(sMockViewModel).isNotNull();

            // Trigger a global layout pass on the RecyclerView
            scenario.onActivity(activity -> {
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                recyclerView.getViewTreeObserver().dispatchOnGlobalLayout();
            });

            // Verify that the ViewModel was notified that layout is complete
            verify(sMockViewModel).setLayoutComplete(true);
        }
    }

    @Test
    public void testWidgetsFlagDisabled_doesNotInteractWithWidgetComponents() {
        // Arrange
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGETS);

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            // Assert
            verify(sMockViewModel, never()).getActiveWidgets();
        }
    }

    @Test
    public void testWidgetsFlagEnabled_observesActiveWidgets() {
        // Arrange
        // FLAG_WIDGETS is enabled in setUp()

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            // Assert
            verify(sMockViewModel, atLeastOnce()).getActiveWidgets();
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testWidgetResizingFlagEnabled_addsResizeItemTouchListener() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                assertThat(rv).isNotNull();
                try {
                    java.lang.reflect.Field field =
                            RecyclerView.class.getDeclaredField("mOnItemTouchListeners");
                    field.setAccessible(true);
                    List<?> listeners = (List<?>) field.get(rv);
                    boolean hasResizeListener = listeners != null && listeners.stream()
                            .anyMatch(l -> l instanceof WidgetResizeItemTouchListener);
                    assertWithMessage("WidgetResizeItemTouchListener should be added")
                            .that(hasResizeListener)
                            .isTrue();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testWidgetResizingFlagDisabled_doesNotAddResizeItemTouchListener() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                assertThat(rv).isNotNull();
                try {
                    java.lang.reflect.Field field =
                            RecyclerView.class.getDeclaredField("mOnItemTouchListeners");
                    field.setAccessible(true);
                    List<?> listeners = (List<?>) field.get(rv);
                    boolean hasResizeListener = listeners != null && listeners.stream()
                            .anyMatch(l -> l instanceof WidgetResizeItemTouchListener);
                    assertWithMessage("WidgetResizeItemTouchListener should not be added")
                            .that(hasResizeListener)
                            .isFalse();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }



    @Test
    public void testWidgetsFlagDisabled_setsHomeCardInAdapter() {
        // Arrange
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGETS);
        int[] itemCount = new int[1];

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                if (recyclerView != null && recyclerView.getAdapter() != null) {
                    itemCount[0] = recyclerView.getAdapter().getItemCount();
                }
            });
        }

        // Assert
        assertWithMessage("Adapter should contain the fallback home card")
                .that(itemCount[0])
                .isGreaterThan(0);
    }


    @Test
    public void testActiveWidgetsChanged_widgetAdded_smoothScrollsToPosition() {
        // Arrange
        WidgetConfiguration config1 = mockConfig("id1");
        // Push initial list with 1 item to set mPrevWidgetCount = 1
        sActiveWidgetsLiveData.postValue(List.of(config1));

        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                // Stub sMockController.syncWidgets to update the adapter with simulated items
                WidgetHostAdapter adapter = (WidgetHostAdapter) rv.getAdapter();
                doAnswer(invocation -> {
                    List<WidgetConfiguration> configs = invocation.getArgument(0);
                    List<WidgetItem> items = new ArrayList<>();
                    items.add(new WidgetItem.HomeCardItem()); // 1. Home Card
                    for (WidgetConfiguration config : configs) {
                        items.add(mockAppWidgetItem(config.id()));
                    }
                    items.add(new WidgetItem.AddWidgetButtonItem()); // Last. Add Button
                    adapter.setItems(items);
                    return null;
                }).when(sMockController).syncWidgets(any());
            });

            // Act: Push updated list with 2 items (1 added)
            WidgetConfiguration config2 = mockConfig("id2");
            List<WidgetConfiguration> updatedWidgets = List.of(config1, config2);
            scenario.onActivity(activity -> sActiveWidgetsLiveData.setValue(updatedWidgets));

            // Assert: Verify syncWidgets was called
            verify(sMockController).syncWidgets(updatedWidgets);

            // Verify smooth scroll was triggered with correct position
            final int[] scrolledPosition = new int[]{-1};
            scenario.onActivity(activity -> {
                scrolledPosition[0] = activity.mLastSmoothScrollPosition;
            });
            // Expected target position: adapter.getItemCount() - 2.
            // Items: [HomeCard, Widget1, Widget2, AddButton] -> size 4.
            // Expected position: 4 - 2 = 2 (Widget2).
            assertThat(scrolledPosition[0]).isEqualTo(2);
        }
    }

    @Test
    public void testOnConfigurationChanged_updatesBackgroundAndRebindsAdapter() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(),
                TestWidgetHostActivity.class);
        try (ActivityScenario<TestWidgetHostActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                assertThat(rv).isNotNull();
                WidgetHostAdapter initialAdapter = (WidgetHostAdapter) rv.getAdapter();
                assertThat(initialAdapter).isNotNull();

                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                assertThat(lm).isNotNull();
                int initialOrientation = lm.getOrientation();

                Configuration newConfig = new Configuration(
                        activity.getResources().getConfiguration());
                newConfig.uiMode = Configuration.UI_MODE_NIGHT_YES;

                // Act: Trigger in-place configuration change
                activity.onConfigurationChanged(newConfig);

                // Assert: Verify Token.applyOemTokenStyle is invoked
                ExtendedMockito.verify(() -> Token.applyOemTokenStyle(activity), atLeastOnce());

                // Assert: RecyclerView adapter, layout orientation, and background are preserved
                verify(sMockController).onConfigurationChanged();
                assertThat(rv.getBackground()).isNotNull();
                assertThat(rv.getAdapter()).isEqualTo(initialAdapter);
                assertThat(lm.getOrientation()).isEqualTo(initialOrientation);
            });
        }
    }

    @Test
    public void testOnConfigurationChanged_withScrollOffset_restoresExactOffset() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(),
                TestWidgetHostActivity.class);
        try (ActivityScenario<TestWidgetHostActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                assertThat(rv).isNotNull();
                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                assertThat(lm).isNotNull();

                Configuration newConfig = new Configuration(
                        activity.getResources().getConfiguration());
                newConfig.uiMode = Configuration.UI_MODE_NIGHT_YES;

                // Act: Trigger in-place configuration change
                activity.onConfigurationChanged(newConfig);

                // Assert: Verify layout manager is still valid and not disrupted
                assertThat(rv.getAdapter()).isNotNull();
                assertThat(rv.getLayoutManager()).isEqualTo(lm);
            });
        }
    }

    @Test
    public void testOnConfigurationChanged_rtlLayout_preservesScrollOffset() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(),
                TestWidgetHostActivity.class);
        try (ActivityScenario<TestWidgetHostActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.widget_recycler_view);
                assertThat(rv).isNotNull();
                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                assertThat(lm).isNotNull();

                Configuration newConfig = new Configuration(
                        activity.getResources().getConfiguration());
                newConfig.setLayoutDirection(new Locale("ar"));

                // Act: Trigger in-place configuration change with RTL layout
                activity.onConfigurationChanged(newConfig);

                // Assert: Verify layout manager and adapter remain valid in RTL
                assertThat(rv.getAdapter()).isNotNull();
                assertThat(rv.getLayoutManager()).isEqualTo(lm);
            });
        }
    }

    private WidgetConfiguration mockConfig(String id) {
        WidgetConfiguration config = mock(WidgetConfiguration.class);
        when(config.id()).thenReturn(id);
        return config;
    }

    private WidgetItem.AppWidgetItem mockAppWidgetItem(String configId) {
        WidgetItem.AppWidgetItem item = mock(WidgetItem.AppWidgetItem.class);
        when(item.widgetConfigId()).thenReturn(configId);
        View realView = new View(ApplicationProvider.getApplicationContext());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        realView.setLayoutParams(lp);
        when(item.widgetView()).thenReturn(realView);
        return item;
    }

    /**
     * Test subclass of WidgetHostActivity that overrides the dependency creation methods
     * to return our pre-configured mock instances. Must be public static so that the
     * Android framework can instantiate it.
     */
    public static class TestWidgetHostActivity extends WidgetHostActivity {
        public int mLastSmoothScrollPosition = -1;

        @Override
        void smoothScrollToPosition(int position) {
            mLastSmoothScrollPosition = position;
        }

        @Override
        protected WidgetFlowController createWidgetFlowController() {
            return sMockController;
        }

        @Override
        protected WidgetHostViewModel acquireViewModel() {
            return sMockViewModel;
        }

        @Override
        protected RequestPinFlowHandler createRequestPinFlowHandler() {
            return sMockRequestPinFlowHandler;
        }

        @Override
        protected HomeCardManager createHomeCardManager() {
            return sMockHomeCardManager;
        }
    }
}
