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

package com.android.car.carlauncher.widgets.picker;

import static com.google.common.truth.Truth.assertThat;

import android.graphics.drawable.Drawable;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;


@RunWith(AndroidJUnit4.class)
public class WidgetFilterItemTest {

    @Mock
    private Drawable mMockIcon;

    /**
     * Setup mocks.
     */
    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
    }

    /**
     * Tests the state management of WidgetFilterItem.
     */
    @Test
    public void testWidgetFilterItemStateManagement() {
        String label = "Test Label";
        String packageName = "com.test.package";

        WidgetFilterItem widgetFilterItem = new WidgetFilterItem(label, mMockIcon, packageName);

        assertThat(widgetFilterItem.getLabel()).isEqualTo(label);
        assertThat(widgetFilterItem.getIcon()).isEqualTo(mMockIcon);
        assertThat(widgetFilterItem.getPackageName()).isEqualTo(packageName);
    }
}
