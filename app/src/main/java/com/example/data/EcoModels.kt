package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SurveyProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val location: String = "",
    val surveyDate: String = "",
    val weather: String = "",
    val primaryHabitat: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Observation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val surveyId: String = "",
    val surveyTitle: String = "",
    val speciesName: String = "",
    val scientificName: String = "",
    val taxonGroup: String = "",
    val totalCount: Long = 1L,
    val primaryBehavior: String = "",
    val behaviorCounts: Map<String, Long> = emptyMap(),
    val habitat: String = "",
    val microHabitat: String = "",
    val observedAtText: String = "",
    val weather: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val elevationMeters: String = "",
    val notes: String = "",
    val photoLocalPath: String = "",
    val photoFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    /**
     * Resolves individual behavior counts cleanly. If detailed counts are absent,
     * attributes [totalCount] to [primaryBehavior].
     */
    fun resolvedBehaviorCounts(): Map<String, Long> {
        val cleaned = behaviorCounts.filter { it.key.isNotBlank() && it.value > 0L }
        return if (cleaned.isNotEmpty()) cleaned else {
            val fallback = primaryBehavior.ifBlank { "未記錄" }
            mapOf(fallback to totalCount.coerceAtLeast(1L))
        }
    }
}

data class SpeciesPreset(
    val commonName: String,
    val scientificName: String,
    val taxonGroup: String,
)

object EcoCatalog {
    val taxonGroups = listOf(
        "鳥類",
        "哺乳類",
        "兩棲爬蟲",
        "昆蟲",
        "魚類",
        "植物",
        "無脊椎",
        "其他",
    )

    val behaviors = listOf(
        "覓食",
        "棲息/休息",
        "飛行/移動",
        "鳴叫/求偶",
        "築巢/育雛",
        "領域防衛",
        "理毛/清潔",
        "游泳/涉水",
        "群聚",
        "曬太陽",
    )

    val habitats = listOf(
        "森林/樹冠",
        "灌叢/林緣",
        "草地/開闊地",
        "溪流/河岸",
        "濕地/池塘",
        "海岸/潮間帶",
        "農田/果園",
        "都市綠地",
        "岩壁/峭壁",
    )

    val microHabitats = listOf(
        "高層樹冠",
        "中層枝幹",
        "低矮灌叢",
        "地面落葉",
        "水中/水面",
        "溪邊石塊",
        "泥灘/沙地",
        "枯木/樹洞",
        "草叢",
        "電線/人工物",
    )

    val weathers = listOf(
        "晴",
        "多雲",
        "陰",
        "小雨",
        "霧",
    )

    val commonSpecies = listOf(
        SpeciesPreset("台灣藍鵲", "Urocissa caerulea", "鳥類"),
        SpeciesPreset("白頭翁", "Pycnonotus sinensis", "鳥類"),
        SpeciesPreset("綠繡眼", "Zosterops simplex", "鳥類"),
        SpeciesPreset("五色鳥", "Psilopogon nuchalis", "鳥類"),
        SpeciesPreset("紅嘴黑鵯", "Hypsipetes leucocephalus", "鳥類"),
        SpeciesPreset("大冠鷲", "Spilornis cheela", "鳥類"),
        SpeciesPreset("小白鷺", "Egretta garzetta", "鳥類"),
        SpeciesPreset("夜鷺", "Nycticorax nycticorax", "鳥類"),
        SpeciesPreset("翠鳥", "Alcedo atthis", "鳥類"),
        SpeciesPreset("樹鵲", "Dendrocitta formosae", "鳥類"),
        SpeciesPreset("台灣獼猴", "Macaca cyclopis", "哺乳類"),
        SpeciesPreset("赤腹松鼠", "Callosciurus erythraeus", "哺乳類"),
        SpeciesPreset("山羌", "Muntiacus reevesi", "哺乳類"),
        SpeciesPreset("斯文豪氏攀蜥", "Diploderma swinhonis", "兩棲爬蟲"),
        SpeciesPreset("臺北樹蛙", "Zhangixalus taipeianus", "兩棲爬蟲"),
        SpeciesPreset("莫氏樹蛙", "Zhangixalus moltrechti", "兩棲爬蟲"),
        SpeciesPreset("青帶鳳蝶", "Graphium sarpedon", "昆蟲"),
        SpeciesPreset("大鳳蝶", "Papilio memnon", "昆蟲"),
        SpeciesPreset("杜虹花", "Callicarpa formosana", "植物"),
        SpeciesPreset("筆筒樹", "Sphaeropteris lepifera", "植物"),
    )
}
