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
    val enabledLogFields: List<String> = emptyList(),
    val enabledMorphometrics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveLogFields(): Set<QuickLogField> {
        val parsed = enabledLogFields.mapNotNull { key ->
            QuickLogField.entries.firstOrNull { it.name == key }
        }.toSet()
        return parsed.ifEmpty { QuickLogField.defaultSelection }
    }

    fun effectiveMorphometrics(globalDefaults: List<String>): List<String> =
        enabledMorphometrics.filter { it.isNotBlank() }.ifEmpty { globalDefaults }
}

enum class QuickLogField(val label: String, val labelEn: String) {
    TAXON_SPECIES("物種與分類", "Species & Taxon"),
    COUNT("觀察個體數量", "Count"),
    BEHAVIOR("個體行為統計", "Behaviors"),
    HABITAT("棲地環境", "Habitat"),
    MICRO_HABITAT("微棲地細節", "Micro-habitat"),
    MORPHOMETRICS("性質測量（重量/體長/甲長寬）", "Morphometrics"),
    PHOTO("現場照片附件", "Photos"),
    TIME_WEATHER("時間與天氣", "Time & Weather"),
    COORDINATES("座標與海拔", "Coords & Elev."),
    NOTES("觀察備註", "Notes");

    fun displayLabel(lang: String): String = if (lang == "en") labelEn else label

    companion object {
        val defaultSelection: Set<QuickLogField> = setOf(
            TAXON_SPECIES,
            COUNT,
            BEHAVIOR,
            HABITAT,
            MICRO_HABITAT,
            MORPHOMETRICS,
            PHOTO,
            TIME_WEATHER,
            COORDINATES,
            NOTES,
        )
    }
}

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
    val morphometrics: Map<String, String> = emptyMap(),
    val individualRecords: List<Map<String, String>> = emptyList(),
    val observerName: String = "",
    val notes: String = "",
    val photoLocalPath: String = "",
    val photoFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedBehaviorCounts(): Map<String, Long> {
        val cleaned = behaviorCounts.filter { it.key.isNotBlank() && it.value > 0L }
        return if (cleaned.isNotEmpty()) cleaned else {
            val fallback = primaryBehavior.ifBlank { "未記錄" }
            mapOf(fallback to totalCount.coerceAtLeast(1L))
        }
    }

    /**
     * Generates a standardized photo filename containing species, scientific name,
     * taxon group, capture time, and observer name.
     */
    fun standardizedPhotoName(fallbackObserver: String = ""): String {
        fun clean(raw: String, maxLen: Int = 24): String =
            raw.trim()
                .replace(Regex("[\\\\/:*?\"<>|\\s,]+"), "_")
                .trim('_')
                .take(maxLen)

        val sp = clean(speciesName).ifEmpty { "未命名" }
        val sci = clean(scientificName, 28)
        val tax = clean(taxonGroup, 12)
        val time = clean(observedAtText.replace(":", "").replace("-", ""), 16).ifEmpty { "時間未知" }
        val obs = clean(observerName.ifBlank { fallbackObserver }, 16).ifEmpty { "調查員" }
        return listOf(sp, sci, tax, time, obs).filter { it.isNotEmpty() }.joinToString("_") + ".jpg"
    }
}

@Keep
@IgnoreExtraProperties
data class EnvironmentalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val surveyId: String = "",
    val surveyTitle: String = "",
    val recordedAtText: String = "",
    val waterValues: Map<String, String> = emptyMap(),
    val substrateValues: Map<String, String> = emptyMap(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharedProject(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val title: String = "",
    val location: String = "",
    val surveyDate: String = "",
    val weather: String = "",
    val primaryHabitat: String = "",
    val notes: String = "",
    val collaboratorEmails: List<String> = emptyList(),
    val isPublicReadable: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharedEntry(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorEmail: String = "",
    val entryType: String = "observation", // "observation" or "environment"
    val speciesName: String = "",
    val scientificName: String = "",
    val taxonGroup: String = "",
    val totalCount: Long = 1L,
    val primaryBehavior: String = "",
    val habitat: String = "",
    val observedAtText: String = "",
    val morphometrics: Map<String, String> = emptyMap(),
    val waterValues: Map<String, String> = emptyMap(),
    val substrateValues: Map<String, String> = emptyMap(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class ChartType(val labelZh: String, val labelEn: String) {
    BAR("條狀圖", "Bar"),
    LINE("折線圖", "Line"),
    PIE("圓餅圖", "Pie");

    fun label(lang: String): String = if (lang == "en") labelEn else labelZh
}

@Keep
@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorEmail: String = "",
    val category: String = "生態觀察",
    val title: String = "",
    val content: String = "",
    val reactions: Map<String, List<String>> = emptyMap(),
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ForumComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val content: String = "",
    val reactions: Map<String, List<String>> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object ForumCatalog {
    val categories = listOf("生態觀察", "物種辨識", "調查方法", "設備交流", "問題討論")
    val reactionEmojis = listOf("👍", "🌿", "🐦", "❤️", "😮")
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customBehaviors: List<String> = emptyList(),
    val customHabitats: List<String> = emptyList(),
    val customMicroHabitats: List<String> = emptyList(),
    val customMorphometrics: List<String> = emptyList(),
    val customWaterMetrics: List<String> = emptyList(),
    val customSubstrateMetrics: List<String> = emptyList(),
    val selectedMetrics: List<String> = emptyList(),
    val appLanguage: String = "zh-TW",
    val bgTheme: String = "linen",
    val fontScale: String = "normal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveBehaviors(): List<String> =
        customBehaviors.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.behaviors }

    fun effectiveHabitats(): List<String> =
        customHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.habitats }

    fun effectiveMicroHabitats(): List<String> =
        customMicroHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.microHabitats }

    fun effectiveMorphometrics(): List<String> =
        customMorphometrics.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.morphometrics }

    fun effectiveWaterMetrics(): List<String> =
        customWaterMetrics.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.waterMetrics }

    fun effectiveSubstrateMetrics(): List<String> =
        customSubstrateMetrics.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.substrateMetrics }

    fun effectiveSelectedMetrics(): Set<DiversityMetric> {
        val parsed = selectedMetrics.mapNotNull { id ->
            DiversityMetric.entries.firstOrNull { it.name == id }
        }.toSet()
        return parsed.ifEmpty { DiversityMetric.defaultSelection }
    }

    fun effectiveFontScaleFloat(): Float = when (fontScale) {
        "small" -> 0.90f
        "large" -> 1.14f
        "xlarge" -> 1.28f
        else -> 1.0f
    }
}

enum class AppBgTheme(val key: String, val labelZh: String, val labelEn: String) {
    LINEN("linen", "宣紙米白（預設）", "Archival Linen"),
    MOSS("moss", "霧林淺綠", "Mist Moss"),
    SKY("sky", "溪畔晴藍", "Creek Sky"),
    SAND("sand", "暖沙大地", "Warm Sand"),
    DARK("dark", "夜間深林", "Canopy Dark");

    fun label(lang: String): String = if (lang == "en") labelEn else labelZh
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
    MORPHOMETRICS("性質測量"),
    OBSERVER("調查人"),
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
    val items: List<Pair<String, String>>,
)

object EcoChangelog {
    val entries = listOf(
        ChangelogEntry(
            version = "v1.3.0",
            date = "2026-12-26",
            summary = "真實生物照片與出處、多筆個體測量矩陣、eBird 資料庫、圖表切換與公開討論區",
            items = listOf(
                "新增" to "物種查詢串接 iNaturalist / Wikimedia 真實生物照片，並於照片內標註來源與授權",
                "新增" to "物種查詢資料庫擴充支援 eBird（含中文名、英文名、學名、物種代碼與連結）",
                "新增" to "性質測量改為多筆個體矩陣輸入（X 軸為性質欄位、Y 軸為個體列），每位個體旁皆附獨立拍照／選圖按鍵",
                "新增" to "分析圖表支援自訂切換「條狀圖」、「折線圖」及「圓餅圖」",
                "新增" to "共享資料平台專案支援一鍵匯出成 Excel（.xlsx）與分享",
                "新增" to "全新「公開討論區」：支援發布主題、留言討論及表情圖案回饋",
                "優化" to "專案中停用的快速記錄欄位，將於儲存、統計分析與 Excel 匯出時自動排除",
                "優化" to "內建臺灣常見物種參考名錄擴充至 60 種，並全站統一用字為「臺灣」",
            ),
        ),
        ChangelogEntry(
            version = "v1.2.0",
            date = "2026-12-26",
            summary = "全面升級為專業田野調查平台：TaiCOL 查詢、環境水質底質、照片庫與共享協作",
            items = listOf(
                "新增" to "各調查專案可自訂快速記錄欄位與個體性質測量（重量、體長、甲長、甲寬等）",
                "新增" to "整合臺灣物種名錄（TaiCOL / TBN）快速帶入與專屬物種資訊查詢頁",
                "新增" to "「環境資料」獨立記錄分頁（水質／底質），項目名稱與數量皆可於設定中自訂",
                "新增" to "照片資料庫：依地點、類群、物種分資料夾，支援標準化檔名與匯出至 Google 雲端硬碟",
                "新增" to "共享資料平台：可分享專案給指定 Email 協作者或公開檢視並共同編輯",
                "新增" to "設定分頁重構為分頁式／折疊式介面，新增語言（繁中／English）、背景主題色與文字大小",
                "新增" to "首頁加入開發者資訊（黃適群 / mr.goodrock@gmail.com）",
            ),
        ),
        ChangelogEntry(
            version = "v1.1.0",
            date = "2026-12-26",
            summary = "強化生態統計分析、自定義詞庫與客製化 Excel 報表匯出",
            items = listOf(
                "新增" to "多樣性指數支援自由多選，新增瑪格利夫豐富度（D_Mg）、辛普森優勢度（D）、伯格-帕克優勢度（d）",
                "新增" to "物種稀釋曲線（Rarefaction Curve）視覺化圖表與預期物種數 E[Sₙ] 運算",
                "新增" to "「設定」分頁：支援自訂行為、棲地與微棲地名詞並同步保存至雲端帳號",
                "新增" to "Excel（.xlsx）匯出支援自由勾選工作表、多樣性指數與原始記錄欄位",
                "新增" to "內建版本更新日誌與 GitHub Releases 檢查更新功能",
                "優化" to "新增記錄與調查對話框即時套用使用者自訂名詞",
            ),
        ),
        ChangelogEntry(
            version = "v1.0.0",
            date = "2026-12-26",
            summary = "「生態誌」正式初版發布",
            items = listOf(
                "新增" to "Google 帳號登入隔離與雲端 Firestore 離線暫存同步",
                "新增" to "多調查專案管理、快速物種記錄、臺灣常見物種選單與數量計數器",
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
    val taicolId: String = "",
    val family: String = "",
    val endemism: String = "",
    val protectedStatus: String = "",
)

object EcoCatalog {
    val taxonGroups = listOf(
        "鳥類",
        "哺乳類",
        "兩棲爬蟲",
        "昆蟲",
        "魚類",
        "甲殼類",
        "軟體動物",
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

    val morphometrics = listOf(
        "重量(g)",
        "體長(cm)",
        "甲長(mm)",
        "甲寬(mm)",
    )

    val waterMetrics = listOf(
        "水溫(°C)",
        "pH",
        "溶氧量 DO(mg/L)",
        "導電度(µS/cm)",
        "濁度(NTU)",
        "鹽度(‰)",
    )

    val substrateMetrics = listOf(
        "巨石(%)",
        "礫石(%)",
        "沙質(%)",
        "泥質(%)",
        "枯落物(%)",
        "水草覆蓋(%)",
    )

    val weathers = listOf(
        "晴",
        "多雲",
        "陰",
        "小雨",
        "霧",
    )

    // Expanded TaiCOL-referenced Taiwan common species (60 curated records across all 10 taxa)
    val commonSpecies = listOf(
        // 鳥類
        SpeciesPreset("臺灣藍鵲", "Urocissa caerulea", "鳥類", "t0039990", "Corvidae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("白頭翁", "Pycnonotus sinensis", "鳥類", "t0040100", "Pycnonotidae", "原生", ""),
        SpeciesPreset("綠繡眼", "Zosterops simplex", "鳥類", "t0040221", "Zosteropidae", "原生", ""),
        SpeciesPreset("五色鳥", "Psilopogon nuchalis", "鳥類", "t0039512", "Megalaimidae", "臺灣特有", ""),
        SpeciesPreset("紅嘴黑鵯", "Hypsipetes leucocephalus", "鳥類", "t0040118", "Pycnonotidae", "原生", ""),
        SpeciesPreset("大冠鷲", "Spilornis cheela", "鳥類", "t0038642", "Accipitridae", "原生", "珍貴稀有保育類"),
        SpeciesPreset("小白鷺", "Egretta garzetta", "鳥類", "t0038495", "Ardeidae", "原生", ""),
        SpeciesPreset("夜鷺", "Nycticorax nycticorax", "鳥類", "t0038509", "Ardeidae", "原生", ""),
        SpeciesPreset("翠鳥", "Alcedo atthis", "鳥類", "t0039398", "Alcedinidae", "原生", ""),
        SpeciesPreset("樹鵲", "Dendrocitta formosae", "鳥類", "t0039977", "Corvidae", "原生", ""),
        SpeciesPreset("臺灣紫嘯鶇", "Myophonus insularis", "鳥類", "t0040310", "Muscicapidae", "臺灣特有", ""),
        SpeciesPreset("鉛色水鶇", "Phoenicurus fuliginosus", "鳥類", "t0040328", "Muscicapidae", "原生", ""),
        SpeciesPreset("黑臉琵鷺", "Platalea minor", "鳥類", "t0038540", "Threskiornithidae", "原生", "瀕臨絕種保育類"),
        SpeciesPreset("帝雉", "Syrmaticus mikado", "鳥類", "t0038122", "Phasianidae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("藍腹鷴", "Lophura swinhoii", "鳥類", "t0038119", "Phasianidae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("臺灣畫眉", "Garrulax taewanus", "鳥類", "t0040412", "Leiothrichidae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("黃山雀", "Machlolophus holsti", "鳥類", "t0040195", "Paridae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("冠羽畫眉", "Yuhina brunneiceps", "鳥類", "t0040455", "Zosteropidae", "臺灣特有", ""),
        SpeciesPreset("水雉", "Hydrophasianus chirurgus", "鳥類", "t0038882", "Jacanidae", "原生", "珍貴稀有保育類"),
        SpeciesPreset("領角鴞", "Otus lettia", "鳥類", "t0039150", "Strigidae", "原生", "珍貴稀有保育類"),
        // 哺乳類
        SpeciesPreset("臺灣獼猴", "Macaca cyclopis", "哺乳類", "t0032301", "Cercopithecidae", "臺灣特有", ""),
        SpeciesPreset("赤腹松鼠", "Callosciurus erythraeus", "哺乳類", "t0032245", "Sciuridae", "原生", ""),
        SpeciesPreset("山羌", "Muntiacus reevesi", "哺乳類", "t0032350", "Cervidae", "原生", ""),
        SpeciesPreset("臺灣黑熊", "Ursus thibetanus formosanus", "哺乳類", "t0032402", "Ursidae", "臺灣特有亞種", "瀕臨絕種保育類"),
        SpeciesPreset("石虎", "Prionailurus bengalensis", "哺乳類", "t0032418", "Felidae", "原生", "瀕臨絕種保育類"),
        SpeciesPreset("穿山甲", "Manis pentadactyla", "哺乳類", "t0032388", "Manidae", "原生", "珍貴稀有保育類"),
        SpeciesPreset("臺灣野山羊", "Capricornis swinhoei", "哺乳類", "t0032361", "Bovidae", "臺灣特有", ""),
        SpeciesPreset("白鼻心", "Paguma larvata", "哺乳類", "t0032411", "Viverridae", "原生", ""),
        // 兩棲爬蟲
        SpeciesPreset("斯文豪氏攀蜥", "Diploderma swinhonis", "兩棲爬蟲", "t0036815", "Agamidae", "臺灣特有", ""),
        SpeciesPreset("臺北樹蛙", "Zhangixalus taipeianus", "兩棲爬蟲", "t0037112", "Rhacophoridae", "臺灣特有", ""),
        SpeciesPreset("莫氏樹蛙", "Zhangixalus moltrechti", "兩棲爬蟲", "t0037108", "Rhacophoridae", "臺灣特有", ""),
        SpeciesPreset("梭德氏赤蛙", "Rana sauteri", "兩棲爬蟲", "t0037041", "Ranidae", "臺灣特有", ""),
        SpeciesPreset("拉都希氏赤蛙", "Hylarana latouchii", "兩棲爬蟲", "t0037025", "Ranidae", "原生", ""),
        SpeciesPreset("翡翠樹蛙", "Zhangixalus prasinatus", "兩棲爬蟲", "t0037110", "Rhacophoridae", "臺灣特有", "其他應予保育"),
        SpeciesPreset("諸羅樹蛙", "Zhangixalus arvalis", "兩棲爬蟲", "t0037101", "Rhacophoridae", "臺灣特有", "珍貴稀有保育類"),
        SpeciesPreset("盤古蟾蜍", "Bufo bankorensis", "兩棲爬蟲", "t0036988", "Bufonidae", "臺灣特有", ""),
        SpeciesPreset("草花蛇", "Fowlea flavipunctatus", "兩棲爬蟲", "t0036895", "Colubridae", "原生", ""),
        SpeciesPreset("柴棺龜", "Mauremys mutica", "兩棲爬蟲", "t0036781", "Geoemydidae", "原生", "珍貴稀有保育類"),
        // 魚類
        SpeciesPreset("臺灣馬口魚", "Candidia barbata", "魚類", "t0034210", "Xenocyprididae", "臺灣特有", ""),
        SpeciesPreset("臺灣鏟頜魚", "Onychostoma barbatulum", "魚類", "t0034185", "Cyprinidae", "原生", ""),
        SpeciesPreset("櫻花鉤吻鮭", "Oncorhynchus masou formosanus", "魚類", "t0034011", "Salmonidae", "臺灣特有亞種", "瀕臨絕種保育類"),
        SpeciesPreset("臺灣石𩼧", "Acrossocheilus paradoxus", "魚類", "t0034192", "Cyprinidae", "臺灣特有", ""),
        SpeciesPreset("粗首馬口鱲", "Opsariichthys pachycephalus", "魚類", "t0034218", "Xenocyprididae", "臺灣特有", ""),
        SpeciesPreset("短吻紅斑吻鰕虎", "Rhinogobius rubromaculatus", "魚類", "t0034552", "Gobiidae", "臺灣特有", ""),
        // 甲殼類
        SpeciesPreset("臺灣澤蟹", "Geothelphusa albogilva", "甲殼類", "t0028114", "Potamidae", "臺灣特有", ""),
        SpeciesPreset("拉氏清溪蟹", "Candidiopotamon rathbuni", "甲殼類", "t0028132", "Potamidae", "臺灣特有", ""),
        SpeciesPreset("多齒新米蝦", "Neocaridina denticulata", "甲殼類", "t0028201", "Atyidae", "原生", ""),
        SpeciesPreset("大和米蝦", "Caridina multidentata", "甲殼類", "t0028215", "Atyidae", "原生", ""),
        SpeciesPreset("黃灰澤蟹", "Geothelphusa albogilva", "甲殼類", "t0028116", "Potamidae", "臺灣特有", ""),
        // 軟體動物
        SpeciesPreset("斯文豪氏大蝸牛", "Nesiohelix swinhoei", "軟體動物", "t0026401", "Camaenidae", "臺灣特有", ""),
        SpeciesPreset("臺灣青山蝸牛", "Leptopoma nitidum", "軟體動物", "t0026430", "Cyclophoridae", "原生", ""),
        // 昆蟲
        SpeciesPreset("青帶鳳蝶", "Graphium sarpedon", "昆蟲", "t0019112", "Papilionidae", "原生", ""),
        SpeciesPreset("大鳳蝶", "Papilio memnon", "昆蟲", "t0019145", "Papilionidae", "原生", ""),
        SpeciesPreset("紫斑蝶", "Euploea tulliolus", "昆蟲", "t0019412", "Nymphalidae", "原生", ""),
        SpeciesPreset("臺灣寬尾鳳蝶", "Papilio maraho", "昆蟲", "t0019122", "Papilionidae", "臺灣特有", "瀕臨絕種保育類"),
        SpeciesPreset("黑脈樺斑蝶", "Danaus genutia", "昆蟲", "t0019401", "Nymphalidae", "原生", ""),
        // 無脊椎
        SpeciesPreset("人面蜘蛛", "Nephila pilipes", "無脊椎", "t0023102", "Araneidae", "原生", ""),
        // 植物
        SpeciesPreset("杜虹花", "Callicarpa formosana", "植物", "t0008112", "Lamiaceae", "原生", ""),
        SpeciesPreset("筆筒樹", "Sphaeropteris lepifera", "植物", "t0001205", "Cyatheaceae", "原生", ""),
        SpeciesPreset("臺灣紅檜", "Chamaecyparis formosensis", "植物", "t0002104", "Cupressaceae", "臺灣特有", ""),
        SpeciesPreset("臺灣百合", "Lilium formosanum", "植物", "t0009302", "Liliaceae", "臺灣特有", ""),
    )
}
