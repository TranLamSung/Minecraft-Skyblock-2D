package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HeartRed
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SlateNight
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextLight
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Smooth 8-direction virtual thumbstick returning normalized (x, y) where +y is forward.
 */
@Composable
fun VirtualJoystick(
    size: Dp = 122.dp,
    onMove: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { (size / 2 - 22.dp).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SlateNight.copy(alpha = 0.42f))
            .border(2.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .semantics { contentDescription = "Cần điều khiển di chuyển" }
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    fun updateFrom(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val clamped = if (dist > maxRadiusPx) {
                            Offset(dx / dist * maxRadiusPx, dy / dist * maxRadiusPx)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                    }
                    updateFrom(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            change.consume()
                            updateFrom(change.position)
                        } else {
                            break
                        }
                    } while (true)
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Subtle directional dots
        Box(modifier = Modifier.align(Alignment.TopCenter).offset(y = 10.dp).size(4.dp).background(Color.White.copy(0.35f), CircleShape))
        Box(modifier = Modifier.align(Alignment.BottomCenter).offset(y = (-10).dp).size(4.dp).background(Color.White.copy(0.35f), CircleShape))
        Box(modifier = Modifier.align(Alignment.CenterStart).offset(x = 10.dp).size(4.dp).background(Color.White.copy(0.35f), CircleShape))
        Box(modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-10).dp).size(4.dp).background(Color.White.copy(0.35f), CircleShape))

        // Draggable knob
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(48.dp)
                .background(SlateSurface.copy(alpha = 0.85f), CircleShape)
                .border(2.dp, EmeraldPrimary.copy(alpha = 0.9f), CircleShape),
        )
    }
}

/**
 * Right-side thumb button cluster: Mine (hold), Primary Action (Place/Open/Eat), Jump, and Sneak toggle.
 */
@Composable
fun ActionThumbCluster(
    isCrouching: Boolean,
    isMining: Boolean,
    targetIsChest: Boolean,
    holdingFood: Boolean,
    onMineChanged: (Boolean) -> Unit,
    onPrimaryAction: () -> Unit,
    onJump: () -> Unit,
    onToggleCrouch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionLabel = when {
        targetIsChest -> "Mở"
        holdingFood -> "Ăn"
        else -> "Đặt"
    }
    val actionIcon = when {
        targetIsChest -> Icons.Filled.Inventory2
        holdingFood -> Icons.Filled.Restaurant
        else -> Icons.Filled.AddBox
    }
    val actionTint = when {
        targetIsChest -> AmberAccent
        holdingFood -> EmeraldPrimary
        else -> SkyBlue
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Upper row: Sneak + Jump
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThumbActionButton(
                label = if (isCrouching) "Đang cúi" else "Cúi",
                icon = Icons.Filled.AccessibilityNew,
                accentColor = if (isCrouching) AmberAccent else Color.White.copy(alpha = 0.75f),
                containerColor = if (isCrouching) AmberAccent.copy(alpha = 0.34f) else SlateNight.copy(alpha = 0.56f),
                size = 52.dp,
                testTag = "crouch_button",
                onClick = onToggleCrouch,
            )
            ThumbActionButton(
                label = "Nhảy",
                icon = Icons.Filled.ArrowUpward,
                accentColor = TextLight,
                containerColor = EmeraldPrimary.copy(alpha = 0.36f),
                size = 58.dp,
                testTag = "jump_button",
                onClick = onJump,
            )
        }

        // Lower row: Mine (Hold) + Place/Use/Open/Eat
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HoldMineButton(
                isMining = isMining,
                size = 62.dp,
                onMineChanged = onMineChanged,
            )
            ThumbActionButton(
                label = actionLabel,
                icon = actionIcon,
                accentColor = actionTint,
                containerColor = actionTint.copy(alpha = 0.28f),
                size = 62.dp,
                testTag = "primary_action_button",
                onClick = onPrimaryAction,
            )
        }
    }
}

@Composable
private fun HoldMineButton(
    isMining: Boolean,
    size: Dp,
    onMineChanged: (Boolean) -> Unit,
) {
    val bg = if (isMining) HeartRed.copy(alpha = 0.55f) else SlateNight.copy(alpha = 0.62f)
    val border = if (isMining) HeartRed else Color.White.copy(alpha = 0.42f)

    Column(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, border, CircleShape)
            .semantics { contentDescription = "Giữ để đào block" }
            .testTag("mine_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onMineChanged(true)
                    waitForUpOrCancellation()
                    onMineChanged(false)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Construction,
            contentDescription = null,
            tint = if (isMining) Color.White else HeartRed,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = "Đào",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextLight,
        )
    }
}

@Composable
private fun ThumbActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    size: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(2.dp, accentColor.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextLight,
            maxLines = 1,
        )
    }
}
