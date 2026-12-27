package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class EBirdSpecies(
    val commonName: String,
    val englishName: String,
    val scientificName: String,
    val speciesCode: String,
    val familyComName: String = "",
    val order: String = "",
    val isFromOnline: Boolean = false,
) {
    fun ebirdUrl(): String =
        if (speciesCode.isNotBlank()) "https://ebird.org/species/$speciesCode"
        else "https://ebird.org/explore"

    fun toTaicolSpecies(): TaicolSpecies = TaicolSpecies(
        commonName = commonName,
        scientificName = scientificName,
        taxonGroup = "鳥類",
        taicolTaxonId = speciesCode,
        order = order,
        family = familyComName,
        endemism = if (englishName.isNotBlank()) "EN: $englishName" else "",
        sourceDatabase = "eBird",
        ebirdSpeciesCode = speciesCode,
        isFromOnline = isFromOnline,
    )
}

/**
 * Integrates eBird Taxonomy v2 (zh_TW common names) with in-memory caching
 * and graceful fallback to a built-in Taiwan eBird bird checklist.
 */
object EBirdApi {
    private const val EBIRD_TAXONOMY_URL =
        "https://api.ebird.org/v2/ref/taxonomy/ebird?fmt=json&locale=zh_TW&cat=species"

    @Volatile
    private var cachedTaxonomy: List<EBirdSpecies>? = null

    suspend fun searchBirds(query: String): Pair<List<EBirdSpecies>, Boolean> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val remote = cachedTaxonomy ?: loadOnlineTaxonomy()
        val (sourceList, isOnline) = if (!remote.isNullOrEmpty()) {
            remote to true
        } else {
            taiwanBirdFallback to false
        }

        val matches = if (trimmed.isEmpty()) {
            taiwanBirdFallback
        } else {
            sourceList.filter {
                it.commonName.contains(trimmed, ignoreCase = true) ||
                    it.englishName.contains(trimmed, ignoreCase = true) ||
                    it.scientificName.contains(trimmed, ignoreCase = true) ||
                    it.familyComName.contains(trimmed, ignoreCase = true) ||
                    it.speciesCode.equals(trimmed, ignoreCase = true)
            }.take(25)
        }
        matches to isOnline
    }

    private fun loadOnlineTaxonomy(): List<EBirdSpecies>? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(EBIRD_TAXONOMY_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 9_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "EcoSurveyApp/1.3.0")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONArray(body)
            val parsed = ArrayList<EBirdSpecies>(arr.length().coerceAtMost(12000))
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val code = obj.optString("speciesCode").trim()
                val com = obj.optString("comName").trim()
                val sci = obj.optString("sciName").trim()
                if (code.isEmpty() || (com.isEmpty() && sci.isEmpty())) continue
                parsed.add(
                    EBirdSpecies(
                        commonName = com.ifEmpty { sci },
                        englishName = "",
                        scientificName = sci,
                        speciesCode = code,
                        familyComName = obj.optString("familyComName").trim(),
                        order = obj.optString("order").trim(),
                        isFromOnline = true,
                    )
                )
            }
            if (parsed.isNotEmpty()) {
                cachedTaxonomy = parsed
                parsed
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    val taiwanBirdFallback: List<EBirdSpecies> = listOf(
        EBirdSpecies("臺灣藍鵲", "Taiwan Blue-Magpie", "Urocissa caerulea", "tabmag1", "鴉科"),
        EBirdSpecies("白頭翁", "Light-vented Bulbul", "Pycnonotus sinensis", "livbul1", "鵯科"),
        EBirdSpecies("斯氏繡眼", "Swinhoe's White-eye", "Zosterops simplex", "swiwhe1", "繡眼科"),
        EBirdSpecies("五色鳥", "Taiwan Barbet", "Psilopogon nuchalis", "taibar1", "擬啄木科"),
        EBirdSpecies("紅嘴黑鵯", "Black Bulbul", "Hypsipetes leucocephalus", "blabul1", "鵯科"),
        EBirdSpecies("大冠鷲", "Crested Serpent-Eagle", "Spilornis cheela", "crseag1", "鷹科"),
        EBirdSpecies("小白鷺", "Little Egret", "Egretta garzetta", "litegr", "鷺科"),
        EBirdSpecies("夜鷺", "Black-crowned Night Heron", "Nycticorax nycticorax", "bcnher", "鷺科"),
        EBirdSpecies("翠鳥", "Common Kingfisher", "Alcedo atthis", "comkin1", "翠鳥科"),
        EBirdSpecies("樹鵲", "Gray Treepie", "Dendrocitta formosae", "gratre1", "鴉科"),
        EBirdSpecies("臺灣紫嘯鶇", "Taiwan Whistling-Thrush", "Myophonus insularis", "taiwth1", "鶲科"),
        EBirdSpecies("鉛色水鶇", "Plumbeous Water-Redstart", "Phoenicurus fuliginosus", "plured1", "鶲科"),
        EBirdSpecies("黑臉琵鷺", "Black-faced Spoonbill", "Platalea minor", "blfspo1", "䴉科"),
        EBirdSpecies("帝雉", "Mikado Pheasant", "Syrmaticus mikado", "mikphe1", "雉科"),
        EBirdSpecies("藍腹鷴", "Swinhoe's Pheasant", "Lophura swinhoii", "swiphe1", "雉科"),
        EBirdSpecies("臺灣畫眉", "Taiwan Hwamei", "Garrulax taewanus", "taihwa1", "噪眉科"),
        EBirdSpecies("黃山雀", "Yellow Tit", "Machlolophus holsti", "yeltit1", "山雀科"),
        EBirdSpecies("冠羽畫眉", "Taiwan Yuhina", "Yuhina brunneiceps", "taiyuh1", "繡眼科"),
        EBirdSpecies("栗背林鴝", "Collared Bush-Robin", "Tarsiger johnstoniae", "colbro1", "鶲科"),
        EBirdSpecies("火冠戴菊鳥", "Flamecrest", "Regulus goodfellowi", "flamec1", "戴菊科"),
        EBirdSpecies("臺灣朱雀", "Taiwan Rosefinch", "Carpodacus formosanus", "tairos1", "雀科"),
        EBirdSpecies("小卷尾", "Bronzed Drongo", "Dicrurus aeneus", "brodro1", "卷尾科"),
        EBirdSpecies("大卷尾", "Black Drongo", "Dicrurus macrocercus", "bladro1", "卷尾科"),
        EBirdSpecies("鳳頭蒼鷹", "Crested Goshawk", "Accipiter trivirgatus", "cregos1", "鷹科"),
        EBirdSpecies("黑冠麻鷺", "Malayan Night Heron", "Gorsachius melanolophus", "manher1", "鷺科"),
        EBirdSpecies("高蹺鴴", "Black-winged Stilt", "Himantopus himantopus", "bkwsti", "反嘴鴴科"),
        EBirdSpecies("水雉", "Pheasant-tailed Jacana", "Hydrophasianus chirurgus", "phtjac1", "水雉科"),
        EBirdSpecies("八色鳥", "Fairy Pitta", "Pitta nympha", "faipit1", "八色鳥科"),
        EBirdSpecies("黃魚鴞", "Tawny Fish-Owl", "Ketupa flavipes", "tafowl1", "鴟鴞科"),
        EBirdSpecies("領角鴞", "Collared Scops-Owl", "Otus lettia", "colsco1", "鴟鴞科"),
    )
}
