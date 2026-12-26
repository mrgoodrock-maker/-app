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

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customBehaviors: List<String> = emptyList(),
    val customHabitats: List<String> = emptyList(),
    val customMicroHabitats: List<String> = emptyList(),
    val selectedMetrics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveBehaviors(): List<String> =
        customBehaviors.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.behaviors }

    fun effectiveHabitats(): List<String> =
        customHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.habitats }

    fun effectiveMicroHabitats(): List<String> =
        customMicroHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.microHabitats }

    fun effectiveSelectedMetrics(): Set<DiversityMetric> {
        val parsed = selectedMetrics.mapNotNull { id ->
            DiversityMetric.entries.firstOrNull { it.name == id }
        }.toSet()
        return parsed.ifEmpty { DiversityMetric.defaultSelection }
    }
}

enum class DiversityMetric(val label: String, val symbol: String, val description: String) {
    RICHNESS("物種豐富度 / 總數", "S / N", "物種種類總數與總個體數"),
    SHANNON("香農多樣性指數", "H'", "考量物種數與個體分配的綜合多樣性"),
    SIMPSON("辛普森多樣性指數", "1-D", "隨機抽兩隻屬於不同物種的機率"),
    SIMPSON_DOMINANCE("辛普森優勢度", "D", "群落集中於少數優勢種的程度"),
    EVENNESS("均勻度指數", "J'", "Pielou 均勻度，越近 1 代表越平均"),
    MARGALEF("瑪格利夫豐富度", "D_Mg", "依個體總數校正的豐富度指標"),
    BERGER_PARKER("伯格-帕克優勢度", "d", "最優勢單一物種所佔比例"),
    RAREFACTION("物種稀釋曲線", "E[Sₙ]", "不同抽樣個體數下的預期物種數曲線");

    companion object {
        val defaultSelection: Set<DiversityMetric> = setOf(
            RICHNESS,
            SHANNON,
            SIMPSON,
            EVENNESS,
            RAREFACTION,
        )
    }
}

enum class ExcelSheetOption(val label: String) {
    SUMMARY("調查總表與多樣性指數"),
    RAREFACTION("物種稀釋曲線數據"),
    RAW_RECORDS("原始觀察記錄"),
    SPECIES_BEHAVIOR("物種 × 行為矩陣"),
    SPECIES_HABITAT("物種 × 棲地矩陣"),
    BREAKDOWN("行為/棲地/分類佔比總計"),
}

enum class ExcelColumnOption(val label: String) {
    SURVEY_TITLE("調查專案"),
    LOCATION("地點"),
    OBSERVED_AT("觀察時間"),
    TAXON("分類"),
    SPECIES_NAME("物種名稱"),
    SCIENTIFIC_NAME("學名"),
    TOTAL_COUNT("總數量"),
    PRIMARY_BEHAVIOR("主要行為"),
    BEHAVIOR_DETAIL("行為個體明細"),
    HABITAT("棲地環境"),
    MICRO_HABITAT("微棲地"),
    WEATHER("天氣"),
    COORDINATES("經緯度座標"),
    ELEVATION("海拔(m)"),
    PHOTO_FILE("照片檔名"),
    NOTES("備註"),
}

data class ExcelExportConfig(
    val selectedSheets: Set<ExcelSheetOption> = ExcelSheetOption.entries.toSet(),
    val selectedColumns: Set<ExcelColumnOption> = ExcelColumnOption.entries.toSet(),
    val selectedMetrics: Set<DiversityMetric> = DiversityMetric.defaultSelection,
)

data class ChangelogEntry(
    val version: String,
    val date: String,
    val summary: String,
    val items: List<Pair<String, String>>, // Pair<Tag ("新增"/"優化"/"修復"), Description>
)

object EcoChangelog {
    val entries = listOf(
        ChangelogEntry(
            version = "v1.1.0",
            date = "2026-12-26",
            summary = "強化生態統計分析、自定義詞庫與客製化 Excel 報表匯出",
            items = listOf(
                "新增" to "多樣性指數支援自由多選，新增瑪格利夫豐富度（D_Mg）、辛普森優勢度（D）、伯格-帕克優勢度（d）",
                "新增" to "物種稀釋曲線（Rarefaction Curve）視覺化圖表與預期物種數 E[Sₙ] 運算",
                "新增" to "「設定」分頁：支援自訂行為、棲地與微棲地名詞並同步保存至雲端帳號",
                "新增" to "Excel（.xlsx）匯出支援自由勾選工作表、多樣性指數與原始記錄欄位",
                "新增" to "內建版本更新日誌，方便掌握每次版本演進",
                "新增" to "「設定」頁新增 GitHub Releases 檢查更新按鈕，可直接開啟新版 APK 下載頁",
                "優化" to "新增記錄與調查對話框即時套用使用者自訂名詞",
            ),
        ),
        ChangelogEntry(
            version = "v1.0.0",
            date = "2026-12-26",
            summary = "「生態誌」正式初版發布",
            items = listOf(
                "新增" to "Google 帳號登入隔離與雲端 Firestore 離線暫存同步",
                "新增" to "多調查專案管理、快速物種記錄、台灣常見物種選單與數量計數器",
                "新增" to "單一物種多行為個體數量拆解統計與棲地／微棲地標記",
                "新增" to "零權限相簿選取與拍照附件功能，縮圖保存於本機安全空間",
                "新增" to "基礎生態分析圖表與 5 工作表 Excel（.xlsx）／UTF-8 CSV 匯出",
            ),
        ),
    )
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
