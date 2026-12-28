package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CardColor
import com.example.model.CardValue
import com.example.model.UnoCard
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.UnoBlue
import com.example.ui.theme.UnoGold
import com.example.ui.theme.UnoGreen
import com.example.ui.theme.UnoMobileTheme
import com.example.ui.theme.UnoRed
import com.example.ui.theme.UnoYellow

@Composable
fun UnoCardView(
    card: UnoCard,
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    height: Dp = 112.dp,
    isPlayable: Boolean = false,
    dimUnplayable: Boolean = false,
    rotationDegrees: Float = 0f,
    onClick: (() -> Unit)? = null,
) {
    val elevation by animateDpAsState(
        targetValue = if (isPlayable) 14.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "card_elevation",
    )
    val glowBorderColor by animateColorAsState(
        targetValue = if (isPlayable) UnoGold else Color.White.copy(alpha = 0.92f),
        label = "card_glow_border",
    )
    val cornerRadius = (width * 0.16f).coerceIn(8.dp, 16.dp)
    val shape = RoundedCornerShape(cornerRadius)

    val gradientColors = if (card.color == CardColor.WILD) {
        listOf(Color(0xFF282E4A), Color(0xFF141826), Color(0xFF0B0E18))
    } else {
        listOf(card.color.primaryColor, card.color.deepColor)
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .size(width = width, height = height)
            .alpha(if (dimUnplayable && !isPlayable) 0.56f else 1f)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = if (isPlayable) UnoGold else Color.Black,
                spotColor = if (isPlayable) UnoGold else Color.Black,
            )
            .clip(shape)
            .border(
                width = if (isPlayable) 2.5.dp else 1.5.dp,
                color = glowBorderColor,
                shape = shape,
            )
            .background(Color.White.copy(alpha = 0.95f))
            .semantics { contentDescription = card.contentDescriptionText }
            .then(clickableModifier)
            .padding(if (width >= 72.dp) 4.dp else 3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(6.dp)))
                .background(Brush.linearGradient(colors = gradientColors)),
        ) {
            // Subtle glossy sheen & tilted inner oval
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Glossy top-left highlight sweep
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.85f, h * 0.55f),
                    ),
                    cornerRadius = CornerRadius(8f, 8f),
                )

                // Signature tilted oval frame
                rotate(degrees = -22f) {
                    val ovalW = w * 0.88f
                    val ovalH = h * 0.58f
                    val ovalLeft = (w - ovalW) / 2f
                    val ovalTop = (h - ovalH) / 2f
                    if (card.color == CardColor.WILD) {
                        drawOval(
                            color = Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(ovalLeft, ovalTop),
                            size = Size(ovalW, ovalH),
                        )
                        drawOval(
                            color = Color.White.copy(alpha = 0.65f),
                            topLeft = Offset(ovalLeft, ovalTop),
                            size = Size(ovalW, ovalH),
                            style = Stroke(width = w * 0.032f),
                        )
                    } else {
                        drawOval(
                            color = Color.White.copy(alpha = 0.94f),
                            topLeft = Offset(ovalLeft, ovalTop),
                            size = Size(ovalW, ovalH),
                        )
                    }
                }
            }

            // Corner pip indicators
            val cornerText = when (card.value) {
                CardValue.WILD -> "W"
                CardValue.WILD_DRAW_FOUR -> "+4"
                CardValue.DRAW_TWO -> "+2"
                CardValue.SKIP -> "⊘"
                CardValue.REVERSE -> "⇄"
                else -> card.value.symbol
            }
            val cornerSize = (width.value * 0.17f).coerceIn(9f, 15f).sp
            Text(
                text = cornerText,
                color = Color.White,
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = cornerSize,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 5.dp, top = 3.dp),
            )
            Text(
                text = cornerText,
                color = Color.White,
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = cornerSize,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .rotate(180f)
                    .padding(start = 5.dp, top = 3.dp),
            )

            // Center artwork or numeral
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val centerBoxSize = maxWidth * 0.62f
                when (card.value) {
                    CardValue.SKIP -> SkipGlyph(
                        color = card.color.primaryColor,
                        modifier = Modifier.size(centerBoxSize),
                    )
                    CardValue.REVERSE -> ReverseGlyph(
                        color = card.color.primaryColor,
                        modifier = Modifier.size(centerBoxSize),
                    )
                    CardValue.DRAW_TWO -> DrawTwoGlyph(
                        accentColor = card.color.primaryColor,
                        deepColor = card.color.deepColor,
                        modifier = Modifier.size(centerBoxSize * 1.1f),
                    )
                    CardValue.WILD -> WildWheelGlyph(
                        modifier = Modifier.size(centerBoxSize * 1.05f),
                    )
                    CardValue.WILD_DRAW_FOUR -> WildDrawFourGlyph(
                        modifier = Modifier.size(centerBoxSize * 1.15f),
                    )
                    else -> {
                        val numberFontSize = (maxWidth.value * 0.46f).coerceIn(18f, 44f).sp
                        Text(
                            text = card.value.symbol,
                            fontFamily = RubikFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = numberFontSize,
                            color = NavyVoid.copy(alpha = 0.25f),
                            modifier = Modifier.offset(x = 1.5.dp, y = 2.dp),
                        )
                        Text(
                            text = card.value.symbol,
                            fontFamily = RubikFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = numberFontSize,
                            color = card.color.deepColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UnoCardBack(
    modifier: Modifier = Modifier,
    width: Dp = 76.dp,
    height: Dp = 112.dp,
    rotationDegrees: Float = 0f,
    label: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val cornerRadius = (width * 0.16f).coerceIn(8.dp, 16.dp)
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .size(width = width, height = height)
            .shadow(10.dp, shape)
            .clip(shape)
            .border(1.5.dp, Color.White.copy(alpha = 0.8f), shape)
            .background(Color(0xFFEAF0FF))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(6.dp)))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1A223D), Color(0xFF0A0F1F)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                rotate(degrees = -22f) {
                    val ovalW = w * 0.84f
                    val ovalH = h * 0.56f
                    drawOval(
                        brush = Brush.linearGradient(listOf(UnoRed, UnoYellow, UnoBlue)),
                        topLeft = Offset((w - ovalW) / 2f, (h - ovalH) / 2f),
                        size = Size(ovalW, ovalH),
                    )
                    drawOval(
                        color = Color(0xFF111830),
                        topLeft = Offset((w - ovalW * 0.88f) / 2f, (h - ovalH * 0.88f) / 2f),
                        size = Size(ovalW * 0.88f, ovalH * 0.88f),
                    )
                }
            }
            Text(
                text = label ?: "UNO",
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (width.value * 0.22f).coerceIn(10f, 19f).sp,
                color = UnoGold,
                modifier = Modifier.rotate(-22f),
            )
        }
    }
}

@Composable
private fun SkipGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.16f
        val r = (size.minDimension - stroke) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color, radius = r, center = c, style = Stroke(width = stroke))
        val d = r * 0.68f
        drawLine(
            color = color,
            start = Offset(c.x - d, c.y + d),
            end = Offset(c.x + d, c.y - d),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ReverseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = size.minDimension * 0.13f

        // Upper-right pointing arrow
        drawLine(
            color = color,
            start = Offset(w * 0.18f, h * 0.34f),
            end = Offset(w * 0.72f, h * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val topHead = Path().apply {
            moveTo(w * 0.60f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.34f)
            lineTo(w * 0.60f, h * 0.52f)
            close()
        }
        drawPath(topHead, color = color)

        // Lower-left pointing arrow
        drawLine(
            color = color,
            start = Offset(w * 0.82f, h * 0.66f),
            end = Offset(w * 0.28f, h * 0.66f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val bottomHead = Path().apply {
            moveTo(w * 0.40f, h * 0.48f)
            lineTo(w * 0.14f, h * 0.66f)
            lineTo(w * 0.40f, h * 0.84f)
            close()
        }
        drawPath(bottomHead, color = color)
    }
}

@Composable
private fun DrawTwoGlyph(accentColor: Color, deepColor: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cw = size.width * 0.46f
            val ch = size.height * 0.62f
            drawRoundRect(
                color = deepColor,
                topLeft = Offset(size.width * 0.16f, size.height * 0.12f),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(8f, 8f),
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(size.width * 0.16f, size.height * 0.12f),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 3f),
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(size.width * 0.38f, size.height * 0.26f),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(8f, 8f),
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(size.width * 0.38f, size.height * 0.26f),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 3f),
            )
        }
        Text(
            text = "+2",
            fontFamily = RubikFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            color = Color.White,
            modifier = Modifier.offset(x = 6.dp, y = 4.dp),
        )
    }
}

@Composable
private fun WildWheelGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val diameter = size.minDimension * 0.92f
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        drawArc(UnoRed, 180f, 90f, true, topLeft = topLeft, size = arcSize)
        drawArc(UnoYellow, 270f, 90f, true, topLeft = topLeft, size = arcSize)
        drawArc(UnoGreen, 90f, 90f, true, topLeft = topLeft, size = arcSize)
        drawArc(UnoBlue, 0f, 90f, true, topLeft = topLeft, size = arcSize)
        drawCircle(color = Color.White, radius = diameter * 0.16f)
        drawCircle(color = NavyVoid, radius = diameter * 0.08f)
    }
}

@Composable
private fun WildDrawFourGlyph(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colors = listOf(UnoRed, UnoYellow, UnoGreen, UnoBlue)
            val cw = size.width * 0.34f
            val ch = size.height * 0.50f
            val positions = listOf(
                Offset(size.width * 0.10f, size.height * 0.28f),
                Offset(size.width * 0.26f, size.height * 0.14f),
                Offset(size.width * 0.44f, size.height * 0.22f),
                Offset(size.width * 0.56f, size.height * 0.36f),
            )
            colors.forEachIndexed { idx, color ->
                drawRoundRect(
                    color = color,
                    topLeft = positions[idx],
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = positions[idx],
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 2.5f),
                )
            }
        }
        Surface(
            color = NavyVoid.copy(alpha = 0.85f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(
                text = "+4",
                fontFamily = RubikFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = UnoGold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B1020)
@Composable
private fun UnoCardsPreview() {
    UnoMobileTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UnoCardView(UnoCard("1", CardColor.RED, CardValue.SKIP), width = 66.dp, height = 98.dp, isPlayable = true)
            UnoCardView(UnoCard("2", CardColor.BLUE, CardValue.REVERSE), width = 66.dp, height = 98.dp)
            UnoCardView(UnoCard("3", CardColor.GREEN, CardValue.DRAW_TWO), width = 66.dp, height = 98.dp)
            UnoCardView(UnoCard("4", CardColor.WILD, CardValue.WILD), width = 66.dp, height = 98.dp)
            UnoCardView(UnoCard("5", CardColor.WILD, CardValue.WILD_DRAW_FOUR), width = 66.dp, height = 98.dp)
        }
    }
}
