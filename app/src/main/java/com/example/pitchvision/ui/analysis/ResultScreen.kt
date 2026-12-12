package com.example.pitchvision.ui.analysis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pitchvision.R
import com.example.pitchvision.domain.analysis.AnalysisResult
import com.example.pitchvision.domain.analysis.AnalysisSummary
import com.example.pitchvision.domain.analysis.PlayerStats
import com.example.pitchvision.domain.analysis.TeamStats
import com.example.pitchvision.ui.components.HeatmapPitch
import com.example.pitchvision.ui.components.MinimapPitch
import com.example.pitchvision.ui.components.PitchBackdrop
import com.example.pitchvision.ui.components.TeamColors
import com.example.pitchvision.viewmodel.ResultUiState
import com.example.pitchvision.viewmodel.ResultViewModel
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun ResultScreen(viewModel: ResultViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = when (val s = state) {
        is ResultUiState.Processing -> s.summary.title
        is ResultUiState.Failed -> s.summary.title
        is ResultUiState.Ready -> s.summary.title
        else -> stringResource(R.string.result_title)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PitchBackdrop()
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(text = title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            }
            when (val s = state) {
                ResultUiState.Loading -> CenteredBox { CircularProgressIndicator() }
                ResultUiState.NotFound -> CenteredBox { Note(stringResource(R.string.result_not_found)) }
                is ResultUiState.Processing -> ProcessingContent(s.summary)
                is ResultUiState.Failed -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text(stringResource(R.string.result_failed_title), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Note(s.summary.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
                is ResultUiState.Ready -> ReadyContent(s.summary, s.result)
            }
        }
    }
}

@Composable
private fun ProcessingContent(summary: AnalysisSummary) {
    CenteredBox {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(stringResource(R.string.result_processing), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(progress = { summary.progress }, modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.status_processing, (summary.progress * 100).roundToInt()),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(16.dp))
            Note(stringResource(R.string.result_processing_hint))
        }
    }
}

@Composable
private fun ReadyContent(summary: AnalysisSummary, result: AnalysisResult) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(R.string.result_tab_minimap, R.string.result_tab_teams, R.string.result_tab_players, R.string.result_tab_heat)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, label = { Text(summary.engine.title()) })
            if (result.simulated) {
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.result_simulated)) })
            }
        }
        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            tabs.forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(label), maxLines = 1) })
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> MinimapTab(result)
                1 -> TeamsTab(result)
                2 -> PlayersTab(result)
                else -> HeatTab(result)
            }
        }
    }
}

// --- Minimap -----------------------------------------------------------------------------

@Composable
private fun MinimapTab(result: AnalysisResult) {
    val frames = result.frames
    if (frames.isEmpty()) {
        CenteredBox { Note(stringResource(R.string.minimap_empty)) }
        return
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(false) }
    val last = frames.lastIndex
    val frameDelay = (1000f / result.minimapFps).toLong().coerceAtLeast(50L)

    // Playback is a plain coroutine ticking the frame index; it stops itself at the end.
    LaunchedEffect(playing) {
        while (playing) {
            delay(frameDelay)
            if (index >= last) playing = false else index += 1
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MinimapPitch(
            frame = frames[index.coerceIn(0, last)],
            pitchLength = result.pitchLength,
            pitchWidth = result.pitchWidth,
            description = stringResource(R.string.minimap_description),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (!playing && index >= last) index = 0
                    playing = !playing
                },
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (playing) R.string.minimap_pause else R.string.minimap_play),
                )
            }
            if (last > 0) {
                Slider(
                    value = index.toFloat(),
                    onValueChange = { index = it.roundToInt() },
                    valueRange = 0f..last.toFloat(),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(
                text = "${clock(frames[index.coerceIn(0, last)].t)} / ${clock(frames[last].t)}",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            result.teams.forEach { team -> LegendDot(team.name, TeamColors.of(team.id)) }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

// --- Teams -------------------------------------------------------------------------------

@Composable
private fun TeamsTab(result: AnalysisResult) {
    val a = result.teams.getOrNull(0)
    val b = result.teams.getOrNull(1)
    if (a == null || b == null) {
        CenteredBox { Note(stringResource(R.string.minimap_empty)) }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LegendDot(a.name, TeamColors.A)
            LegendDot(b.name, TeamColors.B)
        }
        StatCard {
            CompareBar(stringResource(R.string.stat_distance), a.distanceM, b.distanceM, km(a.distanceM), km(b.distanceM))
            val pa = a.possessionPct
            val pb = b.possessionPct
            if (pa != null && pb != null) {
                CompareBar(stringResource(R.string.stat_possession), pa, pb, pct(pa), pct(pb))
            } else {
                Note(stringResource(R.string.stat_no_ball))
            }
            val wa = a.avgWidthM
            val wb = b.avgWidthM
            if (wa != null && wb != null) CompareBar(stringResource(R.string.stat_width), wa, wb, meters(wa), meters(wb))
            val la = a.avgLengthM
            val lb = b.avgLengthM
            if (la != null && lb != null) CompareBar(stringResource(R.string.stat_length), la, lb, meters(la), meters(lb))
        }
    }
}

@Composable
private fun StatCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { content() }
    }
}

/** Two values as opposing bars: each side's share of the total. */
@Composable
private fun CompareBar(label: String, left: Double, right: Double, leftText: String, rightText: String) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(leftText, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                rightText,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))) {
            Box(Modifier.weight(left.toFloat().coerceAtLeast(0.001f)).fillMaxHeight().background(TeamColors.A))
            Box(Modifier.width(2.dp).fillMaxHeight())
            Box(Modifier.weight(right.toFloat().coerceAtLeast(0.001f)).fillMaxHeight().background(TeamColors.B))
        }
    }
}

// --- Players -----------------------------------------------------------------------------

@Composable
private fun PlayersTab(result: AnalysisResult) {
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }
    val players = when (sort) {
        0 -> result.players.sortedByDescending { it.distanceM }
        1 -> result.players.sortedByDescending { it.maxSpeedKmh }
        else -> result.players.sortedByDescending { it.sprints }
    }
    val sorts = listOf(R.string.sort_distance, R.string.sort_speed, R.string.sort_sprints)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.players_sort), style = MaterialTheme.typography.labelMedium)
                sorts.forEachIndexed { i, label ->
                    FilterChip(selected = sort == i, onClick = { sort = i }, label = { Text(stringResource(label)) })
                }
            }
        }
        items(players, key = { it.id }) { player ->
            PlayerCard(
                player = player,
                result = result,
                expanded = expanded == player.id,
                onToggle = { expanded = if (expanded == player.id) null else player.id },
            )
        }
    }
}

@Composable
private fun PlayerCard(player: PlayerStats, result: AnalysisResult, expanded: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(TeamColors.of(player.team)))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.player_label, player.id),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(km(player.distanceM), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${stringResource(R.string.stat_avg_speed)} ${kmh(player.avgSpeedKmh)} · " +
                    "${stringResource(R.string.stat_max_speed)} ${kmh(player.maxSpeedKmh)} · " +
                    "${stringResource(R.string.stat_sprints)} ${player.sprints}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (expanded) {
                Spacer(Modifier.height(12.dp))
                HeatmapPitch(
                    heatmap = player.heatmap,
                    color = TeamColors.of(player.team),
                    pitchLength = result.pitchLength,
                    pitchWidth = result.pitchWidth,
                    description = stringResource(R.string.heatmap_description),
                )
            }
        }
    }
}

// --- Heatmap -----------------------------------------------------------------------------

@Composable
private fun HeatTab(result: AnalysisResult) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val team: TeamStats = result.teams.getOrNull(selected) ?: run {
        CenteredBox { Note(stringResource(R.string.minimap_empty)) }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            result.teams.forEachIndexed { i, t ->
                FilterChip(selected = selected == i, onClick = { selected = i }, label = { Text(t.name) })
            }
        }
        HeatmapPitch(
            heatmap = team.heatmap,
            color = TeamColors.of(team.id),
            pitchLength = result.pitchLength,
            pitchWidth = result.pitchWidth,
            description = stringResource(R.string.heatmap_description),
        )
        Note(stringResource(R.string.heat_caption))
    }
}

// --- Helpers -----------------------------------------------------------------------------

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

private val es = Locale.forLanguageTag("es-ES")

private fun km(meters: Double) = String.format(es, "%.2f km", meters / 1000)

private fun meters(value: Double) = String.format(es, "%.1f m", value)

private fun pct(value: Double) = String.format(es, "%.0f %%", value)

private fun kmh(value: Double) = String.format(es, "%.1f km/h", value)

private fun clock(seconds: Float): String {
    val total = seconds.roundToInt()
    return String.format(es, "%d:%02d", total / 60, total % 60)
}
