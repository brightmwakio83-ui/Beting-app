package com.example.data

object MatchCatalog {
    val fixtures: List<MatchMarket> = listOf(
        MatchMarket(
            matchId = "epl_ars_che",
            sport = Sport.SOCCER,
            league = "Premier League",
            homeTeam = "North London FC",
            awayTeam = "West Bridge",
            kickoffLabel = "Today · 19:45",
            statusTag = "PRE-MATCH",
            outcomes = listOf(
                MarketOutcome("home", "North London", "1", 0.50),
                MarketOutcome("draw", "Draw", "X", 0.27),
                MarketOutcome("away", "West Bridge", "2", 0.23),
            ),
        ),
        MatchMarket(
            matchId = "lal_mad_bar",
            sport = Sport.SOCCER,
            league = "Iberian Liga",
            homeTeam = "Madrid Royal",
            awayTeam = "Catalunya Athletic",
            kickoffLabel = "Today · 21:00",
            statusTag = "FEATURED",
            outcomes = listOf(
                MarketOutcome("home", "Madrid Royal", "1", 0.44),
                MarketOutcome("draw", "Draw", "X", 0.26),
                MarketOutcome("away", "Catalunya", "2", 0.30),
            ),
        ),
        MatchMarket(
            matchId = "nba_bos_lak",
            sport = Sport.BASKETBALL,
            league = "Pro Hoops League",
            homeTeam = "Boston Harbor",
            awayTeam = "LA Pacific",
            kickoffLabel = "Tonight · 20:30",
            statusTag = "HOT LINE",
            outcomes = listOf(
                MarketOutcome("home", "Boston Harbor", "H", 0.61),
                MarketOutcome("away", "LA Pacific", "A", 0.39),
            ),
        ),
        MatchMarket(
            matchId = "nba_den_phx",
            sport = Sport.BASKETBALL,
            league = "Pro Hoops League",
            homeTeam = "Denver Peaks",
            awayTeam = "Desert Suns",
            kickoffLabel = "Tonight · 22:00",
            statusTag = "PRE-MATCH",
            outcomes = listOf(
                MarketOutcome("home", "Denver Peaks", "H", 0.56),
                MarketOutcome("away", "Desert Suns", "A", 0.44),
            ),
        ),
        MatchMarket(
            matchId = "atp_alc_sin",
            sport = Sport.TENNIS,
            league = "Grand Open Finals",
            homeTeam = "C. Navarro",
            awayTeam = "L. Conti",
            kickoffLabel = "Live · Set 1",
            statusTag = "SIMULATED LIVE",
            outcomes = listOf(
                MarketOutcome("home", "C. Navarro", "P1", 0.48),
                MarketOutcome("away", "L. Conti", "P2", 0.52),
            ),
        ),
        MatchMarket(
            matchId = "wta_swa_sab",
            sport = Sport.TENNIS,
            league = "Masters Court",
            homeTeam = "M. Kowalska",
            awayTeam = "E. Novak",
            kickoffLabel = "Tomorrow · 14:00",
            statusTag = "PRE-MATCH",
            outcomes = listOf(
                MarketOutcome("home", "M. Kowalska", "P1", 0.59),
                MarketOutcome("away", "E. Novak", "P2", 0.41),
            ),
        ),
        MatchMarket(
            matchId = "esp_nov_zen",
            sport = Sport.ESPORTS,
            league = "Valor Masters",
            homeTeam = "Nova Five",
            awayTeam = "Zenith Ops",
            kickoffLabel = "Today · 18:15",
            statusTag = "BO3 SERIES",
            outcomes = listOf(
                MarketOutcome("home", "Nova Five", "T1", 0.54),
                MarketOutcome("away", "Zenith Ops", "T2", 0.46),
            ),
        ),
        MatchMarket(
            matchId = "esp_kng_vtx",
            sport = Sport.ESPORTS,
            league = "Global Arena Cup",
            homeTeam = "Iron Knights",
            awayTeam = "Vortex Club",
            kickoffLabel = "Tomorrow · 16:30",
            statusTag = "BO5 FINAL",
            outcomes = listOf(
                MarketOutcome("home", "Iron Knights", "T1", 0.42),
                MarketOutcome("away", "Vortex Club", "T2", 0.58),
            ),
        ),
    )
}
