package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameUiState
import com.example.game.graphics.PixelTextureAtlas
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HeartRed
import com.example.ui.theme.HungerGold
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateNight
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun GameHud(
    state: GameUiState,
    onJoystickMove: (Float, Float) -> Unit,
    onMineChanged: (Boolean) -> Unit,
    onPrimaryAction: () -> Unit,
    onJump: () -> Unit,
    onToggleCrouch: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleSound: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        val isCompactPortrait = maxWidth < 560.dp

        // --- TOP LEFT: HP, Hunger, Day & Coords ---
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .background(SlateNight.copy(alpha = 0.62f), RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatBadge(
                    icon = Icons.Filled.Favorite,
                    tint = HeartRed,
                    value = "${state.hp}/${state.maxHp}",
                    fraction = state.hp.toFloat() / state.maxHp.toFloat(),
                )
                StatBadge(
                    icon = Icons.Filled.Restaurant,
                    tint = HungerGold,
                    value = "${state.hunger}/${state.maxHunger}",
                    fraction = state.hunger.toFloat() / state.maxHunger.toFloat(),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (state.isDaytime) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                    contentDescription = if (state.isDaytime) "Ban ngày" else "Ban đêm",
                    tint = if (state.isDaytime) AmberAccent else Color(0xFFB6CCFF),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "Ngày ${state.dayNumber} • ${state.posX}, ${state.posY}, ${state.posZ}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = TextLight.copy(alpha = 0.9f),
                )
            }
        }

        // --- TOP RIGHT: Sound & Settings ---
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .background(SlateNight.copy(alpha = 0.62f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            ) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("hud_sound_button"),
                ) {
                    Icon(
                        imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Âm thanh",
                        tint = TextLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .background(SlateNight.copy(alpha = 0.62f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("hud_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Cài đặt",
                        tint = TextLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // --- TOAST BANNER (near top-center) ---
        AnimatedVisibility(
            visible = !state.toastMessage.isNullOrEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isCompactPortrait) 58.dp else 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .background(SlateSurface.copy(alpha = 0.88f), RoundedCornerShape(99.dp))
                    .border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = state.toastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextLight,
                )
            }
        }

        // --- CENTER CROSSHAIR & MINING PROGRESS ---
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CrosshairWithProgress(
                progress = state.miningProgress,
                isActive = state.targetBlockName != null,
            )
            if (state.targetBlockName != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .background(SlateNight.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = state.targetBlockName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextLight.copy(alpha = 0.92f),
                    )
                }
            }
        }

        // --- BOTTOM CONTROLS (Responsive Portrait vs Landscape) ---
        if (isCompactPortrait) {
            // Controls sit comfortably above the Hotbar so nothing collides
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 76.dp, start = 2.dp),
            ) {
                VirtualJoystick(size = 114.dp, onMove = onJoystickMove)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 76.dp, end = 2.dp),
            ) {
                ActionThumbCluster(
                    isCrouching = state.isCrouching,
                    isMining = state.isMining,
                    targetIsChest = state.targetIsChest,
                    holdingFood = state.holdingFood,
                    onMineChanged = onMineChanged,
                    onPrimaryAction = onPrimaryAction,
                    onJump = onJump,
                    onToggleCrouch = onToggleCrouch,
                )
            }
            HotbarRow(
                state = state,
                onSelectSlot = onSelectSlot,
                onOpenInventory = onOpenInventory,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            // Landscape: Joystick left, Hotbar bottom-center, Action cluster right
            VirtualJoystick(
                size = 118.dp,
                onMove = onJoystickMove,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp),
            )
            HotbarRow(
                state = state,
                onSelectSlot = onSelectSlot,
                onOpenInventory = onOpenInventory,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
            )
            ActionThumbCluster(
                isCrouching = state.isCrouching,
                isMining = state.isMining,
                targetIsChest = state.targetIsChest,
                holdingFood = state.holdingFood,
                onMineChanged = onMineChanged,
                onPrimaryAction = onPrimaryAction,
                onJump = onJump,
                onToggleCrouch = onToggleCrouch,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun StatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    fraction: Float,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Column {
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .width((54f * fraction.coerceIn(0f, 1f)).dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tint),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun CrosshairWithProgress(progress: Float, isActive: Boolean) {
    val crossColor = if (isActive) Color.White else Color.White.copy(alpha = 0.65f)
    Canvas(modifier = Modifier.size(34.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arm = 7.dp.toPx()
        val stroke = 2.dp.toPx()
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke + 1.5f)
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = stroke + 1.5f)
        drawLine(crossColor, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke)
        drawLine(crossColor, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = stroke)

        if (progress > 0.02f) {
            val pad = 2.dp.toPx()
            drawArc(
                color = EmeraldPrimary,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(size.width - pad * 2, size.height - pad * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun HotbarRow(
    state: GameUiState,
    onSelectSlot: (Int) -> Unit,
    onOpenInventory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .widthIn(max = 520.dp)
            .background(SlateNight.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            .border(1.5.dp, SlateBorder.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (i in 0..8) {
                val stack = state.inventory.getOrNull(i)
                val selected = state.selectedSlot == i
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) EmeraldPrimary.copy(alpha = 0.24f) else SlateSurface.copy(alpha = 0.72f)
                        )
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) AmberAccent else SlateBorder.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { onSelectSlot(i) }
                        .testTag("hotbar_slot_$i"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (stack != null) {
                        val icon = remember(stack.item) { PixelTextureAtlas.getItemIcon(stack.item) }
                        Image(
                            bitmap = icon,
                            contentDescription = stack.item.displayName,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(30.dp),
                        )
                        if (stack.count > 1) {
                            Text(
                                text = "${stack.count}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 3.dp, bottom = 1.dp),
                            )
                        }
                    }
                }
            }
        }

        // Open Inventory / Crafting Button
        Column(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EmeraldPrimary.copy(alpha = 0.28f))
                .border(1.5.dp, EmeraldPrimary, RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenInventory)
                .testTag("open_inventory_button"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = "Chế tạo và Túi đồ",
                tint = TextLight,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Túi",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextLight,
            )
        }
    }
}
