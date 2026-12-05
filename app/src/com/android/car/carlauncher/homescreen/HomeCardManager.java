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

import android.app.ActivityOptions;
import android.content.Intent;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.collection.ArraySet;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.audio.IntentHandler;
import com.android.car.carlauncher.homescreen.audio.MediaLaunchHandler;
import com.android.car.carlauncher.homescreen.audio.dialer.InCallIntentRouter;
import com.android.car.carlauncher.homescreen.audio.media.MediaLaunchRouter;

import java.util.Set;

/**
 * Manages the loading and initialization of Home Card Modules.
 * Handles reflection-based instantiation and fragment transactions.
 */
public class HomeCardManager {
    private static final String TAG = "HomeCardManager";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final Set<HomeCardModule> mHomeCardModules;
    private final FragmentManager mFragmentManager;

    public HomeCardManager(FragmentActivity activity) {
        mFragmentManager = activity.getSupportFragmentManager();
        registerRouters(activity);
        if (!Flags.flexibleControlBar()) {
            mHomeCardModules = getHomeCardModules(activity);
        } else {
            mHomeCardModules = Set.of();
        }
    }

    /**
     * Binds the manager to the provided view container, performing fragment transactions.
     * Call this when the ViewHolder's view is attached to the window.
     */
    public void bindContainer(@NonNull ViewGroup cardContainer) {
        if (Flags.flexibleControlBar()) {
            return;
        }
        View bottomCard = cardContainer.findViewById(R.id.bottom_card);
        FragmentTransaction transaction = mFragmentManager.beginTransaction();

        // legacy setup:
        boolean hasBottomCard = mHomeCardModules.stream().peek(cardModule -> {
            if (cardModule.getCardResId() == R.id.top_card) {
                Log.e(TAG, "Top card is not supported in widget host.");
            }
        }).anyMatch(cardModule -> cardModule.getCardResId() == R.id.bottom_card);

        bottomCard.setVisibility(hasBottomCard ? View.VISIBLE : View.GONE);
        cardContainer.setVisibility(hasBottomCard ? View.VISIBLE : View.GONE);

        for (HomeCardModule cardModule : mHomeCardModules) {
            transaction.replace(cardModule.getCardResId(), cardModule.getCardView().getFragment());
        }
        transaction.commitNowAllowingStateLoss();
    }

    /**
     * Unbinds the manager from the container, cleaning up active fragments.
     * Call this when the ViewHolder's view is detached from the window.
     */
    public void unbindContainer() {
        if (Flags.flexibleControlBar()) {
            return;
        }
        Fragment fragment = mFragmentManager.findFragmentById(R.id.bottom_card);
        if (fragment != null) {
            mFragmentManager.beginTransaction()
                    .remove(fragment)
                    .commitNowAllowingStateLoss();
        }
    }

    private void registerRouters(FragmentActivity activity) {
        if (Flags.flexibleControlBar()) {
            // Legacy intent routers are registered only when the legacy UI is active.
            // In the new responsive architecture (Flags.flexibleControlBar() == true),
            // intent routing is handled reactively by Dialer and Media ViewModels in Task 1.
            return;
        }

        IntentHandler intentHandler = intent -> {
            if (intent != null) {
                ActivityOptions options = ActivityOptions.makeBasic();
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent, options.toBundle());
            }
        };

        MediaLaunchHandler mediaLaunchHandler = mediaSource -> {
            if (DEBUG) {
                Log.d(TAG, "Launching media source " + mediaSource);
            }
            mediaSource.launchActivity(activity, ActivityOptions.makeBasic());
        };
        MediaLaunchRouter.getInstance().registerMediaLaunchHandler(mediaLaunchHandler);
        InCallIntentRouter.getInstance().registerInCallIntentHandler(intentHandler);
    }

    private Set<HomeCardModule> getHomeCardModules(FragmentActivity activity) {
        boolean isLandscape = activity.getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int homeCardRes = isLandscape ? R.array.config_homeCardModuleClasses_horizontal
                : R.array.config_homeCardModuleClasses_vertical;

        ArraySet<HomeCardModule> homeCardModules = new ArraySet<>();
        for (String providerClassName : activity.getResources().getStringArray(homeCardRes)) {
            try {
                long reflectionStartTime = System.currentTimeMillis();
                HomeCardModule cardModule = (HomeCardModule) Class.forName(
                        providerClassName).getDeclaredConstructor().newInstance();
                cardModule.setViewModelProvider(new ViewModelProvider(activity));
                homeCardModules.add(cardModule);
                if (DEBUG) {
                    long reflectionTime = System.currentTimeMillis() - reflectionStartTime;
                    Log.d(TAG, "Initialization of HomeCardModule class " + providerClassName
                            + " took " + reflectionTime + " ms");
                }
            } catch (ReflectiveOperationException e) {
                Log.w(TAG, "Unable to create HomeCardProvider class " + providerClassName, e);
            }
        }

        return homeCardModules;
    }
}
