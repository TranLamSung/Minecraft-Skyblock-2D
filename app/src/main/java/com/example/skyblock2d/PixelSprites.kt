package com.example.skyblock2d

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Generates crisp 16x16 pixel-art icons strictly for Đất (DIRT), Đất cỏ (GRASS_BLOCK), and Cây sồi (OAK_TREE).
 */
object PixelSprites {
    private val itemIconCache = mutableMapOf<ItemType, ImageBitmap>()

    private fun rgb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        Color.argb(a, r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    private fun makeIcon(draw: (set: (Int, Int, Int) -> Unit, fill: (Int, Int, Int, Int, Int) -> Unit) -> Unit): ImageBitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val set: (Int, Int, Int) -> Unit = { x, y, c ->
            if (x in 0..15 && y in 0..15) bmp.setPixel(x, y, c)
        }
        val fill: (Int, Int, Int, Int, Int) -> Unit = { x0, y0, x1, y1, c ->
            for (y in y0..y1) for (x in x0..x1) set(x, y, c)
        }
        draw(set, fill)
        return bmp.asImageBitmap()
    }

    fun getItemIcon(item: ItemType): ImageBitmap = itemIconCache.getOrPut(item) {
        when (item) {
            ItemType.HAND -> makeIcon { _, _ -> /* empty transparent icon */ }

            ItemType.DIRT -> makeIcon { set, fill ->
                fill(2, 2, 13, 13, rgb(134, 91, 56))
                fill(2, 2, 13, 3, rgb(156, 108, 68))
                fill(2, 12, 13, 13, rgb(94, 62, 36))
                for (pt in listOf(4 to 6, 8 to 5, 11 to 8, 5 to 10, 9 to 11, 3 to 9)) {
                    set(pt.first, pt.second, rgb(104, 68, 40))
                }
                for (pt in listOf(6 to 4, 10 to 6, 7 to 9, 12 to 10)) {
                    set(pt.first, pt.second, rgb(166, 118, 76))
                }
            }

            ItemType.GRASS_BLOCK -> makeIcon { set, fill ->
                // Dirt body
                fill(2, 6, 13, 13, rgb(134, 91, 56))
                fill(2, 12, 13, 13, rgb(94, 62, 36))
                // Grass cap
                fill(2, 2, 13, 5, rgb(95, 174, 60))
                fill(2, 2, 13, 3, rgb(120, 202, 78))
                for (x in listOf(3, 6, 9, 12)) fill(x, 5, x + 1, 6, rgb(76, 146, 46))
                set(5, 9, rgb(104, 68, 40))
                set(10, 10, rgb(162, 114, 72))
            }

            ItemType.OAK_TREE -> makeIcon { set, fill ->
                // Trunk
                fill(6, 9, 9, 14, rgb(116, 78, 44))
                fill(7, 9, 8, 14, rgb(146, 102, 58))
                // Leaf canopy
                fill(3, 3, 12, 8, rgb(56, 136, 42))
                fill(4, 2, 11, 4, rgb(88, 178, 58))
                fill(5, 4, 8, 6, rgb(108, 198, 72))
                fill(9, 6, 12, 8, rgb(42, 106, 32))
                set(4, 7, rgb(42, 106, 32))
                set(11, 3, rgb(108, 198, 72))
            }
        }
    }
}
