package com.example.smartclick.app.features.onboarding

import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens

@Composable
fun LoadingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "loadingDots")
    val description = stringResource(R.string.auth_loading)

    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(3) { index ->
            val startOffset = StartOffset(index * 150)
            val scale = transition.animateFloat(
                initialValue = 0.6f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1050
                        0.6f at 0
                        1f at 420
                        0.6f at 1050
                    },
                    initialStartOffset = startOffset
                ),
                label = "loadingDotScale$index"
            )
            val alpha = transition.animateFloat(
                initialValue = 0.65f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1050
                        0.65f at 0
                        1f at 420
                        0.65f at 1050
                    },
                    initialStartOffset = startOffset
                ),
                label = "loadingDotAlpha$index"
            )

            Box(
                modifier = Modifier
                    .size(8.dp)
                    .scale(scale.value)
                    .alpha(alpha.value)
                    .background(SmartClickThemeTokens.colors.acc, CircleShape)
            )
        }
    }
}
