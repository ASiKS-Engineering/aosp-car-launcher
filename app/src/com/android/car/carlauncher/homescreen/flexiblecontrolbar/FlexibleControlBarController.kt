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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar

import android.app.Application
import android.content.Context
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import com.android.car.carlauncher.MediaSessionUtils
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * Controller for the [AdaptiveControlBar].
 * Fetches required ViewModels and manages the [FlexibleControlBarBinder] lifecycle.
 */
class FlexibleControlBarController(
    private val context: Context,
    private val controlBar: AdaptiveControlBar,
    private val viewModelStoreOwner: ViewModelStoreOwner
) {
    private var binder: FlexibleControlBarBinder? = null
    private val application = context.applicationContext as Application

    /**
     * Initializes the ViewModels and binds them to the [AdaptiveControlBar].
     */
    fun setupAndBind(lifecycleOwner: LifecycleOwner) {
        if (binder != null) {
            return
        }

        val playbackCardVM = ViewModelProvider(
            viewModelStoreOwner
        ).get(PlaybackCardViewModel::class.java)
        if (playbackCardVM.needsInitialization()) {
            val models = MediaSessionUtils.getMediaModels(application)
            playbackCardVM.init(models)
        }

        val playbackVM = playbackCardVM.playbackViewModel

        val mediaVM = ViewModelProvider(
            viewModelStoreOwner,
            MediaViewModel.Factory(application, playbackVM)
        ).get(MediaViewModel::class.java)

        val dialerVM = ViewModelProvider(
            viewModelStoreOwner,
            DialerViewModel.Factory(application)
        ).get(DialerViewModel::class.java)

        binder = FlexibleControlBarBinder(
            context,
            lifecycleOwner,
            controlBar,
            mediaVM,
            dialerVM,
            playbackVM,
            playbackCardVM
        ).apply {
            bind()
        }
    }

    /**
     * Unbinds and destroys the binder, releasing observers.
     */
    fun unbind() {
        binder?.destroy()
        binder = null
    }
}
