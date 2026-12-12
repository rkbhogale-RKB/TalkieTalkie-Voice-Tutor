package com.talkietalkie.app.ui.splash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talkietalkie.app.ui.theme.TalkieColors
import kotlinx.coroutines.delay

@Composable
fun BrandedSplashScreen(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.75f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        )
        textAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 350)
        )
        delay(650)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(350))
    ) {
        val pulseTransition = rememberInfiniteTransition(label = "splashPulse")
        val ringScale = pulseTransition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ringScale"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            TalkieColors.IndigoDeep,
                            TalkieColors.IndigoPrimary,
                            Color(0xFF4F46E5)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .scale(ringScale.value)
                            .background(Color.White.copy(alpha = 0.12f), CircleShape)
                    )
                    Surface(
                        modifier = Modifier
                            .size(104.dp)
                            .scale(logoScale.value),
                        shape = RoundedCornerShape(30.dp),
                        color = Color.White,
                        shadowElevation = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SoundBar(heightDp = 18, color = TalkieColors.IndigoPrimary)
                            Spacer(Modifier.width(6.dp))
                            SoundBar(heightDp = 38, color = TalkieColors.CoralAccent)
                            Spacer(Modifier.width(6.dp))
                            SoundBar(heightDp = 28, color = TalkieColors.IndigoPrimary)
                            Spacer(Modifier.width(6.dp))
                            SoundBar(heightDp = 20, color = TalkieColors.EmeraldSuccess)
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    text = "TalkieTalkie",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    ),
                    modifier = Modifier.alpha(textAlpha.value)
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Speak English with confidence",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = Color.White.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier.alpha(textAlpha.value)
                )
            }
        }
    }
}

@Composable
private fun SoundBar(heightDp: Int, color: Color) {
    Box(
        modifier = Modifier
            .width(8.dp)
            .height(heightDp.dp)
            .background(color, RoundedCornerShape(50))
    )
}
