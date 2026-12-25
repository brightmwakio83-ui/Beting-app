package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyRewardSchedule
import com.example.data.MatchCatalog
import com.example.data.MatchMarket
import com.example.data.OddsMath
import com.example.data.SlipSelection
import com.example.data.Sport
import com.example.data.UserProfile
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.DailyRewardModalSheet
import com.example.ui.components.LowBalanceRescueBanner
import com.example.ui.components.OddsChipButton
import com.example.ui.components.VirtualTokensPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketsScreen(
    profile: UserProfile,
    selectedSport: Sport?,
    cartSelections: List<SlipSelection>,
    stakeInput: String,
    isBusy: Boolean,
    onSelectSport: (Sport?) -> Unit,
    onToggleSelection: (SlipSelection) -> Unit,
    onRemoveSelection: (String) -> Unit,
    onClearCart: () -> Unit,
    onStakeChange: (String) -> Unit,
    onQuickStake: (Int) -> Unit,
    onPlaceSlip: (onDone: () -> Unit) -> Unit,
    onClaimDailyBonus: () -> Unit,
    onClaimLowBalanceRefill: () -> Unit,
    onOpenHouseLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSlipSheet by remember { mutableStateOf(false) }
    var showRewardSheet by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    val canClaimBonus = DailyRewardSchedule.canClaimToday(profile.lastBonusEpochDay, now)
    val nextDailyAmount = DailyRewardSchedule.nextClaimRewardAmount(profile.lastBonusEpochDay, profile.bonusStreak, now)
    val vigPercent = profile.houseMarginPercent

    val filteredFixtures = remember(selectedSport) {
        if (selectedSport == null) MatchCatalog.fixtures
        else MatchCatalog.fixtures.filter { it.sport == selectedSport }
    }

    val liveSlipMath = remember(cartSelections, stakeInput, vigPercent) {
        val stake = stakeInput.toDoubleOrNull() ?: 0.0
        OddsMath.calculateSlipMath(cartSelections, stake, vigPercent)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (cartSelections.isNotEmpty()) 112.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                MarketsHeroCard(
                    profile = profile,
                    canClaimBonus = canClaimBonus,
                    nextDailyAmount = nextDailyAmount,
                    isBusy = isBusy,
                    onOpenRewards = { showRewardSheet = true },
                    onOpenHouseLab = onOpenHouseLab,
                )
            }

            if (profile.virtualBalance < DailyRewardSchedule.LOW_BALANCE_THRESHOLD) {
                item {
                    LowBalanceRescueBanner(
                        virtualBalance = profile.virtualBalance,
                        canClaimDaily = canClaimBonus,
                        nextDailyAmount = nextDailyAmount,
                        isBusy = isBusy,
                        onClaimDailyOrOpen = { showRewardSheet = true },
                        onClaimRescueRefill = onClaimLowBalanceRefill,
                    )
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FilterChip(
                            selected = selectedSport == null,
                            onClick = { onSelectSport(null) },
                            label = { Text("All Sports") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("sport_chip_all"),
                        )
                    }
                    items(Sport.entries) { sport ->
                        FilterChip(
                            selected = selectedSport == sport,
                            onClick = { onSelectSport(sport) },
                            leadingIcon = {
                                Icon(
                                    imageVector = sportIcon(sport),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(sport.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("sport_chip_${sport.name.lowercase()}"),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Simulated Match Lines",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Vig ${OddsMath.formatPercent(vigPercent)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            items(filteredFixtures, key = { it.matchId }) { market ->
                MatchMarketCard(
                    market = market,
                    vigPercent = vigPercent,
                    selectedOutcomeId = cartSelections.firstOrNull { it.matchId == market.matchId }?.outcomeId,
                    onPickOutcome = { outcome, offeredOdds ->
                        onToggleSelection(
                            SlipSelection(
                                matchId = market.matchId,
                                matchTitle = market.title,
                                sport = market.sport,
                                outcomeId = outcome.outcomeId,
                                pickLabel = outcome.label,
                                fairProbability = outcome.fairProbability,
                                offeredOdds = offeredOdds,
                            )
                        )
                    },
                )
            }
        }

        // Sticky Floating Prediction Slip Bar
        AnimatedVisibility(
            visible = cartSelections.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 10.dp,
                onClick = { showSlipSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_slip_bar"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cartSelections.size.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Column {
                            Text(
                                text = if (cartSelections.size == 1) "Single Prediction Slip" else "${cartSelections.size}-Leg Parlay Slip",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(
                                text = "Odds ${OddsMath.formatOdds(liveSlipMath.combinedOdds)} · Edge ${OddsMath.formatPercent(liveSlipMath.effectiveEdgePercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open slip builder",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showSlipSheet && cartSelections.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSlipSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PredictionSlipSheetContent(
                selections = cartSelections,
                virtualBalance = profile.virtualBalance,
                vigPercent = vigPercent,
                stakeInput = stakeInput,
                isBusy = isBusy,
                onRemoveSelection = onRemoveSelection,
                onClearCart = {
                    onClearCart()
                    showSlipSheet = false
                },
                onStakeChange = onStakeChange,
                onQuickStake = onQuickStake,
                onPlaceSlip = {
                    onPlaceSlip { showSlipSheet = false }
                },
                onOpenRewards = {
                    showSlipSheet = false
                    showRewardSheet = true
                },
            )
        }
    }

    if (showRewardSheet) {
        DailyRewardModalSheet(
            profile = profile,
            isBusy = isBusy,
            onDismiss = { showRewardSheet = false },
            onClaimDailyBonus = onClaimDailyBonus,
            onClaimRescueRefill = onClaimLowBalanceRefill,
        )
    }
}

@Composable
private fun MarketsHeroCard(
    profile: UserProfile,
    canClaimBonus: Boolean,
    nextDailyAmount: Int,
    isBusy: Boolean,
    onOpenRewards: () -> Unit,
    onOpenHouseLab: () -> Unit,
) {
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
            resId = R.drawable.img_hero_stadium,
            contentDescription = "OddsLab sports stadium analytics banner",
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            Color.Transparent,
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VirtualTokensPill()
                Surface(
                    onClick = onOpenHouseLab,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    modifier = Modifier.testTag("hero_house_lab_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Adjust simulated house vig",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Vig ${OddsMath.formatPercent(profile.houseMarginPercent)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "VIRTUAL BANKROLL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = OddsMath.formatTokens(profile.virtualBalance),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenRewards,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canClaimBonus) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
                        },
                        contentColor = if (canClaimBonus) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ),
                    modifier = Modifier.testTag("claim_daily_bonus_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (canClaimBonus) {
                            "Claim +$nextDailyAmount PT"
                        } else {
                            "Rewards · ${profile.bonusStreak}d"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Text(
                    text = "House P&L: ${OddsMath.formatTokens(profile.houseProfit, showSign = true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun MatchMarketCard(
    market: MatchMarket,
    vigPercent: Double,
    selectedOutcomeId: String?,
    onPickOutcome: (outcome: com.example.data.MarketOutcome, offeredOdds: Double) -> Unit,
) {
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
            ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = sportIcon(market.sport),
                        contentDescription = market.sport.label,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = market.league,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (market.statusTag.contains("LIVE")) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = "${market.statusTag} · ${market.kickoffLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (market.statusTag.contains("LIVE")) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = market.homeTeam,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "vs ${market.awayTeam}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                market.outcomes.forEach { outcome ->
                    val offered = OddsMath.offeredOddsFromFair(outcome.fairProbability, vigPercent)
                    OddsChipButton(
                        shortCode = outcome.shortCode,
                        label = outcome.label,
                        odds = offered,
                        selected = selectedOutcomeId == outcome.outcomeId,
                        onClick = { onPickOutcome(outcome, offered) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("odd_${market.matchId}_${outcome.outcomeId}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PredictionSlipSheetContent(
    selections: List<SlipSelection>,
    virtualBalance: Double,
    vigPercent: Double,
    stakeInput: String,
    isBusy: Boolean,
    onRemoveSelection: (String) -> Unit,
    onClearCart: () -> Unit,
    onStakeChange: (String) -> Unit,
    onQuickStake: (Int) -> Unit,
    onPlaceSlip: () -> Unit,
    onOpenRewards: () -> Unit,
) {
    val stake = stakeInput.toDoubleOrNull() ?: 0.0
    val math = OddsMath.calculateSlipMath(selections, stake, vigPercent)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (selections.size == 1) "Prediction Slip" else "${selections.size}-Leg Parlay Slip",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TextButton(onClick = onClearCart) {
                Text("Clear", color = MaterialTheme.colorScheme.error)
            }
        }

        selections.forEach { sel ->
            val offered = OddsMath.offeredOddsFromFair(sel.fairProbability, vigPercent)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sel.pickLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${sel.matchTitle} · Fair ${OddsMath.formatPercent(sel.fairProbability * 100)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = OddsMath.formatOdds(offered),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { onRemoveSelection(sel.matchId) }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove pick",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = stakeInput,
            onValueChange = onStakeChange,
            label = { Text("Virtual Stake (PT)") },
            supportingText = {
                Text("Available: ${OddsMath.formatTokens(virtualBalance)} (no real money)")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slip_stake_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(50, 100, 250, 500).forEach { preset ->
                Surface(
                    onClick = { onQuickStake(preset) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$preset PT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SlipBreakdownRow("Combined Odds", "${OddsMath.formatOdds(math.combinedOdds)}x", MaterialTheme.colorScheme.onSurface)
        SlipBreakdownRow("True Win Chance", OddsMath.formatPercent(math.combinedFairProb * 100), MaterialTheme.colorScheme.tertiary)
        SlipBreakdownRow("Simulated House Edge", "${OddsMath.formatTokensDecimal(math.expectedHouseProfit)} (${OddsMath.formatPercent(math.effectiveEdgePercent)})", MaterialTheme.colorScheme.secondary)
        SlipBreakdownRow("Potential Virtual Return", OddsMath.formatTokensDecimal(math.potentialPayout), MaterialTheme.colorScheme.primary)

        if (stake > virtualBalance && stake >= 1.0) {
            TextButton(
                onClick = onOpenRewards,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slip_get_free_tokens_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Balance too low — Get Free Daily Tokens",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Button(
            onClick = onPlaceSlip,
            enabled = !isBusy && stake >= 1.0 && stake <= virtualBalance,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("place_slip_confirm_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = "${stringResource(R.string.slip_place_button)} · ${OddsMath.formatTokens(stake)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SlipBreakdownRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
        )
    }
}

fun sportIcon(sport: Sport): ImageVector = when (sport) {
    Sport.SOCCER -> Icons.Rounded.SportsSoccer
    Sport.BASKETBALL -> Icons.Rounded.SportsBasketball
    Sport.TENNIS -> Icons.Rounded.SportsTennis
    Sport.ESPORTS -> Icons.Rounded.SportsEsports
}
