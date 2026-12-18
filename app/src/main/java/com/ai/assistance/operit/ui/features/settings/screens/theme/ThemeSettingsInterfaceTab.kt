package com.ai.assistance.operit.ui.features.settings.screens.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.ui.features.chat.components.ChatHeaderStyle
import androidx.compose.material3.CardColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ai.assistance.operit.ui.features.settings.components.ColorPickerDialog
import com.ai.assistance.operit.ui.features.settings.sections.ThemeSettingsColorContentMode
import com.ai.assistance.operit.ui.features.settings.sections.ThemeSettingsColorCustomizationSection
import com.ai.assistance.operit.ui.main.components.rememberNavigationDrawerAppearance
import kotlinx.coroutines.launch

@Composable
internal fun ThemeSettingsInterfaceTab(
    shared: ThemeSettingsShared,
    cardColors: CardColors,
) {
    ThemeSettingsInterfaceColorPanel(
        shared = shared,
        cardColors = cardColors,
    )
}


@Composable
private fun ThemeSettingsInterfaceColorPanel(
    shared: ThemeSettingsShared,
    cardColors: CardColors,
) {
    val editorSession = shared.editorSession
    val navigationDrawerAppearance = rememberNavigationDrawerAppearance()
    val defaultPrimaryColor = Color.Magenta.toArgb()
    val defaultSecondaryColor = Color.Blue.toArgb()
    val defaultNavigationDrawerBackgroundColor = MaterialTheme.colorScheme.surface.toArgb()
    val defaultNavigationDrawerAccentColor = navigationDrawerAppearance.titleColor.toArgb()
    val defaultStatusBarColor = MaterialTheme.colorScheme.surface.toArgb()
    val defaultAppBarColor = MaterialTheme.colorScheme.surface.toArgb()
    val defaultHeaderIconColor = Color.Gray.toArgb()

    val values by editorSession.values.collectAsState()
    val statusBarHiddenInput = values.requiredBoolean("status_bar_hidden")
    val statusBarTransparentInput = values.requiredBoolean("status_bar_transparent")
    val useCustomStatusBarColorInput = values.requiredBoolean("use_custom_status_bar_color")
    val customStatusBarColorInput =
        values.int("custom_status_bar_color") ?: defaultStatusBarColor
    val toolbarTransparentInput = values.requiredBoolean("toolbar_transparent")
    val useCustomAppBarColorInput = values.requiredBoolean("use_custom_app_bar_color")
    val customAppBarColorInput = values.int("custom_app_bar_color") ?: defaultAppBarColor
    val navigationDrawerWaterGlassInput =
        values.requiredBoolean("navigation_drawer_water_glass")
    val navigationDrawerButtonLiquidGlassInput =
        values.requiredBoolean("navigation_drawer_button_liquid_glass")
    val useCustomNavigationDrawerBackgroundColorInput =
        values.requiredBoolean("use_custom_navigation_drawer_background_color")
    val navigationDrawerBackgroundColorInput =
        values.int("custom_navigation_drawer_background_color")
            ?: defaultNavigationDrawerBackgroundColor
    val useCustomNavigationDrawerAccentColorInput =
        values.requiredBoolean("use_custom_navigation_drawer_accent_color")
    val navigationDrawerAccentColorInput =
        values.int("custom_navigation_drawer_accent_color")
            ?: defaultNavigationDrawerAccentColor
    val chatHeaderTransparentInput = values.requiredBoolean("chat_header_transparent")
    val chatHeaderOverlayModeInput = values.requiredBoolean("chat_header_overlay_mode")
    val forceAppBarContentColorInput =
        values.requiredBoolean("force_app_bar_content_color_enabled")
    val appBarContentColorModeInput = values.requiredString("app_bar_content_color_mode")
    val historyIconColorInput =
        values.int("chat_header_history_icon_color") ?: defaultHeaderIconColor
    val pipIconColorInput = values.int("chat_header_pip_icon_color") ?: defaultHeaderIconColor
    val useCustomColorsInput = values.requiredBoolean("use_custom_colors")
    val primaryColorInput = values.int("custom_primary_color") ?: defaultPrimaryColor
    val secondaryColorInput = values.int("custom_secondary_color") ?: defaultSecondaryColor
    val onColorModeInput = values.requiredString("on_color_mode")
    val recentColors by editorSession.recentColorsFlow.collectAsState(initial = emptyList())
    var showColorPicker by remember { mutableStateOf(false) }
    var currentColorPickerMode by remember { mutableStateOf("primary") }

    ThemeSettingsColorCustomizationSection(
        cardColors = cardColors,
        editorSession = editorSession,
        statusBarHiddenInput = statusBarHiddenInput,
        statusBarTransparentInput = statusBarTransparentInput,
        useCustomStatusBarColorInput = useCustomStatusBarColorInput,
        customStatusBarColorInput = customStatusBarColorInput,
        toolbarTransparentInput = toolbarTransparentInput,
        useCustomAppBarColorInput = useCustomAppBarColorInput,
        customAppBarColorInput = customAppBarColorInput,
        navigationDrawerWaterGlassInput = navigationDrawerWaterGlassInput,
        navigationDrawerButtonLiquidGlassInput = navigationDrawerButtonLiquidGlassInput,
        useCustomNavigationDrawerBackgroundColorInput = useCustomNavigationDrawerBackgroundColorInput,
        navigationDrawerBackgroundColorInput = navigationDrawerBackgroundColorInput,
        useCustomNavigationDrawerAccentColorInput = useCustomNavigationDrawerAccentColorInput,
        navigationDrawerAccentColorInput = navigationDrawerAccentColorInput,
        chatHeaderTransparentInput = chatHeaderTransparentInput,
        chatHeaderOverlayModeInput = chatHeaderOverlayModeInput,
        forceAppBarContentColorInput = forceAppBarContentColorInput,
        appBarContentColorModeInput = appBarContentColorModeInput,
        chatHeaderHistoryIconColorInput = historyIconColorInput,
        chatHeaderPipIconColorInput = pipIconColorInput,
        useCustomColorsInput = useCustomColorsInput,
        primaryColorInput = primaryColorInput,
        secondaryColorInput = secondaryColorInput,
        onColorModeInput = onColorModeInput,
        onShowColorPicker = {
            currentColorPickerMode = it
            showColorPicker = true
        },
        contentMode = ThemeSettingsColorContentMode.INTERFACE,
    )

    // 聊天顶栏气泡：玻璃 / 磨砂，选完立即生效
    val ctx = LocalContext.current
    ChatHeaderStyle.ensureLoaded(ctx)
    var bubbleChoice by remember { mutableStateOf(ChatHeaderStyle.bubbleStyle.value) }
    Card(
        colors = cardColors,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "聊天顶栏气泡",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "头像和右上角三条杠的底色。玻璃能透出壁纸，磨砂更实一点。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = bubbleChoice == ChatHeaderStyle.BUBBLE_GLASS,
                    onClick = {
                        ChatHeaderStyle.setBubbleStyle(ctx, ChatHeaderStyle.BUBBLE_GLASS)
                        bubbleChoice = ChatHeaderStyle.BUBBLE_GLASS
                    }
                )
                Text(text = "玻璃", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.width(20.dp))
                RadioButton(
                    selected = bubbleChoice == ChatHeaderStyle.BUBBLE_FROSTED,
                    onClick = {
                        ChatHeaderStyle.setBubbleStyle(ctx, ChatHeaderStyle.BUBBLE_FROSTED)
                        bubbleChoice = ChatHeaderStyle.BUBBLE_FROSTED
                    }
                )
                Text(text = "磨砂", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    // 通话浮卡：底色可选，选完立即生效
    com.ai.assistance.operit.ui.features.call.CallBarStyle.ensureLoaded(ctx)
    var callBarColor by remember { mutableStateOf(com.ai.assistance.operit.ui.features.call.CallBarStyle.barColor.value) }
    Card(
        colors = cardColors,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "通话浮卡", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "通话收起来那条小胶囊的底色，字色会自动跟着深浅变。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            // 材质：玻璃 / 磨砂 / 纯色
            var callBarStyle by remember {
                mutableStateOf(com.ai.assistance.operit.ui.features.call.CallBarStyle.barStyle.value)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf(
                    com.ai.assistance.operit.ui.features.call.CallBarStyle.STYLE_GLASS to "玻璃",
                    com.ai.assistance.operit.ui.features.call.CallBarStyle.STYLE_FROSTED to "磨砂",
                    com.ai.assistance.operit.ui.features.call.CallBarStyle.STYLE_SOLID to "纯色",
                ).forEachIndexed { index, (value, label) ->
                    if (index > 0) Spacer(modifier = Modifier.width(14.dp))
                    RadioButton(
                        selected = callBarStyle == value,
                        onClick = {
                            com.ai.assistance.operit.ui.features.call.CallBarStyle.setBarStyle(ctx, value)
                            callBarStyle = value
                        }
                    )
                    Text(text = label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                text = "玻璃能透出壁纸，磨砂更实，纯色最实。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                com.ai.assistance.operit.ui.features.call.CallBarStyle.presets.forEach { (argb, _) ->
                    val selected = callBarColor == argb
                    Box(
                        modifier =
                            Modifier.size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color =
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    com.ai.assistance.operit.ui.features.call.CallBarStyle.setBarColor(ctx, argb)
                                    callBarColor = argb
                                }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "当前：" + (com.ai.assistance.operit.ui.features.call.CallBarStyle.presets.firstOrNull { it.first == callBarColor }?.second ?: "自定义"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(12.dp))

            // 他主动打来
            com.ai.assistance.operit.core.call.CallInviteScheduler.ensureLoaded(ctx)
            var inviteOn by remember {
                mutableStateOf(com.ai.assistance.operit.core.call.CallInviteScheduler.enabled.value)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "允许他主动打来", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "你安静 12 分钟以上他才会打；两次之间隔 30 分钟；23:00–08:00 不打；每天最多 3 次。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = inviteOn,
                    onCheckedChange = {
                        com.ai.assistance.operit.core.call.CallInviteScheduler.setEnabled(ctx, it)
                        inviteOn = it
                    }
                )
            }
        }
    }

    if (showColorPicker) {
        ColorPickerDialog(
            showColorPicker = showColorPicker,
            currentColorPickerMode = currentColorPickerMode,
            primaryColorInput = primaryColorInput,
            secondaryColorInput = secondaryColorInput,
            statusBarColorInput = customStatusBarColorInput,
            appBarColorInput = customAppBarColorInput,
            navigationDrawerBackgroundColorInput = navigationDrawerBackgroundColorInput,
            navigationDrawerAccentColorInput = navigationDrawerAccentColorInput,
            historyIconColorInput = historyIconColorInput,
            pipIconColorInput = pipIconColorInput,
            cursorUserBubbleColorInput = MaterialTheme.colorScheme.primaryContainer.toArgb(),
            bubbleUserBubbleColorInput = MaterialTheme.colorScheme.primaryContainer.toArgb(),
            bubbleAiBubbleColorInput = MaterialTheme.colorScheme.surface.toArgb(),
            bubbleUserTextColorInput = MaterialTheme.colorScheme.onPrimaryContainer.toArgb(),
            bubbleAiTextColorInput = MaterialTheme.colorScheme.onSurface.toArgb(),
            recentColors = recentColors,
            onColorSelected = { primary,
                secondary,
                statusBar,
                appBar,
                navigationDrawerBackground,
                navigationDrawerAccent,
                historyIcon,
                pipIcon,
                _,
                _,
                _,
                _,
                _ ->
                updateDraftThemeColor(
                    shared = shared,
                    currentColorPickerMode = currentColorPickerMode,
                    primaryColor = primary,
                    secondaryColor = secondary,
                    statusBarColor = statusBar,
                    appBarColor = appBar,
                    navigationDrawerBackgroundColor = navigationDrawerBackground,
                    navigationDrawerAccentColor = navigationDrawerAccent,
                    historyIconColor = historyIcon,
                    pipIconColor = pipIcon,
                )
            },
            onDismiss = { showColorPicker = false },
        )
    }
}

private fun updateDraftThemeColor(
    shared: ThemeSettingsShared,
    currentColorPickerMode: String,
    primaryColor: Int?,
    secondaryColor: Int?,
    statusBarColor: Int?,
    appBarColor: Int?,
    navigationDrawerBackgroundColor: Int?,
    navigationDrawerAccentColor: Int?,
    historyIconColor: Int?,
    pipIconColor: Int?,
) {
    val selectedColor =
        primaryColor ?: secondaryColor ?: statusBarColor ?: appBarColor
            ?: navigationDrawerBackgroundColor ?: navigationDrawerAccentColor
            ?: historyIconColor ?: pipIconColor
    val editorSession = shared.editorSession
    selectedColor?.let { shared.scope.launch { editorSession.addRecentColor(it) } }
    when (currentColorPickerMode) {
        "primary" -> primaryColor?.let { editorSession.setInt("custom_primary_color", it) }
        "secondary" -> secondaryColor?.let { editorSession.setInt("custom_secondary_color", it) }
        "statusBar" -> statusBarColor?.let { editorSession.setInt("custom_status_bar_color", it) }
        "appBar" -> appBarColor?.let { editorSession.setInt("custom_app_bar_color", it) }
        "navigationDrawerBackground" -> navigationDrawerBackgroundColor?.let {
            editorSession.setInt("custom_navigation_drawer_background_color", it)
        }
        "navigationDrawerAccent" -> navigationDrawerAccentColor?.let {
            editorSession.setInt("custom_navigation_drawer_accent_color", it)
        }
        "historyIcon" -> historyIconColor?.let {
            editorSession.setInt("chat_header_history_icon_color", it)
        }
        "pipIcon" -> pipIconColor?.let {
            editorSession.setInt("chat_header_pip_icon_color", it)
        }
    }
}
