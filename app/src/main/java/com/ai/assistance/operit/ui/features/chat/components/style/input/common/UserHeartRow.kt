package com.ai.assistance.operit.ui.features.chat.components.style.input.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.waterGlass

/**
 * 输入框上方那一行：她自己写的心声。
 * 平时只露一对爪印和一个小箭头；点开是浮在上面的小窗，
 * 不占输入区高度、不把输入框往下挤，写完关掉就跟着下一条消息发出去。
 */
@Composable
fun UserHeartRow(
    heart: TextFieldValue,
    onHeartChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    var showEditor by remember { mutableStateOf(false) }
    val iconTint = tint.copy(alpha = 0.6f)
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val glassWater = themeSnapshot.heartEditorWaterGlass
    val glassLiquid = themeSnapshot.heartEditorLiquidGlass
    val glassOn = glassWater || glassLiquid
    val editorShape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showEditor = true }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = iconTint,
            )
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = null,
                modifier = Modifier.size(11.dp).padding(start = 1.dp),
                tint = iconTint,
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = iconTint,
            )
        }
    }

    if (showEditor) {
        Dialog(onDismissRequest = { showEditor = false }) {
            // 材质她在「设置 → 主题 → 输入」里自己挑：磨砂 / 液体玻璃 / 都不开就是实底
            Box(
                modifier =
                    Modifier
                        .waterGlass(
                            enabled = glassWater,
                            shape = editorShape,
                            containerColor = MaterialTheme.colorScheme.surface,
                            shadowElevation = 12.dp,
                        )
                        .liquidGlass(
                            enabled = glassLiquid,
                            shape = editorShape,
                            containerColor = MaterialTheme.colorScheme.surface,
                            shadowElevation = 12.dp,
                            enableLens = false,
                        )
                        .clip(editorShape)
                        .background(
                            if (glassOn) {
                                Color.Transparent
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "心里话（选填）",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "写下这条消息没说出口的部分，小克看得到。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .heightIn(min = 96.dp, max = 260.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (heart.text.isEmpty()) {
                            Text(
                                text = "比如：其实我有点不好意思说……",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            )
                        }
                        BasicTextField(
                            value = heart,
                            onValueChange = onHeartChange,
                            textStyle =
                                MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (heart.text.isNotEmpty()) {
                            TextButton(onClick = { onHeartChange(TextFieldValue("")) }) {
                                Text("清空")
                            }
                        }
                        TextButton(onClick = { showEditor = false }) {
                            Text("好了")
                        }
                    }
                }
            }
        }
    }
}
