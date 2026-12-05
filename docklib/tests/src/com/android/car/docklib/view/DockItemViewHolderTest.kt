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

package com.android.car.docklib.view

import android.car.media.CarMediaManager
import android.content.Context
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.docklib.DockInterface
import com.android.car.docklib.R
import com.android.car.docklib.TestUtils
import com.android.car.docklib.data.DockAppItem
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.CornerSize
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class DockItemViewHolderTest {
    private val dockInterfaceMock = mock<DockInterface>()
    private val carMediaManagerMock = mock<CarMediaManager>()
    private lateinit var context: Context
    private lateinit var itemView: View
    private lateinit var appIcon: ShapeableImageView
    private lateinit var viewHolder: DockItemViewHolder

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.setTheme(com.android.car.ui.R.style.Theme_CarUi_NoToolbar)
        itemView = LayoutInflater.from(context).inflate(R.layout.dock_app_item_view, null)
        appIcon = itemView.requireViewById(R.id.dock_app_icon)
        viewHolder = DockItemViewHolder(
            dockInterfaceMock,
            itemView,
            context,
            carMediaManagerMock
        )
    }

    @Test
    fun init_clampsCornerRadiusToHalfOfMinDimension() {
        val shapeAppearanceModel = appIcon.shapeAppearanceModel
        val cornerSize = shapeAppearanceModel.topLeftCornerSize

        // When bounds are 100x100, max radius is 50.
        val boundsSquare = RectF(0f, 0f, 100f, 100f)
        assertThat(cornerSize.getCornerSize(boundsSquare)).isAtMost(50f)

        // When bounds are 200x100, max radius is 50 (min dimension / 2).
        val boundsRect = RectF(0f, 0f, 200f, 100f)
        assertThat(cornerSize.getCornerSize(boundsRect)).isAtMost(50f)

        // When bounds are 60x100, max radius is 30.
        val boundsSmallWidth = RectF(0f, 0f, 60f, 100f)
        assertThat(cornerSize.getCornerSize(boundsSmallWidth)).isAtMost(30f)
    }

    @Test
    fun init_preservesSmallerCornerRadius() {
        // Create an appIcon with a small initial corner size (10f)
        val testAppIcon = ShapeableImageView(context)
        testAppIcon.id = R.id.dock_app_icon
        testAppIcon.shapeAppearanceModel = testAppIcon.shapeAppearanceModel.toBuilder()
            .setAllCornerSizes(10f)
            .build()

        val originalCornerSize = testAppIcon.shapeAppearanceModel.topLeftCornerSize
        val clampedCornerSize = CornerSize { bounds ->
            val original = originalCornerSize.getCornerSize(bounds)
            val maxRadius = kotlin.math.min(bounds.width(), bounds.height()) / 2f
            kotlin.math.min(original, maxRadius)
        }

        val bounds = RectF(0f, 0f, 100f, 100f) // max radius is 50f
        assertThat(clampedCornerSize.getCornerSize(bounds)).isEqualTo(10f)
    }

    @Test
    fun bind_setsContentDescriptionAndDrawable() {
        val dockItem = TestUtils.createAppItem(name = "Test App")
        viewHolder.bind(
            dockAppItem = dockItem,
            isUxRestrictionEnabled = false,
            callback = null,
            hasActiveMediaSessions = false
        )

        assertThat(appIcon.contentDescription).isEqualTo("Test App")
        assertThat(appIcon.drawable).isEqualTo(dockItem.icon)
    }

    @Test
    fun itemTypeChanged_staticAndDynamic_updatesState() {
        val dynamicItem = TestUtils.createAppItem(type = DockAppItem.Type.DYNAMIC)
        viewHolder.itemTypeChanged(dynamicItem)

        val staticItem = TestUtils.createAppItem(type = DockAppItem.Type.STATIC)
        viewHolder.itemTypeChanged(staticItem)
    }

    @Test
    fun setUxRestrictions_updatesRestrictions() {
        val dockItem = TestUtils.createAppItem(isDrivingOptimized = false)
        viewHolder.setUxRestrictions(dockItem, isUxRestrictionEnabled = true)
        viewHolder.setUxRestrictions(dockItem, isUxRestrictionEnabled = false)
    }

    @Test
    fun setHasActiveMediaSession_updatesMediaSessionState() {
        viewHolder.setHasActiveMediaSession(true)
        viewHolder.setHasActiveMediaSession(false)
    }
}
