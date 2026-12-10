package com.civdevops.petcam.feature.camera

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.audio.PetSoundCategory
import com.civdevops.petcam.domain.audio.AttentionSoundPlaybackState

internal fun playbackIcon(
    state: AttentionSoundPlaybackState
): ImageVector {
    return when (state) {
        AttentionSoundPlaybackState.Idle,
        is AttentionSoundPlaybackState.Failed,
        is AttentionSoundPlaybackState.Paused -> Icons.Rounded.PlayArrow

        is AttentionSoundPlaybackState.Loading -> Icons.Rounded.HourglassTop
        is AttentionSoundPlaybackState.Playing -> Icons.Rounded.Pause
    }
}

internal fun attentionCategoryIcon(
    category: PetSoundCategory
): ImageVector {
    return when (category) {
        PetSoundCategories.Dogs,
        PetSoundCategories.Cats -> Icons.Rounded.Pets

        PetSoundCategories.Whistles -> Icons.Rounded.GraphicEq
        PetSoundCategories.Toys -> Icons.Rounded.SmartToy
        PetSoundCategories.Other -> Icons.Rounded.MusicNote
        else -> Icons.Rounded.MusicNote
    }
}

@Composable
internal fun attentionCategoryLabel(
    category: PetSoundCategory
): String {
    return when (category) {
        PetSoundCategories.Dogs -> stringResource(R.string.camera_attention_dogs)
        PetSoundCategories.Cats -> stringResource(R.string.camera_attention_cats)
        PetSoundCategories.Whistles -> stringResource(R.string.camera_attention_whistles)
        PetSoundCategories.Toys -> stringResource(R.string.camera_attention_toys)
        PetSoundCategories.Other -> stringResource(R.string.camera_attention_other)
        else -> category.rawValue
    }
}

@Composable
/** Action plus the sound it applies to, e.g. "Play Dog whistle" (handoff section 17). */
internal fun attentionPlaybackLabel(
    state: AttentionSoundPlaybackState,
    soundName: String?,
): String {
    val name = soundName ?: stringResource(R.string.camera_attention_sound)
    return when (state) {
        AttentionSoundPlaybackState.Idle,
        is AttentionSoundPlaybackState.Failed ->
            stringResource(R.string.camera_attention_play, name)

        is AttentionSoundPlaybackState.Loading ->
            stringResource(R.string.camera_attention_loading, name)

        is AttentionSoundPlaybackState.Playing ->
            stringResource(R.string.camera_attention_pause, name)

        is AttentionSoundPlaybackState.Paused ->
            stringResource(R.string.camera_attention_resume, name)
    }
}
