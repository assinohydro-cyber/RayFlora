package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "qhome_prefs")

const val DEFAULT_GITHUB_REPO = "assinohydro-cyber/RayFlora"

data class StudioPreferences(
    val floorPlanImageUri: String? = null,
    val latitude: Double = 25.4197,
    val longitude: Double = 51.4547,
    val locationLabel: String = "Umm Ebairiya, Qatar",
    val snapToGrid: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val houseNorthOffsetDeg: Float = 0f,
    val activeFloorPlanId: String = "plan_main",
    val isLoaded: Boolean = false,
    val hasConfiguredLocation: Boolean = false,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val dismissedUpdateTag: String = "",
    val autoUpdateEnabled: Boolean = true,
    val autoDownloadUpdates: Boolean = true,
    val lastNotifiedUpdateTag: String = "",
    val lastUpdateCheckAtMillis: Long = 0L,
    val hasPromptedNotificationPermission: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val FLOOR_PLAN_URI = stringPreferencesKey("floor_plan_uri")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val LOCATION_LABEL = stringPreferencesKey("location_label")
        val SNAP_TO_GRID = booleanPreferencesKey("snap_to_grid")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HOUSE_NORTH_OFFSET_DEG = floatPreferencesKey("house_north_offset_deg")
        val ACTIVE_FLOOR_PLAN_ID = stringPreferencesKey("active_floor_plan_id")
        val LOCATION_CONFIGURED = booleanPreferencesKey("location_configured")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val AUTO_DOWNLOAD_UPDATES = booleanPreferencesKey("auto_download_updates")
        val LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val PROMPTED_NOTIF_PERM = booleanPreferencesKey("prompted_notif_perm")
    }

    val preferences: Flow<StudioPreferences> = context.dataStore.data.map { prefs ->
        val existingLabel = prefs[Keys.LOCATION_LABEL]
        val configured = prefs[Keys.LOCATION_CONFIGURED] ?: (existingLabel != null)
        StudioPreferences(
            floorPlanImageUri = prefs[Keys.FLOOR_PLAN_URI],
            latitude = prefs[Keys.LATITUDE] ?: 25.4197,
            longitude = prefs[Keys.LONGITUDE] ?: 51.4547,
            locationLabel = existingLabel ?: "Umm Ebairiya, Qatar",
            snapToGrid = prefs[Keys.SNAP_TO_GRID] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            houseNorthOffsetDeg = prefs[Keys.HOUSE_NORTH_OFFSET_DEG] ?: 0f,
            activeFloorPlanId = prefs[Keys.ACTIVE_FLOOR_PLAN_ID] ?: "plan_main",
            isLoaded = true,
            hasConfiguredLocation = configured,
            githubRepo = prefs[Keys.GITHUB_REPO] ?: DEFAULT_GITHUB_REPO,
            dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: "",
            autoUpdateEnabled = prefs[Keys.AUTO_UPDATE_ENABLED] ?: true,
            autoDownloadUpdates = prefs[Keys.AUTO_DOWNLOAD_UPDATES] ?: true,
            lastNotifiedUpdateTag = prefs[Keys.LAST_NOTIFIED_UPDATE_TAG] ?: "",
            lastUpdateCheckAtMillis = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            hasPromptedNotificationPermission = prefs[Keys.PROMPTED_NOTIF_PERM] ?: false
        )
    }

    suspend fun setFloorPlanImageUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.FLOOR_PLAN_URI)
            else prefs[Keys.FLOOR_PLAN_URI] = uri
        }
    }

    suspend fun setLocation(latitude: Double, longitude: Double, label: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.LOCATION_LABEL] = label
            prefs[Keys.LOCATION_CONFIGURED] = true
        }
    }

    suspend fun setSnapToGrid(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SNAP_TO_GRID] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setHouseNorthOffsetDeg(offsetDeg: Float) {
        val normalized = ((offsetDeg % 360f) + 360f) % 360f
        context.dataStore.edit { it[Keys.HOUSE_NORTH_OFFSET_DEG] = normalized }
    }

    suspend fun setActiveFloorPlanId(planId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_FLOOR_PLAN_ID] = planId }
    }

    suspend fun setGithubRepo(repoSlug: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GITHUB_REPO] = repoSlug.trim()
        }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.dataStore.edit { prefs ->
            if (tag.isBlank()) prefs.remove(Keys.DISMISSED_UPDATE_TAG)
            else prefs[Keys.DISMISSED_UPDATE_TAG] = tag
        }
    }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_UPDATE_ENABLED] = enabled }
    }

    suspend fun setAutoDownloadUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DOWNLOAD_UPDATES] = enabled }
    }

    suspend fun setLastNotifiedUpdateTag(tag: String) {
        context.dataStore.edit { prefs ->
            if (tag.isBlank()) prefs.remove(Keys.LAST_NOTIFIED_UPDATE_TAG)
            else prefs[Keys.LAST_NOTIFIED_UPDATE_TAG] = tag
        }
    }

    suspend fun setLastUpdateCheckAtMillis(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMillis }
    }

    suspend fun markNotificationPermissionPrompted() {
        context.dataStore.edit { it[Keys.PROMPTED_NOTIF_PERM] = true }
    }
}
