package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.PestControlRodent
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@Composable
internal fun SoundArtworkView(
    artwork: SoundArtwork,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = LocalContentColor.current
) {
    when (artwork) {
        is SoundArtwork.Icon -> Icon(
            imageVector = artwork.key.imageVector(),
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint
        )

        is SoundArtwork.Drawable -> Image(
            painter = painterResource(artwork.resourceId),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    }
}

private fun SoundIconKey.imageVector(): ImageVector = when (this) {
    SoundIconKey.DOG -> Icons.Rounded.Pets
    SoundIconKey.CAT -> Icons.Rounded.Pets
    SoundIconKey.WHISTLE -> Icons.Rounded.GraphicEq
    SoundIconKey.TOY -> Icons.Rounded.SmartToy
    SoundIconKey.MUSIC -> Icons.Rounded.MusicNote
    SoundIconKey.BIRD -> Icons.Rounded.FlutterDash
    SoundIconKey.BELL -> Icons.Rounded.Notifications
    SoundIconKey.FOOTSTEPS -> Icons.Rounded.DirectionsWalk
    SoundIconKey.WIND -> Icons.Rounded.Air
    SoundIconKey.MOON -> Icons.Rounded.NightsStay
    SoundIconKey.VOICE -> Icons.Rounded.RecordVoiceOver
    SoundIconKey.KEY -> Icons.Rounded.Key
    SoundIconKey.DOOR -> Icons.Rounded.DoorFront
    SoundIconKey.TREAT -> Icons.Rounded.Cookie
    SoundIconKey.BALL -> Icons.Rounded.SportsTennis
    SoundIconKey.CLICKER -> Icons.Rounded.TouchApp
    SoundIconKey.FOOD -> Icons.Rounded.SetMeal
    SoundIconKey.TREE -> Icons.Rounded.Park
    SoundIconKey.RODENT -> Icons.Rounded.PestControlRodent
}