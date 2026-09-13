package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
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
import androidx.compose.ui.unit.dp

@Composable
internal fun SoundArtworkView(
    artwork: SoundArtwork,
    modifier: Modifier = Modifier.size(24.dp),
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
}