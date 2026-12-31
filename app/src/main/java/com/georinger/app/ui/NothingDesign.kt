package com.georinger.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ambient luminous dark backdrop designed for Apple-style Liquid Glass refraction.
 * Soft radial light pools sit behind translucent frosted cards so every surface feels alive.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    isMonitoringActive: Boolean = false
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (isDark) {
            drawRect(color = Color(0xFF040507))

            // Top-left luminous Nothing Red / ember aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GeoColors.NothingRed.copy(alpha = if (isMonitoringActive) 0.34f else 0.18f),
                        GeoColors.NothingRed.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.15f, h * 0.12f),
                    radius = w * 0.95f
                ),
                radius = w * 0.95f,
                center = Offset(w * 0.15f, h * 0.12f)
            )

            // Mid-right cool silver-ice glass refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9FB4D6).copy(alpha = 0.16f),
                        Color(0xFF6B7D9E).copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.45f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.92f, h * 0.45f)
            )

            // Bottom-left subtle warm crimson reflection behind dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GeoColors.NothingRed.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.25f, h * 0.92f),
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = Offset(w * 0.25f, h * 0.92f)
            )
        } else {
            drawRect(color = Color(0xFFECEFF4))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GeoColors.NothingRed.copy(alpha = if (isMonitoringActive) 0.18f else 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.15f, h * 0.12f),
                    radius = w * 0.9f
                ),
                radius = w * 0.9f,
                center = Offset(w * 0.15f, h * 0.12f)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF93B8E8).copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.50f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.88f, h * 0.50f)
            )
        }
    }
}

/**
 * Apple Liquid Glass translucent surface with curved specular rim border and top lens sheen.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    accentTint: Color? = null,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f

    val baseFill = if (isDark) {
        accentTint?.copy(alpha = 0.22f) ?: Color(0xCC14161B)
    } else {
        accentTint?.copy(alpha = 0.10f) ?: Color(0xB8FFFFFF)
    }

    val glassSheen = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = if (highlighted) 0.18f else 0.12f),
                Color.White.copy(alpha = 0.03f),
                Color.White.copy(alpha = 0.06f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.72f),
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.45f)
            )
        }
    )

    val rimBrush = Brush.linearGradient(
        colors = when {
            highlighted && accentTint != null -> listOf(
                Color.White.copy(alpha = 0.52f),
                accentTint.copy(alpha = 0.75f),
                Color.White.copy(alpha = 0.24f)
            )
            isDark -> listOf(
                Color.White.copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.18f)
            )
            else -> listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFB8C0CE).copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.85f)
            )
        }
    )

    Surface(
        shape = shape,
        color = baseFill,
        contentColor = if (isDark) Color.White else Color(0xFF0A0A0C),
        border = BorderStroke(if (highlighted) 1.35.dp else 1.dp, rimBrush),
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Box(
            modifier = Modifier.background(glassSheen),
            content = content
        )
    }
}

/**
 * Authentic 5x7 dot-matrix glyphs inspired by Nothing OS (NDot).
 * Renders crisp circular LED dots directly on Canvas with zero external font files.
 */
private val DOT_GLYPHS: Map<Char, List<String>> = mapOf(
    'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    'D' to listOf("11100", "10010", "10001", "10001", "10001", "10010", "11100"),
    'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    'G' to listOf("01110", "10001", "10000", "10111", "10001", "10001", "01110"),
    'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    'I' to listOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
    'J' to listOf("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
    'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    'M' to listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    ' ' to listOf("000", "000", "000", "000", "000", "000", "000"),
    '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
    '.' to listOf("00", "00", "00", "00", "00", "00", "10"),
    ':' to listOf("00", "00", "10", "00", "10", "00", "00"),
    '/' to listOf("00001", "00010", "00010", "00100", "01000", "01000", "10000"),
    '+' to listOf("00000", "00100", "00100", "11111", "00100", "00100", "00000")
)

@Composable
fun NothingDotMatrixText(
    text: String,
    modifier: Modifier = Modifier,
    dotSize: Dp = 2.4.dp,
    dotGap: Dp = 1.2.dp,
    charGapDots: Int = 2,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val upper = text.uppercase()
    val glyphs = upper.map { ch -> DOT_GLYPHS[ch] ?: DOT_GLYPHS[' ']!! }
    val totalCols = glyphs.sumOf { it.first().length } +
        (glyphs.size - 1).coerceAtLeast(0) * charGapDots
    val rows = 7

    val step = dotSize + dotGap
    val totalWidth = step * totalCols - dotGap
    val totalHeight = step * rows - dotGap

    Canvas(
        modifier = modifier
            .width(totalWidth.coerceAtLeast(1.dp))
            .height(totalHeight.coerceAtLeast(1.dp))
    ) {
        val dotPx = dotSize.toPx()
        val stepPx = step.toPx()
        val radius = dotPx / 2f
        var colOffset = 0

        glyphs.forEach { glyph ->
            val cols = glyph.first().length
            for (r in 0 until rows) {
                val rowStr = glyph[r]
                for (c in 0 until cols) {
                    if (rowStr[c] == '1') {
                        val cx = (colOffset + c) * stepPx + radius
                        val cy = r * stepPx + radius
                        drawCircle(
                            color = color,
                            radius = radius,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
            colOffset += cols + charGapDots
        }
    }
}

/**
 * Subtle Nothing OS dot-grid texture for hero cards and sculptural widgets.
 */
@Composable
fun NothingDotGridBackdrop(
    modifier: Modifier = Modifier,
    dotColor: Color = Color.White.copy(alpha = 0.055f),
    spacing: Dp = 14.dp,
    dotRadius: Dp = 1.1.dp
) {
    Canvas(modifier = modifier) {
        val stepPx = spacing.toPx()
        val rPx = dotRadius.toPx()
        var y = stepPx * 0.6f
        while (y < size.height) {
            var x = stepPx * 0.6f
            while (x < size.width) {
                drawCircle(
                    color = dotColor,
                    radius = rPx,
                    center = Offset(x, y)
                )
                x += stepPx
            }
            y += stepPx
        }
    }
}

/**
 * Signature Nothing OS technical monospace section label with an optional red/neutral status dot.
 */
@Composable
fun NothingSectionTag(
    label: String,
    dotColor: Color = GeoColors.NothingRed,
    trailing: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (trailing != null) {
            Text(
                text = "• ${trailing.uppercase()}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}
