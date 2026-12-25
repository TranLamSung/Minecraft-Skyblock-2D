package com.example.game.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.SkyblockGameEngine
import com.example.game.graphics.VoxelGLSurfaceView

@Composable
fun SkyblockApp(
    engine: SkyblockGameEngine,
    onGlViewCreated: (VoxelGLSurfaceView) -> Unit,
) {
    val state by engine.uiState.collectAsStateWithLifecycle()
    var showInventory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Live 3D Voxel OpenGL ES World (always rendered behind Title & HUD)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VoxelGLSurfaceView(
                    context = ctx,
                    bridge = engine,
                    onLookDelta = { dx, dy -> engine.addLookDelta(dx, dy) },
                    onKeyInput = { code, isDown -> engine.onKeyInput(code, isDown) },
                ).also(onGlViewCreated)
            },
        )

        if (state.isTitleMode) {
            TitleScreen(
                hasSaveFile = state.hasSaveFile,
                soundEnabled = state.soundEnabled,
                onPlayNew = { engine.startNewGame() },
                onContinue = { engine.continueGame() },
                onToggleSound = { engine.toggleSound() },
            )
        } else {
            GameHud(
                state = state,
                onJoystickMove = { x, y -> engine.setJoystick(x, y) },
                onMineChanged = { held -> engine.setMiningHeld(held) },
                onPrimaryAction = { engine.performPrimaryAction() },
                onJump = { engine.triggerJump() },
                onToggleCrouch = { engine.toggleCrouch() },
                onSelectSlot = { slot -> engine.selectSlot(slot) },
                onOpenInventory = { showInventory = true },
                onOpenSettings = { showSettings = true },
                onToggleSound = { engine.toggleSound() },
            )

            if (showInventory) {
                InventoryCraftingSheet(
                    state = state,
                    onCraft = { recipe -> engine.craft(recipe) },
                    onSwapSlots = { from, to -> engine.swapSlots(from, to) },
                    onDismiss = { showInventory = false },
                )
            }

            if (state.openChestPos != null) {
                ChestModal(
                    chestItems = state.openChestItems,
                    playerInventory = state.inventory,
                    onTakeItem = { idx -> engine.takeFromChest(idx) },
                    onStoreItem = { idx -> engine.storeInChest(idx) },
                    onDismiss = { engine.closeChest() },
                )
            }

            if (showSettings) {
                SettingsDialog(
                    state = state,
                    onSave = { engine.saveGame(silent = false) },
                    onToggleSound = { engine.toggleSound() },
                    onSensitivityChange = { engine.setCameraSensitivity(it) },
                    onToggleDayNight = { engine.toggleDayNightQuick() },
                    onRespawn = { engine.respawnToIsland() },
                    onReturnTitle = { engine.returnToTitle() },
                    onResetWorld = { engine.deleteSaveAndReset() },
                    onDismiss = { showSettings = false },
                )
            }
        }
    }
}
