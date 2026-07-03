package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.db.AppDatabase
import com.example.model.*
import com.example.repository.FootballRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

class FootballViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = FootballRepository(database.favoriteMatchDao())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    private val _matches = MutableStateFlow<List<MatchFixture>>(emptyList())
    val matches: StateFlow<List<MatchFixture>> = _matches.asStateFlow()

    private val _favoriteMatchIds = MutableStateFlow<Set<Int>>(emptySet())
    val favoriteMatchIds: StateFlow<Set<Int>> = _favoriteMatchIds.asStateFlow()

    private val _selectedMatch = MutableStateFlow<MatchFixture?>(null)
    val selectedMatch: StateFlow<MatchFixture?> = _selectedMatch.asStateFlow()

    private val _selectedFilter = MutableStateFlow("All") // "All", "Live", "Favorites"
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _selectedLeagueId = MutableStateFlow<Int?>(null) // null = All
    val selectedLeagueId: StateFlow<Int?> = _selectedLeagueId.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _standings = MutableStateFlow<Map<Int, List<StandingItem>>>(emptyMap())
    val standings: StateFlow<Map<Int, List<StandingItem>>> = _standings.asStateFlow()

    private val _isFetchingStandings = MutableStateFlow(false)
    val isFetchingStandings: StateFlow<Boolean> = _isFetchingStandings.asStateFlow()


    private var pollingJob: Job? = null
    private var simulationJob: Job? = null

    init {
        // Observe favorites from database
        viewModelScope.launch {
            repository.favoriteMatchIds.collect { ids ->
                _favoriteMatchIds.value = ids.toSet()
            }
        }
        
        // Start load
        refreshScores()
    }

    fun selectFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun selectLeague(leagueId: Int?) {
        _selectedLeagueId.value = leagueId
    }

    fun selectMatch(match: MatchFixture?) {
        _selectedMatch.value = match
    }

    fun toggleFavorite(matchId: Int) {
        viewModelScope.launch {
            repository.toggleFavorite(matchId)
        }
    }

    fun refreshScores() {
        pollingJob?.cancel()
        simulationJob?.cancel()
        _isLoading.value = true
        _errorMessage.value = null

        viewModelScope.launch {
            try {
                // Try to get API Key safely
                val apiKey = try {
                    BuildConfig.FOOTBALL_API_KEY
                } catch (e: Exception) {
                    ""
                }

                if (apiKey.isBlank() || apiKey == "YOUR_FOOTBALL_API_KEY" || apiKey == "MY_FOOTBALL_API_KEY" || apiKey.length < 5) {
                    startSimulation()
                } else {
                    val liveMatches = repository.getLiveScores(apiKey)
                    _matches.value = liveMatches
                    _isDemoMode.value = false
                    _isLoading.value = false
                    
                    // Start regular polling for real API (every 30 seconds)
                    startRealPolling(apiKey)
                }
            } catch (e: Exception) {
                _errorMessage.value = "API Connection Failed: ${e.message}. Falling back to Simulation Mode."
                startSimulation()
            }
        }
    }

    private fun startRealPolling(apiKey: String) {
        pollingJob = viewModelScope.launch {
            while (true) {
                delay(30000) // Poll every 30 seconds
                try {
                    val liveMatches = repository.getLiveScores(apiKey)
                    _matches.value = liveMatches
                } catch (e: Exception) {
                    // Fail silently during polling, keep old data
                }
            }
        }
    }

    private fun startSimulation() {
        _isDemoMode.value = true
        _isLoading.value = false
        
        // Generate initial set of simulated matches
        val initialSimulated = generateInitialSimulatedMatches()
        _matches.value = initialSimulated

        // Start background simulation engine (ticks every 5 seconds)
        simulationJob = viewModelScope.launch {
            while (true) {
                delay(5000) // 5 seconds = 1 minute of match time
                tickSimulation()
            }
        }
    }

    private fun tickSimulation() {
        val currentMatches = _matches.value.map { match ->
            val status = match.fixture.status
            val currentElapsed = status.elapsed ?: 0
            
            if (status.short == "FT") {
                // Already finished, do nothing
                match
            } else if (currentElapsed >= 90) {
                // End match
                match.copy(
                    fixture = match.fixture.copy(
                        status = FixtureStatus(long = "Match Finished", short = "FT", elapsed = 90)
                    )
                )
            } else if (currentElapsed == 45 && status.short == "1H") {
                // Half Time break
                match.copy(
                    fixture = match.fixture.copy(
                        status = FixtureStatus(long = "Halftime", short = "HT", elapsed = 45)
                    )
                )
            } else {
                // Normal match play
                val nextElapsed = currentElapsed + 1
                val nextShort = if (nextElapsed > 45) "2H" else "1H"
                val nextLong = if (nextElapsed > 45) "Second Half" else "First Half"
                
                // Let's decide if a random event happens (15% chance per tick)
                var updatedGoals = match.goals
                val updatedEvents = match.events?.toMutableList() ?: mutableListOf()
                val updatedStats = match.statistics?.map { teamStat ->
                    // Update stats slightly over time (shots, fouls, etc.)
                    val teamId = teamStat.team.id
                    val nextStats = teamStat.statistics.map { item ->
                        when (item.type) {
                            "Ball Possession" -> item // keeps constant or changes in pairs
                            "Total Shots" -> if (Random.nextFloat() < 0.25) item.copy(value = ((item.value as? Int) ?: 0) + 1) else item
                            "Shots on Goal" -> if (Random.nextFloat() < 0.15) item.copy(value = ((item.value as? Int) ?: 0) + 1) else item
                            "Fouls" -> if (Random.nextFloat() < 0.2) item.copy(value = ((item.value as? Int) ?: 0) + 1) else item
                            "Corner Kicks" -> if (Random.nextFloat() < 0.15) item.copy(value = ((item.value as? Int) ?: 0) + 1) else item
                            else -> item
                        }
                    }
                    teamStat.copy(statistics = nextStats)
                } ?: emptyList()

                // Possession update to keep home/away total = 100%
                val finalizedStats = if (updatedStats.size == 2) {
                    val homePoss = Random.nextInt(40, 61)
                    val awayPoss = 100 - homePoss
                    updatedStats.mapIndexed { idx, stat ->
                        val nextItems = stat.statistics.map { item ->
                            if (item.type == "Ball Possession") {
                                item.copy(value = "${if (idx == 0) homePoss else awayPoss}%")
                            } else item
                        }
                        stat.copy(statistics = nextItems)
                    }
                } else updatedStats

                if (Random.nextFloat() < 0.15) {
                    // Trigger Event!
                    val isHome = Random.nextBoolean()
                    val eventTeam = if (isHome) match.teams.home else match.teams.away
                    val eventTeamDetails = TeamEventDetails(eventTeam.id, eventTeam.name, eventTeam.logo)
                    
                    val eventTypeRoll = Random.nextFloat()
                    if (eventTypeRoll < 0.4) {
                        // GOAL! ⚽
                        val currentHomeGoals = updatedGoals.home ?: 0
                        val currentAwayGoals = updatedGoals.away ?: 0
                        updatedGoals = if (isHome) {
                            GoalScore(currentHomeGoals + 1, currentAwayGoals)
                        } else {
                            GoalScore(currentHomeGoals, currentAwayGoals + 1)
                        }
                        
                        // Select a scorer from line-up
                        val scorerName = getScorerName(match, isHome)
                        updatedEvents.add(0, MatchEvent(
                            time = EventTime(nextElapsed),
                            team = eventTeamDetails,
                            player = PlayerDetails(id = Random.nextInt(1000, 9999), name = scorerName),
                            assist = null,
                            type = "Goal",
                            detail = "Normal Goal",
                            comments = null
                        ))
                    } else if (eventTypeRoll < 0.8) {
                        // Card! 🟨
                        val cardScorer = getScorerName(match, isHome)
                        updatedEvents.add(0, MatchEvent(
                            time = EventTime(nextElapsed),
                            team = eventTeamDetails,
                            player = PlayerDetails(id = Random.nextInt(1000, 9999), name = cardScorer),
                            assist = null,
                            type = "Card",
                            detail = "Yellow Card",
                            comments = "Foul"
                        ))
                    } else {
                        // Substitution! 🔄
                        val lineUpXI = if (isHome) match.lineups?.firstOrNull()?.startXI else match.lineups?.lastOrNull()?.startXI
                        val subs = if (isHome) match.lineups?.firstOrNull()?.substitutes else match.lineups?.lastOrNull()?.substitutes
                        
                        val playerInName = subs?.randomOrNull()?.player?.name ?: "Subbed In"
                        val playerOutName = lineUpXI?.randomOrNull()?.player?.name ?: "Subbed Out"

                        updatedEvents.add(0, MatchEvent(
                            time = EventTime(nextElapsed),
                            team = eventTeamDetails,
                            player = PlayerDetails(id = Random.nextInt(1000, 9999), name = playerOutName),
                            assist = PlayerDetails(id = Random.nextInt(1000, 9999), name = playerInName),
                            type = "subst",
                            detail = "Substitution",
                            comments = null
                        ))
                    }
                }

                match.copy(
                    fixture = match.fixture.copy(
                        status = FixtureStatus(long = nextLong, short = nextShort, elapsed = nextElapsed)
                    ),
                    goals = updatedGoals,
                    events = updatedEvents,
                    statistics = finalizedStats
                )
            }
        }
        
        _matches.value = currentMatches
        
        // If the bottom sheet matches the ticking match, update the bottom sheet details!
        val currentSelected = _selectedMatch.value
        if (currentSelected != null) {
            val updatedSelected = currentMatches.find { it.fixture.id == currentSelected.fixture.id }
            if (updatedSelected != null) {
                _selectedMatch.value = updatedSelected
            }
        }
    }

    private fun getScorerName(match: MatchFixture, isHome: Boolean): String {
        val lineUp = if (isHome) match.lineups?.firstOrNull() else match.lineups?.lastOrNull()
        val players = lineUp?.startXI?.map { it.player.name } ?: emptyList()
        return if (players.isNotEmpty()) players.random() else if (isHome) "Home Player" else "Away Player"
    }

    fun triggerSimulationGoal(matchId: Int, isHome: Boolean) {
        val currentMatches = _matches.value.map { match ->
            if (match.fixture.id == matchId) {
                val currentHomeGoals = match.goals.home ?: 0
                val currentAwayGoals = match.goals.away ?: 0
                val updatedGoals = if (isHome) {
                    GoalScore(currentHomeGoals + 1, currentAwayGoals)
                } else {
                    GoalScore(currentHomeGoals, currentAwayGoals + 1)
                }

                val eventTeam = if (isHome) match.teams.home else match.teams.away
                val eventTeamDetails = TeamEventDetails(eventTeam.id, eventTeam.name, eventTeam.logo)
                val scorerName = getScorerName(match, isHome)

                val updatedEvents = match.events?.toMutableList() ?: mutableListOf()
                updatedEvents.add(0, MatchEvent(
                    time = EventTime(match.fixture.status.elapsed ?: 45),
                    team = eventTeamDetails,
                    player = PlayerDetails(id = Random.nextInt(1000, 9999), name = scorerName),
                    assist = null,
                    type = "Goal",
                    detail = "Normal Goal",
                    comments = "Manual trigger"
                ))

                match.copy(goals = updatedGoals, events = updatedEvents)
            } else match
        }
        
        _matches.value = currentMatches
        
        // Update selected match details if opened
        val currentSelected = _selectedMatch.value
        if (currentSelected != null && currentSelected.fixture.id == matchId) {
            _selectedMatch.value = currentMatches.find { it.fixture.id == matchId }
        }
    }

    private fun generateInitialSimulatedMatches(): List<MatchFixture> {
        return listOf(
            createSimulatedMatch(
                id = 101,
                leagueId = 39,
                leagueName = "Premier League",
                leagueLogo = "https://media.api-sports.io/football/leagues/39.png",
                homeTeam = "Arsenal",
                homeLogo = "https://media.api-sports.io/football/teams/42.png",
                awayTeam = "Chelsea",
                awayLogo = "https://media.api-sports.io/football/teams/49.png",
                homeGoals = 2,
                awayGoals = 1,
                elapsed = 73,
                statusShort = "2H",
                statusLong = "Second Half",
                venueName = "Emirates Stadium",
                venueCity = "London",
                homeLineup = listOf("B. Saka", "M. Ødegaard", "D. Rice", "K. Havertz", "G. Martinelli", "W. Saliba", "G. Magalhães", "B. White", "R. Calafiori", "J. Timber", "D. Raya"),
                awayLineup = listOf("C. Palmer", "N. Jackson", "E. Fernández", "M. Caicedo", "L. Colwill", "M. Cucurella", "R. James", "W. Fofana", "N. Madueke", "J. Sancho", "R. Sánchez")
            ),
            createSimulatedMatch(
                id = 102,
                leagueId = 140,
                leagueName = "La Liga",
                leagueLogo = "https://media.api-sports.io/football/leagues/140.png",
                homeTeam = "Real Madrid",
                homeLogo = "https://media.api-sports.io/football/teams/541.png",
                awayTeam = "Barcelona",
                awayLogo = "https://media.api-sports.io/football/teams/529.png",
                homeGoals = 1,
                awayGoals = 2,
                elapsed = 34,
                statusShort = "1H",
                statusLong = "First Half",
                venueName = "Santiago Bernabéu",
                venueCity = "Madrid",
                homeLineup = listOf("K. Mbappé", "Vinícius Jr.", "J. Bellingham", "F. Valverde", "A. Tchouaméni", "E. Camavinga", "E. Militão", "A. Rüdiger", "D. Carvajal", "F. Mendy", "T. Courtois"),
                awayLineup = listOf("R. Lewandowski", "Lamine Yamal", "Raphinha", "Pedri", "Gavi", "M. Casadó", "P. Cubarsí", "I. Martínez", "J. Koundé", "A. Balde", "I. Peña")
            ),
            createSimulatedMatch(
                id = 103,
                leagueId = 2,
                leagueName = "UEFA Champions League",
                leagueLogo = "https://media.api-sports.io/football/leagues/2.png",
                homeTeam = "Man City",
                homeLogo = "https://media.api-sports.io/football/teams/50.png",
                awayTeam = "Bayern Munich",
                awayLogo = "https://media.api-sports.io/football/teams/157.png",
                homeGoals = 0,
                awayGoals = 0,
                elapsed = 12,
                statusShort = "1H",
                statusLong = "First Half",
                venueName = "Etihad Stadium",
                venueCity = "Manchester",
                homeLineup = listOf("E. Haaland", "K. De Bruyne", "P. Foden", "B. Silva", "I. Gündoğan", "Rodri", "J. Gvardiol", "R. Dias", "M. Akanji", "K. Walker", "Ederson"),
                awayLineup = listOf("H. Kane", "J. Musiala", "L. Sané", "S. Gnabry", "J. Kimmich", "J. Palhinha", "A. Davies", "D. Upamecano", "Kim Min-jae", "K. Laimer", "M. Neuer")
            ),
            createSimulatedMatch(
                id = 104,
                leagueId = 135,
                leagueName = "Serie A",
                leagueLogo = "https://media.api-sports.io/football/leagues/135.png",
                homeTeam = "Inter Milan",
                homeLogo = "https://media.api-sports.io/football/teams/505.png",
                awayTeam = "Juventus",
                awayLogo = "https://media.api-sports.io/football/teams/496.png",
                homeGoals = 1,
                awayGoals = 1,
                elapsed = 45,
                statusShort = "HT",
                statusLong = "Halftime",
                venueName = "San Siro",
                venueCity = "Milan",
                homeLineup = listOf("Lautaro Martínez", "M. Thuram", "N. Barella", "H. Mkhitaryan", "H. Çalhanoğlu", "F. Dimarco", "D. Dumfries", "A. Bastoni", "S. de Vrij", "B. Pavard", "Y. Sommer"),
                awayLineup = listOf("D. Vlahović", "K. Yildiz", "T. Koopmeiners", "Manuel Locatelli", "W. McKennie", "K. Thuram", "A. Cambiaso", "F. Gatti", "Pierre Kalulu", "N. Savona", "M. Di Gregorio")
            ),
            createSimulatedMatch(
                id = 105,
                leagueId = 61,
                leagueName = "Ligue 1",
                leagueLogo = "https://media.api-sports.io/football/leagues/61.png",
                homeTeam = "Paris Saint Germain",
                homeLogo = "https://media.api-sports.io/football/teams/85.png",
                awayTeam = "Marseille",
                awayLogo = "https://media.api-sports.io/football/teams/81.png",
                homeGoals = 3,
                awayGoals = 0,
                elapsed = 88,
                statusShort = "2H",
                statusLong = "Second Half",
                venueName = "Parc des Princes",
                venueCity = "Paris",
                homeLineup = listOf("O. Dembélé", "B. Barcola", "Marco Asensio", "W. Zaïre-Emery", "Vitinha", "João Neves", "Nuno Mendes", "Marquinhos", "W. Pacho", "A. Hakimi", "G. Donnarumma"),
                awayLineup = listOf("M. Greenwood", "E. Wahi", "A. Harit", "P. Højbjerg", "A. Rabiot", "L. Henrique", "Quentin Merlin", "L. Balerdi", "D. Cornelius", "Michael Murillo", "G. Rulli")
            )
        )
    }

    private fun createSimulatedMatch(
        id: Int,
        leagueId: Int,
        leagueName: String,
        leagueLogo: String,
        homeTeam: String,
        homeLogo: String,
        awayTeam: String,
        awayLogo: String,
        homeGoals: Int,
        awayGoals: Int,
        elapsed: Int,
        statusShort: String,
        statusLong: String,
        venueName: String,
        venueCity: String,
        homeLineup: List<String>,
        awayLineup: List<String>
    ): MatchFixture {
        val homeDetails = TeamDetails(id = id * 10, name = homeTeam, logo = homeLogo, winner = homeGoals > awayGoals)
        val awayDetails = TeamDetails(id = id * 10 + 1, name = awayTeam, logo = awayLogo, winner = awayGoals > homeGoals)
        
        val statistics = listOf(
            TeamStatistics(
                team = TeamEventDetails(homeDetails.id, homeDetails.name, homeDetails.logo),
                statistics = listOf(
                    StatisticItem("Ball Possession", "52%"),
                    StatisticItem("Total Shots", 10 + homeGoals * 2),
                    StatisticItem("Shots on Goal", 4 + homeGoals),
                    StatisticItem("Fouls", 11),
                    StatisticItem("Corner Kicks", 5)
                )
            ),
            TeamStatistics(
                team = TeamEventDetails(awayDetails.id, awayDetails.name, awayDetails.logo),
                statistics = listOf(
                    StatisticItem("Ball Possession", "48%"),
                    StatisticItem("Total Shots", 8 + awayGoals * 2),
                    StatisticItem("Shots on Goal", 3 + awayGoals),
                    StatisticItem("Fouls", 13),
                    StatisticItem("Corner Kicks", 4)
                )
            )
        )

        val homeStartXI = homeLineup.mapIndexed { index, name ->
            LineupPlayerWrapper(LineupPlayer(id = 1000 + index, name = name, number = index + 1, pos = getPos(index), grid = getGrid(index)))
        }
        val awayStartXI = awayLineup.mapIndexed { index, name ->
            LineupPlayerWrapper(LineupPlayer(id = 2000 + index, name = name, number = index + 1, pos = getPos(index), grid = getGrid(index)))
        }

        val lineups = listOf(
            TeamLineup(
                team = TeamEventDetails(homeDetails.id, homeDetails.name, homeDetails.logo),
                coach = CoachDetails(id = 500, name = "Coach " + homeTeam.substringBefore(" "), photo = null),
                formation = "4-3-3",
                startXI = homeStartXI,
                substitutes = listOf(
                    LineupPlayerWrapper(LineupPlayer(id = 1020, name = "S. Sub1", number = 20, pos = "M", grid = null)),
                    LineupPlayerWrapper(LineupPlayer(id = 1021, name = "J. Sub2", number = 21, pos = "F", grid = null))
                )
            ),
            TeamLineup(
                team = TeamEventDetails(awayDetails.id, awayDetails.name, awayDetails.logo),
                coach = CoachDetails(id = 600, name = "Coach " + awayTeam.substringBefore(" "), photo = null),
                formation = "4-3-3",
                startXI = awayStartXI,
                substitutes = listOf(
                    LineupPlayerWrapper(LineupPlayer(id = 2020, name = "A. Sub1", number = 19, pos = "M", grid = null)),
                    LineupPlayerWrapper(LineupPlayer(id = 2021, name = "D. Sub2", number = 22, pos = "D", grid = null))
                )
            )
        )

        val events = mutableListOf<MatchEvent>()
        // Add default events (goals) to make it look full
        if (homeGoals > 0) {
            events.add(MatchEvent(
                time = EventTime(Random.nextInt(1, elapsed)),
                team = TeamEventDetails(homeDetails.id, homeDetails.name, homeDetails.logo),
                player = PlayerDetails(991, homeLineup.first()),
                assist = null,
                type = "Goal",
                detail = "Normal Goal",
                comments = null
            ))
        }
        if (awayGoals > 0) {
            events.add(MatchEvent(
                time = EventTime(Random.nextInt(1, elapsed)),
                team = TeamEventDetails(awayDetails.id, awayDetails.name, awayDetails.logo),
                player = PlayerDetails(992, awayLineup.first()),
                assist = null,
                type = "Goal",
                detail = "Normal Goal",
                comments = null
            ))
        }

        return MatchFixture(
            fixture = FixtureDetails(
                id = id,
                timezone = "UTC",
                date = "2026-07-03T19:00:00+00:00",
                timestamp = System.currentTimeMillis() / 1000,
                status = FixtureStatus(long = statusLong, short = statusShort, elapsed = elapsed),
                venue = VenueDetails(venueName, venueCity)
            ),
            league = LeagueDetails(
                id = leagueId,
                name = leagueName,
                country = "Europe",
                logo = leagueLogo,
                flag = null,
                season = 2026,
                round = "Regular Season"
            ),
            teams = TeamPair(homeDetails, awayDetails),
            goals = GoalScore(homeGoals, awayGoals),
            score = ScoreBreakdown(
                halftime = GoalScore(Math.min(1, homeGoals), Math.min(1, awayGoals)),
                fulltime = GoalScore(homeGoals, awayGoals),
                extratime = null,
                penalty = null
            ),
            events = events.sortedByDescending { it.time.elapsed },
            statistics = statistics,
            lineups = lineups
        )
    }

    private fun getPos(idx: Int): String {
        return when (idx) {
            10 -> "G"
            in 6..9 -> "D"
            in 3..5 -> "M"
            else -> "F"
        }
    }

    private fun getGrid(idx: Int): String {
        return when (idx) {
            10 -> "1:1"
            6 -> "2:1"
            7 -> "2:2"
            8 -> "2:3"
            9 -> "2:4"
            3 -> "3:1"
            4 -> "3:2"
            5 -> "3:3"
            0 -> "4:1"
            1 -> "4:2"
            2 -> "4:3"
            else -> "3:2"
        }
    }

    fun fetchStandings(leagueId: Int, forceRefresh: Boolean = false) {
        if (_standings.value.containsKey(leagueId) && !forceRefresh) return
        
        viewModelScope.launch {
            _isFetchingStandings.value = true
            try {
                val apiKey = try {
                    BuildConfig.FOOTBALL_API_KEY
                } catch (e: Exception) {
                    ""
                }
                if (apiKey.isBlank() || apiKey == "YOUR_FOOTBALL_API_KEY" || apiKey == "MY_FOOTBALL_API_KEY" || apiKey.length < 5) {
                    val simulated = generateSimulatedStandings(leagueId)
                    val currentMap = _standings.value.toMutableMap()
                    currentMap[leagueId] = simulated
                    _standings.value = currentMap
                } else {
                    val response = repository.getStandings(apiKey, leagueId, 2026)
                    if (response.isNotEmpty() && response[0].league.standings.isNotEmpty()) {
                        val currentMap = _standings.value.toMutableMap()
                        currentMap[leagueId] = response[0].league.standings[0]
                        _standings.value = currentMap
                    } else {
                        val simulated = generateSimulatedStandings(leagueId)
                        val currentMap = _standings.value.toMutableMap()
                        currentMap[leagueId] = simulated
                        _standings.value = currentMap
                    }
                }
            } catch (e: Exception) {
                val simulated = generateSimulatedStandings(leagueId)
                val currentMap = _standings.value.toMutableMap()
                currentMap[leagueId] = simulated
                _standings.value = currentMap
            } finally {
                _isFetchingStandings.value = false
            }
        }
    }

    private fun generateSimulatedStandings(leagueId: Int): List<StandingItem> {
        val teams = when (leagueId) {
            39 -> listOf(
                Pair("Arsenal", "https://media.api-sports.io/football/teams/42.png"),
                Pair("Man City", "https://media.api-sports.io/football/teams/50.png"),
                Pair("Liverpool", "https://media.api-sports.io/football/teams/40.png"),
                Pair("Chelsea", "https://media.api-sports.io/football/teams/49.png"),
                Pair("Tottenham", "https://media.api-sports.io/football/teams/47.png"),
                Pair("Aston Villa", "https://media.api-sports.io/football/teams/66.png"),
                Pair("Man United", "https://media.api-sports.io/football/teams/33.png"),
                Pair("Newcastle", "https://media.api-sports.io/football/teams/34.png")
            )
            140 -> listOf(
                Pair("Real Madrid", "https://media.api-sports.io/football/teams/541.png"),
                Pair("Barcelona", "https://media.api-sports.io/football/teams/529.png"),
                Pair("Atletico Madrid", "https://media.api-sports.io/football/teams/530.png"),
                Pair("Real Sociedad", "https://media.api-sports.io/football/teams/548.png"),
                Pair("Athletic Club", "https://media.api-sports.io/football/teams/531.png"),
                Pair("Girona", "https://media.api-sports.io/football/teams/547.png"),
                Pair("Real Betis", "https://media.api-sports.io/football/teams/543.png"),
                Pair("Villarreal", "https://media.api-sports.io/football/teams/533.png")
            )
            135 -> listOf(
                Pair("Inter Milan", "https://media.api-sports.io/football/teams/505.png"),
                Pair("Juventus", "https://media.api-sports.io/football/teams/496.png"),
                Pair("AC Milan", "https://media.api-sports.io/football/teams/489.png"),
                Pair("Napoli", "https://media.api-sports.io/football/teams/492.png"),
                Pair("Atalanta", "https://media.api-sports.io/football/teams/499.png"),
                Pair("AS Roma", "https://media.api-sports.io/football/teams/497.png"),
                Pair("Lazio", "https://media.api-sports.io/football/teams/487.png"),
                Pair("Fiorentina", "https://media.api-sports.io/football/teams/502.png")
            )
            61 -> listOf(
                Pair("Paris Saint Germain", "https://media.api-sports.io/football/teams/85.png"),
                Pair("Marseille", "https://media.api-sports.io/football/teams/81.png"),
                Pair("Monaco", "https://media.api-sports.io/football/teams/91.png"),
                Pair("Lille", "https://media.api-sports.io/football/teams/79.png"),
                Pair("Lyon", "https://media.api-sports.io/football/teams/80.png"),
                Pair("Lens", "https://media.api-sports.io/football/teams/116.png"),
                Pair("Nice", "https://media.api-sports.io/football/teams/84.png"),
                Pair("Rennes", "https://media.api-sports.io/football/teams/94.png")
            )
            else -> listOf(
                Pair("Team Alpha", null),
                Pair("Team Beta", null),
                Pair("Team Gamma", null),
                Pair("Team Delta", null)
            )
        }

        return teams.mapIndexed { index, (name, logo) ->
            val rank = index + 1
            val played = 28
            val win = 24 - (index * 2) - Random.nextInt(0, 2)
            val draw = Random.nextInt(2, 6)
            val lose = played - win - draw
            val goalsFor = 65 - (index * 5)
            val goalsAgainst = 15 + (index * 3)
            val points = (win * 3) + draw
            val diff = goalsFor - goalsAgainst
            
            val formString = when (index % 3) {
                0 -> "WWWDW"
                1 -> "WLDWW"
                else -> "DLWWL"
            }

            StandingItem(
                rank = rank,
                team = TeamDetails(id = 1000 + index, name = name, logo = logo, winner = null),
                points = points,
                goalsDiff = diff,
                group = "Group A",
                form = formString,
                status = "same",
                description = if (rank <= 4) "Promotion - Champions League (Group Stage)" else null,
                all = StandingStats(played, win, draw, lose, StandingGoals(goalsFor, goalsAgainst)),
                home = null,
                away = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
        simulationJob?.cancel()
    }
}
