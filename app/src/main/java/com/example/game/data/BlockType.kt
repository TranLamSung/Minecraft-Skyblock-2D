package com.example.game.data

enum class ToolKind {
    NONE,
    PICKAXE,
    AXE,
}

/**
 * All voxel block types and their physical/rendering metadata.
 * Tile indices refer to the 16x16 grid inside PixelTextureAtlas (256x256).
 */
enum class BlockType(
    val id: Int,
    val displayName: String,
    val hardness: Float,
    val isSolid: Boolean = true,
    val isOpaque: Boolean = true,
    val isLiquid: Boolean = false,
    val isCrossMesh: Boolean = false,
    val isSlab: Boolean = false,
    val isBreakable: Boolean = true,
    val preferredTool: ToolKind = ToolKind.NONE,
    val particleColor: Int = 0xFF888888.toInt(),
    val tileTop: Int = 0,
    val tileBottom: Int = 0,
    val tileSide: Int = 0,
    val tileFront: Int = -1,
    val lightGlow: Float = 0f,
) {
    AIR(
        id = 0, displayName = "Không khí", hardness = 0f,
        isSolid = false, isOpaque = false, isBreakable = false,
    ),
    GRASS(
        id = 1, displayName = "Cỏ", hardness = 0.6f,
        particleColor = 0xFF5EAA3E.toInt(),
        tileTop = 0, tileBottom = 2, tileSide = 1,
    ),
    DIRT(
        id = 2, displayName = "Đất", hardness = 0.55f,
        particleColor = 0xFF866043.toInt(),
        tileTop = 2, tileBottom = 2, tileSide = 2,
    ),
    STONE(
        id = 3, displayName = "Đá", hardness = 1.6f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF7D7D7D.toInt(),
        tileTop = 3, tileBottom = 3, tileSide = 3,
    ),
    COBBLESTONE(
        id = 4, displayName = "Đá cuội", hardness = 1.8f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF6F6F6F.toInt(),
        tileTop = 4, tileBottom = 4, tileSide = 4,
    ),
    OAK_LOG(
        id = 5, displayName = "Gỗ sồi", hardness = 1.5f,
        preferredTool = ToolKind.AXE,
        particleColor = 0xFF6E5233.toInt(),
        tileTop = 6, tileBottom = 6, tileSide = 5,
    ),
    OAK_PLANKS(
        id = 6, displayName = "Ván gỗ sồi", hardness = 1.3f,
        preferredTool = ToolKind.AXE,
        particleColor = 0xFFA97F4B.toInt(),
        tileTop = 7, tileBottom = 7, tileSide = 7,
    ),
    OAK_LEAVES(
        id = 7, displayName = "Lá sồi", hardness = 0.25f,
        isOpaque = false,
        particleColor = 0xFF428B32.toInt(),
        tileTop = 8, tileBottom = 8, tileSide = 8,
    ),
    SAND(
        id = 8, displayName = "Cát", hardness = 0.5f,
        particleColor = 0xFFDACB96.toInt(),
        tileTop = 9, tileBottom = 9, tileSide = 9,
    ),
    WATER(
        id = 9, displayName = "Nước", hardness = 100f,
        isSolid = false, isOpaque = false, isLiquid = true, isBreakable = false,
        particleColor = 0xFF2B7CE9.toInt(),
        tileTop = 10, tileBottom = 10, tileSide = 10,
    ),
    LAVA(
        id = 10, displayName = "Dung nham", hardness = 100f,
        isSolid = false, isOpaque = false, isLiquid = true, isBreakable = false,
        particleColor = 0xFFFF681E.toInt(),
        tileTop = 11, tileBottom = 11, tileSide = 11,
        lightGlow = 1.0f,
    ),
    BEDROCK(
        id = 11, displayName = "Đá nền", hardness = 999f,
        isBreakable = false,
        particleColor = 0xFF3A3A3A.toInt(),
        tileTop = 12, tileBottom = 12, tileSide = 12,
    ),
    CHEST(
        id = 12, displayName = "Rương", hardness = 1.4f,
        preferredTool = ToolKind.AXE,
        particleColor = 0xFF9C6931.toInt(),
        tileTop = 13, tileBottom = 13, tileSide = 14, tileFront = 15,
    ),
    CRAFTING_TABLE(
        id = 13, displayName = "Bàn chế tạo", hardness = 1.5f,
        preferredTool = ToolKind.AXE,
        particleColor = 0xFF9A6F3F.toInt(),
        tileTop = 16, tileBottom = 7, tileSide = 17,
    ),
    FURNACE(
        id = 14, displayName = "Lò nung", hardness = 2.0f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF6B6B6B.toInt(),
        tileTop = 18, tileBottom = 18, tileSide = 19, tileFront = 20,
    ),
    COAL_ORE(
        id = 15, displayName = "Quặng than", hardness = 2.0f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF3E3E3E.toInt(),
        tileTop = 21, tileBottom = 21, tileSide = 21,
    ),
    IRON_ORE(
        id = 16, displayName = "Quặng sắt", hardness = 2.3f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFFC29A80.toInt(),
        tileTop = 22, tileBottom = 22, tileSide = 22,
    ),
    DIAMOND_ORE(
        id = 17, displayName = "Quặng kim cương", hardness = 2.8f,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF4EE4EE.toInt(),
        tileTop = 23, tileBottom = 23, tileSide = 23,
    ),
    COBBLE_SLAB(
        id = 18, displayName = "Đá phiến", hardness = 1.2f,
        isOpaque = false, isSlab = true,
        preferredTool = ToolKind.PICKAXE,
        particleColor = 0xFF6F6F6F.toInt(),
        tileTop = 4, tileBottom = 4, tileSide = 4,
    ),
    TORCH(
        id = 19, displayName = "Đuốc", hardness = 0.1f,
        isSolid = false, isOpaque = false, isCrossMesh = true,
        particleColor = 0xFFFFCA3A.toInt(),
        tileTop = 24, tileBottom = 24, tileSide = 24,
        lightGlow = 1.0f,
    ),
    ICE(
        id = 20, displayName = "Khối băng", hardness = 0.5f,
        isOpaque = false,
        particleColor = 0xFF8FD8FF.toInt(),
        tileTop = 25, tileBottom = 25, tileSide = 25,
    ),
    CACTUS(
        id = 21, displayName = "Xương rồng", hardness = 0.45f,
        isOpaque = false,
        particleColor = 0xFF2D7D32.toInt(),
        tileTop = 26, tileBottom = 26, tileSide = 27,
    ),
    SAPLING(
        id = 22, displayName = "Mầm cây", hardness = 0.1f,
        isSolid = false, isOpaque = false, isCrossMesh = true,
        particleColor = 0xFF56A832.toInt(),
        tileTop = 28, tileBottom = 28, tileSide = 28,
    ),
    SUGAR_CANE(
        id = 23, displayName = "Mía", hardness = 0.15f,
        isSolid = false, isOpaque = false, isCrossMesh = true,
        particleColor = 0xFF7ECB4E.toInt(),
        tileTop = 29, tileBottom = 29, tileSide = 29,
    );

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: Int): BlockType = byId[id] ?: AIR
    }
}
