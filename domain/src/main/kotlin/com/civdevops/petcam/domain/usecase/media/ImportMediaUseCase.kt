package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.domain.media.MediaImportResult
import com.civdevops.petcam.domain.repository.MediaRepository
import javax.inject.Inject

/** Adds items the user picked from their photos to the gallery. */
class ImportMediaUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
) {
    suspend operator fun invoke(ids: List<MediaId>): MediaImportResult =
        if (ids.isEmpty()) MediaImportResult(0, 0, 0) else mediaRepository.importMedia(ids)
}
