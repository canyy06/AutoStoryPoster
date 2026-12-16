package io.github.autostoryposter

import android.content.Context
import io.github.autostoryposter.data.VideoRepository
import io.github.autostoryposter.data.db.AppDatabase
import io.github.autostoryposter.data.settings.SettingsRepository

/** Manual dependency container; one instance per process, owned by [AutoStoryApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val db: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val videos: VideoRepository by lazy { VideoRepository(appContext, db.videoDao()) }
}

val Context.container: AppContainer
    get() = (applicationContext as AutoStoryApp).container
