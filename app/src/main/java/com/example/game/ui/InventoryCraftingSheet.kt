package com.example.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.GameUiState
import com.example.game.data.CraftingRecipes
import com.example.game.data.ItemStack
import com.example.game.data.ItemType
import com.example.game.data.Recipe
import com.example.game.graphics.PixelTextureAtlas
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HeartRed
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateNight
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun InventoryCraftingSheet(
    state: GameUiState,
    onCraft: (Recipe) -> Unit,
    onSwapSlots: (from: Int, to: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var swapFromSlot by remember { mutableStateOf<Int?>(null) }

    val counts = remember(state.inventory) {
        val map = mutableMapOf<ItemType, Int>()
        state.inventory.forEach { stack ->
            if (stack != null) map[stack.item] = (map[stack.item] ?: 0) + stack.count
        }
        map
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SlateSurface.copy(alpha = 0.96f))
                .border(1.5.dp, SlateBorder, RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (selectedTab == 0) "Chế tạo vật phẩm" else "Túi đồ cá nhân",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextLight,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_inventory_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Đóng", tint = TextLight)
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SlateNight.copy(alpha = 0.5f),
                contentColor = EmeraldPrimary,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)),
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Chế tạo", style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_crafting"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Túi đồ", style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tab_inventory"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                // Status chips for Crafting Table / Furnace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StationChip("Bàn chế tạo", state.hasCraftingTable)
                    StationChip("Lò nung", state.hasFurnace)
                }
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(CraftingRecipes.all, key = { it.id }) { recipe ->
                        val hasStation = (!recipe.requiresTable || state.hasCraftingTable) &&
                            (!recipe.requiresFurnace || state.hasFurnace)
                        val hasMats = recipe.ingredients.all { (item, needed) -> (counts[item] ?: 0) >= needed }
                        RecipeCard(
                            recipe = recipe,
                            counts = counts,
                            hasStation = hasStation,
                            canCraft = hasStation && hasMats,
                            onCraft = { onCraft(recipe) },
                        )
                    }
                }
            } else {
                Text(
                    text = if (swapFromSlot == null) "Chạm 1 ô để chọn, chạm ô khác để đổi vị trí."
                    else "Đang chọn ô #${swapFromSlot!! + 1}. Chạm ô muốn đổi chỗ.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (swapFromSlot == null) TextMuted else AmberAccent,
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    item {
                        Text("Thanh nhanh (Hotbar)", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        InventoryGridSection(
                            inventory = state.inventory,
                            indices = (0..8).toList(),
                            selectedSlot = swapFromSlot,
                            onTapSlot = { idx ->
                                val from = swapFromSlot
                                if (from == null) swapFromSlot = idx
                                else {
                                    onSwapSlots(from, idx)
                                    swapFromSlot = null
                                }
                            },
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Balo lưu trữ", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        InventoryGridSection(
                            inventory = state.inventory,
                            indices = (9..26).toList(),
                            selectedSlot = swapFromSlot,
                            onTapSlot = { idx ->
                                val from = swapFromSlot
                                if (from == null) swapFromSlot = idx
                                else {
                                    onSwapSlots(from, idx)
                                    swapFromSlot = null
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StationChip(name: String, active: Boolean) {
    Row(
        modifier = Modifier
            .background(
                if (active) EmeraldPrimary.copy(alpha = 0.2f) else SlateNight.copy(alpha = 0.55f),
                RoundedCornerShape(99.dp),
            )
            .border(1.dp, if (active) EmeraldPrimary else SlateBorder, RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (active) EmeraldPrimary else TextMuted,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = if (active) "$name: Có" else "$name: Chưa có",
            style = MaterialTheme.typography.labelSmall,
            color = if (active) EmeraldPrimary else TextMuted,
        )
    }
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    counts: Map<ItemType, Int>,
    hasStation: Boolean,
    canCraft: Boolean,
    onCraft: () -> Unit,
) {
    val icon = remember(recipe.output) { PixelTextureAtlas.getItemIcon(recipe.output) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlateSurfaceElevated.copy(alpha = 0.9f))
            .border(
                1.dp,
                if (canCraft) EmeraldPrimary.copy(alpha = 0.55f) else SlateBorder.copy(alpha = 0.5f),
                RoundedCornerShape(12.dp),
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(SlateNight.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .border(1.dp, SlateBorder, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = icon,
                contentDescription = recipe.output.displayName,
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${recipe.output.displayName} x${recipe.outputCount}",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = TextLight,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                recipe.ingredients.forEach { (ing, need) ->
                    val have = counts[ing] ?: 0
                    val enough = have >= need
                    Text(
                        text = "${ing.displayName}: $have/$need",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (enough) EmeraldPrimary else HeartRed.copy(alpha = 0.92f),
                    )
                }
            }
            if (!hasStation) {
                val reqLabel = if (recipe.requiresFurnace) "Cần Lò nung" else "Cần Bàn chế tạo"
                Text(
                    text = reqLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberAccent,
                )
            }
        }
        Button(
            onClick = onCraft,
            enabled = canCraft,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldPrimary,
                contentColor = SlateNight,
                disabledContainerColor = SlateNight.copy(alpha = 0.6f),
                disabledContentColor = TextMuted,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("craft_${recipe.id}"),
        ) {
            Text(
                text = "TẠO",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun InventoryGridSection(
    inventory: List<ItemStack?>,
    indices: List<Int>,
    selectedSlot: Int?,
    onTapSlot: (Int) -> Unit,
) {
    val rows = indices.chunked(6)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { rowIndices ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowIndices.forEach { idx ->
                    val stack = inventory.getOrNull(idx)
                    val isSelected = selectedSlot == idx
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SlateNight.copy(alpha = 0.8f))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AmberAccent else SlateBorder,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onTapSlot(idx) }
                            .testTag("inv_slot_$idx"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (stack != null) {
                            val bmp = remember(stack.item) { PixelTextureAtlas.getItemIcon(stack.item) }
                            Image(
                                bitmap = bmp,
                                contentDescription = stack.item.displayName,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.size(32.dp),
                            )
                            if (stack.count > 1) {
                                Text(
                                    text = "${stack.count}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 3.dp, bottom = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
