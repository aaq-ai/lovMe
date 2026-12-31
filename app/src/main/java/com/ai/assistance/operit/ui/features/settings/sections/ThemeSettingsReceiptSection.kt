package com.ai.assistance.operit.ui.features.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.chat.receipt.LovmeMessageReceiptLogic
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptPosition
import com.ai.assistance.operit.core.chat.receipt.LovmeReceiptState
import com.ai.assistance.operit.core.chat.receipt.lovmeResolveReceiptPosition
import com.ai.assistance.operit.ui.features.settings.screens.theme.ThemeEditorSession

/**
 * 送达 / 已读：显示开关、位置档位、字号、分段显示与位置微调。
 *
 * 所有值都走 editorSession：改动落在草稿里，跟着设置页顶部的保存按钮一起落盘。
 * 位置键与微调键的命名沿用 ThemePreferenceSnapshot 里的偏好键（写错会两头静默失效），
 * 这里逐字对照。
 */

/** 位置档位的展示顺序与文案。follow_custom_text 在 lovme 里没有对应能力，落在气泡下方。 */
private val receiptPositionOptions: List<Pair<String, String>> =
    listOf(
        "bubble_below" to "气泡下方",
        "bubble_side" to "气泡旁边",
        "avatar_above" to "头像上方",
        "avatar_below" to "头像下方",
        "screen_middle" to "屏幕中间（上一条气泡下方、本条头像上方）",
        "follow_custom_text" to "跟随自定义文字",
    )

/** 微调对象三档：双方同步 / 只调我方 / 只调AI方。 */
private val receiptAdjustModeOptions: List<Pair<String, String>> =
    listOf(
        LovmeMessageReceiptLogic.MODE_SYNC to "双方同步",
        LovmeMessageReceiptLogic.MODE_USER to "只调我方",
        LovmeMessageReceiptLogic.MODE_AI to "只调AI方",
    )

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ThemeSettingsReceiptSection(
    cardColors: CardColors,
    editorSession: ThemeEditorSession,
    showUserStatusInput: Boolean,
    showAiStatusInput: Boolean,
    userPositionInput: String,
    aiPositionInput: String,
    adjustModeInput: String,
    textSpInput: Float,
    userOffsetXInput: Float,
    userOffsetYInput: Float,
    aiOffsetXInput: Float,
    aiOffsetYInput: Float,
) {
    ThemeSettingsSectionTitle(
        title = "已读状态与分段",
        icon = Icons.Default.Adjust,
    )

    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = cardColors) {
        Column(modifier = Modifier.padding(16.dp)) {
            // —— 开关区 ——
            ReceiptSwitchRow(
                title = "显示我方已送达 / 已读",
                checked = showUserStatusInput,
                onCheckedChange = { editorSession.setBoolean("receipt_show_user_status", it) },
            )
            ReceiptSwitchRow(
                title = "显示 AI 已送达 / 已读",
                checked = showAiStatusInput,
                onCheckedChange = { editorSession.setBoolean("receipt_show_ai_status", it) },
            )
            Spacer(modifier = Modifier.height(12.dp))

            // —— 示例对话 ——
            Text(
                text = "样式预览",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            ReceiptPreviewPane(
                positionUserKey = userPositionInput,
                positionAiKey = aiPositionInput,
                userState = LovmeReceiptState.READ,
                aiState = LovmeReceiptState.READ,
                textSp = textSpInput,
                userOffsetX = userOffsetXInput,
                userOffsetY = userOffsetYInput,
                aiOffsetX = aiOffsetXInput,
                aiOffsetY = aiOffsetYInput,
                showUserStatus = showUserStatusInput,
                showAiStatus = showAiStatusInput,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // —— 字号 ——
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已读、已送达与输入中（字号）",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${textSpInput.toInt()} sp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "恢复默认",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier
                            .clickable { editorSession.setFloat("receipt_text_sp", 12f) }
                            .padding(4.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("-", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = textSpInput,
                    onValueChange = { editorSession.setFloat("receipt_text_sp", it) },
                    valueRange = 8f..24f,
                    steps = 15,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Text("+", style = MaterialTheme.typography.titleMedium)
            }

            ReceiptDivider()

            // —— 位置档位 ——
            ReceiptPositionPicker(
                title = "我方消息的位置",
                options = receiptPositionOptions,
                selected = userPositionInput,
                onSelect = { editorSession.setString("receipt_user_position", it) },
            )
            ReceiptPositionPicker(
                title = "AI 消息的位置",
                options = receiptPositionOptions,
                selected = aiPositionInput,
                onSelect = { editorSession.setString("receipt_ai_position", it) },
            )

            ReceiptDivider()

            // —— 微调 ——
            Text(
                text = "位置微调（±120 dp，右 / 下为正）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("微调对象：", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text =
                        receiptAdjustModeOptions.firstOrNull { it.first == adjustModeInput }?.second
                            ?: "双方同步",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                receiptAdjustModeOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = adjustModeInput == key,
                        onClick = { editorSession.setString("receipt_adjust_mode", key) },
                        label = { Text(label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 偏移滑块：按微调对象选择写入哪一侧；sync 时两侧一起改。
            val writeX: (Float) -> Unit = { v ->
                when (adjustModeInput) {
                    LovmeMessageReceiptLogic.MODE_USER ->
                        editorSession.setFloat("receipt_user_offset_x_dp", v)
                    LovmeMessageReceiptLogic.MODE_AI ->
                        editorSession.setFloat("receipt_ai_offset_x_dp", v)
                    else -> {
                        editorSession.setFloat("receipt_user_offset_x_dp", v)
                        editorSession.setFloat("receipt_ai_offset_x_dp", v)
                    }
                }
            }
            val writeY: (Float) -> Unit = { v ->
                when (adjustModeInput) {
                    LovmeMessageReceiptLogic.MODE_USER ->
                        editorSession.setFloat("receipt_user_offset_y_dp", v)
                    LovmeMessageReceiptLogic.MODE_AI ->
                        editorSession.setFloat("receipt_ai_offset_y_dp", v)
                    else -> {
                        editorSession.setFloat("receipt_user_offset_y_dp", v)
                        editorSession.setFloat("receipt_ai_offset_y_dp", v)
                    }
                }
            }
            val offsetXValue =
                when (adjustModeInput) {
                    LovmeMessageReceiptLogic.MODE_USER -> userOffsetXInput
                    LovmeMessageReceiptLogic.MODE_AI -> aiOffsetXInput
                    else -> userOffsetXInput
                }
            val offsetYValue =
                when (adjustModeInput) {
                    LovmeMessageReceiptLogic.MODE_USER -> userOffsetYInput
                    LovmeMessageReceiptLogic.MODE_AI -> aiOffsetYInput
                    else -> userOffsetYInput
                }

            ReceiptOffsetSlider(
                label = "左右偏移",
                value = offsetXValue,
                onValueChange = writeX,
            )
            ReceiptOffsetSlider(
                label = "上下偏移",
                value = offsetYValue,
                onValueChange = writeY,
            )

            OutlinedButton(
                onClick = {
                    editorSession.setFloat("receipt_user_offset_x_dp", 0f)
                    editorSession.setFloat("receipt_user_offset_y_dp", 0f)
                    editorSession.setFloat("receipt_ai_offset_x_dp", 0f)
                    editorSession.setFloat("receipt_ai_offset_y_dp", 0f)
                },
            ) {
                Text("偏移归零")
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text =
                    "说明：本机没有「对方真的看过」这种回执；已读按这条消息在本机停留片刻推定，" +
                        "我方已读从它对应的 AI 回复推出来。文案只有「未送达 / 已送达 / 已读 / 输入中」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReceiptSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReceiptPositionPicker(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    options.forEach { (key, label) ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            RadioButton(selected = selected == key, onClick = { onSelect(key) })
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ReceiptOffsetSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label ${value.toInt()} dp",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(110.dp),
        )
        Text("−", style = MaterialTheme.typography.titleMedium)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = -120f..120f,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Text("+", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ReceiptPreviewPane(
    positionUserKey: String,
    positionAiKey: String,
    userState: LovmeReceiptState,
    aiState: LovmeReceiptState,
    textSp: Float,
    userOffsetX: Float,
    userOffsetY: Float,
    aiOffsetX: Float,
    aiOffsetY: Float,
    showUserStatus: Boolean = true,
    showAiStatus: Boolean = true,
) {
    // 两行对话预览：我方在右、AI 在左。整块按聊天页的布局规则画——
    // 状态挂哪一档就放在哪一档，偏移照 clampOffset（±120dp）落地。
    val userResolved = lovmeResolveReceiptPosition(positionUserKey)
    val aiResolved = lovmeResolveReceiptPosition(positionAiKey)
    val clampedUserX = LovmeMessageReceiptLogic.clampOffset(userOffsetX)
    val clampedUserY = LovmeMessageReceiptLogic.clampOffset(userOffsetY)
    val clampedAiX = LovmeMessageReceiptLogic.clampOffset(aiOffsetX)
    val clampedAiY = LovmeMessageReceiptLogic.clampOffset(aiOffsetY)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                    RoundedCornerShape(12.dp),
                )
                .padding(8.dp),
    ) {
        Text("今天", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Spacer(modifier = Modifier.height(4.dp))

        ReceiptPreviewRow(
            label = "今晚看星星吗？",
            state = userState,
            forAi = false,
            time = "23:48",
            position = userResolved,
            offsetX = clampedUserX,
            offsetY = clampedUserY,
            textSp = textSp,
            showStatus = showUserStatus,
        )
        ReceiptPreviewRow(
            label = "好呀，等天黑🌙",
            state = aiState,
            forAi = true,
            time = "23:48",
            position = aiResolved,
            offsetX = clampedAiX,
            offsetY = clampedAiY,
            textSp = textSp,
            showStatus = showAiStatus,
        )
    }
}

@Composable
private fun ReceiptPreviewRow(
    label: String,
    state: LovmeReceiptState,
    forAi: Boolean,
    time: String,
    position: LovmeReceiptPosition,
    offsetX: Float,
    offsetY: Float,
    textSp: Float,
    showStatus: Boolean = true,
) {
    val statusText =
        if (showStatus) LovmeMessageReceiptLogic.labelOf(state) else ""
    val bubbleColor =
        if (forAi) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }
    val bubbleTextColor =
        if (forAi) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        }
    val horizontalAlignment: Alignment.Horizontal =
        if (forAi) Alignment.Start else Alignment.End
    val boxAlignment: Alignment = if (forAi) Alignment.TopStart else Alignment.TopEnd

    val statusLabel: @Composable () -> Unit = {
        if (statusText.isNotEmpty()) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = textSp.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.offset(x = offsetX.dp, y = offsetY.dp),
            )
        }
    }
    val bubble: @Composable () -> Unit = {
        Box(
            modifier = Modifier.background(bubbleColor, RoundedCornerShape(14.dp)),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = bubbleTextColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
    val avatar: @Composable () -> Unit = {
        // 头像列：固定 32dp 的圆，尺寸与聊天页的侧排头像一致。
        Box(
            modifier =
                Modifier
                    .size(32.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        RoundedCornerShape(50),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (forAi) "AI" else "我",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val avatarColumn: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(34.dp),
        ) {
            if (position == LovmeReceiptPosition.AVATAR_ABOVE) {
                statusLabel()
            }
            avatar()
            if (position == LovmeReceiptPosition.AVATAR_BELOW) {
                statusLabel()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = horizontalAlignment,
    ) {
        // 屏幕中间一档：画在本条消息上方（聊天页里属于列表层）
        if (position == LovmeReceiptPosition.SCREEN_MIDDLE) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = boxAlignment) {
                statusLabel()
            }
        }
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = if (forAi) Arrangement.Start else Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (forAi) {
                avatarColumn()
                Spacer(modifier = Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        bubble()
                        if (position == LovmeReceiptPosition.BUBBLE_SIDE) {
                            Spacer(modifier = Modifier.width(4.dp))
                            statusLabel()
                        }
                    }
                    if (position == LovmeReceiptPosition.BUBBLE_BELOW) {
                        statusLabel()
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (position == LovmeReceiptPosition.BUBBLE_SIDE) {
                            statusLabel()
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        bubble()
                    }
                    if (position == LovmeReceiptPosition.BUBBLE_BELOW) {
                        statusLabel()
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                avatarColumn()
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}


@Composable
private fun ReceiptDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}