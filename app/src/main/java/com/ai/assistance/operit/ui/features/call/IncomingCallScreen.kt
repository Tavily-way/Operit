package com.ai.assistance.operit.ui.features.call

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.data.model.ActivePrompt
import com.ai.assistance.operit.data.preferences.ActivePromptManager
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import kotlinx.coroutines.flow.flowOf

private val IncomingBg = Color(0xFF16161A)
private val IncomingText = Color(0xFFEDEEF1)
private val IncomingDim = Color(0xFF8A8D95)
private val AcceptGreen = Color(0xFF34C759)

/** 来电页：整屏，上面他是谁，下面接听 / 拒绝。 */
@Composable
fun IncomingCallScreen(
    peerName: String,
    reason: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val context = LocalContext.current

    val activePromptManager = remember { ActivePromptManager.getInstance(context) }
    val activePrompt by
        activePromptManager.activePromptFlow.collectAsState(
            initial = ActivePrompt.CharacterCard(CharacterCardManager.DEFAULT_CHARACTER_CARD_ID)
        )
    val cardId = (activePrompt as? ActivePrompt.CharacterCard)?.id
    val prefs = remember { UserPreferencesManager.getInstance(context) }
    val avatarFlow =
        remember(cardId) {
            if (cardId.isNullOrBlank()) flowOf(null)
            else prefs.getAiAvatarForCharacterCardFlow(cardId)
        }
    val avatarUri by avatarFlow.collectAsState(initial = null)

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(IncomingBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(64.dp))
        Text("来电", color = IncomingDim, fontSize = 13.sp)

        Spacer(modifier = Modifier.height(40.dp))
        Box(
            modifier =
                Modifier.size(132.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUri.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Default.Mic, contentDescription = null, tint = IncomingDim, modifier = Modifier.size(40.dp))
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = peerName,
            color = IncomingText,
            fontSize = 34.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = reason,
            color = IncomingDim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 56.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IncomingKey(
                color = Color(0xFFE5484D),
                icon = { Icon(Icons.Default.CallEnd, contentDescription = "拒绝", tint = Color.White, modifier = Modifier.size(28.dp)) },
                label = "拒绝",
                onClick = onDecline,
            )
            IncomingKey(
                color = AcceptGreen,
                icon = { Icon(Icons.Default.Call, contentDescription = "接听", tint = Color.White, modifier = Modifier.size(28.dp)) },
                label = "接听",
                onClick = onAccept,
            )
        }
    }
}

@Composable
private fun IncomingKey(
    color: Color,
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(color).clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(label, color = IncomingText.copy(alpha = 0.75f), fontSize = 12.sp)
    }
}
