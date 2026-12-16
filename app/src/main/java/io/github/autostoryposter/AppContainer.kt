package io.github.autostoryposter

import android.content.Context
import io.github.autostoryposter.data.InstalledApps
import io.github.autostoryposter.data.ScheduleRepository
import io.github.autostoryposter.data.VideoRepository
import io.github.autostoryposter.data.db.AppDatabase
import io.github.autostoryposter.data.settings.SettingsRepository
import io.github.autostoryposter.graph.GraphApiClient
import io.github.autostoryposter.graph.SecureStore
import io.github.autostoryposter.scheduling.AlarmScheduler

/** Manual dependency container; one instance per process, owned by [AutoStoryApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val db: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val videos: VideoRepository by lazy { VideoRepository(appContext, db.videoDao()) }
    val schedules: ScheduleRepository by lazy {
        ScheduleRepository(db.scheduleDao()) { InstalledApps.isInstalled(appContext, it) }
    }
    val secureStore: SecureStore by lazy { SecureStore(appContext) }
    val graphApi: GraphApiClient by lazy { GraphApiClient() }
    val alarmScheduler: AlarmScheduler by lazy {
        AlarmScheduler(appContext, schedules, settings, db.runLogDao())
    }
}

val Context.container: AppContainer
    get() = (applicationContext as AutoStoryApp).container
