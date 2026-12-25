package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.game.GameUiState
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HeartRed
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateNight
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun SettingsDialog(
    state: GameUiState,
    onSave: () -> Unit,
    onToggleSound: () -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onToggleDayNight: () -> Unit,
    onRespawn: () -> Unit,
    onReturnTitle: () -> Unit,
    onResetWorld: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SlateSurface.copy(alpha = 0.96f))
                .border(1.5.dp, SlateBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Cài đặt", style = MaterialTheme.typography.titleLarge, color = TextLight)
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_settings_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Đóng cài đặt", tint = TextLight)
                }
            }

            // Sound toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateNight.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Âm thanh hiệu ứng", style = MaterialTheme.typography.bodyLarge, color = TextLight)
                Switch(
                    checked = state.soundEnabled,
                    onCheckedChange = { onToggleSound() },
                    modifier = Modifier.testTag("settings_sound_switch"),
                )
            }

            // Camera sensitivity slider
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateNight.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Độ nhạy camera", style = MaterialTheme.typography.bodyLarge, color = TextLight)
                    Text(
                        "${"%.1f".format(state.cameraSensitivity)}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary,
                    )
                }
                Slider(
                    value = state.cameraSensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.4f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = EmeraldPrimary,
                        activeTrackColor = EmeraldPrimary,
                    ),
                    modifier = Modifier.testTag("sensitivity_slider"),
                )
            }

            // Save & Day/Night quick buttons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSave(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_world_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = SlateNight),
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lưu ngay", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onToggleDayNight,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("toggle_time_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        if (state.isDaytime) Icons.Filled.NightsStay else Icons.Filled.WbSunny,
                        contentDescription = null,
                        tint = AmberAccent,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isDaytime) "Ban đêm" else "Ban ngày", color = TextLight, style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onRespawn(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("respawn_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Về đảo", color = TextLight, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { onReturnTitle(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("return_title_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, tint = TextLight)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Trang chủ", color = TextLight, style = MaterialTheme.typography.labelLarge)
                }
            }

            if (!confirmReset) {
                OutlinedButton(
                    onClick = { confirmReset = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_world_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HeartRed.copy(0.7f)),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = HeartRed)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chơi lại từ đầu (Reset đảo)", color = HeartRed, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HeartRed.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                        .border(1.dp, HeartRed, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Xóa file lưu hiện tại và tạo đảo mới?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextLight,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmReset = false },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Text("Hủy", color = TextMuted)
                        }
                        Button(
                            onClick = {
                                confirmReset = false
                                onResetWorld()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = TextLight),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_reset_button"),
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }
    }
}
