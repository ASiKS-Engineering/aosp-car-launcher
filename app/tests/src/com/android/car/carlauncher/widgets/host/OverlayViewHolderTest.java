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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;


import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class OverlayViewHolderTest {

    private Context mContext;

    @Before
    public void setUp() {
        Context appContext = ApplicationProvider.getApplicationContext();
        mContext = new ContextThemeWrapper(appContext,
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
    }

    @Test
    public void testSetShowOverlay() {
        View itemView = inflateItemView();
        TestOverlayViewHolder holder = new TestOverlayViewHolder(itemView);
        View overlayCard = itemView.findViewById(R.id.widget_overlay);
        assertNotNull(overlayCard);

        holder.setShowOverlay(true);
        assertEquals(View.VISIBLE, overlayCard.getVisibility());

        holder.setShowOverlay(false);
        assertEquals(View.GONE, overlayCard.getVisibility());
    }


    private View inflateItemView() {
        return LayoutInflater.from(mContext).inflate(R.layout.widget_container_item, null, false);
    }

    private static class TestOverlayViewHolder extends OverlayViewHolder {
        TestOverlayViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
