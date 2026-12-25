package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

enum class Sport(val label: String) {
    SOCCER("Soccer"),
    BASKETBALL("Basketball"),
    TENNIS("Tennis"),
    ESPORTS("Esports");

    companion object {
        fun fromRaw(raw: String): Sport =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SOCCER
    }
}

enum class SlipStatus(val label: String) {
    ACTIVE("Active"),
    WON("Won"),
    LOST("Lost");

    companion object {
        fun fromRaw(raw: String): SlipStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Predictor",
    val virtualBalance: Double = 1000.0,
    val houseMarginPercent: Double = 5.0,
    val totalVolume: Double = 0.0,
    val totalPayouts: Double = 0.0,
    val houseProfit: Double = 0.0,
    val wonCount: Int = 0,
    val lostCount: Int = 0,
    val currentStreak: Int = 0,
    val lastBonusEpochDay: Int = 0,
    val bonusStreak: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val totalResolved: Int get() = wonCount + lostCount
    val playerNetProfit: Double get() = totalPayouts - totalVolume
    val winRatePercent: Double
        get() = if (totalResolved == 0) 0.0 else (wonCount.toDouble() / totalResolved) * 100.0
    val effectiveHoldPercent: Double
        get() = if (totalVolume <= 0.0) 0.0 else (houseProfit / totalVolume) * 100.0
}

@Keep
@IgnoreExtraProperties
data class SlipLeg(
    val matchId: String = "",
    val matchTitle: String = "",
    val sport: String = Sport.SOCCER.name,
    val pickLabel: String = "",
    val offeredOdds: Double = 2.0,
    val fairProbability: Double = 0.5,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "matchId" to matchId,
        "matchTitle" to matchTitle,
        "sport" to sport,
        "pickLabel" to pickLabel,
        "offeredOdds" to offeredOdds,
        "fairProbability" to fairProbability,
    )
}

@Keep
@IgnoreExtraProperties
data class PredictionSlip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val matchSummary: String = "",
    val selectionCount: Int = 1,
    val legs: List<SlipLeg> = emptyList(),
    val stake: Double = 0.0,
    val combinedOdds: Double = 1.01,
    val combinedFairProb: Double = 0.5,
    val vigPercent: Double = 5.0,
    val potentialPayout: Double = 1.0,
    val expectedVigProfit: Double = 0.0,
    val status: String = SlipStatus.ACTIVE.name,
    val actualPayout: Double = 0.0,
    val outcomeNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val settledAt: Timestamp? = null,
) {
    val parsedStatus: SlipStatus get() = SlipStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val handle: String = "Predictor",
    val netProfit: Double = 0.0,
    val winRate: Double = 0.0,
    val totalSlips: Int = 0,
    val currentStreak: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class MarketOutcome(
    val outcomeId: String,
    val label: String,
    val shortCode: String,
    val fairProbability: Double,
)

data class MatchMarket(
    val matchId: String,
    val sport: Sport,
    val league: String,
    val homeTeam: String,
    val awayTeam: String,
    val kickoffLabel: String,
    val statusTag: String,
    val outcomes: List<MarketOutcome>,
) {
    val title: String get() = "$homeTeam vs $awayTeam"
}

data class SlipSelection(
    val matchId: String,
    val matchTitle: String,
    val sport: Sport,
    val outcomeId: String,
    val pickLabel: String,
    val fairProbability: Double,
    val offeredOdds: Double,
)

data class SlipSummaryMath(
    val combinedOdds: Double,
    val combinedFairProb: Double,
    val impliedProbWithVig: Double,
    val potentialPayout: Double,
    val expectedPlayerReturn: Double,
    val expectedHouseProfit: Double,
    val effectiveEdgePercent: Double,
)

object OddsMath {
    /**
     * Converts a true fair probability (0..1) into offered decimal odds with house overround/vig.
     * Example: fairProb = 0.50, vigPercent = 5% -> implied = 0.50 * 1.05 = 0.525 -> odds = 1 / 0.525 = 1.90
     */
    fun offeredOddsFromFair(fairProbability: Double, vigPercent: Double): Double {
        val safeProb = fairProbability.coerceIn(0.02, 0.96)
        val safeVig = (vigPercent / 100.0).coerceIn(0.0, 0.20)
        val impliedWithMargin = safeProb * (1.0 + safeVig)
        val raw = 1.0 / impliedWithMargin
        return max(1.05, roundTo2(raw))
    }

    fun calculateSlipMath(
        selections: List<SlipSelection>,
        stake: Double,
        vigPercent: Double,
    ): SlipSummaryMath {
        val safeStake = stake.coerceAtLeast(0.0)
        val combinedOdds = selections.fold(1.0) { acc, leg ->
            acc * offeredOddsFromFair(leg.fairProbability, vigPercent)
        }.coerceIn(1.01, 5000.0)
        val combinedFair = selections.fold(1.0) { acc, leg ->
            acc * leg.fairProbability.coerceIn(0.02, 0.96)
        }.coerceIn(0.0002, 0.99)
        val roundedOdds = roundTo2(combinedOdds)
        val payout = roundTo2(safeStake * roundedOdds)
        val expectedReturn = roundTo2(payout * combinedFair)
        val expectedHouseProfit = max(0.0, roundTo2(safeStake - expectedReturn))
        val impliedWithVig = (1.0 / roundedOdds).coerceIn(0.0, 1.0)
        val edgePct = if (safeStake > 0.0) roundTo2((expectedHouseProfit / safeStake) * 100.0) else 0.0
        return SlipSummaryMath(
            combinedOdds = roundedOdds,
            combinedFairProb = roundTo4(combinedFair),
            impliedProbWithVig = roundTo4(impliedWithVig),
            potentialPayout = payout,
            expectedPlayerReturn = expectedReturn,
            expectedHouseProfit = expectedHouseProfit,
            effectiveEdgePercent = edgePct,
        )
    }

    fun roundTo2(value: Double): Double = round(value * 100.0) / 100.0
    fun roundTo4(value: Double): Double = round(value * 10000.0) / 10000.0

    fun formatTokens(amount: Double, showSign: Boolean = false): String {
        val absStr = String.format(Locale.US, "%,.0f", kotlin.math.abs(amount))
        return when {
            amount < -0.49 -> "-$absStr PT"
            showSign && amount > 0.49 -> "+$absStr PT"
            else -> "$absStr PT"
        }
    }

    fun formatTokensDecimal(amount: Double, showSign: Boolean = false): String {
        val absStr = String.format(Locale.US, "%,.2f", kotlin.math.abs(amount))
        return when {
            amount < -0.004 -> "-$absStr PT"
            showSign && amount > 0.004 -> "+$absStr PT"
            else -> "$absStr PT"
        }
    }

    fun formatOdds(odds: Double): String = String.format(Locale.US, "%.2f", odds)

    fun formatPercent(pct: Double): String = String.format(Locale.US, "%.1f%%", pct)
}

object DailyRewardSchedule {
    val tierRewards: List<Int> = listOf(250, 300, 350, 400, 500, 600, 750)
    const val LOW_BALANCE_THRESHOLD = 150.0
    const val RESCUE_MAX_BALANCE = 100.0
    const val RESCUE_REFILL_AMOUNT = 150.0
    const val MILLIS_PER_DAY = 86_400_000L

    fun currentEpochDay(nowMillis: Long = System.currentTimeMillis()): Int =
        (nowMillis / MILLIS_PER_DAY).toInt()

    fun canClaimToday(lastBonusEpochDay: Int, nowMillis: Long = System.currentTimeMillis()): Boolean =
        lastBonusEpochDay < currentEpochDay(nowMillis)

    /**
     * Returns the 1..7 day tier the user will receive on their next claim.
     * Consecutive claims advance the streak; skipping a day resets back to Day 1.
     */
    fun nextClaimTierDay(
        lastBonusEpochDay: Int,
        currentStreak: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val today = currentEpochDay(nowMillis)
        val continued = lastBonusEpochDay == today - 1
        val nextStreak = if (continued) currentStreak + 1 else 1
        return ((nextStreak - 1) % tierRewards.size) + 1
    }

    /**
     * Returns the new persisted bonusStreak integer when claiming today.
     */
    fun nextPersistedStreak(
        lastBonusEpochDay: Int,
        currentStreak: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val today = currentEpochDay(nowMillis)
        return if (lastBonusEpochDay == today - 1) {
            (currentStreak + 1).coerceAtMost(3650)
        } else {
            1
        }
    }

    /**
     * Returns how many days (0..7) in the current cycle are completed as of today.
     */
    fun completedTierDays(
        lastBonusEpochDay: Int,
        currentStreak: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val today = currentEpochDay(nowMillis)
        val activeCycle = lastBonusEpochDay == today || lastBonusEpochDay == today - 1
        if (!activeCycle || currentStreak <= 0) return 0
        val mod = currentStreak % tierRewards.size
        return if (mod == 0) {
            if (lastBonusEpochDay == today) tierRewards.size else 0
        } else {
            mod
        }
    }

    fun rewardForTierDay(tierDay1Based: Int): Int =
        tierRewards[(tierDay1Based - 1).coerceIn(0, tierRewards.lastIndex)]

    fun nextClaimRewardAmount(
        lastBonusEpochDay: Int,
        currentStreak: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int = rewardForTierDay(nextClaimTierDay(lastBonusEpochDay, currentStreak, nowMillis))

    fun remainingResetLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val nextUtcMidnight = ((nowMillis / MILLIS_PER_DAY) + 1L) * MILLIS_PER_DAY
        val remainingMs = (nextUtcMidnight - nowMillis).coerceAtLeast(0L)
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes.coerceAtLeast(1)}m"
    }
}
