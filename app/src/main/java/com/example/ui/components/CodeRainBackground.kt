package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

private val RAIN_GLYPHS = charArrayOf(
    '0', '1', '$', '>', '_', '/', '#', '{', '}', ';', '|', '~', '*',
    '<', '(', ')', '=', '&', '+', 'p', 'k', 'g', 's', 'h', 'λ', 'π',
    'ア', 'イ', 'ウ', 'カ', 'キ', 'ク', 'ケ', 'サ', 'シ', 'ス', 'タ', 'チ'
)

// Precomputed single-character strings to eliminate per-frame heap allocations during Canvas draw.
private val RAIN_GLYPH_STRINGS: Array<String> = Array(RAIN_GLYPHS.size) { RAIN_GLYPHS[it].toString() }

private const val FRAME_INTERVAL_MS = 42L

private class RainDropColumn(
    var headRow: Float,
    var speedRowsPerSec: Float,
    var trailLength: Int,
    var seedOffset: Int,
    var isCyanAccent: Boolean,
    var depthScale: Float
)

@Composable
fun CodeRainBackground(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    val textSizePx = with(density) { 14.sp.toPx() }
    val colWidthPx = with(density) { 22.dp.toPx() }
    val rowHeightPx = with(density) { 21.dp.toPx() }

    val monoTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }
            .getOrNull() ?: Typeface.MONOSPACE
    }

    val paint = remember(textSizePx, monoTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = monoTypeface
            textAlign = Paint.Align.CENTER
        }
    }

    val columns = remember { mutableListOf<RainDropColumn>() }
    var frameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        var lastNanos = System.nanoTime()
        while (isActive) {
            delay(FRAME_INTERVAL_MS)
            val now = System.nanoTime()
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.08f)
            for (i in 0 until columns.size) {
                val col = columns[i]
                col.headRow += col.speedRowsPerSec * dt
            }
            lastNanos = now
            frameNanos = now
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (enabled) {
            val headGreenRgb = Color(0xFFE0FFE9).toArgb()
            val headCyanRgb = Color(0xFFE0F7FA).toArgb()
            val bodyGreenInt = primaryColor.toArgb()
            val bodyCyanInt = secondaryColor.toArgb()

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer()
            ) {
                // Read frameNanos so Canvas redraws on throttled ~24fps cadence
                val tick = frameNanos
                val colCount = (size.width / colWidthPx).toInt().coerceAtLeast(1)
                val maxRows = (size.height / rowHeightPx).toInt() + 2

                while (columns.size < colCount) {
                    val depth = if (columns.size % 3 == 0) 0.72f else 1.0f
                    columns.add(
                        RainDropColumn(
                            headRow = Random.nextFloat() * (maxRows + 10f) - 4f,
                            speedRowsPerSec = (Random.nextFloat() * 6.5f + 4.5f) * depth,
                            trailLength = Random.nextInt(7, 14),
                            seedOffset = Random.nextInt(0, 997),
                            isCyanAccent = Random.nextFloat() < 0.16f,
                            depthScale = depth
                        )
                    )
                }

                val nativeCanvas = drawContext.canvas.nativeCanvas
                val glyphShift = ((tick / 120_000_000L) % 97L).toInt()

                for (c in 0 until colCount) {
                    val col = columns[c]
                    if (col.headRow - col.trailLength > maxRows) {
                        col.headRow = Random.nextFloat() * -6f - 1f
                        col.speedRowsPerSec = (Random.nextFloat() * 6.5f + 4.5f) * col.depthScale
                        col.trailLength = Random.nextInt(7, 14)
                        col.isCyanAccent = Random.nextFloat() < 0.16f
                    }

                    val x = (c + 0.5f) * colWidthPx
                    val headIdx = col.headRow.toInt()
                    val headColor = if (col.isCyanAccent) headCyanRgb else headGreenRgb
                    val bodyColor = if (col.isCyanAccent) bodyCyanInt else bodyGreenInt

                    for (offset in 0 until col.trailLength) {
                        val row = headIdx - offset
                        if (row < 0 || row > maxRows) continue

                        val y = (row + 1) * rowHeightPx
                        val glyphIdx =
                            ((row * 7 + c * 13 + col.seedOffset + glyphShift) and 0x7FFFFFFF) % RAIN_GLYPH_STRINGS.size
                        val glyph = RAIN_GLYPH_STRINGS[glyphIdx]

                        if (offset == 0) {
                            paint.color = headColor
                            paint.alpha = (225f * col.depthScale).toInt().coerceIn(140, 235)
                        } else {
                            val fade = 1f - (offset.toFloat() / col.trailLength.toFloat())
                            paint.color = bodyColor
                            paint.alpha = (fade * fade * 175f * col.depthScale).toInt().coerceIn(10, 185)
                        }
                        nativeCanvas.drawText(glyph, x, y, paint)
                    }
                }
            }
        }

        // Light edge vignette so coding rain shines clearly while keeping UI legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            bgColor.copy(alpha = 0.24f),
                            bgColor.copy(alpha = 0.08f),
                            bgColor.copy(alpha = 0.28f)
                        )
                    )
                )
        )
    }
}
