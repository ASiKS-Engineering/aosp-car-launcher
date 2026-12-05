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

package com.android.car.carlauncher.recyclerview;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;
import android.graphics.Rect;
import android.view.DragEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.AppGridPageSnapper.AppGridPageSnapCallback;
import com.android.car.carlauncher.AppMetaData;
import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AppItemViewHolderTest {

    private Context mContext;
    private AppItemViewHolder.AppItemDragCallback mMockDragCallback;
    private AppGridPageSnapCallback mMockSnapCallback;
    private View mItemView;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mMockDragCallback = mock(AppItemViewHolder.AppItemDragCallback.class);
        mMockSnapCallback = mock(AppGridPageSnapCallback.class);

        // Build the required view hierarchy programmatically to avoid theme inflation issues
        FrameLayout rootView = new FrameLayout(mContext);
        LinearLayout appItemView = new LinearLayout(mContext);
        appItemView.setId(R.id.app_item);

        ImageView appIcon = new ImageView(mContext);
        appIcon.setId(R.id.app_icon);

        TextView appName = new TextView(mContext);
        appName.setId(R.id.app_name);

        appItemView.addView(appIcon);
        appItemView.addView(appName);
        rootView.addView(appItemView);

        mItemView = rootView;
    }

    private Context getContextWrapper(boolean allowReordering) {
        Context baseContext = ApplicationProvider.getApplicationContext();
        return new ContextWrapper(baseContext) {
            private final Resources mResourcesWrapper =
                    new Resources(baseContext.getAssets(),
                            baseContext.getResources().getDisplayMetrics(),
                            baseContext.getResources().getConfiguration()) {
                        @Override
                        public boolean getBoolean(int id) throws NotFoundException {
                            if (id == R.bool.config_allow_reordering) {
                                return allowReordering;
                            }
                            return super.getBoolean(id);
                        }
                    };

            @Override
            public Resources getResources() {
                return mResourcesWrapper;
            }
        };
    }

    @Test
    public void testDragListener_whenReorderingDisabled_rejectsDropAndDragStart() {
        Context context = getContextWrapper(/* allowReordering= */ false);

        AppItemViewHolder holder = new AppItemViewHolder(mItemView, context,
                mMockDragCallback, mMockSnapCallback);

        AppMetaData mockAppMetaData = mock(AppMetaData.class);
        when(mockAppMetaData.getDisplayName()).thenReturn("Test App");
        when(mockAppMetaData.getIcon())
                .thenReturn(mContext.getDrawable(R.drawable.app_item_highlight));
        ComponentName componentName = new ComponentName("pkg", "cls");
        when(mockAppMetaData.getComponentName()).thenReturn(componentName);

        AppItemViewHolder.BindInfo bindInfo = new AppItemViewHolder.BindInfo(false, new Rect());
        holder.bind(mockAppMetaData, bindInfo);

        // Instantiate the package-private inner class listener associated with this holder
        View.OnDragListener dragListener = holder.new AppItemOnDragListener();
        assertNotNull(dragListener);

        // ACTION_DRAG_STARTED for non-selected holder should return false when reordering is off
        DragEvent dragStartedEvent = mock(DragEvent.class);
        when(dragStartedEvent.getAction()).thenReturn(DragEvent.ACTION_DRAG_STARTED);
        assertFalse(dragListener.onDrag(mItemView, dragStartedEvent));

        // ACTION_DROP should return false when reordering is disabled
        DragEvent dropEvent = mock(DragEvent.class);
        when(dropEvent.getAction()).thenReturn(DragEvent.ACTION_DROP);
        assertFalse(dragListener.onDrag(mItemView, dropEvent));

        // Verify that drop payload callback notifyItemDropped was never called
        verify(mMockDragCallback, never()).notifyItemDropped(any());
    }

    @Test
    public void testDragListener_whenReorderingEnabled_acceptsDragStart() {
        Context context = getContextWrapper(/* allowReordering= */ true);

        AppItemViewHolder holder = new AppItemViewHolder(mItemView, context,
                mMockDragCallback, mMockSnapCallback);
        // Instantiate the package-private inner class listener associated with this holder
        View.OnDragListener dragListener = holder.new AppItemOnDragListener();
        assertNotNull(dragListener);

        // ACTION_DRAG_STARTED should return true when reordering is allowed
        DragEvent dragStartedEvent = mock(DragEvent.class);
        when(dragStartedEvent.getAction()).thenReturn(DragEvent.ACTION_DRAG_STARTED);
        assertTrue(dragListener.onDrag(mItemView, dragStartedEvent));
    }
}
