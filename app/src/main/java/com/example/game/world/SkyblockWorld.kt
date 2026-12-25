package com.example.game.world

import com.example.game.data.BlockType
import com.example.game.data.ItemStack
import com.example.game.data.ItemType
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

data class BlockPos(val x: Int, val y: Int, val z: Int)

data class RaycastHit(
    val blockPos: BlockPos,
    val adjacentPos: BlockPos,
    val blockType: BlockType,
    val distance: Float,
)

/**
 * Stores the entire Skyblock voxel world, chests, liquid sources, saplings,
 * cobblestone generator simulation, oak tree growth, and JSON serialization.
 */
class SkyblockWorld {
    // Packed (x,y,z) -> BlockType.id
    val blocks = HashMap<Long, Int>()
    // Water / Lava source markers (so breaking ice creates a source, etc.)
    val liquidSources = HashSet<Long>()
    // Chest contents mapped by packed BlockPos
    val chests = HashMap<Long, MutableList<ItemStack>>()
    // Growing saplings mapped by packed BlockPos -> elapsed seconds
    val saplings = HashMap<Long, Float>()

    @Volatile
    var meshVersion: Int = 1
        private set

    val spawnPoint = Triple(0.5f, 1.05f, 0.5f)

    private val liquidTickInterval = 0.45f
    private var liquidTimer = 0f
    private val cobbleTickInterval = 0.85f
    private var cobbleTimer = 0f

    fun pack(x: Int, y: Int, z: Int): Long {
        val lx = (x + 512).toLong() and 0x3FFL
        val ly = (y + 128).toLong() and 0xFFL
        val lz = (z + 512).toLong() and 0x3FFL
        return (lx shl 18) or (ly shl 10) or lz
    }

    fun unpack(key: Long): BlockPos {
        val x = ((key ushr 18) and 0x3FFL).toInt() - 512
        val y = ((key ushr 10) and 0xFFL).toInt() - 128
        val z = (key and 0x3FFL).toInt() - 512
        return BlockPos(x, y, z)
    }

    fun getBlock(x: Int, y: Int, z: Int): BlockType {
        val id = blocks[pack(x, y, z)] ?: return BlockType.AIR
        return BlockType.fromId(id)
    }

    fun setBlock(x: Int, y: Int, z: Int, type: BlockType, isLiquidSource: Boolean = false) {
        val key = pack(x, y, z)
        if (type == BlockType.AIR) {
            blocks.remove(key)
            liquidSources.remove(key)
            chests.remove(key)
            saplings.remove(key)
        } else {
            blocks[key] = type.id
            if (type.isLiquid && isLiquidSource) {
                liquidSources.add(key)
            } else {
                liquidSources.remove(key)
            }
            if (type == BlockType.SAPLING) {
                saplings[key] = 0f
            } else {
                saplings.remove(key)
            }
            if (type != BlockType.CHEST) {
                chests.remove(key)
            } else if (!chests.containsKey(key)) {
                chests[key] = mutableListOf()
            }
        }
        meshVersion++
    }

    fun getChestItems(pos: BlockPos): MutableList<ItemStack> {
        val key = pack(pos.x, pos.y, pos.z)
        return chests.getOrPut(key) { mutableListOf() }
    }

    fun generateDefaultWorld() {
        blocks.clear()
        liquidSources.clear()
        chests.clear()
        saplings.clear()

        // Main L-shaped Skyblock Island:
        // Arm 1: x in -3..2, z in -1..1 (6x3)
        // Arm 2: x in -3..-1, z in 2..4 (3x3)
        for (x in -3..2) {
            for (z in -1..1) {
                setBlockRaw(x, 0, z, BlockType.GRASS)
                setBlockRaw(x, -1, z, BlockType.DIRT)
                setBlockRaw(x, -2, z, BlockType.DIRT)
            }
        }
        for (x in -3..-1) {
            for (z in 2..4) {
                setBlockRaw(x, 0, z, BlockType.GRASS)
                setBlockRaw(x, -1, z, BlockType.DIRT)
                setBlockRaw(x, -2, z, BlockType.DIRT)
            }
        }
        // Bedrock spawn marker beneath center
        setBlockRaw(0, -2, 0, BlockType.BEDROCK)
        // Bonus starter stone & coal ore tucked underneath for discovery
        setBlockRaw(-2, -2, 2, BlockType.COAL_ORE)
        setBlockRaw(-2, -2, 3, BlockType.STONE)

        // Starter Oak Tree at (-2, 1, 3)
        growOakTree(-2, 1, 3, markDirty = false)

        // Starter Chest at (2, 1, 0)
        setBlockRaw(2, 1, 0, BlockType.CHEST)
        chests[pack(2, 1, 0)] = mutableListOf(
            ItemStack(ItemType.LAVA_BUCKET, 1),
            ItemStack(ItemType.ICE, 1),
            ItemStack(ItemType.SAPLING, 2),
            ItemStack(ItemType.WHEAT_SEEDS, 2),
            ItemStack(ItemType.SUGAR_CANE, 2),
            ItemStack(ItemType.APPLE, 3),
        )

        // Distant Desert Sand Island (~13 blocks away along +X)
        for (x in 15..17) {
            for (z in -1..1) {
                setBlockRaw(x, 0, z, BlockType.SAND)
                setBlockRaw(x, -1, z, BlockType.SAND)
                setBlockRaw(x, -2, z, BlockType.STONE)
            }
        }
        // Hidden Iron & Diamond ores inside the bottom of the Sand Island
        setBlockRaw(16, -2, 0, BlockType.DIAMOND_ORE)
        setBlockRaw(15, -2, 1, BlockType.IRON_ORE)
        setBlockRaw(17, -2, -1, BlockType.COAL_ORE)

        // Cactus on Sand Island
        setBlockRaw(17, 1, 1, BlockType.CACTUS)
        setBlockRaw(17, 2, 1, BlockType.CACTUS)

        // Sugar Cane on Sand Island edge
        setBlockRaw(15, 1, -1, BlockType.SUGAR_CANE)

        // Reward Chest on Sand Island
        setBlockRaw(16, 1, 0, BlockType.CHEST)
        chests[pack(16, 1, 0)] = mutableListOf(
            ItemStack(ItemType.IRON_INGOT, 4),
            ItemStack(ItemType.DIAMOND, 2),
            ItemStack(ItemType.COAL, 6),
            ItemStack(ItemType.APPLE, 4),
            ItemStack(ItemType.COBBLESTONE, 12),
        )

        meshVersion++
    }

    private fun setBlockRaw(x: Int, y: Int, z: Int, type: BlockType) {
        blocks[pack(x, y, z)] = type.id
    }

    fun growOakTree(baseX: Int, baseY: Int, baseZ: Int, markDirty: Boolean = true) {
        val trunkHeight = 4
        // Leaves canopy
        for (dy in 2..4) {
            val radius = if (dy == 4) 1 else 2
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (dy < 4 && abs(dx) == radius && abs(dz) == radius && (dx + dz + dy) % 2 == 0) continue
                    val lx = baseX + dx
                    val ly = baseY + dy
                    val lz = baseZ + dz
                    if (getBlock(lx, ly, lz) == BlockType.AIR) {
                        blocks[pack(lx, ly, lz)] = BlockType.OAK_LEAVES.id
                    }
                }
            }
        }
        // Top cross tuft
        setBlockRaw(baseX, baseY + 5, baseZ, BlockType.OAK_LEAVES)
        // Trunk logs
        for (dy in 0 until trunkHeight) {
            blocks[pack(baseX, baseY + dy, baseZ)] = BlockType.OAK_LOG.id
        }
        saplings.remove(pack(baseX, baseY, baseZ))
        if (markDirty) meshVersion++
    }

    /**
     * Ticks saplings, limited liquid spread, and Skyblock Cobblestone Generator.
     * Returns true if a cobblestone generation event occurred (so audio can fizz).
     */
    fun tick(dt: Float): Boolean {
        var generatedCobble = false
        var changed = false

        // 1. Sapling growth (~22 seconds)
        if (saplings.isNotEmpty()) {
            val ready = mutableListOf<Long>()
            val iter = saplings.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                entry.setValue(entry.value + dt)
                if (entry.value >= 22f) {
                    ready.add(entry.key)
                }
            }
            for (key in ready) {
                val pos = unpack(key)
                if (getBlock(pos.x, pos.y, pos.z) == BlockType.SAPLING) {
                    growOakTree(pos.x, pos.y, pos.z, markDirty = false)
                    changed = true
                } else {
                    saplings.remove(key)
                }
            }
        }

        // 2. Cobblestone generator check:
        // Whenever an AIR block touches both WATER and LAVA horizontally, solidify into COBBLESTONE.
        // Also if flowing water and flowing lava directly touch, turn the non-source lava into COBBLESTONE.
        cobbleTimer += dt
        if (cobbleTimer >= cobbleTickInterval) {
            cobbleTimer = 0f
            val toCobble = mutableListOf<BlockPos>()
            val checkedAir = HashSet<Long>()
            val dirs = arrayOf(intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1))

            for ((key, id) in blocks) {
                val type = BlockType.fromId(id)
                if (type != BlockType.LAVA) continue
                val p = unpack(key)
                for (d in dirs) {
                    val nx = p.x + d[0]
                    val ny = p.y + d[1]
                    val nz = p.z + d[2]
                    val nType = getBlock(nx, ny, nz)
                    if (nType == BlockType.WATER) {
                        if (!liquidSources.contains(key)) {
                            toCobble.add(p)
                        }
                    } else if (nType == BlockType.AIR) {
                        val airKey = pack(nx, ny, nz)
                        if (checkedAir.add(airKey) && hasAdjacentType(nx, ny, nz, BlockType.WATER)) {
                            toCobble.add(BlockPos(nx, ny, nz))
                        }
                    }
                }
            }
            for (pos in toCobble) {
                blocks[pack(pos.x, pos.y, pos.z)] = BlockType.COBBLESTONE.id
                liquidSources.remove(pack(pos.x, pos.y, pos.z))
                changed = true
                generatedCobble = true
            }
        }

        // 3. Controlled Water & Lava cellular spread (within radius 3 of sources)
        liquidTimer += dt
        if (liquidTimer >= liquidTickInterval) {
            liquidTimer = 0f
            val spreadOps = mutableListOf<Pair<BlockPos, BlockType>>()
            val dirs = arrayOf(intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1))
            for (sourceKey in liquidSources) {
                val type = BlockType.fromId(blocks[sourceKey] ?: continue)
                if (!type.isLiquid) continue
                val s = unpack(sourceKey)
                val maxDist = if (type == BlockType.WATER) 3 else 2
                // Spread horizontally along supported floor or directly adjacent slots
                for (d in dirs) {
                    for (step in 1..maxDist) {
                        val tx = s.x + d[0] * step
                        val ty = s.y
                        val tz = s.z + d[2] * step
                        val current = getBlock(tx, ty, tz)
                        if (current == type) continue
                        if (current == BlockType.AIR) {
                            // Avoid filling void endlessly; only spread over solid support or within 1 block
                            val below = getBlock(tx, ty - 1, tz)
                            if (step == 1 || below.isSolid) {
                                spreadOps.add(BlockPos(tx, ty, tz) to type)
                            }
                        }
                        break
                    }
                }
                // One step downward if below is air and not too deep
                if (s.y > -8 && getBlock(s.x, s.y - 1, s.z) == BlockType.AIR) {
                    spreadOps.add(BlockPos(s.x, s.y - 1, s.z) to type)
                }
            }
            for ((pos, type) in spreadOps) {
                val k = pack(pos.x, pos.y, pos.z)
                if (!blocks.containsKey(k)) {
                    blocks[k] = type.id
                    changed = true
                }
            }
        }

        if (changed) meshVersion++
        return generatedCobble
    }

    private fun hasAdjacentType(x: Int, y: Int, z: Int, target: BlockType): Boolean {
        return getBlock(x + 1, y, z) == target ||
            getBlock(x - 1, y, z) == target ||
            getBlock(x, y, z + 1) == target ||
            getBlock(x, y, z - 1) == target ||
            getBlock(x, y + 1, z) == target
    }

    /**
     * Exact 3D DDA voxel raycast from origin along normalized direction up to maxDist.
     */
    fun raycast(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float = 5.5f,
    ): RaycastHit? {
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()

        val stepX = if (dx >= 0f) 1 else -1
        val stepY = if (dy >= 0f) 1 else -1
        val stepZ = if (dz >= 0f) 1 else -1

        val tDeltaX = if (dx != 0f) abs(1f / dx) else 1e9f
        val tDeltaY = if (dy != 0f) abs(1f / dy) else 1e9f
        val tDeltaZ = if (dz != 0f) abs(1f / dz) else 1e9f

        var tMaxX = if (dx >= 0f) (x + 1f - ox) * tDeltaX else (ox - x) * tDeltaX
        var tMaxY = if (dy >= 0f) (y + 1f - oy) * tDeltaY else (oy - y) * tDeltaY
        var tMaxZ = if (dz >= 0f) (z + 1f - oz) * tDeltaZ else (oz - z) * tDeltaZ

        var prevX = x
        var prevY = y
        var prevZ = z
        var dist = 0f

        while (dist <= maxDist) {
            val block = getBlock(x, y, z)
            if (block != BlockType.AIR && !block.isLiquid) {
                return RaycastHit(
                    blockPos = BlockPos(x, y, z),
                    adjacentPos = BlockPos(prevX, prevY, prevZ),
                    blockType = block,
                    distance = dist,
                )
            }
            prevX = x; prevY = y; prevZ = z
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX; dist = tMaxX; tMaxX += tDeltaX
                } else {
                    z += stepZ; dist = tMaxZ; tMaxZ += tDeltaZ
                }
            } else {
                if (tMaxY < tMaxZ) {
                    y += stepY; dist = tMaxY; tMaxY += tDeltaY
                } else {
                    z += stepZ; dist = tMaxZ; tMaxZ += tDeltaZ
                }
            }
        }
        return null
    }

    fun isSolidAt(x: Int, y: Int, z: Int): Boolean = getBlock(x, y, z).isSolid

    fun getTopYOfBlock(x: Int, y: Int, z: Int): Float {
        val block = getBlock(x, y, z)
        return if (block.isSlab) y + 0.5f else y + 1.0f
    }

    fun hasNearbyBlock(cx: Float, cy: Float, cz: Float, target: BlockType, radius: Int = 6): Boolean {
        val ix = floor(cx).toInt()
        val iy = floor(cy).toInt()
        val iz = floor(cz).toInt()
        for (dx in -radius..radius) {
            for (dy in -radius..radius) {
                for (dz in -radius..radius) {
                    if (getBlock(ix + dx, iy + dy, iz + dz) == target) return true
                }
            }
        }
        return false
    }

    fun randomLeafDrops(rng: Random = Random.Default): List<ItemStack> {
        val drops = mutableListOf<ItemStack>()
        if (rng.nextFloat() < 0.28f) drops.add(ItemStack(ItemType.SAPLING, 1))
        if (rng.nextFloat() < 0.16f) drops.add(ItemStack(ItemType.APPLE, 1))
        if (rng.nextFloat() < 0.12f) drops.add(ItemStack(ItemType.STICK, 1))
        return drops
    }

    fun toJson(): JSONObject {
        val obj = JSONObject()
        val blockArr = JSONArray()
        for ((key, id) in blocks) {
            val p = unpack(key)
            val entry = JSONArray().put(p.x).put(p.y).put(p.z).put(id)
            if (liquidSources.contains(key)) entry.put(1)
            blockArr.put(entry)
        }
        obj.put("blocks", blockArr)

        val chestArr = JSONArray()
        for ((key, list) in chests) {
            val p = unpack(key)
            val itemsArr = JSONArray()
            for (stack in list) {
                itemsArr.put(JSONObject().put("id", stack.item.id).put("count", stack.count))
            }
            chestArr.put(JSONObject().put("x", p.x).put("y", p.y).put("z", p.z).put("items", itemsArr))
        }
        obj.put("chests", chestArr)

        val sapArr = JSONArray()
        for ((key, timer) in saplings) {
            val p = unpack(key)
            sapArr.put(JSONObject().put("x", p.x).put("y", p.y).put("z", p.z).put("t", timer.toDouble()))
        }
        obj.put("saplings", sapArr)
        return obj
    }

    fun fromJson(obj: JSONObject) {
        blocks.clear()
        liquidSources.clear()
        chests.clear()
        saplings.clear()

        val blockArr = obj.getJSONArray("blocks")
        for (i in 0 until blockArr.length()) {
            val e = blockArr.getJSONArray(i)
            val x = e.getInt(0); val y = e.getInt(1); val z = e.getInt(2); val id = e.getInt(3)
            val k = pack(x, y, z)
            blocks[k] = id
            if (e.length() > 4 && e.getInt(4) == 1) liquidSources.add(k)
        }

        val chestArr = obj.optJSONArray("chests")
        if (chestArr != null) {
            for (i in 0 until chestArr.length()) {
                val c = chestArr.getJSONObject(i)
                val k = pack(c.getInt("x"), c.getInt("y"), c.getInt("z"))
                val list = mutableListOf<ItemStack>()
                val items = c.getJSONArray("items")
                for (j in 0 until items.length()) {
                    val it = items.getJSONObject(j)
                    val type = ItemType.fromId(it.getString("id")) ?: continue
                    list.add(ItemStack(type, it.getInt("count")))
                }
                chests[k] = list
            }
        }

        val sapArr = obj.optJSONArray("saplings")
        if (sapArr != null) {
            for (i in 0 until sapArr.length()) {
                val s = sapArr.getJSONObject(i)
                val k = pack(s.getInt("x"), s.getInt("y"), s.getInt("z"))
                saplings[k] = s.optDouble("t", 0.0).toFloat()
            }
        }
        meshVersion++
    }
}
