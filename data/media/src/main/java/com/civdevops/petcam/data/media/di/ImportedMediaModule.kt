package com.civdevops.petcam.data.media.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.civdevops.petcam.data.media.ImportedMediaStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.importedMediaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "petcam_imported_media",
)

@Module
@InstallIn(SingletonComponent::class)
object ImportedMediaModule {

    @Provides
    @Singleton
    fun provideImportedMediaStore(@ApplicationContext context: Context): ImportedMediaStore =
        ImportedMediaStore(context.importedMediaDataStore)
}
