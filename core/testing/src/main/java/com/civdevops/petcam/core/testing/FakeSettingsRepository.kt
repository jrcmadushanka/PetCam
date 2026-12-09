package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.settings.AppSettings
import com.civdevops.petcam.core.model.settings.AudioSettings
import com.civdevops.petcam.core.model.settings.CameraSettings
import com.civdevops.petcam.core.model.settings.ExperienceSettings
import com.civdevops.petcam.core.model.settings.SharingSettings
import com.civdevops.petcam.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = TestSettings.default) : SettingsRepository {
    val settings = MutableStateFlow(initial)

    override fun observeSettings(): Flow<AppSettings> = settings

    override suspend fun updateCameraSettings(settings: CameraSettings) =
        this.settings.update { it.copy(camera = settings) }

    override suspend fun updateAudioSettings(settings: AudioSettings) =
        this.settings.update { it.copy(audio = settings) }

    override suspend fun updateSharingSettings(settings: SharingSettings) =
        this.settings.update { it.copy(sharing = settings) }

    override suspend fun updateExperienceSettings(settings: ExperienceSettings) =
        this.settings.update { it.copy(experience = settings) }
}
