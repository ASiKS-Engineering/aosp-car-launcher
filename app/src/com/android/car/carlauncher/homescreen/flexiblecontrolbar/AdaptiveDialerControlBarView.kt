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

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.telecom.Call
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import com.android.car.carlauncher.R
import com.android.car.telephony.common.TelecomUtils
import com.google.android.material.imageview.ShapeableImageView

/**
 * Size-aware custom layout view for the Adaptive Dialer Control Bar.
 * Displays contact details, active call timer, and interactive call controls.
 */
class AdaptiveDialerControlBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private class LayoutViewHolder(val root: View) {
        val coreControls: View? = root.findViewById(R.id.core_controls)
        val profileAvatar: ShapeableImageView? = root.findViewById(R.id.profile_avatar)
        val callerName: TextView? = root.findViewById(R.id.caller_name)
        val phoneNumber: TextView? = root.findViewById(R.id.phone_number)
        val callDuration: Chronometer? = root.findViewById(R.id.call_duration)
        val appIcon: ImageView? = root.findViewById(R.id.app_icon)
        val buttonHangUp: ImageButton? = root.findViewById(R.id.button_hang_up)
        val buttonMute: ImageButton? = root.findViewById(R.id.button_mute)
        val buttonDialpad: ImageButton? = root.findViewById(R.id.button_dialpad)
    }

    private val enabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_dialer_enabled_button_alpha)
    }
    private val disabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_dialer_disabled_button_alpha)
    }

    private var activeHolder: LayoutViewHolder? = null
    private var currentLayoutResId: Int = 0
    private var lastDialerUiState: DialerUiState? = null
    private var lastCallAudioStateIsMuted: Boolean = false
    private var lastAppIcon: Drawable? = null

    var onAppIconClickListener: (() -> Unit)? = null
    var onHangUpClickListener: (() -> Unit)? = null
    var onMuteClickListener: (() -> Unit)? = null
    var onDialpadClickListener: (() -> Unit)? = null
    var onCardClickListener: (() -> Unit)? = null

    val isMuted: Boolean
        get() = activeHolder?.buttonMute?.isSelected ?: lastCallAudioStateIsMuted

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        val aspectRatioThreshold =
            resources.getFloat(R.dimen.control_bar_dialer_aspect_ratio_threshold)

        val isPortrait = (w.toFloat() / h.toFloat()) < aspectRatioThreshold
        val targetLayoutResId = if (isPortrait) {
            R.layout.control_bar_dialer_portrait
        } else {
            R.layout.control_bar_dialer_landscape
        }

        val updateLayout = {
            if (isPortrait) {
                applyPortraitThresholds(h.toFloat())
                adjustPortraitLayout(h, w)
            } else {
                applyLandscapeThresholds(w.toFloat())
            }
        }

        if (currentLayoutResId != targetLayoutResId) {
            if (isAttachedToWindow) {
                post {
                    if (currentLayoutResId != targetLayoutResId) {
                        setLayoutResource(targetLayoutResId)
                        currentLayoutResId = targetLayoutResId
                    }
                    updateLayout()
                }
            } else {
                setLayoutResource(targetLayoutResId)
                currentLayoutResId = targetLayoutResId
                updateLayout()
            }
        } else {
            if (isAttachedToWindow) {
                post { updateLayout() }
            } else {
                updateLayout()
            }
        }
    }

    fun setAppIcon(icon: Drawable?) {
        lastAppIcon = icon
        activeHolder?.appIcon?.setImageDrawable(icon)
    }

    fun setCallAudioState(isMuted: Boolean) {
        lastCallAudioStateIsMuted = isMuted
        activeHolder?.buttonMute?.isSelected = isMuted
    }

    fun setDialerUiState(state: DialerUiState) {
        lastDialerUiState = state
        val holder = activeHolder ?: return
        updateHolderData(holder, state)
    }

    private fun setLayoutResource(layoutResId: Int) {
        if (currentLayoutResId == layoutResId) return
        logDebug("setLayoutResource: Inflating layout $layoutResId")

        removeAllViews()
        activeHolder = null

        val view = LayoutInflater.from(context).inflate(layoutResId, this, false)
        addView(view)

        val holder = LayoutViewHolder(view)
        activeHolder = holder

        holder.appIcon?.let { iconView ->
            iconView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            iconView.clipToOutline = true
        }

        executeInteractiveBindings(holder)

        lastDialerUiState?.let { updateHolderData(holder, it) }
        holder.buttonMute?.isSelected = lastCallAudioStateIsMuted
        if (lastDialerUiState == null && lastAppIcon != null) {
            holder.appIcon?.setImageDrawable(lastAppIcon)
        }
    }

    private fun executeInteractiveBindings(holder: LayoutViewHolder) {
        holder.appIcon?.setOnClickListener { onAppIconClickListener?.invoke() }
        holder.buttonHangUp?.setOnClickListener { onHangUpClickListener?.invoke() }
        holder.buttonMute?.setOnClickListener { onMuteClickListener?.invoke() }
        holder.buttonDialpad?.setOnClickListener { onDialpadClickListener?.invoke() }
        this.setOnClickListener { onCardClickListener?.invoke() }
    }

    private fun updateHolderData(holder: LayoutViewHolder, state: DialerUiState) {
        val rawNumber = state.call?.details?.handle?.schemeSpecificPart
        if (state.name.isEmpty()) {
            holder.callerName?.visibility = View.VISIBLE
            holder.callerName?.text = if (rawNumber != null) {
                TelecomUtils.getFormattedNumber(context, rawNumber)
            } else {
                state.status
            }
            holder.phoneNumber?.visibility = View.GONE
            holder.phoneNumber?.text = ""
        } else {
            holder.callerName?.visibility = View.VISIBLE
            holder.callerName?.text = state.name

            val formattedNumber = if (rawNumber != null && state.name != rawNumber) {
                TelecomUtils.getFormattedNumber(context, rawNumber)
            } else {
                state.status
            }

            if (formattedNumber.isNotEmpty()) {
                holder.phoneNumber?.visibility = View.VISIBLE
                holder.phoneNumber?.text = formattedNumber
            } else {
                holder.phoneNumber?.visibility = View.GONE
                holder.phoneNumber?.text = ""
            }
        }

        if (state.avatar != null) {
            holder.profileAvatar?.setImageBitmap(state.avatar)
        } else {
            val initials = if (state.name.isEmpty()) "" else TelecomUtils.getInitials(state.name)
            val placeholderDrawable = TelecomUtils.createLetterTile(
                context,
                initials,
                state.name
            )
            holder.profileAvatar?.setImageDrawable(placeholderDrawable)
        }

        val details = state.call?.details
        if (details != null && details.state == Call.STATE_ACTIVE) {
            holder.callDuration?.visibility = View.VISIBLE
            val connectTime = details.connectTimeMillis
            val elapsedMillis = System.currentTimeMillis() - connectTime
            holder.callDuration?.base = SystemClock.elapsedRealtime() - elapsedMillis
            holder.callDuration?.start()
        } else {
            holder.callDuration?.stop()
            holder.callDuration?.visibility = View.GONE
        }

        holder.buttonMute?.let { setButtonEnabled(it, state.isMuteSupported) }
        holder.buttonDialpad?.let { setButtonEnabled(it, !state.isSelfManaged) }
        setAppIcon(state.appIcon)
    }

    private fun adjustPortraitLayout(totalHeight: Int, totalWidth: Int) {
        val holder = activeHolder ?: return
        val avatarView = holder.profileAvatar ?: return
        val coreView = holder.coreControls ?: return
        val avatarParams = avatarView.layoutParams as? ConstraintLayout.LayoutParams
        val coreParams = coreView.layoutParams as? ConstraintLayout.LayoutParams
        val isAvatarVisible = avatarView.isVisible
        val avatarMarginTop = if (isAvatarVisible) (avatarParams?.topMargin ?: 0) else 0
        val coreMarginTop = if (isAvatarVisible) {
            coreParams?.topMargin ?: 0
        } else {
            coreParams?.goneTopMargin?.takeIf { it != ConstraintLayout.LayoutParams.UNSET }
                ?: (coreParams?.topMargin ?: 0)
        }
        val coreMarginBottom = coreParams?.bottomMargin ?: 0
        val nonContentHeight = avatarMarginTop + coreMarginTop + coreMarginBottom
        val usableHeight = maxOf(0, totalHeight - nonContentHeight)

        // Measure core controls minimum height
        val coreMarginStart = coreParams?.leftMargin ?: 0
        val coreMarginEnd = coreParams?.rightMargin ?: 0
        val coreWidth = maxOf(0, totalWidth - coreMarginStart - coreMarginEnd)

        val widthSpec = MeasureSpec.makeMeasureSpec(coreWidth, MeasureSpec.EXACTLY)
        val heightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        coreView.measure(widthSpec, heightSpec)

        val minCoreHeightFromDimens = resources.getDimensionPixelSize(
            R.dimen.control_bar_dialer_core_controls_min_height
        )
        val minCoreHeight = maxOf(minCoreHeightFromDimens, coreView.measuredHeight)

        // Calculate target avatar height
        val targetAvatarHeight = if (isAvatarVisible) {
            val maxAvatar = resources.getDimensionPixelSize(
                R.dimen.control_bar_dialer_avatar_max_height
            )
            val minAvatar = resources.getDimensionPixelSize(
                R.dimen.control_bar_dialer_avatar_min_height
            )
            (usableHeight - minCoreHeight).coerceIn(minAvatar, maxAvatar)
        } else {
            0
        }

        if (avatarParams != null && avatarParams.height != targetAvatarHeight) {
            avatarParams.height = targetAvatarHeight
            avatarView.layoutParams = avatarParams
        }

        if (coreParams != null) {
            val targetCoreHeight = maxOf(minCoreHeight, usableHeight - targetAvatarHeight)
            if (coreParams.height != targetCoreHeight) {
                coreParams.height = targetCoreHeight
                coreView.layoutParams = coreParams
            }
        }
    }

    private fun applyPortraitThresholds(heightPx: Float) {
        val holder = activeHolder ?: return
        val smallThreshold = resources.getDimension(
            R.dimen.control_bar_dialer_portrait_small_height_threshold
        )
        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        if (heightPx < smallThreshold) {
            holder.profileAvatar?.visibility = View.GONE
            appIconSpace?.visibility = View.VISIBLE
        } else {
            holder.profileAvatar?.visibility = View.VISIBLE
            appIconSpace?.visibility = View.GONE
        }
    }

    private fun applyLandscapeThresholds(widthPx: Float) {
        val holder = activeHolder ?: return
        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        appIconSpace?.visibility = View.VISIBLE

        val narrowThreshold = resources.getDimension(
            R.dimen.control_bar_dialer_landscape_narrow_width_threshold
        )
        if (widthPx < narrowThreshold) {
            holder.profileAvatar?.visibility = View.GONE
        } else {
            holder.profileAvatar?.visibility = View.VISIBLE
        }
    }

    private fun setButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) enabledButtonAlpha else disabledButtonAlpha
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    companion object {
        private const val TAG = "AdaptiveDialerView"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
}
