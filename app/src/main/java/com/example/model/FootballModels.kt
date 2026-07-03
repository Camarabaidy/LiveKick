package com.example.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class FootballResponse(
    @Json(name = "response") val response: List<MatchFixture> = emptyList(),
    @Json(name = "errors") val errors: Any? = null
)

@JsonClass(generateAdapter = true)
data class MatchFixture(
    @Json(name = "fixture") val fixture: FixtureDetails,
    @Json(name = "league") val league: LeagueDetails,
    @Json(name = "teams") val teams: TeamPair,
    @Json(name = "goals") val goals: GoalScore,
    @Json(name = "score") val score: ScoreBreakdown? = null,
    @Json(name = "events") val events: List<MatchEvent>? = emptyList(),
    @Json(name = "statistics") val statistics: List<TeamStatistics>? = emptyList(),
    @Json(name = "lineups") val lineups: List<TeamLineup>? = emptyList()
)

@JsonClass(generateAdapter = true)
data class FixtureDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "timezone") val timezone: String?,
    @Json(name = "date") val date: String?,
    @Json(name = "timestamp") val timestamp: Long?,
    @Json(name = "status") val status: FixtureStatus,
    @Json(name = "venue") val venue: VenueDetails? = null
)

@JsonClass(generateAdapter = true)
data class FixtureStatus(
    @Json(name = "long") val long: String,
    @Json(name = "short") val short: String,
    @Json(name = "elapsed") val elapsed: Int?
)

@JsonClass(generateAdapter = true)
data class VenueDetails(
    @Json(name = "name") val name: String?,
    @Json(name = "city") val city: String?
)

@JsonClass(generateAdapter = true)
data class LeagueDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "country") val country: String?,
    @Json(name = "logo") val logo: String?,
    @Json(name = "flag") val flag: String?,
    @Json(name = "season") val season: Int?,
    @Json(name = "round") val round: String?
)

@JsonClass(generateAdapter = true)
data class TeamPair(
    @Json(name = "home") val home: TeamDetails,
    @Json(name = "away") val away: TeamDetails
)

@JsonClass(generateAdapter = true)
data class TeamDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "logo") val logo: String?,
    @Json(name = "winner") val winner: Boolean?
)

@JsonClass(generateAdapter = true)
data class GoalScore(
    @Json(name = "home") val home: Int?,
    @Json(name = "away") val away: Int?
)

@JsonClass(generateAdapter = true)
data class ScoreBreakdown(
    @Json(name = "halftime") val halftime: GoalScore?,
    @Json(name = "fulltime") val fulltime: GoalScore?,
    @Json(name = "extratime") val extratime: GoalScore?,
    @Json(name = "penalty") val penalty: GoalScore?
)

@JsonClass(generateAdapter = true)
data class MatchEvent(
    @Json(name = "time") val time: EventTime,
    @Json(name = "team") val team: TeamEventDetails,
    @Json(name = "player") val player: PlayerDetails?,
    @Json(name = "assist") val assist: PlayerDetails?,
    @Json(name = "type") val type: String, // Goal, Card, subst, Var, etc.
    @Json(name = "detail") val detail: String?, // Normal Goal, Yellow Card, etc.
    @Json(name = "comments") val comments: String?
)

@JsonClass(generateAdapter = true)
data class EventTime(
    @Json(name = "elapsed") val elapsed: Int,
    @Json(name = "extra") val extra: Int? = null
)

@JsonClass(generateAdapter = true)
data class TeamEventDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "logo") val logo: String? = null
)

@JsonClass(generateAdapter = true)
data class PlayerDetails(
    @Json(name = "id") val id: Int?,
    @Json(name = "name") val name: String?
)

@JsonClass(generateAdapter = true)
data class TeamStatistics(
    @Json(name = "team") val team: TeamEventDetails,
    @Json(name = "statistics") val statistics: List<StatisticItem>
)

@JsonClass(generateAdapter = true)
data class StatisticItem(
    @Json(name = "type") val type: String,
    @Json(name = "value") val value: Any? // moshi can handle Any, or we can deal with it during parsing
)

@JsonClass(generateAdapter = true)
data class TeamLineup(
    @Json(name = "team") val team: TeamEventDetails,
    @Json(name = "coach") val coach: CoachDetails?,
    @Json(name = "formation") val formation: String?, // "4-3-3"
    @Json(name = "startXI") val startXI: List<LineupPlayerWrapper>?,
    @Json(name = "substitutes") val substitutes: List<LineupPlayerWrapper>?
)

@JsonClass(generateAdapter = true)
data class CoachDetails(
    @Json(name = "id") val id: Int?,
    @Json(name = "name") val name: String?,
    @Json(name = "photo") val photo: String?
)

@JsonClass(generateAdapter = true)
data class LineupPlayerWrapper(
    @Json(name = "player") val player: LineupPlayer
)

@JsonClass(generateAdapter = true)
data class LineupPlayer(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "number") val number: Int,
    @Json(name = "pos") val pos: String?, // "G", "D", "M", "F"
    @Json(name = "grid") val grid: String? // "1:1", "2:1", etc.
)

@JsonClass(generateAdapter = true)
data class StandingsResponse(
    @Json(name = "response") val response: List<StandingsLeagueContainer> = emptyList(),
    @Json(name = "errors") val errors: Any? = null
)

@JsonClass(generateAdapter = true)
data class StandingsLeagueContainer(
    @Json(name = "league") val league: StandingsLeagueDetails
)

@JsonClass(generateAdapter = true)
data class StandingsLeagueDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "country") val country: String?,
    @Json(name = "logo") val logo: String?,
    @Json(name = "flag") val flag: String?,
    @Json(name = "season") val season: Int?,
    @Json(name = "standings") val standings: List<List<StandingItem>> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StandingItem(
    @Json(name = "rank") val rank: Int,
    @Json(name = "team") val team: TeamDetails,
    @Json(name = "points") val points: Int,
    @Json(name = "goalsDiff") val goalsDiff: Int,
    @Json(name = "group") val group: String?,
    @Json(name = "form") val form: String?,
    @Json(name = "status") val status: String?,
    @Json(name = "description") val description: String?,
    @Json(name = "all") val all: StandingStats,
    @Json(name = "home") val home: StandingStats?,
    @Json(name = "away") val away: StandingStats?
)

@JsonClass(generateAdapter = true)
data class StandingStats(
    @Json(name = "played") val played: Int,
    @Json(name = "win") val win: Int,
    @Json(name = "draw") val draw: Int,
    @Json(name = "lose") val lose: Int,
    @Json(name = "goals") val goals: StandingGoals
)

@JsonClass(generateAdapter = true)
data class StandingGoals(
    @Json(name = "for") val goalsFor: Int,
    @Json(name = "against") val goalsAgainst: Int
)

