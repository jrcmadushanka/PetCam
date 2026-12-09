package com.civdevops.petcam.data.media.di

import com.civdevops.petcam.data.media.MediaStoreMediaRepository
import com.civdevops.petcam.domain.repository.MediaRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMediaRepository(implementation: MediaStoreMediaRepository): MediaRepository
}
