package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EvVigPoint
import com.example.data.HouseMarginBreakdown
import com.example.data.MarketAuditRow
import com.example.data.OddsMath
import com.example.data.ParlayEvPoint
import com.example.data.ProbabilityCurvePoint
import com.example.data.SlipTrajectoryPoint
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EvChartMode(val label: String) {
    VIG_CURVE("EV vs Vig"),
    PARLAY("Parlay 1–8L"),
}

@Composable
fun AnalyticsCardShell(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(iconTint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (trailing != null) {
                    trailing()
                }
            }
            content()
        }
    }
}

@Composable
fun HouseMarginGaugeCard(
    localVig: Float,
    savedVig: Double,
    breakdown: HouseMarginBreakdown,
    onVigDrag: (Float) -> Unit,
    onSaveVig: (Double) -> Unit,
) {
    AnalyticsCardShell(
        icon = Icons.Rounded.DonutLarge,
        iconTint = MaterialTheme.colorScheme.secondary,
        title = "House Margin & Overround",
        subtitle = "Adjust live market vig (0%–15%) to inspect payout split & hold.",
        trailing = {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = OddsMath.formatPercent(localVig.toDouble()),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MarginGaugeRing(
                rtpPercent = breakdown.rtpPercent,
                holdPercent = breakdown.holdPercent,
                overroundSumPct = breakdown.overroundSumPct,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MarginStatRow("House Hold", "+${OddsMath.formatPercent(breakdown.holdPercent)}", MaterialTheme.colorScheme.secondary)
                MarginStatRow("Fair 50/50", "${OddsMath.formatOdds(breakdown.fairCoinOdds)}x", MaterialTheme.colorScheme.tertiary)
                MarginStatRow("Offered 50/50", "${OddsMath.formatOdds(breakdown.offeredCoinOdds)}x", MaterialTheme.colorScheme.primary)
                MarginStatRow("Break-Even WR", OddsMath.formatPercent(breakdown.breakEvenWinRatePct), MaterialTheme.colorScheme.onSurface)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Simulated Vig Slider",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Active: ${OddsMath.formatPercent(savedVig)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = localVig,
                onValueChange = { onVigDrag((it * 2f).roundToInt() / 2f) },
                valueRange = 0f..15f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier.testTag("vig_slider"),
            )
        }

        Text(
            text = "Each side of a fair coin flip pays ${OddsMath.formatOdds(breakdown.offeredCoinOdds)}x instead of 2.00x, requiring a ${OddsMath.formatPercent(breakdown.breakEvenWinRatePct)} hit rate just to break even (+${OddsMath.formatPercent(breakdown.impliedSideEdgePct)} implied shift).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { onSaveVig(localVig.toDouble()) },
            enabled = abs(localVig - savedVig) > 0.05,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("apply_vig_button"),
        ) {
            Text("Apply ${OddsMath.formatPercent(localVig.toDouble())} Vig to Markets")
        }
    }
}

@Composable
fun ProbabilityCurveCard(
    points: List<ProbabilityCurvePoint>,
    fixtureFairProbs: List<Double>,
    vigPercent: Double,
) {
    var mode by remember { mutableStateOf(ProbabilityChartMode.IMPLIED) }

    AnalyticsCardShell(
        icon = Icons.Rounded.ShowChart,
        iconTint = MaterialTheme.colorScheme.tertiary,
        title = "Probability & Odds Curves",
        subtitle = "Fair win probability (10%–90%) vs vig-adjusted prices at ${OddsMath.formatPercent(vigPercent)}.",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProbabilityChartMode.entries.forEach { tab ->
                FilterChip(
                    selected = mode == tab,
                    onClick = { mode = tab },
                    label = { Text(tab.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.testTag("prob_mode_${tab.name.lowercase()}"),
                )
            }
        }

        ProbabilityCurveChart(
            points = points,
            fixtureFairProbs = fixtureFairProbs,
            mode = mode,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Tap or drag across the curve to inspect exact probability & odds compression.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ExpectedValueCard(
    evByVigPoints: List<EvVigPoint>,
    parlayPoints: List<ParlayEvPoint>,
    activeVigPercent: Double,
    modeledVigPercent: Double,
) {
    var mode by remember { mutableStateOf(EvChartMode.VIG_CURVE) }

    AnalyticsCardShell(
        icon = Icons.Rounded.AutoGraph,
        iconTint = MaterialTheme.colorScheme.primary,
        title = "Expected Value (EV%) Charts",
        subtitle = "Track single-leg EV decay & multiplicative parlay edge compounding.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EvChartMode.entries.forEach { tab ->
                FilterChip(
                    selected = mode == tab,
                    onClick = { mode = tab },
                    label = { Text(tab.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("ev_mode_${tab.name.lowercase()}"),
                )
            }
        }

        when (mode) {
            EvChartMode.VIG_CURVE -> {
                EvVigCurveChart(
                    points = evByVigPoints,
                    activeVigPercent = activeVigPercent,
                    modeledVigPercent = modeledVigPercent,
                )
                Text(
                    text = "Player EV is symmetric to house hold: RTP = 1 / (1 + vig). Every +1% increase in vig shifts long-term value directly to the book.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EvChartMode.PARLAY -> {
                ParlayCompoundingChart(points = parlayPoints)
                Text(
                    text = "Combining picks multiplies the house edge geometrically: Effective RTP = (1 / (1 + vig))^N legs at ${OddsMath.formatPercent(activeVigPercent)} vig.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun RealizedTrajectoryCard(
    trajectory: List<SlipTrajectoryPoint>,
    totalVolume: Double,
    totalPayouts: Double,
    houseProfit: Double,
) {
    AnalyticsCardShell(
        icon = Icons.Rounded.BarChart,
        iconTint = MaterialTheme.colorScheme.primary,
        title = "Actual vs Expected EV Trajectory",
        subtitle = "Cumulative virtual P&L from your settled Firestore slips vs theoretical EV.",
    ) {
        if (trajectory.size >= 2) {
            SlipTrajectoryChart(points = trajectory)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        } else {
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
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Percent,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "No settled slips plotted yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Place and simulate results in Slips to chart your real cumulative P&L against the expected house vig curve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        HouseLedgerChart(
            totalVolume = totalVolume,
            totalPayouts = totalPayouts,
            houseProfit = houseProfit,
        )
    }
}

@Composable
fun MarketOverroundAuditCard(
    rows: List<MarketAuditRow>,
    vigPercent: Double,
) {
    AnalyticsCardShell(
        icon = Icons.Rounded.TableChart,
        iconTint = MaterialTheme.colorScheme.secondary,
        title = "Live Market Overround Audit",
        subtitle = "Real fixture math calculated at ${OddsMath.formatPercent(vigPercent)} vig.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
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
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.matchTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${row.sport.label} · ${row.league}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "Book ${OddsMath.formatPercent(row.impliedSumPct)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            row.outcomes.forEach { out ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = out.shortCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${OddsMath.formatOdds(out.offeredOdds)}x",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Fair ${OddsMath.formatOdds(out.fairOdds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Overround: +${OddsMath.formatPercent(row.overroundPct)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = "Eff. Hold: ${OddsMath.formatPercent(row.effectiveHoldPct)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarginStatRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
        )
    }
}
