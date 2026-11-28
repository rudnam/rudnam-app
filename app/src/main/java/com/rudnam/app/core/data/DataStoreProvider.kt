package com.rudnam.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

val Context.rudnamDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rudnam_prefs"
)
