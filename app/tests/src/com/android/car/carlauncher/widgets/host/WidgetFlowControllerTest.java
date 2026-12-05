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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ActivityInfo;
import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.ContextThemeWrapper;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetFlowControllerTest {
    @Mock
    private LifecycleOwner mMockLifecycleOwner;
    @Mock
    private Lifecycle mMockLifecycle;
    @Mock
    private WidgetHostAdapter mMockAdapter;
    @Mock
    private AppWidgetManager mMockAppWidgetManager;
    @Mock
    private WidgetRepository mMockWidgetRepository;
    @Mock
    private CarAppWidgetHost mMockAppWidgetHost;
    @Mock
    private CarAppWidgetHostView mMockHostView;
    @Mock
    private WidgetBindManager mMockBindManager;
    @Mock
    private WidgetConfigManager mMockConfigManager;

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    private WidgetFlowController mController;
    private ComponentName mProvider1;
    private AppWidgetProviderInfo mInfo1;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        Context context = spy(ApplicationProvider.getApplicationContext());

        mProvider1 = new ComponentName("com.android.car.carlauncher", ".TestProvider1");
        mInfo1 = new AppWidgetProviderInfo();
        mInfo1.provider = mProvider1;
        mInfo1.providerInfo = new ActivityInfo();
        mInfo1.providerInfo.nonLocalizedLabel = "Test Widget Label";

        List<AppWidgetProviderInfo> installedProviders = new ArrayList<>();
        installedProviders.add(mInfo1);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(installedProviders);

        when(mMockWidgetRepository.getHomeCardWidth()).thenReturn(-1);
        when(mMockWidgetRepository.getHomeCardHeight()).thenReturn(-1);

        mController = new WidgetFlowController(context, mMockAdapter,
                mMockAppWidgetHost, mMockAppWidgetManager, mMockWidgetRepository,
                mMockBindManager, mMockConfigManager);
        clearInvocations(mMockAdapter);
    }

    @Test
    public void testSyncWidgets_withEmptyList_publishesBaseItems() {
        mController.syncWidgets(Collections.emptyList());

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_alreadyBoundWidget_inflatesAndRenders() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(
                configId, mProvider1, appWidgetId, 300, 250);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(config);
        when(mMockWidgetRepository.getHomeCardWidth()).thenReturn(400);
        when(mMockWidgetRepository.getHomeCardHeight()).thenReturn(350);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(appWidgetId));
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem hc
                && hc.width() == 400
                && hc.height() == 350
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == appWidgetId
                && widget.widgetView() == mMockHostView
                && widget.width() == 300
                && widget.height() == 250
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testSyncWidgets_updatesCachedWidgetDimensions() {
        int appWidgetId = 123;
        String configId = "config_1";

        // Initial config with size 300x250
        WidgetConfiguration initialConfig = new WidgetConfiguration(
                configId, mProvider1, appWidgetId, 300, 250);
        List<WidgetConfiguration> initialConfigs = Collections.singletonList(initialConfig);

        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(initialConfig);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        // Sync first time to populate cache
        mController.syncWidgets(initialConfigs);

        // Verify it was rendered with initial size
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.width() == 300
                && widget.height() == 250
        ));

        clearInvocations(mMockAdapter);

        // Updated config with new size 400x300
        WidgetConfiguration updatedConfig = new WidgetConfiguration(
                configId, mProvider1, appWidgetId, 400, 300);
        List<WidgetConfiguration> updatedConfigs = Collections.singletonList(updatedConfig);
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(updatedConfig);

        // Sync again with updated dimensions
        mController.syncWidgets(updatedConfigs);

        // Verify it reflects updated dimensions in published items
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.width() == 400
                && widget.height() == 300
        ));
    }

    @Test
    public void testSyncWidgets_newWidget_bindAllowed_inflatesAndRenders() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);
        when(mMockAppWidgetHost.createView(any(), eq(newAppWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);
        verify(mMockWidgetRepository).updateWidgetId(configId, newAppWidgetId);
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_newWidget_bindNotAllowed_rendersPlaceholder() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(false);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_BIND
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_initialSync_unconfiguredWidget_rendersPlaceholderWithoutConfig() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);
        verify(mMockConfigManager, never()).start(any(), anyInt(), any());
        verify(mMockWidgetRepository, never()).updateWidgetId(any(), anyInt());

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_CONFIG
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_newWidgetAddedAfterInitialSync_bindsAndStartsConfig() {
        mController.syncWidgets(Collections.emptyList());

        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);
        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verify(mMockWidgetRepository, never()).updateWidgetId(any(), anyInt());

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_CONFIG
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testConfigCallback_onSuccess_inflatesHostViewAndUpdatesRepo() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);
        when(mMockAppWidgetHost.createView(any(), eq(newAppWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);
        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(config);

        mController.syncWidgets(configs);
        clearInvocations(mMockAdapter);

        mController.mConfigCallback.onSuccess(newAppWidgetId, mInfo1, configId);

        verify(mMockAppWidgetHost).createView(any(), eq(newAppWidgetId), eq(mInfo1));
        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(newAppWidgetId));
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testConfigCallback_onFailure_retainsPlaceholderInActiveWidgets() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(config);

        mController.syncWidgets(configs);
        clearInvocations(mMockAdapter);

        mController.mConfigCallback.onFailure(newAppWidgetId, configId);

        verify(mMockWidgetRepository, never()).removeWidget(any());
        verify(mMockAppWidgetHost, never()).deleteAppWidgetId(anyInt());
        verify(mMockWidgetRepository, never()).updateWidgetId(any(), anyInt());
    }

    @Test
    public void testBindCallback_onSuccess_withConfigRequired_startsConfigManager() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        mController.mBindCallback.onSuccess(newAppWidgetId, mInfo1, configId);

        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_CONFIG
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testBindCallback_onSuccess_withoutConfig_inflatesHostViewAndUpdatesRepo() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);

        mInfo1.configure = null;
        when(mMockAppWidgetHost.createView(any(), eq(newAppWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.mBindCallback.onSuccess(newAppWidgetId, mInfo1, configId);

        verify(mMockAppWidgetHost).createView(any(), eq(newAppWidgetId), eq(mInfo1));
        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(newAppWidgetId));
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testBindCallback_onFailure_cleansUpFailedWidget() {
        int newAppWidgetId = 456;
        String configId = "config_new";

        mController.mBindCallback.onFailure(newAppWidgetId, configId);

        verify(mMockWidgetRepository).removeWidget(eq(configId));
        verify(mMockAppWidgetHost).deleteAppWidgetId(eq(newAppWidgetId));
    }

    @Test
    public void testSetupAndConfigureWidget_withoutInitialSyncFlag_startsConfigManager() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        mController.setupAndConfigureWidget(newAppWidgetId, mInfo1, configId,
                /* isNewWidget= */ true);

        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
    }

    @Test
    public void testConfigCallback_onSuccess_widgetRemovedDuringConfig_deletesAppWidgetId() {
        int newAppWidgetId = 456;
        String configId = "config_removed";
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(null);

        mController.mConfigCallback.onSuccess(newAppWidgetId, mInfo1, configId);

        verify(mMockAppWidgetHost).deleteAppWidgetId(eq(newAppWidgetId));
        verify(mMockWidgetRepository, never()).updateWidgetId(any(), anyInt());
        verify(mMockAppWidgetHost, never()).createView(any(), anyInt(), any());
    }

    @Test
    public void testConfigCallback_onFailure_widgetRemovedDuringConfig_deletesAppWidgetId() {
        int newAppWidgetId = 456;
        String configId = "config_removed";
        when(mMockWidgetRepository.getWidgetConfig(configId)).thenReturn(null);

        mController.mConfigCallback.onFailure(newAppWidgetId, configId);

        verify(mMockAppWidgetHost).deleteAppWidgetId(eq(newAppWidgetId));
    }

    @Test
    public void testSyncWidgets_alreadyConfiguredWidget_rendersLiveViewDirectly() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                appWidgetId, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(appWidgetId));
        org.mockito.Mockito.verifyNoInteractions(mMockConfigManager);
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == appWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_removesObsoleteWidgets() {
        int appWidgetId1 = 123;
        String configId1 = "config_1";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1,
                appWidgetId1, -1, -1);
        List<WidgetConfiguration> configs1 = new ArrayList<>();
        configs1.add(config1);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId1)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId1), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs1);
        clearInvocations(mMockAdapter);
        mController.syncWidgets(Collections.emptyList());

        verify(mMockAppWidgetHost).deleteAppWidgetId(appWidgetId1);
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testLifecycle_onStart_startsListening() {
        mController.onStart(mMockLifecycleOwner);

        verify(mMockAppWidgetHost).startListening();
    }

    @Test
    public void testLifecycle_onStop_stopsListening() {
        mController.onStop(mMockLifecycleOwner);

        verify(mMockAppWidgetHost).stopListening();
    }

    @Test
    public void testLifecycle_onDestroy_removesObserver() {
        when(mMockLifecycleOwner.getLifecycle()).thenReturn(mMockLifecycle);

        mController.onDestroy(mMockLifecycleOwner);

        verify(mMockLifecycle).removeObserver(mController);
    }

    @Test
    public void testOnConfigurationChanged_reinflatesActiveHostViews() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                appWidgetId, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        mController.onConfigurationChanged();

        verify(mMockHostView).reinflateRemoteViews();
    }

    @Test
    public void testCleanUpFailedWidget_removesFromRepoAndActiveWidgetsAndRefreshesUI() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                appWidgetId, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        // First sync to populate mActiveWidgets and adapter items
        mController.syncWidgets(configs);

        // Configure repository mock to return empty list of widgets
        when(mMockWidgetRepository.getWidgets()).thenReturn(Collections.emptyList());

        clearInvocations(mMockAdapter);

        // Trigger cleanup
        mController.cleanUpFailedWidget(appWidgetId, configId);

        // Verify repository and host cleanup
        verify(mMockWidgetRepository).removeWidget(configId);
        verify(mMockAppWidgetHost).deleteAppWidgetId(appWidgetId);

        // Verify UI is immediately refreshed and placeholder is dropped
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testPlaceholderClick_needsBind_startsBindFlowWithoutCanceling() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(false);

        // Sync to render placeholder
        mController.syncWidgets(configs);

        // Capture the items passed to adapter
        ArgumentCaptor<List<WidgetItem>> listCaptor = ArgumentCaptor.forClass(List.class);
        verify(mMockAdapter, times(2)).setItems(listCaptor.capture());

        List<WidgetItem> items = listCaptor.getValue();
        WidgetItem.AppWidgetItem appWidgetItem = (WidgetItem.AppWidgetItem) items.get(1);
        PendingWidgetView placeholder = (PendingWidgetView) appWidgetItem.widgetView();

        // Perform click
        placeholder.performClick();

        // Verify bind manager start was called, but cancel was NOT called
        verify(mMockBindManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verifyNoInteractions(mMockConfigManager);
        verify(mMockBindManager, never()).cancelActiveRequest();
    }

    @Test
    public void testPlaceholderClick_needsConfig_startsConfigFlowWithoutCanceling() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID, -1, -1);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);

        // Sync to render placeholder
        mController.syncWidgets(configs);

        // Capture the items passed to adapter
        ArgumentCaptor<List<WidgetItem>> listCaptor = ArgumentCaptor.forClass(List.class);
        verify(mMockAdapter, times(2)).setItems(listCaptor.capture());

        List<WidgetItem> items = listCaptor.getValue();
        WidgetItem.AppWidgetItem appWidgetItem = (WidgetItem.AppWidgetItem) items.get(1);
        PendingWidgetView placeholder = (PendingWidgetView) appWidgetItem.widgetView();

        // Clear auto-start invocation from syncWidgets
        clearInvocations(mMockConfigManager);

        // Perform click
        placeholder.performClick();

        // Verify config manager start was called, but cancel was NOT called
        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verifyNoInteractions(mMockBindManager);
        verify(mMockConfigManager, never()).cancelActiveRequest();
    }

    @Test
    public void testOnDragDropped_reordersWidgetsInRepository() {
        String configId1 = "config_1";
        String configId2 = "config_2";

        WidgetItem item1 = new WidgetItem.AppWidgetItem(configId1, 100, mMockHostView);
        WidgetItem item2 = new WidgetItem.AppWidgetItem(configId2, 101, mMockHostView);

        List<WidgetItem> currentList = new ArrayList<>();
        currentList.add(new WidgetItem.HomeCardItem());

        currentList.add(item2); // New order: item2 then item1
        currentList.add(item1);
        currentList.add(new WidgetItem.AddWidgetButtonItem());

        when(mMockAdapter.getCurrentList()).thenReturn(currentList);

        mController.onDragDropped(true);

        verify(mMockAdapter).dismissAllOverlays();
        verify(mMockAdapter, never()).scheduleDismissAllOverlays();
        verify(mMockWidgetRepository).setHomeCardIndex(0);
        verify(mMockWidgetRepository).reorderWidgets(
                eq(java.util.Arrays.asList(configId2, configId1)));
    }

    @Test
    public void testOnDragDropped_movesHomeCardInRepository() {
        String configId1 = "config_1";
        String configId2 = "config_2";

        WidgetItem item1 = new WidgetItem.AppWidgetItem(configId1, 100, mMockHostView);
        WidgetItem item2 = new WidgetItem.AppWidgetItem(configId2, 101, mMockHostView);

        List<WidgetItem> currentList = new ArrayList<>();
        currentList.add(item1);
        currentList.add(new WidgetItem.HomeCardItem()); // HomeCard moved to index 1
        currentList.add(item2);
        currentList.add(new WidgetItem.AddWidgetButtonItem());

        when(mMockAdapter.getCurrentList()).thenReturn(currentList);

        mController.onDragDropped(true);

        verify(mMockAdapter).dismissAllOverlays();
        verify(mMockWidgetRepository).setHomeCardIndex(1);
        verify(mMockWidgetRepository).reorderWidgets(
                eq(java.util.Arrays.asList(configId1, configId2)));
    }

    @Test
    public void testOnDragDropped_notMoved_schedulesOverlayDismissal() {
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetItem item1 = new WidgetItem.AppWidgetItem(configId1, 100, mMockHostView);
        WidgetItem item2 = new WidgetItem.AppWidgetItem(configId2, 101, mMockHostView);
        List<WidgetItem> currentList = java.util.Arrays.asList(
                new WidgetItem.HomeCardItem(), item1, item2, new WidgetItem.AddWidgetButtonItem());

        when(mMockAdapter.getCurrentList()).thenReturn(currentList);

        mController.onDragDropped(false);

        verify(mMockAdapter, never()).dismissAllOverlays();
        verify(mMockAdapter).scheduleDismissAllOverlays();
        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());
        verify(mMockWidgetRepository, never()).reorderWidgets(any());
    }

    @Test
    public void testOnDragDropped_nullList_doesNotReorder() {
        when(mMockAdapter.getCurrentList()).thenReturn(null);

        mController.onDragDropped(true);

        verify(mMockAdapter).dismissAllOverlays();
        verify(mMockAdapter, never()).scheduleDismissAllOverlays();
        verify(mMockWidgetRepository, never()).reorderWidgets(any());
    }


    @Test
    public void testOnRemoveWidgetClicked_beforeHomeCard_decrementsHomeCardIndex() {
        List<WidgetConfiguration> configs = new ArrayList<>();
        WidgetConfiguration config1 = new WidgetConfiguration("id1", mProvider1, 1, -1, -1);
        WidgetConfiguration config2 = new WidgetConfiguration("id2", mProvider1, 2, -1, -1);
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(1);

        mController.onRemoveWidgetClicked("id1");

        verify(mMockWidgetRepository).setHomeCardIndex(0);
        verify(mMockWidgetRepository).removeWidget("id1");
    }

    @Test
    public void testOnRemoveWidgetClicked_afterHomeCard_doesNotDecrementHomeCardIndex() {
        List<WidgetConfiguration> configs = new ArrayList<>();
        WidgetConfiguration config1 = new WidgetConfiguration("id1", mProvider1, 1, -1, -1);
        WidgetConfiguration config2 = new WidgetConfiguration("id2", mProvider1, 2, -1, -1);
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        mController.onRemoveWidgetClicked("id2");

        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());
        verify(mMockWidgetRepository).removeWidget("id2");
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnResizeStart_withFlagEnabled_cancelsScheduledDismiss() {
        mController.onResizeStart();
        verify(mMockAdapter).cancelScheduledDismiss();
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnResizeStart_withFlagDisabled_doesNothing() {
        mController.onResizeStart();
        verify(mMockAdapter, never()).cancelScheduledDismiss();
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnWidgetResize_withFlagEnabled_updatesRepositoryAndDismissesOverlays() {
        mController.onWidgetResize("config_1", 300, 250);
        verify(mMockWidgetRepository).updateWidgetSize("config_1", 300, 250);
        verify(mMockAdapter).scheduleDismissAllOverlays();
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnWidgetResize_withFlagDisabled_updatesRepositoryOnly() {
        mController.onWidgetResize("config_1", 300, 250);
        verify(mMockWidgetRepository).updateWidgetSize("config_1", 300, 250);
        verify(mMockAdapter, never()).scheduleDismissAllOverlays();
    }

    @Test
    @EnableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnHomeCardResize_withFlagEnabled_updatesRepositoryAndDismissesOverlays() {
        mController.onHomeCardResize(400, 350);
        verify(mMockWidgetRepository).setHomeCardSize(400, 350);
        verify(mMockAdapter).scheduleDismissAllOverlays();
    }

    @Test
    @DisableFlags(Flags.FLAG_WIDGET_RESIZING)
    public void testOnHomeCardResize_withFlagDisabled_updatesRepositoryOnly() {
        mController.onHomeCardResize(400, 350);
        verify(mMockWidgetRepository).setHomeCardSize(400, 350);
        verify(mMockAdapter, never()).scheduleDismissAllOverlays();
    }

    @Test
    public void findActivity_withDirectActivity_returnsActivity() throws Exception {
        Activity mockActivity = org.mockito.Mockito.mock(Activity.class);

        Activity result = WidgetFlowController.findActivity(mockActivity);

        assertThat(result).isSameInstanceAs(mockActivity);
    }

    @Test
    public void findActivity_withNestedContextWrappers_returnsUnderlyingActivity()
            throws Exception {
        Activity mockActivity = org.mockito.Mockito.mock(Activity.class);
        Context wrapper1 = new ContextWrapper(mockActivity);
        Context wrapper2 = new ContextWrapper(wrapper1);
        Context themeWrapper = new ContextThemeWrapper(wrapper2, 0);

        Activity result = WidgetFlowController.findActivity(themeWrapper);

        assertThat(result).isSameInstanceAs(mockActivity);
    }

    @Test
    public void findActivity_withNonActivityContext_returnsNull() throws Exception {
        Context appContext = ApplicationProvider.getApplicationContext();
        Context wrapper = new ContextWrapper(appContext);

        Activity result = WidgetFlowController.findActivity(wrapper);

        assertThat(result).isNull();
    }

    @Test
    public void findActivity_withNullContext_returnsNull() throws Exception {
        Activity result = WidgetFlowController.findActivity(null);

        assertThat(result).isNull();
    }
}
