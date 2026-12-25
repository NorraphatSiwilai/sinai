package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Concept
import com.example.data.Connection
import com.example.ui.theme.LocalSynapseAccents
import com.example.ui.theme.PlusJakartaSansFamily
import kotlin.math.hypot
import kotlin.math.min

private fun quadPoint(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val u = 1f - t
    val x = u * u * p0.x + 2f * u * t * p1.x + t * t * p2.x
    val y = u * u * p0.y + 2f * u * t * p1.y + t * t * p2.y
    return Offset(x, y)
}

@Composable
fun NeuralCanvas(
    concepts: List<Concept>,
    connections: List<Connection>,
    selectedConceptId: String?,
    onSelectConcept: (String?) -> Unit,
    onMoveConceptEnd: (String, Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalSynapseAccents.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val localOffsets = remember { mutableStateMapOf<String, Offset>() }
    var draggingId by remember { mutableStateOf<String?>(null) }

    val connectedCounts = remember(connections) {
        val counts = mutableMapOf<String, Int>()
        connections.forEach {
            counts[it.fromConceptId] = (counts[it.fromConceptId] ?: 0) + 1
            counts[it.toConceptId] = (counts[it.toConceptId] ?: 0) + 1
        }
        counts
    }

    val selectedNeighbors = remember(selectedConceptId, connections) {
        if (selectedConceptId == null) emptySet()
        else buildSet {
            add(selectedConceptId)
            connections.forEach {
                if (it.fromConceptId == selectedConceptId) add(it.toConceptId)
                if (it.toConceptId == selectedConceptId) add(it.fromConceptId)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "synapse_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_t",
    )

    val hitRadiusPx = with(density) { 30.dp.toPx() }
    val labelStyle = remember {
        TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
        )
    }

    fun nodeCenter(concept: Concept, w: Float, h: Float): Offset {
        val live = localOffsets[concept.id]
        return if (live != null && draggingId == concept.id) {
            live
        } else {
            val padX = w * 0.08f
            val padY = h * 0.10f
            Offset(
                x = padX + concept.posX.toFloat().coerceIn(0f, 1f) * (w - padX * 2f),
                y = padY + concept.posY.toFloat().coerceIn(0f, 1f) * (h - padY * 2f),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("neural_atlas_canvas")
            .onSizeChanged { canvasSize = it }
            .pointerInput(concepts) {
                detectTapGestures { tapOffset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val hit = concepts.lastOrNull { concept ->
                        val c = nodeCenter(concept, w, h)
                        hypot(tapOffset.x - c.x, tapOffset.y - c.y) <= hitRadiusPx
                    }
                    onSelectConcept(hit?.id)
                }
            }
            .pointerInput(concepts) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val hit = concepts.lastOrNull { concept ->
                            val c = nodeCenter(concept, w, h)
                            hypot(startOffset.x - c.x, startOffset.y - c.y) <= hitRadiusPx
                        }
                        if (hit != null) {
                            draggingId = hit.id
                            localOffsets[hit.id] = nodeCenter(hit, w, h)
                            onSelectConcept(hit.id)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        val id = draggingId ?: return@detectDragGestures
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val padX = w * 0.08f
                        val padY = h * 0.10f
                        val current = localOffsets[id] ?: return@detectDragGestures
                        localOffsets[id] = Offset(
                            x = (current.x + dragAmount.x).coerceIn(padX, w - padX),
                            y = (current.y + dragAmount.y).coerceIn(padY, h - padY),
                        )
                    },
                    onDragEnd = {
                        val id = draggingId ?: return@detectDragGestures
                        val pos = localOffsets[id]
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val padX = w * 0.08f
                        val padY = h * 0.10f
                        if (pos != null) {
                            val normX = ((pos.x - padX) / (w - padX * 2f).coerceAtLeast(1f))
                                .toDouble().coerceIn(0.06, 0.94)
                            val normY = ((pos.y - padY) / (h - padY * 2f).coerceAtLeast(1f))
                                .toDouble().coerceIn(0.08, 0.92)
                            onMoveConceptEnd(id, normX, normY)
                        }
                        draggingId = null
                        localOffsets.remove(id)
                    },
                    onDragCancel = {
                        draggingId?.let { localOffsets.remove(it) }
                        draggingId = null
                    },
                )
            }
    ) {
        val textColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
        val mutedColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        val nodeSurfaceColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Atmospheric radial nebula
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accents.activeBridge.copy(alpha = 0.08f),
                        accents.aiSpark.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = min(w, h) * 0.72f,
                )
            )

            // Subtle coordinate starfield grid
            val step = 36.dp.toPx()
            val dotRadius = 1.1.dp.toPx()
            var gx = step / 2f
            while (gx < w) {
                var gy = step / 2f
                while (gy < h) {
                    drawCircle(
                        color = accents.canvasGridDot.copy(alpha = 0.55f),
                        radius = dotRadius,
                        center = Offset(gx, gy),
                    )
                    gy += step
                }
                gx += step
            }

            val positions = concepts.associate { it.id to nodeCenter(it, w, h) }

            // Draw synaptic pathways (curved Bezier arcs)
            connections.forEachIndexed { idx, edge ->
                val p0 = positions[edge.fromConceptId] ?: return@forEachIndexed
                val p2 = positions[edge.toConceptId] ?: return@forEachIndexed
                val isHighlighted = selectedConceptId == null ||
                    edge.fromConceptId == selectedConceptId ||
                    edge.toConceptId == selectedConceptId
                val alphaScale = if (isHighlighted) 1f else 0.16f

                val mid = Offset((p0.x + p2.x) * 0.5f, (p0.y + p2.y) * 0.5f)
                val dx = p2.x - p0.x
                val dy = p2.y - p0.y
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val curveSign = if (idx % 2 == 0) 1f else -1f
                val curveOffset = min(dist * 0.16f, 44.dp.toPx()) * curveSign
                val ctrl = Offset(
                    x = mid.x - (dy / dist) * curveOffset,
                    y = mid.y + (dx / dist) * curveOffset,
                )

                val edgeColor = when {
                    edge.strength >= 4L -> accents.strongPathway
                    edge.strength >= 2L -> accents.activeBridge
                    else -> accents.isolatedFact
                }
                val strokeWidth = (1.6f + edge.strength.toFloat() * 0.65f).dp.toPx()

                val path = Path().apply {
                    moveTo(p0.x, p0.y)
                    quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
                }

                // Soft outer glow
                if (isHighlighted && edge.strength >= 2L) {
                    drawPath(
                        path = path,
                        color = edgeColor.copy(alpha = 0.22f),
                        style = Stroke(width = strokeWidth * 2.8f, cap = StrokeCap.Round),
                    )
                }

                drawPath(
                    path = path,
                    color = edgeColor.copy(alpha = 0.85f * alphaScale),
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = if (edge.strength <= 1L) {
                            PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        } else null,
                    ),
                )

                // Animated traveling synaptic spark
                if (isHighlighted) {
                    val t = (pulseProgress + idx * 0.23f) % 1f
                    val spark = quadPoint(p0, ctrl, p2, t)
                    drawCircle(
                        color = edgeColor.copy(alpha = 0.35f),
                        radius = 6.dp.toPx(),
                        center = spark,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 2.6.dp.toPx(),
                        center = spark,
                    )
                }

                // Show compact relation pill label when selected node touches this edge
                if (selectedConceptId != null && isHighlighted && edge.relationLabel.isNotBlank()) {
                    val labelCenter = quadPoint(p0, ctrl, p2, 0.5f)
                    val measured = textMeasurer.measure(
                        text = edge.relationLabel.take(22),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = edgeColor,
                        ),
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            x = labelCenter.x - measured.size.width / 2f,
                            y = labelCenter.y - measured.size.height - 4.dp.toPx(),
                        ),
                    )
                }
            }

            // Draw concept nodes
            concepts.forEach { concept ->
                val center = positions[concept.id] ?: return@forEach
                val degree = connectedCounts[concept.id] ?: 0
                val isIsolated = degree == 0
                val isSelected = concept.id == selectedConceptId
                val isDimmed = selectedConceptId != null && concept.id !in selectedNeighbors

                val coreColor = when {
                    isIsolated -> accents.isolatedFact
                    concept.masteryLevel >= 4L || degree >= 3 -> accents.strongPathway
                    else -> accents.activeBridge
                }
                val alphaScale = if (isDimmed) 0.26f else 1f
                val baseRadius = (13.dp + (degree.coerceAtMost(4) * 2.5f).dp).toPx()
                val ringRadius = if (isSelected) baseRadius + 9.dp.toPx() else baseRadius + 5.dp.toPx()

                // Halo glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coreColor.copy(alpha = (if (isSelected) 0.45f else 0.24f) * alphaScale),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = ringRadius * 1.9f,
                    ),
                    radius = ringRadius * 1.9f,
                    center = center,
                )

                // Outer selection / isolated warning ring
                if (isSelected || isIsolated) {
                    drawCircle(
                        color = coreColor.copy(alpha = (if (isSelected) 0.95f else 0.6f) * alphaScale),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(
                            width = (if (isSelected) 2.2.dp else 1.4.dp).toPx(),
                            pathEffect = if (isIsolated && !isSelected) {
                                PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            } else null,
                        ),
                    )
                }

                // Node body
                drawCircle(
                    color = nodeSurfaceColor.copy(alpha = alphaScale),
                    radius = baseRadius,
                    center = center,
                )
                drawCircle(
                    color = coreColor.copy(alpha = 0.88f * alphaScale),
                    radius = baseRadius * 0.56f,
                    center = center,
                )
                if (!isIsolated) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f * alphaScale),
                        radius = baseRadius * 0.20f,
                        center = center,
                    )
                }

                // Title label beneath node
                val measured = textMeasurer.measure(
                    text = concept.title,
                    style = labelStyle.copy(
                        color = (if (isSelected) textColor else mutedColor).copy(alpha = alphaScale),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = 108.dp.roundToPx()),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = center.x - measured.size.width / 2f,
                        y = center.y + baseRadius + 9.dp.toPx(),
                    ),
                )
            }
        }
    }
}
