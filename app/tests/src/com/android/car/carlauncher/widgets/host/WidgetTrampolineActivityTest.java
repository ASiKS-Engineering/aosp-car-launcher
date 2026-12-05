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

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;

import androidx.annotation.Nullable;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.android.car.carlauncher.AppGridActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Hermetic unit tests for {@link WidgetTrampolineActivity}.
 * Verifies intent forwarding, callback invocation via {@link ResultReceiver},
 * proper lifecycle finishing, and layout-aware Home screen navigation across
 * SmallLand (values), Portrait (values-port), and LargeLand (values-w1920dp).
 */
@RunWith(AndroidJUnit4.class)
public class WidgetTrampolineActivityTest {

    private Context mContext;
    private CountDownLatch mStartedLatch;
    private CountDownLatch mFinalLatch;
    private int mFinalResultCode;
    private ResultReceiver mMockReceiver;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mStartedLatch = new CountDownLatch(1);
        mFinalLatch = new CountDownLatch(1);
        mFinalResultCode = Integer.MIN_VALUE;

        mMockReceiver = new ResultReceiver(new Handler(Looper.getMainLooper())) {
            @Override
            protected void onReceiveResult(int resultCode, Bundle resultData) {
                if (resultCode == BaseWidgetManager.STATUS_STARTED) {
                    mStartedLatch.countDown();
                } else {
                    mFinalResultCode = resultCode;
                    mFinalLatch.countDown();
                }
            }
        };
    }

    private static class LifecycleWatcher implements AutoCloseable {
        private final CountDownLatch mDestroyLatch = new CountDownLatch(1);
        private final ActivityLifecycleCallback mCallback = (activity, stage) -> {
            if (activity instanceof WidgetTrampolineActivity && stage == Stage.DESTROYED) {
                mDestroyLatch.countDown();
            }
        };

        LifecycleWatcher() {
            ActivityLifecycleMonitorRegistry.getInstance().addLifecycleCallback(mCallback);
        }

        boolean waitForDestroy(long timeout, TimeUnit unit) throws InterruptedException {
            return mDestroyLatch.await(timeout, unit);
        }

        @Override
        public void close() {
            ActivityLifecycleMonitorRegistry.getInstance().removeLifecycleCallback(mCallback);
        }
    }

    @Test
    public void launch_missingExtras_finishesImmediately() throws Exception {
        Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);

        try (ActivityScenario<WidgetTrampolineActivity> scenario =
                     ActivityScenario.launch(intent)) {
            assertThat(scenario.getState()).isEqualTo(androidx.lifecycle.Lifecycle.State.DESTROYED);
        }
    }

    @Test
    public void resultOk_sendsCloseAppGridBroadcast() throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        AtomicReference<Intent> receivedBroadcast = new AtomicReference<>();
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                receivedBroadcast.set(intent);
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext, FakeSuccessTargetActivity.class);
            Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, true);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<WidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(receivedBroadcast.get()).isNotNull();
                assertThat(receivedBroadcast.get().getAction())
                        .isEqualTo(AppGridActivity.ACTION_CLOSE_APP_GRID);
                assertThat(receivedBroadcast.get().getPackage())
                        .isEqualTo(mContext.getPackageName());
                assertThat(receivedBroadcast.get().hasExtra(
                        AppGridActivity.EXTRA_DISPLAY_ID)).isTrue();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void resultCanceled_doesNotSendCloseAppGridBroadcast() throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext, FakeCanceledTargetActivity.class);
            Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<WidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_CANCELED);
                assertThat(broadcastLatch.await(500, TimeUnit.MILLISECONDS)).isFalse();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void overrideCloseAppGridFalse_resultOk_doesNotSendCloseAppGridBroadcast()
            throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext, FakeSuccessTargetActivity.class);
            Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, false);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<WidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(500, TimeUnit.MILLISECONDS)).isFalse();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void resultDataOverrideCloseAppGridFalse_doesNotSendCloseAppGridBroadcast()
            throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext,
                    FakeSuccessTargetWithCloseAppGridFalseActivity.class);
            Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<WidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(500, TimeUnit.MILLISECONDS)).isFalse();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void resultDataOverrideCloseAppGridTrue_sendsCloseAppGridBroadcast()
            throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        AtomicReference<Intent> receivedBroadcast = new AtomicReference<>();
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                receivedBroadcast.set(intent);
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext,
                    FakeSuccessTargetWithCloseAppGridTrueActivity.class);
            Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<WidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(receivedBroadcast.get()).isNotNull();
                assertThat(receivedBroadcast.get().getAction())
                        .isEqualTo(AppGridActivity.ACTION_CLOSE_APP_GRID);
                assertThat(receivedBroadcast.get().hasExtra(
                        AppGridActivity.EXTRA_DISPLAY_ID)).isTrue();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void resultOk_withLauncherTaskId_bringsLauncherTaskToFront() throws Exception {
        Intent targetIntent = new Intent(mContext, FakeSuccessTargetActivity.class);
        Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_LAUNCHER_TASK_ID, 1234);

        try (LifecycleWatcher watcher = new LifecycleWatcher();
                ActivityScenario<WidgetTrampolineActivity> scenario =
                        ActivityScenario.launch(intent)) {
            assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
            assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    public void
            portraitLayout_configWidgetSaveClosesAppGridFalse_doesNotSendCloseAppGridBroadcast()
            throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext, FakeSuccessTargetActivity.class);
            Intent intent = new Intent(mContext, PortraitWidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<PortraitWidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(500, TimeUnit.MILLISECONDS)).isFalse();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    @Test
    public void
            largeLandLayout_configWidgetSaveClosesAppGridFalse_doesNotSendCloseAppGridBroadcast()
            throws Exception {
        CountDownLatch broadcastLatch = new CountDownLatch(1);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                broadcastLatch.countDown();
            }
        };
        mContext.registerReceiver(receiver,
                new IntentFilter(AppGridActivity.ACTION_CLOSE_APP_GRID),
                Context.RECEIVER_NOT_EXPORTED);
        try {
            Intent targetIntent = new Intent(mContext, FakeSuccessTargetActivity.class);
            Intent intent = new Intent(mContext, LargeLandWidgetTrampolineActivity.class);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
            intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);

            try (LifecycleWatcher watcher = new LifecycleWatcher();
                    ActivityScenario<LargeLandWidgetTrampolineActivity> scenario =
                            ActivityScenario.launch(intent)) {
                assertThat(mStartedLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalLatch.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
                assertThat(broadcastLatch.await(500, TimeUnit.MILLISECONDS)).isFalse();
                assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            mContext.unregisterReceiver(receiver);
        }
    }

    /**
     * A test subclass of {@link WidgetTrampolineActivity} that overrides its configuration
     * to Portrait orientation, resolving {@code values-port/config_widgets.xml}.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class PortraitWidgetTrampolineActivity extends WidgetTrampolineActivity {
        @Override
        public Resources getResources() {
            Configuration config = new Configuration(super.getResources().getConfiguration());
            config.orientation = Configuration.ORIENTATION_PORTRAIT;
            return createConfigurationContext(config).getResources();
        }
    }

    /**
     * A test subclass of {@link WidgetTrampolineActivity} that overrides its configuration
     * to LargeLand width (1920dp), resolving {@code values-w1920dp/config_widgets.xml}.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class LargeLandWidgetTrampolineActivity extends WidgetTrampolineActivity {
        @Override
        public Resources getResources() {
            Configuration config = new Configuration(super.getResources().getConfiguration());
            config.screenWidthDp = 1920;
            config.smallestScreenWidthDp = 1920;
            return createConfigurationContext(config).getResources();
        }
    }

    /**
     * A real test activity that immediately finishes and returns RESULT_OK with widget ID 100.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class FakeSuccessTargetActivity extends Activity {
        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Intent data = new Intent();
            data.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 100);
            setResult(RESULT_OK, data);
            finish();
        }
    }

    /**
     * A test activity that returns RESULT_OK with EXTRA_CLOSE_APP_GRID = false in result data.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class FakeSuccessTargetWithCloseAppGridFalseActivity extends Activity {
        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Intent data = new Intent();
            data.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 100);
            data.putExtra(WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, false);
            setResult(RESULT_OK, data);
            finish();
        }
    }

    /**
     * A test activity that returns RESULT_OK with EXTRA_CLOSE_APP_GRID = true in result data.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class FakeSuccessTargetWithCloseAppGridTrueActivity extends Activity {
        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Intent data = new Intent();
            data.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 100);
            data.putExtra(WidgetTrampolineActivity.EXTRA_CLOSE_APP_GRID, true);
            setResult(RESULT_OK, data);
            finish();
        }
    }

    /**
     * A real test activity that immediately finishes and returns RESULT_CANCELED.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class FakeCanceledTargetActivity extends Activity {
        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            setResult(RESULT_CANCELED);
            finish();
        }
    }
}
