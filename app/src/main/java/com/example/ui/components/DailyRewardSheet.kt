package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DailyRewardSchedule
import com.example.data.OddsMath
import com.example.data.UserProfile

@Composable
fun LowBalanceRescueBanner(
    virtualBalance: Double,
    canClaimDaily: Boolean,
    nextDailyAmount: Int,
    isBusy: Boolean,
    onClaimDailyOrOpen: () -> Unit,
    onClaimRescueRefill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canRescue = virtualBalance < DailyRewardSchedule.RESCUE_MAX_BALANCE
    if (virtualBalance >= DailyRewardSchedule.LOW_BALANCE_THRESHOLD) return

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
            )
            .testTag("low_balance_banner"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Low virtual balance alert",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (canClaimDaily) "Running low? Daily Bonus Ready!" else "Low Virtual Balance",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = when {
                        canClaimDaily -> "Claim +$nextDailyAmount free virtual PT to keep predicting."
                        canRescue -> "Top up +${OddsMath.formatTokens(DailyRewardSchedule.RESCUE_REFILL_AMOUNT)} free PT now."
                        else -> "Next daily bonus resets in ${DailyRewardSchedule.remainingResetLabel()}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
            }
            Button(
                onClick = {
                    if (canClaimDaily) onClaimDailyOrOpen()
                    else if (canRescue) onClaimRescueRefill()
                    else onClaimDailyOrOpen()
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier.testTag("low_balance_action_button"),
            ) {
                Text(
                    text = when {
                        canClaimDaily -> "+$nextDailyAmount"
                        canRescue -> "Refill"
                        else -> "View"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyRewardModalSheet(
    profile: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onClaimDailyBonus: () -> Unit,
    onClaimRescueRefill: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = remember { System.currentTimeMillis() }
    val canClaim = DailyRewardSchedule.canClaimToday(profile.lastBonusEpochDay, now)
    val nextTierDay = DailyRewardSchedule.nextClaimTierDay(profile.lastBonusEpochDay, profile.bonusStreak, now)
    val nextReward = DailyRewardSchedule.rewardForTierDay(nextTierDay)
    val completedDays = DailyRewardSchedule.completedTierDays(profile.lastBonusEpochDay, profile.bonusStreak, now)
    val resetLabel = DailyRewardSchedule.remainingResetLabel(now)
    val canRescueRefill = profile.virtualBalance < DailyRewardSchedule.RESCUE_MAX_BALANCE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Daily virtual token bonus",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Daily Virtual Rewards",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Current Balance: ${OddsMath.formatTokens(profile.virtualBalance)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                VirtualTokensPill("FREE PT")
            }

            // 7-Day Streak Grid (4 + 3 layout for clean readability)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (day in 1..4) {
                        RewardDayTile(
                            dayNumber = day,
                            rewardAmount = DailyRewardSchedule.rewardForTierDay(day),
                            isCompleted = day <= completedDays,
                            isActiveToday = canClaim && day == nextTierDay,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (day in 5..7) {
                        RewardDayTile(
                            dayNumber = day,
                            rewardAmount = DailyRewardSchedule.rewardForTierDay(day),
                            isCompleted = day <= completedDays,
                            isActiveToday = canClaim && day == nextTierDay,
                            isGrandTier = day == 7,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Reset / streak status strip
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Daily reset countdown",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (canClaim) "Claim resets every UTC day" else "Next bonus in $resetLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "${profile.bonusStreak}d streak",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            // Primary Claim Daily Button
            Button(
                onClick = onClaimDailyBonus,
                enabled = canClaim && !isBusy,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sheet_claim_daily_bonus_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (canClaim) Icons.Rounded.AutoAwesome else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (canClaim) {
                            "Claim Day $nextTierDay · +$nextReward PT"
                        } else {
                            "Claimed Today · Back in $resetLabel"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Low-Balance Instant Refill Rescue Option
            if (canRescueRefill) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = onClaimRescueRefill,
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_low_balance_refill_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Low-Balance Refill · +${OddsMath.formatTokens(DailyRewardSchedule.RESCUE_REFILL_AMOUNT)}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Text(
                text = "Practice Tokens (PT) are free virtual rewards with zero cash value — claim daily to test new prediction strategies.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RewardDayTile(
    dayNumber: Int,
    rewardAmount: Int,
    isCompleted: Boolean,
    isActiveToday: Boolean,
    isGrandTier: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isActiveToday -> MaterialTheme.colorScheme.secondaryContainer
        isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        isGrandTier -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = when {
        isActiveToday -> MaterialTheme.colorScheme.secondary
        isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        isGrandTier -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier.border(
            width = if (isActiveToday || isGrandTier) 1.5.dp else 1.dp,
            color = borderColor,
            shape = RoundedCornerShape(12.dp),
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (isGrandTier) "DAY 7 ★" else "DAY $dayNumber",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isActiveToday -> MaterialTheme.colorScheme.secondary
                    isCompleted -> MaterialTheme.colorScheme.primary
                    isGrandTier -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (isCompleted) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Day $dayNumber claimed",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Text(
                    text = "+$rewardAmount",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isActiveToday) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            Text(
                text = "PT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
