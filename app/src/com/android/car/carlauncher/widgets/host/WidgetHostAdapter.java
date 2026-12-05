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
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.HomeCardManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * RecyclerView Adapter for hosting the Media Card and App Widgets.
 * Delegates list diffing and updates to custom {@link WidgetsDiffer}.
 */
public class WidgetHostAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final String TAG = "WidgetHostAdapter";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final int TYPE_HOME_CARD = 0;

    static final int TYPE_WIDGET = 1;
    @VisibleForTesting
    static final int TYPE_ADD_WIDGET_BUTTON = 2;
    public static final String PAYLOAD_TOGGLE_OVERLAY = "PAYLOAD_TOGGLE_OVERLAY";
    public static final String PAYLOAD_RESIZE = "PAYLOAD_RESIZE";

    private final HomeCardManager mHomeCardManager;
    private final List<WidgetItem> mList = new ArrayList<>();

    private WidgetInteractionListener mInteractionListener;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mDismissRunnable = this::dismissAllOverlays;
    private static final long OVERLAY_AUTO_DISMISS_TIMEOUT_MS = 5000;

    private final OverlayViewHolder.OverlayStateListener mOverlayStateListener =
            new OverlayViewHolder.OverlayStateListener() {

                @Override
                public void onOverlayDismissed() {
                    dismissAllOverlays();
                }
            };

    public WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager) {
        mHomeCardManager = homeCardManager;
    }

    /**
     * Sets the listener for widget interactions.
     */
    public void setInteractionListener(@Nullable WidgetInteractionListener listener) {
        mInteractionListener = listener;
    }

    /**
     * Publishes a new state list of WidgetItems, preserving any currently active overlay and
     * animating any differences asynchronously.
     */
    public void setItems(@NonNull List<WidgetItem> newItems) {
        setItems(newItems, true);
    }

    /**
     * Updates the adapter's list and calculates differences.
     *
     * @param newItems the new list of items.
     * @param preserveOverlay if true, preserves the overlay state of existing items.
     */
    public void setItems(@NonNull List<WidgetItem> newItems, boolean preserveOverlay) {
        if (DEBUG) {
            Log.d(TAG, "setItems: newItems=" + newItems.stream().map(Object::toString)
                    .collect(Collectors.joining(", ")) + ", preserve=" + preserveOverlay);
        }
        final String finalActiveOverlayConfigId;
        final boolean finalIsHomeCardOverlayActive;

        // If preserveOverlay is true, we check if there is any active overlay in the current list.
        // This is to prevent background repository updates from accidentally dismissing an
        // active overlay that the user is currently interacting with.
        if (preserveOverlay) {
            finalActiveOverlayConfigId = mList.stream()
                    .filter(WidgetItem.AppWidgetItem.class::isInstance)
                    .map(WidgetItem.AppWidgetItem.class::cast)
                    .filter(WidgetItem.AppWidgetItem::showOverlay)
                    .map(WidgetItem.AppWidgetItem::widgetConfigId)
                    .findFirst()
                    .orElse(null);

            finalIsHomeCardOverlayActive = mList.stream()
                    .filter(WidgetItem.HomeCardItem.class::isInstance)
                    .map(WidgetItem.HomeCardItem.class::cast)
                    .anyMatch(WidgetItem.HomeCardItem::showOverlay);
        } else {
            // When preserveOverlay is false (e.g. during explicit dismissal), we bypass the lookup,
            // allowing the new list's overlay state (false) to be applied.
            finalActiveOverlayConfigId = null;
            finalIsHomeCardOverlayActive = false;
        }

        List<WidgetItem> targetList = newItems;
        // Apply the active overlay state to the matching item in the new list to preserve it.
        if (finalActiveOverlayConfigId != null || finalIsHomeCardOverlayActive) {
            targetList = newItems.stream().map(item -> {
                if ((item instanceof WidgetItem.AppWidgetItem appWidget
                        && appWidget.widgetConfigId().equals(finalActiveOverlayConfigId))
                        || (item instanceof WidgetItem.HomeCardItem
                        && finalIsHomeCardOverlayActive)) {
                    return item.withOverlay(true);
                }
                return item;
            }).collect(Collectors.toList());
        }

        final List<WidgetItem> oldList = new ArrayList<>(mList);
        final List<WidgetItem> newList = targetList;

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldList.size();
            }

            @Override
            public int getNewListSize() {
                return newList.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return DIFF_CALLBACK.areItemsTheSame(
                        oldList.get(oldItemPosition), newList.get(newItemPosition));
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return DIFF_CALLBACK.areContentsTheSame(
                        oldList.get(oldItemPosition), newList.get(newItemPosition));
            }

            @Nullable
            @Override
            public Object getChangePayload(int oldItemPosition, int newItemPosition) {
                return DIFF_CALLBACK.getChangePayload(
                        oldList.get(oldItemPosition), newList.get(newItemPosition));
            }
        });

        mList.clear();
        mList.addAll(newList);
        diffResult.dispatchUpdatesTo(this);
    }

    @Override
    public int getItemCount() {
        int count = mList.size();
        if (DEBUG) {
            Log.d(TAG, "getItemCount: count=" + count);
        }
        return count;
    }

    @Override
    public int getItemViewType(int position) {
        WidgetItem item = mList.get(position);
        if (item instanceof WidgetItem.HomeCardItem) {
            return TYPE_HOME_CARD;
        } else if (item instanceof WidgetItem.AddWidgetButtonItem) {
            return TYPE_ADD_WIDGET_BUTTON;
        } else if (item instanceof WidgetItem.AppWidgetItem) {
            return TYPE_WIDGET;
        }
        throw new IllegalArgumentException("Unknown item type: " + item.getClass().getName());
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HOME_CARD) {
            // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
            int layoutRes = Flags.flexibleControlBar()
                    ? R.layout.flexible_control_bar_container
                    : R.layout.control_bar_container;
            View view = inflater.inflate(layoutRes, parent, false);
            return new HomeCardViewHolder(view);
        } else if (viewType == TYPE_ADD_WIDGET_BUTTON) {
            View view = inflater.inflate(R.layout.widget_add_button_item, parent, false);
            return new AddWidgetViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.widget_container_item, parent, false);
            return new WidgetViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        WidgetItem item = mList.get(position);
        if (DEBUG) {
            Log.d(TAG, "onBindViewHolder: position=" + position + ", item=" + item
                    + ", holder=" + holder.getClass().getSimpleName());
        }
        if (holder instanceof HomeCardViewHolder homeCardHolder
                && item instanceof WidgetItem.HomeCardItem homeItem) {
            homeCardHolder.bind(homeItem, homeItem.showOverlay(),
                    mInteractionListener, mOverlayStateListener);
            return;
        }

        if (holder instanceof WidgetViewHolder widgetHolder
                && item instanceof WidgetItem.AppWidgetItem appWidget) {
            widgetHolder.bind(appWidget, appWidget.showOverlay(), mInteractionListener,
                    mOverlayStateListener);
            return;
        }

        if (holder instanceof AddWidgetViewHolder addHolder) {
            addHolder.bind(mInteractionListener);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position,
            @NonNull List<Object> payloads) {
        boolean payloadChangeApplied = false;
        WidgetItem item = mList.get(position);
        for (Object payload : payloads) {
            boolean isToggleOverlay = payload.equals(PAYLOAD_TOGGLE_OVERLAY)
                    || (Flags.widgetResizing()
                            && payload instanceof List
                            && ((List<?>) payload).contains(PAYLOAD_TOGGLE_OVERLAY));
            boolean isResize = Flags.widgetResizing()
                    && (payload.equals(PAYLOAD_RESIZE)
                            || (payload instanceof List
                                    && ((List<?>) payload).contains(PAYLOAD_RESIZE)));

            if (isToggleOverlay) {
                if (holder instanceof HomeCardViewHolder homeCardHolder
                        && item instanceof WidgetItem.HomeCardItem homeItem) {
                    payloadChangeApplied = true;
                    homeCardHolder.updateOverlayState(homeItem.showOverlay(), mInteractionListener);
                } else if (holder instanceof WidgetViewHolder widgetHolder
                        && item instanceof WidgetItem.AppWidgetItem appWidget) {
                    payloadChangeApplied = true;
                    widgetHolder.updateOverlayState(appWidget.showOverlay(), appWidget,
                            mInteractionListener);
                }
            }
            if (isResize && Flags.widgetResizing()) {
                if (holder instanceof WidgetViewHolder widgetHolder
                        && item instanceof WidgetItem.AppWidgetItem appWidget) {
                    payloadChangeApplied = true;
                    widgetHolder.updateSize(appWidget);
                } else if (holder instanceof HomeCardViewHolder homeCardHolder
                        && item instanceof WidgetItem.HomeCardItem homeItem) {
                    payloadChangeApplied = true;
                    homeCardHolder.updateSize(homeItem);
                }
            }
        }

        if (payloadChangeApplied) {
            return;
        }

        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (!(holder instanceof HomeCardViewHolder)) {
            return;
        }
        HomeCardViewHolder homeCardHolder = (HomeCardViewHolder) holder;
        if (homeCardHolder.isInitialized()) {
            return;
        }
        homeCardHolder.setInitialized(true);
        // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
        if (!Flags.flexibleControlBar()) {
            ViewGroup container = homeCardHolder.itemView.findViewById(R.id.control_bar_area);
            mHomeCardManager.bindContainer(container);
        }
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof WidgetViewHolder widgetHolder) {
            widgetHolder.unbind();
        } else if (holder instanceof HomeCardViewHolder homeCardHolder) {
            // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
            if (Flags.flexibleControlBar()) {
                homeCardHolder.unbind();
            }
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (!(holder instanceof HomeCardViewHolder)) {
            return;
        }
        HomeCardViewHolder homeCardHolder = (HomeCardViewHolder) holder;
        homeCardHolder.setInitialized(false);
        // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
        if (!Flags.flexibleControlBar()) {
            mHomeCardManager.unbindContainer();
        }
    }

    /**
     * Activates the overlay for the item at the target position, dismissing others.
     */
    public void activateOverlay(int targetPosition) {
        mHandler.removeCallbacks(mDismissRunnable);
        List<WidgetItem> currentList = mList;
        if (targetPosition < 0 || targetPosition >= currentList.size()) {
            return;
        }

        List<WidgetItem> updatedList = new ArrayList<>(currentList.size());
        for (int i = 0; i < currentList.size(); i++) {
            WidgetItem item = currentList.get(i);
            boolean showOverlay = (i == targetPosition);
            updatedList.add(item.withOverlay(showOverlay));
        }
        setItems(updatedList, false);
    }

    public void onItemMoved(int fromPosition, int toPosition) {
        if (DEBUG) {
            Log.d(TAG, "onItemMoved: from=" + fromPosition + ", to=" + toPosition);
        }
        WidgetItem item = mList.remove(fromPosition);
        mList.add(toPosition, item);
        notifyItemMoved(fromPosition, toPosition);
    }

    @NonNull
    public List<WidgetItem> getCurrentList() {
        return Collections.unmodifiableList(mList);
    }

    public void dismissAllOverlays() {
        mHandler.removeCallbacks(mDismissRunnable);
        List<WidgetItem> updatedList = mList.stream()
                .map(item -> item.withOverlay(false))
                .collect(Collectors.toList());

        setItems(updatedList, false);
    }

    private static final DiffUtil.ItemCallback<WidgetItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.HomeCardItem
                            && newItem instanceof WidgetItem.HomeCardItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AddWidgetButtonItem
                            && newItem instanceof WidgetItem.AddWidgetButtonItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        return Objects.equals(
                                oldWidget.widgetConfigId(), newWidget.widgetConfigId())
                                && oldWidget.appWidgetId() == newWidget.appWidgetId();
                    }
                    return false;
                }

                @Override
                public boolean areContentsTheSame(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.HomeCardItem oldHome
                            && newItem instanceof WidgetItem.HomeCardItem newHome) {
                        boolean same = oldHome.showOverlay() == newHome.showOverlay();
                        if (Flags.widgetResizing()) {
                            same = same && oldHome.width() == newHome.width()
                                    && oldHome.height() == newHome.height();
                        }
                        return same;
                    }
                    if (oldItem instanceof WidgetItem.AddWidgetButtonItem
                            && newItem instanceof WidgetItem.AddWidgetButtonItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        boolean same = Objects.equals(oldWidget.widgetView(),
                                newWidget.widgetView())
                                && oldWidget.showOverlay() == newWidget.showOverlay();
                        if (Flags.widgetResizing()) {
                            same = same && oldWidget.width() == newWidget.width()
                                    && oldWidget.height() == newWidget.height();
                        }
                        return same;
                    }
                    return false;
                }

                @Override
                public Object getChangePayload(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        boolean overlayChanged = oldWidget.showOverlay() != newWidget.showOverlay();
                        boolean sizeChanged = Flags.widgetResizing()
                                && (oldWidget.width() != newWidget.width()
                                    || oldWidget.height() != newWidget.height());
                        boolean sameWidgetView =
                                Objects.equals(oldWidget.widgetView(), newWidget.widgetView());
                        if (sameWidgetView) {
                            if (overlayChanged && sizeChanged) {
                                return List.of(PAYLOAD_TOGGLE_OVERLAY, PAYLOAD_RESIZE);
                            } else if (overlayChanged) {
                                return PAYLOAD_TOGGLE_OVERLAY;
                            } else if (sizeChanged) {
                                return PAYLOAD_RESIZE;
                            }
                        }
                    }
                    if (oldItem instanceof WidgetItem.HomeCardItem oldHome
                            && newItem instanceof WidgetItem.HomeCardItem newHome) {
                        boolean sizeChanged = Flags.widgetResizing()
                                && (oldHome.width() != newHome.width()
                                    || oldHome.height() != newHome.height());
                        boolean overlayChanged = oldHome.showOverlay() != newHome.showOverlay();
                        if (sizeChanged && overlayChanged) {
                            return List.of(PAYLOAD_TOGGLE_OVERLAY, PAYLOAD_RESIZE);
                        } else if (sizeChanged) {
                            return PAYLOAD_RESIZE;
                        } else if (overlayChanged) {
                            return PAYLOAD_TOGGLE_OVERLAY;
                        }
                    }
                    return null;
                }
            };

    /**
     * Schedules auto-dismissal of all overlays after a delay.
     */
    public void scheduleDismissAllOverlays() {
        mHandler.removeCallbacks(mDismissRunnable);
        mHandler.postDelayed(mDismissRunnable, OVERLAY_AUTO_DISMISS_TIMEOUT_MS);
    }

    /**
     * Cancels any scheduled auto-dismissal of overlays.
     */
    public void cancelScheduledDismiss() {
        if (DEBUG) {
            Log.d(TAG, "cancelScheduledDismiss");
        }
        mHandler.removeCallbacks(mDismissRunnable);
    }
}
