package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.UnoCard
import com.example.ui.components.PhaseBadge
import com.example.ui.components.UnoCardView
import com.example.ui.components.UnoColorStrip
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoMobileTheme
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        delay(1750)
        onFinished()
    }

    val floatAnim = rememberInfiniteTransition(label = "splash_float")
    val fanOffset by floatAnim.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fan_offset",
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_home_hero_bg_1798389236945)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBackground)
            .testTag("splash_screen")
            .clickable(onClick = onFinished),
    ) {
        AsyncImage(
            model = R.drawable.img_home_hero_bg_1798389236945,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            NavyVoid.copy(alpha = 0.4f),
                            NavyBackground.copy(alpha = 0.65f),
                            NavyVoid.copy(alpha = 0.92f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PhaseBadge()
            Spacer(modifier = Modifier.height(28.dp))

            // Animated fanned UNO card emblem
            Box(
                modifier = Modifier
                    .height(150.dp)
                    .width(220.dp)
                    .graphicsLayer { translationY = fanOffset },
                contentAlignment = Alignment.Center,
            ) {
                UnoCardView(
                    card = UnoCard("s_red", CardColor.RED, CardValue.REVERSE),
                    width = 78.dp,
                    height = 116.dp,
                    rotationDegrees = -22f,
                    modifier = Modifier.offset(x = (-54).dp, y = 12.dp),
                )
                UnoCardView(
                    card = UnoCard("s_blue", CardColor.BLUE, CardValue.DRAW_TWO),
                    width = 78.dp,
                    height = 116.dp,
                    rotationDegrees = 22f,
                    modifier = Modifier.offset(x = 54.dp, y = 12.dp),
                )
                UnoCardView(
                    card = UnoCard("s_wild", CardColor.WILD, CardValue.WILD_DRAW_FOUR),
                    width = 86.dp,
                    height = 126.dp,
                    isPlayable = true,
                    rotationDegrees = 0f,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "UNO",
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 54.sp,
                letterSpacing = 4.sp,
                color = TextPrimary,
            )
            Text(
                text = "MOBILE",
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = 10.sp,
                color = UnoGold,
                modifier = Modifier.offset(y = (-6).dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            UnoColorStrip()
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(36.dp))
            LinearProgressIndicator(
                color = UnoGold,
                trackColor = NavySurfaceHigh,
                modifier = Modifier
                    .width(160.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }

        Text(
            text = stringResource(R.string.splash_tap_to_start),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    UnoMobileTheme {
        SplashScreen(onFinished = {})
    }
}
