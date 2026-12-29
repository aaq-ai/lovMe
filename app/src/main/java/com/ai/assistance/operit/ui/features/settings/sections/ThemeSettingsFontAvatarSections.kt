package com.ai.assistance.operit.ui.features.settings.sections

import android.content.Context
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.ui.features.settings.components.AvatarPicker
import com.ai.assistance.operit.ui.features.settings.components.ChatStyleOption
import com.ai.assistance.operit.ui.features.settings.screens.theme.ThemeEditorSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun ThemeSettingsFontSection(
    cardColors: CardColors,
    context: Context,
    editorSession: ThemeEditorSession,
    useCustomFontInput: Boolean,
    fontTypeInput: String,
    systemFontNameInput: String,
    customFontPathInput: String?,
    fontScaleInput: Float,
    onPickFont: () -> Unit,
) {
    ThemeSettingsSectionTitle(
        title = stringResource(R.string.theme_font_settings),
        icon = Icons.Default.TextFields,
    )

    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = cardColors) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = context.getString(R.string.enable_custom_font),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = context.getString(R.string.use_system_or_custom_font),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = useCustomFontInput,
                    onCheckedChange = { editorSession.setBoolean("use_custom_font", it) },
                )
            }

            if (useCustomFontInput) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = context.getString(R.string.font_type_label),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = fontTypeInput == UserPreferencesManager.FONT_TYPE_SYSTEM,
                        onClick = {
                            editorSession.setString(
                                "font_type",
                                UserPreferencesManager.FONT_TYPE_SYSTEM,
                            )
                        },
                        label = { Text(context.getString(R.string.system_font)) },
                    )

                    FilterChip(
                        selected = fontTypeInput == UserPreferencesManager.FONT_TYPE_FILE,
                        onClick = {
                            editorSession.setString(
                                "font_type",
                                UserPreferencesManager.FONT_TYPE_FILE,
                            )
                        },
                        label = { Text(context.getString(R.string.custom_font_file)) },
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (fontTypeInput) {
                    UserPreferencesManager.FONT_TYPE_SYSTEM -> {
                        Text(
                            text = context.getString(R.string.select_system_font),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                UserPreferencesManager.SYSTEM_FONT_DEFAULT to
                                    stringResource(R.string.theme_font_default),
                                UserPreferencesManager.SYSTEM_FONT_SERIF to
                                    stringResource(R.string.theme_font_serif),
                                UserPreferencesManager.SYSTEM_FONT_SANS_SERIF to
                                    stringResource(R.string.theme_font_sans_serif),
                                UserPreferencesManager.SYSTEM_FONT_MONOSPACE to
                                    stringResource(R.string.theme_font_monospace),
                                UserPreferencesManager.SYSTEM_FONT_CURSIVE to
                                    stringResource(R.string.theme_font_cursive),
                            ).forEach { (fontName, displayName) ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = systemFontNameInput == fontName,
                                        onClick = {
                                            editorSession.setString("system_font_name", fontName)
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }

                    UserPreferencesManager.FONT_TYPE_FILE -> {
                        Text(
                            text = context.getString(R.string.custom_font_file_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Text(
                            text = context.getString(R.string.font_file_support_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            androidx.compose.material3.Button(
                                onClick = onPickFont,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(context.getString(R.string.select_font_file))
                            }

                            if (!customFontPathInput.isNullOrEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        editorSession.setOptionalString("custom_font_path", null)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(context.getString(R.string.clear_font))
                                }
                            }
                        }

                        if (!customFontPathInput.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text =
                                    context.getString(
                                        R.string.current_font_file_path,
                                        customFontPathInput.substringAfterLast("/"),
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                Text(
                    text =
                        context.getString(
                            R.string.font_size_scale_label,
                            String.format("%.1f", fontScaleInput),
                        ),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Slider(
                    value = fontScaleInput,
                    onValueChange = { editorSession.setFloat("font_scale", it) },
                    valueRange = 0.8f..1.5f,
                    steps = 6,
                )
            }
        }
    }
}

@Composable
internal fun ThemeSettingsAvatarSection(
    cardColors: CardColors,
    editorSession: ThemeEditorSession,
    scope: CoroutineScope,
    displayPreferencesManager: DisplayPreferencesManager,
    userAvatarUriInput: String?,
    globalUserAvatarUriInput: String?,
    onGlobalUserAvatarUriInputChange: (String?) -> Unit,
    globalUserNameInput: String?,
    onGlobalUserNameInputChange: (String?) -> Unit,
    avatarShapeInput: String,
    avatarCornerRadiusInput: Float,
    avatarDiameterInput: Float,
    avatarFrameUriInput: String?,
    avatarFrameAiUriInput: String?,
    avatarFrameRatioInput: Float,
    avatarFrameOffsetXInput: Float,
    avatarFrameOffsetYInput: Float,
    avatarFrameAiRatioInput: Float,
    avatarFrameAiOffsetXInput: Float,
    avatarFrameAiOffsetYInput: Float,
    previewUserAvatarUri: String?,
    previewAiAvatarUri: String?,
    avatarImagePicker: ManagedActivityResultLauncher<String, Uri?>,
    onAvatarPickerModeChange: (String) -> Unit,
) {
    ThemeSettingsSectionTitle(
        title = stringResource(id = R.string.avatar_customization_title),
        icon = Icons.Default.Person,
    )

    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = cardColors) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AvatarPicker(
                    label = stringResource(id = R.string.user_avatar_label),
                    avatarUri = userAvatarUriInput,
                    onAvatarChange = {
                        onAvatarPickerModeChange("user")
                        avatarImagePicker.launch("image/*")
                    },
                    onAvatarReset = {
                        editorSession.setOptionalString("custom_user_avatar_uri", null)
                    },
                )

                AvatarPicker(
                    label = stringResource(id = R.string.global_user_avatar_label),
                    avatarUri = globalUserAvatarUriInput,
                    onAvatarChange = {
                        onAvatarPickerModeChange("global_user")
                        avatarImagePicker.launch("image/*")
                    },
                    onAvatarReset = {
                        onGlobalUserAvatarUriInputChange(null)
                        scope.launch {
                            displayPreferencesManager.saveDisplaySettings(globalUserAvatarUri = "")
                        }
                    },
                )
            }

            Text(
                text = stringResource(R.string.theme_avatar_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = stringResource(id = R.string.global_user_name_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            OutlinedTextField(
                value = globalUserNameInput ?: "",
                onValueChange = { onGlobalUserNameInputChange(it) },
                label = { Text(stringResource(id = R.string.global_user_name_label)) },
                placeholder = { Text(stringResource(id = R.string.global_user_name_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                singleLine = true,
                trailingIcon = {
                    if (globalUserNameInput.isNullOrEmpty()) {
                        IconButton(
                            onClick = {
                                onGlobalUserNameInputChange("")
                                scope.launch {
                                    displayPreferencesManager.saveDisplaySettings(globalUserName = "")
                                }
                            },
                        ) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = stringResource(id = R.string.clear_action),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    displayPreferencesManager.saveDisplaySettings(
                                        globalUserName = globalUserNameInput,
                                    )
                                }
                            },
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = stringResource(id = R.string.save_action),
                            )
                        }
                    }
                },
            )

            Text(
                text = stringResource(id = R.string.global_user_name_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = stringResource(id = R.string.avatar_shape_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChatStyleOption(
                    title = stringResource(id = R.string.avatar_shape_circle),
                    selected = avatarShapeInput == UserPreferencesManager.AVATAR_SHAPE_CIRCLE,
                    modifier = Modifier.weight(1f),
                ) {
                    editorSession.setString(
                        "avatar_shape",
                        UserPreferencesManager.AVATAR_SHAPE_CIRCLE,
                    )
                }
                ChatStyleOption(
                    title = stringResource(id = R.string.avatar_shape_square),
                    selected = avatarShapeInput == UserPreferencesManager.AVATAR_SHAPE_SQUARE,
                    modifier = Modifier.weight(1f),
                ) {
                    editorSession.setString(
                        "avatar_shape",
                        UserPreferencesManager.AVATAR_SHAPE_SQUARE,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = "头像与头像框",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "用户", style = MaterialTheme.typography.labelSmall)
                    LovmeAvatarPreview(
                        avatarUri = previewUserAvatarUri,
                        diameterDp = avatarDiameterInput,
                        frameUri = avatarFrameUriInput,
                        ratioPercent = avatarFrameRatioInput,
                        offsetXDp = avatarFrameOffsetXInput,
                        offsetYDp = avatarFrameOffsetYInput,
                        shape = if (avatarShapeInput == UserPreferencesManager.AVATAR_SHAPE_SQUARE) RoundedCornerShape(avatarCornerRadiusInput.dp) else CircleShape,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "角色卡", style = MaterialTheme.typography.labelSmall)
                    LovmeAvatarPreview(
                        avatarUri = previewAiAvatarUri,
                        diameterDp = avatarDiameterInput,
                        frameUri = avatarFrameAiUriInput,
                        ratioPercent = avatarFrameAiRatioInput,
                        offsetXDp = avatarFrameAiOffsetXInput,
                        offsetYDp = avatarFrameAiOffsetYInput,
                        shape = if (avatarShapeInput == UserPreferencesManager.AVATAR_SHAPE_SQUARE) RoundedCornerShape(avatarCornerRadiusInput.dp) else CircleShape,
                    )
                }
            }

            Text(
                text = "头像直径：${avatarDiameterInput.toInt()} dp",
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = avatarDiameterInput,
                onValueChange = { v ->
                    editorSession.setFloat("avatar_diameter_dp", v.coerceIn(24f, 64f))
                },
                valueRange = 24f..64f,
                steps = 39,
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = {
                    onAvatarPickerModeChange("frame")
                    avatarImagePicker.launch("image/*")
                }) { Text("用户头像框") }
                OutlinedButton(
                    onClick = { editorSession.setOptionalString("avatar_frame_uri", null) },
                    enabled = avatarFrameUriInput != null,
                ) { Text("清除") }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = {
                    onAvatarPickerModeChange("frame_ai")
                    avatarImagePicker.launch("image/*")
                }) { Text("角色卡头像框") }
                OutlinedButton(
                    onClick = { editorSession.setOptionalString("avatar_frame_ai_uri", null) },
                    enabled = avatarFrameAiUriInput != null,
                ) { Text("清除") }
            }
            Text(
                text = "支持 PNG / APNG / GIF / WebP / JPG，原图不超过 20 MB。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            LovmeFrameTransformSliders(
                title = "用户头像框",
                diameterDp = avatarDiameterInput,
                ratioInput = avatarFrameRatioInput,
                offsetXInput = avatarFrameOffsetXInput,
                offsetYInput = avatarFrameOffsetYInput,
                ratioKey = "avatar_frame_ratio_percent",
                offsetXKey = "avatar_frame_offset_x_dp",
                offsetYKey = "avatar_frame_offset_y_dp",
                editorSession = editorSession,
            )

            LovmeFrameTransformSliders(
                title = "角色卡头像框",
                diameterDp = avatarDiameterInput,
                ratioInput = avatarFrameAiRatioInput,
                offsetXInput = avatarFrameAiOffsetXInput,
                offsetYInput = avatarFrameAiOffsetYInput,
                ratioKey = "avatar_frame_ai_ratio_percent",
                offsetXKey = "avatar_frame_ai_offset_x_dp",
                offsetYKey = "avatar_frame_ai_offset_y_dp",
                editorSession = editorSession,
            )

            AnimatedVisibility(
                visible = avatarShapeInput == UserPreferencesManager.AVATAR_SHAPE_SQUARE,
            ) {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = stringResource(id = R.string.avatar_corner_radius),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val newValue =
                                    (avatarCornerRadiusInput - 1f).coerceIn(0f, 16f)
                                editorSession.setFloat("avatar_corner_radius", newValue)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription =
                                    stringResource(id = R.string.avatar_corner_decrease),
                            )
                        }

                        Text(
                            text = "${avatarCornerRadiusInput.toInt()} dp",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )

                        OutlinedButton(
                            onClick = {
                                val newValue =
                                    (avatarCornerRadiusInput + 1f).coerceIn(0f, 16f)
                                editorSession.setFloat("avatar_corner_radius", newValue)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription =
                                    stringResource(id = R.string.avatar_corner_increase),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LovmeAvatarPreview(
    avatarUri: String?,
    diameterDp: Float,
    frameUri: String?,
    ratioPercent: Float,
    offsetXDp: Float,
    offsetYDp: Float,
    shape: Shape,
) {
    val frameSize = diameterDp * ratioPercent / 100f
    val boxSize = maxOf(diameterDp, frameSize) + 24f
    Box(
        modifier = Modifier.size(boxSize.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.size(diameterDp.dp), contentAlignment = Alignment.Center) {
            if (!avatarUri.isNullOrEmpty()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                    contentDescription = "avatar preview",
                    modifier = Modifier.fillMaxSize().clip(shape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "avatar preview",
                    modifier = Modifier.fillMaxSize(),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!frameUri.isNullOrEmpty()) {
            Image(
                painter = rememberAsyncImagePainter(model = Uri.parse(frameUri)),
                contentDescription = "frame preview",
                modifier = Modifier.size(frameSize.dp).offset(x = offsetXDp.dp, y = offsetYDp.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/**
 * 一侧头像框的三项变换：比例、左右偏移、上下偏移。
 *
 * 用户侧和角色卡侧各写各的键。以前两边共用一套，想把角色卡框放大，用户头像框跟着
 * 一起变大；想把角色卡框往上挪，用户那边也一起上移——两张框本来就要配不同的头像，
 * 尺寸和位置却绑死在一起，只能迁就其中一边。
 */
@Composable
private fun LovmeFrameTransformSliders(
    title: String,
    diameterDp: Float,
    ratioInput: Float,
    offsetXInput: Float,
    offsetYInput: Float,
    ratioKey: String,
    offsetXKey: String,
    offsetYKey: String,
    editorSession: ThemeEditorSession,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    Text(
        text = "比例：${ratioInput.toInt()}% · ${String.format("%.1f", diameterDp * ratioInput / 100f)} dp",
        style = MaterialTheme.typography.bodyMedium,
    )
    Slider(
        value = ratioInput,
        onValueChange = { v -> editorSession.setFloat(ratioKey, v.coerceIn(50f, 350f)) },
        valueRange = 50f..350f,
        steps = 29,
    )

    Text(
        text = "左右偏移：${offsetXInput.toInt()} dp",
        style = MaterialTheme.typography.bodyMedium,
    )
    Slider(
        value = offsetXInput,
        onValueChange = { v -> editorSession.setFloat(offsetXKey, v.coerceIn(-60f, 60f)) },
        valueRange = -60f..60f,
        steps = 59,
    )

    Text(
        text = "上下偏移：${offsetYInput.toInt()} dp",
        style = MaterialTheme.typography.bodyMedium,
    )
    Slider(
        value = offsetYInput,
        onValueChange = { v -> editorSession.setFloat(offsetYKey, v.coerceIn(-60f, 60f)) },
        valueRange = -60f..60f,
        steps = 59,
    )

    TextButton(
        onClick = {
            editorSession.setFloat(offsetXKey, 0f)
            editorSession.setFloat(offsetYKey, 0f)
        },
    ) {
        Text("框回头像中心")
    }
}
