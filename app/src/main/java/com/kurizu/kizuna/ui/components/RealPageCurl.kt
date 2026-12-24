package com.kurizu.kizuna.ui.components

import android.graphics.Matrix as AndroidMatrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Controller for programmatic animated page turns (tap zones, volume keys, etc.)
 * on [RealPageCurlContainer].
 */
class RealPageCurlController {
    internal var onRequestTurn: ((direction: Int) -> Unit)? = null

    fun turnNext() {
        onRequestTurn?.invoke(1)
    }

    fun turnPrev() {
        onRequestTurn?.invoke(-1)
    }
}

@Composable
fun rememberRealPageCurlController(): RealPageCurlController =
    remember { RealPageCurlController() }

/**
 * Horizontal book-style page container supporting:
 * - `"curl"`: Apple Books / Moon+ Reader **Real Page Turning Effect** — interactive 3D
 *   cylindrical paper curl with live finger tracking, reflected translucent back-of-page
 *   bleed-through, curved fold highlight, and realistic cast shadow onto the revealed page.
 * - `"slide"`: Smooth horizontal page slide.
 * - `"none"`: Instant page flip.
 */
@Composable
fun RealPageCurlContainer(
    pageIndex: Int,
    pageCount: Int,
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    effect: String,              // "curl" | "slide" | "none"
    turnSpeed: Float = 1.0f,     // 0.5x (slow) .. 2.0x (fast)
    paperBgColor: Color,
    tapZonesEnabled: Boolean,
    reduceMotion: Boolean,
    controller: RealPageCurlController,
    onPageChange: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
    pageContent: @Composable (index: Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val effectiveMode = when (effect) {
        "curl", "slide", "none" -> effect
        else -> "curl"
    }

    val latestPageIndex by rememberUpdatedState(pageIndex)
    val latestPageCount by rememberUpdatedState(pageCount)
    val latestHasPrevChapter by rememberUpdatedState(hasPrevChapter)
    val latestHasNextChapter by rememberUpdatedState(hasNextChapter)
    val latestOnPageChange by rememberUpdatedState(onPageChange)
    val latestOnPrevChapter by rememberUpdatedState(onPrevChapter)
    val latestOnNextChapter by rememberUpdatedState(onNextChapter)
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
    val latestTapZones by rememberUpdatedState(tapZonesEnabled)
    val latestMode by rememberUpdatedState(effectiveMode)
    val latestSpeed by rememberUpdatedState(turnSpeed.coerceIn(0.4f, 2.5f))

    fun scaledMs(baseMs: Int): Int =
        (baseMs / latestSpeed).toInt().coerceIn(110, 950)

    // Turn state: 0 = idle, +1 = turning forward (next), -1 = turning backward (prev)
    var turnDir by remember { mutableIntStateOf(0) }
    var isAnimating by remember { mutableStateOf(false) }

    // Curl touch coordinates (in px), corner Y (0f = top-right, h = bottom-right),
    // and peelZone: -1 = top corner, 0 = middle horizontal roll, +1 = bottom corner
    var touchX by remember { mutableFloatStateOf(0f) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var cornerY by remember { mutableFloatStateOf(0f) }
    var peelZone by remember { mutableIntStateOf(0) }

    // Slide progress (0f = resting, -w = moved left to next, +w = moved right to prev)
    var slideX by remember { mutableFloatStateOf(0f) }

    val currentLayer = rememberGraphicsLayer()
    val adjacentLayer = rememberGraphicsLayer()

    fun canTurn(dir: Int): Boolean = when {
        dir > 0 -> latestPageIndex < latestPageCount - 1 || latestHasNextChapter
        dir < 0 -> latestPageIndex > 0 || latestHasPrevChapter
        else -> false
    }

    fun commitTurn(dir: Int) {
        if (dir > 0) {
            if (latestPageIndex < latestPageCount - 1) {
                latestOnPageChange(latestPageIndex + 1)
            } else if (latestHasNextChapter) {
                latestOnNextChapter()
            }
        } else if (dir < 0) {
            if (latestPageIndex > 0) {
                latestOnPageChange(latestPageIndex - 1)
            } else if (latestHasPrevChapter) {
                latestOnPrevChapter()
            }
        }
    }

    fun animateProgrammaticTurn(dir: Int, tapY: Float? = null) {
        if (isAnimating || !canTurn(dir)) return
        val w = boxSize.width.toFloat()
        val h = boxSize.height.toFloat()
        if (w <= 1f || h <= 1f || latestMode == "none") {
            commitTurn(dir)
            return
        }

        // Cross-chapter turn triggers chapter load directly
        if (dir > 0 && latestPageIndex >= latestPageCount - 1) {
            latestOnNextChapter()
            return
        }
        if (dir < 0 && latestPageIndex <= 0) {
            latestOnPrevChapter()
            return
        }

        scope.launch {
            isAnimating = true
            if (latestMode == "slide") {
                slideX = 0f
                turnDir = dir
                val anim = Animatable(0f)
                val target = if (dir > 0) -w else w
                anim.animateTo(target, tween(scaledMs(240), easing = FastOutSlowInEasing)) {
                    slideX = value
                }
                commitTurn(dir)
                slideX = 0f
                turnDir = 0
                isAnimating = false
            } else {
                // Apple Real Page Curl programmatic animation (top corner, middle horizontal roll, or bottom corner)
                val zone = when {
                    tapY == null -> 0
                    tapY < h * 0.30f -> -1
                    tapY > h * 0.70f -> 1
                    else -> 0
                }
                peelZone = zone
                cornerY = if (zone < 0) 0f else h
                val startY = when {
                    zone < 0 -> h * 0.16f
                    zone > 0 -> h * 0.84f
                    else -> h * 0.5f
                }
                val endY = when {
                    zone < 0 -> h * 0.06f
                    zone > 0 -> h * 0.94f
                    else -> h * 0.5f
                }

                val startX = if (dir > 0) w * 0.94f else -w * 0.85f
                val targetX = if (dir > 0) -w * 1.02f else w * 1.01f
                val fromY = if (dir > 0) startY else endY
                val toY = if (dir > 0) endY else startY
                val dur = scaledMs(420)

                // Initialize coordinates BEFORE showing the curl canvas to prevent frame-1 flash
                touchX = startX
                touchY = fromY
                turnDir = dir

                val xAnim = Animatable(startX)
                val yAnim = Animatable(fromY)
                val yJob = launch {
                    yAnim.animateTo(toY, tween(dur, easing = FastOutSlowInEasing)) {
                        touchY = value
                    }
                }
                xAnim.animateTo(targetX, tween(dur, easing = FastOutSlowInEasing)) {
                    touchX = value
                }
                yJob.join()
                commitTurn(dir)
                turnDir = 0
                isAnimating = false
            }
        }
    }

    LaunchedEffect(controller) {
        controller.onRequestTurn = { dir -> animateProgrammaticTurn(dir) }
    }

    // Reset turn state cleanly if chapter/page count changes underneath
    LaunchedEffect(pageCount) {
        if (turnDir != 0 && !isAnimating) {
            turnDir = 0
        }
    }

    val adjacentIndex = when {
        turnDir > 0 -> (pageIndex + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
        turnDir < 0 -> (pageIndex - 1).coerceAtLeast(0)
        else -> pageIndex
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(pageIndex, pageCount, hasPrevChapter, hasNextChapter, effectiveMode) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (isAnimating) return@awaitEachGesture

                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w <= 1f || h <= 1f) return@awaitEachGesture

                    val downPos = down.position
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, downPos)

                    var dragging = false
                    var dragDir = 0
                    var crossChapterSwipe = false
                    var totalDx = 0f
                    var totalDy = 0f
                    var lastUpTime = down.uptimeMillis

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (change != null) lastUpTime = change.uptimeMillis
                            break
                        }
                        lastUpTime = change.uptimeMillis

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!dragging && abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.15f) {
                            val intendedDir = if (totalDx < 0f) 1 else -1
                            if (!canTurn(intendedDir)) {
                                // At very first/last page with no adjacent chapter
                                continue
                            }
                            dragging = true
                            dragDir = intendedDir
                            change.consume()

                            val isCrossChapter = (dragDir > 0 && latestPageIndex >= latestPageCount - 1) ||
                                (dragDir < 0 && latestPageIndex <= 0)
                            crossChapterSwipe = isCrossChapter

                            if (!isCrossChapter && latestMode != "none") {
                                if (latestMode == "curl") {
                                    val zone = when {
                                        downPos.y < h * 0.30f -> -1
                                        downPos.y > h * 0.70f -> 1
                                        else -> 0
                                    }
                                    peelZone = zone
                                    cornerY = if (zone < 0) 0f else h
                                    touchX = if (dragDir > 0) {
                                        (w - 4f + totalDx * 1.35f).coerceIn(-w * 0.98f, w * 0.99f)
                                    } else {
                                        (-w * 0.92f + totalDx * 1.85f).coerceIn(-w * 0.98f, w * 0.99f)
                                    }
                                    touchY = if (zone == 0) h * 0.5f else clampCurlY(change.position.y, h, cornerY)
                                } else {
                                    slideX = totalDx.coerceIn(-w, w)
                                }
                                turnDir = dragDir
                            }
                        } else if (dragging) {
                            change.consume()
                            if (!crossChapterSwipe && latestMode != "none") {
                                if (latestMode == "curl") {
                                    touchX = if (dragDir > 0) {
                                        (w - 4f + totalDx * 1.35f).coerceIn(-w * 0.98f, w * 0.99f)
                                    } else {
                                        (-w * 0.92f + totalDx * 1.85f).coerceIn(-w * 0.98f, w * 0.99f)
                                    }
                                    touchY = if (peelZone == 0) h * 0.5f else clampCurlY(change.position.y, h, cornerY)
                                } else {
                                    slideX = if (dragDir > 0) totalDx.coerceIn(-w, 0f) else totalDx.coerceIn(0f, w)
                                }
                            }
                        }
                    }

                    if (dragging) {
                        val vx = velocityTracker.calculateVelocity().x
                        val shouldCommit = when {
                            dragDir > 0 -> totalDx < -w * 0.18f || vx < -650f
                            dragDir < 0 -> totalDx > w * 0.18f || vx > 650f
                            else -> false
                        }

                        if (crossChapterSwipe || latestMode == "none") {
                            if (shouldCommit) commitTurn(dragDir)
                            turnDir = 0
                        } else if (latestMode == "slide") {
                            scope.launch {
                                isAnimating = true
                                val target = if (shouldCommit) {
                                    if (dragDir > 0) -w else w
                                } else 0f
                                val anim = Animatable(slideX)
                                anim.animateTo(target, tween(scaledMs(210), easing = FastOutSlowInEasing)) {
                                    slideX = value
                                }
                                if (shouldCommit) commitTurn(dragDir)
                                slideX = 0f
                                turnDir = 0
                                isAnimating = false
                            }
                        } else {
                            // Finish or spring-back the Apple 3D page curl
                            scope.launch {
                                isAnimating = true
                                val endY = when {
                                    peelZone == 0 -> h * 0.5f
                                    cornerY == 0f -> h * 0.06f
                                    else -> h * 0.94f
                                }
                                val targetX = when {
                                    dragDir > 0 && shouldCommit -> -w * 1.02f
                                    dragDir > 0 && !shouldCommit -> w * 1.01f
                                    dragDir < 0 && shouldCommit -> w * 1.01f
                                    else -> -w * 1.02f
                                }
                                val dur = scaledMs(280)
                                val xAnim = Animatable(touchX)
                                val yAnim = Animatable(touchY)
                                val yJob = launch {
                                    yAnim.animateTo(endY, tween(dur, easing = FastOutSlowInEasing)) {
                                        touchY = value
                                    }
                                }
                                xAnim.animateTo(targetX, tween(dur, easing = FastOutSlowInEasing)) {
                                    touchX = value
                                }
                                yJob.join()
                                if (shouldCommit) commitTurn(dragDir)
                                turnDir = 0
                                isAnimating = false
                            }
                        }
                    } else if (
                        abs(totalDx) <= touchSlop &&
                        abs(totalDy) <= touchSlop &&
                        (lastUpTime - down.uptimeMillis) < viewConfiguration.longPressTimeoutMillis
                    ) {
                        // Simple tap: respect tap zones (left = prev, center = chrome, right = next)
                        if (latestTapZones) {
                            when {
                                downPos.x < w * 0.30f -> animateProgrammaticTurn(-1, downPos.y)
                                downPos.x > w * 0.70f -> animateProgrammaticTurn(1, downPos.y)
                                else -> latestOnToggleChrome()
                            }
                        } else {
                            latestOnToggleChrome()
                        }
                    }
                }
            }
    ) {
        if (turnDir == 0) {
            // Idle: render active page directly (full native interactivity, zero overhead)
            Box(Modifier.fillMaxSize()) {
                pageContent(pageIndex)
            }
        } else if (effectiveMode == "slide") {
            val w = boxSize.width.toFloat().coerceAtLeast(1f)
            val dx = slideX
            // Adjacent page slides in from right (forward) or left (backward)
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = if (turnDir > 0) dx + w else dx - w
                    }
            ) {
                pageContent(adjacentIndex)
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dx
                        shadowElevation = 12f
                    }
            ) {
                pageContent(pageIndex)
            }
        } else {
            // Apple Books / Moon+ Reader 3D Real Page Turning Effect
            // Record current & adjacent pages into hardware GraphicsLayers without displaying raw boxes
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        currentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                pageContent(pageIndex)
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        adjacentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                pageContent(adjacentIndex)
            }

            // Forward turn (+1): current page curls off revealing next page underneath.
            // Backward turn (-1): previous page curls back onto screen over current page.
            val topLayer = if (turnDir > 0) currentLayer else adjacentLayer
            val underLayer = if (turnDir > 0) adjacentLayer else currentLayer

            Canvas(Modifier.fillMaxSize()) {
                if (peelZone == 0) {
                    drawMiddlePageCurl(
                        topLayer = topLayer,
                        underLayer = underLayer,
                        touchX = touchX,
                        paperBgColor = paperBgColor
                    )
                } else {
                    drawApplePageCurl(
                        topLayer = topLayer,
                        underLayer = underLayer,
                        touchX = touchX,
                        touchY = touchY,
                        cornerY = cornerY,
                        paperBgColor = paperBgColor
                    )
                }
            }
        }
    }
}

private fun clampCurlY(rawY: Float, h: Float, cornerY: Float): Float {
    val margin = h * 0.04f
    return if (cornerY == 0f) {
        rawY.coerceIn(margin, h * 0.46f)
    } else {
        rawY.coerceIn(h * 0.54f, h - margin)
    }
}

/**
 * Renders the realistic 3D cylindrical page curl (Apple Books / Moon+ Reader "Real Page Turning Effect").
 *
 * Geometry:
 *  - F = lifted corner (w, cornerY)
 *  - A = dragged tip (ax, ay)
 *  - G = midpoint(A, F); fold axis is perpendicular bisector of AF
 *  - E = fold axis intersection with horizontal edge (y = fy)
 *  - H = fold axis intersection with vertical edge (x = fx)
 *  - C, J = quadratic Bezier start points along page edges
 *  - B, K = tangency points connecting A to the curl curve
 *  - D, I = Bezier curve apices forming the 3D rolling cylinder edge
 */
private fun DrawScope.drawApplePageCurl(
    topLayer: GraphicsLayer,
    underLayer: GraphicsLayer,
    touchX: Float,
    touchY: Float,
    cornerY: Float,
    paperBgColor: Color
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    // Completely flat (no curl) -> draw top page cleanly
    if (touchX >= w - 1.5f) {
        drawLayer(topLayer)
        return
    }
    // Completely flipped -> draw under page cleanly
    if (touchX <= -w + 1.5f) {
        drawLayer(underLayer)
        return
    }

    val fx = w
    val fy = if (cornerY <= h * 0.5f) 0f else h

    var ax = touchX.coerceIn(-w * 0.99f, w - 2f)
    // Smoothly flatten the curl angle as the page finishes rolling across the left spine
    val progress = ((w - ax) / (2f * w)).coerceIn(0f, 1f)
    val minTilt = max(12f, h * 0.012f)
    val flatY = if (fy == 0f) minTilt else h - minTilt
    val blendFlat = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
    var ay = touchY * (1f - blendFlat * 0.68f) + flatY * (blendFlat * 0.68f)
    if (abs(ay - fy) < minTilt) {
        ay = if (fy == 0f) minTilt else h - minTilt
    }

    // Compute fold-axis intersections E (horizontal edge) and H (vertical edge)
    fun computePoints(px: Float, py: Float): FloatArray {
        val gx = (px + fx) * 0.5f
        val gy = (py + fy) * 0.5f
        val dx = (fx - gx).let { if (abs(it) < 0.5f) 0.5f else it }
        val dy = (fy - gy).let { if (abs(it) < 0.5f) (if (fy == 0f) -0.5f else 0.5f) else it }
        val ex = gx - (fy - gy) * (fy - gy) / dx
        val hy = gy - (fx - gx) * (fx - gx) / dy
        return floatArrayOf(gx, gy, ex, fy, fx, hy)
    }

    var pts = computePoints(ax, ay)
    var ex = pts[2]
    var cx = ex - (fx - ex) * 0.5f

    // Spine constraint: while dragging in the right half, prevent tearing off the left spine (x = 0)
    if (ax > 0f && cx < 0f) {
        val w0 = w - cx
        val w1 = abs(fx - ax).coerceAtLeast(1f)
        val w2 = (w * w1 / w0).coerceIn(1f, w - 1f)
        ax = (fx - w2).coerceIn(1f, w - 2f)
        val h1 = abs(fy - ay)
        val h2 = w2 * h1 / w1
        ay = if (fy == 0f) h2.coerceIn(3f, h - 3f) else (fy - h2).coerceIn(3f, h - 3f)
        pts = computePoints(ax, ay)
        ex = pts[2]
        cx = ex - (fx - ex) * 0.5f
    }

    val ey = pts[3]
    val hx = pts[4]
    val hy = pts[5]
    val cy = fy
    val jx = fx
    val jy = hy - (fy - hy) * 0.5f

    // Intersection helper for segments (p1->p2) and (p3->p4)
    fun intersect(
        x1: Float, y1: Float, x2: Float, y2: Float,
        x3: Float, y3: Float, x4: Float, y4: Float
    ): Offset {
        val denom = (x1 - x2) * (y3 - y4) - (y1 - y2) * (x3 - x4)
        if (abs(denom) < 0.001f) return Offset((x1 + x2) * 0.5f, (y1 + y2) * 0.5f)
        val t = ((x1 - x3) * (y3 - y4) - (y1 - y3) * (x3 - x4)) / denom
        return Offset(x1 + t * (x2 - x1), y1 + t * (y2 - y1))
    }

    val b = intersect(ax, ay, ex, ey, cx, cy, jx, jy)
    val k = intersect(ax, ay, hx, hy, cx, cy, jx, jy)

    // Exact de Casteljau subdivision control points at t = 0.5 for C-E-B and J-H-K
    // so that underRevealPath ∪ backOfPagePath == curlRegionPath with zero gap or overlap.
    val ceX = (cx + ex) * 0.5f
    val ceY = (cy + ey) * 0.5f
    val ebX = (ex + b.x) * 0.5f
    val ebY = (ey + b.y) * 0.5f
    val dxPt = (ceX + ebX) * 0.5f
    val dyPt = (ceY + ebY) * 0.5f

    val jhX = (jx + hx) * 0.5f
    val jhY = (jy + hy) * 0.5f
    val hkX = (hx + k.x) * 0.5f
    val hkY = (hy + k.y) * 0.5f
    val ixPt = (jhX + hkX) * 0.5f
    val iyPt = (jhY + hkY) * 0.5f

    // 1. Curl boundary path (covers both the back-of-page flap AND the revealed under-page)
    val curlRegionPath = Path().apply {
        moveTo(cx, cy)
        quadraticTo(ex, ey, b.x, b.y)
        lineTo(ax, ay)
        lineTo(k.x, k.y)
        quadraticTo(hx, hy, jx, jy)
        lineTo(fx, fy)
        close()
    }

    // Open lip curve (C -> B -> A -> K -> J) for the soft outer crease shadow along the lifted edge
    val curlLipPath = Path().apply {
        moveTo(cx, cy)
        quadraticTo(ex, ey, b.x, b.y)
        lineTo(ax, ay)
        lineTo(k.x, k.y)
        quadraticTo(hx, hy, jx, jy)
    }

    // 2. Revealed under-page path (exact lower half of both Bezier curves via CE and JH)
    val underRevealPath = Path().apply {
        moveTo(cx, cy)
        quadraticTo(ceX, ceY, dxPt, dyPt)
        lineTo(ixPt, iyPt)
        quadraticTo(jhX, jhY, jx, jy)
        lineTo(fx, fy)
        close()
    }

    // 3. Back-of-page flap path (exact upper half of both Bezier curves via EB and HK)
    val backOfPagePath = Path().apply {
        moveTo(ax, ay)
        lineTo(b.x, b.y)
        quadraticTo(ebX, ebY, dxPt, dyPt)
        lineTo(ixPt, iyPt)
        quadraticTo(hkX, hkY, k.x, k.y)
        close()
    }

    // Fold-axis unit vector & perpendicular normal pointing from A toward F (into revealed page)
    val foldDx = hx - ex
    val foldDy = hy - ey
    val foldLen = hypot(foldDx.toDouble(), foldDy.toDouble()).toFloat().coerceAtLeast(1f)
    val ux = foldDx / foldLen
    val uy = foldDy / foldLen

    // Normal perpendicular to fold line, oriented toward corner F
    var nx = -uy
    var ny = ux
    val dotToF = (fx - ex) * nx + (fy - ey) * ny
    if (dotToF < 0f) {
        nx = -nx
        ny = -ny
    }

    val isDarkPaper = paperBgColor.luminance() < 0.35f
    val curlWidth = (hypot((fx - ax).toDouble(), (fy - ay).toDouble()).toFloat() * 0.35f)
        .coerceIn(28f, w * 0.32f)

    // Helper to find a point on the fold axis / curve that lies inside the visible screen
    // so linear gradients (cast shadow, lip shadow, 3D cylinder lighting) never drift off-screen
    // when the fold becomes nearly vertical.
    fun visiblePointOnLine(px: Float, py: Float, dirX: Float, dirY: Float): Offset {
        // Intersect line P + t * dir with horizontal center line y = h * 0.5f if possible
        return if (abs(dirY) > 0.01f) {
            val t = (h * 0.5f - py) / dirY
            Offset((px + t * dirX).coerceIn(-w, w * 2f), h * 0.5f)
        } else {
            Offset(px.coerceIn(0f, w), py.coerceIn(0f, h))
        }
    }

    val foldAnchor = visiblePointOnLine(dxPt, dyPt, ux, uy)

    // ==================== LAYER 1: REVEALED UNDER PAGE + CAST SHADOW ====================
    drawLayer(underLayer)

    // Cast shadow thrown by the curling page onto the revealed under-page
    clipPath(underRevealPath) {
        val shadowOrigin = foldAnchor
        val shadowSpan = (curlWidth * 0.95f).coerceIn(36f, w * 0.28f)
        val shadowEnd = Offset(
            shadowOrigin.x + nx * shadowSpan,
            shadowOrigin.y + ny * shadowSpan
        )
        val maxAlpha = if (isDarkPaper) 0.72f else 0.38f
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = maxAlpha),
                    0.28f to Color.Black.copy(alpha = maxAlpha * 0.52f),
                    0.68f to Color.Black.copy(alpha = maxAlpha * 0.14f),
                    1.0f to Color.Transparent
                ),
                start = shadowOrigin,
                end = shadowEnd
            )
        )
    }

    // ==================== LAYER 2: FLAT TOP PAGE + CURVED LIP SHADOW ====================
    clipPath(curlRegionPath, clipOp = ClipOp.Difference) {
        drawLayer(topLayer)

        // Soft feathered shadow hugging ONLY the lifted curl lip (stops cleanly at C and J)
        val baseLipAlpha = if (isDarkPaper) 0.28f else 0.12f
        val maxLipStroke = (curlWidth * 0.36f).coerceIn(14f, 44f)
        drawPath(
            path = curlLipPath,
            color = Color.Black.copy(alpha = baseLipAlpha * 0.30f),
            style = Stroke(width = maxLipStroke, cap = StrokeCap.Round)
        )
        drawPath(
            path = curlLipPath,
            color = Color.Black.copy(alpha = baseLipAlpha * 0.45f),
            style = Stroke(width = maxLipStroke * 0.52f, cap = StrokeCap.Round)
        )
        drawPath(
            path = curlLipPath,
            color = Color.Black.copy(alpha = baseLipAlpha * 0.70f),
            style = Stroke(width = maxLipStroke * 0.20f, cap = StrokeCap.Round)
        )
    }

    // ==================== LAYER 3: 3D BACK OF CURLING PAGE ====================
    clipPath(backOfPagePath) {
        // Paper backing tint (slightly shifted so the curled sheet pops cleanly against both themes)
        val backPaperColor = if (isDarkPaper) {
            Color(
                red = (paperBgColor.red + 0.06f).coerceAtMost(1f),
                green = (paperBgColor.green + 0.055f).coerceAtMost(1f),
                blue = (paperBgColor.blue + 0.075f).coerceAtMost(1f),
                alpha = 1f
            )
        } else {
            Color(
                red = (paperBgColor.red * 0.965f).coerceIn(0f, 1f),
                green = (paperBgColor.green * 0.955f).coerceIn(0f, 1f),
                blue = (paperBgColor.blue * 0.94f).coerceIn(0f, 1f),
                alpha = 1f
            )
        }
        drawRect(color = backPaperColor)

        // Mirror-reflect the current page across the fold axis (E -> H) at translucent bleed-through alpha
        val r00 = 2f * ux * ux - 1f
        val r01 = 2f * ux * uy
        val r10 = 2f * ux * uy
        val r11 = 2f * uy * uy - 1f
        val tx = ex - (r00 * ex + r01 * ey)
        val ty = ey - (r10 * ex + r11 * ey)

        val reflectMatrix = AndroidMatrix().apply {
            setValues(
                floatArrayOf(
                    r00, r01, tx,
                    r10, r11, ty,
                    0f, 0f, 1f
                )
            )
        }

        val bleedPaint = Paint().apply {
            alpha = if (isDarkPaper) 0.26f else 0.22f
        }

        val backBounds = backOfPagePath.getBounds().intersect(Rect(0f, 0f, w, h))
        if (!backBounds.isEmpty) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(backBounds, bleedPaint)
                canvas.nativeCanvas.concat(reflectMatrix)
                drawLayer(topLayer)
                canvas.restore()
            }
        }

        // 3D cylindrical lighting shader across the rolling curl (crease shadow -> specular highlight -> edge shade)
        val foldMid = foldAnchor
        val distToTip = max(
            abs((ax - foldMid.x) * nx + (ay - foldMid.y) * ny),
            curlWidth * 0.45f
        )
        val lightEnd = Offset(
            foldMid.x - nx * distToTip,
            foldMid.y - ny * distToTip
        )

        val highlightColor = if (isDarkPaper) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.42f)
        val creaseShadow = if (isDarkPaper) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.24f)
        val edgeShade = if (isDarkPaper) Color.Black.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)

        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to creaseShadow,
                    0.16f to highlightColor,
                    0.42f to Color.Transparent,
                    0.82f to edgeShade,
                    1.0f to Color.Black.copy(alpha = if (isDarkPaper) 0.34f else 0.14f)
                ),
                start = foldMid,
                end = lightEnd
            )
        )
    }

    // Crisp hairline paper rim along the lifted page edges (A->B and A->K)
    val rimColor = if (isDarkPaper) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)
    drawLine(
        color = rimColor,
        start = Offset(ax, ay),
        end = b,
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = rimColor,
        start = Offset(ax, ay),
        end = k,
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
}

/**
 * Renders a realistic 3D cylindrical horizontal roll when peeling/swiping from the
 * middle of the page edge (Apple Books / Moon+ Reader middle-edge peel).
 */
private fun DrawScope.drawMiddlePageCurl(
    topLayer: GraphicsLayer,
    underLayer: GraphicsLayer,
    touchX: Float,
    paperBgColor: Color
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    if (touchX >= w - 1.5f) {
        drawLayer(topLayer)
        return
    }
    if (touchX <= -w + 1.5f) {
        drawLayer(underLayer)
        return
    }

    val ax = touchX.coerceIn(-w * 0.99f, w - 2f)
    val foldX = ((ax + w) * 0.5f).coerceIn(0f, w)
    val isDarkPaper = paperBgColor.luminance() < 0.35f
    val curlWidth = ((w - ax) * 0.35f).coerceIn(28f, w * 0.32f)

    // ==================== LAYER 1: REVEALED UNDER PAGE + CAST SHADOW ====================
    drawLayer(underLayer)

    if (foldX < w) {
        clipRect(left = foldX, top = 0f, right = w, bottom = h) {
            val shadowSpan = (curlWidth * 0.95f).coerceIn(36f, w * 0.28f)
            val maxAlpha = if (isDarkPaper) 0.72f else 0.38f
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = maxAlpha),
                        0.28f to Color.Black.copy(alpha = maxAlpha * 0.52f),
                        0.68f to Color.Black.copy(alpha = maxAlpha * 0.14f),
                        1.0f to Color.Transparent
                    ),
                    startX = foldX,
                    endX = foldX + shadowSpan
                )
            )
        }
    }

    // ==================== LAYER 2: FLAT TOP PAGE + LIP SHADOW ====================
    if (ax > 0.5f) {
        clipRect(left = 0f, top = 0f, right = ax, bottom = h) {
            drawLayer(topLayer)

            val lipSpan = (curlWidth * 0.26f).coerceIn(12f, 36f)
            val lipAlpha = if (isDarkPaper) 0.38f else 0.16f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = lipAlpha)),
                    startX = (ax - lipSpan).coerceAtLeast(0f),
                    endX = ax
                )
            )
        }
    }

    // ==================== LAYER 3: 3D ROLLING BACK OF CURLING PAGE ====================
    val flapLeft = ax.coerceAtLeast(0f)
    val flapRight = foldX.coerceIn(0f, w)
    if (flapRight > flapLeft + 0.5f) {
        clipRect(left = flapLeft, top = 0f, right = flapRight, bottom = h) {
            val backPaperColor = if (isDarkPaper) {
                Color(
                    red = (paperBgColor.red + 0.06f).coerceAtMost(1f),
                    green = (paperBgColor.green + 0.055f).coerceAtMost(1f),
                    blue = (paperBgColor.blue + 0.075f).coerceAtMost(1f),
                    alpha = 1f
                )
            } else {
                Color(
                    red = (paperBgColor.red * 0.965f).coerceIn(0f, 1f),
                    green = (paperBgColor.green * 0.955f).coerceIn(0f, 1f),
                    blue = (paperBgColor.blue * 0.94f).coerceIn(0f, 1f),
                    alpha = 1f
                )
            }
            drawRect(color = backPaperColor)

            // Mirror-reflect current page horizontally across x = foldX
            val reflectMatrix = AndroidMatrix().apply {
                setValues(
                    floatArrayOf(
                        -1f, 0f, 2f * foldX,
                        0f, 1f, 0f,
                        0f, 0f, 1f
                    )
                )
            }
            val bleedPaint = Paint().apply {
                alpha = if (isDarkPaper) 0.26f else 0.22f
            }
            val backBounds = Rect(flapLeft, 0f, flapRight, h)
            drawIntoCanvas { canvas ->
                canvas.saveLayer(backBounds, bleedPaint)
                canvas.nativeCanvas.concat(reflectMatrix)
                drawLayer(topLayer)
                canvas.restore()
            }

            // 3D cylindrical lighting shader across the rolling vertical fold (foldX -> ax)
            val distToTip = max(foldX - ax, curlWidth * 0.45f)
            val highlightColor = if (isDarkPaper) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.42f)
            val creaseShadow = if (isDarkPaper) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.24f)
            val edgeShade = if (isDarkPaper) Color.Black.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to creaseShadow,
                        0.16f to highlightColor,
                        0.42f to Color.Transparent,
                        0.82f to edgeShade,
                        1.0f to Color.Black.copy(alpha = if (isDarkPaper) 0.34f else 0.14f)
                    ),
                    start = Offset(foldX, h * 0.5f),
                    end = Offset(foldX - distToTip, h * 0.5f)
                )
            )
        }
    }

    // Crisp hairline paper rim along the lifted leading edge
    if (ax > 0.5f && ax < w - 0.5f) {
        val rimColor = if (isDarkPaper) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)
        drawLine(
            color = rimColor,
            start = Offset(ax, 0f),
            end = Offset(ax, h),
            strokeWidth = 1.4f,
            cap = StrokeCap.Round
        )
    }
}
