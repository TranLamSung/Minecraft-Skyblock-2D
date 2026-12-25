package com.example.game.data

/**
 * Every collectible item, block-item, tool, and food inside the game.
 */
enum class ItemType(
    val id: String,
    val displayName: String,
    val maxStack: Int = 64,
    val blockType: BlockType? = null,
    val toolKind: ToolKind = ToolKind.NONE,
    val miningMultiplier: Float = 1f,
    val toolTier: Int = 0,
    val foodRestore: Int = 0,
    val healRestore: Int = 0,
    val category: String = "Khối",
) {
    // Blocks
    GRASS("grass", "Cỏ", blockType = BlockType.GRASS),
    DIRT("dirt", "Đất", blockType = BlockType.DIRT),
    STONE("stone", "Đá", blockType = BlockType.STONE),
    COBBLESTONE("cobblestone", "Đá cuội", blockType = BlockType.COBBLESTONE),
    OAK_LOG("oak_log", "Gỗ sồi", blockType = BlockType.OAK_LOG),
    OAK_PLANKS("oak_planks", "Ván gỗ sồi", blockType = BlockType.OAK_PLANKS),
    OAK_LEAVES("oak_leaves", "Lá sồi", blockType = BlockType.OAK_LEAVES),
    SAND("sand", "Cát", blockType = BlockType.SAND),
    CHEST("chest", "Rương", blockType = BlockType.CHEST),
    CRAFTING_TABLE("crafting_table", "Bàn chế tạo", blockType = BlockType.CRAFTING_TABLE),
    FURNACE("furnace", "Lò nung", blockType = BlockType.FURNACE),
    COAL_ORE("coal_ore", "Quặng than", blockType = BlockType.COAL_ORE),
    IRON_ORE("iron_ore", "Quặng sắt", blockType = BlockType.IRON_ORE),
    DIAMOND_ORE("diamond_ore", "Quặng kim cương", blockType = BlockType.DIAMOND_ORE),
    COBBLE_SLAB("cobble_slab", "Đá phiến", blockType = BlockType.COBBLE_SLAB),
    TORCH("torch", "Đuốc", blockType = BlockType.TORCH),
    ICE("ice", "Khối băng", blockType = BlockType.ICE),
    CACTUS("cactus", "Xương rồng", blockType = BlockType.CACTUS),
    SAPLING("sapling", "Mầm cây", blockType = BlockType.SAPLING, category = "Cây"),
    SUGAR_CANE("sugar_cane", "Mía", blockType = BlockType.SUGAR_CANE, category = "Cây"),

    // Tools
    WOOD_PICKAXE("wood_pickaxe", "Cúp gỗ", maxStack = 1, toolKind = ToolKind.PICKAXE, miningMultiplier = 2.2f, toolTier = 1, category = "Công cụ"),
    STONE_PICKAXE("stone_pickaxe", "Cúp đá", maxStack = 1, toolKind = ToolKind.PICKAXE, miningMultiplier = 3.6f, toolTier = 2, category = "Công cụ"),
    IRON_PICKAXE("iron_pickaxe", "Cúp sắt", maxStack = 1, toolKind = ToolKind.PICKAXE, miningMultiplier = 5.5f, toolTier = 3, category = "Công cụ"),
    WOOD_AXE("wood_axe", "Rìu gỗ", maxStack = 1, toolKind = ToolKind.AXE, miningMultiplier = 2.3f, toolTier = 1, category = "Công cụ"),
    STONE_AXE("stone_axe", "Rìu đá", maxStack = 1, toolKind = ToolKind.AXE, miningMultiplier = 3.8f, toolTier = 2, category = "Công cụ"),

    // Resources & Buckets
    STICK("stick", "Que gỗ", category = "Nguyên liệu"),
    COAL("coal", "Than", category = "Nguyên liệu"),
    IRON_INGOT("iron_ingot", "Thỏi sắt", category = "Nguyên liệu"),
    DIAMOND("diamond", "Kim cương", category = "Nguyên liệu"),
    BUCKET("bucket", "Xô sắt", maxStack = 16, category = "Dụng cụ"),
    LAVA_BUCKET("lava_bucket", "Xô dung nham", maxStack = 1, category = "Dụng cụ"),
    WATER_BUCKET("water_bucket", "Xô nước", maxStack = 1, category = "Dụng cụ"),

    // Food & Seeds
    APPLE("apple", "Táo", foodRestore = 5, healRestore = 3, category = "Thức ăn"),
    WHEAT_SEEDS("wheat_seeds", "Hạt giống", category = "Cây");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): ItemType? = byId[id]
        fun fromBlock(block: BlockType): ItemType? = when (block) {
            BlockType.GRASS -> DIRT
            BlockType.DIRT -> DIRT
            BlockType.STONE -> COBBLESTONE
            BlockType.COBBLESTONE -> COBBLESTONE
            BlockType.OAK_LOG -> OAK_LOG
            BlockType.OAK_PLANKS -> OAK_PLANKS
            BlockType.OAK_LEAVES -> null // handled by special leaf drop logic
            BlockType.SAND -> SAND
            BlockType.CHEST -> CHEST
            BlockType.CRAFTING_TABLE -> CRAFTING_TABLE
            BlockType.FURNACE -> FURNACE
            BlockType.COAL_ORE -> COAL
            BlockType.IRON_ORE -> IRON_ORE
            BlockType.DIAMOND_ORE -> DIAMOND
            BlockType.COBBLE_SLAB -> COBBLE_SLAB
            BlockType.TORCH -> TORCH
            BlockType.ICE -> null // melts to water source!
            BlockType.CACTUS -> CACTUS
            BlockType.SAPLING -> SAPLING
            BlockType.SUGAR_CANE -> SUGAR_CANE
            else -> null
        }
    }
}

data class ItemStack(
    val item: ItemType,
    val count: Int,
)

data class Recipe(
    val id: String,
    val output: ItemType,
    val outputCount: Int,
    val ingredients: List<Pair<ItemType, Int>>,
    val requiresTable: Boolean = false,
    val requiresFurnace: Boolean = false,
)

object CraftingRecipes {
    val all: List<Recipe> = listOf(
        Recipe("planks", ItemType.OAK_PLANKS, 4, listOf(ItemType.OAK_LOG to 1)),
        Recipe("stick", ItemType.STICK, 4, listOf(ItemType.OAK_PLANKS to 2)),
        Recipe("crafting_table", ItemType.CRAFTING_TABLE, 1, listOf(ItemType.OAK_PLANKS to 4)),
        Recipe("torch", ItemType.TORCH, 4, listOf(ItemType.COAL to 1, ItemType.STICK to 1)),
        Recipe("torch_charcoal", ItemType.TORCH, 4, listOf(ItemType.OAK_LOG to 1, ItemType.STICK to 1)),
        Recipe("wood_pickaxe", ItemType.WOOD_PICKAXE, 1, listOf(ItemType.OAK_PLANKS to 3, ItemType.STICK to 2), requiresTable = true),
        Recipe("wood_axe", ItemType.WOOD_AXE, 1, listOf(ItemType.OAK_PLANKS to 3, ItemType.STICK to 2), requiresTable = true),
        Recipe("stone_pickaxe", ItemType.STONE_PICKAXE, 1, listOf(ItemType.COBBLESTONE to 3, ItemType.STICK to 2), requiresTable = true),
        Recipe("stone_axe", ItemType.STONE_AXE, 1, listOf(ItemType.COBBLESTONE to 3, ItemType.STICK to 2), requiresTable = true),
        Recipe("iron_pickaxe", ItemType.IRON_PICKAXE, 1, listOf(ItemType.IRON_INGOT to 3, ItemType.STICK to 2), requiresTable = true),
        Recipe("furnace", ItemType.FURNACE, 1, listOf(ItemType.COBBLESTONE to 8), requiresTable = true),
        Recipe("cobble_slab", ItemType.COBBLE_SLAB, 6, listOf(ItemType.COBBLESTONE to 3)),
        Recipe("chest", ItemType.CHEST, 1, listOf(ItemType.OAK_PLANKS to 8), requiresTable = true),
        Recipe("bucket", ItemType.BUCKET, 1, listOf(ItemType.IRON_INGOT to 3), requiresTable = true),
        Recipe("smelt_iron", ItemType.IRON_INGOT, 1, listOf(ItemType.IRON_ORE to 1, ItemType.COAL to 1), requiresFurnace = true),
        Recipe("smelt_iron_wood", ItemType.IRON_INGOT, 1, listOf(ItemType.IRON_ORE to 1, ItemType.OAK_PLANKS to 2), requiresFurnace = true),
        Recipe("smelt_stone", ItemType.STONE, 2, listOf(ItemType.COBBLESTONE to 2, ItemType.COAL to 1), requiresFurnace = true),
    )
}
