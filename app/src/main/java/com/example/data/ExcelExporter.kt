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
 * Produces 5 worksheets compatible with Microsoft Excel, Google Sheets, and Apple Numbers.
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

    fun writeXlsxToStream(
        outputStream: OutputStream,
        scopeTitle: String,
        surveys: List<SurveyProject>,
        observations: List<Observation>,
    ) {
        val summary = EcoAnalytics.analyze(observations)
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val surveyMap = surveys.associateBy { it.id }

        // Sheet 1: 調查總表
        val summaryRows = mutableListOf<List<CellValue>>(
            listOf(CellValue.Text("生態調查統計摘要報告", 1), CellValue.Text(scopeTitle, 1)),
            listOf(CellValue.Text("匯出時間", 2), CellValue.Text(exportedAt)),
            listOf(CellValue.Text("包含調查專案數", 2), CellValue.Num(surveys.size.toDouble())),
            listOf(CellValue.Text("觀察記錄筆數", 2), CellValue.Num(summary.totalRecords.toDouble())),
            listOf(CellValue.Text("物種豐富度 (S)", 2), CellValue.Num(summary.speciesRichness.toDouble())),
            listOf(CellValue.Text("總個體數 (N)", 2), CellValue.Num(summary.totalIndividuals.toDouble())),
            listOf(CellValue.Text("香農多樣性指數 (H')", 2), CellValue.Num(round4(summary.shannonIndex), 3)),
            listOf(CellValue.Text("辛普森多樣性指數 (1-D)", 2), CellValue.Num(round4(summary.simpsonDiversity), 3)),
            listOf(CellValue.Text("均勻度指數 (J')", 2), CellValue.Num(round4(summary.evennessIndex), 3)),
            listOf(CellValue.Text("含照片記錄筆數", 2), CellValue.Num(summary.photoCount.toDouble())),
            emptyList(),
            listOf(
                CellValue.Text("物種名稱", 1),
                CellValue.Text("個體總數", 1),
                CellValue.Text("相對豐度 (%)", 1),
                CellValue.Text("記錄筆數", 1),
            ),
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

        // Sheet 2: 原始記錄
        val rawHeaders = listOf(
            "調查專案", "地點", "觀察時間", "分類", "物種名稱", "學名", "總數量",
            "主要行為", "行為個體明細", "棲地環境", "微棲地", "天氣",
            "緯度", "經度", "海拔(m)", "照片檔名", "備註",
        )
        val rawRows = mutableListOf<List<CellValue>>(rawHeaders.map { CellValue.Text(it, 1) })
        observations.forEach { obs ->
            val location = surveyMap[obs.surveyId]?.location.orEmpty()
            val behDetail = obs.resolvedBehaviorCounts().entries.joinToString("；") { "${it.key}:${it.value}" }
            rawRows.add(
                listOf(
                    CellValue.Text(obs.surveyTitle),
                    CellValue.Text(location),
                    CellValue.Text(obs.observedAtText),
                    CellValue.Text(obs.taxonGroup),
                    CellValue.Text(obs.speciesName),
                    CellValue.Text(obs.scientificName),
                    CellValue.Num(obs.totalCount.toDouble()),
                    CellValue.Text(obs.primaryBehavior),
                    CellValue.Text(behDetail),
                    CellValue.Text(obs.habitat),
                    CellValue.Text(obs.microHabitat),
                    CellValue.Text(obs.weather),
                    CellValue.Text(obs.latitude),
                    CellValue.Text(obs.longitude),
                    CellValue.Text(obs.elevationMeters),
                    CellValue.Text(obs.photoFileName),
                    CellValue.Text(obs.notes),
                )
            )
        }

        // Sheet 3: 物種行為統計
        val behCols = summary.behaviorKeys
        val behRows = buildMatrixRows(summary.topSpecies, behCols, summary.speciesByBehavior)

        // Sheet 4: 物種棲地統計
        val habCols = summary.habitatKeys
        val habRows = buildMatrixRows(summary.topSpecies, habCols, summary.speciesByHabitat)

        // Sheet 5: 行為與棲地總計
        val breakdownRows = mutableListOf<List<CellValue>>(
            listOf(CellValue.Text("行為類別", 1), CellValue.Text("個體數", 1), CellValue.Text("佔比 (%)", 1))
        )
        summary.behaviorStats.forEach { s ->
            breakdownRows.add(listOf(CellValue.Text(s.label), CellValue.Num(s.count.toDouble()), CellValue.Num(round2(s.ratio * 100.0), 3)))
        }
        breakdownRows.add(emptyList())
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

        val sheets = listOf(
            SheetData("調查總表", listOf(28.0, 18.0, 16.0, 14.0), summaryRows),
            SheetData(
                "原始記錄",
                listOf(22.0, 18.0, 18.0, 12.0, 16.0, 22.0, 10.0, 14.0, 24.0, 14.0, 14.0, 10.0, 12.0, 12.0, 10.0, 22.0, 28.0),
                rawRows,
            ),
            SheetData("物種行為統計", listOf(18.0) + List(behCols.size + 1) { 12.0 }, behRows),
            SheetData("物種棲地統計", listOf(18.0) + List(habCols.size + 1) { 14.0 }, habRows),
            SheetData("行為與棲地總計", listOf(20.0, 12.0, 14.0, 14.0), breakdownRows),
        )

        outputStream.write(buildXlsxBytes(sheets))
        outputStream.flush()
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
    ) {
        val surveyMap = surveys.associateBy { it.id }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("調查專案,地點,觀察時間,分類,物種名稱,學名,總數量,主要行為,行為個體明細,棲地環境,微棲地,天氣,緯度,經度,海拔(m),照片檔名,備註")
        observations.forEach { obs ->
            val location = surveyMap[obs.surveyId]?.location.orEmpty()
            val behDetail = obs.resolvedBehaviorCounts().entries.joinToString(";") { "${it.key}:${it.value}" }
            val cols = listOf(
                obs.surveyTitle, location, obs.observedAtText, obs.taxonGroup,
                obs.speciesName, obs.scientificName, obs.totalCount.toString(),
                obs.primaryBehavior, behDetail, obs.habitat, obs.microHabitat,
                obs.weather, obs.latitude, obs.longitude, obs.elevationMeters,
                obs.photoFileName, obs.notes,
            )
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
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultExcelFileName(scopeTitle))
        file.outputStream().use { out ->
            writeXlsxToStream(out, scopeTitle, surveys, observations)
        }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "生態調查報告 - $scopeTitle")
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
