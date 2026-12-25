package com.example.skyblock2d

enum class TileType(val id: String, val displayName: String, val isSolid: Boolean) {
    VOID("void", "Vực thẳm", false),
    GRASS("grass", "Đất cỏ", true),
    DIRT("dirt", "Đất", true);

    companion object {
        fun fromId(id: String): TileType = entries.firstOrNull { it.id == id } ?: VOID
    }
}

enum class StructureType(
    val id: String,
    val displayName: String,
    val baseHp: Int,
    val isSolidForWalk: Boolean = true,
) {
    NONE("none", "", 0, isSolidForWalk = false),
    OAK_TREE("oak_tree", "Cây sồi", 4, isSolidForWalk = true);

    companion object {
        fun fromId(id: String): StructureType = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class ItemType(
    val id: String,
    val displayName: String,
    val placeTile: TileType? = null,
    val placeStructure: StructureType? = null,
) {
    HAND("hand", "Tay không"),
    DIRT("dirt", "Đất", placeTile = TileType.DIRT),
    GRASS_BLOCK("grass_block", "Đất cỏ", placeTile = TileType.GRASS),
    OAK_TREE("oak_tree", "Cây sồi", placeStructure = StructureType.OAK_TREE);

    companion object {
        val allItems: List<ItemType> = listOf(DIRT, GRASS_BLOCK, OAK_TREE)
        fun fromId(id: String): ItemType? = entries.firstOrNull { it.id == id }
    }
}

enum class Facing(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),
}

data class GridPos(val x: Int, val y: Int)

data class Cell(
    val tile: TileType = TileType.VOID,
    val structure: StructureType = StructureType.NONE,
    val hp: Int = 0,
    val maxHp: Int = 0,
)

data class FloatingText(
    val id: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val colorArgb: Long,
    val life: Float = 1.0f,
)

data class BlockParticle(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val colorArgb: Long,
    val life: Float = 0.5f,
    val sizeRatio: Float = 0.13f,
)

val defaultHotbarSlots: List<ItemType> = listOf(
    ItemType.DIRT,
    ItemType.GRASS_BLOCK,
    ItemType.OAK_TREE,
    ItemType.HAND,
    ItemType.HAND,
    ItemType.HAND,
    ItemType.HAND,
    ItemType.HAND,
    ItemType.HAND,
)

data class Game2DUiState(
    val cells: Map<GridPos, Cell> = emptyMap(),
    val playerX: Int = 1,
    val playerY: Int = 2,
    val playerVisualX: Float = 1f,
    val playerVisualY: Float = 2f,
    val isMoving: Boolean = false,
    val facing: Facing = Facing.UP,
    val swingProgress: Float = 0f,
    val hp: Int = 20,
    val maxHp: Int = 20,
    val hunger: Int = 20,
    val maxHunger: Int = 20,
    val level: Int = 1,
    val xp: Int = 0,
    val xpToNext: Int = 40,
    val isDay: Boolean = true,
    val soundEnabled: Boolean = true,
    val zoom: Float = 0.85f,
    val selectedItem: ItemType = ItemType.HAND,
    val selectedHotbarIndex: Int = 0,
    val hotbarSlots: List<ItemType> = defaultHotbarSlots,
    val inventory: Map<ItemType, Int> = emptyMap(),
    val targetPos: GridPos = GridPos(1, 1),
    val floatingTexts: List<FloatingText> = emptyList(),
    val particles: List<BlockParticle> = emptyList(),
    val cameraOffsetX: Float = 1f,
    val cameraOffsetY: Float = 1.15f,
    val tickTime: Float = 0f,
)
