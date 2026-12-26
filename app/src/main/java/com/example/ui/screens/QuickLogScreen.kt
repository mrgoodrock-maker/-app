package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.EcoCatalog
import com.example.data.Observation
import com.example.data.PhotoStorage
import com.example.data.SurveyProject
import com.example.ui.components.EcoEmptyState
import com.example.ui.components.FieldBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SurveyFormDialog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickLogScreen(
    surveys: List<SurveyProject>,
    pastObservations: List<Observation>,
    activeSurveyId: String?,
    editingObservation: Observation?,
    availableBehaviors: List<String> = EcoCatalog.behaviors,
    availableHabitats: List<String> = EcoCatalog.habitats,
    availableMicroHabitats: List<String> = EcoCatalog.microHabitats,
    isSaving: Boolean,
    onSelectSurvey: (String) -> Unit,
    onCreateSurveyInline: (String, String, String, String, String, String) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveObservation: (
        existingId: String?,
        surveyId: String,
        surveyTitle: String,
        speciesName: String,
        scientificName: String,
        taxonGroup: String,
        totalCount: Int,
        primaryBehavior: String,
        behaviorCounts: Map<String, Int>,
        habitat: String,
        microHabitat: String,
        observedAtText: String,
        weather: String,
        latitude: String,
        longitude: String,
        elevationMeters: String,
        notes: String,
        photoLocalPath: String,
        photoFileName: String,
    ) -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val currentTimeText = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
    }

    var showCreateSurveyDialog by remember { mutableStateOf(false) }

    val selectedSurvey = remember(surveys, activeSurveyId, editingObservation) {
        val targetId = editingObservation?.surveyId ?: activeSurveyId
        surveys.firstOrNull { it.id == targetId } ?: surveys.firstOrNull()
    }

    val behaviorOptions = remember(availableBehaviors, editingObservation?.id) {
        val base = availableBehaviors.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.behaviors }
        val extras = editingObservation?.let { obs ->
            (listOf(obs.primaryBehavior) + obs.resolvedBehaviorCounts().keys).filter { it.isNotBlank() && it !in base }
        }.orEmpty().distinct()
        base + extras
    }
    val habitatOptions = remember(availableHabitats, editingObservation?.id, selectedSurvey?.primaryHabitat) {
        val base = availableHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.habitats }
        val extras = listOfNotNull(editingObservation?.habitat, selectedSurvey?.primaryHabitat)
            .filter { it.isNotBlank() && it !in base }
            .distinct()
        base + extras
    }
    val microHabitatOptions = remember(availableMicroHabitats, editingObservation?.id) {
        val base = availableMicroHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.microHabitats }
        val existing = editingObservation?.microHabitat?.trim().orEmpty()
        if (existing.isNotEmpty() && existing !in base) base + existing else base
    }

    var surveyMenuExpanded by remember { mutableStateOf(false) }
    var speciesName by remember { mutableStateOf("") }
    var scientificName by remember { mutableStateOf("") }
    var taxonGroup by remember { mutableStateOf("鳥類") }
    var totalCount by remember { mutableIntStateOf(1) }
    var primaryBehavior by remember { mutableStateOf(behaviorOptions.first()) }
    var splitBehaviorMode by remember { mutableStateOf(false) }
    val behaviorMap = remember { mutableStateMapOf<String, Int>() }
    var habitat by remember { mutableStateOf(habitatOptions.first()) }
    var microHabitat by remember { mutableStateOf("") }
    var observedAtText by remember { mutableStateOf(currentTimeText) }
    var weather by remember { mutableStateOf("晴") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var elevationMeters by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var photoLocalPath by remember { mutableStateOf("") }
    var photoFileName by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var speciesError by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(behaviorOptions) {
        if (editingObservation == null && primaryBehavior !in behaviorOptions) {
            primaryBehavior = behaviorOptions.first()
        }
    }
    LaunchedEffect(habitatOptions) {
        if (editingObservation == null && habitat !in habitatOptions) {
            habitat = habitatOptions.first()
        }
    }

    // Hydrate form when switching edit mode or survey defaults
    LaunchedEffect(editingObservation?.id) {
        val obs = editingObservation
        if (obs != null) {
            speciesName = obs.speciesName
            scientificName = obs.scientificName
            taxonGroup = obs.taxonGroup.ifBlank { "鳥類" }
            totalCount = obs.totalCount.toInt().coerceAtLeast(1)
            primaryBehavior = obs.primaryBehavior.ifBlank { behaviorOptions.first() }
            behaviorMap.clear()
            obs.resolvedBehaviorCounts().forEach { (k, v) ->
                behaviorMap[k] = v.toInt()
            }
            splitBehaviorMode = behaviorMap.size > 1
            habitat = obs.habitat.ifBlank { habitatOptions.first() }
            microHabitat = obs.microHabitat
            observedAtText = obs.observedAtText.ifBlank { currentTimeText }
            weather = obs.weather.ifBlank { "晴" }
            latitude = obs.latitude
            longitude = obs.longitude
            elevationMeters = obs.elevationMeters
            notes = obs.notes
            photoLocalPath = obs.photoLocalPath
            photoFileName = obs.photoFileName
            showAdvanced = obs.latitude.isNotBlank() || obs.longitude.isNotBlank() || obs.elevationMeters.isNotBlank()
        } else {
            selectedSurvey?.let { s ->
                if (s.primaryHabitat.isNotBlank()) habitat = s.primaryHabitat
                if (s.weather.isNotBlank()) weather = s.weather
            }
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = PhotoStorage.copyUriToInternal(context, uri)
            if (saved != null) {
                photoLocalPath = saved.absolutePath
                photoFileName = saved.fileName
                onNotify("已附加照片：${saved.fileName}", false)
            } else {
                onNotify("無法讀取所選照片，請再試一次。", true)
            }
        }
    }

    // FileProvider-backed Camera Capture (no storage permission needed)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            val saved = PhotoStorage.copyFileToInternal(context, file)
            if (saved != null) {
                photoLocalPath = saved.absolutePath
                photoFileName = saved.fileName
                onNotify("已拍攝並附加現場照片", false)
            }
        } else {
            file?.delete()
        }
    }

    // Build species quick suggestions (user's history + Taiwan common presets)
    val suggestions = remember(pastObservations, speciesName, taxonGroup) {
        val history = pastObservations
            .distinctBy { it.speciesName }
            .map { Triple(it.speciesName, it.scientificName, it.taxonGroup) }
        val presets = EcoCatalog.commonSpecies
            .map { Triple(it.commonName, it.scientificName, it.taxonGroup) }
        val combined = (history + presets).distinctBy { it.first }
        if (speciesName.isBlank()) {
            combined.filter { it.third == taxonGroup }.take(8).ifEmpty { combined.take(8) }
        } else {
            combined.filter {
                it.first.contains(speciesName.trim(), ignoreCase = true) ||
                    it.second.contains(speciesName.trim(), ignoreCase = true)
            }.take(6)
        }
    }

    if (surveys.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            EcoEmptyState(
                title = "先建立調查專案即可開始記錄",
                subtitle = "每筆物種觀察會歸屬到一個調查專案，方便後續依樣線或日期統計與輸出 Excel。",
                buttonLabel = "建立調查專案",
                onAction = { showCreateSurveyDialog = true },
            )
        }
    } else {
        val allocatedSum = behaviorMap.values.sum()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionHeader(
                    title = if (editingObservation == null) "快速生態記錄" else "編輯觀察記錄",
                    subtitle = if (editingObservation == null) "點選即可快速完成物種、行為與棲地登記" else "修改完成後點選更新",
                    trailing = if (editingObservation != null) {
                        {
                            TextButton(onClick = onCancelEdit) {
                                Text("取消編輯")
                            }
                        }
                    } else null,
                )
            }

            // Survey Project Selector
            item {
                FormCard(title = "歸屬調查專案") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = surveyMenuExpanded,
                            onExpandedChange = { surveyMenuExpanded = it },
                            modifier = Modifier.weight(1f),
                        ) {
                            OutlinedTextField(
                                value = selectedSurvey?.title ?: "選擇專案",
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = surveyMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = surveyMenuExpanded,
                                onDismissRequest = { surveyMenuExpanded = false },
                            ) {
                                surveys.forEach { s ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(s.title, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    "${s.surveyDate} · ${s.primaryHabitat}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectSurvey(s.id)
                                            surveyMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { showCreateSurveyDialog = true },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                                .testTag("quick_log_new_survey_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "新增調查專案",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Taxon & Species
            item {
                FormCard(title = "1. 物種與分類") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        EcoCatalog.taxonGroups.forEach { t ->
                            FilterChip(
                                selected = taxonGroup == t,
                                onClick = { taxonGroup = t },
                                label = { Text(t, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = speciesName,
                        onValueChange = {
                            speciesName = it.take(80)
                            if (it.isNotBlank()) speciesError = false
                        },
                        label = { Text("物種名稱 *") },
                        placeholder = { Text("例如：台灣藍鵲、小白鷺") },
                        singleLine = true,
                        isError = speciesError && speciesName.isBlank(),
                        supportingText = if (speciesError && speciesName.isBlank()) {
                            { Text("請輸入物種名稱") }
                        } else null,
                        trailingIcon = if (speciesName.isNotEmpty()) {
                            {
                                IconButton(onClick = { speciesName = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "清除")
                                }
                            }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("species_name_input"),
                    )

                    if (suggestions.isNotEmpty()) {
                        Text(
                            text = "快速帶入常見 / 歷史物種",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            suggestions.forEach { (name, sci, tax) ->
                                AssistChip(
                                    onClick = {
                                        speciesName = name
                                        scientificName = sci
                                        taxonGroup = tax
                                        speciesError = false
                                    },
                                    label = { Text(name, style = MaterialTheme.typography.bodySmall) },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = scientificName,
                        onValueChange = { scientificName = it.take(100) },
                        label = { Text("學名（選填）") },
                        placeholder = { Text("例如：Urocissa caerulea") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Individual Count Stepper
            item {
                FormCard(title = "2. 觀察個體數量") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .clickable { totalCount = (totalCount - 1).coerceAtLeast(1) }
                                .testTag("count_decrement_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Remove, contentDescription = "減少數量")
                            }
                        }

                        OutlinedTextField(
                            value = totalCount.toString(),
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.toIntOrNull()
                                if (parsed != null) totalCount = parsed.coerceIn(1, 100000)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                            label = { Text("數量（隻/株）") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("count_input"),
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .clickable { totalCount = (totalCount + 1).coerceAtMost(100000) }
                                .testTag("count_increment_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "增加數量",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 5, 10, 20).forEach { delta ->
                            AssistChip(
                                onClick = { totalCount = (totalCount + delta).coerceAtMost(100000) },
                                label = { Text("+$delta", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            // Individual Behavior Breakdown
            item {
                FormCard(
                    title = "3. 個體行為統計",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "拆解多行為",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = splitBehaviorMode,
                                onCheckedChange = { enabled ->
                                    splitBehaviorMode = enabled
                                    if (enabled && behaviorMap.isEmpty()) {
                                        behaviorMap[primaryBehavior] = totalCount
                                    }
                                },
                                modifier = Modifier.testTag("split_behavior_switch"),
                            )
                        }
                    },
                ) {
                    if (!splitBehaviorMode) {
                        Text(
                            text = "全部 $totalCount 隻/株歸類為以下主要行為：",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            behaviorOptions.forEach { beh ->
                                FilterChip(
                                    selected = primaryBehavior == beh,
                                    onClick = { primaryBehavior = beh },
                                    label = { Text(beh, style = MaterialTheme.typography.bodySmall) },
                                )
                            }
                        }
                    } else {
                        val matchesTotal = allocatedSum == totalCount
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (matchesTotal) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (matchesTotal) "已分配 $allocatedSum / $totalCount（數量吻合）"
                                    else "已分配 $allocatedSum / $totalCount（儲存時會自動對齊總數）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (matchesTotal) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                if (matchesTotal) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            behaviorOptions.forEach { beh ->
                                val c = behaviorMap[beh] ?: 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (c > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = beh,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (c > 0) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val next = (c - 1).coerceAtLeast(0)
                                                if (next == 0) behaviorMap.remove(beh) else behaviorMap[beh] = next
                                            },
                                        ) {
                                            Icon(Icons.Outlined.Remove, contentDescription = "減少 $beh", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = c.toString(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (c > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(26.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                behaviorMap[beh] = c + 1
                                                val top = behaviorMap.maxByOrNull { it.value }?.key
                                                if (top != null) primaryBehavior = top
                                            },
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = "增加 $beh", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Habitat Environment
            item {
                FormCard(title = "4. 棲息之棲地環境") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        habitatOptions.forEach { hab ->
                            FilterChip(
                                selected = habitat == hab,
                                onClick = { habitat = hab },
                                label = { Text(hab, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                    Text(
                        text = "微棲地細節（選填）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        microHabitatOptions.forEach { mh ->
                            FilterChip(
                                selected = microHabitat == mh,
                                onClick = { microHabitat = if (microHabitat == mh) "" else mh },
                                label = { Text(mh, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                }
            }

            // Photo Attachment
            item {
                FormCard(title = "5. 現場照片附件（選填）") {
                    if (photoLocalPath.isNotBlank() && PhotoStorage.existingFile(photoLocalPath) != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        ) {
                            AsyncImage(
                                model = File(photoLocalPath),
                                contentDescription = "已附加的生態觀察照片",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = {
                                    photoLocalPath = ""
                                    photoFileName = ""
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "移除照片")
                            }
                            FieldBadge(
                                text = photoFileName,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_photo_button"),
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("從相簿選取", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val (uri, file) = PhotoStorage.createCameraOutputUri(context)
                                pendingCameraFile = file
                                runCatching { cameraLauncher.launch(uri) }
                                    .onFailure {
                                        pendingCameraFile?.delete()
                                        pendingCameraFile = null
                                        onNotify("此裝置目前無法開啟相機，請改用相簿選取。", true)
                                    }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("take_photo_button"),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即拍照", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(
                        text = "照片安全儲存在本機應用程式空間，匯出 Excel 時會同步附上檔名參照。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Optional Environment & Notes
            item {
                FormCard(
                    title = "時間、天氣與備註",
                    trailing = {
                        TextButton(onClick = { showAdvanced = !showAdvanced }) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (showAdvanced) "隱藏座標" else "座標 / 海拔")
                        }
                    },
                ) {
                    OutlinedTextField(
                        value = observedAtText,
                        onValueChange = { observedAtText = it.take(30) },
                        label = { Text("觀察時間") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EcoCatalog.weathers.forEach { w ->
                            FilterChip(
                                selected = weather == w,
                                onClick = { weather = w },
                                label = { Text(w, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latitude,
                                    onValueChange = { latitude = it.take(30) },
                                    label = { Text("緯度") },
                                    placeholder = { Text("25.1842") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = longitude,
                                    onValueChange = { longitude = it.take(30) },
                                    label = { Text("經度") },
                                    placeholder = { Text("121.5221") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedTextField(
                                value = elevationMeters,
                                onValueChange = { elevationMeters = it.take(20) },
                                label = { Text("海拔高度 (m)") },
                                placeholder = { Text("例如：820") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(1000) },
                        label = { Text("觀察備註") },
                        placeholder = { Text("記錄雌雄比例、鳴叫特徵、植被類型等") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Primary Submit CTA
            item {
                Button(
                    onClick = {
                        val survey = selectedSurvey
                        if (survey == null) {
                            onNotify("請先建立或選擇調查專案。", true)
                            return@Button
                        }
                        if (speciesName.trim().isEmpty()) {
                            speciesError = true
                            onNotify("請輸入物種名稱。", true)
                            return@Button
                        }
                        val resolvedBehaviorCounts: Map<String, Int> = if (splitBehaviorMode && behaviorMap.isNotEmpty()) {
                            behaviorMap.filterValues { it > 0 }.toMap()
                        } else {
                            mapOf(primaryBehavior to totalCount)
                        }
                        val effectiveTotal = if (splitBehaviorMode && resolvedBehaviorCounts.isNotEmpty()) {
                            resolvedBehaviorCounts.values.sum().coerceAtLeast(1)
                        } else totalCount
                        val effectivePrimary = resolvedBehaviorCounts.maxByOrNull { it.value }?.key ?: primaryBehavior

                        onSaveObservation(
                            editingObservation?.id,
                            survey.id,
                            survey.title,
                            speciesName.trim(),
                            scientificName.trim(),
                            taxonGroup,
                            effectiveTotal,
                            effectivePrimary,
                            resolvedBehaviorCounts,
                            habitat,
                            microHabitat,
                            observedAtText.ifBlank { currentTimeText },
                            weather,
                            latitude,
                            longitude,
                            elevationMeters,
                            notes,
                            photoLocalPath,
                            photoFileName,
                        )
                        if (editingObservation == null) {
                            // Clear species/photo fields for lightning-fast next entry while keeping survey/habitat/weather
                            speciesName = ""
                            scientificName = ""
                            totalCount = 1
                            behaviorMap.clear()
                            splitBehaviorMode = false
                            notes = ""
                            photoLocalPath = ""
                            photoFileName = ""
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_observation_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("儲存中…")
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (editingObservation == null) "儲存觀察記錄" else "更新觀察記錄",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showCreateSurveyDialog) {
        SurveyFormDialog(
            initialSurvey = null,
            availableHabitats = habitatOptions,
            isSaving = isSaving,
            onDismiss = { showCreateSurveyDialog = false },
            onConfirm = { title, location, date, w, hab, n ->
                onCreateSurveyInline(title, location, date, w, hab, n)
                showCreateSurveyDialog = false
            },
        )
    }
}

@Composable
private fun FormCard(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                trailing?.invoke()
            }
            content()
        }
    }
}
