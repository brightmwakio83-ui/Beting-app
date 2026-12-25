package com.example.data

import kotlin.math.pow

data class ProbabilityCurvePoint(
    val fairProb: Double,
    val impliedProb: Double,
    val fairOdds: Double,
    val offeredOdds: Double,
    val impliedGapPct: Double,
    val oddsCompressionPct: Double,
)

data class EvVigPoint(
    val vigPercent: Double,
    val playerEvPercent: Double,
    val houseHoldPercent: Double,
    val rtpPercent: Double,
)

data class ParlayEvPoint(
    val legs: Int,
    val playerEvPercent: Double,
    val houseEdgePercent: Double,
    val rtpPercent: Double,
    val combinedFairOdds: Double,
    val combinedOfferedOdds: Double,
)

data class OutcomeAudit(
    val shortCode: String,
    val label: String,
    val fairProbPct: Double,
    val impliedProbPct: Double,
    val fairOdds: Double,
    val offeredOdds: Double,
)

data class MarketAuditRow(
    val matchId: String,
    val matchTitle: String,
    val league: String,
    val sport: Sport,
    val fairSumPct: Double,
    val impliedSumPct: Double,
    val overroundPct: Double,
    val effectiveHoldPct: Double,
    val outcomes: List<OutcomeAudit>,
)

data class SlipTrajectoryPoint(
    val stepIndex: Int,
    val label: String,
    val cumulativeActualPnL: Double,
    val cumulativeExpectedPnL: Double,
    val isWin: Boolean,
)

data class ProjectionDayPoint(
    val day: Int,
    val cumulativeHandle: Double,
    val cumulativeSurplus: Double,
)

data class HouseMarginBreakdown(
    val vigPercent: Double,
    val overroundSumPct: Double,
    val rtpPercent: Double,
    val holdPercent: Double,
    val fairCoinOdds: Double,
    val offeredCoinOdds: Double,
    val impliedSideEdgePct: Double,
    val breakEvenWinRatePct: Double,
)

object OddsAnalyticsEngine {

    fun computeMarginBreakdown(vigPercent: Double): HouseMarginBreakdown {
        val safeVig = vigPercent.coerceIn(0.0, 20.0)
        val overroundSumPct = 100.0 + safeVig
        val rtpPercent = (100.0 / (1.0 + safeVig / 100.0)).coerceIn(0.0, 100.0)
        val holdPercent = (100.0 - rtpPercent).coerceIn(0.0, 100.0)
        val fairCoinOdds = 2.0
        val offeredCoinOdds = OddsMath.offeredOddsFromFair(0.50, safeVig)
        val impliedFromOffered = (1.0 / offeredCoinOdds) * 100.0
        val impliedSideEdgePct = (impliedFromOffered - 50.0).coerceAtLeast(0.0)
        return HouseMarginBreakdown(
            vigPercent = OddsMath.roundTo2(safeVig),
            overroundSumPct = OddsMath.roundTo2(overroundSumPct),
            rtpPercent = OddsMath.roundTo2(rtpPercent),
            holdPercent = OddsMath.roundTo2(holdPercent),
            fairCoinOdds = fairCoinOdds,
            offeredCoinOdds = offeredCoinOdds,
            impliedSideEdgePct = OddsMath.roundTo2(impliedSideEdgePct),
            breakEvenWinRatePct = OddsMath.roundTo2(impliedFromOffered),
        )
    }

    /**
     * Generates a smooth sequence of points across fair win probabilities (10%..90%)
     * comparing true fair metrics against vig-adjusted implied probability & offered decimal odds.
     */
    fun buildProbabilityCurve(
        vigPercent: Double,
        steps: Int = 17,
    ): List<ProbabilityCurvePoint> {
        val safeVig = vigPercent.coerceIn(0.0, 20.0)
        val count = steps.coerceAtLeast(5)
        val minP = 0.10
        val maxP = 0.90
        return (0 until count).map { i ->
            val p = minP + (maxP - minP) * (i.toDouble() / (count - 1))
            val fairOdds = 1.0 / p
            val offeredOdds = OddsMath.offeredOddsFromFair(p, safeVig)
            val impliedProb = (1.0 / offeredOdds).coerceIn(0.0, 1.0)
            val impliedGapPct = ((impliedProb - p) * 100.0).coerceAtLeast(0.0)
            val compressionPct = (((fairOdds - offeredOdds) / fairOdds) * 100.0).coerceAtLeast(0.0)
            ProbabilityCurvePoint(
                fairProb = OddsMath.roundTo4(p),
                impliedProb = OddsMath.roundTo4(impliedProb),
                fairOdds = OddsMath.roundTo2(fairOdds),
                offeredOdds = offeredOdds,
                impliedGapPct = OddsMath.roundTo2(impliedGapPct),
                oddsCompressionPct = OddsMath.roundTo2(compressionPct),
            )
        }
    }

    /**
     * Single-leg Expected Value % and House Hold % across vig levels (0%..15%).
     * EV(vig) = (1 / (1 + vig)) - 1 (negative for player, symmetric gain for house hold).
     */
    fun buildEvByVigCurve(
        maxVig: Double = 15.0,
        step: Double = 1.0,
    ): List<EvVigPoint> {
        val safeMax = maxVig.coerceIn(5.0, 20.0)
        val safeStep = step.coerceAtLeast(0.5)
        val points = mutableListOf<EvVigPoint>()
        var v = 0.0
        while (v <= safeMax + 0.001) {
            val rtp = 100.0 / (1.0 + v / 100.0)
            val evPct = rtp - 100.0
            val holdPct = 100.0 - rtp
            points.add(
                EvVigPoint(
                    vigPercent = OddsMath.roundTo2(v),
                    playerEvPercent = OddsMath.roundTo2(evPct),
                    houseHoldPercent = OddsMath.roundTo2(holdPct),
                    rtpPercent = OddsMath.roundTo2(rtp),
                )
            )
            v += safeStep
        }
        return points
    }

    /**
     * Multiplicative compounding of house edge across 1..maxLegs independent coin-flip legs.
     */
    fun buildParlayCompoundingCurve(
        vigPercent: Double,
        maxLegs: Int = 8,
    ): List<ParlayEvPoint> {
        val safeVig = vigPercent.coerceIn(0.0, 20.0)
        val singleRtp = 1.0 / (1.0 + safeVig / 100.0)
        val singleOffered = OddsMath.offeredOddsFromFair(0.50, safeVig)
        return (1..maxLegs.coerceIn(2, 8)).map { legs ->
            val rtpFraction = singleRtp.pow(legs.toDouble())
            val rtpPct = (rtpFraction * 100.0).coerceIn(0.0, 100.0)
            val evPct = rtpPct - 100.0
            val houseEdgePct = 100.0 - rtpPct
            val fairOdds = 2.0.pow(legs.toDouble())
            val offeredOdds = singleOffered.pow(legs.toDouble())
            ParlayEvPoint(
                legs = legs,
                playerEvPercent = OddsMath.roundTo2(evPct),
                houseEdgePercent = OddsMath.roundTo2(houseEdgePct),
                rtpPercent = OddsMath.roundTo2(rtpPct),
                combinedFairOdds = OddsMath.roundTo2(fairOdds),
                combinedOfferedOdds = OddsMath.roundTo2(offeredOdds),
            )
        }
    }

    /**
     * Builds live market overround audit rows for all fixtures at the given vig setting.
     */
    fun buildMarketAudit(
        fixtures: List<MatchMarket>,
        vigPercent: Double,
    ): List<MarketAuditRow> {
        val safeVig = vigPercent.coerceIn(0.0, 20.0)
        return fixtures.map { market ->
            val outcomes = market.outcomes.map { o ->
                val fairOdds = 1.0 / o.fairProbability.coerceIn(0.02, 0.96)
                val offeredOdds = OddsMath.offeredOddsFromFair(o.fairProbability, safeVig)
                val impliedProb = 1.0 / offeredOdds
                OutcomeAudit(
                    shortCode = o.shortCode,
                    label = o.label,
                    fairProbPct = OddsMath.roundTo2(o.fairProbability * 100.0),
                    impliedProbPct = OddsMath.roundTo2(impliedProb * 100.0),
                    fairOdds = OddsMath.roundTo2(fairOdds),
                    offeredOdds = offeredOdds,
                )
            }
            val fairSumPct = outcomes.sumOf { it.fairProbPct }
            val impliedSumPct = outcomes.sumOf { it.impliedProbPct }
            val overroundPct = (impliedSumPct - 100.0).coerceAtLeast(0.0)
            val effectiveHoldPct = if (impliedSumPct > 0.0) {
                ((impliedSumPct - 100.0) / impliedSumPct) * 100.0
            } else {
                0.0
            }
            MarketAuditRow(
                matchId = market.matchId,
                matchTitle = market.title,
                league = market.league,
                sport = market.sport,
                fairSumPct = OddsMath.roundTo2(fairSumPct),
                impliedSumPct = OddsMath.roundTo2(impliedSumPct),
                overroundPct = OddsMath.roundTo2(overroundPct),
                effectiveHoldPct = OddsMath.roundTo2(effectiveHoldPct.coerceAtLeast(0.0)),
                outcomes = outcomes,
            )
        }
    }

    /**
     * Chronological cumulative actual player P&L vs theoretical expected P&L from settled slips.
     * Note: Player EV per slip = -expectedVigProfit (the mathematical edge paid to the house).
     */
    fun buildSlipTrajectory(slips: List<PredictionSlip>): List<SlipTrajectoryPoint> {
        val settled = slips
            .filter { it.parsedStatus == SlipStatus.WON || it.parsedStatus == SlipStatus.LOST }
            .sortedBy { it.settledAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

        if (settled.isEmpty()) return emptyList()

        var cumActual = 0.0
        var cumExpected = 0.0
        val points = mutableListOf(
            SlipTrajectoryPoint(
                stepIndex = 0,
                label = "Start",
                cumulativeActualPnL = 0.0,
                cumulativeExpectedPnL = 0.0,
                isWin = true,
            )
        )

        settled.forEachIndexed { idx, slip ->
            val won = slip.parsedStatus == SlipStatus.WON
            val actualDelta = if (won) slip.actualPayout - slip.stake else -slip.stake
            val expectedDelta = -slip.expectedVigProfit
            cumActual = OddsMath.roundTo2(cumActual + actualDelta)
            cumExpected = OddsMath.roundTo2(cumExpected + expectedDelta)
            points.add(
                SlipTrajectoryPoint(
                    stepIndex = idx + 1,
                    label = "#${idx + 1}",
                    cumulativeActualPnL = cumActual,
                    cumulativeExpectedPnL = cumExpected,
                    isWin = won,
                )
            )
        }
        return points
    }

    /**
     * 30-day cumulative handle and projected house surplus series for the Platform Margin Modeler.
     */
    fun buildProjectionSeries(
        dailyHandle: Double,
        effectiveHoldPercent: Double,
        days: Int = 30,
    ): List<ProjectionDayPoint> {
        val safeHandle = dailyHandle.coerceAtLeast(0.0)
        val dailySurplus = safeHandle * (effectiveHoldPercent.coerceIn(0.0, 100.0) / 100.0)
        val safeDays = days.coerceAtLeast(7)
        val checkpoints = listOf(1, 5, 10, 15, 20, 25, safeDays).distinct().sorted()
        return checkpoints.map { d ->
            ProjectionDayPoint(
                day = d,
                cumulativeHandle = OddsMath.roundTo2(safeHandle * d),
                cumulativeSurplus = OddsMath.roundTo2(dailySurplus * d),
            )
        }
    }
}
