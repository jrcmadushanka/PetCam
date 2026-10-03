package com.civdevops.petcam.feature.camera

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButtonTone
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal const val SOUND_SPINE_TAG = "camera_sound_spine"
internal const val SOUND_STRIP_TAG = "camera_sound_strip"
internal const val SOUND_SELECTION_LINE_TAG = "camera_sound_selection_line"
internal const val CATEGORY_HANDLE_TAG = "camera_category_handle"
internal const val CATEGORY_BUTTON_TAG = "camera_category_button"

@Composable
internal fun FixedSoundStrip(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cameraControlColors()
    Surface(
        modifier = modifier
            .testTag(SOUND_STRIP_TAG)
            .height(48.dp),
        shape = CircleShape,
        color = colors.container,
        contentColor = colors.content
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            state.selectedSound?.let {
                SoundArtworkView(
                    artwork = CameraSoundArtwork.resolver.resolve(it),
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(24.dp)
                )
            }
            Text(
                text = state.selectedSound?.name
                    ?: stringResource(R.string.camera_attention_unavailable),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge
            )
            CameraIconButton(
                imageVector = playbackIcon(state.playbackState),
                contentDescription = attentionPlaybackLabel(state.playbackState),
                onClick = { onAction(CameraAction.ToggleAttentionSoundPlayback) },
                enabled = enabled && state.canPlay &&
                        state.playbackState !is com.civdevops.petcam.domain.audio.AttentionSoundPlaybackState.Loading
            )
        }
    }
}

/** Only the wheel scrolls. The last item centre is the fixed selection axis. */
@Composable
internal fun CameraSoundSpine(
    state: AttentionSoundUiState,
    selectionEnabled: Boolean,
    onAction: (CameraAction) -> Unit,
    onScrollingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    wheelGap: androidx.compose.ui.unit.Dp = 0.dp,
    hapticsEnabled: Boolean = true
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var categoriesOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(selectionEnabled) { if (!selectionEnabled) categoriesOpen = false }
    BackHandler(categoriesOpen) { categoriesOpen = false }
    Column(modifier = modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier
            .weight(1f)
            .fillMaxWidth()) {
            SpineAnimatedVisibility(expanded && state.sounds.isNotEmpty()) {
                // Reset only when the actual catalogue/category changes, never on playback ticks.
                key(state.selectedCategory, state.sounds.map { it.id }) {
                    SoundWheel(
                        state,
                        selectionEnabled,
                        onAction,
                        onScrollingChanged,
                        hapticsEnabled
                    )
                }
            }
            if (categoriesOpen) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = cameraControlColors().container,
                    contentColor = cameraControlColors().content
                ) {
                    LazyColumn(verticalArrangement = Arrangement.Bottom) {
                        items(state.categories, key = { it.rawValue }) { category ->
                            CameraIconButton(
                                imageVector = attentionCategoryIcon(category),
                                contentDescription = attentionCategoryLabel(category),
                                onClick = {
                                    onAction(CameraAction.SelectAttentionCategory(category))
                                    categoriesOpen = false
                                },
                                isSelected = category == state.selectedCategory,
                                enabled = selectionEnabled,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(wheelGap))
        // Attached handle, not a detached satellite control. Both targets remain 48dp.
        CameraIconButton(
            imageVector = if (expanded) Icons.Rounded.KeyboardDoubleArrowDown
            else Icons.Rounded.KeyboardDoubleArrowUp,
            contentDescription = stringResource(
                if (expanded) R.string.camera_spine_collapse else R.string.camera_spine_expand
            ),
            onClick = {
                expanded = !expanded
                categoriesOpen = false
                onAction(CameraAction.AttentionSoundScrollStarted)
                onScrollingChanged(false)
            },
            modifier = Modifier.testTag(CATEGORY_HANDLE_TAG)
        )
        CameraIconButton(
            imageVector = state.selectedCategory?.let { attentionCategoryIcon(it) }
                ?: Icons.Rounded.KeyboardDoubleArrowUp,
            contentDescription = stringResource(R.string.camera_categories),
            stateDescription = state.selectedCategory?.let { attentionCategoryLabel(it) },
            onClick = {
                categoriesOpen = !categoriesOpen
                onAction(CameraAction.AttentionSoundScrollStarted)
            },
            enabled = selectionEnabled && state.categories.isNotEmpty(),
            size = 64.dp,
            iconSize = 28.dp,
            tone = CameraIconButtonTone.Accent,
            modifier = Modifier.testTag(CATEGORY_BUTTON_TAG)
        )
    }
}

@Composable
private fun SpineAnimatedVisibility(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = Modifier.fillMaxSize()) {
        content()
    }
}

@Composable
private fun SoundWheel(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit,
    onScrollingChanged: (Boolean) -> Unit,
    hapticsEnabled: Boolean
) {
    val initial = state.sounds.indexOfFirst { it.id == state.selectedSoundId }.coerceAtLeast(0)
    val count = state.sounds.size
    val listState = rememberLazyListState(initialSoundWheelIndex(initial, count))
    val scope = rememberCoroutineScope()
    val currentAction by rememberUpdatedState(onAction)
    val currentScrolling by rememberUpdatedState(onScrollingChanged)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentState by rememberUpdatedState(state)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val haptics = LocalHapticFeedback.current
    val halfItemPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    var interacted by remember { mutableStateOf(false) }
    var anchor by remember { mutableIntStateOf(initialSoundWheelIndex(initial, count)) }
    DisposableEffect(Unit) { onDispose { currentScrolling(false) } }
    LaunchedEffect(listState, halfItemPx) {
        snapshotFlow {
            val info = listState.layoutInfo
            val axis = info.viewportEndOffset - info.afterContentPadding - halfItemPx
            val nearest = info.visibleItemsInfo.minByOrNull {
                kotlin.math.abs(it.offset + it.size / 2 - axis)
            }?.index
            listState.isScrollInProgress to nearest
        }.distinctUntilChanged().collect { (scrolling, nearest) ->
            currentScrolling(scrolling)
            if (nearest != null) anchor = nearest
            if (scrolling && currentEnabled && !interacted) {
                interacted = true
                currentAction(CameraAction.AttentionSoundScrollStarted)
            }
            if (!scrolling && interacted && nearest != null) {
                interacted = false
                if (currentEnabled) {
                    val sound = state.sounds[soundWheelIndex(nearest, count)]
                    if (sound.id != currentState.selectedSoundId && currentHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                    currentAction(CameraAction.AttentionSoundSelectionSettled(sound.id))
                }
            }
        }
    }
    BoxWithConstraints(Modifier
        .fillMaxSize()
        .testTag(SOUND_SPINE_TAG)) {
        val colors = cameraControlColors()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(colors.container, MaterialTheme.shapes.extraLarge),
            contentPadding = PaddingValues(top = (maxHeight - 48.dp).coerceAtLeast(0.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            userScrollEnabled = enabled && count > 1,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.End)
        ) {
            items(soundWheelCount(count), key = { it }) { index ->
                val sound = state.sounds[soundWheelIndex(index, count)]
                val selected = index == anchor
                IconButton(
                    onClick = {
                        if (index == anchor) return@IconButton
                        interacted = true
                        currentAction(CameraAction.AttentionSoundScrollStarted)
                        scope.launch { listState.animateScrollToItem(index) }
                    },
                    enabled = enabled,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { this.selected = selected },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (selected) colors.selectedContainer else androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = if (selected) colors.selectedContent else colors.content
                    )
                ) {
                    SoundArtworkView(
                        artwork = CameraSoundArtwork.resolver.resolve(sound),
                        contentDescription = sound.name
                    )
                }
            }
        }
        // Labels are an overlay, visible only during scrolling; they never move the strip.
        if (listState.isScrollInProgress) {
            val info = listState.layoutInfo
            val density = LocalDensity.current
            info.visibleItemsInfo.filter { it.index != anchor }.forEach { item ->
                val y = with(density) { (item.offset - info.viewportStartOffset).toDp() }
                Text(
                    text = state.sounds[soundWheelIndex(item.index, count)].name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.content,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-64).dp, y = y)
                        .requiredWidth(120.dp)
                        .height(48.dp)
                        .background(colors.container, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                )
            }
        }
    }
}
