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

import android.content.Context;
import android.content.Intent;
import android.view.Display;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Unit tests for {@link AppGridActivity}.
 */
@RunWith(AndroidJUnit4.class)
public class AppGridActivityTest {

    private static class DestroyWatcher implements AutoCloseable {
        private final CountDownLatch mDestroyLatch = new CountDownLatch(1);
        private final ActivityLifecycleCallback mCallback = (activity, stage) -> {
            if (activity instanceof AppGridActivity && stage == Stage.DESTROYED) {
                mDestroyLatch.countDown();
            }
        };

        DestroyWatcher() {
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
    public void closeAppGridBroadcast_matchingDisplayId_finishesActivity() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, AppGridActivity.class);

        try (DestroyWatcher watcher = new DestroyWatcher();
                ActivityScenario<AppGridActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                int displayId = activity.getDisplay() != null
                        ? activity.getDisplay().getDisplayId() : Display.DEFAULT_DISPLAY;
                Intent broadcast = new Intent(AppGridActivity.ACTION_CLOSE_APP_GRID);
                broadcast.setPackage(context.getPackageName());
                broadcast.putExtra(AppGridActivity.EXTRA_DISPLAY_ID, displayId);
                activity.sendBroadcast(broadcast);
            });

            assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    public void closeAppGridBroadcast_mismatchedDisplayId_doesNotFinishActivity() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, AppGridActivity.class);

        try (DestroyWatcher watcher = new DestroyWatcher();
                ActivityScenario<AppGridActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                int displayId = activity.getDisplay() != null
                        ? activity.getDisplay().getDisplayId() : Display.DEFAULT_DISPLAY;
                Intent broadcast = new Intent(AppGridActivity.ACTION_CLOSE_APP_GRID);
                broadcast.setPackage(context.getPackageName());
                broadcast.putExtra(AppGridActivity.EXTRA_DISPLAY_ID, displayId + 999);
                activity.sendBroadcast(broadcast);
            });

            assertThat(watcher.waitForDestroy(500, TimeUnit.MILLISECONDS)).isFalse();
            scenario.onActivity(activity -> {
                assertThat(activity.isFinishing()).isFalse();
                assertThat(activity.isDestroyed()).isFalse();
            });
        }
    }

    @Test
    public void closeAppGridBroadcast_noDisplayIdExtra_finishesActivity() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, AppGridActivity.class);

        try (DestroyWatcher watcher = new DestroyWatcher();
                ActivityScenario<AppGridActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                Intent broadcast = new Intent(AppGridActivity.ACTION_CLOSE_APP_GRID);
                broadcast.setPackage(context.getPackageName());
                activity.sendBroadcast(broadcast);
            });

            assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
        }
    }
}
