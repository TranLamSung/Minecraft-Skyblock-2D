package com.example.skyblock2d

import android.content.Context
import android.view.KeyEvent
import com.example.game.audio.SoundEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Minimal 2D Skyblock engine strictly limited to:
 * - Đất (DIRT)
 * - Đất cỏ (GRASS / GRASS_BLOCK)
 * - Cây sồi (OAK_TREE)
 * Starting island: 3x3 grass tiles with 1 Oak Tree in the center (1, 1).
 */
class Skyblock2DEngine(context: Context) {

    private val saveFile = File(context.filesDir, "skyblock2d_minimal3_save.json")
    private val sound = SoundEngine()
    private val rng = Random.Default

    private val cells = mutableMapOf<GridPos, Cell>()
    private val inventory = mutableMapOf<ItemType, Int>()
    private val floatingTexts = mutableListOf<FloatingText>()
    private val particles = mutableListOf<BlockParticle>()

    private var playerX = 1
    private var playerY = 2
    private var visualX = 1f
    private var visualY = 2f
    private var isMovingNow = false
    private var facing = Facing.UP
    private var swingProgress = 0f

    private var cameraX = 1f
    private var cameraY = 1.15f

    private var hp = 20
    private var maxHp = 20
    private var hunger = 20
    private var maxHunger = 20
    private var level = 1
    private var xp = 0

    private var isDay = true
    private var soundEnabled = true
    private var zoom = 0.85f
    private var selectedItem = ItemType.DIRT
    private var selectedHotbarIndex = 0
    private val hotbarSlots = defaultHotbarSlots.toMutableList()
    @Volatile private var joyX = 0f
    @Volatile private var joyY = 0f

    private var nextTextId = 1
    private var nextParticleId = 1
    private var tickTime = 0f
    private var autoSaveTimer = 0f

    private val _state = MutableStateFlow(Game2DUiState())
    val state: StateFlow<Game2DUiState> = _state.asStateFlow()

    init {
        if (!loadGame()) {
            resetWorld(silent = true)
        } else {
            emitState()
        }
    }

    fun resetWorld(silent: Boolean = false) {
        cells.clear()
        inventory.clear()
        floatingTexts.clear()
        particles.clear()

        // Clean 3x3 grass island with 1 Oak Tree right in the center (1, 1)
        for (y in 0..2) {
            for (x in 0..2) {
                cells[GridPos(x, y)] = Cell(tile = TileType.GRASS)
            }
        }
        cells[GridPos(1, 1)] = Cell(
            tile = TileType.GRASS,
            structure = StructureType.OAK_TREE,
            hp = StructureType.OAK_TREE.baseHp,
            maxHp = StructureType.OAK_TREE.baseHp,
        )

        // Start empty so slots stay clean until breaking blocks
        playerX = 1
        playerY = 2
        visualX = 1f
        visualY = 2f
        isMovingNow = false
        facing = Facing.UP
        cameraX = 1f
        cameraY = 1.15f

        hp = 20
        maxHp = 20
        hunger = 20
        maxHunger = 20
        level = 1
        xp = 0
        isDay = true
        selectedHotbarIndex = 0
        hotbarSlots.clear()
        hotbarSlots.addAll(defaultHotbarSlots)
        selectedItem = hotbarSlots[0]

        saveGame(silent = true)
        if (!silent) {
            sound.playCraft()
            spawnText("Đảo mới!", playerX.toFloat(), playerY - 0.6f, 0xFF7FE33B)
        }
        emitState()
    }

    fun stepFrame(dt: Float) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        tickTime += clampedDt

        // Smooth joystick movement with axis-separated collision
        val joyMag = sqrt(joyX * joyX + joyY * joyY)
        if (joyMag > 0.14f) {
            isMovingNow = true
            val speed = 4.15f * joyMag.coerceIn(0f, 1f)
            val vx = (joyX / joyMag) * speed
            val vy = (-joyY / joyMag) * speed
            facing = if (abs(joyX) >= abs(joyY)) {
                if (joyX > 0f) Facing.RIGHT else Facing.LEFT
            } else {
                if (joyY > 0f) Facing.UP else Facing.DOWN
            }
            val nextX = visualX + vx * clampedDt
            if (canStandAt(nextX, visualY)) visualX = nextX
            val nextY = visualY + vy * clampedDt
            if (canStandAt(visualX, nextY)) visualY = nextY
            playerX = floor(visualX + 0.5f).toInt()
            playerY = floor(visualY + 0.5f).toInt()
        } else {
            isMovingNow = false
            visualX += (playerX.toFloat() - visualX) * (clampedDt * 8f).coerceAtMost(1f)
            visualY += (playerY.toFloat() - visualY) * (clampedDt * 8f).coerceAtMost(1f)
        }

        cameraX += (visualX - cameraX) * (clampedDt * 11f).coerceAtMost(1f)
        cameraY += ((visualY - 0.3f) - cameraY) * (clampedDt * 11f).coerceAtMost(1f)

        if (swingProgress > 0f) {
            swingProgress = (swingProgress - clampedDt * 5.2f).coerceAtLeast(0f)
        }

        if (floatingTexts.isNotEmpty()) {
            val iter = floatingTexts.listIterator()
            while (iter.hasNext()) {
                val ft = iter.next()
                val nextLife = ft.life - clampedDt * 0.9f
                if (nextLife <= 0f) iter.remove()
                else iter.set(ft.copy(y = ft.y - clampedDt * 0.9f, life = nextLife))
            }
        }

        if (particles.isNotEmpty()) {
            val pIter = particles.listIterator()
            while (pIter.hasNext()) {
                val p = pIter.next()
                val nextLife = p.life - clampedDt
                if (nextLife <= 0f) pIter.remove()
                else pIter.set(
                    p.copy(
                        x = p.x + p.vx * clampedDt,
                        y = p.y + p.vy * clampedDt,
                        vy = p.vy + 4.2f * clampedDt,
                        life = nextLife,
                    )
                )
            }
        }

        autoSaveTimer += clampedDt
        if (autoSaveTimer >= 12f) {
            autoSaveTimer = 0f
            saveGame(silent = true)
        }

        emitState()
    }

    private fun canStandAt(wx: Float, wy: Float): Boolean {
        val margin = 0.24f
        val checks = listOf(
            wx - margin to wy - margin,
            wx + margin to wy - margin,
            wx - margin to wy + margin,
            wx + margin to wy + margin,
        )
        for ((cx, cy) in checks) {
            val gx = floor(cx + 0.5f).toInt()
            val gy = floor(cy + 0.5f).toInt()
            val cell = cells[GridPos(gx, gy)] ?: return false
            if (!cell.tile.isSolid || cell.structure.isSolidForWalk) return false
        }
        return true
    }

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun move(dir: Facing) {
        facing = dir
        val nx = playerX + dir.dx
        val ny = playerY + dir.dy
        val destCell = cells[GridPos(nx, ny)]
        if (destCell != null && destCell.tile.isSolid && !destCell.structure.isSolidForWalk) {
            playerX = nx
            playerY = ny
            visualX = nx.toFloat()
            visualY = ny.toFloat()
            sound.playJump()
        }
        emitState()
    }

    fun selectHotbarSlot(index: Int) {
        if (index !in 0..8) return
        selectedHotbarIndex = index
        selectedItem = hotbarSlots.getOrElse(index) { ItemType.HAND }
        emitState()
    }

    fun equipItem(item: ItemType) {
        val existing = hotbarSlots.indexOf(item)
        if (existing >= 0) {
            selectedHotbarIndex = existing
        } else {
            hotbarSlots[selectedHotbarIndex] = item
        }
        selectedItem = item
        emitState()
    }

    fun tapGridTile(gx: Int, gy: Int) {
        val dx = gx - playerX
        val dy = gy - playerY
        if (dx == 0 && dy == 0) return
        facing = if (abs(dx) >= abs(dy)) {
            if (dx > 0) Facing.RIGHT else Facing.LEFT
        } else {
            if (dy > 0) Facing.DOWN else Facing.UP
        }
        emitState()
    }

    fun onKeyInput(keyCode: Int, isDown: Boolean) {
        if (!isDown) return
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> move(Facing.UP)
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> move(Facing.DOWN)
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> move(Facing.LEFT)
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> move(Facing.RIGHT)
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> performMineOrAttack()
        }
    }

    fun respawnMainIsland() {
        playerX = 1
        playerY = 2
        visualX = 1f
        visualY = 2f
        facing = Facing.UP
        if (cells[GridPos(1, 2)]?.tile?.isSolid != true) {
            cells[GridPos(1, 2)] = Cell(tile = TileType.GRASS)
        }
        emitState()
    }

    /**
     * Đập button: breaks Cây sồi -> Đất cỏ -> Đất properly (removes broken tile instead of infinite mining).
     */
    fun performMineOrAttack() {
        swingProgress = 1.0f
        val target = getTargetPos()
        val cell = cells[target] ?: return

        // 1. Break Oak Tree if present
        if (cell.structure == StructureType.OAK_TREE) {
            val maxHp = if (cell.maxHp > 0) cell.maxHp else StructureType.OAK_TREE.baseHp
            val curHp = if (cell.hp > 0) cell.hp else maxHp
            val nextHp = curHp - 1
            spawnBurst(target.x.toFloat(), target.y.toFloat(), 0xFF6BB342, if (nextHp <= 0) 9 else 4)
            if (nextHp <= 0) {
                cells[target] = cell.copy(structure = StructureType.NONE, hp = 0, maxHp = 0)
                addItem(ItemType.OAK_TREE, 1)
                gainXp(8)
                sound.playBreak()
                spawnText("+1 Cây sồi", target.x.toFloat(), target.y - 0.35f, 0xFF8CFF52)
            } else {
                cells[target] = cell.copy(hp = nextHp, maxHp = maxHp)
                sound.playDig()
            }
            emitState()
            return
        }

        // 2. Break Grass or Dirt tile (prevent mining directly underneath feet or last remaining tile)
        if (cell.tile == TileType.VOID || (target.x == playerX && target.y == playerY)) {
            sound.playDig()
            return
        }
        val solidCount = cells.values.count { it.tile.isSolid }
        if (solidCount <= 1) {
            sound.playDig()
            return
        }

        when (cell.tile) {
            TileType.GRASS -> {
                cells[target] = Cell(tile = TileType.VOID)
                addItem(ItemType.GRASS_BLOCK, 1)
                gainXp(3)
                sound.playBreak()
                spawnBurst(target.x.toFloat(), target.y.toFloat(), 0xFF5FA642, 7)
                spawnText("+1 Đất cỏ", target.x.toFloat(), target.y - 0.35f, 0xFF8CFF52)
            }
            TileType.DIRT -> {
                cells[target] = Cell(tile = TileType.VOID)
                addItem(ItemType.DIRT, 1)
                gainXp(2)
                sound.playBreak()
                spawnBurst(target.x.toFloat(), target.y.toFloat(), 0xFF8B5D38, 7)
                spawnText("+1 Đất", target.x.toFloat(), target.y - 0.35f, 0xFFD8A878)
            }
            TileType.VOID -> {}
        }
        emitState()
    }

    /**
     * Đặt đồ button: places Đất / Đất cỏ onto VOID, or Cây sồi onto Grass / Dirt.
     */
    fun performPlaceOrUse() {
        val target = getTargetPos()
        val cell = cells[target]
        val have = inventory[selectedItem] ?: 0
        if (selectedItem == ItemType.HAND || have <= 0) return

        val placeTile = selectedItem.placeTile
        if (placeTile != null) {
            if (cell == null || cell.tile == TileType.VOID) {
                cells[target] = Cell(tile = placeTile)
                removeItem(selectedItem, 1)
                gainXp(2)
                sound.playPlace()
                spawnText("+1 ${selectedItem.displayName}", target.x.toFloat(), target.y - 0.35f, 0xFFFFFFFF)
                emitState()
            }
            return
        }

        val placeStruct = selectedItem.placeStructure
        if (placeStruct == StructureType.OAK_TREE) {
            if (cell != null && cell.tile.isSolid && cell.structure == StructureType.NONE) {
                cells[target] = cell.copy(
                    structure = StructureType.OAK_TREE,
                    hp = StructureType.OAK_TREE.baseHp,
                    maxHp = StructureType.OAK_TREE.baseHp,
                )
                removeItem(ItemType.OAK_TREE, 1)
                gainXp(4)
                sound.playPlace()
                spawnBurst(target.x.toFloat(), target.y.toFloat(), 0xFF6BB342, 6)
                emitState()
            }
        }
    }

    private fun gainXp(amount: Int) {
        xp += amount
        var needed = xpNeeded(level)
        while (xp >= needed) {
            xp -= needed
            level++
            needed = xpNeeded(level)
        }
    }

    private fun xpNeeded(lvl: Int): Int = 40 + (lvl - 1) * 35

    private fun addItem(item: ItemType, amount: Int) {
        if (amount <= 0 || item == ItemType.HAND) return
        inventory[item] = (inventory[item] ?: 0) + amount
    }

    private fun removeItem(item: ItemType, amount: Int) {
        val next = ((inventory[item] ?: 0) - amount).coerceAtLeast(0)
        if (next == 0) inventory.remove(item) else inventory[item] = next
    }

    private fun spawnText(text: String, x: Float, y: Float, colorArgb: Long) {
        floatingTexts.add(FloatingText(nextTextId++, text, x, y, colorArgb, 1.0f))
    }

    private fun spawnBurst(gx: Float, gy: Float, colorArgb: Long, count: Int) {
        repeat(count) {
            particles.add(
                BlockParticle(
                    id = nextParticleId++,
                    x = gx + 0.5f + (rng.nextFloat() - 0.5f) * 0.4f,
                    y = gy + 0.5f + (rng.nextFloat() - 0.5f) * 0.4f,
                    vx = (rng.nextFloat() - 0.5f) * 2.2f,
                    vy = -1.1f - rng.nextFloat() * 1.3f,
                    colorArgb = colorArgb,
                    life = 0.4f + rng.nextFloat() * 0.2f,
                    sizeRatio = 0.11f + rng.nextFloat() * 0.05f,
                )
            )
        }
    }

    private fun getTargetPos(): GridPos = GridPos(playerX + facing.dx, playerY + facing.dy)

    private fun emitState() {
        _state.value = Game2DUiState(
            cells = cells.toMap(),
            playerX = playerX,
            playerY = playerY,
            playerVisualX = visualX,
            playerVisualY = visualY,
            isMoving = isMovingNow,
            facing = facing,
            swingProgress = swingProgress,
            hp = hp,
            maxHp = maxHp,
            hunger = hunger,
            maxHunger = maxHunger,
            level = level,
            xp = xp,
            xpToNext = xpNeeded(level),
            isDay = isDay,
            soundEnabled = soundEnabled,
            zoom = zoom,
            selectedItem = selectedItem,
            selectedHotbarIndex = selectedHotbarIndex,
            hotbarSlots = hotbarSlots.toList(),
            inventory = inventory.toMap(),
            targetPos = getTargetPos(),
            floatingTexts = floatingTexts.toList(),
            particles = particles.toList(),
            cameraOffsetX = cameraX,
            cameraOffsetY = cameraY,
            tickTime = tickTime,
        )
    }

    fun saveGame(silent: Boolean = false) {
        try {
            val root = JSONObject()
            root.put("px", playerX)
            root.put("py", playerY)
            root.put("facing", facing.name)
            root.put("hp", hp)
            root.put("hunger", hunger)
            root.put("level", level)
            root.put("xp", xp)
            root.put("selectedHotbarIndex", selectedHotbarIndex)

            val hbArr = JSONArray()
            hotbarSlots.forEach { hbArr.put(it.id) }
            root.put("hotbarSlots", hbArr)

            val invObj = JSONObject()
            for ((item, count) in inventory) invObj.put(item.id, count)
            root.put("inventory", invObj)

            val cellArr = JSONArray()
            for ((pos, c) in cells) {
                if (c.tile == TileType.VOID && c.structure == StructureType.NONE) continue
                cellArr.put(
                    JSONObject()
                        .put("x", pos.x)
                        .put("y", pos.y)
                        .put("t", c.tile.id)
                        .put("s", c.structure.id)
                        .put("hp", c.hp)
                        .put("mhp", c.maxHp)
                )
            }
            root.put("cells", cellArr)
            saveFile.writeText(root.toString())
        } catch (_: Exception) {
            // ignore storage errors
        }
    }

    private fun loadGame(): Boolean {
        if (!saveFile.exists()) return false
        return try {
            val root = JSONObject(saveFile.readText())
            playerX = root.optInt("px", 1)
            playerY = root.optInt("py", 2)
            facing = runCatching { Facing.valueOf(root.optString("facing", "UP")) }.getOrDefault(Facing.UP)
            hp = root.optInt("hp", 20)
            hunger = root.optInt("hunger", 20)
            level = root.optInt("level", 1)
            xp = root.optInt("xp", 0)
            selectedHotbarIndex = root.optInt("selectedHotbarIndex", 0).coerceIn(0, 8)
            val hbArr = root.optJSONArray("hotbarSlots")
            if (hbArr != null && hbArr.length() == 9) {
                for (i in 0 until 9) {
                    hotbarSlots[i] = ItemType.fromId(hbArr.optString(i, defaultHotbarSlots[i].id)) ?: defaultHotbarSlots[i]
                }
            }
            selectedItem = hotbarSlots.getOrElse(selectedHotbarIndex) { ItemType.HAND }

            inventory.clear()
            root.optJSONObject("inventory")?.let { invObj ->
                val keys = invObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val item = ItemType.fromId(k) ?: continue
                    val v = invObj.optInt(k, 0)
                    if (v > 0 && item != ItemType.HAND) inventory[item] = v
                }
            }

            cells.clear()
            root.optJSONArray("cells")?.let { cellArr ->
                for (i in 0 until cellArr.length()) {
                    val o = cellArr.getJSONObject(i)
                    val pos = GridPos(o.getInt("x"), o.getInt("y"))
                    val t = TileType.fromId(o.optString("t", "grass"))
                    val s = StructureType.fromId(o.optString("s", "none"))
                    if (t != TileType.VOID || s != StructureType.NONE) {
                        cells[pos] = Cell(tile = t, structure = s, hp = o.optInt("hp", 0), maxHp = o.optInt("mhp", 0))
                    }
                }
            }
            if (cells.isEmpty()) return false
            visualX = playerX.toFloat()
            visualY = playerY.toFloat()
            cameraX = playerX.toFloat()
            cameraY = playerY.toFloat() - 0.3f
            true
        } catch (_: Exception) {
            false
        }
    }

    fun release() {
        saveGame(silent = true)
        sound.release()
    }
}
