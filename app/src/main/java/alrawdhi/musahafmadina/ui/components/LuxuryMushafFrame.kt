package alrawdhi.musahafmadina.ui.components

import alrawdhi.musahafmadina.data.model.AyahBound
import alrawdhi.musahafmadina.data.model.PageFrameStyle
import alrawdhi.musahafmadina.ui.theme.LocalMushafTokens
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class FrameMetrics(
    val sideInset: Dp,
    val verticalInset: Dp,
    val outerGoldWidth: Dp,
    val outerCornerRadius: Dp,
    val innerCornerRadius: Dp,
    val medallionScale: Float
)

fun frameMetricsFor(style: PageFrameStyle): FrameMetrics = when (style) {
    PageFrameStyle.NONE -> FrameMetrics(
        sideInset = 0.dp,
        verticalInset = 0.dp,
        outerGoldWidth = 0.dp,
        outerCornerRadius = 0.dp,
        innerCornerRadius = 0.dp,
        medallionScale = 0f
    )
    PageFrameStyle.CLASSIC_ORNATE -> FrameMetrics(
        sideInset = 17.dp,
        verticalInset = 26.dp,
        outerGoldWidth = 6.5.dp,
        outerCornerRadius = 18.dp,
        innerCornerRadius = 4.dp,
        medallionScale = 0.90f
    )
    PageFrameStyle.SLIM_ORNATE -> FrameMetrics(
        sideInset = 9.5.dp,
        verticalInset = 15.dp,
        outerGoldWidth = 4.dp,
        outerCornerRadius = 14.dp,
        innerCornerRadius = 3.dp,
        medallionScale = 0.56f
    )
}

@Composable
fun MushafPageFramedContainer(
    frameStyle: PageFrameStyle,
    modifier: Modifier = Modifier,
    pageNumber: Int = 0,
    pageBounds: List<AyahBound> = emptyList(),
    content: @Composable BoxScope.() -> Unit
) {
    val metrics = frameMetricsFor(frameStyle)
    if (frameStyle == PageFrameStyle.NONE) {
        Box(modifier = modifier, content = content)
        return
    }

    val minBlankRatio = remember(pageNumber, pageBounds) {
        when {
            pageNumber in 1..2 -> 0f
            pageBounds.isEmpty() -> 0f
            else -> {
                val minX = (pageBounds.minOf { it.minX } - 4f).coerceAtLeast(0f)
                val maxX = (pageBounds.maxOf { it.maxX } + 4f).coerceAtMost(1024f)
                minOf(minX / 1024f, (1024f - maxX) / 1024f).coerceIn(0f, 0.10f)
            }
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val availWidth = maxWidth
        val contentSidePad = if (minBlankRatio > 0f && availWidth > 0.dp) {
            val targetInkEdge = metrics.sideInset + 2.5.dp
            val denom = (1f - 2f * minBlankRatio).coerceAtLeast(0.75f)
            val computed = (targetInkEdge - availWidth * minBlankRatio) / denom
            computed.coerceIn(0.dp, metrics.sideInset)
        } else {
            metrics.sideInset
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    PaddingValues(
                        horizontal = contentSidePad,
                        vertical = metrics.verticalInset
                    )
                ),
            content = content
        )
        LuxuryEmeraldGoldFrameOverlay(
            metrics = metrics,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun LuxuryEmeraldGoldFrameOverlay(
    metrics: FrameMetrics,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMushafTokens.current
    val isNight = tokens.isDark

    val emeraldDeep = if (isNight) Color(0xFF042616) else Color(0xFF063D22)
    val emeraldLattice = if (isNight) Color(0xFF0B4629) else Color(0xFF0C5933)

    val goldHighlight = if (isNight) Color(0xFFF6DF95) else Color(0xFFFFF2B2)
    val goldMid = if (isNight) Color(0xFFC99D3E) else Color(0xFFD8A83E)
    val goldDeep = if (isNight) Color(0xFF6B4A10) else Color(0xFF7D5410)
    val goldEdgeShadow = Color(0xFF472D05)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val sidePx = metrics.sideInset.toPx()
        val vertPx = metrics.verticalInset.toPx()
        val outerGoldPx = metrics.outerGoldWidth.toPx()
        val outerCornerPx = metrics.outerCornerRadius.toPx()
        val innerCornerPx = metrics.innerCornerRadius.toPx()

        val outerRect = Rect(0f, 0f, w, h)
        val innerRect = Rect(
            left = sidePx,
            top = vertPx,
            right = (w - sidePx).coerceAtLeast(sidePx + 1f),
            bottom = (h - vertPx).coerceAtLeast(vertPx + 1f)
        )

        val outerPath = Path().apply {
            addRoundRect(RoundRect(outerRect, CornerRadius(outerCornerPx, outerCornerPx)))
        }
        val innerPath = Path().apply {
            addRoundRect(RoundRect(innerRect, CornerRadius(innerCornerPx, innerCornerPx)))
        }
        val ringPath = Path().apply {
            op(outerPath, innerPath, PathOperation.Difference)
        }

        // 1. Deep Emerald Green Band + Subtle Islamic Geometric Lattice (clipped strictly to frame ring)
        clipPath(ringPath) {
            drawRect(color = emeraldDeep, topLeft = Offset.Zero, size = size)

            // Geometric Islamic star-lattice pattern across the emerald band
            val step = (vertPx * 0.78f).coerceAtLeast(14.dp.toPx())
            val stroke = Stroke(width = 0.85.dp.toPx())
            val cols = (w / step).toInt() + 2
            val rows = (h / step).toInt() + 2
            val tileHalf = step * 0.34f

            for (r in 0..rows) {
                for (c in 0..cols) {
                    val cx = c * step + if (r % 2 == 1) step * 0.5f else 0f
                    val cy = r * step
                    // Only draw tiles that intersect the border ring
                    val inTopOrBottom = cy < vertPx + step || cy > h - vertPx - step
                    val inLeftOrRight = cx < sidePx + step || cx > w - sidePx - step
                    if (inTopOrBottom || inLeftOrRight) {
                        drawRect(
                            color = emeraldLattice.copy(alpha = 0.55f),
                            topLeft = Offset(cx - tileHalf, cy - tileHalf),
                            size = Size(tileHalf * 2f, tileHalf * 2f),
                            style = stroke
                        )
                        rotate(45f, pivot = Offset(cx, cy)) {
                            drawRect(
                                color = emeraldLattice.copy(alpha = 0.55f),
                                topLeft = Offset(cx - tileHalf, cy - tileHalf),
                                size = Size(tileHalf * 2f, tileHalf * 2f),
                                style = stroke
                            )
                        }
                    }
                }
            }

            // Sweeping inner-arch gold curve lines inspired by the icon's squircle arch
            val archStroke = Stroke(width = (1.35.dp.toPx() * metrics.medallionScale).coerceAtLeast(0.9.dp.toPx()))
            val archBrush = Brush.linearGradient(
                colors = listOf(goldDeep, goldHighlight, goldMid, goldHighlight, goldDeep),
                start = Offset.Zero,
                end = Offset(w, h)
            )
            // Subtle curved corner flourishes connecting outer corners to side/top centers
            val cornerCurveInset = outerGoldPx * 0.85f
            val cornerSweep = Path().apply {
                // Top-left corner to top-center & left-center
                moveTo(cornerCurveInset, vertPx)
                quadraticTo(sidePx * 0.45f, vertPx * 0.45f, sidePx, cornerCurveInset)
                // Top-right
                moveTo(w - cornerCurveInset, vertPx)
                quadraticTo(w - sidePx * 0.45f, vertPx * 0.45f, w - sidePx, cornerCurveInset)
                // Bottom-left
                moveTo(cornerCurveInset, h - vertPx)
                quadraticTo(sidePx * 0.45f, h - vertPx * 0.45f, sidePx, h - cornerCurveInset)
                // Bottom-right
                moveTo(w - cornerCurveInset, h - vertPx)
                quadraticTo(w - sidePx * 0.45f, h - vertPx * 0.45f, w - sidePx, h - cornerCurveInset)
            }
            drawPath(cornerSweep, brush = archBrush, style = archStroke)
        }

        // 2. Sculpted 3D Beveled Metallic Gold Outer Molding
        val metallicBrush = Brush.linearGradient(
            colors = listOf(
                goldMid,
                goldHighlight,
                goldMid,
                goldDeep,
                goldHighlight,
                goldMid
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val halfOuter = outerGoldPx / 2f
        // Outer dark shadow rim
        drawRoundRect(
            color = goldEdgeShadow,
            topLeft = Offset(0.5f, 0.5f),
            size = Size(w - 1f, h - 1f),
            cornerRadius = CornerRadius(outerCornerPx, outerCornerPx),
            style = Stroke(width = outerGoldPx)
        )
        // Main 3D gold body
        drawRoundRect(
            brush = metallicBrush,
            topLeft = Offset(halfOuter, halfOuter),
            size = Size((w - outerGoldPx).coerceAtLeast(1f), (h - outerGoldPx).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((outerCornerPx - halfOuter).coerceAtLeast(2f)),
            style = Stroke(width = outerGoldPx * 0.86f)
        )
        // Bright specular inner bevel ridge on outer molding
        val ridgeInset = outerGoldPx * 0.34f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(goldHighlight, goldMid, goldHighlight),
                start = Offset(0f, 0f),
                end = Offset(w, 0f)
            ),
            topLeft = Offset(ridgeInset, ridgeInset),
            size = Size((w - ridgeInset * 2).coerceAtLeast(1f), (h - ridgeInset * 2).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((outerCornerPx - ridgeInset).coerceAtLeast(2f)),
            style = Stroke(width = (outerGoldPx * 0.22f).coerceAtLeast(1.dp.toPx()))
        )
        // Inner dark bevel line separating outer molding from emerald band
        drawRoundRect(
            color = goldEdgeShadow.copy(alpha = 0.85f),
            topLeft = Offset(outerGoldPx, outerGoldPx),
            size = Size((w - outerGoldPx * 2).coerceAtLeast(1f), (h - outerGoldPx * 2).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((outerCornerPx - outerGoldPx).coerceAtLeast(2f)),
            style = Stroke(width = 1.dp.toPx())
        )

        // 3. Crisp Inner Metallic Gold Frame bordering the Quran page directly
        val innerStrokeWidth = (2.dp.toPx() * metrics.medallionScale).coerceAtLeast(1.3.dp.toPx())
        val innerBorderBrush = Brush.linearGradient(
            colors = listOf(goldDeep, goldHighlight, goldMid, goldHighlight, goldDeep),
            start = Offset(innerRect.left, innerRect.top),
            end = Offset(innerRect.right, innerRect.bottom)
        )
        drawRoundRect(
            color = goldEdgeShadow.copy(alpha = 0.7f),
            topLeft = Offset(innerRect.left - innerStrokeWidth * 0.7f, innerRect.top - innerStrokeWidth * 0.7f),
            size = Size(innerRect.width + innerStrokeWidth * 1.4f, innerRect.height + innerStrokeWidth * 1.4f),
            cornerRadius = CornerRadius(innerCornerPx),
            style = Stroke(width = innerStrokeWidth * 1.3f)
        )
        drawRoundRect(
            brush = innerBorderBrush,
            topLeft = Offset(innerRect.left - innerStrokeWidth * 0.5f, innerRect.top - innerStrokeWidth * 0.5f),
            size = Size(innerRect.width + innerStrokeWidth, innerRect.height + innerStrokeWidth),
            cornerRadius = CornerRadius(innerCornerPx),
            style = Stroke(width = innerStrokeWidth)
        )

        // 4. Four Ornate 3D Metallic Gold Islamic Floral Medallions (Top, Bottom, Left, Right)
        val topMedallionY = outerGoldPx + (vertPx - outerGoldPx) * 0.5f
        val bottomMedallionY = h - outerGoldPx - (vertPx - outerGoldPx) * 0.5f
        val leftMedallionX = outerGoldPx + (sidePx - outerGoldPx) * 0.5f
        val rightMedallionX = w - outerGoldPx - (sidePx - outerGoldPx) * 0.5f

        val topBottomMaxR = ((vertPx - outerGoldPx) * 0.48f).coerceAtLeast(4.dp.toPx())
        val sideMaxR = ((sidePx - outerGoldPx) * 0.48f).coerceAtLeast(3.dp.toPx())

        // Top & Bottom horizontal floral crest medallions
        drawFloralCrestMedallion(
            center = Offset(w / 2f, topMedallionY),
            rx = topBottomMaxR * 2.5f,
            ry = topBottomMaxR,
            isHorizontal = true,
            emeraldFill = emeraldDeep,
            goldHighlight = goldHighlight,
            goldMid = goldMid,
            goldShadow = goldEdgeShadow
        )
        drawFloralCrestMedallion(
            center = Offset(w / 2f, bottomMedallionY),
            rx = topBottomMaxR * 2.5f,
            ry = topBottomMaxR,
            isHorizontal = true,
            emeraldFill = emeraldDeep,
            goldHighlight = goldHighlight,
            goldMid = goldMid,
            goldShadow = goldEdgeShadow
        )

        // Left & Right vertical diamond-floral medallions
        drawFloralCrestMedallion(
            center = Offset(leftMedallionX, h / 2f),
            rx = sideMaxR,
            ry = sideMaxR * 2.3f,
            isHorizontal = false,
            emeraldFill = emeraldDeep,
            goldHighlight = goldHighlight,
            goldMid = goldMid,
            goldShadow = goldEdgeShadow
        )
        drawFloralCrestMedallion(
            center = Offset(rightMedallionX, h / 2f),
            rx = sideMaxR,
            ry = sideMaxR * 2.3f,
            isHorizontal = false,
            emeraldFill = emeraldDeep,
            goldHighlight = goldHighlight,
            goldMid = goldMid,
            goldShadow = goldEdgeShadow
        )

        // Four delicate gold corner rosettes inside the corner spandrels
        val cornerOffX = outerGoldPx + (sidePx - outerGoldPx) * 0.48f
        val cornerOffY = outerGoldPx + (vertPx - outerGoldPx) * 0.48f
        val cornerRosetteR = min(sidePx - outerGoldPx, vertPx - outerGoldPx) * 0.34f
        if (cornerRosetteR >= 3.dp.toPx()) {
            val corners = listOf(
                Offset(cornerOffX, cornerOffY),
                Offset(w - cornerOffX, cornerOffY),
                Offset(cornerOffX, h - cornerOffY),
                Offset(w - cornerOffX, h - cornerOffY)
            )
            corners.forEach { c ->
                drawEightPetalRosette(
                    center = c,
                    radius = cornerRosetteR,
                    goldHighlight = goldHighlight,
                    goldMid = goldMid,
                    goldShadow = goldEdgeShadow
                )
            }
        }
    }
}

private fun DrawScope.drawFloralCrestMedallion(
    center: Offset,
    rx: Float,
    ry: Float,
    isHorizontal: Boolean,
    emeraldFill: Color,
    goldHighlight: Color,
    goldMid: Color,
    goldShadow: Color
) {
    val goldBrush = Brush.linearGradient(
        colors = listOf(goldHighlight, goldMid, goldShadow, goldHighlight),
        start = Offset(center.x - rx, center.y - ry),
        end = Offset(center.x + rx, center.y + ry)
    )

    // Scalloped / ogee outer cartouche path
    val cartouche = Path().apply {
        moveTo(center.x, center.y - ry)
        if (isHorizontal) {
            cubicTo(
                center.x + rx * 0.35f, center.y - ry,
                center.x + rx * 0.65f, center.y - ry * 0.55f,
                center.x + rx, center.y
            )
            cubicTo(
                center.x + rx * 0.65f, center.y + ry * 0.55f,
                center.x + rx * 0.35f, center.y + ry,
                center.x, center.y + ry
            )
            cubicTo(
                center.x - rx * 0.35f, center.y + ry,
                center.x - rx * 0.65f, center.y + ry * 0.55f,
                center.x - rx, center.y
            )
            cubicTo(
                center.x - rx * 0.65f, center.y - ry * 0.55f,
                center.x - rx * 0.35f, center.y - ry,
                center.x, center.y - ry
            )
        } else {
            cubicTo(
                center.x + rx * 0.55f, center.y - ry * 0.65f,
                center.x + rx, center.y - ry * 0.35f,
                center.x + rx, center.y
            )
            cubicTo(
                center.x + rx, center.y + ry * 0.35f,
                center.x + rx * 0.55f, center.y + ry * 0.65f,
                center.x, center.y + ry
            )
            cubicTo(
                center.x - rx * 0.55f, center.y + ry * 0.65f,
                center.x - rx, center.y + ry * 0.35f,
                center.x - rx, center.y
            )
            cubicTo(
                center.x - rx, center.y - ry * 0.35f,
                center.x - rx * 0.55f, center.y - ry * 0.65f,
                center.x, center.y - ry
            )
        }
        close()
    }

    // Shadow behind medallion
    drawPath(path = cartouche, color = goldShadow.copy(alpha = 0.85f), style = Stroke(width = 2.6.dp.toPx()))
    // Dark emerald interior
    drawPath(path = cartouche, color = emeraldFill)
    // Metallic gold cartouche rim
    drawPath(path = cartouche, brush = goldBrush, style = Stroke(width = 1.5.dp.toPx()))

    // Flanking side tendrils / scrolls
    val tendrilStroke = Stroke(width = 1.1.dp.toPx())
    if (isHorizontal) {
        val leftScroll = Path().apply {
            moveTo(center.x - rx, center.y)
            quadraticTo(center.x - rx * 1.35f, center.y - ry * 0.4f, center.x - rx * 1.65f, center.y)
            moveTo(center.x - rx, center.y)
            quadraticTo(center.x - rx * 1.35f, center.y + ry * 0.4f, center.x - rx * 1.65f, center.y)
            moveTo(center.x + rx, center.y)
            quadraticTo(center.x + rx * 1.35f, center.y - ry * 0.4f, center.x + rx * 1.65f, center.y)
            moveTo(center.x + rx, center.y)
            quadraticTo(center.x + rx * 1.35f, center.y + ry * 0.4f, center.x + rx * 1.65f, center.y)
        }
        drawPath(leftScroll, brush = goldBrush, style = tendrilStroke)
    } else {
        val vertScroll = Path().apply {
            moveTo(center.x, center.y - ry)
            quadraticTo(center.x - rx * 0.4f, center.y - ry * 1.3f, center.x, center.y - ry * 1.58f)
            moveTo(center.x, center.y - ry)
            quadraticTo(center.x + rx * 0.4f, center.y - ry * 1.3f, center.x, center.y - ry * 1.58f)
            moveTo(center.x, center.y + ry)
            quadraticTo(center.x - rx * 0.4f, center.y + ry * 1.3f, center.x, center.y + ry * 1.58f)
            moveTo(center.x, center.y + ry)
            quadraticTo(center.x + rx * 0.4f, center.y + ry * 1.3f, center.x, center.y + ry * 1.58f)
        }
        drawPath(vertScroll, brush = goldBrush, style = tendrilStroke)
    }

    // Central 8-petal gold rosette inside the medallion
    val rosetteR = min(rx, ry) * 0.72f
    drawEightPetalRosette(
        center = center,
        radius = rosetteR,
        goldHighlight = goldHighlight,
        goldMid = goldMid,
        goldShadow = goldShadow
    )
}

private fun DrawScope.drawEightPetalRosette(
    center: Offset,
    radius: Float,
    goldHighlight: Color,
    goldMid: Color,
    goldShadow: Color
) {
    val brush = Brush.radialGradient(
        colors = listOf(goldHighlight, goldMid, goldShadow),
        center = center,
        radius = radius.coerceAtLeast(1f)
    )
    for (i in 0 until 8) {
        val angle = i * (Math.PI / 4.0)
        val tipX = center.x + (radius * cos(angle)).toFloat()
        val tipY = center.y + (radius * sin(angle)).toFloat()
        val leftAngle = angle - Math.PI / 10.0
        val rightAngle = angle + Math.PI / 10.0
        val midR = radius * 0.56f
        val petal = Path().apply {
            moveTo(center.x, center.y)
            quadraticTo(
                center.x + (midR * cos(leftAngle)).toFloat(),
                center.y + (midR * sin(leftAngle)).toFloat(),
                tipX,
                tipY
            )
            quadraticTo(
                center.x + (midR * cos(rightAngle)).toFloat(),
                center.y + (midR * sin(rightAngle)).toFloat(),
                center.x,
                center.y
            )
            close()
        }
        drawPath(petal, brush = brush)
        drawPath(petal, color = goldShadow.copy(alpha = 0.6f), style = Stroke(width = 0.5.dp.toPx()))
    }
    drawCircle(color = goldHighlight, radius = (radius * 0.22f).coerceAtLeast(1.2f), center = center)
}
