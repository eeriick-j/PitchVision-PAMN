package com.example.pitchvision.ui.matches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pitchvision.R
import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchStatus
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.ui.components.PitchBackdrop
import com.example.pitchvision.viewmodel.MatchTab
import com.example.pitchvision.viewmodel.MatchesViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Spanish: Locale = Locale.forLanguageTag("es-ES")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(viewModel: MatchesViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        PitchBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 720.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    stringResource(R.string.matches_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (state.refreshing) {
                    CircularProgressIndicator(modifier = Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.matches_refresh))
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Competition.entries) { competition ->
                    FilterChip(
                        selected = competition == state.competition,
                        onClick = { viewModel.selectCompetition(competition) },
                        label = { Text(competition.displayName) },
                    )
                }
            }

            TabRow(
                selectedTabIndex = state.tab.ordinal,
                containerColor = Color.Transparent,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                MatchTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == state.tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = {
                            Text(
                                stringResource(if (tab == MatchTab.UPCOMING) R.string.matches_tab_upcoming else R.string.matches_tab_results),
                            )
                        },
                    )
                }
            }

            state.error?.let { error -> ErrorBanner(error, onDismiss = viewModel::dismissError) }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                when (val shown = state.shown) {
                    null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (shown.isEmpty()) {
                            item {
                                Text(
                                    stringResource(
                                        if (state.tab == MatchTab.UPCOMING) R.string.matches_empty_upcoming else R.string.matches_empty_results,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                                )
                            }
                        }
                        items(shown, key = { it.id }) { match -> MatchCard(match) }
                        item { Footer(state.lastUpdated) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchCard(match: Match) {
    val date = remember(match.utcDateMillis) {
        SimpleDateFormat("EEE d MMM · HH:mm", Spanish).format(Date(match.utcDateMillis))
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val matchday = match.matchday?.let { stringResource(R.string.matches_matchday, it) }
                Text(
                    listOfNotNull(date, matchday).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                statusLabel(match.status)?.let { (label, color) ->
                    Text(label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    match.home.shortName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (match.hasScore) "${match.homeGoals} - ${match.awayGoals}" else stringResource(R.string.matches_vs),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(76.dp),
                )
                Text(
                    match.away.shortName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            match.venue?.let { venue ->
                Spacer(Modifier.height(6.dp))
                Text(
                    venue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun statusLabel(status: MatchStatus): Pair<String, Color>? = when (status) {
    MatchStatus.LIVE -> stringResource(R.string.matches_status_live) to MaterialTheme.colorScheme.error
    MatchStatus.FINISHED -> stringResource(R.string.matches_status_finished) to MaterialTheme.colorScheme.primary
    MatchStatus.POSTPONED -> stringResource(R.string.matches_status_postponed) to MaterialTheme.colorScheme.tertiary
    MatchStatus.CANCELLED -> stringResource(R.string.matches_status_cancelled) to MaterialTheme.colorScheme.error
    MatchStatus.SCHEDULED, MatchStatus.OTHER -> null
}

@Composable
private fun ErrorBanner(error: MatchesException, onDismiss: () -> Unit) {
    val message = when (error) {
        MatchesException.MissingApiKey -> stringResource(R.string.matches_error_key)
        is MatchesException.Network -> stringResource(R.string.matches_error_network)
        MatchesException.RateLimited -> stringResource(R.string.matches_error_rate)
        MatchesException.NotAllowed -> stringResource(R.string.matches_error_not_allowed)
        is MatchesException.Server -> stringResource(R.string.matches_error_server, error.code)
        is MatchesException.InvalidResponse -> stringResource(R.string.matches_error_invalid)
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp)) {
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.matches_dismiss))
            }
        }
    }
}

@Composable
private fun Footer(lastUpdated: Long?) {
    val updated = lastUpdated?.let {
        val time = remember(it) { SimpleDateFormat("HH:mm", Spanish).format(Date(it)) }
        stringResource(R.string.matches_updated, time)
    }
    Text(
        listOfNotNull(updated, stringResource(R.string.matches_source)).joinToString(" · "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
    )
}
