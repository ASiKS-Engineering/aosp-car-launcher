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
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.imaging.ImageBinder
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata

/**
 * Responsive adapter for rendering media playback queue items in the Flexible Control Bar.
 * Dynamically adjusts item layout parameters for portrait (vertical scroll) and landscape
 * (horizontal scroll) containers using a single XML layout definition.
 */
class ControlBarQueueAdapter(
    private val onItemClicked: (MediaItemMetadata) -> Unit
) : ListAdapter<MediaItemMetadata, ControlBarQueueAdapter.ViewHolder>(MediaItemDiffCallback) {

    class ViewHolder(
        itemView: View,
        private val onItemClicked: (MediaItemMetadata) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val titleView: TextView? = itemView.findViewById(R.id.queue_list_item_title)
        private val subtitleView: TextView? = itemView.findViewById(R.id.queue_list_item_subtitle)
        private val thumbnailView: ImageView? = itemView.findViewById(R.id.thumbnail)
        private val imageBinder: ImageBinder<MediaItemMetadata.ArtworkRef>? =
            thumbnailView?.let { imageView ->
                val max = itemView.resources.getInteger(
                    com.android.car.media.common.R.integer.media_items_bitmap_max_size_px
                )
                ImageBinder(ImageBinder.PlaceholderType.FOREGROUND, Size(max, max)) { drawable ->
                    imageView.setImageDrawable(drawable)
                }
            }

        fun bind(item: MediaItemMetadata) {
            titleView?.text = item.title
            subtitleView?.text = item.subtitle
            imageBinder?.setImage(itemView.context, item.artworkKey)
            itemView.setOnClickListener {
                onItemClicked(item)
            }
        }

        fun unbind() {
            imageBinder?.setImage(null, null)
            itemView.setOnClickListener(null)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.action_panel_queue_item, parent, false)

        val isLandscape =
            (parent as? RecyclerView)?.layoutManager?.canScrollHorizontally() == true
        val resources = parent.resources
        val width = if (isLandscape) {
            resources.getDimensionPixelSize(R.dimen.control_bar_queue_item_width_landscape)
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        val height = if (isLandscape) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            resources.getDimensionPixelSize(R.dimen.control_bar_queue_item_height_portrait)
        }
        view.layoutParams.apply {
            this.width = width
            this.height = height
        }

        return ViewHolder(view, onItemClicked)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: ViewHolder) {
        super.onViewRecycled(holder)
        holder.unbind()
    }

    private object MediaItemDiffCallback : DiffUtil.ItemCallback<MediaItemMetadata>() {
        override fun areItemsTheSame(
            oldItem: MediaItemMetadata,
            newItem: MediaItemMetadata
        ): Boolean = oldItem.id == newItem.id && oldItem.queueId == newItem.queueId

        override fun areContentsTheSame(
            oldItem: MediaItemMetadata,
            newItem: MediaItemMetadata
        ): Boolean = oldItem == newItem
    }
}
