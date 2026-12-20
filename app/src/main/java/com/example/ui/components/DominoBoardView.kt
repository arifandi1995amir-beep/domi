package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.game.BoardLayoutEngine
import com.example.game.BoardLayoutResult
import com.example.game.BoardSide
import com.example.game.ChainTile
import com.example.game.DominoTile
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.FeltDeep
import kotlin.math.hypot
import kotlin.math.min

data class BoardTransform(
    val scale: Float,
    val centerX: Float,
    val centerY: Float,
)

fun computeBoardTransform(
    layout: BoardLayoutResult?,
    availW: Float,
    availH: Float,
    padPx: Float,
): BoardTransform {
    if (layout == null) {
        return BoardTransform(scale = 1f, centerX = 0f, centerY = 0f)
    }
    val safeW = (availW - padPx * 2f).coerceAtLeast(80f)
    val safeH = (availH - padPx * 2f).coerceAtLeast(80f)
    val sx = safeW / (layout.contentWidth + 24f)
    val sy = safeH / (layout.contentHeight + 24f)
    val scale = min(sx, sy).coerceIn(0.32f, 1.45f)
    return BoardTransform(
        scale = scale,
        centerX = (layout.minX + layout.maxX) / 2f,
        centerY = (layout.minY + layout.maxY) / 2f,
    )
}

/**
 * Interactive, auto-fitting serpentine Domino board.
 * Renders the full chain on emerald felt with smooth scaling as tiles accumulate
 * and pulsing brass end markers when awaiting a Left/Right placement tap.
 */
@Composable
fun DominoBoardView(
    boardChain: List<ChainTile>,
    anchorIndex: Int,
    lastPlacedOrder: Int,
    selectedTile: DominoTile?,
    selectedTileSides: List<BoardSide>,
    isPlayerTurn: Boolean,
    mustPlayDoubleSix: Boolean,
    onTapEndSide: (BoardSide) -> Unit,
    modifier: Modifier = Modifier,
    hideLatestTile: Boolean = false,
) {
    val density = LocalDensity.current
    val layout = remember(boardChain, anchorIndex) {
        BoardLayoutEngine.layout(boardChain, anchorIndex)
    }

    val pulseTransition = rememberInfiniteTransition(label = "endPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val latestPop = remember { Animatable(1f) }
    LaunchedEffect(lastPlacedOrder, hideLatestTile) {
        if (lastPlacedOrder > 0 && !hideLatestTile) {
            latestPop.snapTo(1.16f)
            latestPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 260f),
            )
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val availW = with(density) { maxWidth.toPx() }
        val availH = with(density) { maxHeight.toPx() }
        val padPx = with(density) { 14.dp.toPx() }

        val targetTransform = remember(layout, availW, availH, padPx) {
            computeBoardTransform(layout, availW, availH, padPx)
        }

        val smoothScale by animateFloatAsState(
            targetValue = targetTransform.scale,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
            label = "boardScale",
        )

        val smoothCenterX by animateFloatAsState(
            targetValue = targetTransform.centerX,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
            label = "boardCenterX",
        )
        val smoothCenterY by animateFloatAsState(
            targetValue = targetTransform.centerY,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
            label = "boardCenterY",
        )

        val awaitingLeft = selectedTile != null && BoardSide.LEFT in selectedTileSides
        val awaitingRight = selectedTile != null && BoardSide.RIGHT in selectedTileSides

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(layout, awaitingLeft, awaitingRight, smoothScale, smoothCenterX, smoothCenterY) {
                    detectTapGestures { tapOffset ->
                        if (layout == null || (!awaitingLeft && !awaitingRight)) return@detectTapGestures
                        val screenCx = size.width / 2f
                        val screenCy = size.height / 2f

                        val leftScreen = Offset(
                            x = screenCx + (layout.leftEndCenterX - smoothCenterX) * smoothScale,
                            y = screenCy + (layout.leftEndCenterY - smoothCenterY) * smoothScale,
                        )
                        val rightScreen = Offset(
                            x = screenCx + (layout.rightEndCenterX - smoothCenterX) * smoothScale,
                            y = screenCy + (layout.rightEndCenterY - smoothCenterY) * smoothScale,
                        )

                        val hitRadius = 46.dp.toPx()
                        val dLeft = hypot(tapOffset.x - leftScreen.x, tapOffset.y - leftScreen.y)
                        val dRight = hypot(tapOffset.x - rightScreen.x, tapOffset.y - rightScreen.y)

                        when {
                            awaitingLeft && awaitingRight -> {
                                if (dLeft <= hitRadius && dLeft <= dRight) onTapEndSide(BoardSide.LEFT)
                                else if (dRight <= hitRadius) onTapEndSide(BoardSide.RIGHT)
                            }
                            awaitingLeft && dLeft <= hitRadius -> onTapEndSide(BoardSide.LEFT)
                            awaitingRight && dRight <= hitRadius -> onTapEndSide(BoardSide.RIGHT)
                        }
                    }
                },
        ) {
            val screenCx = size.width / 2f
            val screenCy = size.height / 2f

            // Subtle etched parlor table medallion in the background
            drawParlorEmblem(screenCx, screenCy, min(size.width, size.height) * 0.36f)

            if (layout == null) {
                // Empty board hint circle at center
                val r = 34.dp.toPx()
                drawCircle(
                    color = BrassGold.copy(alpha = if (isPlayerTurn) 0.25f * pulse else 0.12f),
                    radius = r,
                    center = Offset(screenCx, screenCy),
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawBoardLabel(
                    text = if (mustPlayDoubleSix) "6|6" else "MULAI",
                    x = screenCx,
                    y = screenCy,
                    textSizePx = 13.dp.toPx(),
                    color = if (isPlayerTurn) BrassGoldBright else BrassGold.copy(alpha = 0.65f),
                )
                return@Canvas
            }

            // Draw all laid domino tiles first, then draw the latest tile on top with a glowing halo + pop-in scale
            var latestPt = layout.tiles.firstOrNull { it.placedOrder == lastPlacedOrder }
            for (pt in layout.tiles) {
                if (pt.placedOrder == lastPlacedOrder) {
                    latestPt = pt
                    continue
                }
                val sx = screenCx + (pt.left - smoothCenterX) * smoothScale
                val sy = screenCy + (pt.top - smoothCenterY) * smoothScale
                val sw = pt.width * smoothScale
                val sh = pt.height * smoothScale

                drawDominoFace(
                    topLeft = Offset(sx, sy),
                    size = Size(sw, sh),
                    pipFirst = pt.pipFirst,
                    pipSecond = pt.pipSecond,
                    isVertical = pt.isVertical,
                    highlightColor = null,
                    alpha = 1f,
                    showDepthLip = true,
                )
            }

            if (latestPt != null) {
                val baseW = latestPt.width * smoothScale
                val baseH = latestPt.height * smoothScale
                val cx = screenCx + (latestPt.centerX - smoothCenterX) * smoothScale
                val cy = screenCy + (latestPt.centerY - smoothCenterY) * smoothScale

                if (hideLatestTile) {
                    val slotX = cx - baseW / 2f
                    val slotY = cy - baseH / 2f
                    drawRoundRect(
                        color = BrassGoldBright.copy(alpha = 0.14f * pulse),
                        topLeft = Offset(slotX - 2.dp.toPx(), slotY - 2.dp.toPx()),
                        size = Size(baseW + 4.dp.toPx(), baseH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                    drawRoundRect(
                        color = BrassGoldBright.copy(alpha = 0.7f * pulse),
                        topLeft = Offset(slotX - 2.dp.toPx(), slotY - 2.dp.toPx()),
                        size = Size(baseW + 4.dp.toPx(), baseH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx()),
                    )
                } else {
                    val popScale = latestPop.value
                    val sw = baseW * popScale
                    val sh = baseH * popScale
                    val sx = cx - sw / 2f
                    val sy = cy - sh / 2f
                    val haloPad = (6.dp.toPx() + 3.dp.toPx() * pulse)

                    drawRoundRect(
                        color = BrassGoldBright.copy(alpha = 0.28f * pulse),
                        topLeft = Offset(sx - haloPad, sy - haloPad),
                        size = Size(sw + haloPad * 2f, sh + haloPad * 2f),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    )
                    drawRoundRect(
                        color = BrassGoldBright.copy(alpha = 0.85f * pulse),
                        topLeft = Offset(sx - 2.5.dp.toPx(), sy - 2.5.dp.toPx()),
                        size = Size(sw + 5.dp.toPx(), sh + 5.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawDominoFace(
                        topLeft = Offset(sx, sy),
                        size = Size(sw, sh),
                        pipFirst = latestPt.pipFirst,
                        pipSecond = latestPt.pipSecond,
                        isVertical = latestPt.isVertical,
                        highlightColor = BrassGoldBright,
                        alpha = 1f,
                        showDepthLip = true,
                    )
                }
            }

            // Draw open end numeric badges (Kiri & Kanan)
            drawOpenEndMarker(
                layout = layout,
                screenCx = screenCx,
                screenCy = screenCy,
                smoothCenterX = smoothCenterX,
                smoothCenterY = smoothCenterY,
                smoothScale = smoothScale,
                isLeft = true,
                isHighlighted = awaitingLeft || (isPlayerTurn && selectedTile == null),
                isTapTarget = awaitingLeft,
                pulse = pulse,
            )
            drawOpenEndMarker(
                layout = layout,
                screenCx = screenCx,
                screenCy = screenCy,
                smoothCenterX = smoothCenterX,
                smoothCenterY = smoothCenterY,
                smoothScale = smoothScale,
                isLeft = false,
                isHighlighted = awaitingRight || (isPlayerTurn && selectedTile == null),
                isTapTarget = awaitingRight,
                pulse = pulse,
            )
        }
    }
}

private fun DrawScope.drawParlorEmblem(cx: Float, cy: Float, radius: Float) {
    drawCircle(
        color = BrassGold.copy(alpha = 0.06f),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 1.5.dp.toPx()),
    )
    drawCircle(
        color = BrassGold.copy(alpha = 0.04f),
        radius = radius * 0.72f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.dp.toPx()),
    )
    // Subtle cross hair compass lines
    drawLine(
        color = BrassGold.copy(alpha = 0.05f),
        start = Offset(cx - radius, cy),
        end = Offset(cx + radius, cy),
        strokeWidth = 1.dp.toPx(),
    )
    drawLine(
        color = BrassGold.copy(alpha = 0.05f),
        start = Offset(cx, cy - radius),
        end = Offset(cx, cy + radius),
        strokeWidth = 1.dp.toPx(),
    )
}

private fun DrawScope.drawOpenEndMarker(
    layout: BoardLayoutResult,
    screenCx: Float,
    screenCy: Float,
    smoothCenterX: Float,
    smoothCenterY: Float,
    smoothScale: Float,
    isLeft: Boolean,
    isHighlighted: Boolean,
    isTapTarget: Boolean,
    pulse: Float,
) {
    val worldX = if (isLeft) layout.leftEndCenterX else layout.rightEndCenterX
    val worldY = if (isLeft) layout.leftEndCenterY else layout.rightEndCenterY
    val value = if (isLeft) layout.leftEndValue else layout.rightEndValue

    val mx = screenCx + (worldX - smoothCenterX) * smoothScale
    val my = screenCy + (worldY - smoothCenterY) * smoothScale
    val baseR = if (isTapTarget) 16.dp.toPx() else 12.dp.toPx()

    if (isTapTarget) {
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.32f * pulse),
            radius = baseR * (1.25f + 0.25f * pulse),
            center = Offset(mx, my),
        )
    }

    drawCircle(
        color = if (isTapTarget) BrassGoldBright else FeltDeep.copy(alpha = 0.88f),
        radius = baseR,
        center = Offset(mx, my),
    )
    drawCircle(
        color = if (isHighlighted) BrassGoldBright.copy(alpha = pulse) else BrassGold.copy(alpha = 0.45f),
        radius = baseR,
        center = Offset(mx, my),
        style = Stroke(width = if (isTapTarget) 2.5.dp.toPx() else 1.4.dp.toPx()),
    )
    drawBoardLabel(
        text = value.toString(),
        x = mx,
        y = my,
        textSizePx = if (isTapTarget) 14.dp.toPx() else 11.dp.toPx(),
        color = if (isTapTarget) Color(0xFF1E1404) else BrassGoldBright,
    )
}

private fun DrawScope.drawBoardLabel(
    text: String,
    x: Float,
    y: Float,
    textSizePx: Float,
    color: Color,
) {
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = textSizePx
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        this.color = android.graphics.Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt(),
        )
    }
    val baseline = y - (paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(text, x, baseline, paint)
}
