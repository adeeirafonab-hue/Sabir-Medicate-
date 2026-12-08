package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.ownerDataStore: DataStore<Preferences> by preferencesDataStore(name = "sabir_owner_prefs")

data class OwnerSettings(
    val ownerPinHash: String = Formatters.sha256("1234"),
    val isUsingDefaultPin: Boolean = true,
    val isPinLockEnabled: Boolean = true,
    val ownerEmail: String = "",
    val appsScriptUrl: String = "",
    val autoSyncAfterBill: Boolean = false,
    val lastSyncTimeMillis: Long = 0L,
    val lastSyncStatus: String = "Not synced yet",
    val selectedStoreId: Long = -1L, // -1 = All Stores Combined
    val ownerPhotoPath: String = "",
    val developerPhotoPath: String = "",
    val posDraftJson: String = "",
    val developerSupportEmail: String = "support@sabirmedicate.app",
    val developerSupportPhone: String = ""
)

class OwnerPreferences(private val context: Context) {
    private object Keys {
        val OWNER_PIN_HASH = stringPreferencesKey("owner_pin_hash")
        val USING_DEFAULT_PIN = booleanPreferencesKey("using_default_pin")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val OWNER_EMAIL = stringPreferencesKey("owner_email")
        val APPS_SCRIPT_URL = stringPreferencesKey("apps_script_url")
        val AUTO_SYNC_AFTER_BILL = booleanPreferencesKey("auto_sync_after_bill")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
        val SELECTED_STORE_ID = longPreferencesKey("selected_store_id")
        val OWNER_PHOTO_PATH = stringPreferencesKey("owner_photo_path")
        val DEVELOPER_PHOTO_PATH = stringPreferencesKey("developer_photo_path")
        val POS_DRAFT_JSON = stringPreferencesKey("pos_draft_json")
        val DEV_SUPPORT_EMAIL = stringPreferencesKey("dev_support_email")
        val DEV_SUPPORT_PHONE = stringPreferencesKey("dev_support_phone")
    }

    val settingsFlow: Flow<OwnerSettings> = context.ownerDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            OwnerSettings(
                ownerPinHash = prefs[Keys.OWNER_PIN_HASH] ?: Formatters.sha256("1234"),
                isUsingDefaultPin = prefs[Keys.USING_DEFAULT_PIN] ?: true,
                isPinLockEnabled = prefs[Keys.PIN_LOCK_ENABLED] ?: true,
                ownerEmail = prefs[Keys.OWNER_EMAIL] ?: "",
                appsScriptUrl = prefs[Keys.APPS_SCRIPT_URL] ?: "",
                autoSyncAfterBill = prefs[Keys.AUTO_SYNC_AFTER_BILL] ?: false,
                lastSyncTimeMillis = prefs[Keys.LAST_SYNC_TIME] ?: 0L,
                lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "Not synced yet",
                selectedStoreId = prefs[Keys.SELECTED_STORE_ID] ?: -1L,
                ownerPhotoPath = prefs[Keys.OWNER_PHOTO_PATH] ?: "",
                developerPhotoPath = prefs[Keys.DEVELOPER_PHOTO_PATH] ?: "",
                posDraftJson = prefs[Keys.POS_DRAFT_JSON] ?: "",
                developerSupportEmail = prefs[Keys.DEV_SUPPORT_EMAIL] ?: "support@sabirmedicate.app",
                developerSupportPhone = prefs[Keys.DEV_SUPPORT_PHONE] ?: ""
            )
        }

    suspend fun updatePin(newPin: String) {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.OWNER_PIN_HASH] = Formatters.sha256(newPin)
            prefs[Keys.USING_DEFAULT_PIN] = false
        }
    }

    suspend fun setPinLockEnabled(enabled: Boolean) {
        context.ownerDataStore.edit { it[Keys.PIN_LOCK_ENABLED] = enabled }
    }

    suspend fun updateCloudSyncConfig(email: String, scriptUrl: String, autoSync: Boolean) {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.OWNER_EMAIL] = email.trim()
            prefs[Keys.APPS_SCRIPT_URL] = scriptUrl.trim()
            prefs[Keys.AUTO_SYNC_AFTER_BILL] = autoSync
        }
    }

    suspend fun updateSyncResult(timeMillis: Long, status: String) {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIME] = timeMillis
            prefs[Keys.LAST_SYNC_STATUS] = status
        }
    }

    suspend fun setSelectedStoreId(storeId: Long) {
        context.ownerDataStore.edit { it[Keys.SELECTED_STORE_ID] = storeId }
    }

    suspend fun setOwnerPhotoPath(path: String) {
        context.ownerDataStore.edit { it[Keys.OWNER_PHOTO_PATH] = path }
    }

    suspend fun setDeveloperPhotoPath(path: String) {
        context.ownerDataStore.edit { it[Keys.DEVELOPER_PHOTO_PATH] = path }
    }

    suspend fun savePosDraft(draftJson: String) {
        context.ownerDataStore.edit { it[Keys.POS_DRAFT_JSON] = draftJson }
    }

    suspend fun clearPosDraft() {
        context.ownerDataStore.edit { it[Keys.POS_DRAFT_JSON] = "" }
    }

    suspend fun updateDeveloperContact(email: String, phone: String) {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.DEV_SUPPORT_EMAIL] = email.trim()
            prefs[Keys.DEV_SUPPORT_PHONE] = phone.trim()
        }
    }

    suspend fun resetSafeRecovery() {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.POS_DRAFT_JSON] = ""
            prefs[Keys.SELECTED_STORE_ID] = -1L
            prefs[Keys.LAST_SYNC_STATUS] = "Recovered cleanly"
        }
    }
}
