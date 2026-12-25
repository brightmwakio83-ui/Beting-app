package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EvVigPoint
import com.example.data.OddsMath
import com.example.data.ParlayEvPoint
import com.example.data.ProbabilityCurvePoint
import com.example.data.ProjectionDayPoint
import com.example.data.SlipTrajectoryPoint
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ProbabilityChartMode(val label: String) {
    IMPLIED("Implied %"),
    ODDS("Decimal Odds"),
    GAP("Vig Tax Δ"),
}

@Composable
fun ChartLegendItem(
    color: Color,
    label: String,
    isDashed: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isDashed) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier
                        .width(6.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
                Box(
                    Modifier
                        .width(6.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        } else {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MarginGaugeRing(
    rtpPercent: Double,
    holdPercent: Double,
    overroundSumPct: Double,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val animatedHold by animateFloatAsState(
        targetValue = (holdPercent / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "hold_sweep",
    )

    Box(
        modifier = modifier.size(144.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(136.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val startAngle = 145f
            val totalSweep = 250f

            // Background track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Player RTP segment
            val holdSweep = (totalSweep * animatedHold).coerceIn(0f, totalSweep)
            val rtpSweep = (totalSweep - holdSweep).coerceAtLeast(0f)
            if (rtpSweep > 0f) {
                drawArc(
                    color = primaryColor,
                    startAngle = startAngle,
                    sweepAngle = rtpSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            // House Edge segment
            if (holdSweep > 0.5f) {
                drawArc(
                    color = secondaryColor,
                    startAngle = startAngle + rtpSweep,
                    sweepAngle = holdSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "BOOK SUM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = OddsMath.formatPercent(overroundSumPct),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (holdPercent > 0.1) secondaryColor else primaryColor,
            )
            Text(
                text = "RTP ${OddsMath.formatPercent(rtpPercent)}",
                style = MaterialTheme.typography.labelSmall,
                color = primaryColor,
            )
        }
    }
}

@Composable
fun ProbabilityCurveChart(
    points: List<ProbabilityCurvePoint>,
    fixtureFairProbs: List<Double>,
    mode: ProbabilityChartMode,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    var selectedIdx by remember(points.size) { mutableIntStateOf(points.size / 2) }
    val clampedIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[clampedIdx]

    val fairColor = MaterialTheme.colorScheme.tertiary
    val offeredColor = MaterialTheme.colorScheme.primary
    val gapColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

    val (yMin, yMax, yTopLabel, yMidLabel, yBotLabel) = when (mode) {
        ProbabilityChartMode.IMPLIED -> {
            val maxV = maxOf(100.0, points.maxOf { it.impliedProb * 100.0 })
            AxisSpec(0.0, maxV, "100%", "50%", "0%")
        }
        ProbabilityChartMode.ODDS -> {
            val maxOdds = points.maxOf { maxOf(it.fairOdds, it.offeredOdds) }.coerceAtLeast(4.0)
            AxisSpec(
                1.0,
                maxOdds,
                "${OddsMath.formatOdds(maxOdds)}x",
                "${OddsMath.formatOdds((maxOdds + 1.0) / 2.0)}x",
                "1.00x",
            )
        }
        ProbabilityChartMode.GAP -> {
            val maxGap = maxOf(5.0, points.maxOf { it.impliedGapPct } * 1.15)
            AxisSpec(
                0.0,
                maxGap,
                "+${OddsMath.formatPercent(maxGap)}",
                "+${OddsMath.formatPercent(maxGap / 2.0)}",
                "0.0%",
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Live inspection readout strip
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.small,
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniStat(
                    label = "Fair Prob",
                    value = OddsMath.formatPercent(selected.fairProb * 100.0),
                    color = fairColor,
                )
                MiniStat(
                    label = if (mode == ProbabilityChartMode.ODDS) "Fair Odds" else "Implied",
                    value = if (mode == ProbabilityChartMode.ODDS) {
                        "${OddsMath.formatOdds(selected.fairOdds)}x"
                    } else {
                        OddsMath.formatPercent(selected.impliedProb * 100.0)
                    },
                    color = if (mode == ProbabilityChartMode.ODDS) fairColor else offeredColor,
                )
                MiniStat(
                    label = if (mode == ProbabilityChartMode.ODDS) "Offered" else "Vig Gap",
                    value = if (mode == ProbabilityChartMode.ODDS) {
                        "${OddsMath.formatOdds(selected.offeredOdds)}x"
                    } else {
                        "+${OddsMath.formatPercent(selected.impliedGapPct)}"
                    },
                    color = gapColor,
                )
                MiniStat(
                    label = "Odds Cut",
                    value = "-${OddsMath.formatPercent(selected.oddsCompressionPct)}",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // Interactive Canvas
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .height(176.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(yTopLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(yMidLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(yBotLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(176.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            selectedIdx = (ratio * points.lastIndex).roundToInt()
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            selectedIdx = (ratio * points.lastIndex).roundToInt()
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val topPad = 10f
                val botPad = 10f
                val usableH = (h - topPad - botPad).coerceAtLeast(1f)
                val rangeY = (yMax - yMin).coerceAtLeast(0.001)

                fun xFor(index: Int): Float =
                    if (points.size <= 1) w / 2f else (index.toFloat() / points.lastIndex) * w

                fun yFor(value: Double): Float {
                    val norm = ((value - yMin) / rangeY).toFloat().coerceIn(0f, 1f)
                    return topPad + usableH * (1f - norm)
                }

                // Grid lines
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = topPad + usableH * frac
                    drawLine(
                        color = gridColor.copy(alpha = if (frac == 1f) 0.9f else 0.4f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (frac == 1f) 2f else 1f,
                    )
                }

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

                when (mode) {
                    ProbabilityChartMode.IMPLIED -> {
                        val fairPath = Path()
                        val impliedPath = Path()
                        val gapFill = Path()

                        points.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val yFair = yFor(pt.fairProb * 100.0)
                            val yImp = yFor(pt.impliedProb * 100.0)
                            if (idx == 0) {
                                fairPath.moveTo(x, yFair)
                                impliedPath.moveTo(x, yImp)
                                gapFill.moveTo(x, yImp)
                            } else {
                                fairPath.lineTo(x, yFair)
                                impliedPath.lineTo(x, yImp)
                                gapFill.lineTo(x, yImp)
                            }
                        }
                        for (idx in points.lastIndex downTo 0) {
                            gapFill.lineTo(xFor(idx), yFor(points[idx].fairProb * 100.0))
                        }
                        gapFill.close()

                        drawPath(
                            path = gapFill,
                            brush = Brush.verticalGradient(
                                colors = listOf(gapColor.copy(alpha = 0.34f), gapColor.copy(alpha = 0.08f))
                            ),
                        )
                        drawPath(
                            path = fairPath,
                            color = fairColor,
                            style = Stroke(width = 3.5f, pathEffect = dashEffect, cap = StrokeCap.Round),
                        )
                        drawPath(
                            path = impliedPath,
                            color = offeredColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )

                        // Fixture probability markers
                        fixtureFairProbs.forEach { prob ->
                            val normX = ((prob - 0.10) / 0.80).toFloat().coerceIn(0f, 1f)
                            val nearest = (normX * points.lastIndex).roundToInt()
                            val px = normX * w
                            val py = yFor(points[nearest].impliedProb * 100.0)
                            drawCircle(color = offeredColor.copy(alpha = 0.35f), radius = 7f, center = Offset(px, py))
                        }
                    }

                    ProbabilityChartMode.ODDS -> {
                        val fairPath = Path()
                        val offPath = Path()
                        val areaPath = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val yFair = yFor(pt.fairOdds)
                            val yOff = yFor(pt.offeredOdds)
                            if (idx == 0) {
                                fairPath.moveTo(x, yFair)
                                offPath.moveTo(x, yOff)
                                areaPath.moveTo(x, yOff)
                            } else {
                                fairPath.lineTo(x, yFair)
                                offPath.lineTo(x, yOff)
                                areaPath.lineTo(x, yOff)
                            }
                        }
                        for (idx in points.lastIndex downTo 0) {
                            areaPath.lineTo(xFor(idx), yFor(points[idx].fairOdds))
                        }
                        areaPath.close()

                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(gapColor.copy(alpha = 0.30f), gapColor.copy(alpha = 0.05f))
                            ),
                        )
                        drawPath(
                            path = fairPath,
                            color = fairColor,
                            style = Stroke(width = 3.5f, pathEffect = dashEffect, cap = StrokeCap.Round),
                        )
                        drawPath(
                            path = offPath,
                            color = offeredColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    ProbabilityChartMode.GAP -> {
                        val gapPath = Path()
                        val areaPath = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val y = yFor(pt.impliedGapPct)
                            if (idx == 0) {
                                gapPath.moveTo(x, y)
                                areaPath.moveTo(x, h - botPad)
                                areaPath.lineTo(x, y)
                            } else {
                                gapPath.lineTo(x, y)
                                areaPath.lineTo(x, y)
                            }
                        }
                        areaPath.lineTo(w, h - botPad)
                        areaPath.close()

                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(gapColor.copy(alpha = 0.42f), gapColor.copy(alpha = 0.02f))
                            ),
                        )
                        drawPath(
                            path = gapPath,
                            color = gapColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }

                // Crosshair + active dot
                val cx = xFor(clampedIdx)
                drawLine(
                    color = crosshairColor,
                    start = Offset(cx, topPad),
                    end = Offset(cx, h - botPad),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                )
                val activeY = when (mode) {
                    ProbabilityChartMode.IMPLIED -> yFor(selected.impliedProb * 100.0)
                    ProbabilityChartMode.ODDS -> yFor(selected.offeredOdds)
                    ProbabilityChartMode.GAP -> yFor(selected.impliedGapPct)
                }
                val dotColor = if (mode == ProbabilityChartMode.GAP) gapColor else offeredColor
                drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 14f, center = Offset(cx, activeY))
                drawCircle(color = dotColor, radius = 6.5f, center = Offset(cx, activeY))
            }
        }

        // X-Axis Labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("10%", "30%", "50%", "70%", "90%").forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (mode) {
                ProbabilityChartMode.IMPLIED -> {
                    ChartLegendItem(fairColor, "True Fair Prob", isDashed = true)
                    ChartLegendItem(offeredColor, "Implied w/ Vig")
                    ChartLegendItem(gapColor, "House Margin")
                }
                ProbabilityChartMode.ODDS -> {
                    ChartLegendItem(fairColor, "Fair 1/p Odds", isDashed = true)
                    ChartLegendItem(offeredColor, "Offered Odds")
                    ChartLegendItem(gapColor, "Payout Cut")
                }
                ProbabilityChartMode.GAP -> {
                    ChartLegendItem(gapColor, "Implied Probability Tax (+%)")
                }
            }
        }
    }
}

@Composable
fun EvVigCurveChart(
    points: List<EvVigPoint>,
    activeVigPercent: Double,
    modeledVigPercent: Double,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val initialIdx = points.indexOfFirst { abs(it.vigPercent - activeVigPercent) <= 0.55 }.takeIf { it >= 0 } ?: 5
    var selectedIdx by remember(points.size, activeVigPercent) { mutableIntStateOf(initialIdx) }
    val clampedIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[clampedIdx]

    val houseColor = MaterialTheme.colorScheme.primary
    val playerEvColor = MaterialTheme.colorScheme.error
    val modeledPinColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val maxAbs = maxOf(15.0, points.maxOf { maxOf(abs(it.playerEvPercent), it.houseHoldPercent) })

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.small,
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniStat("Vig", OddsMath.formatPercent(selected.vigPercent), modeledPinColor)
                MiniStat("Player EV", "${if (selected.playerEvPercent >= 0) "" else ""}${OddsMath.formatPercent(selected.playerEvPercent)}", playerEvColor)
                MiniStat("House Hold", "+${OddsMath.formatPercent(selected.houseHoldPercent)}", houseColor)
                MiniStat("RTP", OddsMath.formatPercent(selected.rtpPercent), MaterialTheme.colorScheme.tertiary)
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .height(172.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text("+${maxAbs.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = houseColor)
                Text("0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("-${maxAbs.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = playerEvColor)
            }
            Spacer(Modifier.width(8.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(172.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            selectedIdx = (ratio * points.lastIndex).roundToInt()
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            selectedIdx = (ratio * points.lastIndex).roundToInt()
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f
                val maxSpan = (h / 2f) - 10f

                fun xFor(vig: Double): Float {
                    val maxV = points.last().vigPercent.coerceAtLeast(1.0)
                    return ((vig / maxV) * w).toFloat().coerceIn(0f, w)
                }

                fun yFor(pct: Double): Float {
                    val norm = (pct / maxAbs).toFloat().coerceIn(-1f, 1f)
                    return midY - norm * maxSpan
                }

                // Grid lines
                drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(0f, midY - maxSpan), end = Offset(w, midY - maxSpan), strokeWidth = 1f)
                drawLine(color = gridColor.copy(alpha = 0.9f), start = Offset(0f, midY), end = Offset(w, midY), strokeWidth = 2f)
                drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(0f, midY + maxSpan), end = Offset(w, midY + maxSpan), strokeWidth = 1f)

                val housePath = Path()
                val houseFill = Path()
                val evPath = Path()
                val evFill = Path()

                points.forEachIndexed { idx, pt ->
                    val x = xFor(pt.vigPercent)
                    val yH = yFor(pt.houseHoldPercent)
                    val yE = yFor(pt.playerEvPercent)
                    if (idx == 0) {
                        housePath.moveTo(x, yH)
                        houseFill.moveTo(x, midY)
                        houseFill.lineTo(x, yH)
                        evPath.moveTo(x, yE)
                        evFill.moveTo(x, midY)
                        evFill.lineTo(x, yE)
                    } else {
                        housePath.lineTo(x, yH)
                        houseFill.lineTo(x, yH)
                        evPath.lineTo(x, yE)
                        evFill.lineTo(x, yE)
                    }
                }
                houseFill.lineTo(w, midY)
                houseFill.close()
                evFill.lineTo(w, midY)
                evFill.close()

                drawPath(
                    path = houseFill,
                    brush = Brush.verticalGradient(listOf(houseColor.copy(alpha = 0.34f), houseColor.copy(alpha = 0.03f)), startY = 0f, endY = midY),
                )
                drawPath(
                    path = evFill,
                    brush = Brush.verticalGradient(listOf(playerEvColor.copy(alpha = 0.03f), playerEvColor.copy(alpha = 0.34f)), startY = midY, endY = h),
                )
                drawPath(housePath, color = houseColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(evPath, color = playerEvColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                // Modeled vig dashed marker
                val modX = xFor(modeledVigPercent)
                drawLine(
                    color = modeledPinColor.copy(alpha = 0.7f),
                    start = Offset(modX, 6f),
                    end = Offset(modX, h - 6f),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )

                // Active scrubbed marker
                val selX = xFor(selected.vigPercent)
                drawCircle(color = houseColor.copy(alpha = 0.28f), radius = 12f, center = Offset(selX, yFor(selected.houseHoldPercent)))
                drawCircle(color = houseColor, radius = 6f, center = Offset(selX, yFor(selected.houseHoldPercent)))
                drawCircle(color = playerEvColor.copy(alpha = 0.28f), radius = 12f, center = Offset(selX, yFor(selected.playerEvPercent)))
                drawCircle(color = playerEvColor, radius = 6f, center = Offset(selX, yFor(selected.playerEvPercent)))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("0%", "3%", "6%", "9%", "12%", "15%").forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegendItem(houseColor, "House Hold (+%)")
            ChartLegendItem(playerEvColor, "Player EV (-%)")
            ChartLegendItem(modeledPinColor, "Modeler Pin", isDashed = true)
        }
    }
}

@Composable
fun ParlayCompoundingChart(
    points: List<ParlayEvPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    var selectedIdx by remember { mutableIntStateOf(2.coerceAtMost(points.lastIndex)) }
    val clampedIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[clampedIdx]

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    val maxEdge = maxOf(20.0, points.maxOf { it.houseEdgePercent } * 1.12)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.small,
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniStat("Slip", "${selected.legs}-Leg", secondaryColor)
                MiniStat("Player EV", OddsMath.formatPercent(selected.playerEvPercent), errorColor)
                MiniStat("House Edge", "+${OddsMath.formatPercent(selected.houseEdgePercent)}", primaryColor)
                MiniStat("Odds", "${OddsMath.formatOdds(selected.combinedOfferedOdds)}x", MaterialTheme.colorScheme.tertiary)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val slot = size.width / points.size.toFloat()
                        selectedIdx = (offset.x / slot).toInt().coerceIn(0, points.lastIndex)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / points.size
            val barW = slotW * 0.56f
            val usableH = h - 18f

            drawLine(color = trackColor, start = Offset(0f, h), end = Offset(w, h), strokeWidth = 2f)
            drawLine(color = trackColor.copy(alpha = 0.4f), start = Offset(0f, h * 0.5f), end = Offset(w, h * 0.5f), strokeWidth = 1f)

            val trendPath = Path()
            points.forEachIndexed { idx, pt ->
                val ratio = (pt.houseEdgePercent / maxEdge).toFloat().coerceIn(0.04f, 1f)
                val barH = usableH * ratio
                val left = idx * slotW + (slotW - barW) / 2f
                val top = h - barH
                val isSelected = idx == clampedIdx

                // Subtle background track
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.22f),
                    topLeft = Offset(left, 6f),
                    size = Size(barW, h - 6f),
                    cornerRadius = CornerRadius(10f, 10f),
                )
                drawRoundRect(
                    color = if (isSelected) secondaryColor else errorColor.copy(alpha = 0.72f),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(10f, 10f),
                )

                val cx = left + barW / 2f
                if (idx == 0) trendPath.moveTo(cx, top) else trendPath.lineTo(cx, top)
            }

            drawPath(
                path = trendPath,
                color = primaryColor.copy(alpha = 0.85f),
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            points.forEachIndexed { idx, pt ->
                val ratio = (pt.houseEdgePercent / maxEdge).toFloat().coerceIn(0.04f, 1f)
                val barH = usableH * ratio
                val cx = idx * slotW + slotW / 2f
                val top = h - barH
                drawCircle(
                    color = if (idx == clampedIdx) secondaryColor else primaryColor,
                    radius = if (idx == clampedIdx) 7f else 4f,
                    center = Offset(cx, top),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == clampedIdx
                Text(
                    text = "${pt.legs}L",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegendItem(errorColor, "Compounded House Edge (%)")
            ChartLegendItem(primaryColor, "Trend Curve")
            ChartLegendItem(secondaryColor, "Selected Leg")
        }
    }
}

@Composable
fun SlipTrajectoryChart(
    points: List<SlipTrajectoryPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return

    val actualColor = MaterialTheme.colorScheme.primary
    val lossColor = MaterialTheme.colorScheme.error
    val expectedColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val minVal = points.minOf { minOf(it.cumulativeActualPnL, it.cumulativeExpectedPnL) }.coerceAtMost(-50.0)
    val maxVal = points.maxOf { maxOf(it.cumulativeActualPnL, it.cumulativeExpectedPnL) }.coerceAtLeast(50.0)
    val span = (maxVal - minVal).coerceAtLeast(100.0)
    val latest = points.last()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiniStat(
                label = "Actual P&L",
                value = OddsMath.formatTokens(latest.cumulativeActualPnL, showSign = true),
                color = if (latest.cumulativeActualPnL >= 0) actualColor else lossColor,
            )
            MiniStat(
                label = "Expected EV",
                value = OddsMath.formatTokens(latest.cumulativeExpectedPnL, showSign = true),
                color = expectedColor,
            )
            val luckDelta = latest.cumulativeActualPnL - latest.cumulativeExpectedPnL
            MiniStat(
                label = "Variance Δ",
                value = OddsMath.formatTokens(luckDelta, showSign = true),
                color = if (luckDelta >= 0) MaterialTheme.colorScheme.tertiary else lossColor,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp),
        ) {
            val w = size.width
            val h = size.height
            val pad = 12f
            val usableH = h - pad * 2f

            fun xFor(idx: Int): Float = (idx.toFloat() / points.lastIndex) * w
            fun yFor(value: Double): Float {
                val norm = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                return pad + usableH * (1f - norm)
            }

            // Zero baseline
            val zeroY = yFor(0.0)
            drawLine(
                color = gridColor,
                start = Offset(0f, zeroY),
                end = Offset(w, zeroY),
                strokeWidth = 2f,
            )
            drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(0f, pad), end = Offset(w, pad), strokeWidth = 1f)
            drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(0f, h - pad), end = Offset(w, h - pad), strokeWidth = 1f)

            val actualPath = Path()
            val expectedPath = Path()
            val areaPath = Path()

            points.forEachIndexed { idx, pt ->
                val x = xFor(idx)
                val yA = yFor(pt.cumulativeActualPnL)
                val yE = yFor(pt.cumulativeExpectedPnL)
                if (idx == 0) {
                    actualPath.moveTo(x, yA)
                    expectedPath.moveTo(x, yE)
                    areaPath.moveTo(x, zeroY)
                    areaPath.lineTo(x, yA)
                } else {
                    actualPath.lineTo(x, yA)
                    expectedPath.lineTo(x, yE)
                    areaPath.lineTo(x, yA)
                }
            }
            areaPath.lineTo(w, zeroY)
            areaPath.close()

            val lineCol = if (latest.cumulativeActualPnL >= 0) actualColor else lossColor
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineCol.copy(alpha = 0.25f), lineCol.copy(alpha = 0.02f))
                ),
            )
            drawPath(
                path = expectedPath,
                color = expectedColor,
                style = Stroke(width = 3.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f), cap = StrokeCap.Round),
            )
            drawPath(
                path = actualPath,
                color = lineCol,
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            points.forEachIndexed { idx, pt ->
                if (idx > 0) {
                    drawCircle(
                        color = if (pt.isWin) actualColor else lossColor,
                        radius = 5f,
                        center = Offset(xFor(idx), yFor(pt.cumulativeActualPnL)),
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegendItem(if (latest.cumulativeActualPnL >= 0) actualColor else lossColor, "Actual Realized P&L")
            ChartLegendItem(expectedColor, "Expected EV Line", isDashed = true)
        }
    }
}

@Composable
fun ProjectionAreaChart(
    points: List<ProjectionDayPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxHandle = maxOf(100.0, points.maxOf { it.cumulativeHandle })

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp),
        ) {
            val w = size.width
            val h = size.height
            val pad = 8f
            val usableH = h - pad * 2f

            fun xFor(idx: Int): Float =
                if (points.size <= 1) w / 2f else (idx.toFloat() / points.lastIndex) * w

            fun yFor(value: Double): Float {
                val norm = (value / maxHandle).toFloat().coerceIn(0f, 1f)
                return pad + usableH * (1f - norm)
            }

            drawLine(color = gridColor.copy(alpha = 0.8f), start = Offset(0f, h - pad), end = Offset(w, h - pad), strokeWidth = 2f)
            drawLine(color = gridColor.copy(alpha = 0.35f), start = Offset(0f, h * 0.5f), end = Offset(w, h * 0.5f), strokeWidth = 1f)

            val handleLine = Path()
            val handleFill = Path()
            val surplusLine = Path()
            val surplusFill = Path()

            points.forEachIndexed { idx, pt ->
                val x = xFor(idx)
                val yH = yFor(pt.cumulativeHandle)
                val yS = yFor(pt.cumulativeSurplus)
                if (idx == 0) {
                    handleLine.moveTo(x, yH)
                    handleFill.moveTo(x, h - pad)
                    handleFill.lineTo(x, yH)
                    surplusLine.moveTo(x, yS)
                    surplusFill.moveTo(x, h - pad)
                    surplusFill.lineTo(x, yS)
                } else {
                    handleLine.lineTo(x, yH)
                    handleFill.lineTo(x, yH)
                    surplusLine.lineTo(x, yS)
                    surplusFill.lineTo(x, yS)
                }
            }
            handleFill.lineTo(w, h - pad)
            handleFill.close()
            surplusFill.lineTo(w, h - pad)
            surplusFill.close()

            drawPath(
                handleFill,
                brush = Brush.verticalGradient(listOf(tertiaryColor.copy(alpha = 0.25f), tertiaryColor.copy(alpha = 0.02f))),
            )
            drawPath(
                surplusFill,
                brush = Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.45f), primaryColor.copy(alpha = 0.04f))),
            )
            drawPath(handleLine, color = tertiaryColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            drawPath(surplusLine, color = primaryColor, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEach { pt ->
                Text("D${pt.day}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegendItem(tertiaryColor, "30-Day Cumulative Handle")
            ChartLegendItem(primaryColor, "House Surplus")
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
    }
}

private data class AxisSpec(
    val min: Double,
    val max: Double,
    val topLabel: String,
    val midLabel: String,
    val bottomLabel: String,
)
