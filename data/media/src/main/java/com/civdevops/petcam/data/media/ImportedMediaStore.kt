package com.civdevops.petcam.data.media

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * The content URIs of items the user added from their photos with the system photo picker.
 * Only the references are stored; the media stays where it is.
 */
class ImportedMediaStore(private val dataStore: DataStore<Preferences>) {

    val uris: Flow<Set<String>> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { preferences -> preferences[URIS].orEmpty() }
        .distinctUntilChanged()

    suspend fun current(): Set<String> = uris.first()

    suspend fun add(added: Collection<String>) {
        if (added.isEmpty()) return
        dataStore.edit { preferences -> preferences[URIS] = preferences[URIS].orEmpty() + added }
    }

    suspend fun remove(uri: String) {
        dataStore.edit { preferences -> preferences[URIS] = preferences[URIS].orEmpty() - uri }
    }

    private companion object {
        val URIS = stringSetPreferencesKey("imported_uris")
    }
}
