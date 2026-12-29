package com.example.smartclick.app.features.cast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.model.PlaylistStatus

@Composable
fun CastControlBar(
    viewModel: CastViewModel,
    pulseScale: Float,
    onNavigateToDevices: () -> Unit,
    onStop: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    val uiState by viewModel.uiState.collectAsState()

    val visible = uiState.isCasting ||
        uiState.requestState == CastRequestState.ERROR ||
        uiState.playbackState != CastPlaybackState.IDLE
    if (!visible) return

    val isError = uiState.requestState == CastRequestState.ERROR ||
        uiState.playlist.status == PlaylistStatus.ERROR ||
        uiState.playbackState == CastPlaybackState.ERROR
    val totalItems = if (uiState.playlist.items.isNotEmpty()) uiState.playlist.items.size else 1
    val currentIndex = uiState.playlist.currentIndex
    val controls = CastControlsLogic.computeControls(
        mimeType = uiState.playlist.currentItem?.mimeType
            ?: uiState.mediaItems.firstOrNull { it.id == uiState.castingMediaId }?.mimeType,
        totalItems = totalItems,
        currentIndex = currentIndex,
        playbackState = uiState.playbackState,
        playlistStatus = uiState.playlist.status,
        userPaused = uiState.userPaused,
        isError = isError
    )

    val stateText = stringResource(
        when {
            uiState.playbackState == CastPlaybackState.PLAYING -> R.string.cast_state_playing
            uiState.requestState == CastRequestState.PREPARING -> R.string.cast_state_preparing
            uiState.requestState == CastRequestState.SENT -> R.string.cast_state_sent
            uiState.requestState == CastRequestState.ERROR -> R.string.cast_state_error
            else -> R.string.cast_state_idle
        }
    )
    val title = if (totalItems > 1) "$stateText \u00B7 ${currentIndex + 1}/$totalItems" else stateText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.acDim)
            .border(1.dp, colors.acc.copy(alpha = 0.26f))
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .scale(pulseScale)
                .background(
                    when (uiState.playbackState) {
                        CastPlaybackState.PLAYING -> colors.green
                        CastPlaybackState.PAUSED -> Color(0xFFFF9800)
                        CastPlaybackState.ERROR -> colors.red
                        else -> colors.acc
                    },
                    CircleShape
                )
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.tx1,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.casting_to_tv, uiState.activeTvName ?: "TV"),
                color = colors.tx2,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val errorAction = uiState.errorAction
        if (errorAction != null && errorAction != CastErrorAction.NONE) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) {
                        when (errorAction) {
                            CastErrorAction.RETRY -> viewModel.retry()
                            CastErrorAction.REPAIR_DEVICE -> onNavigateToDevices()
                            CastErrorAction.CHOOSE_MEDIA -> viewModel.requestMediaPicker()
                            else -> Unit
                        }
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        when (errorAction) {
                            CastErrorAction.REPAIR_DEVICE -> R.string.cast_action_repair
                            CastErrorAction.CHOOSE_MEDIA -> R.string.cast_action_choose
                            else -> R.string.cast_action_retry
                        }
                    ),
                    color = colors.acc,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (controls.showPlayPause) {
            RoundControl(
                icon = if (controls.isPlaying) R.drawable.ic_cast_pause else R.drawable.ic_cast_play,
                label = stringResource(if (controls.isPlaying) R.string.cast_pause else R.string.cast_play),
                container = colors.acc,
                tint = Color.White,
                onClick = { if (controls.isPlaying) viewModel.pause() else viewModel.play() }
            )
        }
        if (controls.showNext) {
            RoundControl(
                icon = R.drawable.ic_cast_next,
                label = stringResource(R.string.cast_next),
                container = colors.surf,
                tint = colors.tx1,
                enabled = controls.nextEnabled,
                onClick = { viewModel.nextPlaylist() }
            )
        }
        RoundControl(
            icon = R.drawable.ic_cast_stop,
            label = stringResource(R.string.stop),
            container = Color.Transparent,
            tint = colors.red,
            onClick = onStop
        )
    }
}

@Composable
private fun RoundControl(
    icon: Int,
    label: String,
    container: Color,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(container, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
