package com.civdevops.petcam.data.share.di

import com.civdevops.petcam.data.share.AndroidShareRepository
import com.civdevops.petcam.domain.repository.ShareRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ShareRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindShareRepository(implementation: AndroidShareRepository): ShareRepository
}
