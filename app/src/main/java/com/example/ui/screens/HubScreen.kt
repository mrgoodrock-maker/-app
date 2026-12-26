package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.EcoAnalytics
import com.example.data.EcoCatalog
import com.example.data.EnvironmentalRecord
import com.example.data.Observation
import com.example.data.SurveyProject
import com.example.ui.DataUiState
import com.example.ui.components.EcoEmptyState
import com.example.ui.components.FieldBadge
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SurveyFormDialog

@Composable
fun HubScreen(
    userDisplayName: String,
    userEmail: String,
    surveysState: DataUiState<List<SurveyProject>>,
    observationsState: DataUiState<List<Observation>>,
    envRecords: List<EnvironmentalRecord> = emptyList(),
    availableHabitats: List<String> = EcoCatalog.habitats,
    availableMorphometrics: List<String> = EcoCatalog.morphometrics,
    appLanguage: String = "zh-TW",
    isSaving: Boolean,
    onCreateSurvey: (String, String, String, String, String, String, List<String>, List<String>) -> Unit,
    onUpdateSurvey: (String, String, String, String, String, String, String, List<String>, List<String>) -> Unit,
    onDeleteSurvey: (SurveyProject, List<Observation>, List<EnvironmentalRecord>) -> Unit,
    onQuickLog: (String) -> Unit,
    onOpenAnalytics: (String?) -> Unit,
    onOpenSettings: () -> Unit = {},
    onSignOut: () -> Unit,
    showCreateDialogExternal: Boolean,
    onDismissCreateDialog: () -> Unit,
) {
    val context = LocalContext.current
    val isEn = appLanguage == "en"
    var editingSurvey by remember { mutableStateOf<SurveyProject?>(null) }
    var deletingSurvey by remember { mutableStateOf<SurveyProject?>(null) }
    var showAccountMenu by remember { mutableStateOf(false) }

    val surveys = (surveysState as? DataUiState.Success)?.data.orEmpty()
    val observations = (observationsState as? DataUiState.Success)?.data.orEmpty()
    val summary = remember(observations) { EcoAnalytics.analyze(observations) }
    val obsBySurvey = remember(observations) { observations.groupBy { it.surveyId } }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_survey_banner)
    } else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Wetland Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.primary,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_survey_banner,
                        contentDescription = "濕地與溪流生態調查環境橫幅",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF102A20).copy(alpha = 0.88f),
                                        Color(0xFF173D2F).copy(alpha = 0.62f),
                                        Color(0xFF173D2F).copy(alpha = 0.18f),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.18f),
                                ) {
                                    Text(
                                        text = "生態誌",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = "田野調查記錄",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showAccountMenu = true },
                                    modifier = Modifier.testTag("account_menu_button"),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.22f),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = userDisplayName.take(1).uppercase().ifBlank { "U" },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false },
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        Text(
                                            text = userDisplayName.ifBlank { "生態調查員" },
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        if (userEmail.isNotBlank()) {
                                            Text(
                                                text = userEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "版本 v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("設定與更新日誌") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Settings, contentDescription = null)
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            onOpenSettings()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("登出帳號") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            onSignOut()
                                        },
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isEn) "Hello, ${userDisplayName.ifBlank { "Surveyor" }}"
                                else "你好，${userDisplayName.ifBlank { "調查員" }}",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (summary.totalRecords == 0) {
                                    if (isEn) "Create your first survey to start logging" else "建立第一個樣線專案，開始記錄今日物種"
                                } else {
                                    if (isEn) "${summary.speciesRichness} species · ${summary.totalIndividuals} individuals"
                                    else "累計 ${summary.speciesRichness} 種、共 ${summary.totalIndividuals} 隻/株個體記錄"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                        }
                    }
                }
            }
        }

        // KPI Summary Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KpiTile(
                    label = "調查專案",
                    value = surveys.size.toString(),
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                KpiTile(
                    label = "物種數 S",
                    value = summary.speciesRichness.toString(),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                KpiTile(
                    label = "個體總數",
                    value = summary.totalIndividuals.toString(),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Quick Diversity Glance Card (when observations exist)
        if (observations.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAnalytics(null) }
                        .testTag("diversity_summary_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "整體多樣性與統計分析",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "H' = ${"%.2f".format(summary.shannonIndex)}  ·  1-D = ${"%.2f".format(summary.simpsonDiversity)}  ·  ${summary.behaviorStats.size} 種行為  ·  ${summary.habitatStats.size} 種棲地",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.BarChart,
                                    contentDescription = "查看分析",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Surveys Section Header
        item {
            SectionHeader(
                title = "調查專案",
                subtitle = "選擇專案即可快速新增物種觀察或輸出報表",
                trailing = {
                    if (surveys.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { editingSurvey = SurveyProject(id = "__NEW__") },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("new_survey_header_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("新調查")
                        }
                    }
                },
            )
        }

        when (surveysState) {
            is DataUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = surveysState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            is DataUiState.Success -> {
                if (surveys.isEmpty()) {
                    item {
                        EcoEmptyState(
                            title = "尚未建立生態調查專案",
                            subtitle = "先建立一個樣點或樣線調查（例如「陽明山二子坪春季鳥調」），之後就能快速記錄物種、行為、棲地與照片。",
                            buttonLabel = "建立第一個調查",
                            onAction = { editingSurvey = SurveyProject(id = "__NEW__") },
                        )
                    }
                } else {
                    items(surveys, key = { it.id }) { survey ->
                        val surveyObs = obsBySurvey[survey.id].orEmpty()
                        val speciesCount = remember(surveyObs) { surveyObs.map { it.speciesName }.distinct().size }
                        val indCount = remember(surveyObs) { surveyObs.sumOf { it.totalCount } }

                        SurveyProjectCard(
                            survey = survey,
                            recordCount = surveyObs.size,
                            speciesCount = speciesCount,
                            individualCount = indCount,
                            onQuickLog = { onQuickLog(survey.id) },
                            onAnalyze = { onOpenAnalytics(survey.id) },
                            onEdit = { editingSurvey = survey },
                            onDelete = { deletingSurvey = survey },
                        )
                    }
                }
            }
        }
        // Developer Info Footer Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("developer_info_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isEn) "Developer: Shih-Chun Huang (黃適群)" else "開發者：黃適群",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "mr.goodrock@gmail.com · v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:mr.goodrock@gmail.com")
                                putExtra(Intent.EXTRA_SUBJECT, "生態誌 v${BuildConfig.VERSION_NAME} 意見回饋")
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("developer_contact_email_button"),
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = "聯絡開發者 Email", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEn) "Email" else "聯絡")
                    }
                }
            }
        }
    }

    if (showCreateDialogExternal || editingSurvey?.id == "__NEW__") {
        SurveyFormDialog(
            initialSurvey = null,
            availableHabitats = availableHabitats,
            availableMorphometrics = availableMorphometrics,
            isSaving = isSaving,
            onDismiss = {
                editingSurvey = null
                onDismissCreateDialog()
            },
            onConfirm = { title, location, date, weather, habitat, notes, fields, morphs ->
                onCreateSurvey(title, location, date, weather, habitat, notes, fields, morphs)
                editingSurvey = null
                onDismissCreateDialog()
            },
        )
    } else if (editingSurvey != null) {
        val target = editingSurvey!!
        SurveyFormDialog(
            initialSurvey = target,
            availableHabitats = availableHabitats,
            availableMorphometrics = availableMorphometrics,
            isSaving = isSaving,
            onDismiss = { editingSurvey = null },
            onConfirm = { title, location, date, weather, habitat, notes, fields, morphs ->
                onUpdateSurvey(target.id, title, location, date, weather, habitat, notes, fields, morphs)
                editingSurvey = null
            },
        )
    }

    if (deletingSurvey != null) {
        val target = deletingSurvey!!
        val childCount = obsBySurvey[target.id]?.size ?: 0
        AlertDialog(
            onDismissRequest = { deletingSurvey = null },
            title = { Text("刪除調查專案？") },
            text = {
                Text("確定要刪除「${target.title}」嗎？這將同步移除其下的 $childCount 筆物種觀察記錄與關聯環境資料，無法復原。")
            },
            dismissButton = {
                TextButton(onClick = { deletingSurvey = null }) { Text("取消") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSurvey(target, observations, envRecords)
                        deletingSurvey = null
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
private fun SurveyProjectCard(
    survey: SurveyProject,
    recordCount: Int,
    speciesCount: Int,
    individualCount: Long,
    onQuickLog: () -> Unit,
    onAnalyze: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("survey_card_${survey.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldBadge(
                            text = survey.primaryHabitat.ifBlank { "未分類棲地" },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (survey.weather.isNotBlank()) {
                            FieldBadge(
                                text = survey.weather,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = survey.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = "調查選單",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("編輯專案") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("刪除專案", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = survey.surveyDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (survey.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.Place,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = survey.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiniMetric("記錄筆數", "$recordCount 筆")
                    MiniMetric("物種數", "$speciesCount 種")
                    MiniMetric("個體總數", "$individualCount 隻/株")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onQuickLog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("survey_quick_log_${survey.id}"),
                ) {
                    Icon(Icons.Outlined.Forest, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("新增記錄")
                }
                FilledTonalButton(
                    onClick = onAnalyze,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("survey_analyze_${survey.id}"),
                ) {
                    Icon(Icons.Outlined.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("分析匯出")
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
