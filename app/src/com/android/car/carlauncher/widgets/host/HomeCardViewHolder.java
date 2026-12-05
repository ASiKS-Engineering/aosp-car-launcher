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

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.AdaptiveControlBar;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.FlexibleControlBarController;

/**
 * ViewHolder for the Home Card fragment container.
 */
public class HomeCardViewHolder extends OverlayViewHolder {
    private static final String TAG = "HomeCardViewHolder";
    private boolean mInitialized = false;
    private FlexibleControlBarController mController;
    private final WidgetResizeHelper mResizeHelper;

    public HomeCardViewHolder(@NonNull View itemView) {
        super(itemView);
        mResizeHelper = new WidgetResizeHelper(itemView, itemView);
        // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
        if (!Flags.flexibleControlBar()) {
            setIsRecyclable(false);
        } else {
            AdaptiveControlBar controlBar = itemView.findViewById(R.id.adaptive_control_bar);
            if (controlBar != null) {
                FragmentActivity activity = findActivity(itemView.getContext());
                if (activity != null) {
                    mController = new FlexibleControlBarController(
                            itemView.getContext(),
                            controlBar,
                            activity
                    );
                    initializeFlexibleControlBar();
                } else {
                    Log.w(TAG, "Context is not a FragmentActivity, "
                            + "controller will not be initialized.");
                }
            } else {
                Log.e(TAG, "AdaptiveControlBar not found in layout!");
            }
        }
    }

    private static FragmentActivity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof FragmentActivity) {
                return (FragmentActivity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public boolean isInitialized() {
        return mInitialized;
    }

    public void setInitialized(boolean initialized) {
        mInitialized = initialized;
    }

    /**
     * Binds the Home Card item, overlay state, and interaction listeners.
     */
    public void bind(@NonNull WidgetItem.HomeCardItem homeCard,
            boolean showOverlay,
            @Nullable WidgetInteractionListener interactionListener,
            @NonNull OverlayStateListener overlayListener) {
        bindOverlay(showOverlay, overlayListener, /* onRemove= */ null);

        Context context = itemView.getContext();
        boolean isLandscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        if (Flags.widgetResizing()) {
            updateSize(homeCard);
        }

        setupResizeHandles(showOverlay, isLandscape, interactionListener);
    }

    /** Updates the size of the home card view based on the item dimensions. */
    public void updateSize(WidgetItem.HomeCardItem homeCard) {
        if (!Flags.widgetResizing()) {
            return;
        }
        Context context = itemView.getContext();
        boolean isLandscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        ViewGroup.LayoutParams lp = itemView.getLayoutParams();
        int defaultMediaCardSize = context.getResources().getDimensionPixelSize(
                R.dimen.widget_media_card_size);

        if (isLandscape) {
            lp.width = (homeCard.width() > 0) ? homeCard.width() : defaultMediaCardSize;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        } else {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = (homeCard.height() > 0) ? homeCard.height() : defaultMediaCardSize;
        }
        itemView.setLayoutParams(lp);
    }

    private void initializeFlexibleControlBar() {
        itemView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                bindControlBar();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                unbindControlBar();
            }
        });
    }

    private void bindControlBar() {
        if (mController == null) {
            return;
        }

        LifecycleOwner lifecycleOwner = ViewTreeLifecycleOwner.get(itemView);
        if (lifecycleOwner == null) {
            Log.e(TAG, "ViewTreeLifecycleOwner not found! Falling back to Activity lifecycle.");
            lifecycleOwner = findActivity(itemView.getContext());
        }

        if (lifecycleOwner == null) {
            Log.e(TAG, "LifecycleOwner is null! Cannot bind control bar.");
            return;
        }

        mController.setupAndBind(lifecycleOwner);
    }

    /**
     * Unbinds the controller, releasing observers.
     */
    public void unbind() {
        unbindControlBar();
    }

    private void unbindControlBar() {
        if (mController != null) {
            mController.unbind();
        }
    }

    void updateOverlayState(
            boolean showOverlay, @Nullable WidgetInteractionListener interactionListener) {
        setShowOverlay(showOverlay);
        Context context = itemView.getContext();
        boolean isLandscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        setupResizeHandles(showOverlay, isLandscape, interactionListener);
    }

    private void setupResizeHandles(
            boolean showOverlay,
            boolean isLandscape,
            @Nullable WidgetInteractionListener interactionListener) {
        if (!Flags.widgetResizing()) {
            return;
        }
        Context context = itemView.getContext();
        int minResId = isLandscape ? R.dimen.widget_resize_min_width
                : R.dimen.widget_resize_min_height;
        int maxResId = isLandscape ? R.dimen.widget_resize_max_width
                : R.dimen.widget_resize_max_height;
        int minSize = context.getResources().getDimensionPixelSize(minResId);
        int maxSize = context.getResources().getDimensionPixelSize(maxResId);

        mResizeHelper.setupResizeHandles(
                showOverlay,
                isLandscape,
                minSize,
                maxSize,
                createResizeListener(isLandscape, interactionListener)
        );
    }

    private void updateWidth(int width) {
        ViewGroup.LayoutParams lp = itemView.getLayoutParams();
        lp.width = width;
        itemView.setLayoutParams(lp);
    }

    private void updateHeight(int height) {
        ViewGroup.LayoutParams lp = itemView.getLayoutParams();
        lp.height = height;
        itemView.setLayoutParams(lp);
    }

    private WidgetResizeTouchListener.OnResizeListener createResizeListener(
            boolean isWidth, WidgetInteractionListener listener) {
        return new WidgetResizeTouchListener.OnResizeListener() {
            @Override
            public void onResizeStart() {
                if (listener != null) {
                    listener.onResizeStart();
                }
            }

            @Override
            public void onResize(int newSize) {
                if (isWidth) {
                    updateWidth(newSize);
                } else {
                    updateHeight(newSize);
                }
            }

            @Override
            public void onResizeComplete(int finalSize) {
                if (listener == null) {
                    return;
                }
                if (isWidth) {
                    listener.onHomeCardResize(finalSize, -1);
                } else {
                    listener.onHomeCardResize(-1, finalSize);
                }
            }
        };
    }
}
