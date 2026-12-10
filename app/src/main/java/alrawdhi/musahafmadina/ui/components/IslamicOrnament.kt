package alrawdhi.musahafmadina.ui.components

import alrawdhi.musahafmadina.ui.theme.AmiriFontFamily
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EightPointStarMedallion(
    numberText: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accentColor: Color = LocalMushafTokens.current.frameGold,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val side = this.size.minDimension * 0.64f
            val left = (this.size.width - side) / 2f
            val top = (this.size.height - side) / 2f
            val stroke = Stroke(width = 2.dp.toPx())

            drawRect(
                color = accentColor.copy(alpha = 0.14f),
                topLeft = Offset(left, top),
                size = Size(side, side)
            )
            drawRect(
                color = accentColor,
                topLeft = Offset(left, top),
                size = Size(side, side),
                style = stroke
            )
            rotate(degrees = 45f) {
                drawRect(
                    color = accentColor.copy(alpha = 0.14f),
                    topLeft = Offset(left, top),
                    size = Size(side, side)
                )
                drawRect(
                    color = accentColor,
                    topLeft = Offset(left, top),
                    size = Size(side, side),
                    style = stroke
                )
            }
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = this.size.minDimension * 0.28f,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Text(
            text = numberText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                color = textColor
            ),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun IslamicGeometricWatermark(
    modifier: Modifier = Modifier,
    tint: Color = LocalMushafTokens.current.frameGold
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = 120.dp.toPx()
        val stroke = Stroke(width = 1.dp.toPx())
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2
        val tileColor = tint.copy(alpha = 0.055f)

        for (r in 0..rows) {
            for (c in 0..cols) {
                val cx = c * step + if (r % 2 == 1) step / 2f else 0f
                val cy = r * step
                val rad = step * 0.28f
                val half = rad * 0.72f
                drawRect(
                    color = tileColor,
                    topLeft = Offset(cx - half, cy - half),
                    size = Size(half * 2f, half * 2f),
                    style = stroke
                )
                rotate(45f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = tileColor,
                        topLeft = Offset(cx - half, cy - half),
                        size = Size(half * 2f, half * 2f),
                        style = stroke
                    )
                }
            }
        }
    }
}

@Composable
fun MushafPageOrnamentalFrame(
    modifier: Modifier = Modifier,
    frameColor: Color = LocalMushafTokens.current.frameGold
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val outerInset = 2.dp.toPx()
        val innerInset = 6.dp.toPx()
        drawRoundRect(
            color = frameColor.copy(alpha = 0.45f),
            topLeft = Offset(outerInset, outerInset),
            size = Size(size.width - outerInset * 2, size.height - outerInset * 2),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawRoundRect(
            color = frameColor.copy(alpha = 0.25f),
            topLeft = Offset(innerInset, innerInset),
            size = Size(size.width - innerInset * 2, size.height - innerInset * 2),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx())
        )
    }
}

@Composable
fun SurahOrnamentalBanner(
    surahName: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMushafTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                shape = RoundedCornerShape(14.dp)
            )
            .border(
                width = 1.2.dp,
                color = tokens.frameGold.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SmallArabesqueRosette(color = tokens.frameGold)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = surahName,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    textAlign = TextAlign.Center
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            SmallArabesqueRosette(color = tokens.frameGold)
        }
    }
}

@Composable
private fun SmallArabesqueRosette(color: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f
        val path = Path()
        for (i in 0 until 8) {
            val angle = i * (Math.PI / 4.0)
            val px = cx + (r * cos(angle)).toFloat()
            val py = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(path, color = color.copy(alpha = 0.25f))
        drawPath(path, color = color, style = Stroke(width = 1.3.dp.toPx()))
        drawCircle(color = color, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
    }
}
