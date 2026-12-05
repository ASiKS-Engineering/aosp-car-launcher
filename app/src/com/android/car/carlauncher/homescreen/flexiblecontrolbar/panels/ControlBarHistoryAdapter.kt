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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels

import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.imaging.ImageViewBinder
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.source.MediaSource

/** Immutable UI state for a media history item in the Flexible Control Bar. */
data class HistoryItemUiState(
    val mediaSource: MediaSource,
    val isPlaybackActive: Boolean,
    val title: CharSequence? = null,
    val subtitle: CharSequence? = null,
    val artworkKey: MediaItemMetadata.ArtworkRef? = null,
    val fallbackAppTitle: CharSequence? = null
)

/**
 * Responsive, stateless adapter for playback history items.
 * Binds pre-calculated [HistoryItemUiState] without observing LiveData or performing IPC.
 */
class ControlBarHistoryAdapter(
    private val onItemClickListener: ((HistoryItemUiState) -> Unit)? = null
) : ListAdapter<HistoryItemUiState, ControlBarHistoryAdapter.ViewHolder>(HistoryItemDiffCallback) {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val activeContainer: View? =
            itemView.findViewById(R.id.history_card_container_active)
        private val inactiveContainer: View? =
            itemView.findViewById(R.id.history_card_container_inactive)
        private val titleActive: TextView? =
            itemView.findViewById(R.id.history_card_title_active)
        private val subtitleActive: TextView? =
            itemView.findViewById(R.id.history_card_subtitle_active)
        private val appIconActive: ImageView? =
            itemView.findViewById(R.id.history_card_app_thumbnail)
        private val albumArtActive: ImageView? =
            itemView.findViewById(R.id.history_card_album_art)
        private val titleInactive: TextView? =
            itemView.findViewById(R.id.history_card_app_title_inactive)
        private val iconInactive: ImageView? =
            itemView.findViewById(R.id.history_item_app_icon_inactive)

        private val albumArtBinder: ImageViewBinder<MediaItemMetadata.ArtworkRef>? =
            albumArtActive?.let { imageView ->
                val max = itemView.resources.getInteger(
                    com.android.car.media.common.R.integer.media_items_bitmap_max_size_px
                )
                ImageViewBinder(Size(max, max), imageView)
            }

        fun bind(
            item: HistoryItemUiState,
            onClick: ((HistoryItemUiState) -> Unit)? = null
        ) {
            val context = itemView.context
            val mediaSource = item.mediaSource

            if (item.isPlaybackActive) {
                activeContainer?.isVisible = true
                inactiveContainer?.isVisible = false
                titleActive?.text = item.title
                subtitleActive?.text = item.subtitle
                appIconActive?.setImageDrawable(mediaSource.icon)
                mediaSource.loadImage(albumArtBinder, context, item.artworkKey)
            } else {
                activeContainer?.isVisible = false
                inactiveContainer?.isVisible = true
                titleInactive?.text = item.fallbackAppTitle
                titleInactive?.isVisible = !item.fallbackAppTitle.isNullOrEmpty()
                iconInactive?.setImageDrawable(mediaSource.icon)
            }

            itemView.setOnClickListener { onClick?.invoke(item) }
        }

        fun unbind() {
            itemView.setOnClickListener(null)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.action_panel_history_item, parent, false)

        val isLandscape =
            (parent as? RecyclerView)?.layoutManager?.canScrollHorizontally() == true
        val resources = parent.resources
        val width = if (isLandscape) {
            resources.getDimensionPixelSize(R.dimen.control_bar_history_item_width_landscape)
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        val height = if (isLandscape) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            resources.getDimensionPixelSize(R.dimen.control_bar_history_item_height_portrait)
        }
        view.layoutParams.apply {
            this.width = width
            this.height = height
        }

        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), onItemClickListener)
    }

    override fun onViewRecycled(holder: ViewHolder) {
        super.onViewRecycled(holder)
        holder.unbind()
    }
}

object HistoryItemDiffCallback : DiffUtil.ItemCallback<HistoryItemUiState>() {
    override fun areItemsTheSame(
        oldItem: HistoryItemUiState,
        newItem: HistoryItemUiState
    ): Boolean = oldItem.mediaSource.packageName == newItem.mediaSource.packageName

    override fun areContentsTheSame(
        oldItem: HistoryItemUiState,
        newItem: HistoryItemUiState
    ): Boolean = oldItem == newItem
}
