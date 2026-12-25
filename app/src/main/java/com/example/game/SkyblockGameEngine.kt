package com.example.game

import android.content.Context
import android.view.KeyEvent
import com.example.game.audio.SoundEngine
import com.example.game.data.BlockType
import com.example.game.data.ItemStack
import com.example.game.data.ItemType
import com.example.game.data.Recipe
import com.example.game.data.ToolKind
import com.example.game.graphics.BreakParticle
import com.example.game.graphics.CameraState
import com.example.game.graphics.VoxelGLRenderer
import com.example.game.graphics.VoxelMeshBuilder
import com.example.game.graphics.VoxelMeshData
import com.example.game.graphics.VoxelRenderBridge
import com.example.game.world.BlockPos
import com.example.game.world.RaycastHit
import com.example.game.world.SkyblockWorld
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class GameUiState(
    val isTitleMode: Boolean = true,
    val hasSaveFile: Boolean = false,
    val hp: Int = 20,
    val maxHp: Int = 20,
    val hunger: Int = 20,
    val maxHunger: Int = 20,
    val dayNumber: Int = 1,
    val dayTime: Float = 0.22f,
    val posX: Int = 0,
    val posY: Int = 1,
    val posZ: Int = 0,
    val selectedSlot: Int = 0,
    val inventory: List<ItemStack?> = List(27) { null },
    val isCrouching: Boolean = false,
    val isMining: Boolean = false,
    val miningProgress: Float = 0f,
    val targetBlockName: String? = null,
    val targetIsChest: Boolean = false,
    val holdingFood: Boolean = false,
    val holdingPlaceable: Boolean = false,
    val openChestPos: BlockPos? = null,
    val openChestItems: List<ItemStack> = emptyList(),
    val soundEnabled: Boolean = true,
    val cameraSensitivity: Float = 1.0f,
    val hasCraftingTable: Boolean = false,
    val hasFurnace: Boolean = false,
    val toastMessage: String? = null,
    val toastSeq: Int = 0,
) {
    val heldStack: ItemStack? get() = inventory.getOrNull(selectedSlot)
    val isDaytime: Boolean get() = sin(dayTime * Math.PI * 2.0) >= -0.05
}

/**
 * Core game state, physics, collision, mining, building, crafting, survival,
 * and persistence engine connecting the OpenGL ES thread and Jetpack Compose HUD.
 */
class SkyblockGameEngine(context: Context) : VoxelRenderBridge {

    private val saveFile = File(context.filesDir, "skyblock_save.json")
    private val world = SkyblockWorld()
    private val sound = SoundEngine()
    private val worldLock = Any()

    // Player physics state
    @Volatile private var playerX = 0.5f
    @Volatile private var playerY = 1.05f
    @Volatile private var playerZ = 0.5f
    @Volatile private var velY = 0f
    @Volatile private var yawDeg = 76f // Look toward +X (starter chest & sand island)
    @Volatile private var pitchDeg = -10f
    @Volatile private var onGround = true

    // Input state
    @Volatile private var joyX = 0f
    @Volatile private var joyY = 0f // +1 forward
    @Volatile private var keyForward = false
    @Volatile private var keyBack = false
    @Volatile private var keyLeft = false
    @Volatile private var keyRight = false
    @Volatile private var keyJump = false
    @Volatile private var keyCrouch = false
    @Volatile private var crouchToggle = false
    @Volatile private var jumpRequested = false
    @Volatile private var miningHeld = false

    // Survival & world time
    @Volatile private var hp = 20
    @Volatile private var hunger = 20
    @Volatile private var hungerDrainAccum = 0f
    @Volatile private var regenAccum = 0f
    @Volatile private var dayTime = 0.20f // Sunny morning!
    @Volatile private var dayNumber = 1
    @Volatile private var titleMode = true
    @Volatile private var soundEnabled = true
    @Volatile private var cameraSensitivity = 1.0f

    // Inventory: 0..8 = hotbar, 9..26 = bag
    private val inventory = Array<ItemStack?>(27) { null }
    @Volatile private var selectedSlot = 0

    // Interaction / Mining state
    private var currentHit: RaycastHit? = null
    private var miningTarget: BlockPos? = null
    private var miningProgress = 0f
    private var digSoundTimer = 0f
    private var openChestPos: BlockPos? = null

    // Particles queue pushed from game logic -> GL thread
    private val pendingParticles = ConcurrentLinkedQueue<BreakParticle>()

    // Timers
    private var uiSyncTimer = 0f
    private var autoSaveTimer = 0f
    private var toastSeq = 0
    private var toastMessage: String? = null
    private var toastTimer = 0f

    private val _uiState = MutableStateFlow(GameUiState(hasSaveFile = saveFile.exists()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        world.generateDefaultWorld()
        giveStarterPocketItems()
        pushUiSnapshot()
    }

    private fun giveStarterPocketItems() {
        inventory.fill(null)
        // Give player 1 helpful wood axe? True Skyblock starts empty-handed or with chest items;
        // Let's keep starter chest authentic AND put 2 apples & 1 sapling handy in hotbar?
        // Actually pure Skyblock starts with chest right in front so player sees Chest + Tree immediately!
        // Put 2 apples so the Eat action & food icon shine right away.
        inventory[0] = ItemStack(ItemType.APPLE, 2)
    }

    fun startNewGame() {
        synchronized(worldLock) {
            world.generateDefaultWorld()
            giveStarterPocketItems()
            playerX = world.spawnPoint.first
            playerY = world.spawnPoint.second
            playerZ = world.spawnPoint.third
            velY = 0f
            yawDeg = 76f
            pitchDeg = -10f
            hp = 20
            hunger = 20
            dayTime = 0.20f
            dayNumber = 1
            selectedSlot = 0
            crouchToggle = false
            miningHeld = false
            miningProgress = 0f
            openChestPos = null
            titleMode = false
        }
        saveGame(silent = true)
        showToast("Chào mừng tới Skyblock 3D! Hãy mở rương trước mặt.")
        pushUiSnapshot()
    }

    fun continueGame() {
        if (!loadGame()) {
            startNewGame()
            return
        }
        synchronized(worldLock) {
            titleMode = false
            openChestPos = null
        }
        showToast("Đã tải thế giới đã lưu!")
        pushUiSnapshot()
    }

    fun returnToTitle() {
        saveGame(silent = true)
        synchronized(worldLock) {
            titleMode = true
            miningHeld = false
            openChestPos = null
        }
        pushUiSnapshot()
    }

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun addLookDelta(dx: Float, dy: Float) {
        if (titleMode) return
        val scale = 0.22f * cameraSensitivity
        yawDeg = (yawDeg + dx * scale) % 360f
        pitchDeg = (pitchDeg - dy * scale).coerceIn(-85f, 85f)
    }

    fun onKeyInput(keyCode: Int, isDown: Boolean) {
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> keyForward = isDown
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> keyBack = isDown
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> keyLeft = isDown
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> keyRight = isDown
            KeyEvent.KEYCODE_SPACE -> {
                keyJump = isDown
                if (isDown) jumpRequested = true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> keyCrouch = isDown
        }
    }

    fun triggerJump() {
        jumpRequested = true
    }

    fun toggleCrouch() {
        crouchToggle = !crouchToggle
        pushUiSnapshot()
    }

    fun setMiningHeld(held: Boolean) {
        miningHeld = held
        if (!held) {
            miningProgress = 0f
            miningTarget = null
        }
    }

    fun selectSlot(slot: Int) {
        if (slot in 0..8) {
            selectedSlot = slot
            pushUiSnapshot()
        }
    }

    fun swapSlots(from: Int, to: Int) {
        if (from !in 0..26 || to !in 0..26 || from == to) return
        synchronized(worldLock) {
            val tmp = inventory[from]
            inventory[from] = inventory[to]
            inventory[to] = tmp
        }
        pushUiSnapshot()
    }

    fun toggleSound() {
        soundEnabled = !soundEnabled
        sound.enabled = soundEnabled
        pushUiSnapshot()
    }

    fun setCameraSensitivity(value: Float) {
        cameraSensitivity = value.coerceIn(0.4f, 2.0f)
        pushUiSnapshot()
    }

    fun toggleDayNightQuick() {
        synchronized(worldLock) {
            dayTime = if (_uiState.value.isDaytime) 0.72f else 0.22f
        }
        showToast(if (_uiState.value.isDaytime) "Đã chuyển sang Ban đêm" else "Đã chuyển sang Ban ngày")
        pushUiSnapshot()
    }

    fun respawnToIsland() {
        synchronized(worldLock) {
            playerX = world.spawnPoint.first
            playerY = world.spawnPoint.second
            playerZ = world.spawnPoint.third
            velY = 0f
            onGround = false
        }
        showToast("Đã quay về đảo khởi đầu!")
        pushUiSnapshot()
    }

    fun closeChest() {
        openChestPos = null
        pushUiSnapshot()
    }

    /**
     * Primary right-click / thumb action: Open Chest, Scoop/Pour Bucket, Eat Food, or Place Block.
     */
    fun performPrimaryAction() {
        if (titleMode) return
        synchronized(worldLock) {
            val hit = currentHit
            val held = inventory[selectedSlot]

            // 1. Open Chest if looking at one
            if (hit != null && hit.blockType == BlockType.CHEST) {
                openChestPos = hit.blockPos
                sound.playChest()
                pushUiSnapshot()
                return
            }

            // 2. Empty Bucket scoops Water or Lava (check adjacent or hit)
            if (held?.item == ItemType.BUCKET && hit != null) {
                val adj = hit.adjacentPos
                val adjType = world.getBlock(adj.x, adj.y, adj.z)
                if (adjType == BlockType.WATER || adjType == BlockType.LAVA) {
                    val result = if (adjType == BlockType.WATER) ItemType.WATER_BUCKET else ItemType.LAVA_BUCKET
                    world.setBlock(adj.x, adj.y, adj.z, BlockType.AIR)
                    decrementSlot(selectedSlot)
                    addItemToInventory(result, 1)
                    sound.playPlace()
                    pushUiSnapshot()
                    return
                }
            }

            // 3. Water/Lava Bucket places liquid source
            if (held != null && (held.item == ItemType.LAVA_BUCKET || held.item == ItemType.WATER_BUCKET)) {
                if (hit != null) {
                    val p = hit.adjacentPos
                    if (world.getBlock(p.x, p.y, p.z) == BlockType.AIR && !overlapsPlayer(p)) {
                        val liquid = if (held.item == ItemType.LAVA_BUCKET) BlockType.LAVA else BlockType.WATER
                        world.setBlock(p.x, p.y, p.z, liquid, isLiquidSource = true)
                        inventory[selectedSlot] = ItemStack(ItemType.BUCKET, 1)
                        sound.playPlace()
                        showToast(if (liquid == BlockType.LAVA) "Đã đổ dung nham!" else "Đã đổ nước!")
                        pushUiSnapshot()
                        return
                    }
                }
            }

            // 4. Place Block if holding a block-item
            val blockToPlace = held?.item?.blockType
            if (blockToPlace != null && hit != null) {
                val p = hit.adjacentPos
                val current = world.getBlock(p.x, p.y, p.z)
                if (current == BlockType.AIR || current.isLiquid) {
                    if (blockToPlace.isSolid && overlapsPlayer(p)) {
                        showToast("Không thể đặt block đè lên người!")
                        return
                    }
                    if (blockToPlace == BlockType.SAPLING) {
                        val below = world.getBlock(p.x, p.y - 1, p.z)
                        if (below != BlockType.GRASS && below != BlockType.DIRT) {
                            showToast("Mầm cây chỉ trồng trên đất hoặc cỏ!")
                            return
                        }
                    }
                    if (blockToPlace == BlockType.SUGAR_CANE) {
                        val below = world.getBlock(p.x, p.y - 1, p.z)
                        if (below != BlockType.GRASS && below != BlockType.DIRT && below != BlockType.SAND && below != BlockType.SUGAR_CANE) {
                            showToast("Mía cần trồng trên cát, đất hoặc cỏ!")
                            return
                        }
                    }
                    world.setBlock(p.x, p.y, p.z, blockToPlace)
                    decrementSlot(selectedSlot)
                    sound.playPlace()
                    if (blockToPlace == BlockType.SAPLING) {
                        showToast("Đã trồng mầm cây! Sẽ sớm mọc thành cây.")
                    }
                    pushUiSnapshot()
                    return
                }
            }

            // 5. Eat food if holding food
            if (held != null && held.item.foodRestore > 0) {
                if (hunger < 20 || hp < 20) {
                    hunger = (hunger + held.item.foodRestore).coerceAtMost(20)
                    hp = (hp + held.item.healRestore).coerceAtMost(20)
                    decrementSlot(selectedSlot)
                    sound.playEat()
                    showToast("Đã ăn ${held.item.displayName}! +${held.item.foodRestore} Đói")
                    pushUiSnapshot()
                } else {
                    showToast("Bạn đang no rồi!")
                }
            }
        }
    }

    fun takeFromChest(index: Int) {
        val pos = openChestPos ?: return
        synchronized(worldLock) {
            val items = world.getChestItems(pos)
            if (index !in items.indices) return
            val stack = items[index]
            val added = addItemToInventory(stack.item, stack.count)
            if (added > 0) {
                if (added >= stack.count) items.removeAt(index)
                else items[index] = stack.copy(count = stack.count - added)
                sound.playPickup()
                showToast("+${added} ${stack.item.displayName}")
            } else {
                showToast("Túi đồ đã đầy!")
            }
        }
        pushUiSnapshot()
    }

    fun storeInChest(slotIndex: Int) {
        val pos = openChestPos ?: return
        synchronized(worldLock) {
            val stack = inventory.getOrNull(slotIndex) ?: return
            val items = world.getChestItems(pos)
            val existingIdx = items.indexOfFirst { it.item == stack.item && it.count < it.item.maxStack }
            if (existingIdx >= 0) {
                val cur = items[existingIdx]
                val total = cur.count + stack.count
                val fit = total.coerceAtMost(stack.item.maxStack)
                items[existingIdx] = cur.copy(count = fit)
                val remain = total - fit
                inventory[slotIndex] = if (remain > 0) stack.copy(count = remain) else null
            } else {
                if (items.size >= 18) {
                    showToast("Rương đã đầy!")
                    return
                }
                items.add(stack)
                inventory[slotIndex] = null
            }
            sound.playPlace()
        }
        pushUiSnapshot()
    }

    fun countItem(type: ItemType): Int {
        var total = 0
        for (slot in inventory) {
            if (slot?.item == type) total += slot.count
        }
        return total
    }

    fun canCraft(recipe: Recipe): Boolean {
        val state = _uiState.value
        if (recipe.requiresTable && !state.hasCraftingTable) return false
        if (recipe.requiresFurnace && !state.hasFurnace) return false
        return recipe.ingredients.all { (item, needed) -> countItem(item) >= needed }
    }

    fun craft(recipe: Recipe) {
        synchronized(worldLock) {
            val hasTable = hasItemOrNearbyBlock(ItemType.CRAFTING_TABLE, BlockType.CRAFTING_TABLE)
            val hasFurnace = hasItemOrNearbyBlock(ItemType.FURNACE, BlockType.FURNACE)
            if (recipe.requiresTable && !hasTable) {
                showToast("Cần có Bàn chế tạo (trong túi hoặc đặt gần đây)!")
                return
            }
            if (recipe.requiresFurnace && !hasFurnace) {
                showToast("Cần có Lò nung (trong túi hoặc đặt gần đây)!")
                return
            }
            if (!recipe.ingredients.all { (item, needed) -> countItem(item) >= needed }) {
                showToast("Chưa đủ nguyên liệu!")
                return
            }
            for ((item, needed) in recipe.ingredients) {
                removeItemFromInventory(item, needed)
            }
            addItemToInventory(recipe.output, recipe.outputCount)
            sound.playCraft()
            showToast("Chế tạo +${recipe.outputCount} ${recipe.output.displayName}")
        }
        saveGame(silent = true)
        pushUiSnapshot()
    }

    private fun hasItemOrNearbyBlock(item: ItemType, block: BlockType): Boolean {
        return countItem(item) > 0 || world.hasNearbyBlock(playerX, playerY, playerZ, block, radius = 8)
    }

    private fun addItemToInventory(item: ItemType, count: Int): Int {
        var remain = count
        // 1. Stack onto existing slots
        for (i in inventory.indices) {
            val s = inventory[i]
            if (s != null && s.item == item && s.count < item.maxStack) {
                val add = minOf(remain, item.maxStack - s.count)
                inventory[i] = s.copy(count = s.count + add)
                remain -= add
                if (remain <= 0) return count
            }
        }
        // 2. Empty slots
        for (i in inventory.indices) {
            if (inventory[i] == null) {
                val add = minOf(remain, item.maxStack)
                inventory[i] = ItemStack(item, add)
                remain -= add
                if (remain <= 0) return count
            }
        }
        return count - remain
    }

    private fun removeItemFromInventory(item: ItemType, amount: Int) {
        var remain = amount
        for (i in inventory.indices) {
            val s = inventory[i] ?: continue
            if (s.item == item) {
                if (s.count <= remain) {
                    remain -= s.count
                    inventory[i] = null
                } else {
                    inventory[i] = s.copy(count = s.count - remain)
                    return
                }
                if (remain <= 0) return
            }
        }
    }

    private fun decrementSlot(idx: Int) {
        val s = inventory.getOrNull(idx) ?: return
        inventory[idx] = if (s.count <= 1) null else s.copy(count = s.count - 1)
    }

    // --- VoxelRenderBridge implementation ---

    override fun onFrameStep(dt: Float) {
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }

        // Advance day/night smoothly (full cycle ~ 4 minutes = 240 seconds)
        dayTime += dt / 240f
        if (dayTime >= 1f) {
            dayTime -= 1f
            if (!titleMode) {
                dayNumber++
                showToast("Ngày thứ $dayNumber đã bắt đầu!")
            }
        }

        if (titleMode) return

        synchronized(worldLock) {
            // World tick (saplings, cobblestone generator, water/lava spread)
            if (world.tick(dt)) {
                sound.playFizz()
            }

            // Player movement & AABB physics
            updatePhysics(dt)

            // Update raycast target
            val yawRad = Math.toRadians(yawDeg.toDouble())
            val pitchRad = Math.toRadians(pitchDeg.toDouble())
            val lookX = (cos(pitchRad) * sin(yawRad)).toFloat()
            val lookY = sin(pitchRad).toFloat()
            val lookZ = (-cos(pitchRad) * cos(yawRad)).toFloat()
            val eyeY = playerY + if (isCrouchingActive()) 1.24f else 1.62f
            currentHit = world.raycast(playerX, eyeY, playerZ, lookX, lookY, lookZ, 5.5f)

            // Update mining
            updateMining(dt)

            // Survival hunger & regen
            updateSurvival(dt)
        }

        autoSaveTimer += dt
        if (autoSaveTimer >= 12f) {
            autoSaveTimer = 0f
            saveGame(silent = true)
        }

        uiSyncTimer += dt
        if (uiSyncTimer >= 0.08f) {
            uiSyncTimer = 0f
            pushUiSnapshot()
        }
    }

    private fun isCrouchingActive(): Boolean = crouchToggle || keyCrouch

    private fun updatePhysics(dt: Float) {
        val halfW = 0.28f
        val crouching = isCrouchingActive()
        val playerH = if (crouching) 1.42f else 1.78f

        var moveX = joyX + (if (keyRight) 1f else 0f) - (if (keyLeft) 1f else 0f)
        var moveZ = joyY + (if (keyForward) 1f else 0f) - (if (keyBack) 1f else 0f)
        val mag = kotlin.math.sqrt(moveX * moveX + moveZ * moveZ)
        if (mag > 1f) {
            moveX /= mag
            moveZ /= mag
        }

        val speed = if (crouching) 2.15f else 4.35f
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val forwardX = sin(yawRad).toFloat()
        val forwardZ = (-cos(yawRad)).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()

        val wishX = (forwardX * moveZ + rightX * moveX) * speed * dt
        val wishZ = (forwardZ * moveZ + rightZ * moveX) * speed * dt

        if (mag > 0.1f) {
            hungerDrainAccum += dt * (if (crouching) 0.04f else 0.09f)
        }

        // Move X with AABB & Sneak edge protection
        if (wishX != 0f) {
            val nextX = playerX + wishX
            if (!collidesBox(nextX, playerY, playerZ, halfW, playerH)) {
                if (!crouching || !onGround || hasSupportBelow(nextX, playerY, playerZ, halfW)) {
                    playerX = nextX
                }
            }
        }

        // Move Z with AABB & Sneak edge protection
        if (wishZ != 0f) {
            val nextZ = playerZ + wishZ
            if (!collidesBox(playerX, playerY, nextZ, halfW, playerH)) {
                if (!crouching || !onGround || hasSupportBelow(playerX, playerY, nextZ, halfW)) {
                    playerZ = nextZ
                }
            }
        }

        // Jump
        if ((jumpRequested || keyJump) && onGround) {
            velY = 7.45f
            onGround = false
            jumpRequested = false
            hungerDrainAccum += 0.2f
            sound.playJump()
        } else {
            jumpRequested = false
        }

        // Gravity & Y sweep
        velY -= 20.5f * dt
        if (velY < -28f) velY = -28f
        val nextY = playerY + velY * dt

        if (!collidesBox(playerX, nextY, playerZ, halfW, playerH)) {
            playerY = nextY
            onGround = false
        } else {
            if (velY < 0f) {
                // Snap feet cleanly onto top of supporting block/slab
                val footXMin = floor(playerX - halfW).toInt()
                val footXMax = floor(playerX + halfW).toInt()
                val footZMin = floor(playerZ - halfW).toInt()
                val footZMax = floor(playerZ + halfW).toInt()
                val footY = floor(nextY).toInt()
                var highestTop = Float.NEGATIVE_INFINITY
                for (bx in footXMin..footXMax) {
                    for (bz in footZMin..footZMax) {
                        val b = world.getBlock(bx, footY, bz)
                        if (b.isSolid) {
                            highestTop = maxOf(highestTop, world.getTopYOfBlock(bx, footY, bz))
                        }
                    }
                }
                playerY = if (highestTop > Float.NEGATIVE_INFINITY) highestTop else floor(playerY)
                onGround = true
            }
            velY = 0f
        }

        // Void fall check
        if (playerY < -20f) {
            sound.playFall()
            hp -= 6
            if (hp <= 0) {
                hp = 20
                hunger = 20
                showToast("Bạn đã rơi xuống vực và hồi sinh!")
            } else {
                showToast("Rơi xuống vực! -6 Máu")
            }
            playerX = world.spawnPoint.first
            playerY = world.spawnPoint.second
            playerZ = world.spawnPoint.third
            velY = 0f
            onGround = false
        }
    }

    private fun collidesBox(cx: Float, footY: Float, cz: Float, halfW: Float, height: Float): Boolean {
        val eps = 0.002f
        val minX = floor(cx - halfW + eps).toInt()
        val maxX = floor(cx + halfW - eps).toInt()
        val minY = floor(footY + eps).toInt()
        val maxY = floor(footY + height - eps).toInt()
        val minZ = floor(cz - halfW + eps).toInt()
        val maxZ = floor(cz + halfW - eps).toInt()

        for (x in minX..maxX) {
            for (y in minY..maxY) {
                for (z in minZ..maxZ) {
                    val b = world.getBlock(x, y, z)
                    if (b.isSolid) {
                        val topY = if (b.isSlab) y + 0.5f else y + 1.0f
                        if (footY + eps < topY && footY + height - eps > y) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun hasSupportBelow(cx: Float, footY: Float, cz: Float, halfW: Float): Boolean {
        val checkY = floor(footY - 0.08f).toInt()
        val minX = floor(cx - halfW + 0.04f).toInt()
        val maxX = floor(cx + halfW - 0.04f).toInt()
        val minZ = floor(cz - halfW + 0.04f).toInt()
        val maxZ = floor(cz + halfW - 0.04f).toInt()
        for (x in minX..maxX) {
            for (z in minZ..maxZ) {
                if (world.isSolidAt(x, checkY, z)) return true
            }
        }
        return false
    }

    private fun overlapsPlayer(pos: BlockPos): Boolean {
        val halfW = 0.28f
        val h = if (isCrouchingActive()) 1.42f else 1.78f
        return pos.x + 1f > playerX - halfW && pos.x < playerX + halfW &&
            pos.y + 1f > playerY && pos.y < playerY + h &&
            pos.z + 1f > playerZ - halfW && pos.z < playerZ + halfW
    }

    private fun updateMining(dt: Float) {
        if (!miningHeld) {
            miningProgress = 0f
            miningTarget = null
            return
        }
        val hit = currentHit ?: run {
            miningProgress = 0f
            miningTarget = null
            return
        }
        if (!hit.blockType.isBreakable) {
            miningProgress = 0f
            return
        }
        if (miningTarget != hit.blockPos) {
            miningTarget = hit.blockPos
            miningProgress = 0f
            digSoundTimer = 0f
        }

        val heldItem = inventory.getOrNull(selectedSlot)?.item
        val toolMatches = heldItem != null &&
            heldItem.toolKind != ToolKind.NONE &&
            heldItem.toolKind == hit.blockType.preferredTool
        val speedMult = if (toolMatches) heldItem!!.miningMultiplier else 1.0f
        val breakTime = (hit.blockType.hardness / speedMult).coerceAtLeast(0.14f)

        miningProgress += dt / breakTime
        digSoundTimer -= dt
        if (digSoundTimer <= 0f) {
            digSoundTimer = 0.22f
            sound.playDig()
        }

        if (miningProgress >= 1f) {
            val pos = hit.blockPos
            val broken = hit.blockType
            pendingParticles.addAll(
                VoxelGLRenderer.spawnParticlesForBlock(pos.x, pos.y, pos.z, broken.particleColor, count = 12)
            )
            sound.playBreak()

            when (broken) {
                BlockType.ICE -> {
                    // Classic Skyblock: Breaking ice spawns a water source!
                    world.setBlock(pos.x, pos.y, pos.z, BlockType.WATER, isLiquidSource = true)
                    showToast("Khối băng tan thành nguồn nước!")
                }
                BlockType.OAK_LEAVES -> {
                    world.setBlock(pos.x, pos.y, pos.z, BlockType.AIR)
                    val drops = world.randomLeafDrops()
                    if (drops.isNotEmpty()) {
                        drops.forEach { addItemToInventory(it.item, it.count) }
                        sound.playPickup()
                        val summary = drops.joinToString(", ") { "+${it.count} ${it.item.displayName}" }
                        showToast(summary)
                    }
                }
                BlockType.CHEST -> {
                    val chestItems = world.getChestItems(pos).toList()
                    world.setBlock(pos.x, pos.y, pos.z, BlockType.AIR)
                    addItemToInventory(ItemType.CHEST, 1)
                    chestItems.forEach { addItemToInventory(it.item, it.count) }
                    sound.playPickup()
                    showToast("Đã phá Rương và nhặt toàn bộ đồ bên trong!")
                }
                else -> {
                    world.setBlock(pos.x, pos.y, pos.z, BlockType.AIR)
                    val drop = ItemType.fromBlock(broken)
                    if (drop != null) {
                        addItemToInventory(drop, 1)
                        sound.playPickup()
                        showToast("+1 ${drop.displayName}")
                    }
                }
            }
            miningProgress = 0f
            miningTarget = null
            pushUiSnapshot()
        }
    }

    private fun updateSurvival(dt: Float) {
        if (hungerDrainAccum >= 22f) {
            hungerDrainAccum = 0f
            if (hunger > 0) hunger--
        }
        if (hunger >= 16 && hp < 20) {
            regenAccum += dt
            if (regenAccum >= 4.5f) {
                regenAccum = 0f
                hp = (hp + 1).coerceAtMost(20)
            }
        } else if (hunger == 0 && hp > 1) {
            regenAccum += dt
            if (regenAccum >= 5.5f) {
                regenAccum = 0f
                hp--
            }
        } else {
            regenAccum = 0f
        }
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastSeq++
        toastTimer = 2.6f
    }

    override fun isTitleMode(): Boolean = titleMode

    override fun getCameraState(): CameraState {
        val crouching = isCrouchingActive()
        val eyeY = playerY + if (crouching) 1.24f else 1.62f
        return CameraState(playerX, eyeY, playerZ, yawDeg, pitchDeg, crouching)
    }

    override fun getDayTime(): Float = dayTime
    override fun getCurrentMeshVersion(): Int = world.meshVersion
    override fun buildLatestMesh(): VoxelMeshData = synchronized(worldLock) { VoxelMeshBuilder.build(world) }
    override fun getTargetBlock(): BlockPos? = currentHit?.blockPos
    override fun getMiningProgress(): Float = miningProgress

    override fun drainNewParticles(out: MutableList<BreakParticle>) {
        while (true) {
            val p = pendingParticles.poll() ?: break
            out.add(p)
        }
    }

    private fun pushUiSnapshot() {
        val hit = currentHit
        val held = inventory.getOrNull(selectedSlot)
        val chestItemsSnapshot = openChestPos?.let { world.getChestItems(it).toList() } ?: emptyList()
        _uiState.value = GameUiState(
            isTitleMode = titleMode,
            hasSaveFile = saveFile.exists(),
            hp = hp,
            maxHp = 20,
            hunger = hunger,
            maxHunger = 20,
            dayNumber = dayNumber,
            dayTime = dayTime,
            posX = floor(playerX).toInt(),
            posY = floor(playerY).toInt(),
            posZ = floor(playerZ).toInt(),
            selectedSlot = selectedSlot,
            inventory = inventory.toList(),
            isCrouching = isCrouchingActive(),
            isMining = miningHeld && hit != null && hit.blockType.isBreakable,
            miningProgress = miningProgress,
            targetBlockName = hit?.blockType?.displayName,
            targetIsChest = hit?.blockType == BlockType.CHEST,
            holdingFood = (held?.item?.foodRestore ?: 0) > 0,
            holdingPlaceable = held?.item?.blockType != null ||
                held?.item == ItemType.LAVA_BUCKET ||
                held?.item == ItemType.WATER_BUCKET ||
                held?.item == ItemType.BUCKET,
            openChestPos = openChestPos,
            openChestItems = chestItemsSnapshot,
            soundEnabled = soundEnabled,
            cameraSensitivity = cameraSensitivity,
            hasCraftingTable = hasItemOrNearbyBlock(ItemType.CRAFTING_TABLE, BlockType.CRAFTING_TABLE),
            hasFurnace = hasItemOrNearbyBlock(ItemType.FURNACE, BlockType.FURNACE),
            toastMessage = toastMessage,
            toastSeq = toastSeq,
        )
    }

    fun saveGame(silent: Boolean = false) {
        try {
            val root = synchronized(worldLock) {
                JSONObject().apply {
                    put("world", world.toJson())
                    put("px", playerX.toDouble())
                    put("py", playerY.toDouble())
                    put("pz", playerZ.toDouble())
                    put("yaw", yawDeg.toDouble())
                    put("pitch", pitchDeg.toDouble())
                    put("hp", hp)
                    put("hunger", hunger)
                    put("dayTime", dayTime.toDouble())
                    put("dayNumber", dayNumber)
                    put("selectedSlot", selectedSlot)
                    put("soundEnabled", soundEnabled)
                    put("sensitivity", cameraSensitivity.toDouble())
                    val invArr = JSONArray()
                    for (i in inventory.indices) {
                        val s = inventory[i]
                        if (s == null) {
                            invArr.put(JSONObject.NULL)
                        } else {
                            invArr.put(JSONObject().put("id", s.item.id).put("count", s.count))
                        }
                    }
                    put("inventory", invArr)
                }
            }
            saveFile.writeText(root.toString())
            if (!silent) {
                showToast("Đã lưu thế giới thành công!")
                pushUiSnapshot()
            }
        } catch (_: Exception) {
            if (!silent) {
                showToast("Không thể lưu game!")
                pushUiSnapshot()
            }
        }
    }

    private fun loadGame(): Boolean {
        if (!saveFile.exists()) return false
        return try {
            val root = JSONObject(saveFile.readText())
            synchronized(worldLock) {
                world.fromJson(root.getJSONObject("world"))
                playerX = root.optDouble("px", 0.5).toFloat()
                playerY = root.optDouble("py", 1.05).toFloat()
                playerZ = root.optDouble("pz", 0.5).toFloat()
                yawDeg = root.optDouble("yaw", 76.0).toFloat()
                pitchDeg = root.optDouble("pitch", -10.0).toFloat()
                hp = root.optInt("hp", 20)
                hunger = root.optInt("hunger", 20)
                dayTime = root.optDouble("dayTime", 0.2).toFloat()
                dayNumber = root.optInt("dayNumber", 1)
                selectedSlot = root.optInt("selectedSlot", 0).coerceIn(0, 8)
                soundEnabled = root.optBoolean("soundEnabled", true)
                sound.enabled = soundEnabled
                cameraSensitivity = root.optDouble("sensitivity", 1.0).toFloat()
                inventory.fill(null)
                val invArr = root.optJSONArray("inventory")
                if (invArr != null) {
                    for (i in 0 until minOf(invArr.length(), inventory.size)) {
                        if (!invArr.isNull(i)) {
                            val obj = invArr.getJSONObject(i)
                            val item = ItemType.fromId(obj.getString("id")) ?: continue
                            inventory[i] = ItemStack(item, obj.getInt("count"))
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteSaveAndReset() {
        if (saveFile.exists()) saveFile.delete()
        startNewGame()
        showToast("Đã tạo lại đảo Skyblock mới!")
        pushUiSnapshot()
    }

    fun release() {
        saveGame(silent = true)
        sound.release()
    }
}
