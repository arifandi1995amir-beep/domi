package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.DominoTile
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.DominoBackBottom
import com.example.ui.theme.DominoBackOrnament
import com.example.ui.theme.DominoBackTop
import com.example.ui.theme.IvoryEdge
import com.example.ui.theme.IvoryFaceBottom
import com.example.ui.theme.IvoryFaceTop
import com.example.ui.theme.IvoryShadow
import com.example.ui.theme.PipCrimson
import com.example.ui.theme.PipEbony
import kotlin.math.min

/**
 * Shared Canvas drawing helper for a realistic ivory bone domino tile.
 * Used both on the serpentine board Canvas and inside player hand / summary views.
 */
fun DrawScope.drawDominoFace(
    topLeft: Offset,
    size: Size,
    pipFirst: Int,
    pipSecond: Int,
    isVertical: Boolean,
    cornerRadius: Float = min(size.width, size.height) * 0.16f,
    highlightColor: Color? = null,
    alpha: Float = 1f,
    showDepthLip: Boolean = true,
) {
    val lipOffset = if (showDepthLip) (min(size.width, size.height) * 0.09f).coerceIn(1.5f, 5f) else 0f

    // Drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f * alpha),
        topLeft = Offset(topLeft.x + lipOffset * 0.35f, topLeft.y + lipOffset * 1.15f),
        size = size,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
    )

    // Side/bottom bevel edge
    if (showDepthLip) {
        drawRoundRect(
            color = IvoryShadow.copy(alpha = alpha),
            topLeft = Offset(topLeft.x, topLeft.y + lipOffset * 0.65f),
            size = size,
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        )
    }

    // Highlight glow halo (last played or selected)
    if (highlightColor != null) {
        val pad = min(size.width, size.height) * 0.08f
        drawRoundRect(
            color = highlightColor.copy(alpha = 0.55f * alpha),
            topLeft = Offset(topLeft.x - pad, topLeft.y - pad),
            size = Size(size.width + pad * 2f, size.height + pad * 2f),
            cornerRadius = CornerRadius(cornerRadius + pad, cornerRadius + pad),
            style = Stroke(width = (pad * 1.3f).coerceAtLeast(2f)),
        )
    }

    // Ivory bone face gradient
    val faceBrush = Brush.verticalGradient(
        colors = listOf(
            IvoryFaceTop.copy(alpha = alpha),
            IvoryFaceBottom.copy(alpha = alpha),
        ),
        startY = topLeft.y,
        endY = topLeft.y + size.height,
    )
    drawRoundRect(
        brush = faceBrush,
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
    )

    // Crisp rim border
    val borderColor = highlightColor ?: IvoryEdge
    val strokeW = (min(size.width, size.height) * 0.045f).coerceIn(0.8f, 2.5f)
    drawRoundRect(
        color = borderColor.copy(alpha = (if (highlightColor != null) 0.95f else 0.9f) * alpha),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        style = Stroke(width = strokeW),
    )

    // Subtle top glossy sheen line
    val inset = strokeW * 2.2f
    drawLine(
        color = Color.White.copy(alpha = 0.65f * alpha),
        start = Offset(topLeft.x + cornerRadius * 0.8f, topLeft.y + inset),
        end = Offset(topLeft.x + size.width - cornerRadius * 0.8f, topLeft.y + inset),
        strokeWidth = (strokeW * 0.7f).coerceAtLeast(0.7f),
    )

    // Center divider bar & heirloom brass pin
    val divStroke = (min(size.width, size.height) * 0.045f).coerceIn(0.9f, 2.4f)
    val pinRadius = (min(size.width, size.height) * 0.068f).coerceIn(1.2f, 3.6f)
    val centerX = topLeft.x + size.width / 2f
    val centerY = topLeft.y + size.height / 2f

    if (isVertical) {
        val barPad = size.width * 0.14f
        drawLine(
            color = Color(0xFF4A3B28).copy(alpha = 0.68f * alpha),
            start = Offset(topLeft.x + barPad, centerY),
            end = Offset(topLeft.x + size.width - barPad, centerY),
            strokeWidth = divStroke,
        )
        val halfH = size.height / 2f
        drawPipsInCell(topLeft.x, topLeft.y, size.width, halfH, pipFirst, isVertical = true, alpha = alpha)
        drawPipsInCell(topLeft.x, centerY, size.width, halfH, pipSecond, isVertical = true, alpha = alpha)
    } else {
        val barPad = size.height * 0.14f
        drawLine(
            color = Color(0xFF4A3B28).copy(alpha = 0.68f * alpha),
            start = Offset(centerX, topLeft.y + barPad),
            end = Offset(centerX, topLeft.y + size.height - barPad),
            strokeWidth = divStroke,
        )
        val halfW = size.width / 2f
        drawPipsInCell(topLeft.x, topLeft.y, halfW, size.height, pipFirst, isVertical = false, alpha = alpha)
        drawPipsInCell(centerX, topLeft.y, halfW, size.height, pipSecond, isVertical = false, alpha = alpha)
    }

    // Center brass pin rivet
    drawCircle(
        color = BrassGold.copy(alpha = alpha),
        radius = pinRadius,
        center = Offset(centerX, centerY),
    )
    drawCircle(
        color = BrassGoldBright.copy(alpha = 0.85f * alpha),
        radius = pinRadius * 0.45f,
        center = Offset(centerX - pinRadius * 0.2f, centerY - pinRadius * 0.2f),
    )
}

private fun DrawScope.drawPipsInCell(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    value: Int,
    isVertical: Boolean,
    alpha: Float,
) {
    if (value <= 0) return
    val unit = min(w, h)
    val radius = (unit * 0.118f).coerceAtLeast(1.1f)
    val pipColor = when (value) {
        1, 4, 6 -> PipCrimson.copy(alpha = alpha)
        else -> PipEbony.copy(alpha = alpha)
    }

    // Normalized grid coordinates inside the square cell (0.24 / 0.50 / 0.76)
    // Vertical orientation: 6 is 2 columns x 3 rows; Horizontal rotates 90 degrees so 6 is 3 columns x 2 rows.
    val coords: List<Pair<Float, Float>> = when (value) {
        1 -> listOf(0.50f to 0.50f)
        2 -> if (isVertical) {
            listOf(0.26f to 0.26f, 0.74f to 0.74f)
        } else {
            listOf(0.74f to 0.26f, 0.26f to 0.74f)
        }
        3 -> if (isVertical) {
            listOf(0.25f to 0.25f, 0.50f to 0.50f, 0.75f to 0.75f)
        } else {
            listOf(0.75f to 0.25f, 0.50f to 0.50f, 0.25f to 0.75f)
        }
        4 -> listOf(0.26f to 0.26f, 0.74f to 0.26f, 0.26f to 0.74f, 0.74f to 0.74f)
        5 -> listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.50f to 0.50f, 0.25f to 0.75f, 0.75f to 0.75f)
        6 -> if (isVertical) {
            listOf(
                0.27f to 0.23f, 0.73f to 0.23f,
                0.27f to 0.50f, 0.73f to 0.50f,
                0.27f to 0.77f, 0.73f to 0.77f,
            )
        } else {
            listOf(
                0.23f to 0.27f, 0.50f to 0.27f, 0.77f to 0.27f,
                0.23f to 0.73f, 0.50f to 0.73f, 0.77f to 0.73f,
            )
        }
        else -> emptyList()
    }

    val cellSize = min(w, h)
    val offsetX = x + (w - cellSize) / 2f
    val offsetY = y + (h - cellSize) / 2f
    val pipRadius = if (value == 1) radius * 1.25f else radius

    for ((nx, ny) in coords) {
        val cx = offsetX + nx * cellSize
        val cy = offsetY + ny * cellSize
        // Inner dark recess shadow
        drawCircle(
            color = Color.Black.copy(alpha = 0.22f * alpha),
            radius = pipRadius * 1.08f,
            center = Offset(cx, cy + pipRadius * 0.14f),
        )
        drawCircle(
            color = pipColor,
            radius = pipRadius,
            center = Offset(cx, cy),
        )
        // Tiny specular highlight dot
        if (pipRadius >= 2.0f) {
            drawCircle(
                color = Color.White.copy(alpha = 0.28f * alpha),
                radius = pipRadius * 0.28f,
                center = Offset(cx - pipRadius * 0.28f, cy - pipRadius * 0.28f),
            )
        }
    }
}

fun DrawScope.drawDominoBack(
    topLeft: Offset,
    size: Size,
    cornerRadius: Float = min(size.width, size.height) * 0.18f,
) {
    val lip = (min(size.width, size.height) * 0.09f).coerceIn(1f, 3f)
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(topLeft.x + 1f, topLeft.y + lip + 1f),
        size = size,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(DominoBackTop, DominoBackBottom),
            startY = topLeft.y,
            endY = topLeft.y + size.height,
        ),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
    )
    val pad = min(size.width, size.height) * 0.14f
    drawRoundRect(
        color = DominoBackOrnament.copy(alpha = 0.7f),
        topLeft = Offset(topLeft.x + pad, topLeft.y + pad),
        size = Size((size.width - pad * 2f).coerceAtLeast(1f), (size.height - pad * 2f).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(cornerRadius * 0.6f, cornerRadius * 0.6f),
        style = Stroke(width = 1.2f),
    )
    // Center gold diamond emblem
    val cx = topLeft.x + size.width / 2f
    val cy = topLeft.y + size.height / 2f
    val d = min(size.width, size.height) * 0.18f
    val path = Path().apply {
        moveTo(cx, cy - d)
        lineTo(cx + d, cy)
        lineTo(cx, cy + d)
        lineTo(cx - d, cy)
        close()
    }
    drawPath(path = path, color = DominoBackOrnament.copy(alpha = 0.75f))
}

@Composable
fun HandDominoTile(
    tile: DominoTile,
    width: Dp,
    height: Dp,
    isPlayable: Boolean,
    isSelected: Boolean,
    isInteractive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liftY by animateDpAsState(
        targetValue = when {
            isSelected -> (-16).dp
            isPlayable -> (-7).dp
            else -> 0.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tileLift",
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tileScale",
    )
    val borderGlow by animateColorAsState(
        targetValue = when {
            isSelected -> BrassGoldBright
            isPlayable -> BrassGold.copy(alpha = 0.75f)
            else -> Color.Transparent
        },
        label = "tileGlow",
    )
    val alpha = if (isPlayable || isSelected || !isInteractive) 1f else 0.48f
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .offset(y = liftY)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("hand_tile_${tile.left}_${tile.right}")
            .semantics {
                contentDescription = "Kartu domino ${tile.left} dan ${tile.right}" +
                    if (isPlayable) ", bisa dimainkan" else ", tidak cocok"
            }
            .clickable(
                enabled = isInteractive && isPlayable,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = 2.dp.toPx()
            val padY = 2.dp.toPx()
            drawDominoFace(
                topLeft = Offset(padX, padY),
                size = Size(size.width - padX * 2f, size.height - padY * 2f),
                pipFirst = tile.left,
                pipSecond = tile.right,
                isVertical = true,
                highlightColor = borderGlow.takeIf { it != Color.Transparent },
                alpha = alpha,
                showDepthLip = true,
            )
        }
    }
}

@Composable
fun MiniDominoTile(
    tile: DominoTile,
    modifier: Modifier = Modifier,
    width: Dp = 22.dp,
    height: Dp = 40.dp,
    isVertical: Boolean = true,
) {
    Canvas(
        modifier = modifier
            .width(width)
            .height(height),
    ) {
        val pad = 1.dp.toPx()
        drawDominoFace(
            topLeft = Offset(pad, pad),
            size = Size(size.width - pad * 2f, size.height - pad * 2f),
            pipFirst = tile.left,
            pipSecond = tile.right,
            isVertical = isVertical,
            alpha = 1f,
            showDepthLip = true,
        )
    }
}

@Composable
fun DominoBackChip(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .width(width)
            .height(height),
    ) {
        drawDominoBack(topLeft = Offset.Zero, size = size)
    }
}
