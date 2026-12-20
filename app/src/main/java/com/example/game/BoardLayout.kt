package com.example.game

import kotlin.math.max
import kotlin.math.min

data class PlacedBoardTile(
    val chainIndex: Int,
    val tile: DominoTile,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val isVertical: Boolean,
    val pipFirst: Int,   // left half if horizontal, top half if vertical
    val pipSecond: Int,  // right half if horizontal, bottom half if vertical
    val isLeftEnd: Boolean,
    val isRightEnd: Boolean,
    val placedOrder: Int,
) {
    val left: Float get() = centerX - width / 2f
    val right: Float get() = centerX + width / 2f
    val top: Float get() = centerY - height / 2f
    val bottom: Float get() = centerY + height / 2f
}

data class BoardLayoutResult(
    val tiles: List<PlacedBoardTile>,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val leftEndCenterX: Float,
    val leftEndCenterY: Float,
    val leftEndValue: Int,
    val rightEndCenterX: Float,
    val rightEndCenterY: Float,
    val rightEndValue: Int,
    val leftOutDirX: Float,
    val leftOutDirY: Float,
    val rightOutDirX: Float,
    val rightOutDirY: Float,
) {
    val contentWidth: Float get() = (maxX - minX).coerceAtLeast(1f)
    val contentHeight: Float get() = (maxY - minY).coerceAtLeast(1f)
}

/**
 * Collision-proof dual-branch serpentine domino layout engine.
 * - Right branch expands rightward from anchor and snakes downward row by row.
 * - Left branch expands leftward from anchor and snakes upward row by row.
 * Every tile is mathematically guaranteed to align its matching pip half flush
 * with the previous tile and never overlap another row.
 */
object BoardLayoutEngine {
    const val UNIT = 34f     // short side of a domino tile in board units
    const val LENGTH = 68f   // long side of a domino tile in board units
    const val GAP = 3f       // subtle spacing between adjacent tiles
    private const val HALF_ROW_LIMIT = 158f

    fun layout(chain: List<ChainTile>, anchorIndex: Int): BoardLayoutResult? {
        if (chain.isEmpty()) return null
        val safeAnchor = anchorIndex.coerceIn(0, chain.lastIndex)
        val placed = ArrayList<PlacedBoardTile>(chain.size)

        val anchor = chain[safeAnchor]
        val anchorVertical = anchor.tile.isDouble
        val anchorW = if (anchorVertical) UNIT else LENGTH
        val anchorH = if (anchorVertical) LENGTH else UNIT
        val anchorPlaced = PlacedBoardTile(
            chainIndex = safeAnchor,
            tile = anchor.tile,
            centerX = 0f,
            centerY = 0f,
            width = anchorW,
            height = anchorH,
            isVertical = anchorVertical,
            pipFirst = anchor.outerLeft,
            pipSecond = anchor.outerRight,
            isLeftEnd = safeAnchor == 0,
            isRightEnd = safeAnchor == chain.lastIndex,
            placedOrder = anchor.placedOrder,
        )
        placed.add(anchorPlaced)

        // Track indicator directions for ends
        var rightOutX = 1f
        var rightOutY = 0f
        var rightEndCx = anchorPlaced.right + 16f
        var rightEndCy = 0f

        var leftOutX = -1f
        var leftOutY = 0f
        var leftEndCx = anchorPlaced.left - 16f
        var leftEndCy = 0f

        // --- RIGHT BRANCH (starts going RIGHT, turns DOWN) ---
        if (safeAnchor < chain.lastIndex) {
            val branchOut = layoutBranch(
                chain = chain,
                indices = (safeAnchor + 1)..chain.lastIndex,
                startEdgeX = anchorPlaced.right,
                startRowY = 0f,
                startDirX = 1,
                turnDirY = 1,
                prevWasDouble = anchorVertical,
                prevCrossHalf = anchorH / 2f,
                isRightBranch = true,
            )
            placed.addAll(branchOut.tiles)
            rightEndCx = branchOut.endMarkerX
            rightEndCy = branchOut.endMarkerY
            rightOutX = branchOut.outDirX
            rightOutY = branchOut.outDirY
        }

        // --- LEFT BRANCH (starts going LEFT, turns UP) ---
        if (safeAnchor > 0) {
            val branchOut = layoutBranch(
                chain = chain,
                indices = (safeAnchor - 1) downTo 0,
                startEdgeX = anchorPlaced.left,
                startRowY = 0f,
                startDirX = -1,
                turnDirY = -1,
                prevWasDouble = anchorVertical,
                prevCrossHalf = anchorH / 2f,
                isRightBranch = false,
            )
            placed.addAll(branchOut.tiles)
            leftEndCx = branchOut.endMarkerX
            leftEndCy = branchOut.endMarkerY
            leftOutX = branchOut.outDirX
            leftOutY = branchOut.outDirY
        }

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in placed) {
            minX = min(minX, p.left)
            maxX = max(maxX, p.right)
            minY = min(minY, p.top)
            maxY = max(maxY, p.bottom)
        }
        // Include space for pulsing end markers
        minX = min(minX, min(leftEndCx - 20f, rightEndCx - 20f))
        maxX = max(maxX, max(leftEndCx + 20f, rightEndCx + 20f))
        minY = min(minY, min(leftEndCy - 20f, rightEndCy - 20f))
        maxY = max(maxY, max(leftEndCy + 20f, rightEndCy + 20f))

        return BoardLayoutResult(
            tiles = placed.sortedBy { it.placedOrder },
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
            leftEndCenterX = leftEndCx,
            leftEndCenterY = leftEndCy,
            leftEndValue = chain.first().outerLeft,
            rightEndCenterX = rightEndCx,
            rightEndCenterY = rightEndCy,
            rightEndValue = chain.last().outerRight,
            leftOutDirX = leftOutX,
            leftOutDirY = leftOutY,
            rightOutDirX = rightOutX,
            rightOutDirY = rightOutY,
        )
    }

    private data class BranchResult(
        val tiles: List<PlacedBoardTile>,
        val endMarkerX: Float,
        val endMarkerY: Float,
        val outDirX: Float,
        val outDirY: Float,
    )

    private fun layoutBranch(
        chain: List<ChainTile>,
        indices: IntProgression,
        startEdgeX: Float,
        startRowY: Float,
        startDirX: Int,
        turnDirY: Int,
        prevWasDouble: Boolean,
        prevCrossHalf: Float,
        isRightBranch: Boolean,
    ): BranchResult {
        val result = ArrayList<PlacedBoardTile>()
        var edgeX = startEdgeX
        var rowY = startRowY
        var dirX = startDirX
        var lastWasDouble = prevWasDouble
        var lastCrossHalf = prevCrossHalf
        var justTurned = false
        var lastPlaced: PlacedBoardTile? = null
        var lastTurnCenterX = startEdgeX
        var lastOutDirX = startDirX.toFloat()
        var lastOutDirY = 0f
        var endMarkerX = startEdgeX + startDirX * 16f
        var endMarkerY = startRowY

        for (idx in indices) {
            val ct = chain[idx]
            // Inner pip attaches to previous tile; outer pip faces away along branch
            val innerPip = if (isRightBranch) ct.outerLeft else ct.outerRight
            val outerPip = if (isRightBranch) ct.outerRight else ct.outerLeft
            val isEnd = if (isRightBranch) idx == chain.lastIndex else idx == 0

            val isDouble = ct.tile.isDouble
            val stepAlong = if (isDouble) UNIT else LENGTH
            val projectedFarX = edgeX + dirX * (GAP + stepAlong)

            val shouldTurn = !justTurned && (
                (dirX > 0 && projectedFarX > HALF_ROW_LIMIT) ||
                    (dirX < 0 && projectedFarX < -HALF_ROW_LIMIT)
                )

            if (shouldTurn) {
                // Place a vertical connector tile going in turnDirY (down for right branch, up for left)
                val turnCenterX = edgeX - dirX * (UNIT / 2f)
                val turnCenterY = rowY + turnDirY * (lastCrossHalf + GAP + LENGTH / 2f)
                val pipTop = if (turnDirY > 0) innerPip else outerPip
                val pipBottom = if (turnDirY > 0) outerPip else innerPip

                val placedTurn = PlacedBoardTile(
                    chainIndex = idx,
                    tile = ct.tile,
                    centerX = turnCenterX,
                    centerY = turnCenterY,
                    width = UNIT,
                    height = LENGTH,
                    isVertical = true,
                    pipFirst = pipTop,
                    pipSecond = pipBottom,
                    isLeftEnd = !isRightBranch && isEnd,
                    isRightEnd = isRightBranch && isEnd,
                    placedOrder = ct.placedOrder,
                )
                result.add(placedTurn)
                lastPlaced = placedTurn
                lastTurnCenterX = turnCenterX

                // Advance to next horizontal row reversing direction
                val nextDirX = -dirX
                rowY = turnCenterY + turnDirY * (LENGTH / 2f + GAP + UNIT / 2f)
                // Put the inner edge of the next horizontal tile flush with the connector's outer vertical edge
                edgeX = turnCenterX - nextDirX * (UNIT / 2f) - nextDirX * GAP
                dirX = nextDirX
                lastWasDouble = false
                lastCrossHalf = UNIT / 2f
                justTurned = true

                lastOutDirX = 0f
                lastOutDirY = turnDirY.toFloat()
                endMarkerX = turnCenterX
                endMarkerY = turnCenterY + turnDirY * (LENGTH / 2f + 16f)
            } else {
                // Along horizontal rows, doubles stand vertically crosswise (berdiri).
                // Right after a vertical corner turn, a double sits centered crosswise (horizontal)
                // directly beneath/above the vertical connector so the joint stays symmetric.
                val placeVertical = isDouble && !justTurned
                val w = if (placeVertical) UNIT else LENGTH
                val h = if (placeVertical) LENGTH else UNIT
                val along = w
                val crossHalf = h / 2f

                val cx = if (justTurned && isDouble) {
                    lastTurnCenterX
                } else {
                    edgeX + dirX * (GAP + along / 2f)
                }
                val cy = rowY

                val pipFirst = if (dirX > 0) innerPip else outerPip
                val pipSecond = if (dirX > 0) outerPip else innerPip

                val placedTile = PlacedBoardTile(
                    chainIndex = idx,
                    tile = ct.tile,
                    centerX = cx,
                    centerY = cy,
                    width = w,
                    height = h,
                    isVertical = placeVertical,
                    pipFirst = pipFirst,
                    pipSecond = pipSecond,
                    isLeftEnd = !isRightBranch && isEnd,
                    isRightEnd = isRightBranch && isEnd,
                    placedOrder = ct.placedOrder,
                )
                result.add(placedTile)
                lastPlaced = placedTile

                edgeX = cx + dirX * (along / 2f)
                lastWasDouble = placeVertical
                lastCrossHalf = crossHalf
                justTurned = false

                lastOutDirX = dirX.toFloat()
                lastOutDirY = 0f
                endMarkerX = edgeX + dirX * 16f
                endMarkerY = cy
            }
        }

        return BranchResult(
            tiles = result,
            endMarkerX = endMarkerX,
            endMarkerY = endMarkerY,
            outDirX = lastOutDirX,
            outDirY = lastOutDirY,
        )
    }
}
