package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.OddsMath
import com.example.data.PredictionSlip
import com.example.data.SlipStatus
import com.example.data.UserProfile
import com.example.ui.components.KpiCard

@Composable
fun SlipsScreen(
    profile: UserProfile,
    slips: List<PredictionSlip>,
    activeFilter: SlipStatus?,
    isBusy: Boolean,
    onSelectFilter: (SlipStatus?) -> Unit,
    onResolveSlip: (PredictionSlip) -> Unit,
    onDeleteSlip: (String) -> Unit,
    onGoToMarkets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCount = remember(slips) { slips.count { it.parsedStatus == SlipStatus.ACTIVE } }
    val filteredSlips = remember(slips, activeFilter) {
        if (activeFilter == null) slips else slips.filter { it.parsedStatus == activeFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "My Virtual Slips",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Simulate unbiased match outcomes against your vig-adjusted odds.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KpiCard(
                    label = "Win Rate",
                    value = OddsMath.formatPercent(profile.winRatePercent),
                    subtitle = "${profile.wonCount}W · ${profile.lostCount}L",
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    label = "Player P&L",
                    value = OddsMath.formatTokens(profile.playerNetProfit, showSign = true),
                    subtitle = "House: ${OddsMath.formatTokens(profile.houseProfit, showSign = true)}",
                    accentColor = if (profile.playerNetProfit >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    label = "Active",
                    value = activeCount.toString(),
                    subtitle = "Open slips",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(0.78f),
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { onSelectFilter(null) },
                        label = { Text("All (${slips.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
                items(SlipStatus.entries) { status ->
                    val count = slips.count { it.parsedStatus == status }
                    FilterChip(
                        selected = activeFilter == status,
                        onClick = { onSelectFilter(status) },
                        label = { Text("${status.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        }

        if (filteredSlips.isEmpty()) {
            item {
                EmptySlipsState(
                    hasAnySlips = slips.isNotEmpty(),
                    onGoToMarkets = onGoToMarkets,
                )
            }
        } else {
            items(filteredSlips, key = { it.id }) { slip ->
                PredictionSlipCard(
                    slip = slip,
                    isBusy = isBusy,
                    onResolve = { onResolveSlip(slip) },
                    onDelete = { onDeleteSlip(slip.id) },
                )
            }
        }
    }
}

@Composable
private fun PredictionSlipCard(
    slip: PredictionSlip,
    isBusy: Boolean,
    onResolve: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = slip.parsedStatus
    val (statusBg, statusFg, statusIcon) = when (status) {
        SlipStatus.ACTIVE -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.HourglassTop,
        )
        SlipStatus.WON -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CheckCircle,
        )
        SlipStatus.LOST -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.Close,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium,
            )
            .testTag("slip_card_${slip.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = status.label,
                            tint = statusFg,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = status.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${OddsMath.formatOdds(slip.combinedOdds)}x · Vig ${OddsMath.formatPercent(slip.vigPercent)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (status != SlipStatus.ACTIVE) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove settled slip",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = slip.matchSummary,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Individual legs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                slip.legs.forEach { leg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leg.pickLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${leg.matchTitle} · Fair ${OddsMath.formatPercent(leg.fairProbability * 100)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = OddsMath.formatOdds(leg.offeredOdds),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "VIRTUAL STAKE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = OddsMath.formatTokens(slip.stake),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "HOUSE VIG EV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = OddsMath.formatTokensDecimal(slip.expectedVigProfit),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (status == SlipStatus.ACTIVE) "POTENTIAL" else "PAYOUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val valAmount = if (status == SlipStatus.ACTIVE) slip.potentialPayout else slip.actualPayout
                    Text(
                        text = OddsMath.formatTokensDecimal(valAmount),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when (status) {
                            SlipStatus.WON -> MaterialTheme.colorScheme.primary
                            SlipStatus.LOST -> MaterialTheme.colorScheme.error
                            SlipStatus.ACTIVE -> MaterialTheme.colorScheme.tertiary
                        },
                    )
                }
            }

            if (!slip.outcomeNote.isNullOrBlank()) {
                Text(
                    text = slip.outcomeNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (status == SlipStatus.ACTIVE) {
                Button(
                    onClick = onResolve,
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resolve_slip_${slip.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.slip_resolve_button)} (${OddsMath.formatPercent(slip.combinedFairProb * 100)} win odds)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySlipsState(
    hasAnySlips: Boolean,
    onGoToMarkets: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large,
            ),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = "No slips yet",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = if (hasAnySlips) "No slips match this filter" else "No virtual slips yet",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasAnySlips) {
                    "Switch the filter chip above to view your other prediction slips."
                } else {
                    "Pick any simulated match line in Markets to build a single or parlay slip with your virtual tokens."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!hasAnySlips) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onGoToMarkets,
                    modifier = Modifier.testTag("empty_go_markets_button"),
                ) {
                    Text("Browse Markets")
                }
            }
        }
    }
}
