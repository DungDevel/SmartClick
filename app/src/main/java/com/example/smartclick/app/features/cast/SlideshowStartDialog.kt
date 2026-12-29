package com.example.smartclick.app.features.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens

private val PHOTO_SECONDS = listOf(3, 5, 10, 15, 30)

@Composable
fun SlideshowStartDialog(
    initialSeconds: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    var selected by remember { mutableStateOf(initialSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surf,
        title = { Text(stringResource(R.string.cast_slideshow_settings), color = colors.tx1) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.cast_slideshow_photo_duration), color = colors.tx1)
                PHOTO_SECONDS.forEach { seconds ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.RadioButton) { selected = seconds },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = seconds == selected, onClick = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.cast_seconds, seconds), color = colors.tx1)
                    }
                }
                Text(stringResource(R.string.cast_slideshow_video_note), color = colors.tx2, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text(stringResource(R.string.cast_slideshow_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
