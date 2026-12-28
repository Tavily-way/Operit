package com.ai.assistance.operit.ui.features.chat.components.style.input.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/**
 * 输入框上方那一行：她自己写的心声。
 * 平时只露一对爪印和一个小箭头，点开才摊开写的地方；不写也照样能发消息。
 */
@Composable
fun UserHeartRow(
    heart: TextFieldValue,
    onHeartChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    var expanded by remember { mutableStateOf(false) }
    val iconTint = tint.copy(alpha = 0.6f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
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
                imageVector =
                    if (expanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = iconTint,
            )
        }

        if (expanded) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 2.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tint.copy(alpha = 0.10f))
                        .border(
                            width = 1.dp,
                            color = tint.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .heightIn(min = 44.dp, max = 132.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (heart.text.isEmpty()) {
                    Text(
                        text = "写点心里话，选填，不写也能发",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tint.copy(alpha = 0.6f),
                    )
                }
                BasicTextField(
                    value = heart,
                    onValueChange = onHeartChange,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = tint.copy(alpha = 0.95f),
                        ),
                    cursorBrush = SolidColor(tint.copy(alpha = 0.9f)),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
