package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TaicolSpecies(
    val commonName: String,
    val scientificName: String,
    val taxonGroup: String,
    val taicolTaxonId: String = "",
    val taxonRank: String = "",
    val kingdom: String = "",
    val phylum: String = "",
    val className: String = "",
    val order: String = "",
    val family: String = "",
    val endemism: String = "",
    val nativeness: String = "",
    val protectedStatus: String = "",
    val isFromOnline: Boolean = false,
    val sourceDatabase: String = "TaiCOL",
    val ebirdSpeciesCode: String = "",
) {
    fun taicolUrl(): String =
        if (sourceDatabase == "eBird" && ebirdSpeciesCode.isNotBlank()) "https://ebird.org/species/$ebirdSpeciesCode"
        else if (taicolTaxonId.isNotBlank()) "https://taicol.tw/zh-hant/taxon/$taicolTaxonId"
        else "https://taicol.tw/zh-hant/"
}

object TaicolApi {
    private const val TBN_TAXON_API = "https://www.tbn.org.tw/api/v25/taxon"

    suspend fun searchSpecies(query: String): Pair<List<TaicolSpecies>, Boolean> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext localSearch("") to false
        }

        var connection: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("$TBN_TAXON_API?name=$encoded&limit=25")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "EcoSurveyApp/1.3.0")
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val dataArr = root.optJSONArray("data")
                val parsed = mutableListOf<TaicolSpecies>()
                if (dataArr != null) {
                    for (i in 0 until dataArr.length()) {
                        val obj = dataArr.optJSONObject(i) ?: continue
                        val common = stripHtml(obj.optString("vernacularName")).trim()
                            .replace("台灣", "臺灣")
                        val sciRaw = obj.optString("simplifiedScientificName")
                            .ifBlank { obj.optString("scientificName") }
                        val sci = stripHtml(sciRaw).trim()
                        if (common.isEmpty() && sci.isEmpty()) continue
                        val groupRaw = stripHtml(obj.optString("taxonGroup")).trim()
                        parsed.add(
                            TaicolSpecies(
                                commonName = common.ifEmpty { sci },
                                scientificName = sci,
                                taxonGroup = normalizeTaxonGroup(groupRaw),
                                taicolTaxonId = obj.optString("taiCOLTaxonID").trim(),
                                taxonRank = obj.optString("taxonRank").trim(),
                                kingdom = obj.optString("kingdom").trim(),
                                phylum = obj.optString("phylum").trim(),
                                className = obj.optString("class").trim(),
                                order = obj.optString("order").trim(),
                                family = obj.optString("family").trim(),
                                endemism = obj.optString("endemism").trim().replace("台灣", "臺灣"),
                                nativeness = obj.optString("nativeness").trim().replace("台灣", "臺灣"),
                                protectedStatus = obj.optString("protectedStatusTW").trim(),
                                isFromOnline = true,
                                sourceDatabase = "TaiCOL",
                            )
                        )
                    }
                }
                if (parsed.isNotEmpty()) {
                    return@withContext parsed.distinctBy { "${it.commonName}_${it.scientificName}" } to true
                }
            }
        } catch (_: Exception) {
            // Fall through to offline TaiCOL-referenced catalog
        } finally {
            connection?.disconnect()
        }

        localSearch(trimmed) to false
    }

    fun localSearch(query: String): List<TaicolSpecies> {
        val q = query.trim().replace("台灣", "臺灣")
        return EcoCatalog.commonSpecies
            .filter {
                q.isEmpty() ||
                    it.commonName.replace("台灣", "臺灣").contains(q, ignoreCase = true) ||
                    it.scientificName.contains(q, ignoreCase = true) ||
                    it.taxonGroup.contains(q, ignoreCase = true) ||
                    it.family.contains(q, ignoreCase = true)
            }
            .map {
                TaicolSpecies(
                    commonName = it.commonName,
                    scientificName = it.scientificName,
                    taxonGroup = it.taxonGroup,
                    taicolTaxonId = it.taicolId,
                    family = it.family,
                    endemism = it.endemism,
                    protectedStatus = it.protectedStatus,
                    isFromOnline = false,
                    sourceDatabase = "TaiCOL",
                )
            }
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]+>"), "").replace("&nbsp;", " ")

    private fun normalizeTaxonGroup(raw: String): String = when {
        raw.contains("鳥") -> "鳥類"
        raw.contains("哺乳") -> "哺乳類"
        raw.contains("兩棲") || raw.contains("爬蟲") || raw.contains("兩爬") -> "兩棲爬蟲"
        raw.contains("昆蟲") -> "昆蟲"
        raw.contains("魚") -> "魚類"
        raw.contains("甲殼") || raw.contains("蟹") || raw.contains("蝦") -> "甲殼類"
        raw.contains("軟體") || raw.contains("貝") || raw.contains("蝸") -> "軟體動物"
        raw.contains("植") || raw.contains("蕨") || raw.contains("苔") -> "植物"
        raw.contains("無脊椎") || raw.contains("蛛") -> "無脊椎"
        raw.isBlank() -> "其他"
        else -> raw.take(12)
    }
}
