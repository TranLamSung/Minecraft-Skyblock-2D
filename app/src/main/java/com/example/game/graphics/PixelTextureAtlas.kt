package com.example.game.graphics

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.data.BlockType
import com.example.game.data.ItemType
import kotlin.math.abs

/**
 * Procedurally generates all 16x16 pixel-art textures into a 256x256 atlas
 * (16 columns x 16 rows) and caches crisp item icons for Compose HUD rendering.
 * Zero external image assets are used.
 */
object PixelTextureAtlas {
    const val TILE_SIZE = 16
    const val GRID_COUNT = 16
    const val ATLAS_SIZE = TILE_SIZE * GRID_COUNT // 256
    const val CRACK_TILE_BASE = 32 // tiles 32..41 (10 crack stages)

    private var cachedAtlas: Bitmap? = null
    private val itemIcons = mutableMapOf<ItemType, ImageBitmap>()

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 2147483647
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    private fun noise01(x: Int, y: Int, seed: Int): Float =
        (hash(x, y, seed) and 0xFFFF) / 65535f

    private fun rgb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        Color.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    private fun vary(base: Int, delta: Int): Int {
        return rgb(Color.red(base) + delta, Color.green(base) + delta, Color.blue(base) + delta, Color.alpha(base))
    }

    fun getAtlasBitmap(): Bitmap {
        cachedAtlas?.let { return it }
        val bmp = Bitmap.createBitmap(ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)

        fun drawTile(tileIdx: Int, draw: (x: Int, y: Int) -> Int) {
            val ox = (tileIdx % GRID_COUNT) * TILE_SIZE
            val oy = (tileIdx / GRID_COUNT) * TILE_SIZE
            for (y in 0 until TILE_SIZE) {
                for (x in 0 until TILE_SIZE) {
                    bmp.setPixel(ox + x, oy + y, draw(x, y))
                }
            }
        }

        // 0: Grass top
        drawTile(0) { x, y ->
            val n = noise01(x, y, 11)
            when {
                n < 0.2f -> rgb(74, 146, 48)
                n < 0.55f -> rgb(96, 174, 62)
                n < 0.85f -> rgb(112, 188, 72)
                else -> rgb(86, 158, 54)
            }
        }

        // 2: Dirt
        val dirtPixel: (Int, Int) -> Int = { x, y ->
            val n = noise01(x, y, 22)
            when {
                n < 0.16f -> rgb(104, 71, 46)
                n < 0.5f -> rgb(134, 96, 67)
                n < 0.82f -> rgb(148, 107, 74)
                else -> rgb(118, 84, 56)
            }
        }
        drawTile(2, dirtPixel)

        // 1: Grass side
        drawTile(1) { x, y ->
            val fringe = 3 + (abs(hash(x, 0, 17)) % 3)
            if (y < fringe) {
                val n = noise01(x, y, 19)
                if (y == fringe - 1 && n < 0.5f) rgb(70, 138, 44)
                else if (n < 0.5f) rgb(94, 172, 60)
                else rgb(112, 190, 74)
            } else {
                dirtPixel(x, y)
            }
        }

        // 3: Stone
        val stonePixel: (Int, Int) -> Int = { x, y ->
            val n = noise01(x, y, 33)
            val streak = noise01(x / 2, y, 37)
            val v = (118 + (n * 24).toInt() + (streak * 14).toInt() - 16)
            rgb(v, v, v + 2)
        }
        drawTile(3, stonePixel)

        // 4: Cobblestone
        drawTile(4) { x, y ->
            val bx = (x + (y / 4) * 3) % 8
            val by = y % 4
            val mortar = bx == 0 || by == 0 || (x % 5 == 0 && y % 8 == 2)
            if (mortar) {
                rgb(78, 78, 82)
            } else {
                val cell = noise01((x + (y / 4) * 3) / 8, y / 4, 41)
                val n = noise01(x, y, 43)
                val base = (108 + cell * 40 + n * 18).toInt()
                rgb(base, base, base + 3)
            }
        }

        // 5: Oak Log side
        drawTile(5) { x, y ->
            val ridge = noise01(x, 0, 51)
            val n = noise01(x, y, 53)
            when {
                ridge < 0.25f -> vary(rgb(88, 63, 38), (n * 18 - 9).toInt())
                ridge < 0.65f -> vary(rgb(112, 82, 51), (n * 16 - 8).toInt())
                else -> vary(rgb(130, 98, 62), (n * 14 - 7).toInt())
            }
        }

        // 6: Oak Log top
        drawTile(6) { x, y ->
            val dx = x - 7.5f
            val dy = y - 7.5f
            val dist = maxOf(abs(dx), abs(dy))
            when {
                dist >= 6.5f -> rgb(96, 70, 42)
                dist >= 5.5f -> rgb(146, 114, 74)
                dist >= 4.0f -> rgb(176, 140, 94)
                dist >= 2.8f -> rgb(142, 108, 68)
                dist >= 1.5f -> rgb(178, 142, 95)
                else -> rgb(124, 92, 56)
            }
        }

        // 7: Oak Planks
        drawTile(7) { x, y ->
            val plankIdx = y / 4
            val isSeam = (y % 4 == 0) || (x == ((plankIdx * 7 + 3) % 16))
            val grain = noise01(x / 3, y, 71)
            val tone = (plankIdx % 2) * 8 - 4
            if (isSeam) rgb(118, 86, 48)
            else vary(rgb(174 + tone, 134 + tone, 84 + tone / 2), (grain * 18 - 9).toInt())
        }

        // 8: Oak Leaves (dappled green with crisp cutouts)
        drawTile(8) { x, y ->
            val n = noise01(x, y, 83)
            val n2 = noise01(x + 5, y + 3, 89)
            if (n < 0.22f && n2 < 0.65f) {
                rgb(0, 0, 0, 0)
            } else if (n < 0.45f) {
                rgb(46, 104, 34)
            } else if (n < 0.78f) {
                rgb(66, 138, 46)
            } else {
                rgb(90, 168, 58)
            }
        }

        // 9: Sand
        drawTile(9) { x, y ->
            val n = noise01(x, y, 91)
            when {
                n < 0.2f -> rgb(206, 190, 138)
                n < 0.6f -> rgb(222, 207, 154)
                n < 0.88f -> rgb(232, 218, 166)
                else -> rgb(194, 178, 126)
            }
        }

        // 10: Water (semi-transparent bright azure)
        drawTile(10) { x, y ->
            val wave = ((x + y * 2) % 8 < 2)
            val n = noise01(x, y, 101)
            when {
                wave && n > 0.35f -> rgb(96, 176, 248, 210)
                n < 0.4f -> rgb(36, 118, 224, 198)
                else -> rgb(54, 140, 238, 202)
            }
        }

        // 11: Lava (vivid glowing magma)
        drawTile(11) { x, y ->
            val n = noise01(x / 2, y / 2, 113)
            val spark = noise01(x, y, 117)
            when {
                spark > 0.82f -> rgb(255, 240, 120)
                n > 0.65f -> rgb(255, 168, 38)
                n > 0.32f -> rgb(240, 96, 22)
                else -> rgb(188, 52, 14)
            }
        }

        // 12: Bedrock
        drawTile(12) { x, y ->
            val n = noise01(x, y, 123)
            when {
                n < 0.22f -> rgb(38, 38, 42)
                n < 0.5f -> rgb(66, 66, 72)
                n < 0.78f -> rgb(92, 92, 98)
                else -> rgb(118, 118, 124)
            }
        }

        // 13: Chest Top
        drawTile(13) { x, y ->
            val border = x == 0 || y == 0 || x == 15 || y == 15
            if (border) rgb(76, 50, 24)
            else vary(rgb(164, 116, 58), (noise01(x, y, 131) * 16 - 8).toInt())
        }

        // 14: Chest Side
        drawTile(14) { x, y ->
            val border = x == 0 || y == 0 || x == 15 || y == 15 || y == 6
            if (border) rgb(70, 46, 22)
            else vary(rgb(154, 108, 52), (noise01(x, y, 137) * 16 - 8).toInt())
        }

        // 15: Chest Front (with iron latch!)
        drawTile(15) { x, y ->
            val latch = x in 7..8 && y in 5..8
            val border = x == 0 || y == 0 || x == 15 || y == 15 || y == 6
            when {
                latch -> if (y == 6 || y == 7) rgb(225, 228, 232) else rgb(168, 174, 182)
                border -> rgb(68, 44, 20)
                else -> vary(rgb(156, 110, 54), (noise01(x, y, 139) * 16 - 8).toInt())
            }
        }

        // 16: Crafting Table Top (grid + wood rim)
        drawTile(16) { x, y ->
            val border = x == 0 || y == 0 || x == 15 || y == 15
            val grid = (x % 5 == 0 || y % 5 == 0) && !border
            when {
                border -> rgb(96, 62, 34)
                grid -> rgb(84, 54, 28)
                else -> vary(rgb(186, 142, 88), (noise01(x, y, 161) * 16 - 8).toInt())
            }
        }

        // 17: Crafting Table Side (planks + hanging tools silhouette)
        drawTile(17) { x, y ->
            val border = x == 0 || y == 0 || x == 15 || y == 15 || y == 3
            val toolSaw = (x in 3..5 && y in 6..12)
            val toolHammer = (x in 10..12 && y in 5..7) || (x == 11 && y in 8..13)
            when {
                y < 3 -> vary(rgb(112, 74, 38), (noise01(x, y, 171) * 14 - 7).toInt())
                border -> rgb(78, 52, 26)
                toolSaw || toolHammer -> rgb(146, 154, 166)
                else -> vary(rgb(168, 128, 78), (noise01(x, y, 173) * 16 - 8).toInt())
            }
        }

        // 18: Furnace Top
        drawTile(18) { x, y ->
            val rim = x <= 1 || y <= 1 || x >= 14 || y >= 14
            if (rim) rgb(88, 88, 92)
            else vary(stonePixel(x, y), -6)
        }

        // 19: Furnace Side
        drawTile(19) { x, y ->
            val rim = x == 0 || y == 0 || x == 15 || y == 15 || y == 7
            if (rim) rgb(82, 82, 86) else stonePixel(x, y)
        }

        // 20: Furnace Front (dark grate + warm ember hint)
        drawTile(20) { x, y ->
            val rim = x == 0 || y == 0 || x == 15 || y == 15
            val upperVent = x in 4..11 && y in 4..6
            val lowerFire = x in 4..11 && y in 9..13
            when {
                rim -> rgb(76, 76, 80)
                upperVent -> rgb(34, 34, 38)
                lowerFire -> {
                    val ember = y >= 11 && (x in 5..10) && noise01(x, y, 201) > 0.35f
                    if (ember) rgb(255, 138, 36) else rgb(36, 30, 30)
                }
                else -> stonePixel(x, y)
            }
        }

        // 21: Coal Ore
        drawTile(21) { x, y ->
            val vein = (x in 3..5 && y in 3..5) || (x in 9..12 && y in 6..9) || (x in 5..7 && y in 11..13)
            if (vein && noise01(x, y, 211) > 0.25f) rgb(34, 34, 38)
            else stonePixel(x, y)
        }

        // 22: Iron Ore
        drawTile(22) { x, y ->
            val vein = (x in 3..6 && y in 4..6) || (x in 9..12 && y in 8..11) || (x in 4..6 && y in 10..12)
            if (vein && noise01(x, y, 221) > 0.22f) rgb(216, 178, 146)
            else stonePixel(x, y)
        }

        // 23: Diamond Ore
        drawTile(23) { x, y ->
            val vein = (x in 3..5 && y in 4..6) || (x in 10..12 && y in 5..7) || (x in 6..8 && y in 11..13)
            if (vein && noise01(x, y, 231) > 0.2f) {
                if (noise01(x, y, 233) > 0.5f) rgb(104, 248, 255) else rgb(48, 206, 224)
            } else stonePixel(x, y)
        }

        // 24: Torch (cross mesh, transparent background)
        drawTile(24) { x, y ->
            when {
                x in 7..8 && y in 6..15 -> vary(rgb(138, 96, 52), (noise01(x, y, 241) * 18 - 9).toInt())
                x in 7..8 && y in 4..5 -> rgb(255, 198, 48)
                x in 7..8 && y == 3 -> rgb(255, 244, 152)
                (x == 6 || x == 9) && y == 5 -> rgb(255, 134, 28)
                else -> rgb(0, 0, 0, 0)
            }
        }

        // 25: Ice (translucent frosty cyan with diagonal sheen)
        drawTile(25) { x, y ->
            val sheen = (x + y in 6..8) || (x + y in 18..20)
            val rim = x == 0 || y == 0 || x == 15 || y == 15
            when {
                rim -> rgb(172, 228, 255, 230)
                sheen -> rgb(212, 244, 255, 225)
                else -> rgb(124, 198, 246, 205)
            }
        }

        // 26: Cactus Top
        drawTile(26) { x, y ->
            val rim = x == 0 || y == 0 || x == 15 || y == 15
            val center = x in 6..9 && y in 6..9
            when {
                rim -> rgb(36, 102, 42)
                center -> rgb(96, 168, 72)
                else -> vary(rgb(56, 134, 54), (noise01(x, y, 261) * 16 - 8).toInt())
            }
        }

        // 27: Cactus Side
        drawTile(27) { x, y ->
            val stripe = x % 4 == 0
            val spine = (x % 4 == 2) && (y % 5 == 2)
            when {
                spine -> rgb(224, 228, 192)
                stripe -> rgb(34, 96, 38)
                else -> vary(rgb(58, 136, 56), (noise01(x, y, 271) * 14 - 7).toInt())
            }
        }

        // 28: Oak Sapling (cross mesh)
        drawTile(28) { x, y ->
            val trunk = x in 7..8 && y in 10..15
            val crown = ((x - 7.5f) * (x - 7.5f) + (y - 6.5f) * (y - 6.5f)) <= 16f && y <= 10
            when {
                trunk -> rgb(110, 74, 42)
                crown -> if (noise01(x, y, 281) > 0.3f) rgb(86, 178, 52) else rgb(58, 128, 38)
                else -> rgb(0, 0, 0, 0)
            }
        }

        // 29: Sugar Cane (cross mesh)
        drawTile(29) { x, y ->
            val stalk1 = x in 4..5 && y in 2..15
            val stalk2 = x in 10..11 && y in 4..15
            val node = y % 4 == 0
            when {
                stalk1 || stalk2 -> if (node) rgb(156, 214, 94) else rgb(104, 178, 66)
                else -> rgb(0, 0, 0, 0)
            }
        }

        // 32..41: 10-stage mining crack overlay
        for (stage in 0 until 10) {
            val threshold = (stage + 1) * 0.1f
            drawTile(CRACK_TILE_BASE + stage) { x, y ->
                val cx = x - 7.5f
                val cy = y - 7.5f
                val d = maxOf(abs(cx), abs(cy)) / 8f
                val ray1 = abs(cx - cy) < 0.8f
                val ray2 = abs(cx + cy) < 0.8f
                val ray3 = abs(cx) < 0.7f && d > 0.2f
                val ray4 = abs(cy) < 0.7f && d > 0.2f
                val crackNoise = noise01(x, y, 400 + stage)
                val hit = ((ray1 || ray2 || (stage >= 3 && (ray3 || ray4))) && d < threshold + 0.18f) ||
                    (stage >= 5 && crackNoise < threshold * 0.28f && d < threshold + 0.15f)
                if (hit) rgb(16, 16, 18, (130 + stage * 11).coerceAtMost(235))
                else rgb(0, 0, 0, 0)
            }
        }

        cachedAtlas = bmp
        return bmp
    }

    fun getItemIcon(item: ItemType): ImageBitmap {
        itemIcons[item]?.let { return it }
        val bmp = if (item.blockType != null) {
            renderBlockIcon(item.blockType)
        } else {
            renderFlatItemIcon(item)
        }
        val img = bmp.asImageBitmap()
        itemIcons[item] = img
        return img
    }

    private fun renderBlockIcon(block: BlockType): Bitmap {
        val atlas = getAtlasBitmap()
        if (block.isCrossMesh) {
            return extractTile(atlas, block.tileSide)
        }
        // Create crisp 24x24 pixel-art isometric block preview from atlas tiles
        val size = 24
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val top = extractTile(atlas, block.tileTop)
        val front = extractTile(atlas, if (block.tileFront >= 0) block.tileFront else block.tileSide)
        val side = extractTile(atlas, block.tileSide)

        val heightScale = if (block.isSlab) 0.55f else 1.0f
        for (py in 0 until size) {
            for (px in 0 until size) {
                val nx = px - 12f
                val ny = py - 12f
                // Top diamond face
                val topY = if (block.isSlab) ny + 1f else ny + 5.5f
                if (abs(nx) * 0.5f + abs(topY) <= 5.2f) {
                    val u = (((nx + topY * 2f) / 20.8f + 0.5f) * 15f).toInt().coerceIn(0, 15)
                    val v = (((topY * 2f - nx) / 20.8f + 0.5f) * 15f).toInt().coerceIn(0, 15)
                    out.setPixel(px, py, top.getPixel(u, v))
                    continue
                }
                val bodyTop = if (block.isSlab) -0.8f else -5.2f
                val bodyHeight = 10.5f * heightScale
                // Left front face
                if (nx in -10f..-0.1f) {
                    val yOff = ny - (bodyTop + 5.2f + nx * 0.5f)
                    if (yOff in 0f..bodyHeight) {
                        val u = (((nx + 10f) / 10f) * 15f).toInt().coerceIn(0, 15)
                        val v = ((yOff / bodyHeight) * 15f).toInt().coerceIn(0, 15)
                        out.setPixel(px, py, tintPixel(front.getPixel(u, v), 0.90f))
                    }
                }
                // Right side face
                if (nx in 0f..10f) {
                    val yOff = ny - (bodyTop + 5.2f - nx * 0.5f)
                    if (yOff in 0f..bodyHeight) {
                        val u = ((nx / 10f) * 15f).toInt().coerceIn(0, 15)
                        val v = ((yOff / bodyHeight) * 15f).toInt().coerceIn(0, 15)
                        out.setPixel(px, py, tintPixel(side.getPixel(u, v), 0.72f))
                    }
                }
            }
        }
        return out
    }

    private fun tintPixel(c: Int, factor: Float): Int = Color.argb(
        Color.alpha(c),
        (Color.red(c) * factor).toInt().coerceIn(0, 255),
        (Color.green(c) * factor).toInt().coerceIn(0, 255),
        (Color.blue(c) * factor).toInt().coerceIn(0, 255),
    )

    private fun extractTile(atlas: Bitmap, tileIdx: Int): Bitmap {
        val ox = (tileIdx % GRID_COUNT) * TILE_SIZE
        val oy = (tileIdx / GRID_COUNT) * TILE_SIZE
        return Bitmap.createBitmap(atlas, ox, oy, TILE_SIZE, TILE_SIZE)
    }

    private fun renderFlatItemIcon(item: ItemType): Bitmap {
        val size = 16
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        fun p(x: Int, y: Int, color: Int) {
            if (x in 0 until size && y in 0 until size) bmp.setPixel(x, y, color)
        }
        fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
            val steps = maxOf(abs(x1 - x0), abs(y1 - y0)).coerceAtLeast(1)
            for (i in 0..steps) {
                val x = x0 + (x1 - x0) * i / steps
                val y = y0 + (y1 - y0) * i / steps
                p(x, y, color)
            }
        }

        val woodStick = rgb(146, 98, 52)
        val woodHead = rgb(178, 136, 82)
        val stoneHead = rgb(142, 146, 152)
        val ironHead = rgb(214, 222, 232)

        when (item) {
            ItemType.STICK -> {
                line(3, 13, 12, 3, woodStick)
                line(4, 13, 13, 4, rgb(118, 76, 38))
            }
            ItemType.WOOD_PICKAXE, ItemType.STONE_PICKAXE, ItemType.IRON_PICKAXE -> {
                val head = when (item) {
                    ItemType.WOOD_PICKAXE -> woodHead
                    ItemType.STONE_PICKAXE -> stoneHead
                    else -> ironHead
                }
                line(3, 13, 11, 5, woodStick)
                line(4, 3, 12, 3, head)
                line(4, 4, 13, 4, head)
                p(12, 5, head); p(13, 5, head); p(13, 6, head); p(13, 7, head)
                p(12, 6, tintPixel(head, 0.8f)); p(12, 7, tintPixel(head, 0.8f)); p(12, 8, tintPixel(head, 0.8f))
            }
            ItemType.WOOD_AXE, ItemType.STONE_AXE -> {
                val head = if (item == ItemType.WOOD_AXE) woodHead else stoneHead
                line(3, 13, 11, 4, woodStick)
                for (y in 2..7) for (x in 7..12) {
                    if (x + y >= 11 && !(x == 7 && y == 7)) p(x, y, head)
                }
                p(12, 3, tintPixel(head, 1.1f))
                p(12, 4, tintPixel(head, 1.1f))
            }
            ItemType.BUCKET, ItemType.LAVA_BUCKET, ItemType.WATER_BUCKET -> {
                for (y in 6..13) for (x in 4..11) {
                    if (x == 4 || x == 11 || y == 13 || (y == 6 && (x == 5 || x == 10))) {
                        p(x, y, ironHead)
                    } else if (y in 7..12) {
                        p(x, y, rgb(138, 146, 156))
                    }
                }
                val liquid = when (item) {
                    ItemType.LAVA_BUCKET -> rgb(255, 116, 26)
                    ItemType.WATER_BUCKET -> rgb(48, 146, 248)
                    else -> rgb(64, 70, 78)
                }
                for (y in 6..8) for (x in 5..10) {
                    if (item != ItemType.BUCKET || y == 7) p(x, y, liquid)
                }
                if (item == ItemType.LAVA_BUCKET) { p(6, 7, rgb(255, 224, 96)); p(9, 7, rgb(255, 224, 96)) }
                if (item == ItemType.WATER_BUCKET) { p(6, 7, rgb(138, 210, 255)); p(9, 8, rgb(138, 210, 255)) }
                // Handle
                line(5, 6, 6, 3, rgb(180, 188, 198))
                line(6, 3, 9, 3, rgb(180, 188, 198))
                line(10, 6, 9, 3, rgb(180, 188, 198))
            }
            ItemType.APPLE -> {
                p(8, 2, rgb(118, 76, 38)); p(8, 3, rgb(118, 76, 38))
                p(9, 2, rgb(84, 178, 52)); p(10, 2, rgb(84, 178, 52))
                for (y in 4..13) for (x in 3..12) {
                    val corner = (x in 3..4 || x in 11..12) && (y == 4 || y == 13)
                    val notch = y == 4 && x in 7..8
                    if (!corner && !notch) {
                        val shine = x in 5..6 && y in 6..8
                        p(x, y, if (shine) rgb(255, 134, 134) else if (x > 9) rgb(176, 26, 34) else rgb(228, 44, 52))
                    }
                }
            }
            ItemType.WHEAT_SEEDS -> {
                val spots = listOf(4 to 11, 6 to 9, 8 to 11, 10 to 8, 7 to 6, 11 to 11, 5 to 7)
                spots.forEach { (sx, sy) ->
                    p(sx, sy, rgb(132, 194, 62))
                    p(sx + 1, sy, rgb(88, 146, 40))
                }
            }
            ItemType.COAL -> {
                for (y in 4..12) for (x in 4..11) {
                    val dist = abs(x - 7.5f) + abs(y - 8f)
                    if (dist < 5.5f) {
                        p(x, y, if (x + y < 14) rgb(76, 78, 84) else rgb(34, 34, 38))
                    }
                }
            }
            ItemType.IRON_INGOT -> {
                for (y in 5..11) for (x in 3..12) {
                    if ((y == 5 && (x == 3 || x == 12)) || (y == 11 && (x == 3 || x == 12))) continue
                    p(x, y, if (y <= 7) rgb(242, 246, 250) else if (y <= 9) rgb(196, 204, 214) else rgb(138, 146, 156))
                }
            }
            ItemType.DIAMOND -> {
                for (y in 2..13) for (x in 2..13) {
                    val dist = abs(x - 7.5f) + abs(y - 7.5f)
                    if (dist <= 5.2f) {
                        val shine = x in 5..7 && y in 4..6
                        p(x, y, when {
                            shine -> rgb(198, 254, 255)
                            dist > 4.2f -> rgb(26, 158, 178)
                            else -> rgb(66, 232, 244)
                        })
                    }
                }
            }
            else -> {
                for (y in 4..11) for (x in 4..11) p(x, y, rgb(220, 180, 90))
            }
        }
        return bmp
    }
}
