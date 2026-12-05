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

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.OrientationHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.ControlBarDebugUtils;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.RequestPinFlowHandler;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;
import com.android.car.carlauncher.widgets.host.WidgetDragTouchListener;
import com.android.car.carlauncher.widgets.host.WidgetFlowController;
import com.android.car.carlauncher.widgets.host.WidgetHostAdapter;
import com.android.car.carlauncher.widgets.host.WidgetHostViewModel;
import com.android.car.carlauncher.widgets.host.WidgetItem;
import com.android.car.carlauncher.widgets.host.WidgetResizeItemTouchListener;
import com.android.car.carlauncher.widgets.host.WidgetSnapHelper;
import com.android.car.carlauncher.widgets.host.WidgetTouchHelperCallback;
import com.android.car.carlauncher.widgets.host.WidgetTrampolineActivity;
import com.android.car.oem.tokens.Token;

import java.util.List;

/**
 * Launcher activity that shows the control bar fragment & a list of app widgets.
 */
public class WidgetHostActivity extends AppCompatActivity {
    private static final String TAG = "WidgetHostActivity";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private RecyclerView mRecyclerView;
    private WidgetHostAdapter mAdapter;
    private CarAppWidgetHost mCarAppWidgetHost;
    private WidgetFlowController mWidgetFlowController;
    private WidgetHostViewModel mViewModel;
    private HomeCardManager mHomeCardManager;
    private RequestPinFlowHandler mRequestPinFlowHandler;
    private WidgetSnapHelper mSnapHelper;
    private int mPrevWidgetCount = -1;

    public static final String ACTION_WIDGET_PICK_RESULT =
            "com.android.car.carlauncher.ACTION_WIDGET_PICK_RESULT";

    private final BroadcastReceiver mPickerResultReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ACTION_WIDGET_PICK_RESULT.equals(intent.getAction())) {
                int resultCode = intent.getIntExtra(WidgetTrampolineActivity.EXTRA_RESULT_CODE,
                        RESULT_CANCELED);
                Intent data = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
                handlePickerResult(resultCode, data);
            }
        }
    };
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Flags.flexibleControlBar()) {
            ControlBarDebugUtils.enableDebugActivityIfDebuggable(this);
        }

        getTheme().applyStyle(R.style.CarLauncherActivityThemeOverlay, true);
        setContentView(R.layout.widget_host_activity);

        // Initialize Home Cards Manager
        mHomeCardManager = createHomeCardManager();

        // Initialize UI elements and RecyclerView
        mRecyclerView = findViewById(R.id.widget_recycler_view);
        mAdapter = new WidgetHostAdapter(this, mHomeCardManager);
        mRecyclerView.setAdapter(mAdapter);

        mSnapHelper = new WidgetSnapHelper(this);
        mSnapHelper.attachToRecyclerView(mRecyclerView);

        if (Flags.widgets()) {
            mCarAppWidgetHost = new CarAppWidgetHost(this, getResources().getInteger(
                    R.integer.config_appwidget_host_id));
            mWidgetFlowController = createWidgetFlowController();
            mAdapter.setInteractionListener(mWidgetFlowController);

            float moveThreshold = getResources().getFloat(R.dimen.widget_drag_move_threshold);
            int minDragScrollVelocity = getResources().getDimensionPixelSize(
                    R.dimen.config_min_drag_scroll_velocity);
            int maxDragScrollVelocity = getResources().getDimensionPixelSize(
                    R.dimen.config_max_drag_scroll_velocity);
            WidgetTouchHelperCallback callback = new WidgetTouchHelperCallback(
                    mAdapter, mWidgetFlowController, moveThreshold,
                    minDragScrollVelocity, maxDragScrollVelocity);

            ItemTouchHelper touchHelper = new ItemTouchHelper(callback);
            touchHelper.attachToRecyclerView(mRecyclerView);

            // Add resize handle touch listener first to intercept handle touches
            if (Flags.widgetResizing()) {
                mRecyclerView.addOnItemTouchListener(new WidgetResizeItemTouchListener());
            }

            // Add custom long-press detection that respects requestDisallowInterceptTouchEvent
            mRecyclerView.addOnItemTouchListener(
                    new WidgetDragTouchListener(mRecyclerView, touchHelper));

            mViewModel = acquireViewModel();
            mViewModel.getActiveWidgets().observe(this, this::onActiveWidgetsChanged);

            mRecyclerView.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            mRecyclerView.getViewTreeObserver()
                                    .removeOnGlobalLayoutListener(this);
                            if (DEBUG) {
                                Log.d(TAG, "Layout complete, updating ViewModel");
                            }
                            mViewModel.setLayoutComplete(true);
                        }
                    });

            mRequestPinFlowHandler = createRequestPinFlowHandler();
            mRequestPinFlowHandler.restoreState(savedInstanceState);
            registerReceiver(mPickerResultReceiver,
                    new IntentFilter(ACTION_WIDGET_PICK_RESULT),
                    Context.RECEIVER_NOT_EXPORTED);
            mRequestPinFlowHandler.register();
        } else {
            mAdapter.setItems(List.of(new WidgetItem.HomeCardItem()));
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mRequestPinFlowHandler != null) {
            mRequestPinFlowHandler.saveState(outState);
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        Token.applyOemTokenStyle(this);
        getTheme().applyStyle(R.style.CarLauncherActivityThemeOverlay, true);

        if (mWidgetFlowController != null) {
            mWidgetFlowController.onConfigurationChanged();
        }

        if (mRecyclerView == null) {
            return;
        }
        mRecyclerView.setBackground(getDrawable(R.drawable.widget_host_background));

        int scrollPos = RecyclerView.NO_POSITION;
        int scrollOffset = 0;
        if (mRecyclerView.getLayoutManager() instanceof LinearLayoutManager lm) {
            scrollPos = lm.findFirstVisibleItemPosition();
            if (scrollPos != RecyclerView.NO_POSITION) {
                View firstView = lm.findViewByPosition(scrollPos);
                if (firstView != null) {
                    boolean isHorizontal = lm.getOrientation() == RecyclerView.HORIZONTAL;
                    OrientationHelper helper = isHorizontal
                            ? OrientationHelper.createHorizontalHelper(lm)
                            : OrientationHelper.createVerticalHelper(lm);
                    boolean isRtl = isHorizontal
                            && lm.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

                    scrollOffset = isRtl
                            ? helper.getEndAfterPadding() - helper.getDecoratedEnd(firstView)
                            : helper.getDecoratedStart(firstView) - helper.getStartAfterPadding();
                }
            }
        }

        // Temporarily disable item animator to avoid visual flicker during adapter reset.
        if (mRecyclerView.getItemAnimator() != null) {
            RecyclerView.ItemAnimator originalAnimator = mRecyclerView.getItemAnimator();
            mRecyclerView.setItemAnimator(null);
            mRecyclerView.post(() -> {
                if (mRecyclerView.getItemAnimator() == null) {
                    mRecyclerView.setItemAnimator(originalAnimator);
                }
            });
        }

        // Clear recycled pool and re-attach adapter to force view re-inflation with updated theme.
        mRecyclerView.setAdapter(null);
        mRecyclerView.getRecycledViewPool().clear();
        mRecyclerView.setAdapter(mAdapter);

        if (mRecyclerView.getLayoutManager() instanceof LinearLayoutManager lm
                && scrollPos != RecyclerView.NO_POSITION) {
            lm.scrollToPositionWithOffset(scrollPos, scrollOffset);
        }

        if (mSnapHelper != null) {
            mRecyclerView.post(() -> mSnapHelper.snapToTargetView());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (Flags.widgets()) {
            unregisterReceiver(mPickerResultReceiver);
        }
        if (mRequestPinFlowHandler != null) {
            mRequestPinFlowHandler.unregister();
        }
    }



    @VisibleForTesting
    WidgetFlowController createWidgetFlowController() {
        return new WidgetFlowController(this, mAdapter, mCarAppWidgetHost);
    }

    @VisibleForTesting
    RequestPinFlowHandler createRequestPinFlowHandler() {
        return new RequestPinFlowHandler(this,
                AppWidgetManager.getInstance(this), mCarAppWidgetHost);
    }

    @VisibleForTesting
    WidgetHostViewModel acquireViewModel() {
        return new ViewModelProvider(this).get(WidgetHostViewModel.class);
    }

    @VisibleForTesting
    HomeCardManager createHomeCardManager() {
        return new HomeCardManager(this);
    }

    private void handlePickerResult(int resultCode, @Nullable Intent data) {
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        ComponentName provider = data.getParcelableExtra(
                AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName.class);
        if (provider == null) {
            return;
        }
        WidgetRepository.getInstance(WidgetHostActivity.this)
                .addWidget(provider);
    }

    private void onActiveWidgetsChanged(@Nullable List<WidgetConfiguration> widgets) {
        if (widgets == null) {
            return;
        }
        int newWidgetCount = widgets.size();
        boolean itemAdded = mPrevWidgetCount != -1 && newWidgetCount > mPrevWidgetCount;
        mPrevWidgetCount = newWidgetCount;

        mWidgetFlowController.syncWidgets(widgets);

        if (itemAdded) {
            // Position of the newly added widget (before Add Button)
            int position = mAdapter.getItemCount() - 2;
            if (position >= 0) {
                smoothScrollToPosition(position);
            }
        }
    }

    void smoothScrollToPosition(int position) {
        RecyclerView.LayoutManager layoutManager = mRecyclerView.getLayoutManager();
        if (layoutManager instanceof LinearLayoutManager) {
            RecyclerView.SmoothScroller smoothScroller =
                    new LinearSmoothScroller(WidgetHostActivity.this) {
                        @Override
                        protected int getHorizontalSnapPreference() {
                            return SNAP_TO_START;
                        }

                        @Override
                        protected int getVerticalSnapPreference() {
                            return SNAP_TO_START;
                        }
                    };
            smoothScroller.setTargetPosition(position);
            layoutManager.startSmoothScroll(smoothScroller);
        } else {
            mRecyclerView.smoothScrollToPosition(position);
        }
    }
}
