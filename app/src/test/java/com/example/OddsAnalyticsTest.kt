package com.example

import com.example.data.MatchCatalog
import com.example.data.OddsAnalyticsEngine
import com.example.data.PredictionSlip
import com.example.data.SlipStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OddsAnalyticsTest {

    @Test
    fun `margin breakdown reflects zero vig accurately`() {
        val breakdown = OddsAnalyticsEngine.computeMarginBreakdown(0.0)
        assertEquals(100.0, breakdown.overroundSumPct, 0.01)
        assertEquals(100.0, breakdown.rtpPercent, 0.01)
        assertEquals(0.0, breakdown.holdPercent, 0.01)
        assertEquals(2.0, breakdown.offeredCoinOdds, 0.01)
        assertEquals(50.0, breakdown.breakEvenWinRatePct, 0.01)
    }

    @Test
    fun `margin breakdown reflects five percent vig accurately`() {
        val breakdown = OddsAnalyticsEngine.computeMarginBreakdown(5.0)
        assertEquals(105.0, breakdown.overroundSumPct, 0.01)
        assertEquals(95.24, breakdown.rtpPercent, 0.05)
        assertEquals(4.76, breakdown.holdPercent, 0.05)
        assertEquals(1.90, breakdown.offeredCoinOdds, 0.01)
        assertTrue(breakdown.breakEvenWinRatePct > 52.0)
    }

    @Test
    fun `probability curve is monotonic and compresses offered odds with vig`() {
        val points = OddsAnalyticsEngine.buildProbabilityCurve(vigPercent = 6.0, steps = 17)
        assertEquals(17, points.size)
        for (i in 1 until points.size) {
            assertTrue(points[i].fairProb > points[i - 1].fairProb)
            assertTrue(points[i].impliedProb >= points[i].fairProb)
            assertTrue(points[i].offeredOdds <= points[i].fairOdds)
        }
    }

    @Test
    fun `ev by vig curve is symmetric between house hold and player ev`() {
        val points = OddsAnalyticsEngine.buildEvByVigCurve(maxVig = 15.0, step = 1.0)
        assertEquals(16, points.size)
        assertEquals(0.0, points.first().playerEvPercent, 0.01)
        points.forEach { pt ->
            assertEquals(0.0, pt.playerEvPercent + pt.houseHoldPercent, 0.02)
            assertEquals(100.0, pt.rtpPercent + pt.houseHoldPercent, 0.02)
        }
    }

    @Test
    fun `parlay compounding increases house edge with each leg`() {
        val points = OddsAnalyticsEngine.buildParlayCompoundingCurve(vigPercent = 5.0, maxLegs = 8)
        assertEquals(8, points.size)
        for (i in 1 until points.size) {
            assertTrue(points[i].houseEdgePercent > points[i - 1].houseEdgePercent)
            assertTrue(points[i].playerEvPercent < points[i - 1].playerEvPercent)
            assertTrue(points[i].rtpPercent < points[i - 1].rtpPercent)
        }
    }

    @Test
    fun `market audit matches catalog fixtures and shows overround`() {
        val rows = OddsAnalyticsEngine.buildMarketAudit(MatchCatalog.fixtures, vigPercent = 5.0)
        assertEquals(MatchCatalog.fixtures.size, rows.size)
        rows.forEach { row ->
            assertTrue("Expected book sum > 100% for ${row.matchTitle}", row.impliedSumPct > 100.0)
            assertTrue(row.overroundPct > 0.0)
            assertTrue(row.effectiveHoldPct > 0.0)
        }
    }

    @Test
    fun `slip trajectory tracks cumulative actual vs expected pnl`() {
        val slips = listOf(
            PredictionSlip(
                id = "s1",
                stake = 100.0,
                actualPayout = 190.0,
                expectedVigProfit = 4.76,
                status = SlipStatus.WON.name,
            ),
            PredictionSlip(
                id = "s2",
                stake = 50.0,
                actualPayout = 0.0,
                expectedVigProfit = 2.38,
                status = SlipStatus.LOST.name,
            ),
        )
        val trajectory = OddsAnalyticsEngine.buildSlipTrajectory(slips)
        assertEquals(3, trajectory.size)
        assertEquals(0.0, trajectory[0].cumulativeActualPnL, 0.01)
        assertEquals(40.0, trajectory[2].cumulativeActualPnL, 0.01)
        assertEquals(-7.14, trajectory[2].cumulativeExpectedPnL, 0.02)
    }

    @Test
    fun `projection series accumulates handle and surplus linearly`() {
        val series = OddsAnalyticsEngine.buildProjectionSeries(dailyHandle = 1000.0, effectiveHoldPercent = 5.0, days = 30)
        assertEquals(1000.0, series.first().cumulativeHandle, 0.01)
        assertEquals(50.0, series.first().cumulativeSurplus, 0.01)
        assertEquals(30_000.0, series.last().cumulativeHandle, 0.01)
        assertEquals(1_500.0, series.last().cumulativeSurplus, 0.01)
    }
}
