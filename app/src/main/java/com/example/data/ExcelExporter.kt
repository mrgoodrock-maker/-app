package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OOXML (.xlsx) workbook generator with zero heavy external dependencies.
 * Supports customizable sheets, selected diversity indices, rarefaction curve table, and raw columns.
 */
object ExcelExporter {

    private sealed class CellValue {
        data class Text(val value: String, val style: Int = 0) : CellValue()
        data class Num(val value: Double, val style: Int = 0) : CellValue()
    }

    private data class SheetData(
        val name: String,
        val colWidths: List<Double>,
        val rows: List<List<CellValue>>,
    )

    fun defaultExcelFileName(scopeLabel: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val safe = scopeLabel.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(24).ifBlank { "生態調查" }
        return "${safe}_${stamp}.xlsx"
    }

    fun defaultCsvFileName(scopeLabel: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val safe = scopeLabel.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(24).ifBlank { "生態調查" }
        return "${safe}_${stamp}.csv"
    }

    fun filterConfigForSurvey(
        config: ExcelExportConfig,
        surveys: List<SurveyProject>,
    ): ExcelExportConfig {
        if (surveys.size != 1) return config
        val enabled = surveys.first().effectiveLogFields()
        val allowedCols = config.selectedColumns.filter { col ->
            when (col) {
                ExcelColumnOption.TAXON, ExcelColumnOption.SPECIES_NAME, ExcelColumnOption.SCIENTIFIC_NAME ->
                    QuickLogField.TAXON_SPECIES in enabled
                ExcelColumnOption.TOTAL_COUNT ->
                    QuickLogField.COUNT in enabled
                ExcelColumnOption.PRIMARY_BEHAVIOR, ExcelColumnOption.BEHAVIOR_DETAIL ->
                    QuickLogField.BEHAVIOR in enabled
                ExcelColumnOption.HABITAT ->
                    QuickLogField.HABITAT in enabled
                ExcelColumnOption.MICRO_HABITAT ->
                    QuickLogField.MICRO_HABITAT in enabled
                ExcelColumnOption.OBSERVED_AT, ExcelColumnOption.WEATHER ->
                    QuickLogField.TIME_WEATHER in enabled
                ExcelColumnOption.COORDINATES, ExcelColumnOption.ELEVATION ->
                    QuickLogField.COORDINATES in enabled
                ExcelColumnOption.MORPHOMETRICS ->
                    QuickLogField.MORPHOMETRICS in enabled
                ExcelColumnOption.PHOTO_FILE ->
                    QuickLogField.PHOTO in enabled
                ExcelColumnOption.NOTES ->
                    QuickLogField.NOTES in enabled
                ExcelColumnOption.SURVEY_TITLE, ExcelColumnOption.LOCATION, ExcelColumnOption.OBSERVER -> true
            }
        }.toSet()
        val allowedSheets = config.selectedSheets.filter { sheet ->
            when (sheet) {
                ExcelSheetOption.SPECIES_BEHAVIOR -> QuickLogField.BEHAVIOR in enabled
                ExcelSheetOption.SPECIES_HABITAT -> QuickLogField.HABITAT in enabled
                else -> true
            }
        }.toSet()
        return config.copy(
            selectedSheets = allowedSheets.ifEmpty { setOf(ExcelSheetOption.SUMMARY) },
            selectedColumns = allowedCols.ifEmpty { setOf(ExcelColumnOption.SPECIES_NAME) },
        )
    }

    fun writeXlsxToStream(
        outputStream: OutputStream,
        scopeTitle: String,
        surveys: List<SurveyProject>,
        observations: List<Observation>,
        config: ExcelExportConfig = ExcelExportConfig(),
    ) {
        val effectiveConfig = filterConfigForSurvey(config, surveys)
        val summary = EcoAnalytics.analyze(observations)
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val surveyMap = surveys.associateBy { it.id }

        val activeSheets = effectiveConfig.selectedSheets.ifEmpty { setOf(ExcelSheetOption.SUMMARY) }
        val activeMetrics = effectiveConfig.selectedMetrics.ifEmpty { DiversityMetric.defaultSelection }
        val activeColumns = effectiveConfig.selectedColumns.ifEmpty {
            setOf(ExcelColumnOption.SPECIES_NAME, ExcelColumnOption.TOTAL_COUNT)
        }
        val singleEnabled = if (surveys.size == 1) surveys.first().effectiveLogFields() else QuickLogField.entries.toSet()

        val sheets = mutableListOf<SheetData>()

        // Sheet 1: 調查總表與多樣性指數
        if (ExcelSheetOption.SUMMARY in activeSheets) {
            val summaryRows = mutableListOf<List<CellValue>>(
                listOf(CellValue.Text("生態調查統計摘要報告", 1), CellValue.Text(scopeTitle, 1)),
                listOf(CellValue.Text("匯出時間", 2), CellValue.Text(exportedAt)),
                listOf(CellValue.Text("包含調查專案數", 2), CellValue.Num(surveys.size.toDouble())),
                listOf(CellValue.Text("觀察記錄筆數", 2), CellValue.Num(summary.totalRecords.toDouble())),
                listOf(CellValue.Text("含照片記錄筆數", 2), CellValue.Num(summary.photoCount.toDouble())),
            )
            if (DiversityMetric.RICHNESS in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("物種豐富度 (S)", 2), CellValue.Num(summary.speciesRichness.toDouble())))
                summaryRows.add(listOf(CellValue.Text("總個體數 (N)", 2), CellValue.Num(summary.totalIndividuals.toDouble())))
            }
            if (DiversityMetric.SHANNON in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("香農多樣性指數 (H')", 2), CellValue.Num(round4(summary.shannonIndex), 3)))
            }
            if (DiversityMetric.SIMPSON in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("辛普森多樣性指數 (1-D)", 2), CellValue.Num(round4(summary.simpsonDiversity), 3)))
            }
            if (DiversityMetric.SIMPSON_DOMINANCE in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("辛普森優勢度 (D)", 2), CellValue.Num(round4(summary.simpsonDominance), 3)))
            }
            if (DiversityMetric.EVENNESS in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("均勻度指數 (J')", 2), CellValue.Num(round4(summary.evennessIndex), 3)))
            }
            if (DiversityMetric.MARGALEF in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("瑪格利夫豐富度 (D_Mg)", 2), CellValue.Num(round4(summary.margalefIndex), 3)))
            }
            if (DiversityMetric.BERGER_PARKER in activeMetrics) {
                summaryRows.add(listOf(CellValue.Text("伯格-帕克優勢度 (d)", 2), CellValue.Num(round4(summary.bergerParkerIndex), 3)))
            }
            summaryRows.add(emptyList())
            summaryRows.add(
                listOf(
                    CellValue.Text("物種名稱", 1),
                    CellValue.Text("個體總數", 1),
                    CellValue.Text("相對豐度 (%)", 1),
                    CellValue.Text("記錄筆數", 1),
                )
            )
            summary.topSpecies.forEach { stat ->
                summaryRows.add(
                    listOf(
                        CellValue.Text(stat.label),
                        CellValue.Num(stat.count.toDouble()),
                        CellValue.Num(round2(stat.ratio * 100.0), 3),
                        CellValue.Num(stat.secondaryCount.toDouble()),
                    )
                )
            }
            sheets.add(SheetData("調查總表", listOf(28.0, 18.0, 16.0, 14.0), summaryRows))
        }

        // Sheet 2: 物種稀釋曲線數據
        if (ExcelSheetOption.RAREFACTION in activeSheets) {
            val rareRows = mutableListOf<List<CellValue>>(
                listOf(
                    CellValue.Text("抽樣個體數 (n)", 1),
                    CellValue.Text("預期物種數 E[Sₙ]", 1),
                    CellValue.Text("佔總豐富度比例 (%)", 1),
                )
            )
            val maxS = summary.speciesRichness.coerceAtLeast(1).toDouble()
            summary.rarefactionCurve.forEach { pt ->
                rareRows.add(
                    listOf(
                        CellValue.Num(pt.sampleIndividuals.toDouble()),
                        CellValue.Num(round4(pt.expectedSpecies), 3),
                        CellValue.Num(round2((pt.expectedSpecies / maxS) * 100.0), 3),
                    )
                )
            }
            sheets.add(SheetData("物種稀釋曲線", listOf(18.0, 20.0, 20.0), rareRows))
        }

        // Sheet 3: 原始記錄 (custom columns)
        if (ExcelSheetOption.RAW_RECORDS in activeSheets) {
            val orderedCols = ExcelColumnOption.entries.filter { it in activeColumns }
            val headers = mutableListOf<CellValue>()
            val colWidths = mutableListOf<Double>()
            orderedCols.forEach { col ->
                if (col == ExcelColumnOption.COORDINATES) {
                    headers.add(CellValue.Text("緯度", 1))
                    headers.add(CellValue.Text("經度", 1))
                    colWidths.add(12.0)
                    colWidths.add(12.0)
                } else {
                    headers.add(CellValue.Text(col.label, 1))
                    colWidths.add(columnWidth(col))
                }
            }
            val rawRows = mutableListOf<List<CellValue>>(headers)
            observations.forEach { obs ->
                val location = surveyMap[obs.surveyId]?.location.orEmpty()
                val behDetail = obs.resolvedBehaviorCounts().entries.joinToString("；") { "${it.key}:${it.value}" }
                val row = mutableListOf<CellValue>()
                orderedCols.forEach { col ->
                    when (col) {
                        ExcelColumnOption.SURVEY_TITLE -> row.add(CellValue.Text(obs.surveyTitle))
                        ExcelColumnOption.LOCATION -> row.add(CellValue.Text(location))
                        ExcelColumnOption.OBSERVED_AT -> row.add(CellValue.Text(obs.observedAtText))
                        ExcelColumnOption.TAXON -> row.add(CellValue.Text(obs.taxonGroup))
                        ExcelColumnOption.SPECIES_NAME -> row.add(CellValue.Text(obs.speciesName))
                        ExcelColumnOption.SCIENTIFIC_NAME -> row.add(CellValue.Text(obs.scientificName))
                        ExcelColumnOption.TOTAL_COUNT -> row.add(CellValue.Num(obs.totalCount.toDouble()))
                        ExcelColumnOption.PRIMARY_BEHAVIOR -> row.add(CellValue.Text(obs.primaryBehavior))
                        ExcelColumnOption.BEHAVIOR_DETAIL -> row.add(CellValue.Text(behDetail))
                        ExcelColumnOption.HABITAT -> row.add(CellValue.Text(obs.habitat))
                        ExcelColumnOption.MICRO_HABITAT -> row.add(CellValue.Text(obs.microHabitat))
                        ExcelColumnOption.WEATHER -> row.add(CellValue.Text(obs.weather))
                        ExcelColumnOption.COORDINATES -> {
                            row.add(CellValue.Text(obs.latitude))
                            row.add(CellValue.Text(obs.longitude))
                        }
                        ExcelColumnOption.ELEVATION -> row.add(CellValue.Text(obs.elevationMeters))
                        ExcelColumnOption.MORPHOMETRICS -> {
                            val morphText = if (obs.individualRecords.isNotEmpty()) {
                                obs.individualRecords.mapIndexed { idx, row ->
                                    val traits = row.entries
                                        .filter { !it.key.startsWith("_") && it.value.isNotBlank() }
                                        .joinToString("/") { "${it.key}:${it.value}" }
                                    val photoTag = row["_photoFileName"]?.takeIf { it.isNotBlank() }?.let { " [照片:$it]" }.orEmpty()
                                    "#${idx + 1} $traits$photoTag"
                                }.joinToString(" | ")
                            } else {
                                obs.morphometrics.entries.joinToString("；") { "${it.key}:${it.value}" }
                            }
                            row.add(CellValue.Text(morphText))
                        }
                        ExcelColumnOption.OBSERVER -> row.add(CellValue.Text(obs.observerName))
                        ExcelColumnOption.PHOTO_FILE -> row.add(CellValue.Text(obs.photoFileName))
                        ExcelColumnOption.NOTES -> row.add(CellValue.Text(obs.notes))
                    }
                }
                rawRows.add(row)
            }
            sheets.add(SheetData("原始記錄", colWidths, rawRows))
        }

        // Optional dedicated multi-individual morphometrics matrix sheet
        val anyIndividuals = QuickLogField.MORPHOMETRICS in singleEnabled && observations.any { it.individualRecords.isNotEmpty() }
        if (anyIndividuals && ExcelSheetOption.RAW_RECORDS in activeSheets) {
            val allKeys = observations.flatMap { obs ->
                obs.individualRecords.flatMap { row -> row.keys.filter { !it.startsWith("_") } }
            }.distinct()
            val headers = listOf(
                CellValue.Text("觀察時間", 1),
                CellValue.Text("物種名稱", 1),
                CellValue.Text("個體編號", 1),
            ) + allKeys.map { CellValue.Text(it, 1) } + listOf(CellValue.Text("個體照片檔名", 1))
            val mRows = mutableListOf<List<CellValue>>(headers)
            observations.forEach { obs ->
                obs.individualRecords.forEachIndexed { idx, row ->
                    val dataCells = listOf(
                        CellValue.Text(obs.observedAtText),
                        CellValue.Text(obs.speciesName),
                        CellValue.Text("#${idx + 1}"),
                    ) + allKeys.map { k -> CellValue.Text(row[k].orEmpty()) } +
                        listOf(CellValue.Text(row["_photoFileName"].orEmpty()))
                    mRows.add(dataCells)
                }
            }
            sheets.add(SheetData("個體性質明細", listOf(18.0, 16.0, 10.0) + List(allKeys.size) { 14.0 } + listOf(22.0), mRows))
        }

        // Sheet 4: 物種行為統計
        if (ExcelSheetOption.SPECIES_BEHAVIOR in activeSheets) {
            val behCols = summary.behaviorKeys
            val behRows = buildMatrixRows(summary.topSpecies, behCols, summary.speciesByBehavior)
            sheets.add(SheetData("物種行為統計", listOf(18.0) + List(behCols.size + 1) { 12.0 }, behRows))
        }

        // Sheet 5: 物種棲地統計
        if (ExcelSheetOption.SPECIES_HABITAT in activeSheets) {
            val habCols = summary.habitatKeys
            val habRows = buildMatrixRows(summary.topSpecies, habCols, summary.speciesByHabitat)
            sheets.add(SheetData("物種棲地統計", listOf(18.0) + List(habCols.size + 1) { 14.0 }, habRows))
        }

        // Sheet 6: 行為與棲地總計
        if (ExcelSheetOption.BREAKDOWN in activeSheets) {
            val breakdownRows = mutableListOf<List<CellValue>>()
            if (QuickLogField.BEHAVIOR in singleEnabled) {
                breakdownRows.add(
                    listOf(CellValue.Text("行為類別", 1), CellValue.Text("個體數", 1), CellValue.Text("佔比 (%)", 1))
                )
                summary.behaviorStats.forEach { s ->
                    breakdownRows.add(listOf(CellValue.Text(s.label), CellValue.Num(s.count.toDouble()), CellValue.Num(round2(s.ratio * 100.0), 3)))
                }
                breakdownRows.add(emptyList())
            }
            if (QuickLogField.HABITAT in singleEnabled) {
                breakdownRows.add(
                    listOf(
                        CellValue.Text("棲地環境", 1), CellValue.Text("個體數", 1),
                        CellValue.Text("佔比 (%)", 1), CellValue.Text("出現物種數", 1),
                    )
                )
                summary.habitatStats.forEach { s ->
                    breakdownRows.add(
                        listOf(
                            CellValue.Text(s.label), CellValue.Num(s.count.toDouble()),
                            CellValue.Num(round2(s.ratio * 100.0), 3), CellValue.Num(s.secondaryCount.toDouble()),
                        )
                    )
                }
                breakdownRows.add(emptyList())
            }
            breakdownRows.add(
                listOf(
                    CellValue.Text("分類群", 1), CellValue.Text("個體數", 1),
                    CellValue.Text("佔比 (%)", 1), CellValue.Text("出現物種數", 1),
                )
            )
            summary.taxonStats.forEach { s ->
                breakdownRows.add(
                    listOf(
                        CellValue.Text(s.label), CellValue.Num(s.count.toDouble()),
                        CellValue.Num(round2(s.ratio * 100.0), 3), CellValue.Num(s.secondaryCount.toDouble()),
                    )
                )
            }
            sheets.add(SheetData("行為與棲地總計", listOf(20.0, 12.0, 14.0, 14.0), breakdownRows))
        }

        outputStream.write(buildXlsxBytes(sheets))
        outputStream.flush()
    }

    private fun columnWidth(col: ExcelColumnOption): Double = when (col) {
        ExcelColumnOption.SURVEY_TITLE -> 22.0
        ExcelColumnOption.LOCATION -> 18.0
        ExcelColumnOption.OBSERVED_AT -> 18.0
        ExcelColumnOption.TAXON -> 12.0
        ExcelColumnOption.SPECIES_NAME -> 16.0
        ExcelColumnOption.SCIENTIFIC_NAME -> 22.0
        ExcelColumnOption.TOTAL_COUNT -> 10.0
        ExcelColumnOption.PRIMARY_BEHAVIOR -> 14.0
        ExcelColumnOption.BEHAVIOR_DETAIL -> 24.0
        ExcelColumnOption.HABITAT -> 14.0
        ExcelColumnOption.MICRO_HABITAT -> 14.0
        ExcelColumnOption.WEATHER -> 10.0
        ExcelColumnOption.COORDINATES -> 20.0
        ExcelColumnOption.ELEVATION -> 10.0
        ExcelColumnOption.MORPHOMETRICS -> 28.0
        ExcelColumnOption.OBSERVER -> 14.0
        ExcelColumnOption.PHOTO_FILE -> 22.0
        ExcelColumnOption.NOTES -> 28.0
    }

    private fun buildMatrixRows(
        speciesStats: List<CountStat>,
        columns: List<String>,
        matrix: Map<String, Map<String, Long>>,
    ): MutableList<List<CellValue>> {
        val header = mutableListOf(CellValue.Text("物種名稱", 1)).apply {
            columns.forEach { add(CellValue.Text(it, 1)) }
            add(CellValue.Text("合計", 1))
        }
        val rows = mutableListOf<List<CellValue>>(header)
        speciesStats.forEach { sp ->
            val rowMap = matrix[sp.label].orEmpty()
            val row = mutableListOf<CellValue>(CellValue.Text(sp.label))
            var sum = 0L
            columns.forEach { key ->
                val v = rowMap[key] ?: 0L
                sum += v
                row.add(CellValue.Num(v.toDouble()))
            }
            row.add(CellValue.Num(sum.toDouble(), 2))
            rows.add(row)
        }
        return rows
    }

    fun writeCsvToStream(
        outputStream: OutputStream,
        surveys: List<SurveyProject>,
        observations: List<Observation>,
        selectedColumns: Set<ExcelColumnOption> = ExcelColumnOption.entries.toSet(),
    ) {
        val filteredCols = filterConfigForSurvey(ExcelExportConfig(selectedColumns = selectedColumns), surveys).selectedColumns
        val orderedCols = ExcelColumnOption.entries.filter { it in filteredCols }
            .ifEmpty { listOf(ExcelColumnOption.SPECIES_NAME, ExcelColumnOption.TOTAL_COUNT) }
        val surveyMap = surveys.associateBy { it.id }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val headerNames = mutableListOf<String>()
        orderedCols.forEach { col ->
            if (col == ExcelColumnOption.COORDINATES) {
                headerNames.add("緯度")
                headerNames.add("經度")
            } else {
                headerNames.add(col.label)
            }
        }
        sb.appendLine(headerNames.joinToString(",") { csvEscape(it) })
        observations.forEach { obs ->
            val location = surveyMap[obs.surveyId]?.location.orEmpty()
            val behDetail = obs.resolvedBehaviorCounts().entries.joinToString(";") { "${it.key}:${it.value}" }
            val cols = mutableListOf<String>()
            orderedCols.forEach { col ->
                when (col) {
                    ExcelColumnOption.SURVEY_TITLE -> cols.add(obs.surveyTitle)
                    ExcelColumnOption.LOCATION -> cols.add(location)
                    ExcelColumnOption.OBSERVED_AT -> cols.add(obs.observedAtText)
                    ExcelColumnOption.TAXON -> cols.add(obs.taxonGroup)
                    ExcelColumnOption.SPECIES_NAME -> cols.add(obs.speciesName)
                    ExcelColumnOption.SCIENTIFIC_NAME -> cols.add(obs.scientificName)
                    ExcelColumnOption.TOTAL_COUNT -> cols.add(obs.totalCount.toString())
                    ExcelColumnOption.PRIMARY_BEHAVIOR -> cols.add(obs.primaryBehavior)
                    ExcelColumnOption.BEHAVIOR_DETAIL -> cols.add(behDetail)
                    ExcelColumnOption.HABITAT -> cols.add(obs.habitat)
                    ExcelColumnOption.MICRO_HABITAT -> cols.add(obs.microHabitat)
                    ExcelColumnOption.WEATHER -> cols.add(obs.weather)
                    ExcelColumnOption.COORDINATES -> {
                        cols.add(obs.latitude)
                        cols.add(obs.longitude)
                    }
                    ExcelColumnOption.ELEVATION -> cols.add(obs.elevationMeters)
                    ExcelColumnOption.MORPHOMETRICS -> {
                        val morphText = if (obs.individualRecords.isNotEmpty()) {
                            obs.individualRecords.mapIndexed { idx, row ->
                                val traits = row.entries
                                    .filter { !it.key.startsWith("_") && it.value.isNotBlank() }
                                    .joinToString("/") { "${it.key}:${it.value}" }
                                "#${idx + 1} $traits"
                            }.joinToString(" | ")
                        } else {
                            obs.morphometrics.entries.joinToString(";") { "${it.key}:${it.value}" }
                        }
                        cols.add(morphText)
                    }
                    ExcelColumnOption.OBSERVER -> cols.add(obs.observerName)
                    ExcelColumnOption.PHOTO_FILE -> cols.add(obs.photoFileName)
                    ExcelColumnOption.NOTES -> cols.add(obs.notes)
                }
            }
            sb.appendLine(cols.joinToString(",") { csvEscape(it) })
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun createShareExcelIntent(
        context: Context,
        scopeTitle: String,
        surveys: List<SurveyProject>,
        observations: List<Observation>,
        config: ExcelExportConfig = ExcelExportConfig(),
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultExcelFileName(scopeTitle))
        file.outputStream().use { out ->
            writeXlsxToStream(out, scopeTitle, surveys, observations, config)
        }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "生態調查報告 - $scopeTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun writeSharedProjectXlsxToStream(
        outputStream: OutputStream,
        project: SharedProject,
        entries: List<SharedEntry>,
    ) {
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val obsEntries = entries.filter { it.entryType == "observation" }
        val envEntries = entries.filter { it.entryType == "environment" }
        val sheets = mutableListOf<SheetData>()

        val summaryRows = mutableListOf<List<CellValue>>(
            listOf(CellValue.Text("共享專案匯出報告", 1), CellValue.Text(project.title, 1)),
            listOf(CellValue.Text("建立者", 2), CellValue.Text("${project.ownerName} (${project.ownerEmail})")),
            listOf(CellValue.Text("調查地點", 2), CellValue.Text(project.location)),
            listOf(CellValue.Text("調查日期", 2), CellValue.Text(project.surveyDate)),
            listOf(CellValue.Text("主要棲地", 2), CellValue.Text(project.primaryHabitat)),
            listOf(CellValue.Text("天氣", 2), CellValue.Text(project.weather)),
            listOf(CellValue.Text("協作成員", 2), CellValue.Text(project.collaboratorEmails.joinToString("、"))),
            listOf(CellValue.Text("是否公開檢視", 2), CellValue.Text(if (project.isPublicReadable) "是" else "否")),
            listOf(CellValue.Text("生物觀察筆數", 2), CellValue.Num(obsEntries.size.toDouble())),
            listOf(CellValue.Text("環境記錄筆數", 2), CellValue.Num(envEntries.size.toDouble())),
            listOf(CellValue.Text("匯出時間", 2), CellValue.Text(exportedAt)),
            listOf(CellValue.Text("共同備註", 2), CellValue.Text(project.notes)),
        )
        sheets.add(SheetData("共享專案摘要", listOf(20.0, 42.0), summaryRows))

        val obsRows = mutableListOf<List<CellValue>>(
            listOf(
                CellValue.Text("紀錄時間", 1),
                CellValue.Text("貢獻者", 1),
                CellValue.Text("類群", 1),
                CellValue.Text("物種名稱", 1),
                CellValue.Text("學名", 1),
                CellValue.Text("數量", 1),
                CellValue.Text("行為", 1),
                CellValue.Text("棲地", 1),
                CellValue.Text("性質測量", 1),
                CellValue.Text("備註", 1),
            )
        )
        obsEntries.forEach { e ->
            obsRows.add(
                listOf(
                    CellValue.Text(e.observedAtText),
                    CellValue.Text(e.authorName),
                    CellValue.Text(e.taxonGroup),
                    CellValue.Text(e.speciesName),
                    CellValue.Text(e.scientificName),
                    CellValue.Num(e.totalCount.toDouble()),
                    CellValue.Text(e.primaryBehavior),
                    CellValue.Text(e.habitat),
                    CellValue.Text(e.morphometrics.entries.joinToString("；") { "${it.key}:${it.value}" }),
                    CellValue.Text(e.notes),
                )
            )
        }
        sheets.add(SheetData("生物觀察明細", listOf(18.0, 14.0, 12.0, 16.0, 22.0, 8.0, 12.0, 14.0, 24.0, 26.0), obsRows))

        if (envEntries.isNotEmpty()) {
            val envRows = mutableListOf<List<CellValue>>(
                listOf(
                    CellValue.Text("紀錄時間", 1),
                    CellValue.Text("貢獻者", 1),
                    CellValue.Text("水質項目", 1),
                    CellValue.Text("底質項目", 1),
                    CellValue.Text("備註", 1),
                )
            )
            envEntries.forEach { e ->
                envRows.add(
                    listOf(
                        CellValue.Text(e.observedAtText),
                        CellValue.Text(e.authorName),
                        CellValue.Text(e.waterValues.entries.joinToString("；") { "${it.key}:${it.value}" }),
                        CellValue.Text(e.substrateValues.entries.joinToString("；") { "${it.key}:${it.value}" }),
                        CellValue.Text(e.notes),
                    )
                )
            }
            sheets.add(SheetData("環境資料明細", listOf(18.0, 14.0, 32.0, 32.0, 26.0), envRows))
        }

        outputStream.write(buildXlsxBytes(sheets))
        outputStream.flush()
    }

    fun createShareSharedProjectExcelIntent(
        context: Context,
        project: SharedProject,
        entries: List<SharedEntry>,
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultExcelFileName("共享_${project.title}"))
        file.outputStream().use { out ->
            writeSharedProjectXlsxToStream(out, project, entries)
        }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "共享生態調查報告 - ${project.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun buildXlsxBytes(sheets: List<SheetData>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(entryName: String, content: String) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypesXml(sheets.size))
            put("_rels/.rels", rootRelsXml())
            put("xl/workbook.xml", workbookXml(sheets))
            put("xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            put("xl/styles.xml", stylesXml())
            sheets.forEachIndexed { idx, sheet ->
                put("xl/worksheets/sheet${idx + 1}.xml", sheetXml(sheet))
            }
        }
        return out.toByteArray()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(sheets: List<SheetData>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { idx, sheet ->
            append("""<sheet name="${xmlEscape(sheet.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="3">""" +
            """<font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FF1F4E3D"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="4">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF1F4E3D"/></patternFill></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FFE6F0EA"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border><left style="thin"><color rgb="FFD5CFC0"/></left><right style="thin"><color rgb="FFD5CFC0"/></right><top style="thin"><color rgb="FFD5CFC0"/></top><bottom style="thin"><color rgb="FFD5CFC0"/></bottom><diagonal/></border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="4">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>""" +
            """<xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>""" +
            """<xf numFmtId="2" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" +
            """</cellXfs></styleSheet>"""

    private fun sheetXml(sheet: SheetData): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (sheet.colWidths.isNotEmpty()) {
            append("<cols>")
            sheet.colWidths.forEachIndexed { i, w ->
                append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        sheet.rows.forEachIndexed { rowIdx, cells ->
            val r = rowIdx + 1
            if (cells.isEmpty()) {
                append("""<row r="$r"/>""")
            } else {
                append("""<row r="$r">""")
                cells.forEachIndexed { colIdx, cell ->
                    val ref = "${colLetter(colIdx)}$r"
                    when (cell) {
                        is CellValue.Text ->
                            append("""<c r="$ref" s="${cell.style}" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(cell.value)}</t></is></c>""")
                        is CellValue.Num -> {
                            val numStr = if (cell.value % 1.0 == 0.0 && cell.style != 3) {
                                cell.value.toLong().toString()
                            } else cell.value.toString()
                            append("""<c r="$ref" s="${cell.style}"><v>$numStr</v></c>""")
                        }
                    }
                }
                append("</row>")
            }
        }
        append("</sheetData></worksheet>")
    }

    private fun colLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.append(('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) "\"${clean.replace("\"", "\"\"")}\"" else clean
    }

    private fun round2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0
    private fun round4(v: Double): Double = kotlin.math.round(v * 10000.0) / 10000.0
}
