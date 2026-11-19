package com.example.smartclick.app.features.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.core.ui.theme.Typography
import com.example.smartclick.app.ads.findActivity
import com.example.smartclick.app.ads.AdPreloader
import com.example.smartclick.app.ads.AppOpenAdManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.smartclick.app.core.ui.theme.onboardingBackground

@Composable
fun SplashScreen(
    delayMs: Long = 2200L,
    onNext: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors

    var visible by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.7f,
        animationSpec = tween(
            durationMillis = 600,
            easing = FastOutSlowInEasing
        ),
        label = "IconScale"
    )

    val context = androidx.compose.ui.platform.LocalContext.current
    var step1Done by remember { mutableStateOf(false) }
    var step2Done by remember { mutableStateOf(false) }
    var step3Done by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        val startTime = System.currentTimeMillis()
        val application = context.applicationContext as android.app.Application
        val entryPoint = dagger.hilt.android.EntryPointAccessors.fromApplication(application, com.example.smartclick.app.SmartClickApplication.ApplicationEntryPoint::class.java)
        val activity = context.findActivity()

        // Step 1: DataStore settings loaded
        val settings = withTimeoutOrNull(AdPreloader.APP_PRELOAD_MAX_WAIT_MS) {
            entryPoint.settingsRepository.settings.first()
        }
        step1Done = true

        val isOnboarded = settings?.onboardingCompleted == true
        val minDisplayTime = if (isOnboarded) 1000L else delayMs

        // Step 2: Ad SDK initialized
        step2Done = true

        // Step 3: Ad preloading and cold-start reopen wait (up to AdPreloader.APP_PRELOAD_MAX_WAIT_MS total)
        if (activity != null) {
            withTimeoutOrNull(AdPreloader.APP_PRELOAD_MAX_WAIT_MS) {
                val preloadJob = async {
                    while (!AdPreloader.isPreloadFinished && !AppOpenAdManager.hasAd()) {
                        delay(50)
                    }
                }
                val reopenJob = async {
                    AppOpenAdManager.tryShowColdStartReopen(
                        activity = activity,
                        settingsRepository = entryPoint.settingsRepository,
                        subscriptionRepository = entryPoint.subscriptionRepository
                    )
                }
                awaitAll(preloadJob, reopenJob)
            }
        } else {
            withTimeoutOrNull(AdPreloader.APP_PRELOAD_MAX_WAIT_MS) {
                while (!AdPreloader.isPreloadFinished) {
                    delay(50)
                }
            }
        }
        step3Done = true

        // Ensure minimum display time is respected even when App Open is skipped / ineligible
        val elapsed = System.currentTimeMillis() - startTime
        if (elapsed < minDisplayTime) {
            delay(minDisplayTime - elapsed)
        }
        onNext()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onboardingBackground()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(120.dp)
                    .scale(scale)
                    .shadow(
                        elevation = 20.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = colors.acGlow,
                        spotColor = colors.acGlow
                    )
                    .clip(RoundedCornerShape(28.dp))
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = colors.tx1,
                    style = Typography.headlineLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.universal_remote_subtitle),
                    color = colors.tx2,
                    style = Typography.bodyLarge
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val progressStates = listOf(step1Done, step2Done, step3Done)
                repeat(3) { i ->
                    val isActive = progressStates[i]
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (isActive) 24.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (isActive) colors.acc else colors.tx3)
                    )
                }
            }
        }
    }
}
