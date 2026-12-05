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

import static androidx.test.espresso.intent.Intents.intending;

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.app.Instrumentation;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.intent.Intents;
import androidx.test.espresso.intent.matcher.IntentMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.WidgetConstants;
import com.android.car.carlauncher.widgets.host.WidgetTrampolineActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class WidgetPickerActivityTest extends AbstractExtendedMockitoTestCase {
    public static class TestCreateWidgetActivity extends Activity {
    }

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private WidgetPickerViewModel mMockViewModel;
    private AppWidgetManager mAppWidgetManager;
    private AppWidgetHost mAppWidgetHost;
    private MutableLiveData<List<WidgetFilterItem>> mFilterItems;
    private MutableLiveData<List<WidgetPreviewItem>> mPreviewItems;
    private MutableLiveData<ComponentName> mCreateActivityComponent;
    private Intent mWidgetPickerActivityIntent;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(AppWidgetManager.class);
    }

    @Before
    public void setUp() throws Exception {
        mMockViewModel = Mockito.mock(WidgetPickerViewModel.class);
        mAppWidgetManager = Mockito.mock(AppWidgetManager.class);
        mAppWidgetHost = Mockito.mock(AppWidgetHost.class);

        mFilterItems = new MutableLiveData<>(new ArrayList<>());
        mPreviewItems = new MutableLiveData<>(new ArrayList<>());
        mCreateActivityComponent = new MutableLiveData<>(null);

        when(mMockViewModel.getFilterItems()).thenReturn(mFilterItems);
        when(mMockViewModel.getPreviewItems()).thenReturn(mPreviewItems);
        when(mMockViewModel.getCreateActivityComponent()).thenReturn(mCreateActivityComponent);

        doReturn(mAppWidgetManager)
                .when(() -> AppWidgetManager.getInstance(any()));
        when(mAppWidgetHost.allocateAppWidgetId()).thenReturn(100);
        when(mAppWidgetManager.bindAppWidgetIdIfAllowed(anyInt(), any())).thenReturn(true);

        // Stub getInstalledProviders to return a provider for our test component
        AppWidgetProviderInfo providerInfo = new AppWidgetProviderInfo();
        providerInfo.provider = new ComponentName("com.android.car.carlauncher.test",
                "com.android.car.carlauncher.test.Provider");
        providerInfo.configure = new ComponentName("com.android.car.carlauncher.test",
                TestCreateWidgetActivity.class.getName());
        when(mAppWidgetManager.getInstalledProviders()).thenReturn(List.of(providerInfo));
        when(mMockViewModel.getProviderForConfig(any())).thenReturn(providerInfo);

        WidgetPickerActivity.sTestFactory = new ViewModelProvider.Factory() {
            @NonNull
            @Override
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) mMockViewModel;
            }
        };
        WidgetPickerActivity.sTestAppWidgetHost = mAppWidgetHost;

        Context context = ApplicationProvider.getApplicationContext();
        mWidgetPickerActivityIntent = new Intent(context, WidgetPickerActivity.class);
        mWidgetPickerActivityIntent.putExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_WIDTH, 200);
        mWidgetPickerActivityIntent.putExtra(WidgetConstants.EXTRA_DEFAULT_WIDGET_HEIGHT, 200);
        mWidgetPickerActivityIntent.putExtra(WidgetConstants.EXTRA_MAX_WIDGET_WIDTH, 1000);
        mWidgetPickerActivityIntent.putExtra(WidgetConstants.EXTRA_MAX_WIDGET_HEIGHT, 1000);
    }

    @After
    public void tearDown() throws Exception {
        WidgetPickerActivity.sTestFactory = null;
        WidgetPickerActivity.sTestAppWidgetHost = null;
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGETS)
    public void testActivityFinishesWhenFlagDisabled() {
        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(
                mWidgetPickerActivityIntent)) {
            assertThat(scenario.getState()).isEqualTo(Lifecycle.State.DESTROYED);
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void testLoadWidgetProviders() throws Exception {
        WidgetFilterItem filterItem = new WidgetFilterItem("App 1", null, "com.pkg1");
        mFilterItems.postValue(List.of(filterItem));

        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(
                mWidgetPickerActivityIntent)) {

            scenario.onActivity(activity -> {
                RecyclerView filterRecyclerView = activity.findViewById(R.id.widget_category_list);
                RecyclerView.Adapter adapter = filterRecyclerView.getAdapter();
                assertThat(adapter).isNotNull();
                assertThat(adapter.getItemCount()).isEqualTo(1);

                View createButton = activity.findViewById(R.id.create_button);
                assertThat(createButton.getVisibility()).isEqualTo(View.GONE);
            });
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void testLoadWidgetProviders_filtersCustomWidget() throws Exception {
        WidgetFilterItem filterItem = new WidgetFilterItem("App 1", null, "com.pkg1");
        mFilterItems.postValue(List.of(filterItem));
        mCreateActivityComponent.postValue(
                new ComponentName("com.pkg.create", "com.pkg.create.CreateActivity"));

        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(
                mWidgetPickerActivityIntent)) {

            scenario.onActivity(activity -> {
                RecyclerView filterRecyclerView = activity.findViewById(R.id.widget_category_list);
                RecyclerView.Adapter adapter = filterRecyclerView.getAdapter();
                assertThat(adapter).isNotNull();
                assertThat(adapter.getItemCount()).isEqualTo(1);

                View createButton = activity.findViewById(R.id.create_button);
                assertThat(createButton.getVisibility()).isEqualTo(View.VISIBLE);
            });
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void testCreateButton_launchesActionCreate() throws Exception {
        ComponentName createComponent = new ComponentName("com.android.car.carlauncher.test",
                TestCreateWidgetActivity.class.getName());
        mCreateActivityComponent.postValue(createComponent);

        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(
                mWidgetPickerActivityIntent)) {

            Intents.init();
            try {
                scenario.onActivity(activity -> {
                    View createButton = activity.findViewById(R.id.create_button);
                    assertThat(createButton.getVisibility()).isEqualTo(View.VISIBLE);
                    createButton.performClick();
                    createButton.performClick();
                });
                Intents.intended(IntentMatchers.hasAction(WidgetConstants.ACTION_CREATE));
                Intents.intended(IntentMatchers.hasComponent(createComponent));
                Intents.intended(IntentMatchers.hasExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 100));

                Mockito.verify(mAppWidgetHost).allocateAppWidgetId();
                Mockito.verify(mAppWidgetManager).bindAppWidgetIdIfAllowed(
                        100, new ComponentName("com.android.car.carlauncher.test",
                                "com.android.car.carlauncher.test.Provider"));
            } finally {
                Intents.release();
            }
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void createWidget_resultOk_addsWidgetAndFinishesWithResultOk() throws Exception {
        ComponentName createComponent = new ComponentName("com.android.car.carlauncher.test",
                TestCreateWidgetActivity.class.getName());
        mCreateActivityComponent.postValue(createComponent);

        Intents.init();
        try {
            intending(IntentMatchers.hasAction(WidgetConstants.ACTION_CREATE))
                    .respondWith(new Instrumentation.ActivityResult(Activity.RESULT_OK,
                            new Intent()));

            try (ActivityScenario<WidgetPickerActivity> scenario =
                    ActivityScenario.launchActivityForResult(mWidgetPickerActivityIntent)) {
                scenario.onActivity(activity -> {
                    View createButton = activity.findViewById(R.id.create_button);
                    assertThat(createButton.getVisibility()).isEqualTo(View.VISIBLE);
                    createButton.performClick();
                });

                assertThat(scenario.getResult().getResultCode()).isEqualTo(Activity.RESULT_OK);
                Mockito.verify(mMockViewModel).addWidget(
                        new ComponentName("com.android.car.carlauncher.test",
                                "com.android.car.carlauncher.test.Provider"),
                        100);
            }
        } finally {
            Intents.release();
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void widgetSelected_withConfigureActivity_setsCloseAppGridFalse() throws Exception {
        AppWidgetProviderInfo configureInfo = new AppWidgetProviderInfo();
        configureInfo.provider = new ComponentName("com.pkg", "com.pkg.Provider");
        configureInfo.configure = new ComponentName("com.pkg", "com.pkg.ConfigureActivity");
        WidgetPreviewItem item = new WidgetPreviewItem("Title", configureInfo);

        try (ActivityScenario<WidgetPickerActivity> scenario =
                ActivityScenario.launchActivityForResult(mWidgetPickerActivityIntent)) {
            scenario.onActivity(activity -> {
                activity.handleWidgetSelected(item);
                assertThat(activity.isFinishing()).isTrue();
            });
            assertThat(scenario.getResult().getResultCode()).isEqualTo(Activity.RESULT_OK);
            Intent resultData = scenario.getResult().getResultData();
            assertThat(resultData).isNotNull();
            assertThat(resultData.getBooleanExtra(
                    WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, true)).isFalse();
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGETS)
    public void widgetSelected_withoutConfigureActivity_doesNotSetCloseAppGridFalse()
            throws Exception {
        AppWidgetProviderInfo staticInfo = new AppWidgetProviderInfo();
        staticInfo.provider = new ComponentName("com.pkg", "com.pkg.Provider");
        staticInfo.configure = null;
        WidgetPreviewItem item = new WidgetPreviewItem("Title", staticInfo);

        try (ActivityScenario<WidgetPickerActivity> scenario =
                ActivityScenario.launchActivityForResult(mWidgetPickerActivityIntent)) {
            scenario.onActivity(activity -> {
                activity.handleWidgetSelected(item);
                assertThat(activity.isFinishing()).isTrue();
            });
            assertThat(scenario.getResult().getResultCode()).isEqualTo(Activity.RESULT_OK);
            Intent resultData = scenario.getResult().getResultData();
            assertThat(resultData).isNotNull();
            assertThat(resultData.hasExtra(
                    WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID)).isFalse();
        }
    }
}
