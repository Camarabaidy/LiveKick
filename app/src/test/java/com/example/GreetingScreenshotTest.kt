package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.model.*
import com.example.ui.FeaturedMatchCard
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val mockMatch = MatchFixture(
        fixture = FixtureDetails(
            id = 999,
            timezone = "UTC",
            date = "2026-07-03T19:00:00Z",
            timestamp = 1782000000,
            status = FixtureStatus(long = "Second Half", short = "2H", elapsed = 75),
            venue = VenueDetails("Emirates Stadium", "London")
        ),
        league = LeagueDetails(
            id = 39,
            name = "Premier League",
            country = "England",
            logo = null,
            flag = null,
            season = 2026,
            round = "Regular Season"
        ),
        teams = TeamPair(
            home = TeamDetails(id = 1, name = "Arsenal", logo = null, winner = true),
            away = TeamDetails(id = 2, name = "Chelsea", logo = null, winner = false)
        ),
        goals = GoalScore(home = 2, away = 1),
        score = ScoreBreakdown(halftime = GoalScore(1, 0), fulltime = GoalScore(2, 1), extratime = null, penalty = null),
        events = emptyList(),
        statistics = emptyList(),
        lineups = emptyList()
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        FeaturedMatchCard(
            match = mockMatch,
            isFavorite = true,
            onToggleFavorite = {},
            onClick = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
