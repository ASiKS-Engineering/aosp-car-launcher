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

package com.android.car.carlauncher.datasources

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.android.car.carlauncher.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class Category(
    val id: String,
    @StringRes val nameRes: Int,
    @DrawableRes val iconRes: Int
) {
    object All : Category("ALL", R.string.category_all, R.drawable.ic_all_apps)
    object Media : Category("MEDIA", R.string.category_media, R.drawable.ic_media_music)
    object Navigation : Category(
        "NAVIGATION",
        R.string.category_navigation,
        R.drawable.ic_navigation_pin
    )
    object Communication : Category(
        "COMMUNICATION",
        R.string.category_communication,
        R.drawable.ic_communication_chat
    )
    object Games : Category("GAMES", R.string.category_games, R.drawable.ic_games_controller)

    companion object {
        val values: List<Category> by lazy {
            listOf(All, Media, Navigation, Communication, Games)
        }
    }
}

interface AppCategoryDataSource {
    /**
     * Returns the map of package names to their resolved categories.
     */
    suspend fun getAppCategoryMapping(mediaApps: List<String>): Map<String, Category>

    /**
     * Returns the list of defined Category models available in system.
     */
    suspend fun getAvailableCategories(): List<Category>
}

class AppCategoryDataSourceImpl(
    private val packageManager: PackageManager,
    private val bgDispatcher: CoroutineDispatcher = Dispatchers.Default
) : AppCategoryDataSource {

    companion object {
        private const val CAR_APP_SERVICE_INTERFACE = "androidx.car.app.CarAppService"
        private const val CAR_APP_NAVIGATION_CATEGORY = "androidx.car.app.category.NAVIGATION"
        private const val CAR_APP_CALLING_CATEGORY = "androidx.car.app.category.CALLING"
        private const val CAR_APP_MESSAGING_CATEGORY = "androidx.car.app.category.MESSAGING"
        private const val NAVIGATE_ACTION = "android.intent.action.NAVIGATE"
    }

    override suspend fun getAppCategoryMapping(mediaApps: List<String>): Map<String, Category> {
        return withContext(bgDispatcher) {
            val mediaAppsSet = mediaApps.toSet()
            val queryPackages = { intent: Intent, isService: Boolean ->
                if (isService) {
                    packageManager.queryIntentServices(intent, 0)
                        .mapNotNull { it.serviceInfo?.packageName }
                        .toSet()
                } else {
                    packageManager.queryIntentActivities(intent, 0)
                        .mapNotNull { it.activityInfo?.packageName }
                        .toSet()
                }
            }

            val navigationApps =
                queryPackages(
                    Intent(CAR_APP_SERVICE_INTERFACE).addCategory(CAR_APP_NAVIGATION_CATEGORY),
                    true
                ) +
                queryPackages(
                    Intent(Intent.ACTION_MAIN).addCategory(CAR_APP_NAVIGATION_CATEGORY),
                    false
                ) +
                queryPackages(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS),
                    false
                ) +
                queryPackages(Intent(NAVIGATE_ACTION), false)

            val communicationApps =
                queryPackages(
                    Intent(CAR_APP_SERVICE_INTERFACE).addCategory(CAR_APP_CALLING_CATEGORY),
                    true
                ) +
                queryPackages(
                    Intent(Intent.ACTION_MAIN).addCategory(CAR_APP_CALLING_CATEGORY),
                    false
                ) +
                queryPackages(
                    Intent(CAR_APP_SERVICE_INTERFACE).addCategory(CAR_APP_MESSAGING_CATEGORY),
                    true
                ) +
                queryPackages(
                    Intent(Intent.ACTION_MAIN).addCategory(CAR_APP_MESSAGING_CATEGORY),
                    false
                ) +
                queryPackages(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
                    false
                ) +
                queryPackages(Intent(Intent.ACTION_DIAL), false) +
                queryPackages(
                    Intent(Intent.ACTION_PICK).apply {
                        type = ContactsContract.Contacts.CONTENT_TYPE
                    },
                    false
                )

            val determineCategory = { app: ApplicationInfo ->
                val pkg = app.packageName

                when {
                    pkg in mediaAppsSet -> Category.Media
                    pkg in navigationApps -> Category.Navigation
                    pkg in communicationApps -> Category.Communication

                    // System categories
                    app.category == ApplicationInfo.CATEGORY_MAPS -> Category.Navigation
                    app.category in listOf(
                        ApplicationInfo.CATEGORY_AUDIO,
                        ApplicationInfo.CATEGORY_VIDEO
                    ) -> Category.Media
                    app.category == ApplicationInfo.CATEGORY_GAME -> Category.Games
                    app.category in listOf(
                        ApplicationInfo.CATEGORY_SOCIAL,
                        ApplicationInfo.CATEGORY_IMAGE
                    ) -> Category.Communication

                    else -> Category.All
                }
            }

            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .associate { app ->
                    app.packageName to determineCategory(app)
                }
        }
    }

    override suspend fun getAvailableCategories(): List<Category> {
        return withContext(bgDispatcher) {
            Category.values
        }
    }
}
