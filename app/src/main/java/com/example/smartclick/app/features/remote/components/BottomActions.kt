package com.example.smartclick.app.features.remote.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.voice.SpeechState

@Composable
fun BottomActions(
    speechState: SpeechState = SpeechState.Idle,
    onStartVoice: () -> Unit = {},
    onStopVoice: () -> Unit = {},
    onDeleteScreenshot: () -> Unit = {},
    onTakeScreenshot: () -> Unit = {},
    onScreenshotConfig: () -> Unit = {}
) {
    val colors = SmartClickThemeTokens.colors
    val voiceText = stringResource(R.string.voice_action)
    val boxColor = colors.acc.copy(alpha = 0.12f)
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp)).background(colors.surf)
            .border(1.dp, colors.tx2.copy(alpha = .18f), RoundedCornerShape(14.dp)),
        horizontalArrangement = Arrangement.Start
    ) {
        listOf(Triple(R.drawable.trash, R.string.delete, onDeleteScreenshot), Triple(R.drawable.camera, R.string.shot, onTakeScreenshot), Triple(R.drawable.settings, R.string.config, onScreenshotConfig)).forEach { (icon, label, action) ->
            Column(Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = action).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(painterResource(icon), contentDescription = stringResource(label), tint = colors.acc, modifier = Modifier.size(22.dp))
                Text(stringResource(label), color = colors.tx2, fontSize = 10.sp)
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp))
            .background(boxColor).border(1.dp, colors.acc.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = { onStartVoice() }) },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(id = R.drawable.microphone), contentDescription = stringResource(R.string.voice_action), tint = colors.acc, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = voiceText, color = colors.acc, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    Spacer(modifier = Modifier.height(24.dp))
}
