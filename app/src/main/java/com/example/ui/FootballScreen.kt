package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.*

// Custom Modern Theme Colors (Stadium floodlight / pitch theme)
val DarkGreenPitch = Color(0xFF0C2417)
val DeepField = Color(0xFF131A16)
val SoftCardBg = Color(0xFF1B241F)
val NeonLime = Color(0xFF10B981)
val AccentEmerald = Color(0xFF059669)
val PitchWhite = Color(0xFFF3F4F6)
val PitchGray = Color(0xFF9CA3AF)
val PitchDarkGray = Color(0xFF374151)
val GoalGold = Color(0xFFFBBF24)
val CardYellow = Color(0xFFFACC15)
val CardRed = Color(0xFFEF4444)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FootballScreen(
    viewModel: FootballViewModel,
    modifier: Modifier = Modifier
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val matches by viewModel.matches.collectAsState()
    val favoriteIds by viewModel.favoriteMatchIds.collectAsState()
    val selectedMatch by viewModel.selectedMatch.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val selectedLeagueId by viewModel.selectedLeagueId.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val standingsMap by viewModel.standings.collectAsState()
    val isFetchingStandings by viewModel.isFetchingStandings.collectAsState()

    val standingsLeagueId = selectedLeagueId ?: 39

    LaunchedEffect(selectedFilter, standingsLeagueId) {
        if (selectedFilter == "Standings") {
            viewModel.fetchStandings(standingsLeagueId)
        }
    }


    // Filter matches based on selected tab and league
    val filteredMatches = remember(matches, selectedFilter, selectedLeagueId, favoriteIds) {
        matches.filter { match ->
            // League filter
            val leagueMatch = selectedLeagueId == null || match.league.id == selectedLeagueId
            
            // Tab filter
            val tabMatch = when (selectedFilter) {
                "Live Now" -> match.fixture.status.short != "FT" && match.fixture.status.short != "NS" && match.fixture.status.short != "P"
                "My Favorites" -> favoriteIds.contains(match.fixture.id)
                else -> true // "All Matches"
            }
            leagueMatch && tabMatch
        }
    }

    val featuredMatch = remember(matches) {
        // Pick first live match, or first match overall
        matches.firstOrNull { it.fixture.status.short != "FT" } ?: matches.firstOrNull()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DeepField,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.livekick_logo),
                            contentDescription = "LiveKick Logo",
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "LiveKick",
                            color = PitchWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshScores() },
                        modifier = Modifier.testTag("refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Scores",
                            tint = PitchWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkGreenPitch,
                    titleContentColor = PitchWhite
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // Status bar indicating real API vs simulation mode
            StatusIndicatorBanner(isDemoMode, errorMessage, onRefresh = { viewModel.refreshScores() })

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NeonLime)
                }
            } else {
                if (selectedFilter == "Standings") {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Filters and leagues selectors
                        LeagueFilterRow(
                            selectedLeagueId = selectedLeagueId,
                            onSelectLeague = { viewModel.selectLeague(it) }
                        )

                        TabFilterRow(
                            selectedFilter = selectedFilter,
                            onSelectFilter = { viewModel.selectFilter(it) }
                        )

                        Text(
                            text = when (standingsLeagueId) {
                                39 -> "Premier League Standings"
                                140 -> "La Liga Standings"
                                2 -> "Champions League Standings"
                                135 -> "Serie A Standings"
                                61 -> "Ligue 1 Standings"
                                else -> "League Standings"
                            },
                            color = PitchWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )

                        val standingsList = standingsMap[standingsLeagueId] ?: emptyList()
                        LeagueStandingsTable(
                            standings = standingsList,
                            isFetching = isFetchingStandings,
                            onRefresh = { viewModel.fetchStandings(standingsLeagueId, forceRefresh = true) }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Featured Match Hero banner at top
                        if (featuredMatch != null && selectedFilter == "All") {
                            item {
                                Text(
                                    text = "Featured Match",
                                    color = PitchWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                FeaturedMatchCard(
                                    match = featuredMatch,
                                    isFavorite = favoriteIds.contains(featuredMatch.fixture.id),
                                    onToggleFavorite = { viewModel.toggleFavorite(featuredMatch.fixture.id) },
                                    onClick = { viewModel.selectMatch(featuredMatch) }
                                )
                            }
                        }

                        // Filters and leagues selectors
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // League filter chips
                                LeagueFilterRow(
                                    selectedLeagueId = selectedLeagueId,
                                    onSelectLeague = { viewModel.selectLeague(it) }
                                )

                                // Status / Tab Filter Row (All, Live, Favorites)
                                TabFilterRow(
                                    selectedFilter = selectedFilter,
                                    onSelectFilter = { viewModel.selectFilter(it) }
                                )
                            }
                        }

                        // Match fixtures header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (selectedFilter) {
                                        "Live Now" -> "Live Fixtures (${filteredMatches.size})"
                                        "My Favorites" -> "Favorites (${filteredMatches.size})"
                                        else -> "All Fixtures (${filteredMatches.size})"
                                    },
                                    color = PitchWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }

                        // Empty state check
                        if (filteredMatches.isEmpty()) {
                            item {
                                EmptyMatchesState(selectedFilter)
                            }
                        } else {
                            items(filteredMatches, key = { it.fixture.id }) { match ->
                                MatchRowCard(
                                    match = match,
                                    isFavorite = favoriteIds.contains(match.fixture.id),
                                    onToggleFavorite = { viewModel.toggleFavorite(match.fixture.id) },
                                    onClick = { viewModel.selectMatch(match) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detailed Match Bottom Sheet
        if (selectedMatch != null) {
            MatchDetailBottomSheet(
                match = selectedMatch!!,
                isFavorite = favoriteIds.contains(selectedMatch!!.fixture.id),
                onToggleFavorite = { viewModel.toggleFavorite(selectedMatch!!.fixture.id) },
                isDemoMode = isDemoMode,
                onTriggerGoal = { isHome -> viewModel.triggerSimulationGoal(selectedMatch!!.fixture.id, isHome) },
                onDismiss = { viewModel.selectMatch(null) }
            )
        }
    }
}

@Composable
fun StatusIndicatorBanner(
    isDemoMode: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDemoMode) Color(0xFF332014) else Color(0xFF0F261B)
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (isDemoMode) CardYellow else NeonLime, CircleShape)
                )
                Text(
                    text = if (isDemoMode) "Simulation Mode (API Key Missing)" else "Connected Live to API-Football",
                    color = PitchWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            if (isDemoMode) {
                Text(
                    text = "RETRY API",
                    color = NeonLime,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { onRefresh() }
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
fun FeaturedMatchCard(
    match: MatchFixture,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("featured_match_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SoftCardBg),
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(AccentEmerald, Color.Transparent)))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DarkGreenPitch.copy(alpha = 0.8f), SoftCardBg)
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // League name & venue
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TeamLogo(logoUrl = match.league.logo, size = 20.dp, fallbackInitials = "L")
                        Text(
                            text = match.league.name,
                            color = NeonLime,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite Match",
                            tint = if (isFavorite) GoalGold else PitchGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Match details: Teams & Scores
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home Team
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        TeamLogo(logoUrl = match.teams.home.logo, size = 52.dp, fallbackInitials = match.teams.home.name.take(2))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = match.teams.home.name,
                            color = PitchWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Scoreboard central
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        // Live badge pulsing
                        LiveMinuteBadge(status = match.fixture.status)

                        Spacer(modifier = Modifier.height(4.dp))

                        // Score numbers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = (match.goals.home ?: 0).toString(),
                                color = PitchWhite,
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp
                            )
                            Text(
                                text = " - ",
                                color = PitchGray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Text(
                                text = (match.goals.away ?: 0).toString(),
                                color = PitchWhite,
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp
                            )
                        }
                    }

                    // Away Team
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        TeamLogo(logoUrl = match.teams.away.logo, size = 52.dp, fallbackInitials = match.teams.away.name.take(2))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = match.teams.away.name,
                            color = PitchWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Divider line
                HorizontalDivider(color = PitchDarkGray, thickness = 0.5.dp)

                // Match Venue and City details
                if (match.fixture.venue != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Stadium Icon",
                            tint = PitchGray,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${match.fixture.venue.name}, ${match.fixture.venue.city}",
                            color = PitchGray,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LeagueFilterRow(
    selectedLeagueId: Int?,
    onSelectLeague: (Int?) -> Unit
) {
    val leagues = listOf(
        Pair("All Leagues", null),
        Pair("Premier League", 39),
        Pair("La Liga", 140),
        Pair("Champions League", 2),
        Pair("Serie A", 135),
        Pair("Ligue 1", 61)
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 16.dp)
    ) {
        items(leagues) { (name, id) ->
            val isSelected = selectedLeagueId == id
            FilterChip(
                selected = isSelected,
                onClick = { onSelectLeague(id) },
                label = { Text(text = name) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = SoftCardBg,
                    labelColor = PitchGray,
                    selectedContainerColor = AccentEmerald,
                    selectedLabelColor = PitchWhite
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = PitchDarkGray,
                    selectedBorderColor = NeonLime
                )
            )
        }
    }
}

@Composable
fun TabFilterRow(
    selectedFilter: String,
    onSelectFilter: (String) -> Unit
) {
    val tabs = listOf("All Matches", "Live Now", "My Favorites", "Standings")
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SoftCardBg, RoundedCornerShape(8.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        tabs.forEach { tabName ->
            val isSelected = selectedFilter == tabName
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) AccentEmerald else Color.Transparent)
                    .clickable { onSelectFilter(tabName) }
                    .padding(vertical = 8.dp)
                    .testTag("tab_${tabName.replace(" ", "_").lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tabName,
                    color = if (isSelected) PitchWhite else PitchGray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun MatchRowCard(
    match: MatchFixture,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("match_row_card_${match.fixture.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SoftCardBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live / Elapsed Minute indicators
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(54.dp)
            ) {
                LiveMinuteBadge(status = match.fixture.status, sizeCompact = true)
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Teams & Score Columns
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Home Team
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TeamLogo(logoUrl = match.teams.home.logo, size = 24.dp, fallbackInitials = match.teams.home.name.take(1))
                        Text(
                            text = match.teams.home.name,
                            color = PitchWhite,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = (match.goals.home ?: 0).toString(),
                        color = if (match.fixture.status.short == "FT" && (match.goals.home ?: 0) > (match.goals.away ?: 0)) NeonLime else PitchWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                // Away Team
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TeamLogo(logoUrl = match.teams.away.logo, size = 24.dp, fallbackInitials = match.teams.away.name.take(1))
                        Text(
                            text = match.teams.away.name,
                            color = PitchWhite,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = (match.goals.away ?: 0).toString(),
                        color = if (match.fixture.status.short == "FT" && (match.goals.away ?: 0) > (match.goals.home ?: 0)) NeonLime else PitchWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Star / Favorite Action Button
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Star Favorite",
                    tint = if (isFavorite) GoalGold else PitchDarkGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun LiveMinuteBadge(
    status: FixtureStatus,
    sizeCompact: Boolean = false
) {
    val isLive = status.short != "FT" && status.short != "NS" && status.short != "P"
    val isHT = status.short == "HT"
    val isFT = status.short == "FT"

    if (isLive && !isHT) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(AccentEmerald.copy(alpha = 0.2f))
                .padding(horizontal = 6.dp, vertical = if (sizeCompact) 2.dp else 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(NeonLime.copy(alpha = alpha), CircleShape)
            )
            Text(
                text = "${status.elapsed}'",
                color = NeonLime,
                fontWeight = FontWeight.Bold,
                fontSize = if (sizeCompact) 11.sp else 12.sp
            )
        }
    } else {
        Text(
            text = when {
                isHT -> "HT"
                isFT -> "FT"
                else -> status.short
            },
            color = if (isHT) CardYellow else PitchGray,
            fontWeight = FontWeight.Bold,
            fontSize = if (sizeCompact) 11.sp else 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isHT) CardYellow.copy(alpha = 0.1f) else PitchDarkGray.copy(alpha = 0.4f))
                .padding(horizontal = 8.dp, vertical = if (sizeCompact) 2.dp else 4.dp)
        )
    }
}

@Composable
fun TeamLogo(
    logoUrl: String?,
    size: androidx.compose.ui.unit.Dp,
    fallbackInitials: String
) {
    val context = LocalContext.current
    if (logoUrl != null && (logoUrl.startsWith("http") || logoUrl.startsWith("https"))) {
        coil.compose.SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(logoUrl)
                .crossfade(true)
                .build(),
            contentDescription = "Team Logo",
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Fit,
            error = {
                FallbackLogo(fallbackInitials, size)
            }
        )
    } else {
        FallbackLogo(fallbackInitials, size)
    }
}

@Composable
fun FallbackLogo(
    initials: String,
    size: androidx.compose.ui.unit.Dp
) {
    val hash = initials.hashCode()
    val bgColor = remember(initials) {
        val colors = listOf(
            Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B),
            Color(0xFFEF4444), Color(0xFF8B5CF6), Color(0xFFEC4899)
        )
        colors[Math.abs(hash) % colors.size]
    }

    Box(
        modifier = Modifier
            .size(size)
            .background(bgColor, CircleShape)
            .border(1.dp, PitchWhite.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.take(2),
            color = PitchWhite,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.4).sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EmptyMatchesState(selectedFilter: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = when (selectedFilter) {
                "My Favorites" -> Icons.Outlined.FavoriteBorder
                "Live Now" -> Icons.Outlined.SportsSoccer
                else -> Icons.Outlined.CalendarToday
            },
            contentDescription = "Empty State Icon",
            tint = PitchGray,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = when (selectedFilter) {
                "My Favorites" -> "No Bookmarked Matches"
                "Live Now" -> "No Live Matches Right Now"
                else -> "No Match Fixtures Found"
            },
            color = PitchWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Text(
            text = when (selectedFilter) {
                "My Favorites" -> "Tap the star icon on any match fixture to easily access them here."
                "Live Now" -> "All ongoing live matches in selected leagues will be displayed here."
                else -> "Try choosing another league or status filter above."
            },
            color = PitchGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

// Bottom Sheet / Custom Overlay for details
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailBottomSheet(
    match: MatchFixture,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    isDemoMode: Boolean,
    onTriggerGoal: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SoftCardBg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = PitchGray) }
    ) {
        var selectedTab by remember { mutableStateOf("Timeline") } // "Timeline", "Stats", "Lineups"
        val tabs = listOf("Timeline", "Stats", "Lineups")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Header Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TeamLogo(logoUrl = match.league.logo, size = 18.dp, fallbackInitials = "L")
                    Text(text = match.league.name, color = NeonLime, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Star Detail",
                        tint = if (isFavorite) GoalGold else PitchGray
                    )
                }
            }

            // Teams Score Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogo(logoUrl = match.teams.home.logo, size = 44.dp, fallbackInitials = match.teams.home.name.take(1))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = match.teams.home.name, color = PitchWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = (match.goals.home ?: 0).toString(), color = PitchWhite, fontWeight = FontWeight.Black, fontSize = 28.sp)
                    Text(text = ":", color = PitchGray, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text(text = (match.goals.away ?: 0).toString(), color = PitchWhite, fontWeight = FontWeight.Black, fontSize = 28.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogo(logoUrl = match.teams.away.logo, size = 44.dp, fallbackInitials = match.teams.away.name.take(1))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = match.teams.away.name, color = PitchWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }

            // Simulation Action Controls (Cheat goal trigger)
            if (isDemoMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onTriggerGoal(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trigger_home_goal"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Goal ${match.teams.home.name.take(5)}", color = PitchWhite, fontSize = 11.sp, maxLines = 1)
                    }
                    Button(
                        onClick = { onTriggerGoal(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trigger_away_goal"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Goal ${match.teams.away.name.take(5)}", color = PitchWhite, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }

            // Tabs Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(PitchDarkGray.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(2.dp)
            ) {
                tabs.forEach { tab ->
                    val isSelected = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) AccentEmerald else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = tab, color = if (isSelected) PitchWhite else PitchGray, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 340.dp)
            ) {
                when (selectedTab) {
                    "Timeline" -> TimelineTab(match)
                    "Stats" -> StatsTab(match)
                    "Lineups" -> LineupsTab(match)
                }
            }
        }
    }
}

@Composable
fun TimelineTab(match: MatchFixture) {
    val events = match.events ?: emptyList()
    
    if (events.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "No major match events reported yet.", color = PitchGray, fontSize = 12.sp)
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(events) { event ->
                val isHomeEvent = event.team.id == match.teams.home.id
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isHomeEvent) Arrangement.Start else Arrangement.End
                ) {
                    if (isHomeEvent) {
                        EventCard(event = event, isHome = true)
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                        EventCard(event = event, isHome = false)
                    }
                }
            }
        }
    }
}

@Composable
fun EventCard(event: MatchEvent, isHome: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(PitchDarkGray.copy(alpha = 0.2f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (!isHome) {
            Text(
                text = "${event.time.elapsed}'",
                color = NeonLime,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }

        // Icon for event
        val icon = when (event.type.lowercase()) {
            "goal" -> Icons.Default.SportsSoccer
            "card" -> Icons.Default.Rectangle
            else -> Icons.Default.SwapCalls
        }
        val iconColor = when {
            event.type.lowercase() == "goal" -> GoalGold
            event.detail?.lowercase()?.contains("red") == true -> CardRed
            event.detail?.lowercase()?.contains("yellow") == true -> CardYellow
            else -> PitchWhite
        }

        Icon(
            imageVector = icon,
            contentDescription = event.type,
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )

        Column {
            Text(
                text = event.player?.name ?: "Unknown Player",
                color = PitchWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            val desc = when {
                event.type.lowercase() == "subst" -> "In: ${event.assist?.name ?: "Reserve"}"
                else -> event.detail ?: ""
            }
            if (desc.isNotEmpty()) {
                Text(
                    text = desc,
                    color = PitchGray,
                    fontSize = 10.sp
                )
            }
        }

        if (isHome) {
            Text(
                text = "${event.time.elapsed}'",
                color = NeonLime,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun StatsTab(match: MatchFixture) {
    val statsList = match.statistics ?: emptyList()
    
    if (statsList.isEmpty() || statsList.size < 2) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Statistics are currently unavailable.", color = PitchGray, fontSize = 12.sp)
        }
    } else {
        val homeStats = statsList[0].statistics
        val awayStats = statsList[1].statistics

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(homeStats.zip(awayStats)) { (homeItem, awayItem) ->
                StatBarComparison(
                    statName = homeItem.type,
                    homeValStr = homeItem.value?.toString() ?: "0",
                    awayValStr = awayItem.value?.toString() ?: "0"
                )
            }
        }
    }
}

@Composable
fun StatBarComparison(
    statName: String,
    homeValStr: String,
    awayValStr: String
) {
    // Parse values to float for proportions
    val homeVal = homeValStr.replace("%", "").toFloatOrNull() ?: 0f
    val awayVal = awayValStr.replace("%", "").toFloatOrNull() ?: 0f
    val total = homeVal + awayVal
    val homeProp = if (total > 0) homeVal / total else 0.5f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Values Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = homeValStr, color = PitchWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(text = statName, color = PitchGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(text = awayValStr, color = PitchWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        // Custom drawn comparison bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(PitchDarkGray)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(if (homeProp > 0) homeProp else 0.01f)
                    .background(AccentEmerald)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(if ((1f - homeProp) > 0) (1f - homeProp) else 0.01f)
                    .background(NeonLime)
            )
        }
    }
}

@Composable
fun LineupsTab(match: MatchFixture) {
    val lineups = match.lineups ?: emptyList()
    
    if (lineups.isEmpty() || lineups.size < 2) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Lineups not announced yet.", color = PitchGray, fontSize = 12.sp)
        }
    } else {
        val homeLineup = lineups[0]
        val awayLineup = lineups[1]

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Formations header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Formation: ${homeLineup.formation ?: "4-3-3"}",
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Formation: ${awayLineup.formation ?: "4-3-3"}",
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            // Coaches
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Coach: ${homeLineup.coach?.name ?: "Unknown"}",
                        color = PitchWhite,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Coach: ${awayLineup.coach?.name ?: "Unknown"}",
                        color = PitchWhite,
                        fontSize = 12.sp
                    )
                }
            }

            // Zip the startXI list and display
            val homeXI = homeLineup.startXI ?: emptyList()
            val awayXI = awayLineup.startXI ?: emptyList()

            items(homeXI.zip(awayXI)) { (homePlayer, awayPlayer) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home player
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        PlayerNumberBadge(homePlayer.player.number, isHome = true)
                        Text(
                            text = homePlayer.player.name,
                            color = PitchWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Separation badge
                    Text(text = "vs", color = PitchDarkGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)

                    // Away player
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentWidth(Alignment.End)
                    ) {
                        Text(
                            text = awayPlayer.player.name,
                            color = PitchWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                        PlayerNumberBadge(awayPlayer.player.number, isHome = false)
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerNumberBadge(number: Int, isHome: Boolean) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .background(if (isHome) AccentEmerald else NeonLime, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            color = PitchWhite,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

@Composable
fun LeagueStandingsTable(
    standings: List<StandingItem>,
    isFetching: Boolean,
    onRefresh: () -> Unit
) {
    if (isFetching && standings.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NeonLime)
        }
    } else if (standings.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "No standings",
                tint = PitchGray,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "No Standings Data Available",
                color = PitchWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Button(
                onClick = onRefresh,
                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
            ) {
                Text("Retry", color = PitchWhite)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SoftCardBg, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            // Table Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#",
                    color = PitchGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(24.dp),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Team",
                    color = PitchGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                listOf("PL", "W", "D", "L", "GD", "PTS").forEach { header ->
                    Text(
                        text = header,
                        color = PitchGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(28.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            HorizontalDivider(color = PitchDarkGray.copy(alpha = 0.5f), thickness = 1.dp)
            Spacer(modifier = Modifier.height(4.dp))

            // Table Body
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(standings) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Rank with promotion color indicator
                        val rankColor = when (item.rank) {
                            in 1..4 -> NeonLime
                            5 -> AccentEmerald
                            in 18..20 -> CardRed
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier.width(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (rankColor != Color.Transparent) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 3.dp, height = 12.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(rankColor)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                }
                                Text(
                                    text = item.rank.toString(),
                                    color = PitchWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Team Info (Logo + Name)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TeamLogo(logoUrl = item.team.logo, size = 20.dp, fallbackInitials = item.team.name.take(1))
                            Text(
                                text = item.team.name,
                                color = PitchWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Stats columns
                        Text(
                            text = item.all.played.toString(),
                            color = PitchWhite,
                            fontSize = 11.sp,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.all.win.toString(),
                            color = PitchWhite,
                            fontSize = 11.sp,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.all.draw.toString(),
                            color = PitchWhite,
                            fontSize = 11.sp,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.all.lose.toString(),
                            color = PitchWhite,
                            fontSize = 11.sp,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        
                        // Goal Difference
                        val gdSign = if (item.goalsDiff > 0) "+" else ""
                        Text(
                            text = "$gdSign${item.goalsDiff}",
                            color = if (item.goalsDiff > 0) NeonLime else if (item.goalsDiff < 0) CardRed else PitchGray,
                            fontSize = 11.sp,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )

                        // Points
                        Text(
                            text = item.points.toString(),
                            color = NeonLime,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

