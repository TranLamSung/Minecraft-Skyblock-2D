package com.example.skyblock2d

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders the crisp 2D top-down pixel-art 3x3 Skyblock island strictly with:
 * - Đất (DIRT), Đất cỏ (GRASS), and Cây sồi (OAK_TREE)
 * - Sky gradient, square sun, drifting pixel clouds, extruded island cliffs
 * - White selection cursor, Steve character, break particles, and floating texts
 */
@Composable
fun SkyblockCanvas(
    state: Game2DUiState,
    onTapTile: (gx: Int, gy: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = android.graphics.Color.WHITE
        }
    }
    val textShadowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = android.graphics.Color.argb(190, 12, 18, 28)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(state.zoom, state.cameraOffsetX, state.cameraOffsetY) {
                detectTapGestures { offset ->
                    val tilePx = (108f * density / 2.6f) * state.zoom * 1.45f
                    val centerX = size.width / 2f
                    val centerY = size.height * 0.45f
                    val gx = floor((offset.x - centerX) / tilePx + state.cameraOffsetX + 0.5f).toInt()
                    val gy = floor((offset.y - centerY) / tilePx + state.cameraOffsetY + 0.5f).toInt()
                    onTapTile(gx, gy)
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val tileSize = (108f * density / 2.6f) * state.zoom * 1.45f
        val centerX = w / 2f
        val centerY = h * 0.45f

        // 1. Sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF5FA5FF), Color(0xFF8CC5FF), Color(0xFFA7D4FF)),
            ),
        )

        // 2. Square Pixel Sun
        val orbSize = tileSize * 0.85f
        val orbPos = Offset(w * 0.72f, h * 0.19f)
        drawRect(Color(0xFFFFF092), orbPos, Size(orbSize, orbSize))
        drawRect(Color(0xFFFFF8C9), orbPos + Offset(orbSize * 0.16f, orbSize * 0.16f), Size(orbSize * 0.68f, orbSize * 0.68f))

        // 3. Drifting Pixel Clouds
        val cloudSpecs = listOf(
            Triple(0.45f, 0.23f, 1.0f),
            Triple(0.88f, 0.34f, 0.85f),
            Triple(0.62f, 0.71f, 0.95f),
            Triple(0.14f, 0.36f, 0.8f),
        )
        cloudSpecs.forEachIndexed { idx, (bx, by, sc) ->
            val drift = ((state.tickTime * (8f + idx * 2f)) % (w + 260f))
            val cx = ((bx * w + drift) % (w + 260f)) - 130f
            val cy = by * h
            val cw = 110f * sc
            val ch = 26f * sc
            drawRect(Color.White.copy(alpha = 0.92f), Offset(cx, cy), Size(cw, ch))
            drawRect(Color.White.copy(alpha = 0.92f), Offset(cx + cw * 0.18f, cy - ch * 0.55f), Size(cw * 0.56f, ch * 0.6f))
        }

        fun worldToScreen(gx: Float, gy: Float): Offset = Offset(
            centerX + (gx - 0.5f - state.cameraOffsetX) * tileSize,
            centerY + (gy - 0.5f - state.cameraOffsetY) * tileSize,
        )

        val sortedCells = state.cells.entries.sortedWith(compareBy({ it.key.y }, { it.key.x }))

        // 4. Island tiles (Đất cỏ & Đất)
        for ((pos, cell) in sortedCells) {
            if (cell.tile == TileType.VOID) continue
            val tl = worldToScreen(pos.x.toFloat(), pos.y.toFloat())
            val hasSouthNeighbor = state.cells[GridPos(pos.x, pos.y + 1)]?.tile?.let { it != TileType.VOID } == true
            drawTile(tl, tileSize, pos, cell.tile, hasSouthNeighbor)
        }

        // 5. Oak Trees
        for ((pos, cell) in sortedCells) {
            if (cell.structure != StructureType.OAK_TREE) continue
            val tl = worldToScreen(pos.x.toFloat(), pos.y.toFloat())
            drawOakTree(tl, tileSize, cell)
        }

        // 6. Target white selection cursor
        val targetTl = worldToScreen(state.targetPos.x.toFloat(), state.targetPos.y.toFloat())
        drawRect(
            color = Color.White,
            topLeft = targetTl + Offset(1.5f, 1.5f),
            size = Size(tileSize - 3f, tileSize - 3f),
            style = Stroke(width = 3.2f),
        )

        // 7. Player character (holding Đất / Đất cỏ / Cây sồi if owned)
        val playerTl = worldToScreen(state.playerVisualX, state.playerVisualY)
        val bobOffset = if (state.isMoving) abs(sin(state.tickTime * 15f).toFloat()) * (tileSize * 0.08f) else 0f
        val heldCount = state.inventory[state.selectedItem] ?: 0
        drawPlayer(
            tl = Offset(playerTl.x, playerTl.y - bobOffset),
            s = tileSize,
            facing = state.facing,
            swingProgress = state.swingProgress,
            heldItem = if (heldCount > 0) state.selectedItem else ItemType.HAND,
        )

        // 8. Break particles
        for (p in state.particles) {
            val pt = worldToScreen(p.x, p.y)
            val pSize = (tileSize * p.sizeRatio).coerceAtLeast(3f)
            val alpha = (p.life / 0.5f).coerceIn(0f, 1f)
            drawRect(
                color = Color(p.colorArgb).copy(alpha = alpha),
                topLeft = Offset(pt.x - pSize / 2f, pt.y - pSize / 2f),
                size = Size(pSize, pSize),
            )
        }

        // 9. Floating texts
        labelPaint.textSize = (tileSize * 0.25f).coerceIn(20f, 34f)
        textShadowPaint.textSize = labelPaint.textSize
        for (ft in state.floatingTexts) {
            val pt = worldToScreen(ft.x + 0.5f, ft.y + 0.5f)
            val alpha = (ft.life.coerceIn(0f, 1f) * 255).toInt()
            textShadowPaint.alpha = (alpha * 0.8f).toInt()
            labelPaint.color = ft.colorArgb.toInt()
            labelPaint.alpha = alpha
            drawContext.canvas.nativeCanvas.drawText(ft.text, pt.x, pt.y + 2f, textShadowPaint)
            drawContext.canvas.nativeCanvas.drawText(ft.text, pt.x, pt.y, labelPaint)
        }
    }
}

private fun DrawScope.drawTile(
    tl: Offset,
    s: Float,
    pos: GridPos,
    tile: TileType,
    hasSouthNeighbor: Boolean,
) {
    val px = s / 16f
    when (tile) {
        TileType.GRASS -> {
            drawRect(Color(0xFF5FA642), tl, Size(s, s))
            val hash = (pos.x * 37 + pos.y * 73) and 7
            drawRect(Color(0xFF72BC50), tl + Offset(px * (2 + hash), px * 3), Size(px * 2, px * 2))
            drawRect(Color(0xFF4D8E34), tl + Offset(px * (10 - hash / 2), px * 10), Size(px * 2, px * 2))
            drawRect(Color(0xFF78C254), tl + Offset(px * 12, px * (2 + (hash % 4))), Size(px * 2, px * 2))
            drawRect(Color(0xFF3E7029), tl, Size(s, s), style = Stroke(width = 1.4f))
            if (!hasSouthNeighbor) {
                val rimH = s * 0.14f
                val dirtH = s * 0.24f
                drawRect(Color(0xFF4B8730), Offset(tl.x, tl.y + s), Size(s, rimH))
                drawRect(Color(0xFF835531), Offset(tl.x, tl.y + s + rimH), Size(s, dirtH))
                drawRect(Color(0xFF5B3820), Offset(tl.x, tl.y + s + rimH + dirtH - px * 1.4f), Size(s, px * 1.4f))
                drawRect(Color(0xFF3A2416), Offset(tl.x, tl.y + s), Size(s, rimH + dirtH), style = Stroke(width = 1.2f))
            }
        }
        TileType.DIRT -> {
            drawRect(Color(0xFF8B5D38), tl, Size(s, s))
            val hash = (pos.x * 19 + pos.y * 41) and 7
            drawRect(Color(0xFF724B2C), tl + Offset(px * (3 + hash), px * 4), Size(px * 2, px * 2))
            drawRect(Color(0xFFA06E44), tl + Offset(px * (9 - hash / 2), px * 10), Size(px * 2, px * 2))
            drawRect(Color(0xFF6B4628), tl, Size(s, s), style = Stroke(width = 1.2f))
            if (!hasSouthNeighbor) {
                drawRect(Color(0xFF5C3A20), Offset(tl.x, tl.y + s), Size(s, s * 0.34f))
                drawRect(Color(0xFF3A2416), Offset(tl.x, tl.y + s), Size(s, s * 0.34f), style = Stroke(width = 1.2f))
            }
        }
        TileType.VOID -> {}
    }
}

private fun DrawScope.drawOakTree(tl: Offset, s: Float, cell: Cell) {
    val px = s / 16f
    // Shadow underneath tree
    drawRect(Color(0x33000000), tl + Offset(px * 2, px * 11), Size(px * 12, px * 4))
    // Trunk
    drawRect(Color(0xFF6E4726), tl + Offset(px * 6, px * 7), Size(px * 4, px * 8))
    drawRect(Color(0xFF8F5E34), tl + Offset(px * 7, px * 7), Size(px * 2, px * 8))
    // Canopy
    drawRect(Color(0xFF2E6B24), tl + Offset(px * 2, px * 1), Size(px * 12, px * 8))
    drawRect(Color(0xFF479936), tl + Offset(px * 3, px * 0), Size(px * 10, px * 6))
    drawRect(Color(0xFF66BA4A), tl + Offset(px * 4, px * 1), Size(px * 5, px * 3))
    drawRect(Color(0xFF1F4C18), tl + Offset(px * 2, px * 1), Size(px * 12, px * 8), style = Stroke(width = 1.5f))

    // Crack lines when partially mined
    if (cell.maxHp > 0 && cell.hp in 1 until cell.maxHp) {
        val ratio = 1f - cell.hp.toFloat() / cell.maxHp.toFloat()
        val cracks = (ratio * 3f).toInt().coerceAtLeast(1)
        for (i in 0 until cracks) {
            drawLine(
                color = Color(0xCC111111),
                start = tl + Offset(px * (4 + i * 3), px * (3 + i * 2)),
                end = tl + Offset(px * (7 + i * 2), px * (6 + i * 2)),
                strokeWidth = 2.2f,
            )
        }
    }
}

private fun DrawScope.drawPlayer(
    tl: Offset,
    s: Float,
    facing: Facing,
    swingProgress: Float,
    heldItem: ItemType,
) {
    val px = s / 16f
    val bob = if (swingProgress > 0f) -swingProgress * px * 2f else 0f
    val base = tl + Offset(0f, bob)

    // Shadow
    drawRect(Color(0x44000000), tl + Offset(px * 3, px * 12.5f), Size(px * 10, px * 3))
    // Shirt (cyan Steve shirt)
    drawRect(Color(0xFF1C9BA8), base + Offset(px * 3.5f, px * 8.5f), Size(px * 9, px * 5.5f))
    drawRect(Color(0xFF115F68), base + Offset(px * 3.5f, px * 8.5f), Size(px * 9, px * 5.5f), style = Stroke(width = 1.4f))
    // Head
    drawRect(Color(0xFFC99164), base + Offset(px * 3.5f, px * 2.5f), Size(px * 9, px * 7))
    // Hair
    drawRect(Color(0xFF4F301A), base + Offset(px * 3.5f, px * 2.5f), Size(px * 9, px * 2.5f))
    // Eyes based on facing
    val eyeY = base.y + px * 6.2f
    when (facing) {
        Facing.LEFT -> {
            drawRect(Color.White, Offset(base.x + px * 4.2f, eyeY), Size(px * 2.2f, px * 1.4f))
            drawRect(Color(0xFF3E3AA8), Offset(base.x + px * 4.2f, eyeY), Size(px * 1.2f, px * 1.4f))
        }
        Facing.RIGHT -> {
            drawRect(Color.White, Offset(base.x + px * 9.6f, eyeY), Size(px * 2.2f, px * 1.4f))
            drawRect(Color(0xFF3E3AA8), Offset(base.x + px * 10.6f, eyeY), Size(px * 1.2f, px * 1.4f))
        }
        else -> {
            drawRect(Color.White, Offset(base.x + px * 4.8f, eyeY), Size(px * 2f, px * 1.4f))
            drawRect(Color(0xFF3E3AA8), Offset(base.x + px * 5.8f, eyeY), Size(px * 1f, px * 1.4f))
            drawRect(Color.White, Offset(base.x + px * 9.2f, eyeY), Size(px * 2f, px * 1.4f))
            drawRect(Color(0xFF3E3AA8), Offset(base.x + px * 9.2f, eyeY), Size(px * 1f, px * 1.4f))
        }
    }
    drawRect(Color(0xFF281A10), base + Offset(px * 3.5f, px * 2.5f), Size(px * 9, px * 7), style = Stroke(width = 1.4f))

    // Held item icon in hand
    if (heldItem != ItemType.HAND) {
        val icon = PixelSprites.getItemIcon(heldItem)
        val iconSize = (px * 6.5f).toInt().coerceAtLeast(12)
        val handPivot = base + Offset(px * 12f, px * 9.5f)
        val swingAngle = -swingProgress * 55f
        rotate(degrees = swingAngle, pivot = handPivot) {
            drawImage(
                image = icon,
                dstOffset = IntOffset((handPivot.x - iconSize * 0.45f).toInt(), (handPivot.y - iconSize * 0.65f).toInt()),
                dstSize = IntSize(iconSize, iconSize),
                filterQuality = FilterQuality.None,
            )
        }
    }
}
