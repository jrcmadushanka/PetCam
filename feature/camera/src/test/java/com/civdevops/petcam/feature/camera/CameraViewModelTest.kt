package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.SoundPackId
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.audio.PetSoundGain
import com.civdevops.petcam.core.model.audio.PetSoundSource
import com.civdevops.petcam.core.model.camera.CameraCapabilities
import com.civdevops.petcam.core.model.camera.CameraLens
import com.civdevops.petcam.core.model.camera.CameraLensCapabilities
import com.civdevops.petcam.core.model.camera.CaptureMode
import com.civdevops.petcam.core.model.camera.FlashMode
import com.civdevops.petcam.core.model.camera.RecordingFailure
import com.civdevops.petcam.core.model.camera.RecordingState
import com.civdevops.petcam.core.model.camera.VideoQuality
import com.civdevops.petcam.core.model.settings.AppSettings
import com.civdevops.petcam.core.model.settings.AudioSettings
import com.civdevops.petcam.core.model.settings.CameraSettings
import com.civdevops.petcam.core.model.settings.ExperienceSettings
import com.civdevops.petcam.core.model.settings.PetSoundVolumeMode
import com.civdevops.petcam.core.model.settings.SharingSettings
import com.civdevops.petcam.core.testing.MainDispatcherRule
import com.civdevops.petcam.domain.audio.AttentionSoundFailure
import com.civdevops.petcam.domain.audio.AttentionSoundPlaybackResult
import com.civdevops.petcam.domain.audio.AttentionSoundPlaybackState
import com.civdevops.petcam.domain.audio.AttentionSoundPlayer
import com.civdevops.petcam.domain.camera.CameraOperationResult
import com.civdevops.petcam.domain.camera.PhotoCaptureFailure
import com.civdevops.petcam.domain.camera.PhotoCaptureResult
import com.civdevops.petcam.domain.camera.RecordingCommandResult
import com.civdevops.petcam.domain.camera.VideoRecordingRequest
import com.civdevops.petcam.domain.camera.VideoRecordingResult
import com.civdevops.petcam.domain.repository.CameraRepository
import com.civdevops.petcam.domain.repository.PetSoundRepository
import com.civdevops.petcam.domain.repository.SettingsRepository
import com.civdevops.petcam.domain.usecase.audio.ObserveAttentionSoundPlaybackStateUseCase
import com.civdevops.petcam.domain.usecase.audio.ObservePlayablePetSoundsUseCase
import com.civdevops.petcam.domain.usecase.audio.PauseAttentionSoundUseCase
import com.civdevops.petcam.domain.usecase.audio.PlayAttentionSoundUseCase
import com.civdevops.petcam.domain.usecase.audio.ResolveEffectiveSoundGainUseCase
import com.civdevops.petcam.domain.usecase.audio.ResumeAttentionSoundUseCase
import com.civdevops.petcam.domain.usecase.audio.StopAttentionSoundUseCase
import com.civdevops.petcam.domain.usecase.camera.CapturePhotoUseCase
import com.civdevops.petcam.domain.usecase.camera.ObserveRecordingStateUseCase
import com.civdevops.petcam.domain.usecase.camera.PauseVideoRecordingUseCase
import com.civdevops.petcam.domain.usecase.camera.ResolveAvailableCameraLensUseCase
import com.civdevops.petcam.domain.usecase.camera.ResolveEffectiveFlashModeUseCase
import com.civdevops.petcam.domain.usecase.camera.ResolveSupportedVideoQualityUseCase
import com.civdevops.petcam.domain.usecase.camera.ResumeVideoRecordingUseCase
import com.civdevops.petcam.domain.usecase.camera.SetTorchEnabledUseCase
import com.civdevops.petcam.domain.usecase.camera.StartVideoRecordingUseCase
import com.civdevops.petcam.domain.usecase.camera.StopVideoRecordingUseCase
import com.civdevops.petcam.domain.usecase.settings.ObserveSettingsUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.core.testing.FakeMediaRepository as CoreFakeMediaRepository
import com.civdevops.petcam.core.testing.FakeShareRepository as CoreFakeShareRepository
import com.civdevops.petcam.domain.usecase.share.ResolveQuickShareTargetUseCase
import com.civdevops.petcam.domain.usecase.share.ShareAfterCaptureUseCase
import com.civdevops.petcam.domain.usecase.share.ShareMediaUseCase

class CameraViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `unsupported flash falls back to off`() = runTest {
        val cameraRepository = FakeCameraRepository()
        val viewModel = createViewModel(cameraRepository)

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        val ready = viewModel.uiState.value.configuration as CameraConfigurationState.Ready

        assertEquals(CameraLens.FRONT, ready.lens)
        assertEquals(FlashMode.OFF, ready.flashMode)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `switch lens selects another available lens`() = runTest {
        val viewModel = createViewModel(FakeCameraRepository())

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.SwitchLens)
        advanceUntilIdle()

        val ready = viewModel.uiState.value.configuration as CameraConfigurationState.Ready
        assertEquals(CameraLens.BACK, ready.lens)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `successful capture updates photo state`() = runTest {
        val mediaId = MediaId("content://petcam/test/photo")
        val cameraRepository = FakeCameraRepository(PhotoCaptureResult.Saved(mediaId))
        val viewModel = createViewModel(cameraRepository)

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onAction(CameraAction.CapturePhoto)
        advanceUntilIdle()

        assertEquals(PhotoCaptureState.Saved(mediaId), viewModel.uiState.value.photoCapture)
        assertEquals(1, cameraRepository.captureCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `saved photo opens share only when auto share is enabled`() = runTest {
        val mediaId = MediaId("content://petcam/test/shared-photo")
        val photo = com.civdevops.petcam.core.model.media.MediaItem.Photo(mediaId, 1_000)
        for (autoShare in listOf(false, true)) {
            val share = CoreFakeShareRepository()
            val base = sampleSettings()
            val viewModel = createViewModel(
                FakeCameraRepository(PhotoCaptureResult.Saved(mediaId)),
                settings = base.copy(sharing = base.sharing.copy(autoOpenShareAfterCapture = autoShare)),
                shareRepository = share,
                mediaRepository = CoreFakeMediaRepository(appMedia = listOf(photo)),
            )
            val collector = backgroundScope.launch { viewModel.uiState.collect() }

            viewModel.onAction(CameraAction.CapturePhoto)
            advanceUntilIdle()

            assertEquals(PhotoCaptureState.Saved(mediaId), viewModel.uiState.value.photoCapture)
            val expected = if (autoShare) listOf<Pair<com.civdevops.petcam.core.model.media.MediaItem, QuickShareTarget?>>(photo to null) else emptyList()
            assertEquals(expected, share.launches)
            collector.cancel()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `left-handed setting reaches the camera ui state`() = runTest {
        val base = sampleSettings()
        val viewModel = createViewModel(
            FakeCameraRepository(),
            settings = base.copy(experience = base.experience.copy(leftHandedControls = true)),
        )
        backgroundScope.launch { viewModel.uiState.collect() }
        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.leftHandedControls)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `failed capture never opens share even when auto share is enabled`() = runTest {
        val share = CoreFakeShareRepository()
        val base = sampleSettings()
        val viewModel = createViewModel(
            FakeCameraRepository(PhotoCaptureResult.Failed(PhotoCaptureFailure.CAPTURE_FAILED)),
            settings = base.copy(sharing = base.sharing.copy(autoOpenShareAfterCapture = true)),
            shareRepository = share,
        )
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onAction(CameraAction.CapturePhoto)
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), share.launches)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `capture failure updates photo state`() = runTest {
        val failure = PhotoCaptureFailure.CAPTURE_FAILED
        val cameraRepository = FakeCameraRepository(PhotoCaptureResult.Failed(failure))
        val viewModel = createViewModel(cameraRepository)

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onAction(CameraAction.CapturePhoto)
        advanceUntilIdle()

        assertEquals(PhotoCaptureState.Failed(failure), viewModel.uiState.value.photoCapture)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `video without audio starts without microphone permission`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            repository, sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = false)
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(VideoQuality.FHD, repository.startRequest?.quality)
        assertEquals(false, repository.startRequest?.recordAudio)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `video with audio requests microphone permission before recording`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            repository, sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = true)
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        val effect = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.effects.first()
        }

        viewModel.onAction(CameraAction.StartVideoRecording)

        assertEquals(CameraEffect.RequestMicrophonePermission, effect.await())
        assertEquals(null, repository.startRequest)

        viewModel.onMicrophonePermissionChanged(true)
        advanceUntilIdle()

        assertEquals(true, repository.startRequest?.recordAudio)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `mode and lens cannot change while recording`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            repository, sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = false)
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        val initialLens =
            (viewModel.uiState.value.configuration as CameraConfigurationState.Ready).lens

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        viewModel.onAction(CameraAction.SetCaptureMode(CaptureMode.PHOTO))
        viewModel.onAction(CameraAction.SwitchLens)
        advanceUntilIdle()

        assertEquals(CaptureMode.VIDEO, viewModel.uiState.value.captureMode)

        val currentLens =
            (viewModel.uiState.value.configuration as CameraConfigurationState.Ready).lens

        assertEquals(initialLens, currentLens)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `pause resume and stop recording follow valid lifecycle`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            repository, sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = false)
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        viewModel.onAction(CameraAction.PauseVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.pauseCount)
        assertTrue(repository.recordingState.value is RecordingState.Paused)

        viewModel.onAction(CameraAction.ResumeVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.resumeCount)
        assertTrue(repository.recordingState.value is RecordingState.Recording)

        viewModel.onAction(CameraAction.StopVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.stopCount)
        assertEquals(RecordingState.Idle, repository.recordingState.value)
        assert(viewModel.uiState.value.videoCapture is VideoCaptureState.Saved)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `video flash toggles torch`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            repository, sampleSettings(
                defaultMode = CaptureMode.VIDEO, recordAudio = false, defaultLens = CameraLens.BACK
            )
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        val ready = viewModel.uiState.value.configuration as CameraConfigurationState.Ready
        assertTrue(ready.flashSupported)

        viewModel.onAction(CameraAction.ToggleVideoTorch)
        advanceUntilIdle()

        assertTrue(repository.torchEnabled)
        assertTrue(viewModel.uiState.value.videoTorchEnabled)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `default audio category selects playable sound`() = runTest {
        val viewModel = createViewModel(
            cameraRepository = FakeCameraRepository(), settings = sampleSettings()
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        assertEquals(
            PetSoundCategories.Dogs, viewModel.uiState.value.attentionSound.selectedCategory
        )

        assertEquals(
            PetSoundId("starter:dog_01"), viewModel.uiState.value.attentionSound.selectedSoundId
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `permission result does not start video after camera becomes inactive`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = true)
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        val effect = async(start = CoroutineStart.UNDISPATCHED) {
            viewModel.effects.first()
        }

        viewModel.onAction(CameraAction.StartVideoRecording)

        assertEquals(CameraEffect.RequestMicrophonePermission, effect.await())
        assertEquals(null, repository.startRequest)

        viewModel.onAction(CameraAction.CameraInactive)
        viewModel.onMicrophonePermissionChanged(true)
        advanceUntilIdle()

        assertEquals(null, repository.startRequest)
        assertEquals(RecordingState.Idle, repository.recordingState.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `late successful video start is stopped after camera becomes inactive`() = runTest {
        val repository = FakeCameraRepository()
        val startGate = CompletableDeferred<Unit>()
        val attentionPlayer = FakeAttentionSoundPlayer()

        repository.startGate = startGate

        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = false),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        runCurrent()

        assertEquals(false, repository.startRequest?.recordAudio)

        viewModel.onAction(CameraAction.CameraInactive)
        startGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.stopCount)
        assertEquals(RecordingState.Idle, repository.recordingState.value)
        assertEquals(0, attentionPlayer.playCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `photo shutter press plays looping sound and release captures exactly once`() = runTest {
        val mediaId = MediaId("content://petcam/test/attention-photo")
        val repository = FakeCameraRepository(PhotoCaptureResult.Saved(mediaId))
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(defaultMode = CaptureMode.PHOTO),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.PhotoShutterPressed)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(true, attentionPlayer.lastLoop)
        assertEquals(
            PetSoundId("starter:dog_01"),
            attentionPlayer.lastSoundId
        )
        assertEquals(true, viewModel.uiState.value.photoShutterPressed)
        assertEquals(0, repository.captureCount)

        viewModel.onAction(CameraAction.PhotoShutterReleased)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.stopCount)
        assertEquals(1, repository.captureCount)
        assertEquals(false, viewModel.uiState.value.photoShutterPressed)
        assertEquals(
            PhotoCaptureState.Saved(mediaId),
            viewModel.uiState.value.photoCapture
        )

        viewModel.onAction(CameraAction.PhotoShutterReleased)
        advanceUntilIdle()

        assertEquals(1, repository.captureCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `photo shutter cancellation stops sound without capturing`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(defaultMode = CaptureMode.PHOTO),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.PhotoShutterPressed)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(true, attentionPlayer.lastLoop)
        assertEquals(true, viewModel.uiState.value.photoShutterPressed)

        viewModel.onAction(CameraAction.PhotoShutterCancelled)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.stopCount)
        assertEquals(0, repository.captureCount)
        assertEquals(false, viewModel.uiState.value.photoShutterPressed)
        assertEquals(
            PhotoCaptureState.Idle,
            viewModel.uiState.value.photoCapture
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `repeated photo shutter press while held does not restart sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.PhotoShutterPressed)
        viewModel.onAction(CameraAction.PhotoShutterPressed)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(true, attentionPlayer.lastLoop)

        viewModel.onAction(CameraAction.PhotoShutterCancelled)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.stopCount)
        assertEquals(0, repository.captureCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `audio playback failure does not prevent photo capture`() = runTest {
        val mediaId = MediaId("content://petcam/test/audio-failure-photo")
        val repository = FakeCameraRepository(PhotoCaptureResult.Saved(mediaId))
        val attentionPlayer = FakeAttentionSoundPlayer().apply {
            playResult = AttentionSoundPlaybackResult.Failed(
                AttentionSoundFailure.PLAYBACK_FAILED
            )
        }

        val viewModel = createViewModel(
            cameraRepository = repository,
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.CapturePhoto)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(1, repository.captureCount)
        assertEquals(
            PhotoCaptureState.Saved(mediaId),
            viewModel.uiState.value.photoCapture
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `unexpected audio exception does not prevent photo capture`() = runTest {
        val mediaId = MediaId("content://petcam/test/audio-exception-photo")
        val repository = FakeCameraRepository(PhotoCaptureResult.Saved(mediaId))
        val attentionPlayer = FakeAttentionSoundPlayer().apply {
            playException = IllegalStateException("Simulated player failure")
        }

        val viewModel = createViewModel(
            cameraRepository = repository,
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.CapturePhoto)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(1, repository.captureCount)
        assertEquals(
            PhotoCaptureState.Saved(mediaId),
            viewModel.uiState.value.photoCapture
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `disabled photo attention setting captures without playing sound`() = runTest {
        val mediaId = MediaId("content://petcam/test/silent-photo")
        val repository = FakeCameraRepository(PhotoCaptureResult.Saved(mediaId))
        val attentionPlayer = FakeAttentionSoundPlayer()

        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(playOnPhotoCapture = false),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.onAction(CameraAction.PhotoShutterPressed)
        advanceUntilIdle()

        assertEquals(0, attentionPlayer.playCount)

        viewModel.onAction(CameraAction.PhotoShutterReleased)
        advanceUntilIdle()

        assertEquals(0, attentionPlayer.playCount)
        assertEquals(1, repository.captureCount)
        assertEquals(
            PhotoCaptureState.Saved(mediaId),
            viewModel.uiState.value.photoCapture
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recording pause and resume control automatically playing attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertEquals(true, attentionPlayer.lastLoop)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Playing
        )

        viewModel.onAction(CameraAction.PauseVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.pauseCount)
        assertEquals(1, attentionPlayer.pauseCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Paused
        )

        viewModel.onAction(CameraAction.ResumeVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.resumeCount)
        assertEquals(1, attentionPlayer.resumeCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Playing
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recording resume does not override manually paused attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Playing
        )

        viewModel.onAction(CameraAction.ToggleAttentionSoundPlayback)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.pauseCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Paused
        )

        viewModel.onAction(CameraAction.PauseVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.pauseCount)
        assertEquals(1, attentionPlayer.pauseCount)

        viewModel.onAction(CameraAction.ResumeVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.resumeCount)
        assertEquals(0, attentionPlayer.resumeCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Paused
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `video recording does not start attention sound when looping is disabled`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = false
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertTrue(
            repository.recordingState.value is RecordingState.Recording
        )
        assertEquals(0, attentionPlayer.playCount)
        assertEquals(
            AttentionSoundPlaybackState.Idle,
            attentionPlayer.state.value
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `stopping video stops attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)
        assertTrue(
            attentionPlayer.state.value is AttentionSoundPlaybackState.Playing
        )

        viewModel.onAction(CameraAction.StopVideoRecording)
        advanceUntilIdle()

        assertEquals(1, repository.stopCount)
        assertTrue(attentionPlayer.stopCount >= 1)
        assertEquals(
            AttentionSoundPlaybackState.Idle,
            attentionPlayer.state.value
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recording finalization stops attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)

        val stopCountBeforeFinalizing = attentionPlayer.stopCount
        repository.recordingState.value = RecordingState.Finalizing
        advanceUntilIdle()

        assertTrue(
            attentionPlayer.stopCount > stopCountBeforeFinalizing
        )
        assertEquals(
            AttentionSoundPlaybackState.Idle,
            attentionPlayer.state.value
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recording failure stops attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)

        val stopCountBeforeFailure = attentionPlayer.stopCount
        repository.recordingState.value =
            RecordingState.Failed(RecordingFailure.UNKNOWN)

        advanceUntilIdle()

        assertTrue(
            attentionPlayer.stopCount > stopCountBeforeFailure
        )
        assertEquals(
            AttentionSoundPlaybackState.Idle,
            attentionPlayer.state.value
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `leaving the camera while recording stops and finalizes the video`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(defaultMode = CaptureMode.VIDEO, recordAudio = false),
        )
        backgroundScope.launch { viewModel.uiState.collect() }
        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()
        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.recordingInProgress)

        viewModel.onAction(CameraAction.CameraInactive)
        advanceUntilIdle()

        assertEquals(1, repository.stopCount)
        assertEquals(false, viewModel.uiState.value.recordingInProgress)
        assertTrue(viewModel.uiState.value.videoCapture is VideoCaptureState.Saved)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `leaving the camera while idle does not touch recording`() = runTest {
        val repository = FakeCameraRepository()
        val viewModel = createViewModel(cameraRepository = repository)
        backgroundScope.launch { viewModel.uiState.collect() }
        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.CameraInactive)
        advanceUntilIdle()

        assertEquals(0, repository.stopCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `camera lifecycle exit stops attention sound`() = runTest {
        val repository = FakeCameraRepository()
        val attentionPlayer = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            cameraRepository = repository,
            settings = sampleSettings(
                defaultMode = CaptureMode.VIDEO,
                recordAudio = false,
                loopDuringRecording = true
            ),
            attentionPlayer = attentionPlayer
        )

        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onCapabilitiesChanged(testCapabilities())
        advanceUntilIdle()

        viewModel.onAction(CameraAction.StartVideoRecording)
        advanceUntilIdle()

        assertEquals(1, attentionPlayer.playCount)

        val stopCountBeforeExit = attentionPlayer.stopCount
        viewModel.onAction(CameraAction.CameraInactive)
        advanceUntilIdle()

        assertTrue(
            attentionPlayer.stopCount > stopCountBeforeExit
        )
        assertEquals(
            AttentionSoundPlaybackState.Idle,
            attentionPlayer.state.value
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `auto play selection setting is exposed to camera UI`() = runTest {
        val viewModel = createViewModel(
            cameraRepository = FakeCameraRepository(),
            settings = sampleSettings(autoPlayOnSoundSelection = true)
        )

        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.uiState.collect()
        }
        runCurrent()

        assertTrue(viewModel.uiState.value.autoPlayOnSoundSelection)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `settled sound previews once at exactly 500 milliseconds`() = runTest {
        val player = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            FakeCameraRepository(), sampleSettings(autoPlayOnSoundSelection = true), player,
            selectionTestSounds()
        )
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
        runCurrent()
        val target = selectionTestSounds()[1].id
        viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(target))
        runCurrent()
        advanceTimeBy(499)
        runCurrent()
        assertEquals(0, player.playCount)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, player.playCount)
        assertEquals(target, player.lastSoundId)
        assertFalse(player.lastLoop)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `new scrolling cancels pending preview`() = runTest {
        val player = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            FakeCameraRepository(), sampleSettings(autoPlayOnSoundSelection = true), player,
            selectionTestSounds()
        )
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
        runCurrent()
        viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[1].id))
        runCurrent()
        advanceTimeBy(250)
        viewModel.onAction(CameraAction.AttentionSoundScrollStarted)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(0, player.playCount)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `only latest settled selection previews`() = runTest {
        val player = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(
            FakeCameraRepository(), sampleSettings(autoPlayOnSoundSelection = true), player,
            selectionTestSounds()
        )
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
        runCurrent()
        viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[1].id))
        runCurrent()
        advanceTimeBy(250)
        viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[2].id))
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, player.playCount)
        assertEquals(selectionTestSounds()[2].id, player.lastSoundId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `camera exit mode change and manual playback cancel pending preview`() = runTest {
        for (action in listOf(CameraAction.CameraInactive, CameraAction.SetCaptureMode(CaptureMode.VIDEO), CameraAction.ToggleAttentionSoundPlayback)) {
            val player = FakeAttentionSoundPlayer()
            val viewModel = createViewModel(
                FakeCameraRepository(), sampleSettings(autoPlayOnSoundSelection = true), player,
                selectionTestSounds()
            )
            backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
            runCurrent()
            viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[1].id))
            runCurrent()
            viewModel.onAction(action)
            runCurrent()
            val manualPlayCount = player.playCount
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(manualPlayCount, player.playCount)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `disabled preview invalid sound and unchanged selection never play`() = runTest {
        for (enabled in listOf(false, true)) {
            val player = FakeAttentionSoundPlayer()
            val viewModel = createViewModel(
                FakeCameraRepository(), sampleSettings(autoPlayOnSoundSelection = enabled), player,
                selectionTestSounds()
            )
            backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
            runCurrent()
            viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(PetSoundId("missing")))
            runCurrent()
            viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[0].id))
            runCurrent()
            if (!enabled) viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[1].id))
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(0, player.playCount)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `disabling selection preview during debounce cancels it`() = runTest {
        val settings = sampleSettings(autoPlayOnSoundSelection = true)
        val repository = FakeSettingsRepository(settings)
        val player = FakeAttentionSoundPlayer()
        val viewModel = createViewModel(FakeCameraRepository(), settings, player, selectionTestSounds(), repository)
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.uiState.collect() }
        runCurrent()
        viewModel.onAction(CameraAction.AttentionSoundSelectionSettled(selectionTestSounds()[1].id))
        runCurrent()
        advanceTimeBy(250)
        repository.updateAudioSettings(settings.audio.copy(autoPlayOnSoundSelection = false))
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(0, player.playCount)
    }

    private fun selectionTestSounds(): List<PetSound> {
        val first = testSounds()[0]
        return listOf(first, first.copy(id = PetSoundId("starter:dog_02"), name = "Dog two"), first.copy(id = PetSoundId("starter:dog_03"), name = "Dog three"))
    }

    private fun createViewModel(
        cameraRepository: CameraRepository,
        settings: AppSettings = sampleSettings(),
        attentionPlayer: AttentionSoundPlayer = FakeAttentionSoundPlayer(),
        sounds: List<PetSound> = testSounds(),
        settingsRepository: SettingsRepository = FakeSettingsRepository(settings),
        shareRepository: CoreFakeShareRepository = CoreFakeShareRepository(),
        mediaRepository: CoreFakeMediaRepository = CoreFakeMediaRepository(),
    ): CameraViewModel {
        val soundRepository = FakePetSoundRepository(sounds)
        val gainUseCase = ResolveEffectiveSoundGainUseCase()

        return CameraViewModel(
            observeSettingsUseCase = ObserveSettingsUseCase(settingsRepository),
            resolveAvailableCameraLensUseCase = ResolveAvailableCameraLensUseCase(),
            resolveEffectiveFlashModeUseCase = ResolveEffectiveFlashModeUseCase(),
            resolveSupportedVideoQualityUseCase = ResolveSupportedVideoQualityUseCase(),
            capturePhotoUseCase = CapturePhotoUseCase(cameraRepository),
            observeRecordingStateUseCase = ObserveRecordingStateUseCase(cameraRepository),
            startVideoRecordingUseCase = StartVideoRecordingUseCase(cameraRepository),
            pauseVideoRecordingUseCase = PauseVideoRecordingUseCase(cameraRepository),
            resumeVideoRecordingUseCase = ResumeVideoRecordingUseCase(cameraRepository),
            stopVideoRecordingUseCase = StopVideoRecordingUseCase(cameraRepository),
            setTorchEnabledUseCase = SetTorchEnabledUseCase(cameraRepository),
            observePlayablePetSoundsUseCase = ObservePlayablePetSoundsUseCase(soundRepository),
            playAttentionSoundUseCase = PlayAttentionSoundUseCase(attentionPlayer, gainUseCase),
            stopAttentionSoundUseCase = StopAttentionSoundUseCase(attentionPlayer),
            observeAttentionSoundPlaybackStateUseCase = ObserveAttentionSoundPlaybackStateUseCase(attentionPlayer),
            pauseAttentionSoundUseCase = PauseAttentionSoundUseCase(attentionPlayer),
            resumeAttentionSoundUseCase = ResumeAttentionSoundUseCase(attentionPlayer),
            shareAfterCaptureUseCase = ShareAfterCaptureUseCase(
                settingsRepository,
                ShareMediaUseCase(mediaRepository, shareRepository, ResolveQuickShareTargetUseCase(shareRepository)),
            ),
        )
    }

    private class FakePetSoundRepository(private val sounds: List<PetSound>) : PetSoundRepository {

        override fun observePetSounds(): Flow<List<PetSound>> = flowOf(sounds)

        override suspend fun getPetSound(id: PetSoundId): PetSound? {
            return sounds.firstOrNull { it.id == id }
        }
    }

    private class FakeAttentionSoundPlayer : AttentionSoundPlayer {

        val state = MutableStateFlow<AttentionSoundPlaybackState>(AttentionSoundPlaybackState.Idle)

        var lastSoundId: PetSoundId? = null
        var lastLoop = false
        var playCount = 0
        var pauseCount = 0
        var resumeCount = 0
        var stopCount = 0
        var playResult: AttentionSoundPlaybackResult =
            AttentionSoundPlaybackResult.Started

        var playException: RuntimeException? = null

        override fun observePlaybackState(): Flow<AttentionSoundPlaybackState> {
            return state
        }

        override suspend fun play(
            soundId: PetSoundId,
            gain: PetSoundGain,
            loop: Boolean
        ): AttentionSoundPlaybackResult {
            playCount++
            lastSoundId = soundId
            lastLoop = loop

            playException?.let { throw it }

            when (val result = playResult) {
                AttentionSoundPlaybackResult.Started -> {
                    state.value = AttentionSoundPlaybackState.Playing(soundId, loop)
                }

                AttentionSoundPlaybackResult.Cancelled -> {
                    state.value = AttentionSoundPlaybackState.Idle
                }

                is AttentionSoundPlaybackResult.Failed -> {
                    state.value = AttentionSoundPlaybackState.Failed(result.failure)
                }
            }

            return playResult
        }

        override suspend fun pause() {
            val current = state.value as? AttentionSoundPlaybackState.Playing ?: return
            pauseCount++
            state.value = AttentionSoundPlaybackState.Paused(current.soundId, current.looping)
        }

        override suspend fun resume() {
            val current = state.value as? AttentionSoundPlaybackState.Paused ?: return
            resumeCount++
            state.value = AttentionSoundPlaybackState.Playing(current.soundId, current.looping)
        }

        override suspend fun stop() {
            stopCount++
            state.value = AttentionSoundPlaybackState.Idle
        }
    }

    private class FakeCameraRepository(
        var captureResult: PhotoCaptureResult = PhotoCaptureResult.Failed(PhotoCaptureFailure.UNKNOWN)
    ) : CameraRepository {

        val recordingState = MutableStateFlow<RecordingState>(RecordingState.Idle)

        var startRequest: VideoRecordingRequest? = null
        var startGate: CompletableDeferred<Unit>? = null
        var pauseCount = 0
        var resumeCount = 0
        var stopCount = 0

        var stopResult: VideoRecordingResult =
            VideoRecordingResult.Saved(MediaId("content://petcam/test/video"))
        var captureCount = 0

        var torchEnabled = false

        override fun observeCapabilities(): Flow<CameraCapabilities> = flowOf(testCapabilities())
        override fun observeRecordingState(): Flow<RecordingState> = recordingState
        override suspend fun setLens(lens: CameraLens) = CameraOperationResult.Success
        override suspend fun setFlashMode(flashMode: FlashMode) = CameraOperationResult.Success

        override suspend fun capturePhoto(): PhotoCaptureResult {
            captureCount++
            return captureResult
        }

        override suspend fun startVideoRecording(request: VideoRecordingRequest): RecordingCommandResult {
            startRequest = request
            startGate?.await()
            recordingState.value = RecordingState.Recording(0)
            return RecordingCommandResult.Success
        }

        override suspend fun pauseVideoRecording(): RecordingCommandResult {
            pauseCount++
            val elapsed = (recordingState.value as? RecordingState.Recording)?.elapsedMillis ?: 0
            recordingState.value = RecordingState.Paused(elapsed)
            return RecordingCommandResult.Success
        }

        override suspend fun resumeVideoRecording(): RecordingCommandResult {
            resumeCount++
            val elapsed = (recordingState.value as? RecordingState.Paused)?.elapsedMillis ?: 0
            recordingState.value = RecordingState.Recording(elapsed)
            return RecordingCommandResult.Success
        }

        override suspend fun stopVideoRecording(): VideoRecordingResult {
            stopCount++
            recordingState.value = RecordingState.Idle
            return stopResult
        }

        override suspend fun setTorchEnabled(enabled: Boolean): CameraOperationResult {
            torchEnabled = enabled
            return CameraOperationResult.Success
        }
    }

    private class FakeSettingsRepository(initial: AppSettings) : SettingsRepository {

        private val settings = MutableStateFlow(initial)

        override fun observeSettings(): Flow<AppSettings> = settings

        override suspend fun updateCameraSettings(settings: CameraSettings) {
            this.settings.value = this.settings.value.copy(camera = settings)
        }

        override suspend fun updateAudioSettings(settings: AudioSettings) {
            this.settings.value = this.settings.value.copy(audio = settings)
        }
        override suspend fun updateSharingSettings(settings: SharingSettings) = Unit
        override suspend fun updateExperienceSettings(settings: ExperienceSettings) = Unit
    }

    private companion object {

        fun testSounds(): List<PetSound> {
            val packId = SoundPackId("starter")

            return listOf(
                PetSound(
                    id = PetSoundId("starter:dog_01"),
                    packId = packId,
                    category = PetSoundCategories.Dogs,
                    name = "Dog",
                    source = PetSoundSource.Bundled
                ), PetSound(
                    id = PetSoundId("starter:cat_01"),
                    packId = packId,
                    category = PetSoundCategories.Cats,
                    name = "Cat",
                    source = PetSoundSource.Bundled
                )
            )
        }

        fun testCapabilities() = CameraCapabilities(
            mapOf(
                CameraLens.BACK to CameraLensCapabilities(
                    flashSupported = true,
                    supportedVideoQualities = setOf(VideoQuality.FHD, VideoQuality.HD)
                ), CameraLens.FRONT to CameraLensCapabilities(
                    flashSupported = false,
                    supportedVideoQualities = setOf(VideoQuality.FHD, VideoQuality.HD)
                )
            )
        )

        fun sampleSettings(
            defaultMode: CaptureMode = CaptureMode.PHOTO,
            recordAudio: Boolean = true,
            defaultLens: CameraLens = CameraLens.FRONT,
            playOnPhotoCapture: Boolean = true,
            loopDuringRecording: Boolean = false,
            autoPlayOnSoundSelection: Boolean = false
        ) = AppSettings(
            camera = CameraSettings(
                defaultMode = defaultMode,
                defaultLens = defaultLens,
                flashMode = FlashMode.AUTO,
                videoQuality = VideoQuality.FHD,
                recordAudio = recordAudio
            ), audio = AudioSettings(
                defaultCategory = PetSoundCategories.Dogs,
                volumeMode = PetSoundVolumeMode.FollowDevice,
                customVolumePercent = 75,
                loopDuringRecording = loopDuringRecording,
                playOnPhotoCapture = playOnPhotoCapture,
                autoPlayOnSoundSelection = autoPlayOnSoundSelection
            ), sharing = SharingSettings(
                autoOpenShareAfterCapture = false, preferredQuickShareTarget = null
            ), experience = ExperienceSettings(
                keepScreenAwakeWhileRecording = true,
                hapticsEnabled = true,
                confirmDelete = true
            )
        )
    }
}
