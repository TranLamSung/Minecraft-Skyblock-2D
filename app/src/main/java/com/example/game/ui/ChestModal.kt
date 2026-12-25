package com.example.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.data.ItemStack
import com.example.game.graphics.PixelTextureAtlas
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateNight
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun ChestModal(
    chestItems: List<ItemStack>,
    playerInventory: List<ItemStack?>,
    onTakeItem: (chestIndex: Int) -> Unit,
    onStoreItem: (playerSlotIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(SlateSurface.copy(alpha = 0.96f))
                .border(1.5.dp, AmberAccent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Rương vật phẩm", style = MaterialTheme.typography.titleLarge, color = AmberAccent)
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_chest_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Đóng rương", tint = TextLight)
                }
            }

            Text("Chạm vật phẩm trong rương để lấy về túi:", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            Spacer(modifier = Modifier.height(8.dp))

            if (chestItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(SlateNight.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Rương trống", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                }
            } else {
                val rows = chestItems.indices.toList().chunked(5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { idx ->
                                val stack = chestItems[idx]
                                val icon = remember(stack.item) { PixelTextureAtlas.getItemIcon(stack.item) }
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SlateNight.copy(alpha = 0.85f))
                                        .border(1.5.dp, AmberAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                        .clickable { onTakeItem(idx) }
                                        .testTag("chest_take_$idx"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = stack.item.displayName,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text(
                                        text = "${stack.count}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 4.dp, bottom = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Chạm đồ trên thanh nhanh để cất vào rương:", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            Spacer(modifier = Modifier.height(6.dp))

            val hotbarIndices = (0..8).toList().chunked(5)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                hotbarIndices.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { idx ->
                            val stack = playerInventory.getOrNull(idx)
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SlateNight.copy(alpha = 0.72f))
                                    .border(1.dp, if (stack != null) EmeraldPrimary.copy(0.6f) else SlateBorder, RoundedCornerShape(8.dp))
                                    .clickable(enabled = stack != null) { onStoreItem(idx) }
                                    .testTag("chest_store_$idx"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (stack != null) {
                                    val icon = remember(stack.item) { PixelTextureAtlas.getItemIcon(stack.item) }
                                    Image(
                                        bitmap = icon,
                                        contentDescription = stack.item.displayName,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(30.dp),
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
    }
}
