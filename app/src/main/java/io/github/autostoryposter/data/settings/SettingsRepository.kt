package io.github.autostoryposter.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.autostoryposter.BuildConfig
import io.github.autostoryposter.data.model.InstagramMethod
import io.github.autostoryposter.data.model.ShareMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class AppSettings(
    val businessName: String = "",
    val onboardingDone: Boolean = false,
    val shareMode: ShareMode = ShareMode.NOTIFY,
    val instagramMethod: InstagramMethod = InstagramMethod.INTENT,
    val facebookAppId: String = BuildConfig.DEFAULT_FACEBOOK_APP_ID,
    val testMode: Boolean = false,
    val dumpTree: Boolean = false,
    /** Epoch millis of the alarm that is currently armed, null if none. */
    val pendingRunAt: Long? = null,
    val pendingScheduleId: Long? = null,
    /** Epoch millis of the newest scheduled slot already handled; guards against running a slot twice. */
    val lastHandledSlot: Long = 0L,
    val graphConnected: Boolean = false,
    val igUserId: String = "",
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val businessName = stringPreferencesKey("business_name")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val shareMode = stringPreferencesKey("share_mode")
        val instagramMethod = stringPreferencesKey("instagram_method")
        val facebookAppId = stringPreferencesKey("facebook_app_id")
        val testMode = booleanPreferencesKey("test_mode")
        val dumpTree = booleanPreferencesKey("dump_tree")
        val pendingRunAt = longPreferencesKey("pending_run_at")
        val pendingScheduleId = longPreferencesKey("pending_schedule_id")
        val lastHandledSlot = longPreferencesKey("last_handled_slot")
        val graphConnected = booleanPreferencesKey("graph_connected")
        val igUserId = stringPreferencesKey("ig_user_id")
    }

    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    /**
     * Atomically marks [slotMillis] as handled. Returns false if this or a later slot was
     * already handled, so a slot never runs twice (alarm + boot reconcile racing, clock changes).
     */
    suspend fun claimSlot(slotMillis: Long): Boolean {
        var claimed = false
        store.edit { prefs ->
            val last = prefs[Keys.lastHandledSlot] ?: 0L
            if (slotMillis > last) {
                prefs[Keys.lastHandledSlot] = slotMillis
                claimed = true
            }
        }
        return claimed
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            businessName = this[Keys.businessName] ?: defaults.businessName,
            onboardingDone = this[Keys.onboardingDone] ?: defaults.onboardingDone,
            shareMode = this[Keys.shareMode]?.let { v -> ShareMode.entries.firstOrNull { it.name == v } }
                ?: defaults.shareMode,
            instagramMethod = this[Keys.instagramMethod]
                ?.let { v -> InstagramMethod.entries.firstOrNull { it.name == v } }
                ?: defaults.instagramMethod,
            facebookAppId = this[Keys.facebookAppId] ?: defaults.facebookAppId,
            testMode = this[Keys.testMode] ?: defaults.testMode,
            dumpTree = this[Keys.dumpTree] ?: defaults.dumpTree,
            pendingRunAt = this[Keys.pendingRunAt],
            pendingScheduleId = this[Keys.pendingScheduleId],
            lastHandledSlot = this[Keys.lastHandledSlot] ?: 0L,
            graphConnected = this[Keys.graphConnected] ?: defaults.graphConnected,
            igUserId = this[Keys.igUserId] ?: defaults.igUserId,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[Keys.businessName] = s.businessName
        this[Keys.onboardingDone] = s.onboardingDone
        this[Keys.shareMode] = s.shareMode.name
        this[Keys.instagramMethod] = s.instagramMethod.name
        this[Keys.facebookAppId] = s.facebookAppId
        this[Keys.testMode] = s.testMode
        this[Keys.dumpTree] = s.dumpTree
        if (s.pendingRunAt != null) this[Keys.pendingRunAt] = s.pendingRunAt else remove(Keys.pendingRunAt)
        if (s.pendingScheduleId != null) this[Keys.pendingScheduleId] = s.pendingScheduleId
        else remove(Keys.pendingScheduleId)
        this[Keys.lastHandledSlot] = s.lastHandledSlot
        this[Keys.graphConnected] = s.graphConnected
        this[Keys.igUserId] = s.igUserId
    }
}
