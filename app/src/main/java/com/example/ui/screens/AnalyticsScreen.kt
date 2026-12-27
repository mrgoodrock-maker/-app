package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChartType
import com.example.data.DiversityMetric
import com.example.data.EcoAnalytics
import com.example.data.ExcelColumnOption
import com.example.data.ExcelExportConfig
import com.example.data.ExcelExporter
import com.example.data.ExcelSheetOption
import com.example.data.Observation
import com.example.data.QuickLogField
import com.example.data.SurveyProject
import com.example.ui.components.ChartTypeSelectorRow
import com.example.ui.components.CustomizableStatChart
import com.example.ui.components.EcoChartPalette
import com.example.ui.components.EcoEmptyState
import com.example.ui.components.HorizontalBarRow
import com.example.ui.components.KpiTile
import com.example.ui.components.RarefactionCurveChart
import com.example.ui.components.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    surveys: List<SurveyProject>,
    observations: List<Observation>,
    initialSurveyId: String?,
    selectedMetrics: Set<DiversityMetric>,
    onUpdateSelectedMetrics: (Set<DiversityMetric>) -> Unit,
    onStartQuickLog: () -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSurveyId by remember(initialSurveyId) { mutableStateOf(initialSurveyId) }
    var matrixTab by remember { mutableStateOf(0) } // 0 = 行為矩陣, 1 = 棲地矩陣
    var behaviorChartType by remember { mutableStateOf(ChartType.PIE) }
    var speciesChartType by remember { mutableStateOf(ChartType.BAR) }
    var habitatChartType by remember { mutableStateOf(ChartType.BAR) }

    // Customizable Excel export state
    var showExportConfig by remember { mutableStateOf(false) }
    var selectedSheets by remember { mutableStateOf(ExcelSheetOption.entries.toSet()) }
    var selectedColumns by remember { mutableStateOf(ExcelColumnOption.entries.toSet()) }

    val activeMetrics = selectedMetrics.ifEmpty { DiversityMetric.defaultSelection }

    val scopedSurveys = remember(surveys, selectedSurveyId) {
        if (selectedSurveyId == null) surveys else surveys.filter { it.id == selectedSurveyId }
    }
    val singleEnabledFields = remember(scopedSurveys) {
        if (scopedSurveys.size == 1) scopedSurveys.first().effectiveLogFields() else QuickLogField.entries.toSet()
    }
    val hasBehaviorField = QuickLogField.BEHAVIOR in singleEnabledFields
    val hasHabitatField = QuickLogField.HABITAT in singleEnabledFields
    val exportConfig = remember(selectedSheets, selectedColumns, activeMetrics, scopedSurveys) {
        ExcelExporter.filterConfigForSurvey(
            ExcelExportConfig(
                selectedSheets = selectedSheets,
                selectedColumns = selectedColumns,
                selectedMetrics = activeMetrics,
            ),
            scopedSurveys,
        )
    }
    val scopedObservations = remember(observations, selectedSurveyId) {
        if (selectedSurveyId == null) observations else observations.filter { it.surveyId == selectedSurveyId }
    }
    val scopeTitle = remember(scopedSurveys, selectedSurveyId) {
        if (selectedSurveyId == null) "全部調查專案"
        else scopedSurveys.firstOrNull()?.title ?: "單一調查"
    }
    val summary = remember(scopedObservations) { EcoAnalytics.analyze(scopedObservations) }

    val saveExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ExcelExporter.writeXlsxToStream(
                                out,
                                scopeTitle,
                                scopedSurveys,
                                scopedObservations,
                                exportConfig,
                            )
                        } ?: error("無法開啟目標檔案")
                    }
                }
                res.onSuccess {
                    onNotify("已成功匯出 ${selectedSheets.size} 個工作表 Excel 報告 (.xlsx)", false)
                }.onFailure { err ->
                    onNotify("匯出失敗：${err.localizedMessage ?: "未知錯誤"}", true)
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ExcelExporter.writeCsvToStream(
                                out,
                                scopedSurveys,
                                scopedObservations,
                                selectedColumns,
                            )
                        } ?: error("無法開啟目標檔案")
                    }
                }
                res.onSuccess {
                    onNotify("已匯出 ${selectedColumns.size} 欄 UTF-8 CSV 檔案", false)
                }.onFailure { err ->
                    onNotify("匯出 CSV 失敗：${err.localizedMessage ?: "未知錯誤"}", true)
                }
            }
        }
    }

    // Build dynamic KPI card list for selected numeric diversity metrics
    val metricTiles = remember(summary, activeMetrics) {
        buildList {
            if (DiversityMetric.RICHNESS in activeMetrics) {
                add(Triple("物種豐富度 S", summary.speciesRichness.toString(), 0))
                add(Triple("總個體數 N", summary.totalIndividuals.toString(), 1))
            }
            if (DiversityMetric.SHANNON in activeMetrics) {
                add(Triple("香農指數 H'", "%.3f".format(summary.shannonIndex), 0))
            }
            if (DiversityMetric.SIMPSON in activeMetrics) {
                add(Triple("辛普森 1-D", "%.3f".format(summary.simpsonDiversity), 2))
            }
            if (DiversityMetric.SIMPSON_DOMINANCE in activeMetrics) {
                add(Triple("辛普森優勢度 D", "%.3f".format(summary.simpsonDominance), 1))
            }
            if (DiversityMetric.EVENNESS in activeMetrics) {
                add(Triple("均勻度 J'", "%.3f".format(summary.evennessIndex), 0))
            }
            if (DiversityMetric.MARGALEF in activeMetrics) {
                add(Triple("瑪格利夫 D_Mg", "%.3f".format(summary.margalefIndex), 2))
            }
            if (DiversityMetric.BERGER_PARKER in activeMetrics) {
                add(Triple("伯格-帕克 d", "%.3f".format(summary.bergerParkerIndex), 1))
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "統計分析與 Excel 匯出",
                subtitle = "範圍：$scopeTitle（${scopedObservations.size} 筆記錄）",
            )
        }

        if (surveys.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedSurveyId == null,
                        onClick = { selectedSurveyId = null },
                        label = { Text("全部調查") },
                    )
                    surveys.forEach { s ->
                        FilterChip(
                            selected = selectedSurveyId == s.id,
                            onClick = { selectedSurveyId = s.id },
                            label = { Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
        }

        if (scopedObservations.isEmpty()) {
            item {
                EcoEmptyState(
                    title = "尚無可供分析的調查資料",
                    subtitle = "新增幾筆物種觀察後，這裡會自動計算多樣性指數、稀釋曲線、行為與棲地比例並支援客製化匯出 Excel。",
                    buttonLabel = "前往新增記錄",
                    onAction = onStartQuickLog,
                )
            }
        } else {
            // Export Action Card + Customizable Sheets/Columns
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.TableChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "輸出 Excel 分析活頁簿 (.xlsx)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = "目前將輸出 ${exportConfig.selectedSheets.size} 個工作表、${activeMetrics.size} 項分析指標與 ${exportConfig.selectedColumns.size} 個原始記錄欄位。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f),
                        )
                        if (scopedSurveys.size == 1 && singleEnabledFields.size < QuickLogField.entries.size) {
                            Text(
                                text = "※ 已自動排除此專案停用的快速記錄欄位，不納入統計與匯出。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        // Toggle for custom Excel export options
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showExportConfig = !showExportConfig }
                                .testTag("toggle_export_config"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "自訂 Excel 匯出內容",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Icon(
                                    if (showExportConfig) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (showExportConfig) "收合匯出選項" else "展開匯出選項",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        AnimatedVisibility(visible = showExportConfig) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "1. 選擇工作表（至少 1 個）",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        TextButton(
                                            onClick = { selectedSheets = ExcelSheetOption.entries.toSet() },
                                        ) {
                                            Text("全選")
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        ExcelSheetOption.entries.forEach { sheet ->
                                            val checked = sheet in selectedSheets
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clickable {
                                                        selectedSheets = if (checked) {
                                                            if (selectedSheets.size > 1) selectedSheets - sheet else {
                                                                onNotify("至少須保留 1 個工作表", true)
                                                                selectedSheets
                                                            }
                                                        } else {
                                                            selectedSheets + sheet
                                                        }
                                                    },
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = null,
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = sheet.label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "2. 原始記錄 / CSV 欄位（至少 1 欄）",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        TextButton(
                                            onClick = { selectedColumns = ExcelColumnOption.entries.toSet() },
                                        ) {
                                            Text("全選")
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        ExcelColumnOption.entries.forEach { col ->
                                            val selected = col in selectedColumns
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    selectedColumns = if (selected) {
                                                        if (selectedColumns.size > 1) selectedColumns - col else {
                                                            onNotify("至少須保留 1 個輸出欄位", true)
                                                            selectedColumns
                                                        }
                                                    } else {
                                                        selectedColumns + col
                                                    }
                                                },
                                                label = { Text(col.label, style = MaterialTheme.typography.bodySmall) },
                                            )
                                        }
                                    }
                                    Text(
                                        text = "註：工作表「調查總表」中的多樣性指數將同步依據下方多選的指標輸出。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    saveExcelLauncher.launch(ExcelExporter.defaultExcelFileName(scopeTitle))
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("export_excel_button"),
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("儲存 Excel")
                            }
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        val intentRes = withContext(Dispatchers.IO) {
                                            runCatching {
                                                ExcelExporter.createShareExcelIntent(
                                                    context,
                                                    scopeTitle,
                                                    scopedSurveys,
                                                    scopedObservations,
                                                    exportConfig,
                                                )
                                            }
                                        }
                                        intentRes.onSuccess { shareIntent ->
                                            context.startActivity(Intent.createChooser(shareIntent, "分享生態調查 Excel 報告"))
                                        }.onFailure { err ->
                                            onNotify("無法分享檔案：${err.localizedMessage ?: "未知錯誤"}", true)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_excel_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("分享")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                saveCsvLauncher.launch(ExcelExporter.defaultCsvFileName(scopeTitle))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("另存 CSV 原始檔（依勾選欄位）")
                        }
                    }
                }
            }

            // Multi-select Diversity Index Chooser
            item {
                AnalyticsCard(
                    title = "多樣性指數分析類型（可多選）",
                    subtitle = "已選擇 ${activeMetrics.size} / ${DiversityMetric.entries.size} 項，選擇將自動同步至雲端帳號",
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        DiversityMetric.entries.forEach { metric ->
                            val selected = metric in activeMetrics
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        if (activeMetrics.size > 1) activeMetrics - metric else {
                                            onNotify("至少須選擇 1 項分析指標", true)
                                            activeMetrics
                                        }
                                    } else {
                                        activeMetrics + metric
                                    }
                                    if (next != activeMetrics) {
                                        onUpdateSelectedMetrics(next)
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${metric.label.substringBefore(" /").substringBefore("指數")} (${metric.symbol})",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                },
                                modifier = Modifier.testTag("metric_chip_${metric.name.lowercase()}"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { onUpdateSelectedMetrics(DiversityMetric.entries.toSet()) },
                            enabled = activeMetrics.size < DiversityMetric.entries.size,
                        ) {
                            Text("全選所有指標")
                        }
                    }
                }
            }

            // Dynamic Diversity Metrics Grid (renders only selected numeric metrics)
            if (metricTiles.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        metricTiles.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { (label, value, accentIdx) ->
                                    val accent = when (accentIdx) {
                                        1 -> MaterialTheme.colorScheme.secondary
                                        2 -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    KpiTile(
                                        label = label,
                                        value = value,
                                        accentColor = accent,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Rarefaction Curve Card (when selected)
            if (DiversityMetric.RAREFACTION in activeMetrics) {
                item {
                    AnalyticsCard(
                        title = "物種稀釋曲線（Rarefaction Curve）",
                        subtitle = "Hurlbert (1971) 預期物種數 E[Sₙ]：曲線趨平代表抽樣趨近完整",
                    ) {
                        RarefactionCurveChart(
                            points = summary.rarefactionCurve,
                            totalSpecies = summary.speciesRichness,
                            totalIndividuals = summary.totalIndividuals,
                            modifier = Modifier.testTag("rarefaction_curve_chart"),
                        )
                    }
                }
            }

            // Behavior Chart (hidden if project disables BEHAVIOR field)
            if (hasBehaviorField) {
                item {
                    AnalyticsCard(
                        title = "個體行為分佈",
                        subtitle = "可自由切換條狀圖、折線圖或圓餅圖",
                    ) {
                        ChartTypeSelectorRow(
                            selectedType = behaviorChartType,
                            onSelect = { behaviorChartType = it },
                        )
                        CustomizableStatChart(
                            stats = summary.behaviorStats,
                            chartType = behaviorChartType,
                            totalLabel = "行為人次",
                            totalValue = summary.behaviorStats.sumOf { it.count }.toString(),
                        )
                    }
                }
            }

            // Species Abundance Chart
            item {
                AnalyticsCard(
                    title = "物種數量排行（相對豐度）",
                    subtitle = "共記錄 ${summary.speciesRichness} 種，含 ${summary.photoCount} 筆照片記錄",
                ) {
                    ChartTypeSelectorRow(
                        selectedType = speciesChartType,
                        onSelect = { speciesChartType = it },
                    )
                    CustomizableStatChart(
                        stats = summary.topSpecies.take(10),
                        chartType = speciesChartType,
                        totalLabel = "總個體數",
                        totalValue = summary.totalIndividuals.toString(),
                    )
                }
            }

            // Habitat Utilization Chart (hidden if project disables HABITAT field)
            if (hasHabitatField) {
                item {
                    AnalyticsCard(
                        title = "棲地環境利用統計",
                        subtitle = "各棲地的個體數量與出現物種豐富度",
                    ) {
                        ChartTypeSelectorRow(
                            selectedType = habitatChartType,
                            onSelect = { habitatChartType = it },
                        )
                        CustomizableStatChart(
                            stats = summary.habitatStats,
                            chartType = habitatChartType,
                            totalLabel = "棲地總數",
                            totalValue = summary.habitatStats.size.toString(),
                        )
                    }
                }
            }

            // Cross-Tab Matrix Preview (only for enabled fields)
            if (hasBehaviorField || hasHabitatField) {
                item {
                    AnalyticsCard(
                        title = "物種交叉統計矩陣預覽",
                        subtitle = "完整數據將一併匯出至 Excel 工作表",
                    ) {
                        val effectiveMatrixTab = when {
                            hasBehaviorField && !hasHabitatField -> 0
                            !hasBehaviorField && hasHabitatField -> 1
                            else -> matrixTab
                        }
                        if (hasBehaviorField && hasHabitatField) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = effectiveMatrixTab == 0,
                                    onClick = { matrixTab = 0 },
                                    label = { Text("物種 × 行為") },
                                )
                                FilterChip(
                                    selected = effectiveMatrixTab == 1,
                                    onClick = { matrixTab = 1 },
                                    label = { Text("物種 × 棲地") },
                                )
                            }
                        }
                        val cols = if (effectiveMatrixTab == 0) summary.behaviorKeys.take(6) else summary.habitatKeys.take(6)
                        val matrix = if (effectiveMatrixTab == 0) summary.speciesByBehavior else summary.speciesByHabitat

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "物種",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(100.dp),
                                )
                                cols.forEach { c ->
                                    Text(
                                        text = c.take(4),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.width(58.dp),
                                    )
                                }
                            }
                            summary.topSpecies.take(12).forEach { sp ->
                                val rowData = matrix[sp.label].orEmpty()
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = sp.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(100.dp),
                                    )
                                    cols.forEach { c ->
                                        val v = rowData[c] ?: 0L
                                        Text(
                                            text = if (v > 0L) v.toString() else "–",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (v > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            fontWeight = if (v > 0L) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.width(58.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsCard(
    title: String,
    subtitle: String? = null,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}
