package com.rudnam.app.feature.wakeping.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rudnam.app.core.data.SecurePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class WakePingRepository(
    private val dataStore: DataStore<Preferences>,
    private val securePrefs: SecurePrefs
) {

    val settingsFlow: Flow<WakePingSettings> = dataStore.data.map { prefs ->
        WakePingSettings(
            enabled = prefs[KEY_ENABLED] ?: false,
            gmailAddress = prefs[KEY_GMAIL_ADDRESS] ?: "",
            subjectTag = prefs[KEY_SUBJECT_TAG] ?: WakePingSettings.DEFAULT_SUBJECT_TAG,
            windowStartMinutes = prefs[KEY_WINDOW_START_MINUTES]
                ?: WakePingSettings.DEFAULT_WINDOW_START_MINUTES,
            windowEndMinutes = prefs[KEY_WINDOW_END_MINUTES]
                ?: WakePingSettings.DEFAULT_WINDOW_END_MINUTES,
            lastSentDate = prefs[KEY_LAST_SENT_DATE],
            lastStatusMessage = prefs[KEY_LAST_STATUS_MESSAGE],
            lastErrorMessage = prefs[KEY_LAST_ERROR_MESSAGE]
        )
    }

    fun getAppPassword(): String = securePrefs.getString(KEY_APP_PASSWORD)

    fun setAppPassword(password: String) {
        securePrefs.putString(KEY_APP_PASSWORD, password.trim())
    }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ENABLED] = enabled
        }
    }

    suspend fun saveConfig(
        gmailAddress: String,
        appPassword: String,
        subjectTag: String,
        windowStartMinutes: Int,
        windowEndMinutes: Int
    ) {
        setAppPassword(appPassword)
        val cleanSubject = subjectTag.trim().ifBlank { WakePingSettings.DEFAULT_SUBJECT_TAG }
        dataStore.edit { prefs ->
            prefs[KEY_GMAIL_ADDRESS] = gmailAddress.trim()
            prefs[KEY_SUBJECT_TAG] = cleanSubject
            prefs[KEY_WINDOW_START_MINUTES] = windowStartMinutes.coerceIn(0, 23 * 60 + 59)
            prefs[KEY_WINDOW_END_MINUTES] = windowEndMinutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun markSent(date: LocalDate, statusMessage: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SENT_DATE] = date.toString()
            prefs[KEY_LAST_STATUS_MESSAGE] = statusMessage
            prefs.remove(KEY_LAST_ERROR_MESSAGE)
        }
    }

    suspend fun recordStatus(statusMessage: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_STATUS_MESSAGE] = statusMessage
            prefs.remove(KEY_LAST_ERROR_MESSAGE)
        }
    }

    suspend fun recordError(errorMessage: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_ERROR_MESSAGE] = errorMessage
        }
    }

    suspend fun resetTodayLock() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LAST_SENT_DATE)
            prefs[KEY_LAST_STATUS_MESSAGE] = "Daily lock cleared"
            prefs.remove(KEY_LAST_ERROR_MESSAGE)
        }
    }

    companion object {
        private val KEY_ENABLED = booleanPreferencesKey("wakeping_enabled")
        private val KEY_GMAIL_ADDRESS = stringPreferencesKey("wakeping_gmail_address")
        private val KEY_SUBJECT_TAG = stringPreferencesKey("wakeping_subject_tag")
        private val KEY_WINDOW_START_MINUTES = intPreferencesKey("wakeping_window_start_minutes")
        private val KEY_WINDOW_END_MINUTES = intPreferencesKey("wakeping_window_end_minutes")
        private val KEY_LAST_SENT_DATE = stringPreferencesKey("wakeping_last_sent_date")
        private val KEY_LAST_STATUS_MESSAGE = stringPreferencesKey("wakeping_last_status_message")
        private val KEY_LAST_ERROR_MESSAGE = stringPreferencesKey("wakeping_last_error_message")

        private const val KEY_APP_PASSWORD = "wakeping_gmail_app_password"
    }
}
