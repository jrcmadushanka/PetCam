package com.civdevops.petcam.feature.camera

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButtonTone
import com.civdevops.petcam.core.designsystem.component.camera.CameraControlTokens
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.domain.audio.AttentionSoundPlaybackState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Portrait vertical sound wheel. */
internal const val SOUND_SPINE_TAG = "camera_sound_spine"

/** Landscape horizontal sound list. */
internal const val SOUND_TRAY_TAG = "camera_sound_tray"
internal const val SOUND_STRIP_TAG = "camera_sound_strip"
internal const val CATEGORY_HANDLE_TAG = "camera_category_handle"
internal const val CATEGORY_BUTTON_TAG = "camera_category_button"

/** Width of the portrait spine column (wheel, collapse handle and category button). */
internal val SoundSpineWidth = 64.dp

/** Selected sound name + play/pause. Never scrolls with the sound list. */
@Composable
internal fun FixedSoundStrip(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cameraControlColors()
    Surface(
        modifier = modifier.testTag(SOUND_STRIP_TAG).height(48.dp),
        shape = CircleShape,
        color = colors.container,
        contentColor = colors.content
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            state.selectedSound?.let {
                SoundArtworkView(
                    artwork = CameraSoundArtwork.resolver.resolve(it),
                    modifier = Modifier.padding(start = 12.dp).size(24.dp)
                )
            }
            Text(
                text = state.selectedSound?.name ?: stringResource(R.string.camera_attention_unavailable),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge
            )
            CameraIconButton(
                imageVector = playbackIcon(state.playbackState),
                contentDescription = attentionPlaybackLabel(state.playbackState, state.selectedSound?.name),
                onClick = { onAction(CameraAction.ToggleAttentionSoundPlayback) },
                enabled = enabled && state.canPlay && state.playbackState !is AttentionSoundPlaybackState.Loading
            )
        }
    }
}

/**
 * Portrait sound spine: a vertical wheel whose bottom item is the fixed selection axis,
 * with the collapse handle and the category selector stacked beneath it as siblings.
 * The category selector is never rendered inside the wheel.
 */
@Composable
internal fun CameraSoundSpine(
    state: AttentionSoundUiState,
    selectionEnabled: Boolean,
    onAction: (CameraAction) -> Unit,
    modifier: Modifier = Modifier,
    wheelGap: Dp = 0.dp,
    hapticsEnabled: Boolean = true
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    Column(modifier = modifier.width(SoundSpineWidth), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SoundListVisibility(expanded && state.sounds.isNotEmpty()) {
                // Reset only when the actual catalogue/category changes, never on playback ticks.
                key(state.selectedCategory, state.sounds.map { it.id }) {
                    SoundWheel(state, selectionEnabled, onAction, hapticsEnabled)
                }
            }
        }
        Spacer(Modifier.height(wheelGap))
        SoundListToggle(
            expanded = expanded,
            collapseIcon = Icons.Rounded.KeyboardDoubleArrowDown,
            expandIcon = Icons.Rounded.KeyboardDoubleArrowUp,
            onToggle = {
                expanded = !expanded
                onAction(CameraAction.AttentionSoundScrollStarted)
            }
        )
        SoundCategorySelector(state, selectionEnabled, onAction)
    }
}

/**
 * Landscape sound tray: a horizontal list with the collapse handle and the category selector
 * beside it as siblings. When [listLeading] is true the list comes first and its selection axis
 * is its start edge (next to the fixed sound strip); otherwise the whole tray is mirrored.
 */
@Composable
internal fun CameraSoundTray(
    state: AttentionSoundUiState,
    selectionEnabled: Boolean,
    onAction: (CameraAction) -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    listLeading: Boolean = true
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    Row(
        modifier = modifier.height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val list: @Composable RowScope.() -> Unit = {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                SoundListVisibility(expanded && state.sounds.isNotEmpty()) {
                    key(state.selectedCategory, state.sounds.map { it.id }) {
                        SoundRow(state, selectionEnabled, onAction, hapticsEnabled, axisAtStart = listLeading)
                    }
                }
            }
        }
        val toggle: @Composable () -> Unit = {
            SoundListToggle(
                expanded = expanded,
                collapseIcon = if (listLeading) Icons.Rounded.KeyboardDoubleArrowLeft else Icons.Rounded.KeyboardDoubleArrowRight,
                expandIcon = if (listLeading) Icons.Rounded.KeyboardDoubleArrowRight else Icons.Rounded.KeyboardDoubleArrowLeft,
                onToggle = {
                    expanded = !expanded
                    onAction(CameraAction.AttentionSoundScrollStarted)
                }
            )
        }
        val category: @Composable () -> Unit = { SoundCategorySelector(state, selectionEnabled, onAction) }
        if (listLeading) {
            list(); toggle(); category()
        } else {
            category(); toggle(); list()
        }
    }
}

@Composable
private fun SoundListToggle(
    expanded: Boolean,
    collapseIcon: ImageVector,
    expandIcon: ImageVector,
    onToggle: () -> Unit
) {
    CameraIconButton(
        imageVector = if (expanded) collapseIcon else expandIcon,
        contentDescription = stringResource(
            if (expanded) R.string.camera_spine_collapse else R.string.camera_spine_expand
        ),
        onClick = onToggle,
        modifier = Modifier.testTag(CATEGORY_HANDLE_TAG)
    )
}

/** Independent category control. Opens a menu anchored to itself, never inside the sound list. */
@Composable
private fun SoundCategorySelector(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(enabled) { if (!enabled) open = false }
    BackHandler(open) { open = false }
    Box {
        CameraIconButton(
            imageVector = state.selectedCategory?.let { attentionCategoryIcon(it) }
                ?: Icons.Rounded.KeyboardDoubleArrowUp,
            contentDescription = stringResource(R.string.camera_categories),
            stateDescription = state.selectedCategory?.let { attentionCategoryLabel(it) },
            onClick = {
                open = !open
                onAction(CameraAction.AttentionSoundScrollStarted)
            },
            enabled = enabled && state.categories.isNotEmpty(),
            size = 64.dp,
            iconSize = 28.dp,
            tone = CameraIconButtonTone.Accent,
            modifier = Modifier.testTag(CATEGORY_BUTTON_TAG)
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.categories.forEach { category ->
                val selected = category == state.selectedCategory
                DropdownMenuItem(
                    text = { Text(attentionCategoryLabel(category)) },
                    onClick = {
                        onAction(CameraAction.SelectAttentionCategory(category))
                        open = false
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                    leadingIcon = { Icon(attentionCategoryIcon(category), contentDescription = null) },
                    enabled = enabled,
                    trailingIcon = if (selected) {
                        { Text("•", style = MaterialTheme.typography.titleLarge) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun SoundListVisibility(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = Modifier.fillMaxSize()) { content() }
}

/** Portrait wheel. The last visible item's centre is the fixed selection axis. */
@Composable
private fun SoundWheel(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit,
    hapticsEnabled: Boolean
) {
    val initial = state.sounds.indexOfFirst { it.id == state.selectedSoundId }.coerceAtLeast(0)
    val count = state.sounds.size
    val listState = rememberLazyListState(initialSoundWheelIndex(initial, count))
    val scope = rememberCoroutineScope()
    val currentAction by rememberUpdatedState(onAction)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentState by rememberUpdatedState(state)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val haptics = LocalHapticFeedback.current
    val halfItemPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    var interacted by remember { mutableStateOf(false) }
    var anchor by remember { mutableIntStateOf(initialSoundWheelIndex(initial, count)) }
    LaunchedEffect(listState, halfItemPx) {
        snapshotFlow {
            val info = listState.layoutInfo
            val axis = info.viewportEndOffset - info.afterContentPadding - halfItemPx
            val nearest = info.visibleItemsInfo.minByOrNull {
                kotlin.math.abs(it.offset + it.size / 2 - axis)
            }?.index
            listState.isScrollInProgress to nearest
        }.distinctUntilChanged().collect { (scrolling, nearest) ->
            if (nearest != null) anchor = nearest
            if (scrolling && currentEnabled && !interacted) {
                interacted = true
                currentAction(CameraAction.AttentionSoundScrollStarted)
            }
            if (!scrolling && interacted && nearest != null) {
                interacted = false
                if (currentEnabled) {
                    val sound = currentState.sounds[soundWheelIndex(nearest, count)]
                    if (sound.id != currentState.selectedSoundId && currentHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                    currentAction(CameraAction.AttentionSoundSelectionSettled(sound.id))
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val colors = cameraControlColors()
        // Whole items only: a clipped sound would be a sub-48 dp touch target and a cut-off icon.
        val wheelHeight = SoundItemSize * (maxHeight / SoundItemSize).toInt().coerceAtLeast(1)
        val topGap = maxHeight - wheelHeight
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(wheelHeight)
                .testTag(SOUND_SPINE_TAG)
                .background(colors.container, MaterialTheme.shapes.extraLarge),
            contentPadding = PaddingValues(top = wheelHeight - SoundItemSize),
            horizontalAlignment = Alignment.CenterHorizontally,
            userScrollEnabled = enabled && count > 1,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.End)
        ) {
            items(soundWheelCount(count), key = { it }) { index ->
                SoundChoice(
                    sound = state.sounds[soundWheelIndex(index, count)],
                    selected = index == anchor,
                    enabled = enabled,
                    onClick = {
                        if (index == anchor) return@SoundChoice
                        interacted = true
                        currentAction(CameraAction.AttentionSoundScrollStarted)
                        scope.launch { listState.animateScrollToItem(index) }
                    }
                )
            }
        }
        // Names appear beside the wheel only while scrolling; they never move the fixed strip.
        // Layout is read inside derived state, not directly in composition.
        val scrollLabels by remember(listState) {
            derivedStateOf {
                if (!listState.isScrollInProgress) {
                    emptyList()
                } else {
                    val info = listState.layoutInfo
                    info.visibleItemsInfo
                        .filter { it.index != anchor }
                        .map { it.index to it.offset - info.viewportStartOffset }
                }
            }
        }
        val density = LocalDensity.current
        scrollLabels.forEach { (index, offsetPx) ->
            val y = topGap + with(density) { offsetPx.toDp() }
            Text(
                text = state.sounds[soundWheelIndex(index, count)].name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = colors.content,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = -SoundSpineWidth, y = y)
                    .requiredWidth(120.dp)
                    .height(48.dp)
                    .background(colors.container, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

/**
 * Landscape row. The selection axis is the list's start edge when [axisAtStart], otherwise its
 * end edge; the item snapped to that edge is selected once scrolling settles.
 */
@Composable
private fun SoundRow(
    state: AttentionSoundUiState,
    enabled: Boolean,
    onAction: (CameraAction) -> Unit,
    hapticsEnabled: Boolean,
    axisAtStart: Boolean
) {
    val initial = state.sounds.indexOfFirst { it.id == state.selectedSoundId }.coerceAtLeast(0)
    val count = state.sounds.size
    val listState = rememberLazyListState(initialSoundWheelIndex(initial, count))
    val scope = rememberCoroutineScope()
    val currentAction by rememberUpdatedState(onAction)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentState by rememberUpdatedState(state)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val haptics = LocalHapticFeedback.current
    var interacted by remember { mutableStateOf(false) }
    var anchor by remember { mutableIntStateOf(initialSoundWheelIndex(initial, count)) }

    LaunchedEffect(listState, axisAtStart) {
        snapshotFlow {
            val info = listState.layoutInfo
            val nearest = if (axisAtStart) {
                info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset) }?.index
            } else {
                val axis = info.viewportEndOffset - info.afterContentPadding
                info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size - axis) }?.index
            }
            listState.isScrollInProgress to nearest
        }.distinctUntilChanged().collect { (scrolling, nearest) ->
            if (nearest != null) anchor = nearest
            if (scrolling && currentEnabled && !interacted) {
                interacted = true
                currentAction(CameraAction.AttentionSoundScrollStarted)
            }
            if (!scrolling && interacted && nearest != null) {
                interacted = false
                if (currentEnabled) {
                    val sound = currentState.sounds[soundWheelIndex(nearest, count)]
                    if (sound.id != currentState.selectedSoundId && currentHapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    }
                    currentAction(CameraAction.AttentionSoundSelectionSettled(sound.id))
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Whole items only, so no caption or touch target is ever clipped at the list edge.
        val listWidth = SoundCaptionItemWidth * (maxWidth / SoundCaptionItemWidth).toInt().coerceAtLeast(1)
        // With the axis at the end, leading padding parks the selected item at the end edge
        // while earlier items stay visible before it (mirrors the portrait wheel).
        val leading = if (axisAtStart) 0.dp else listWidth - SoundCaptionItemWidth
        LazyRow(
            state = listState,
            modifier = Modifier
                .align(if (axisAtStart) Alignment.CenterStart else Alignment.CenterEnd)
                .width(listWidth)
                .fillMaxHeight()
                .testTag(SOUND_TRAY_TAG)
                .background(cameraControlColors().container, MaterialTheme.shapes.extraLarge),
            contentPadding = PaddingValues(start = leading),
            verticalAlignment = Alignment.CenterVertically,
            userScrollEnabled = enabled && count > 1,
            flingBehavior = rememberSnapFlingBehavior(
                listState,
                if (axisAtStart) SnapPosition.Start else SnapPosition.End
            )
        ) {
            items(soundWheelCount(count), key = { it }) { index ->
                CaptionedSoundChoice(
                    sound = state.sounds[soundWheelIndex(index, count)],
                    selected = index == anchor,
                    enabled = enabled,
                    onClick = {
                        if (index == anchor) return@CaptionedSoundChoice
                        interacted = true
                        currentAction(CameraAction.AttentionSoundScrollStarted)
                        scope.launch { listState.animateScrollToItem(index) }
                    }
                )
            }
        }
    }
}

private val SoundCaptionItemWidth = 56.dp

/** Pitch of one portrait wheel item (48 dp touch target, no spacing). */
private val SoundItemSize = 48.dp

/**
 * Landscape sound choice: artwork with a tiny single-line caption. The caption may truncate
 * visually; the full sound name is always exposed to accessibility services.
 */
@Composable
private fun CaptionedSoundChoice(
    sound: PetSound,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = cameraControlColors()
    val content = if (selected) colors.selectedContent else colors.content
    Column(
        modifier = Modifier
            .width(SoundCaptionItemWidth)
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.large)
            .background(if (selected) colors.selectedContainer else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            // Merged node reads the caption's full text (never the ellipsized glyphs) + selection.
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SoundArtworkView(
            artwork = CameraSoundArtwork.resolver.resolve(sound),
            modifier = Modifier.size(28.dp),
            tint = content
        )
        Text(
            text = sound.name,
            modifier = Modifier.padding(top = 2.dp),
            color = content,
            fontSize = CameraControlTokens.soundCaptionTextSize,
            lineHeight = CameraControlTokens.soundCaptionTextSize * 1.15f,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SoundChoice(
    sound: PetSound,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = cameraControlColors()
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics { this.selected = selected },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (selected) colors.selectedContainer else Color.Transparent,
            contentColor = if (selected) colors.selectedContent else colors.content
        )
    ) {
        SoundArtworkView(
            artwork = CameraSoundArtwork.resolver.resolve(sound),
            modifier = Modifier.size(24.dp),
            contentDescription = sound.name
        )
    }
}
