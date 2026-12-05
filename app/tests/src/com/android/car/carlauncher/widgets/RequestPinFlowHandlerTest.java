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

package com.android.car.carlauncher.widgets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;
import com.android.car.ui.AlertDialogBuilder;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class RequestPinFlowHandlerTest extends AbstractExtendedMockitoTestCase {

    private static final String ACTION_MANUAL_PIN =
            "com.android.car.carlauncher.ACTION_MANUAL_PIN_WIDGET";
    private static final String EXTRA_RESPONSE_ACCEPTED = "response_accepted";
    private static final String EXTRA_APPWIDGET_PROVIDER = "appwidget_provider";
    private static final String EXTRA_REPLY_PENDING_INTENT = "reply_pending_intent";

    @Mock
    private Activity mMockActivity;
    @Mock
    private AppWidgetManager mMockAppWidgetManager;
    @Mock
    private AppWidgetHost mMockAppWidgetHost;
    @Mock
    private WidgetRepository mMockRepository;
    @Mock
    private PendingIntent mMockReplyIntent;
    @Mock
    private PackageManager mMockPackageManager;

    private AlertDialogBuilder mMockBuilder;
    private RequestPinFlowHandler mHandler;
    private BroadcastReceiver mReceiver;
    private ComponentName mProvider;
    private AppWidgetProviderInfo mProviderInfo;

    private DialogInterface.OnClickListener mPositiveListener;
    private DialogInterface.OnClickListener mNegativeListener;
    private DialogInterface.OnCancelListener mCancelListener;

    @Override
    protected void onSessionBuilder(@NonNull CustomMockitoSessionBuilder builder) {
        builder.mockStatic(WidgetRepository.class);
        builder.mockStatic(PendingIntent.class);
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);

        mProvider = new ComponentName("com.example.app", "com.example.app.WidgetProvider");
        mProviderInfo = new AppWidgetProviderInfo();
        mProviderInfo.provider = mProvider;
        mProviderInfo.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(mProviderInfo.providerInfo.loadLabel(any())).thenReturn("Widget Label");

        when(mMockActivity.getPackageManager()).thenReturn(mMockPackageManager);
        when(mMockActivity.getPackageName()).thenReturn("com.android.car.carlauncher");
        when(mMockActivity.getUser()).thenReturn(Process.myUserHandle());
        when(mMockPackageManager.getApplicationLabel(any())).thenReturn("Example App");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_title))
                .thenReturn("Pin widget to Home?");
        when(mMockActivity.getString(eq(R.string.widget_pinning_dialog_text), any(), any()))
                .thenReturn("Do you want to add Example App (from Example Provider) "
                        + "to your home screen?");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_add))
                .thenReturn("Add");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_cancel))
                .thenReturn("Cancel");

        // Set up WidgetRepository mock
        when(WidgetRepository.getInstance(any())).thenReturn(mMockRepository);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        // Set up AlertDialogBuilder mock
        mMockBuilder = mock(AlertDialogBuilder.class);
        when(mMockBuilder.setTitle(any(CharSequence.class))).thenReturn(mMockBuilder);
        when(mMockBuilder.setMessage(any(CharSequence.class))).thenReturn(mMockBuilder);
        doAnswer(invocation -> {
            mPositiveListener = invocation.getArgument(1);
            return mMockBuilder;
        }).when(mMockBuilder).setPositiveButton(any(CharSequence.class), any());
        doAnswer(invocation -> {
            mNegativeListener = invocation.getArgument(1);
            return mMockBuilder;
        }).when(mMockBuilder).setNegativeButton(any(CharSequence.class), any());
        doAnswer(invocation -> {
            mCancelListener = invocation.getArgument(0);
            return mMockBuilder;
        }).when(mMockBuilder).setOnCancelListener(any());
        when(mMockBuilder.show()).thenReturn(null);

        PendingIntent mockConfigResultIntent = mock(PendingIntent.class);
        when(PendingIntent.getBroadcast(any(), anyInt(), any(), anyInt()))
                .thenReturn(mockConfigResultIntent);

        mHandler = spy(new RequestPinFlowHandler(mMockActivity, mMockAppWidgetManager,
                mMockAppWidgetHost));
        Mockito.doReturn(mMockBuilder).when(mHandler).createAlertDialogBuilder();

        // Capture the registered receiver
        ArgumentCaptor<BroadcastReceiver> receiverCaptor =
                ArgumentCaptor.forClass(BroadcastReceiver.class);
        mHandler.register();
        verify(mMockActivity).registerReceiver(receiverCaptor.capture(), any(IntentFilter.class),
                eq(RequestPinFlowHandler.PERMISSION_REQUEST_PIN_WIDGET), any(), anyInt());
        mReceiver = receiverCaptor.getValue();
    }

    @After
    public void tearDown() {
        mHandler.unregister();
    }

    @Test
    public void register_registersReceiver() {
        // Assert
        assertNotNull(mReceiver);
    }

    @Test
    public void unregister_unregistersReceiver() {
        // Act
        mHandler.unregister();

        // Assert
        verify(mMockActivity).unregisterReceiver(mReceiver);
    }

    @Test
    public void onReceive_validIntent_showsDialog() {
        // Act
        sendBroadcast(mProvider, mMockReplyIntent);

        // Assert
        verify(mMockBuilder).setTitle("Pin widget to Home?");
        verify(mMockBuilder).setMessage(
                "Do you want to add Example App (from Example Provider) to your home screen?");
        verify(mMockBuilder).show();
    }

    @Test
    public void onReceive_unknownProvider_repliesNegatively() throws Exception {
        // Arrange
        ComponentName unknownProvider = new ComponentName("com.unknown", ".Provider");

        // Act
        sendBroadcast(unknownProvider, mMockReplyIntent);

        // Assert
        verify(mMockBuilder, never()).show();
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_addClick_addsWidgetToRepositoryAndRepliesAccepted() throws Exception {
        // Arrange
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        // Act
        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        // Assert
        verify(mMockRepository).addWidget(mProvider);
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(true, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_cancelClick_repliesNegatively() throws Exception {
        // Arrange
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mNegativeListener);

        // Act
        mNegativeListener.onClick(null, DialogInterface.BUTTON_NEGATIVE);

        // Assert
        verify(mMockRepository, never()).addWidget(any());
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_onCancel_repliesNegatively() throws Exception {
        // Arrange
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mCancelListener);

        // Act
        mCancelListener.onCancel(null);

        // Assert
        verify(mMockRepository, never()).addWidget(any());
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void concurrentRequests_areQueuedAndProcessedSequentially() throws Exception {
        // Arrange
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");
        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        sendBroadcast(mProvider, mMockReplyIntent);
        DialogInterface.OnClickListener posListener1 = mPositiveListener;
        assertNotNull(posListener1);

        mPositiveListener = null;
        mNegativeListener = null;

        sendBroadcast(provider2, mockReplyIntent2);

        assertNull(mPositiveListener);

        posListener1.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockRepository).addWidget(mProvider);
        verify(mMockReplyIntent).send(any(), anyInt(), any());
        assertNotNull(mPositiveListener);

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockRepository).addWidget(provider2);
        verify(mockReplyIntent2).send(any(), anyInt(), any());
    }

    @Test
    public void saveState_savesActiveRequestAndQueue() {
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");
        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        sendBroadcast(mProvider, mMockReplyIntent);
        sendBroadcast(provider2, mockReplyIntent2);

        Bundle bundle = new Bundle();
        mHandler.saveState(bundle);

        ArrayList<ComponentName> providers = bundle.getParcelableArrayList(
                RequestPinFlowHandler.KEY_PROVIDERS, ComponentName.class);
        ArrayList<PendingIntent> replyIntents = bundle.getParcelableArrayList(
                RequestPinFlowHandler.KEY_REPLY_INTENTS, PendingIntent.class);

        assertNotNull(providers);
        assertNotNull(replyIntents);
        assertEquals(2, providers.size());
        assertEquals(mProvider, providers.get(0));
        assertEquals(provider2, providers.get(1));
        assertEquals(2, replyIntents.size());
        assertEquals(mMockReplyIntent, replyIntents.get(0));
        assertEquals(mockReplyIntent2, replyIntents.get(1));
    }

    @Test
    public void restoreState_restoresActiveRequestAndShowsDialog() {
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");
        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        Bundle bundle = new Bundle();
        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_PROVIDERS,
                new ArrayList<>(List.of(mProvider, provider2)));
        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_REPLY_INTENTS,
                new ArrayList<>(List.of(mMockReplyIntent, mockReplyIntent2)));
        bundle.putIntegerArrayList(RequestPinFlowHandler.KEY_IDS,
                new ArrayList<>(List.of(AppWidgetManager.INVALID_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID)));

        mHandler.restoreState(bundle);

        assertNotNull(mPositiveListener);
    }

    private void sendBroadcast(ComponentName provider, PendingIntent replyIntent) {
        Intent intent = new Intent(ACTION_MANUAL_PIN);
        intent.putExtra(EXTRA_APPWIDGET_PROVIDER, provider);
        intent.putExtra(EXTRA_REPLY_PENDING_INTENT, replyIntent);
        mReceiver.onReceive(mMockActivity, intent);
    }
}
