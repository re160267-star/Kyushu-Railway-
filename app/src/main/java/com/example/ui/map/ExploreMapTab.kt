package com.example.ui.map

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LodLevel
import com.example.ui.KyushuViewModel
import com.example.ui.UiState

@Composable
fun ExploreMapTab(
    viewModel: KyushuViewModel,
    modifier: Modifier = Modifier
) {
    val dataset by viewModel.dataset.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedOperatorCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val forcedLod by viewModel.selectedDifficultyFilter.collectAsStateWithLifecycle()
    val selectedStation by viewModel.selectedStation.collectAsStateWithLifecycle()
    val selectedLine by viewModel.selectedLine.collectAsStateWithLifecycle()
    val triviaState by viewModel.stationTriviaState.collectAsStateWithLifecycle()
    val stampsState by viewModel.stationStamps.collectAsStateWithLifecycle()

    val stampedIds = remember(stampsState) {
        (stampsState as? UiState.Success)?.data?.map { it.stationId }?.toSet() ?: emptySet()
    }

    var showLodMenu by remember { mutableStateOf(false) }

    val operatorFilters = remember {
        listOf(
            "ALL" to "全九州",
            "JR" to "JR九州/西日本",
            "PRIVATE" to "西鐵",
            "SUBWAY" to "福岡地下鐵",
            "LOCAL" to "地方第三部門",
            "TRAM_MONO" to "單軌・市電"
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Search & Filter Control Panel
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("搜尋九州車站（中文/日文/假名/縣名）", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "清除搜尋")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("map_search_input")
                    )

                    FilterChip(
                        selected = forcedLod != null,
                        onClick = { showLodMenu = !showLodMenu },
                        label = {
                            Text(
                                text = when (forcedLod) {
                                    null -> "自動LOD"
                                    LodLevel.NATION, LodLevel.REGION -> "初級"
                                    LodLevel.CITY -> "中級"
                                    LodLevel.BLOCK -> "達人級"
                                }
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null) },
                        modifier = Modifier.testTag("map_lod_toggle")
                    )
                }

                if (showLodMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = forcedLod == null,
                            onClick = {
                                viewModel.setDifficultyFilter(null)
                                showLodMenu = false
                            },
                            label = { Text("縮放自動分層") }
                        )
                        FilterChip(
                            selected = forcedLod == LodLevel.REGION,
                            onClick = {
                                viewModel.setDifficultyFilter(LodLevel.REGION)
                                showLodMenu = false
                            },
                            label = { Text("初級：新幹線＋代表大站") }
                        )
                        FilterChip(
                            selected = forcedLod == LodLevel.CITY,
                            onClick = {
                                viewModel.setDifficultyFilter(LodLevel.CITY)
                                showLodMenu = false
                            },
                            label = { Text("中級：開放西鐵・地下鐵") }
                        )
                        FilterChip(
                            selected = forcedLod == LodLevel.BLOCK,
                            onClick = {
                                viewModel.setDifficultyFilter(LodLevel.BLOCK)
                                showLodMenu = false
                            },
                            label = { Text("達人：全九州第三部門・市電") }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    operatorFilters.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedCategory == key,
                            onClick = { viewModel.setOperatorCategory(key) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("filter_operator_$key")
                        )
                    }
                }
            }
        }

        // Interactive Kyushu Map Canvas
        Box(modifier = Modifier.weight(1f)) {
            KyushuInteractiveMap(
                companies = dataset.companies,
                lines = dataset.lines,
                stations = dataset.stations,
                segments = dataset.routeSegments,
                selectedCategory = selectedCategory,
                forcedLod = forcedLod,
                stampedStationIds = stampedIds,
                selectedStationId = selectedStation?.id,
                searchQuery = searchQuery,
                onStationClick = { st -> viewModel.selectStation(st) }
            )
        }
    }

    // Station Knowledge Card Sheet
    val activeStation = selectedStation
    if (activeStation != null) {
        val stationLineIds = dataset.lineStations
            .filter { it.stationId == activeStation.id }
            .map { it.lineId }
            .toSet()
        val stationLines = dataset.lines.filter { it.id in stationLineIds }
        StationKnowledgeSheet(
            station = activeStation,
            companies = dataset.companies,
            stationLines = stationLines,
            isStamped = activeStation.id in stampedIds,
            triviaState = triviaState,
            onDismiss = { viewModel.selectStation(null) },
            onUnlockStamp = { viewModel.unlockExploreStamp(activeStation) },
            onLoadAiTrivia = { force ->
                viewModel.loadStationAiTrivia(
                    station = activeStation,
                    lineNames = stationLines.map { it.nameZh },
                    forceRefresh = force
                )
            },
            onLineClick = { line ->
                viewModel.selectStation(null)
                viewModel.selectLine(line)
            }
        )
    }

    // Line Detail Sheet (Ordered Station Sequence)
    val activeLine = selectedLine
    if (activeLine != null) {
        val lineStationIds = dataset.lineStations
            .filter { it.lineId == activeLine.id }
            .map { it.stationId }
            .toSet()
        val orderedStations = dataset.stations.filter { it.id in lineStationIds }
        val company = dataset.companies.firstOrNull { it.id == activeLine.companyId }
        LineDetailSheet(
            line = activeLine,
            company = company,
            orderedStations = orderedStations,
            lineStations = dataset.lineStations,
            stampedIds = stampedIds,
            onDismiss = { viewModel.selectLine(null) },
            onStationSelect = { st ->
                viewModel.selectLine(null)
                viewModel.selectStation(st)
            }
        )
    }
}
