package com.example.skyblock2d

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.ui.VirtualJoystick

/**
 * Minimal 2D Skyblock screen strictly containing:
 * - Floating 3x3 grass island with 1 Oak Tree in the center (Đất, Đất cỏ, Cây sồi only)
 * - Compact top HUD test strip to verify every Bedrock HUD state live
 * - Virtual Joystick (movement) + 2 circular action buttons (Đập & Đặt đồ)
 * - Bottom-anchored Minecraft Bedrock (Mobile) portrait HUD (no empty slot icons)
 */
@Composable
fun Skyblock2DScreen(engine: Skyblock2DEngine) {
    val state by engine.state.collectAsStateWithLifecycle()
    var showBagModal by remember { mutableStateOf(false) }

    // Live HUD test overrides for checking every Bedrock HUD state
    var testArmor by remember { mutableIntStateOf(0) }
    var testHpOffset by remember { mutableIntStateOf(0) }
    var testHungerOffset by remember { mutableIntStateOf(0) }
    var testExtraXp by remember { mutableFloatStateOf(0f) }
    var testExtraLevels by remember { mutableIntStateOf(0) }
    var testPoison by remember { mutableStateOf(false) }
    var testAbsorption by remember { mutableIntStateOf(0) }
    var testPreviewPreset by remember { mutableIntStateOf(0) } // 0=real, 1=green, 2=yellow, 3=red
    var testNotice by remember { mutableStateOf<String?>(null) }
    var testNoticeKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    engine.stepFrame(dt)
                }
                lastNanos = now
            }
        }
    }

    val effectiveHp = (state.hp + testHpOffset).coerceIn(0, state.maxHp)
    val effectiveHunger = (state.hunger + testHungerOffset).coerceIn(0, state.maxHunger)
    val baseXpRatio = (state.xp.toFloat() / state.xpToNext.coerceAtLeast(1).toFloat())
    val combinedXp = baseXpRatio + testExtraXp
    val effectiveLevel = (state.level + testExtraLevels + combinedXp.toInt()).coerceAtLeast(0)
    val effectiveXp = combinedXp - combinedXp.toInt()

    val hudSlots = remember(state.hotbarSlots, state.inventory, testPreviewPreset) {
        state.hotbarSlots.mapIndexed { idx, item ->
            val count = state.inventory[item] ?: 0
            when {
                testPreviewPreset > 0 && idx == 0 -> BedrockHotbarSlot(
                    item = ItemType.DIRT,
                    count = 16,
                    durabilityRatio = null,
                )
                testPreviewPreset > 0 && idx == 1 -> BedrockHotbarSlot(
                    item = ItemType.GRASS_BLOCK,
                    count = 32,
                    durabilityRatio = null,
                )
                testPreviewPreset > 0 && idx == 2 -> BedrockHotbarSlot(
                    item = ItemType.OAK_TREE,
                    count = 1,
                    durabilityRatio = when (testPreviewPreset) {
                        1 -> 0.85f
                        2 -> 0.38f
                        else -> 0.14f
                    },
                )
                else -> BedrockHotbarSlot(
                    item = item,
                    count = count,
                    durabilityRatio = null,
                )
            }
        }
    }

    val bedrockHudState = BedrockHudState(
        hp = effectiveHp,
        maxHp = state.maxHp,
        armor = testArmor,
        hunger = effectiveHunger,
        maxHunger = state.maxHunger,
        xp = effectiveXp.coerceIn(0f, 1f),
        level = effectiveLevel,
        hotbar = hudSlots,
        selectedSlot = state.selectedHotbarIndex,
        isPoisoned = testPoison,
        absorptionHp = testAbsorption,
        pickupNotice = testNotice,
        pickupNoticeKey = testNoticeKey,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1E24)),
    ) {
        SkyblockCanvas(
            state = state,
            onTapTile = { gx, gy -> engine.tapGridTile(gx, gy) },
            modifier = Modifier.fillMaxSize(),
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // 1. TOP EMPTY AREA: Compact HUD Test Strip
            HudTestStrip(
                armor = testArmor,
                isPoisoned = testPoison,
                hasAbsorption = testAbsorption > 0,
                previewPreset = testPreviewPreset,
                onDamage = {
                    val nextHp = (effectiveHp - 3).coerceAtLeast(0)
                    testHpOffset = nextHp - state.hp
                },
                onHeal = {
                    val nextHp = (effectiveHp + 4).coerceAtMost(state.maxHp)
                    testHpOffset = nextHp - state.hp
                },
                onCycleArmor = {
                    testArmor = when (testArmor) {
                        0 -> 9
                        9 -> 20
                        else -> 0
                    }
                },
                onHungerDown = {
                    val next = (effectiveHunger - 3).coerceAtLeast(0)
                    testHungerOffset = next - state.hunger
                },
                onHungerUp = {
                    val next = (effectiveHunger + 4).coerceAtMost(state.maxHunger)
                    testHungerOffset = next - state.hunger
                },
                onAddXp = {
                    testExtraXp += 0.35f
                    if (testExtraXp >= 1f) {
                        testExtraLevels += testExtraXp.toInt()
                        testExtraXp -= testExtraXp.toInt()
                    }
                },
                onTogglePoison = { testPoison = !testPoison },
                onToggleAbsorption = { testAbsorption = if (testAbsorption > 0) 0 else 4 },
                onCyclePreview = {
                    testPreviewPreset = (testPreviewPreset + 1) % 4
                    testNotice = when (testPreviewPreset) {
                        1 -> "Cây sồi (85%) • Đất cỏ x32"
                        2 -> "Cây sồi (38%) • Đất cỏ x32"
                        3 -> "Cây sồi (14%) • Đất cỏ x32"
                        else -> "Túi thật (Đất / Đất cỏ / Cây sồi)"
                    }
                    testNoticeKey++
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp, start = 8.dp, end = 8.dp),
            )

            // 2. BOTTOM-LEFT: 2 Circular Action Buttons (Đập & Đặt đồ)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 112.dp, start = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconActionButton(
                    icon = Icons.Filled.Construction,
                    contentDescription = "Đập",
                    bg = Color(0xE64D8F2F),
                    borderColor = Color(0xFF8CFF52),
                    iconTint = Color.White,
                    diameter = 56.dp,
                    iconSize = 26.dp,
                    testTag = "btn_mine_attack",
                    onClick = { engine.performMineOrAttack() },
                )
                CircleIconActionButton(
                    icon = Icons.Filled.AddBox,
                    contentDescription = "Đặt đồ",
                    bg = Color(0xE6C25B08),
                    borderColor = Color(0xFFFFA552),
                    iconTint = Color.White,
                    diameter = 56.dp,
                    iconSize = 26.dp,
                    testTag = "btn_place_use",
                    onClick = { engine.performPlaceOrUse() },
                )
            }

            // 3. BOTTOM-RIGHT: Virtual Joystick (di chuyển)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 104.dp, end = 12.dp),
            ) {
                VirtualJoystick(
                    size = 116.dp,
                    onMove = { x, y -> engine.setJoystick(x, y) },
                )
            }

            // 4. BOTTOM-CENTER: Minecraft Bedrock (Mobile) Portrait HUD
            MinecraftBedrockHud(
                state = bedrockHudState,
                onSelectSlot = { idx ->
                    testNotice = null
                    engine.selectHotbarSlot(idx)
                },
                onOpenMenu = { showBagModal = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
            )
        }

        if (showBagModal) {
            MinimalBagModal(
                state = state,
                onSelectItem = { engine.equipItem(it) },
                onSave = { engine.saveGame(silent = false) },
                onRespawn = { engine.respawnMainIsland() },
                onResetWorld = { engine.resetWorld(silent = false) },
                onDismiss = { showBagModal = false },
            )
        }
    }
}

@Composable
private fun HudTestStrip(
    armor: Int,
    isPoisoned: Boolean,
    hasAbsorption: Boolean,
    previewPreset: Int,
    onDamage: () -> Unit,
    onHeal: () -> Unit,
    onCycleArmor: () -> Unit,
    onHungerDown: () -> Unit,
    onHungerUp: () -> Unit,
    onAddXp: () -> Unit,
    onTogglePoison: () -> Unit,
    onToggleAbsorption: () -> Unit,
    onCyclePreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xB8111822), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF3E4E63), RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TestBtn("-HP", Color(0xFFB91C1C), "test_dmg_btn", onDamage)
        TestBtn("+HP", Color(0xFF15803D), "test_heal_btn", onHeal)
        TestBtn(
            if (armor == 0) "Giáp" else "Giáp:$armor",
            Color(0xFF475569),
            "test_armor_btn",
            onCycleArmor,
        )
        TestBtn("-Đói", Color(0xFF9A3412), "test_hunger_down_btn", onHungerDown)
        TestBtn("+Đói", Color(0xFFC2410C), "test_hunger_up_btn", onHungerUp)
        TestBtn("+XP", Color(0xFF4D7C0F), "test_xp_btn", onAddXp)
        TestBtn(
            if (isPoisoned) "Độc✓" else "Độc",
            if (isPoisoned) Color(0xFF3F6212) else Color(0xFF334155),
            "test_poison_btn",
            onTogglePoison,
        )
        TestBtn(
            if (hasAbsorption) "Vàng✓" else "Vàng",
            if (hasAbsorption) Color(0xFFA16207) else Color(0xFF334155),
            "test_abs_btn",
            onToggleAbsorption,
        )
        TestBtn(
            when (previewPreset) {
                0 -> "Đồ/Bền"
                1 -> "Bền:Xanh"
                2 -> "Bền:Vàng"
                else -> "Bền:Đỏ"
            },
            Color(0xFF0369A1),
            "test_tool_btn",
            onCyclePreview,
        )
    }
}

@Composable
private fun TestBtn(
    label: String,
    bgColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .background(bgColor, RoundedCornerShape(5.dp))
                .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(5.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CircleIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    bg: Color,
    borderColor: Color,
    iconTint: Color,
    diameter: Dp,
    iconSize: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(diameter.coerceAtLeast(48.dp))
            .background(bg, CircleShape)
            .border(2.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}
