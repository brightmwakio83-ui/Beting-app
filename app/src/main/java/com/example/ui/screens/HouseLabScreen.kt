package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MatchCatalog
import com.example.data.OddsAnalyticsEngine
import com.example.data.OddsMath
import com.example.data.PredictionSlip
import com.example.data.UserProfile
import com.example.ui.components.AnalyticsCardShell
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.ExpectedValueCard
import com.example.ui.components.HouseMarginGaugeCard
import com.example.ui.components.KpiCard
import com.example.ui.components.MarketOverroundAuditCard
import com.example.ui.components.ProbabilityCurveCard
import com.example.ui.components.ProjectionAreaChart
import com.example.ui.components.RealizedTrajectoryCard
import com.example.ui.components.VirtualTokensPill
import com.example.viewmodel.HouseCalculatorInputs
import kotlin.math.roundToInt

private enum class AnalyticsFilter(val label: String, val testTag: String) {
    ALL("All Analytics", "analytics_filter_all"),
    MARGIN("Margins", "analytics_filter_margin"),
    CURVES("Curves", "analytics_filter_curves"),
    EV("EV & Audit", "analytics_filter_ev"),
}

@Composable
fun HouseLabScreen(
    profile: UserProfile,
    slips: List<PredictionSlip>,
    calculator: HouseCalculatorInputs,
    onSaveVig: (Double) -> Unit,
    onDailyUsersChange: (Float) -> Unit,
    onAvgStakeChange: (Float) -> Unit,
    onCalcVigChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var localVig by remember { mutableFloatStateOf(profile.houseMarginPercent.toFloat()) }
    var activeFilter by remember { mutableStateOf(AnalyticsFilter.ALL) }

    LaunchedEffect(profile.houseMarginPercent) {
        localVig = profile.houseMarginPercent.toFloat()
    }

    val vigDouble = localVig.toDouble()
    val marginBreakdown = remember(vigDouble) {
        OddsAnalyticsEngine.computeMarginBreakdown(vigDouble)
    }
    val probabilityPoints = remember(vigDouble) {
        OddsAnalyticsEngine.buildProbabilityCurve(vigDouble, steps = 17)
    }
    val fixtureFairProbs = remember {
        MatchCatalog.fixtures.flatMap { it.outcomes.map { o -> o.fairProbability } }
    }
    val evByVigPoints = remember {
        OddsAnalyticsEngine.buildEvByVigCurve(maxVig = 15.0, step = 1.0)
    }
    val parlayPoints = remember(vigDouble) {
        OddsAnalyticsEngine.buildParlayCompoundingCurve(vigDouble, maxLegs = 8)
    }
    val marketAuditRows = remember(vigDouble) {
        OddsAnalyticsEngine.buildMarketAudit(MatchCatalog.fixtures, vigDouble)
    }
    val slipTrajectory = remember(slips) {
        OddsAnalyticsEngine.buildSlipTrajectory(slips)
    }
    val projectionSeries = remember(calculator.dailyHandle, calculator.effectiveHoldPercent) {
        OddsAnalyticsEngine.buildProjectionSeries(
            dailyHandle = calculator.dailyHandle,
            effectiveHoldPercent = calculator.effectiveHoldPercent,
            days = 30,
        )
    }

    val showMargin = activeFilter == AnalyticsFilter.ALL || activeFilter == AnalyticsFilter.MARGIN
    val showCurves = activeFilter == AnalyticsFilter.ALL || activeFilter == AnalyticsFilter.CURVES
    val showEv = activeFilter == AnalyticsFilter.ALL || activeFilter == AnalyticsFilter.EV

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = MaterialTheme.shapes.large,
                    ),
            ) {
                AsyncBannerImage(
                    resId = R.drawable.img_house_vault,
                    contentDescription = "Odds analytics equilibrium prisms artwork",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VirtualTokensPill("LIVE ANALYTICS · VIRTUAL PT")
                    Text(
                        text = "Odds Analytics Dashboard",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Interactive house margin math, probability curves, and expected value charts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Section Filter Strip
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(AnalyticsFilter.entries) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag(filter.testTag),
                    )
                }
            }
        }

        // Top KPI Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KpiCard(
                        label = "Total Handle",
                        value = OddsMath.formatTokens(profile.totalVolume),
                        subtitle = "${profile.totalResolved} settled slips",
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = "House Surplus",
                        value = OddsMath.formatTokens(profile.houseProfit, showSign = true),
                        subtitle = "Realized hold ${OddsMath.formatPercent(profile.effectiveHoldPercent)}",
                        accentColor = if (profile.houseProfit >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KpiCard(
                        label = "Simulated Vig",
                        value = OddsMath.formatPercent(vigDouble),
                        subtitle = "Book ${OddsMath.formatPercent(marginBreakdown.overroundSumPct)}",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = "Player EV / RTP",
                        value = OddsMath.formatPercent(marginBreakdown.rtpPercent),
                        subtitle = "Edge -${OddsMath.formatPercent(marginBreakdown.holdPercent)}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // House Margin Gauge & Slider
        if (showMargin) {
            item {
                HouseMarginGaugeCard(
                    localVig = localVig,
                    savedVig = profile.houseMarginPercent,
                    breakdown = marginBreakdown,
                    onVigDrag = { localVig = it },
                    onSaveVig = onSaveVig,
                )
            }
        }

        // Probability & Odds Curves
        if (showCurves) {
            item {
                ProbabilityCurveCard(
                    points = probabilityPoints,
                    fixtureFairProbs = fixtureFairProbs,
                    vigPercent = vigDouble,
                )
            }
        }

        // Expected Value Charts (Single vs Vig + Parlay 1-8L)
        if (showEv) {
            item {
                ExpectedValueCard(
                    evByVigPoints = evByVigPoints,
                    parlayPoints = parlayPoints,
                    activeVigPercent = vigDouble,
                    modeledVigPercent = calculator.vigPercent.toDouble(),
                )
            }
        }

        // Realized Slip Trajectory + Ledger Bar Chart
        if (showMargin || showEv) {
            item {
                RealizedTrajectoryCard(
                    trajectory = slipTrajectory,
                    totalVolume = profile.totalVolume,
                    totalPayouts = profile.totalPayouts,
                    houseProfit = profile.houseProfit,
                )
            }
        }

        // Platform Margin Modeler with 30-Day Projection Area Chart
        if (showMargin) {
            item {
                AnalyticsCardShell(
                    icon = Icons.Rounded.TrendingUp,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Platform Margin Modeler",
                    subtitle = "30-day handle & house surplus projection at scale.",
                ) {
                    CalculatorSliderRow(
                        label = "Daily Active Predictors",
                        valueLabel = String.format("%,d", calculator.dailyUsers.roundToInt()),
                        value = calculator.dailyUsers,
                        range = 100f..50000f,
                        onValueChange = onDailyUsersChange,
                    )

                    CalculatorSliderRow(
                        label = "Avg Virtual Stake / Day",
                        valueLabel = "${calculator.avgStakeTokens.roundToInt()} PT",
                        value = calculator.avgStakeTokens,
                        range = 10f..1000f,
                        onValueChange = onAvgStakeChange,
                    )

                    CalculatorSliderRow(
                        label = "Modeled House Vig",
                        valueLabel = OddsMath.formatPercent(calculator.vigPercent.toDouble()),
                        value = calculator.vigPercent,
                        range = 1f..15f,
                        onValueChange = { onCalcVigChange((it * 2f).roundToInt() / 2f) },
                    )

                    ProjectionAreaChart(points = projectionSeries)

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KpiCard(
                            label = "Daily Surplus",
                            value = OddsMath.formatTokens(calculator.dailyHouseSurplus),
                            accentColor = MaterialTheme.colorScheme.primary,
                            subtitle = "Hold ${OddsMath.formatPercent(calculator.effectiveHoldPercent)}",
                            modifier = Modifier.weight(1f),
                        )
                        KpiCard(
                            label = "Monthly Proj.",
                            value = OddsMath.formatTokens(calculator.monthlyHouseSurplus),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            subtitle = "RTP ${OddsMath.formatPercent(calculator.rtpPercent)}",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Annualized Virtual Surplus",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = OddsMath.formatTokens(calculator.annualHouseSurplus),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Live Market Overround Audit Table
        if (showEv || showCurves) {
            item {
                MarketOverroundAuditCard(
                    rows = marketAuditRows,
                    vigPercent = vigDouble,
                )
            }
        }

        // Educational Compliance Note
        item {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "How operators profit mathematically: balanced books earn the overround (vig) regardless of which team wins. OddsLab simulates these mechanics with virtual Practice Tokens (PT) only — no real money is involved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalculatorSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}
