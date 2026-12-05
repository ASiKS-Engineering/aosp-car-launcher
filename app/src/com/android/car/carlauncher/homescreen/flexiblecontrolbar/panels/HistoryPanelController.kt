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

import android.app.ActivityOptions
import android.content.Context
import android.view.View
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.SimpleItemAnimator
import com.android.car.apps.common.util.CarPackageManagerUtils
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaModels
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * Controller for the Playback History panel in the flexible control bar.
 * Manages background metadata pre-warming and submits stateless UI models to the adapter.
 */
class HistoryPanelController(
    private val mediaModelsFactory: (Context, MediaSource) -> MediaModels = { context, source ->
        MediaModels(context, source)
    }
) : ScrollablePanelController(
    panelId = R.id.history_button,
    toggleButtonId = R.id.history_button,
    containerViewId = R.id.history_container,
    recyclerViewId = R.id.history_list
), MediaDataConsumerPanel {

    private var historyAdapter: ControlBarHistoryAdapter? = null
    private var cachedHistory: List<MediaSource> = emptyList()
    private var playbackCardViewModel: PlaybackCardViewModel? = null
    private var historyObserver: Observer<List<MediaSource>?>? = null

    private val sessionPool = mutableMapOf<String, SessionState>()
    private var boundContext: Context? = null

    override fun bindMediaData(
        parentView: View,
        lifecycleOwner: LifecycleOwner,
        playbackViewModel: PlaybackViewModel,
        playbackCardViewModel: PlaybackCardViewModel
    ) {
        unbind()
        this.playbackCardViewModel = playbackCardViewModel
        val context = parentView.context.applicationContext
        this.boundContext = context

        val adapter = ControlBarHistoryAdapter { item ->
            val launchContext = parentView.context
            val session = sessionPool[item.mediaSource.packageName]
            val controller = session?.models?.playbackViewModel?.playbackController?.value

            if (controller != null && item.isPlaybackActive) {
                controller.play()
            } else {
                val options = ActivityOptions.makeBasic()
                item.mediaSource.launchActivity(launchContext, options)
            }
        }
        historyAdapter = adapter
        boundRecyclerView?.adapter = adapter

        val historyListObserver = Observer<List<MediaSource>?> { items ->
            cachedHistory = items ?: emptyList()
            isEnabled = cachedHistory.isNotEmpty()
            updateSessionPool(lifecycleOwner, cachedHistory)
            rebuildAndSubmitUiState()
        }
        historyObserver = historyListObserver
        playbackCardViewModel.historyList.observe(lifecycleOwner, historyListObserver)
    }

    override fun onPanelOpened(context: Context, container: View, isPortrait: Boolean) {
        super.onPanelOpened(context, container, isPortrait)
        boundRecyclerView?.let { rv ->
            val animator = (rv.itemAnimator as? SimpleItemAnimator) ?: DefaultItemAnimator()
            animator.supportsChangeAnimations = false
            rv.itemAnimator = animator
            if (rv.adapter != historyAdapter) {
                rv.adapter = historyAdapter
            }
        }
    }

    override fun onPanelClosed() {
        // Keep adapter attached across drawer toggles to avoid redundant view inflation
        // and measure passes during slide animations.
        super.onPanelClosed()
    }

    private fun updateSessionPool(lifecycleOwner: LifecycleOwner, sources: List<MediaSource>) {
        val currentPackageSet = sources.map { it.packageName }.toSet()
        val context = boundContext ?: return

        // Clean up removed sources
        val packagesToRemove = sessionPool.keys - currentPackageSet
        for (pkg in packagesToRemove) {
            sessionPool.remove(pkg)?.let { session ->
                session.models.playbackViewModel.metadata.removeObserver(session.observer)
                session.models.onCleared()
            }
        }

        // Initialize and observe new sources
        for (source in sources) {
            val pkg = source.packageName
            if (pkg !in sessionPool) {
                val models = mediaModelsFactory(context, source)
                val observer = Observer<MediaItemMetadata?> { metadata ->
                    sessionPool[pkg]?.metadata = metadata
                    rebuildAndSubmitUiState()
                }
                sessionPool[pkg] = SessionState(models, observer = observer)
                models.playbackViewModel.metadata.observe(lifecycleOwner, observer)
            }
        }
    }

    private fun rebuildAndSubmitUiState() {
        val context = boundContext ?: return
        val uiStates = cachedHistory.map { source ->
            val metadata = sessionPool[source.packageName]?.metadata
            val isExcluded = shouldExcludeMetadata(context, source, metadata)
            val displayName = source.getDisplayName(context) ?: ""
            val fallbackTitle = if (displayName.isNotEmpty()) {
                context.getString(
                    com.android.car.media.common.R.string.open_action_for_app_title,
                    displayName
                )
            } else {
                ""
            }

            HistoryItemUiState(
                mediaSource = source,
                isPlaybackActive = !isExcluded,
                title = metadata?.title,
                subtitle = displayName,
                artworkKey = metadata?.artworkKey,
                fallbackAppTitle = fallbackTitle
            )
        }
        historyAdapter?.submitList(uiStates)
    }

    private fun unbind() {
        val vm = playbackCardViewModel
        if (vm != null) {
            historyObserver?.let { vm.historyList.removeObserver(it) }
        }
        historyObserver = null
        playbackCardViewModel = null

        for ((_, session) in sessionPool) {
            session.models.playbackViewModel.metadata.removeObserver(session.observer)
            session.models.onCleared()
        }
        sessionPool.clear()
        historyAdapter = null
        boundContext = null
    }

    companion object {
        fun shouldExcludeMetadata(
            context: Context,
            mediaSource: MediaSource,
            metadata: MediaItemMetadata?
        ): Boolean = when {
            metadata == null -> true
            metadata.shouldExcludeItemFromMixedAppList() -> true
            CarPackageManagerUtils.isPackageSuspended(
                context.packageManager,
                mediaSource.packageName
            ) -> true
            else -> false
        }
    }

    private class SessionState(
        val models: MediaModels,
        var metadata: MediaItemMetadata? = null,
        val observer: Observer<MediaItemMetadata?>
    )
}
