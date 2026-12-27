package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Observation
import com.example.data.PhotoStorage
import com.example.data.SurveyProject
import com.example.ui.components.AttributedSpeciesPhoto
import com.example.ui.components.EcoEmptyState
import com.example.ui.components.FieldBadge
import com.example.ui.components.SectionHeader
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordsScreen(
    surveys: List<SurveyProject>,
    observations: List<Observation>,
    onEditObservation: (Observation) -> Unit,
    onDeleteObservation: (Observation) -> Unit,
    onStartQuickLog: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSurveyFilter by remember { mutableStateOf<String?>(null) }
    var selectedTaxonFilter by remember { mutableStateOf<String?>(null) }
    var selectedHabitatFilter by remember { mutableStateOf<String?>(null) }
    var detailObs by remember { mutableStateOf<Observation?>(null) }
    var confirmDeleteObs by remember { mutableStateOf<Observation?>(null) }

    val availableTaxa = remember(observations) {
        observations.map { it.taxonGroup }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val availableHabitats = remember(observations) {
        observations.map { it.habitat }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(observations, searchQuery, selectedSurveyFilter, selectedTaxonFilter, selectedHabitatFilter) {
        val q = searchQuery.trim()
        observations.filter { obs ->
            val matchQuery = q.isEmpty() ||
                obs.speciesName.contains(q, ignoreCase = true) ||
                obs.scientificName.contains(q, ignoreCase = true) ||
                obs.primaryBehavior.contains(q, ignoreCase = true) ||
                obs.habitat.contains(q, ignoreCase = true) ||
                obs.notes.contains(q, ignoreCase = true) ||
                obs.surveyTitle.contains(q, ignoreCase = true)
            val matchSurvey = selectedSurveyFilter == null || obs.surveyId == selectedSurveyFilter
            val matchTaxon = selectedTaxonFilter == null || obs.taxonGroup == selectedTaxonFilter
            val matchHabitat = selectedHabitatFilter == null || obs.habitat == selectedHabitatFilter
            matchQuery && matchSurvey && matchTaxon && matchHabitat
        }
    }

    val totalFilteredIndividuals = remember(filtered) { filtered.sumOf { it.totalCount } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "觀察記錄清單",
                subtitle = "目前顯示 ${filtered.size} 筆 · 共 $totalFilteredIndividuals 隻/株個體",
            )
        }

        if (observations.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜尋物種、學名、行為、棲地或備註…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "清除搜尋")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("records_search_input"),
                )
            }

            // Survey & Taxon Filter Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (surveys.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = selectedSurveyFilter == null,
                                onClick = { selectedSurveyFilter = null },
                                label = { Text("全部調查") },
                            )
                            surveys.forEach { s ->
                                FilterChip(
                                    selected = selectedSurveyFilter == s.id,
                                    onClick = {
                                        selectedSurveyFilter = if (selectedSurveyFilter == s.id) null else s.id
                                    },
                                    label = { Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                    if (availableTaxa.isNotEmpty() || availableHabitats.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            availableTaxa.forEach { t ->
                                FilterChip(
                                    selected = selectedTaxonFilter == t,
                                    onClick = { selectedTaxonFilter = if (selectedTaxonFilter == t) null else t },
                                    label = { Text(t) },
                                )
                            }
                            availableHabitats.forEach { h ->
                                FilterChip(
                                    selected = selectedHabitatFilter == h,
                                    onClick = { selectedHabitatFilter = if (selectedHabitatFilter == h) null else h },
                                    label = { Text(h) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (observations.isEmpty()) {
            item {
                EcoEmptyState(
                    title = "目前還沒有觀察記錄",
                    subtitle = "前往「記錄」分頁登記看到的物種、個體行為與棲地環境吧！",
                    buttonLabel = "立即新增記錄",
                    onAction = onStartQuickLog,
                )
            }
        } else if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("找不到符合條件的記錄", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedSurveyFilter = null
                                selectedTaxonFilter = null
                                selectedHabitatFilter = null
                            }
                        ) {
                            Text("重設所有篩選條件")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { obs ->
                ObservationCard(
                    obs = obs,
                    onClick = { detailObs = obs },
                )
            }
        }
    }

    if (detailObs != null) {
        val obs = detailObs!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { detailObs = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val photoFile = remember(obs.photoLocalPath) { PhotoStorage.existingFile(obs.photoLocalPath) }
                if (photoFile != null) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "${obs.speciesName}觀察照片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                } else {
                    AttributedSpeciesPhoto(
                        scientificName = obs.scientificName,
                        commonName = obs.speciesName,
                        height = 200.dp,
                        badgePrefix = "參考照｜",
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(obs.speciesName, style = MaterialTheme.typography.headlineLarge)
                        if (obs.scientificName.isNotBlank()) {
                            Text(
                                text = obs.scientificName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${obs.totalCount} 隻/株",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FieldBadge(obs.taxonGroup, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                    FieldBadge(obs.habitat, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    if (obs.microHabitat.isNotBlank()) {
                        FieldBadge(obs.microHabitat, MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (obs.weather.isNotBlank()) {
                        FieldBadge(obs.weather, MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("個體行為明細", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        obs.resolvedBehaviorCounts().forEach { (beh, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(beh, style = MaterialTheme.typography.bodyMedium)
                                Text("$count 隻/株", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (obs.individualRecords.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "多筆個體性質測量（共 ${obs.individualRecords.size} 筆個體）",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            obs.individualRecords.forEachIndexed { idx, row ->
                                val traits = row.entries
                                    .filter { !it.key.startsWith("_") && it.value.isNotBlank() }
                                    .joinToString(" · ") { "${it.key}: ${it.value}" }
                                val rowPhoto = remember(row["_photoLocalPath"]) {
                                    PhotoStorage.existingFile(row["_photoLocalPath"].orEmpty())
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FieldBadge(
                                        text = "#${idx + 1}",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = traits.ifBlank { "僅附照片" },
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (rowPhoto != null) {
                                        AsyncImage(
                                            model = rowPhoto,
                                            contentDescription = "個體 #${idx + 1} 照片",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (obs.morphometrics.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("個體性質測量", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            obs.morphometrics.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(k, style = MaterialTheme.typography.bodyMedium)
                                    Text(v, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }

                DetailMetaRow("所屬調查", obs.surveyTitle)
                DetailMetaRow("觀察時間", obs.observedAtText)
                if (obs.observerName.isNotBlank()) {
                    DetailMetaRow("調查人", obs.observerName)
                }
                if (obs.latitude.isNotBlank() || obs.longitude.isNotBlank()) {
                    DetailMetaRow("座標", "${obs.latitude}, ${obs.longitude}")
                }
                if (obs.elevationMeters.isNotBlank()) {
                    DetailMetaRow("海拔", "${obs.elevationMeters} m")
                }
                if (obs.photoFileName.isNotBlank()) {
                    DetailMetaRow("照片檔名", obs.photoFileName)
                }
                if (obs.notes.isNotBlank()) {
                    DetailMetaRow("備註", obs.notes)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val target = obs
                            detailObs = null
                            confirmDeleteObs = target
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("刪除")
                    }
                    Button(
                        onClick = {
                            val target = obs
                            detailObs = null
                            onEditObservation(target)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("edit_observation_button"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("編輯記錄")
                    }
                }
            }
        }
    }

    if (confirmDeleteObs != null) {
        val target = confirmDeleteObs!!
        AlertDialog(
            onDismissRequest = { confirmDeleteObs = null },
            title = { Text("刪除觀察記錄？") },
            text = { Text("確定要刪除「${target.speciesName} (${target.totalCount} 隻/株)」的記錄嗎？") },
            dismissButton = { TextButton(onClick = { confirmDeleteObs = null }) { Text("取消") } },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteObservation(target)
                        confirmDeleteObs = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("確認刪除")
                }
            },
        )
    }
}

@Composable
private fun ObservationCard(
    obs: Observation,
    onClick: () -> Unit,
) {
    val photoFile = remember(obs.photoLocalPath) { PhotoStorage.existingFile(obs.photoLocalPath) }
    val behSummary = remember(obs.behaviorCounts, obs.primaryBehavior, obs.totalCount) {
        obs.resolvedBehaviorCounts().entries.joinToString(" · ") { "${it.key} ${it.value}" }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("observation_card_${obs.id}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = obs.speciesName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            } else {
                AttributedSpeciesPhoto(
                    scientificName = obs.scientificName,
                    commonName = obs.speciesName,
                    height = 68.dp,
                    compact = true,
                    badgePrefix = "參考|",
                    modifier = Modifier.width(68.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = obs.speciesName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FieldBadge(
                        text = "×${obs.totalCount}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                Text(
                    text = behSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = obs.habitat,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = obs.observedAtText.takeLast(11),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(68.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
