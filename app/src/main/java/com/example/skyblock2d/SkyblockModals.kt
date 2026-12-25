package com.example.skyblock2d

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Minimal inventory dialog triggered by the "..." button on the Bedrock Hotbar.
 * Displays strictly the 3 remaining items: Đất, Đất cỏ, and Cây sồi.
 */
@Composable
fun MinimalBagModal(
    state: Game2DUiState,
    onSelectItem: (ItemType) -> Unit,
    onSave: () -> Unit,
    onRespawn: () -> Unit,
    onResetWorld: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFC6C6C6), RoundedCornerShape(8.dp))
                .border(3.dp, Color(0xFF373737), RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Túi đồ",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF2B2B2B),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_bag_modal")) {
                    Icon(Icons.Filled.Close, contentDescription = "Đóng túi đồ", tint = Color(0xFF2B2B2B))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ItemType.allItems.forEach { item ->
                    val count = state.inventory[item] ?: 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF8B8B8B), RoundedCornerShape(4.dp))
                            .border(2.dp, if (count > 0) Color(0xFFFFFFFF) else Color(0xFF555555), RoundedCornerShape(4.dp))
                            .clickable(enabled = count > 0) {
                                onSelectItem(item)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("bag_item_${item.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (count > 0) {
                            Image(
                                bitmap = PixelSprites.getItemIcon(item),
                                contentDescription = item.displayName,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.size(34.dp),
                            )
                        } else {
                            Box(modifier = Modifier.size(34.dp))
                        }
                        Text(
                            item.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = Color.White,
                        )
                        Text(
                            "x$count",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (count > 0) Color(0xFFFFE57F) else Color(0xFFD0D0D0),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSave(); onDismiss() },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E8E2F), contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("bag_save_btn"),
                ) {
                    Text("Lưu", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { onRespawn(); onDismiss() },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("bag_respawn_btn"),
                ) {
                    Text("Về giữa", color = Color(0xFF2B2B2B), style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = { onResetWorld(); onDismiss() },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bag_reset_btn"),
            ) {
                Text("Đặt lại đảo 3×3", color = Color(0xFFB91C1C), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
