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

import android.content.Context
import android.view.View
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.SimpleItemAnimator
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * Controller for the Playback Queue panel in the flexible control bar.
 * Observes media queue and playback state directly without synthetic lifecycle wrappers.
 */
class QueuePanelController : ScrollablePanelController(
    panelId = R.id.queue_button,
    toggleButtonId = R.id.queue_button,
    containerViewId = R.id.queue_container,
    recyclerViewId = R.id.queue_list
), MediaDataConsumerPanel {

    private var queueAdapter: ControlBarQueueAdapter? = null
    private var cachedQueue: List<MediaItemMetadata> = emptyList()
    private var activeQueueItemId: Long? = null
    private var playbackViewModel: PlaybackViewModel? = null
    private var queueObserver: Observer<List<MediaItemMetadata>?>? = null
    private var stateObserver: Observer<PlaybackViewModel.PlaybackStateWrapper?>? = null
    private var needsInitialScroll = true

    override fun bindMediaData(
        parentView: View,
        lifecycleOwner: LifecycleOwner,
        playbackViewModel: PlaybackViewModel,
        playbackCardViewModel: PlaybackCardViewModel
    ) {
        unbind()
        this.playbackViewModel = playbackViewModel

        val adapter = ControlBarQueueAdapter { item ->
            item.queueId?.let { id ->
                playbackViewModel.playbackController.value?.skipToQueueItem(id)
            }
        }
        queueAdapter = adapter
        boundRecyclerView?.adapter = adapter

        val queueListObserver = Observer<List<MediaItemMetadata>?> { items ->
            cachedQueue = items ?: emptyList()
            isEnabled = cachedQueue.isNotEmpty()
            adapter.submitList(cachedQueue) {
                if (needsInitialScroll && activeQueueItemId != null) {
                    scrollToActiveItem()
                }
            }
        }
        queueObserver = queueListObserver
        playbackViewModel.queue.observe(lifecycleOwner, queueListObserver)

        val playbackStateObserver = Observer<PlaybackViewModel.PlaybackStateWrapper?> { state ->
            val newId = state?.activeQueueItemId
            if (activeQueueItemId != newId) {
                activeQueueItemId = newId
                scrollToActiveItem()
            }
        }
        stateObserver = playbackStateObserver
        playbackViewModel.playbackStateWrapper.observe(lifecycleOwner, playbackStateObserver)
    }

    override fun onPanelOpened(context: Context, container: View, isPortrait: Boolean) {
        super.onPanelOpened(context, container, isPortrait)
        boundRecyclerView?.let { rv ->
            val animator = (rv.itemAnimator as? SimpleItemAnimator) ?: DefaultItemAnimator()
            animator.supportsChangeAnimations = false
            rv.itemAnimator = animator
            rv.adapter = queueAdapter
        }
        scrollToActiveItem()
    }

    override fun onPanelClosed() {
        needsInitialScroll = true
        boundRecyclerView?.adapter = null
        super.onPanelClosed()
    }

    private fun scrollToActiveItem() {
        val itemId = activeQueueItemId ?: return
        val index = queueAdapter?.currentList?.indexOfFirst { it.queueId == itemId } ?: -1
        if (index >= 0) {
            needsInitialScroll = false
            boundRecyclerView?.scrollToPosition(index)
        }
    }

    private fun unbind() {
        val vm = playbackViewModel
        if (vm != null) {
            queueObserver?.let { vm.queue.removeObserver(it) }
            stateObserver?.let { vm.playbackStateWrapper.removeObserver(it) }
        }
        queueObserver = null
        stateObserver = null
        playbackViewModel = null
    }
}
