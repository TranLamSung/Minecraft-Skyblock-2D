package com.example.skyblock2d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Decoupled data model for the Minecraft Bedrock (Mobile) portrait HUD.
 * Can be driven directly by any game loop via:
 * `{ hp, maxHp, armor, hunger, xp, level, hotbar, selectedSlot }`
 */
data class BedrockHotbarSlot(
    val item: ItemType,
    val count: Int = 0,
    val durabilityRatio: Float? = null, // null = non-damageable, 0f..1f = shows green->yellow->red bar
)

data class BedrockHudState(
    val hp: Int = 20,
    val maxHp: Int = 20,
    val armor: Int = 0,
    val hunger: Int = 20,
    val maxHunger: Int = 20,
    val xp: Float = 0f, // 0f..1f progress inside current level
    val level: Int = 0,
    val hotbar: List<BedrockHotbarSlot> = emptyList(),
    val selectedSlot: Int = 0,
    val isPoisoned: Boolean = false,
    val absorptionHp: Int = 0,
    val pickupNotice: String? = null,
    val pickupNoticeKey: Int = 0,
)

private enum class IconFillState { EMPTY, HALF, FULL }

private fun iconStateForPair(value: Int, pairIndex: Int): IconFillState {
    val units = value - pairIndex * 2
    return when {
        units >= 2 -> IconFillState.FULL
        units == 1 -> IconFillState.HALF
        else -> IconFillState.EMPTY
    }
}

/**
 * Crisp pixel-art Minecraft Bedrock Mobile HUD anchored at the bottom of a portrait screen.
 * Layout top -> bottom:
 *   1. Fading item name toast (2s fade)
 *   2. Left: Armor Bar (only when armor > 0) above Health Bar | Right: Hunger Bar
 *   3. XP Bar (exact same width as Hotbar) with centered overlapping lime-green Level number
 *   4. 9-slot Hotbar + "..." Inventory/Crafting button (10 total cells fitting >= 360dp portrait)
 */
@Composable
fun MinecraftBedrockHud(
    state: BedrockHudState,
    onSelectSlot: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Track hurt flash & shake when HP decreases
    var lastHp by remember { mutableIntStateOf(state.hp) }
    var hurtFlashMs by remember { mutableFloatStateOf(0f) }
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state.hp) {
        if (state.hp < lastHp) {
            hurtFlashMs = 340f
        }
        lastHp = state.hp
    }

    LaunchedEffect(Unit) {
        var prevNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (prevNanos != 0L) {
                    val dt = ((now - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTime += dt
                    if (hurtFlashMs > 0f) {
                        hurtFlashMs = (hurtFlashMs - dt * 1000f).coerceAtLeast(0f)
                    }
                }
                prevNanos = now
            }
        }
    }

    // Track item-change / pickup fading toast (2 seconds)
    val toastAlpha = remember { Animatable(0f) }
    var toastText by remember { mutableStateOf("") }
    val selectedItem = state.hotbar.getOrNull(state.selectedSlot)?.item ?: ItemType.HAND
    var initializedSelection by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedSlot, state.pickupNoticeKey) {
        val nextText = state.pickupNotice ?: selectedItem.displayName
        if (!initializedSelection && state.pickupNotice == null) {
            initializedSelection = true
            return@LaunchedEffect
        }
        initializedSelection = true
        toastText = nextText
        toastAlpha.snapTo(1f)
        delay(1250L)
        toastAlpha.animateTo(0f, animationSpec = tween(durationMillis = 750))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        val totalWidth = maxWidth
        // Fit 9 item slots + 1 "..." button cleanly on narrow 360dp portrait screens
        val outerFramePad = 4.dp // 2dp border on each side
        val gapTotal = 18.dp     // 9 gaps * 2dp
        val rawSlotSize = (totalWidth - outerFramePad - gapTotal) / 10f
        val slotSize = rawSlotSize.coerceIn(30.dp, 46.dp)
        val hotbarWidth = slotSize * 10 + gapTotal + outerFramePad

        // Scale 10 hearts + 10 drumsticks responsively so both sit cleanly on 1 row
        val halfBarMax = (hotbarWidth - 12.dp) / 2f
        val statusIconSize = ((halfBarMax - 9.dp) / 10f).coerceIn(12.dp, 16.dp)
        val statusGap = ((halfBarMax - statusIconSize * 10) / 9f).coerceIn(0.5.dp, 1.5.dp)

        // Compute normalized 0..20 heart & hunger values (supports maxHp > 20 gracefully)
        val displayHp = if (state.maxHp > 20) {
            ((state.hp.toFloat() / state.maxHp.coerceAtLeast(1)) * 20f).roundToInt().coerceIn(0, 20)
        } else {
            state.hp.coerceIn(0, 20)
        }
        val displayHunger = if (state.maxHunger > 20) {
            ((state.hunger.toFloat() / state.maxHunger.coerceAtLeast(1)) * 20f).roundToInt().coerceIn(0, 20)
        } else {
            state.hunger.coerceIn(0, 20)
        }
        val isHurting = hurtFlashMs > 0f
        val isLowHp = state.hp in 1..4
        val isLowHunger = state.hunger <= 6

        Column(
            modifier = Modifier
                .width(hotbarWidth)
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 0. Fading item name label above the status cluster
            if (toastAlpha.value > 0.01f && toastText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .alpha(toastAlpha.value)
                        .background(Color(0x9912161C), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    PixelOutlinedText(
                        text = toastText,
                        color = Color.White,
                        fontSize = 11.sp,
                        testTag = "hud_item_toast",
                    )
                }
            }

            // 1. STATUS ROW: Left (Armor above Health) | Right (Hunger)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                // Left column: Armor (optional) + Health
                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (state.armor > 0) {
                        BedrockArmorRow(
                            armor = state.armor.coerceIn(0, 20),
                            iconSize = statusIconSize,
                            gap = statusGap,
                        )
                    }
                    BedrockHealthRow(
                        hp20 = displayHp,
                        absorptionHp = state.absorptionHp,
                        isPoisoned = state.isPoisoned,
                        hurtFlash = isHurting,
                        lowHpShake = isLowHp,
                        animTime = animTime,
                        iconSize = statusIconSize,
                        gap = statusGap,
                    )
                }

                // Right column: Hunger (right-to-left icons just like Bedrock Edition)
                BedrockHungerRow(
                    hunger20 = displayHunger,
                    lowHungerShake = isLowHunger,
                    animTime = animTime,
                    iconSize = statusIconSize,
                    gap = statusGap,
                )
            }

            // 2. XP BAR (exact same width as Hotbar) with centered overlapping Level number
            BedrockXpBar(
                xpProgress = state.xp.coerceIn(0f, 1f),
                level = state.level,
                modifier = Modifier.fillMaxWidth(),
            )

            // 3. HOTBAR (9 item slots + 1 "..." button)
            BedrockHotbarRow(
                slots = state.hotbar,
                selectedSlot = state.selectedSlot,
                slotSize = slotSize,
                onSelectSlot = onSelectSlot,
                onOpenMenu = onOpenMenu,
            )
        }
    }
}

@Composable
private fun BedrockArmorRow(
    armor: Int,
    iconSize: Dp,
    gap: Dp,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("hud_armor_bar"),
    ) {
        for (i in 0 until 10) {
            val fill = iconStateForPair(armor, i)
            Canvas(modifier = Modifier.size(iconSize)) {
                drawPixelArmor(fill)
            }
        }
    }
}

@Composable
private fun BedrockHealthRow(
    hp20: Int,
    absorptionHp: Int,
    isPoisoned: Boolean,
    hurtFlash: Boolean,
    lowHpShake: Boolean,
    animTime: Float,
    iconSize: Dp,
    gap: Dp,
) {
    val flashWhite = hurtFlash && ((animTime * 22f).toInt() % 2 == 0)
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("hud_health_bar"),
    ) {
        for (i in 0 until 10) {
            val baseFill = iconStateForPair(hp20, i)
            val isAbsorption = absorptionHp > 0 && i >= (10 - ((absorptionHp + 1) / 2).coerceIn(0, 10))
            val jitterY = when {
                lowHpShake -> (sin((animTime * 38f + i * 1.9f).toDouble()) * 2.2f).roundToInt()
                hurtFlash -> (sin((animTime * 50f + i * 2.7f).toDouble()) * 1.8f).roundToInt()
                else -> 0
            }
            Canvas(
                modifier = Modifier
                    .size(iconSize)
                    .offset { IntOffset(0, jitterY) },
            ) {
                drawPixelHeart(
                    fill = if (isAbsorption) IconFillState.FULL else baseFill,
                    isPoisoned = isPoisoned && !isAbsorption,
                    isAbsorption = isAbsorption,
                    hurtFlashWhite = flashWhite,
                )
            }
        }
    }
}

@Composable
private fun BedrockHungerRow(
    hunger20: Int,
    lowHungerShake: Boolean,
    animTime: Float,
    iconSize: Dp,
    gap: Dp,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("hud_hunger_bar"),
    ) {
        // Bedrock fills drumsticks right-to-left
        for (i in 9 downTo 0) {
            val fill = iconStateForPair(hunger20, i)
            val wave = if (lowHungerShake) {
                val pulse = sin((animTime * 11f + i * 0.9f).toDouble())
                if (pulse > 0.45) -2 else 0
            } else 0
            Canvas(
                modifier = Modifier
                    .size(iconSize)
                    .offset { IntOffset(0, wave) },
            ) {
                drawPixelDrumstick(fill)
            }
        }
    }
}

@Composable
private fun BedrockXpBar(
    xpProgress: Float,
    level: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.height(15.dp).testTag("hud_xp_bar")) {
        // Classic Minecraft XP track at bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(6.dp)
                .background(Color(0xFF1D241E))
                .border(1.dp, Color(0xFF0A0D0A)),
        ) {
            // Fill bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(xpProgress.coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF4BBF1F), Color(0xFF88FF36)),
                        ),
                    ),
            )
            // Classic divider notches
            Row(modifier = Modifier.fillMaxSize()) {
                for (i in 0 until 18) {
                    Spacer(modifier = Modifier.weight(1f))
                    if (i < 17) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(6.dp)
                                .background(Color(0x66000000)),
                        )
                    }
                }
            }
        }

        // Centered lime-green Level number overlapping slightly above the bar (shown only if level > 0)
        if (level > 0) {
            PixelOutlinedText(
                text = "$level",
                color = Color(0xFF80FF20),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopCenter),
                testTag = "hud_level_text",
            )
        }
    }
}

@Composable
private fun BedrockHotbarRow(
    slots: List<BedrockHotbarSlot>,
    selectedSlot: Int,
    slotSize: Dp,
    onSelectSlot: (Int) -> Unit,
    onOpenMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .background(Color(0xFF2B2B2B))
            .border(2.dp, Color(0xFF141414))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 9) {
            val slot = slots.getOrElse(i) { BedrockHotbarSlot(ItemType.HAND, 0, null) }
            val isSelected = i == selectedSlot
            Box(
                modifier = Modifier
                    .size(slotSize)
                    .background(Color(0xFF8B8B8B))
                    .clickable { onSelectSlot(i) }
                    .testTag("mc_hotbar_slot_$i"),
                contentAlignment = Alignment.Center,
            ) {
                // Authentic 3D pixel bevel (top/left dark, bottom/right light)
                Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(Color(0xFF373737)))
                Box(modifier = Modifier.align(Alignment.CenterStart).width(2.dp).height(slotSize).background(Color(0xFF373737)))
                Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(Color(0xFFDCDCDC)))
                Box(modifier = Modifier.align(Alignment.CenterEnd).width(2.dp).height(slotSize).background(Color(0xFFDCDCDC)))

                // Crisp pixel-art item icon (only shown when slot actually holds an item)
                val hasItem = slot.item != ItemType.HAND && (slot.count > 0 || slot.durabilityRatio != null)
                if (hasItem) {
                    Image(
                        bitmap = PixelSprites.getItemIcon(slot.item),
                        contentDescription = slot.item.displayName,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size((slotSize * 0.64f).coerceAtLeast(18.dp)),
                    )
                }

                // Durability bar pinned right beneath the icon (green -> yellow -> red)
                slot.durabilityRatio?.let { ratio ->
                    val clamped = ratio.coerceIn(0f, 1f)
                    val barColor = when {
                        clamped > 0.5f -> Color(0xFF42E642)
                        clamped > 0.22f -> Color(0xFFF7D133)
                        else -> Color(0xFFEF3545)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(0xFF000000)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(clamped)
                                .height(2.dp)
                                .align(Alignment.CenterStart)
                                .background(barColor),
                        )
                    }
                }

                // Stack count at bottom-right (ONLY when count > 1)
                if (slot.item != ItemType.HAND && slot.count > 1) {
                    PixelOutlinedText(
                        text = "${slot.count}",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 2.dp, bottom = 1.dp),
                    )
                }

                // Active thick white pixel highlight border
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.5.dp, Color.White)
                            .padding(1.dp)
                            .border(1.dp, Color(0xFF2B2B2B)),
                    )
                }
            }
        }

        // Far-right "..." button to open Inventory & Crafting
        Box(
            modifier = Modifier
                .size(slotSize)
                .background(Color(0xFF6B6B6B))
                .clickable { onOpenMenu() }
                .testTag("mc_hotbar_menu_btn"),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(Color(0xFFC6C6C6)))
            Box(modifier = Modifier.align(Alignment.CenterStart).width(2.dp).height(slotSize).background(Color(0xFFC6C6C6)))
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(Color(0xFF2B2B2B)))
            Box(modifier = Modifier.align(Alignment.CenterEnd).width(2.dp).height(slotSize).background(Color(0xFF2B2B2B)))

            // Crisp 3-dot pixel icon "..."
            Canvas(modifier = Modifier.size((slotSize * 0.56f).coerceAtLeast(16.dp))) {
                val dot = (size.width * 0.22f).coerceAtLeast(3f)
                val y = (size.height - dot) / 2f
                val gap = (size.width - dot * 3f) / 2f
                for (d in 0 until 3) {
                    val x = d * (dot + gap)
                    drawRect(Color(0xFF1F1F1F), Offset(x + 1f, y + 1f), Size(dot, dot))
                    drawRect(Color.White, Offset(x, y), Size(dot, dot))
                }
            }
        }
    }
}

@Composable
private fun PixelOutlinedText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val style = TextStyle(
        fontFamily = MaterialTheme.typography.labelSmall.fontFamily,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        textAlign = TextAlign.Center,
        shadow = Shadow(color = Color.Black, offset = Offset(1.5f, 1.5f), blurRadius = 0f),
    )
    val outlineStyle = style.copy(color = Color.Black, shadow = null)
    val baseMod = if (testTag != null) modifier.testTag(testTag) else modifier
    Box(modifier = baseMod) {
        Text(text, style = outlineStyle, modifier = Modifier.offset((-1).dp, 0.dp))
        Text(text, style = outlineStyle, modifier = Modifier.offset(1.dp, 0.dp))
        Text(text, style = outlineStyle, modifier = Modifier.offset(0.dp, (-1).dp))
        Text(text, style = outlineStyle, modifier = Modifier.offset(0.dp, 1.dp))
        Text(text, style = style)
    }
}

// ---------- Pixel-Grid Drawers (9x9 Minecraft Bedrock Icons) ----------

private fun DrawScope.pxCell(x: Int, y: Int, color: Color, grid: Float = 9f) {
    val w = size.width / grid
    val h = size.height / grid
    drawRect(color, Offset(x * w, y * h), Size(w + 0.4f, h + 0.4f))
}

private fun DrawScope.drawPixelHeart(
    fill: IconFillState,
    isPoisoned: Boolean,
    isAbsorption: Boolean,
    hurtFlashWhite: Boolean,
) {
    val mask = listOf(
        "011000110",
        "111101111",
        "111111111",
        "111111111",
        "111111111",
        "011111110",
        "001111100",
        "000111000",
        "000010000",
    )
    val borderColor = if (hurtFlashWhite) Color.White else Color(0xFF1F0C0C)
    val emptyBg = Color(0xFF2E2323)
    val mainColor = when {
        hurtFlashWhite -> Color(0xFFFFFFFF)
        isAbsorption -> Color(0xFFFFD83B)
        isPoisoned -> Color(0xFF4FB82C)
        else -> Color(0xFFFF2424)
    }
    val darkShade = when {
        hurtFlashWhite -> Color(0xFFFFE5E5)
        isAbsorption -> Color(0xFFB88A00)
        isPoisoned -> Color(0xFF2F7318)
        else -> Color(0xFFBA1111)
    }
    val shine = when {
        isAbsorption -> Color(0xFFFFF5B8)
        isPoisoned -> Color(0xFFA8F088)
        else -> Color(0xFFFFB5B5)
    }

    for (y in 0..8) {
        for (x in 0..8) {
            if (mask[y][x] != '1') continue
            val isEdge = x == 0 || x == 8 || y == 0 || y == 8 ||
                mask[y - 1][x] == '0' || mask[y + 1][x] == '0' ||
                mask[y][x - 1] == '0' || mask[y][x + 1] == '0'
            if (isEdge) {
                pxCell(x, y, borderColor)
            } else {
                val filledPixel = when (fill) {
                    IconFillState.FULL -> true
                    IconFillState.HALF -> x <= 4
                    IconFillState.EMPTY -> false
                }
                if (!filledPixel) {
                    pxCell(x, y, emptyBg)
                } else {
                    val col = if (y >= 6 || x >= 6) darkShade else mainColor
                    pxCell(x, y, col)
                }
            }
        }
    }
    // Crisp top-left shine dot
    if (fill != IconFillState.EMPTY) {
        pxCell(2, 2, shine)
    }
}

private fun DrawScope.drawPixelArmor(fill: IconFillState) {
    val mask = listOf(
        "011000110",
        "111101111",
        "111111111",
        "111111111",
        "011111110",
        "011111110",
        "011111110",
        "011111110",
        "001111100",
    )
    val outline = Color(0xFF14181E)
    val emptyBg = Color(0xFF282E38)
    val armorLight = Color(0xFFE1E6EE)
    val armorMid = Color(0xFFB5BDC8)
    val armorDark = Color(0xFF7B8491)

    for (y in 0..8) {
        for (x in 0..8) {
            if (mask[y][x] != '1') continue
            val isEdge = x == 0 || x == 8 || y == 0 || y == 8 ||
                mask[y - 1][x] == '0' || mask[y + 1][x] == '0' ||
                mask[y][x - 1] == '0' || mask[y][x + 1] == '0'
            if (isEdge) {
                pxCell(x, y, outline)
            } else {
                val filledPixel = when (fill) {
                    IconFillState.FULL -> true
                    IconFillState.HALF -> x <= 4
                    IconFillState.EMPTY -> false
                }
                if (!filledPixel) {
                    pxCell(x, y, emptyBg)
                } else {
                    val col = when {
                        y <= 2 && x in 2..3 -> armorLight
                        y >= 6 || x >= 6 -> armorDark
                        else -> armorMid
                    }
                    pxCell(x, y, col)
                }
            }
        }
    }
}

private fun DrawScope.drawPixelDrumstick(fill: IconFillState) {
    val mask = listOf(
        "000111100",
        "001111110",
        "011111110",
        "011111100",
        "001111000",
        "000110000",
        "000011000",
        "000001100",
        "000000110",
    )
    val outline = Color(0xFF221409)
    val emptyBg = Color(0xFF2C2520)
    val meatMain = Color(0xFFB86B2D)
    val meatHi = Color(0xFFE09D58)
    val meatDark = Color(0xFF824618)
    val bone = Color(0xFFECE2D4)

    for (y in 0..8) {
        for (x in 0..8) {
            if (mask[y][x] != '1') continue
            val isEdge = x == 0 || x == 8 || y == 0 || y == 8 ||
                mask[y - 1][x] == '0' || mask[y + 1][x] == '0' ||
                mask[y][x - 1] == '0' || mask[y][x + 1] == '0'
            if (isEdge) {
                pxCell(x, y, outline)
            } else {
                val isBone = y >= 5
                val filledPixel = when (fill) {
                    IconFillState.FULL -> true
                    IconFillState.HALF -> x >= 4 || isBone
                    IconFillState.EMPTY -> false
                }
                if (!filledPixel) {
                    pxCell(x, y, emptyBg)
                } else if (isBone) {
                    pxCell(x, y, bone)
                } else {
                    val col = when {
                        y <= 1 && x in 3..5 -> meatHi
                        y >= 3 -> meatDark
                        else -> meatMain
                    }
                    pxCell(x, y, col)
                }
            }
        }
    }
}
