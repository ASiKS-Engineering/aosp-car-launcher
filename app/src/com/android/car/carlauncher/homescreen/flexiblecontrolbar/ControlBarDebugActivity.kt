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

import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.android.car.carlauncher.R

/**
 * Activity for testing and debugging the Flexible Control Bar UI layout and responsiveness.
 * Supports dynamic resizing and mode switching via interactive controls or Intent extras.
 */
class ControlBarDebugActivity : AppCompatActivity() {

    private lateinit var widthSeekBar: SeekBar
    private lateinit var heightSeekBar: SeekBar
    private lateinit var typeSwitch: Switch

    private lateinit var controlBar: AdaptiveControlBar
    private lateinit var controller: FlexibleControlBarController

    companion object {
        const val EXTRA_WIDTH = "width"
        const val EXTRA_HEIGHT = "height"
        const val EXTRA_MODE = "mode"
        private const val MODE_DIALER = "dialer"
        private const val MODE_MEDIA = "media"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
        setContentView(R.layout.activity_control_bar_debug)

        val backButton = requireViewById<ImageButton>(R.id.debug_back_button)
        backButton.setOnClickListener {
            finish()
        }

        controlBar = requireViewById(R.id.debug_control_bar)

        controller = FlexibleControlBarController(
            this,
            controlBar,
            this
        )
        controller.setupAndBind(this)

        val dialerVM = ViewModelProvider(
            this,
            DialerViewModel.Factory(application)
        ).get(DialerViewModel::class.java)

        val targetContainer = requireViewById<FrameLayout>(R.id.debug_target_container)
        typeSwitch = requireViewById(R.id.debug_type_switch)

        targetContainer.post {
            // Inject mock call state for visual playground testing
            dialerVM.dialerUiStateLiveData.value = DialerUiState(
                name = "Some Guy",
                status = "+1-234-567-890",
                avatar = null,
                call = null,
                isSelfManaged = false
            )
        }
        val widthLabel = requireViewById<TextView>(R.id.debug_width_label)
        val heightLabel = requireViewById<TextView>(R.id.debug_height_label)
        widthSeekBar = requireViewById(R.id.debug_width_seekbar)
        heightSeekBar = requireViewById(R.id.debug_height_seekbar)

        // Toggle Switch Observer (Simulates MVVM Call State priority shift)
        typeSwitch.setOnCheckedChangeListener { _, isChecked ->
            controlBar.setDialerMode(isChecked)
        }

        // Real-Time Resizing Listeners (in DP)
        val updateSize = {
            val density = resources.displayMetrics.density
            val wDp = widthSeekBar.progress
            val hDp = heightSeekBar.progress

            widthLabel.text = getString(R.string.control_bar_debug_width_format, wDp)
            heightLabel.text = getString(R.string.control_bar_debug_height_format, hDp)

            val lp = targetContainer.layoutParams
            lp.width = (wDp * density).toInt()
            lp.height = (hDp * density).toInt()
            targetContainer.layoutParams = lp
            targetContainer.requestLayout()
        }

        val resizerListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateSize()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }

        widthSeekBar.setOnSeekBarChangeListener(resizerListener)
        heightSeekBar.setOnSeekBarChangeListener(resizerListener)

        // Sync layout constraints on startup
        updateSize()

        // Handle initial intent extras if present
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (this::controller.isInitialized) {
            controller.unbind()
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.hasExtra(EXTRA_WIDTH)) {
            val widthDp = intent.getIntExtra(EXTRA_WIDTH, -1)
            if (widthDp > 0) {
                widthSeekBar.progress = widthDp
            }
        }
        if (intent.hasExtra(EXTRA_HEIGHT)) {
            val heightDp = intent.getIntExtra(EXTRA_HEIGHT, -1)
            if (heightDp > 0) {
                heightSeekBar.progress = heightDp
            }
        }
        if (intent.hasExtra(EXTRA_MODE)) {
            val mode = intent.getStringExtra(EXTRA_MODE)
            if (mode != null) {
                if (mode.equals(MODE_DIALER, ignoreCase = true)) {
                    typeSwitch.isChecked = true
                } else if (mode.equals(MODE_MEDIA, ignoreCase = true)) {
                    typeSwitch.isChecked = false
                }
            }
        }
    }
}
