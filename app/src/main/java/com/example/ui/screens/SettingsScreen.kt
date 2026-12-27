package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppBgTheme
import com.example.data.AppUpdater
import com.example.data.EcoChangelog
import com.example.data.ReleaseInfo
import com.example.data.UpdateCheckResult
import com.example.ui.components.FieldBadge
import com.example.ui.components.SectionHeader
import kotlinx.coroutines.launch

private enum class TermCategory(val labelZh: String, val labelEn: String, val hint: String) {
    BEHAVIOR("行為名詞", "Behaviors", "例如：求偶展示、夜棲、育雛餵食"),
    HABITAT("棲地名詞（含專案主要棲地）", "Habitats", "例如：亞高山針葉林、紅樹林沼澤"),
    MICRO_HABITAT("微棲地名詞", "Micro-habitats", "例如：枯立木樹洞、苔蘚岩面"),
    MORPHOMETRICS("個體性質測量欄位", "Morphometrics", "例如：頭胸長(mm)、翼長(cm)、尾長(cm)"),
    WATER("環境水質項目", "Water Metrics", "例如：氨氮(mg/L)、流速(m/s)、水位(cm)"),
    SUBSTRATE("環境底質項目", "Substrate Metrics", "例如：卵石(%)、藻類覆蓋(%)");

    fun label(isEn: Boolean): String = if (isEn) labelEn else labelZh
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userDisplayName: String,
    userEmail: String,
    behaviors: List<String>,
    habitats: List<String>,
    microHabitats: List<String>,
    morphometrics: List<String>,
    waterMetrics: List<String>,
    substrateMetrics: List<String>,
    hasCustomBehaviors: Boolean,
    hasCustomHabitats: Boolean,
    hasCustomMicroHabitats: Boolean,
    hasCustomMorphometrics: Boolean,
    hasCustomWaterMetrics: Boolean,
    hasCustomSubstrateMetrics: Boolean,
    appLanguage: String,
    bgTheme: String,
    fontScale: String,
    isSaving: Boolean,
    onSaveBehaviors: (List<String>) -> Unit,
    onSaveHabitats: (List<String>) -> Unit,
    onSaveMicroHabitats: (List<String>) -> Unit,
    onSaveMorphometrics: (List<String>) -> Unit,
    onSaveWaterMetrics: (List<String>) -> Unit,
    onSaveSubstrateMetrics: (List<String>) -> Unit,
    onSaveAppearance: (appLanguage: String?, bgTheme: String?, fontScale: String?) -> Unit,
    onResetAllTerminology: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val isEn = appLanguage == "en"
    var activeTab by remember { mutableIntStateOf(0) } // 0=外觀, 1=名詞與欄位, 2=系統與更新
    var expandedCategory by remember { mutableStateOf<TermCategory?>(TermCategory.BEHAVIOR) }
    var newTermInput by remember { mutableStateOf("") }
    var editingTermPair by remember { mutableStateOf<Triple<TermCategory, Int, String>?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var updateStatusIsError by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    fun listFor(cat: TermCategory): List<String> = when (cat) {
        TermCategory.BEHAVIOR -> behaviors
        TermCategory.HABITAT -> habitats
        TermCategory.MICRO_HABITAT -> microHabitats
        TermCategory.MORPHOMETRICS -> morphometrics
        TermCategory.WATER -> waterMetrics
        TermCategory.SUBSTRATE -> substrateMetrics
    }

    fun isCustomFor(cat: TermCategory): Boolean = when (cat) {
        TermCategory.BEHAVIOR -> hasCustomBehaviors
        TermCategory.HABITAT -> hasCustomHabitats
        TermCategory.MICRO_HABITAT -> hasCustomMicroHabitats
        TermCategory.MORPHOMETRICS -> hasCustomMorphometrics
        TermCategory.WATER -> hasCustomWaterMetrics
        TermCategory.SUBSTRATE -> hasCustomSubstrateMetrics
    }

    fun saveFor(cat: TermCategory, next: List<String>) = when (cat) {
        TermCategory.BEHAVIOR -> onSaveBehaviors(next)
        TermCategory.HABITAT -> onSaveHabitats(next)
        TermCategory.MICRO_HABITAT -> onSaveMicroHabitats(next)
        TermCategory.MORPHOMETRICS -> onSaveMorphometrics(next)
        TermCategory.WATER -> onSaveWaterMetrics(next)
        TermCategory.SUBSTRATE -> onSaveSubstrateMetrics(next)
    }

    val anyCustom = hasCustomBehaviors || hasCustomHabitats || hasCustomMicroHabitats ||
        hasCustomMorphometrics || hasCustomWaterMetrics || hasCustomSubstrateMetrics

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = if (isEn) "Settings" else "設定與更新日誌",
                subtitle = if (isEn) "Appearance, custom terms & system updates" else "分頁整理外觀、自訂詞庫與版本更新",
                trailing = {
                    FieldBadge(
                        text = "v${BuildConfig.VERSION_NAME}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                },
            )
        }

        // Top Segmented Tabs
        item {
            val labels = if (isEn) listOf("Display", "Terms", "System") else listOf("顯示外觀", "名詞與欄位", "系統與更新")
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_segmented_tabs"),
            ) {
                labels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = labels.size),
                        modifier = Modifier.testTag("settings_tab_$idx"),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (activeTab) {
            0 -> {
                // Appearance Tab: Language, Background Theme, Font Size
                item {
                    SettingsCard(
                        icon = { Icon(Icons.Outlined.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (isEn) "Display Language" else "顯示文字語言",
                        subtitle = if (isEn) "Syncs with your account" else "立即套用並同步至您的帳號",
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("zh-TW" to "繁體中文", "en" to "English").forEach { (code, label) ->
                                FilterChip(
                                    selected = appLanguage == code,
                                    onClick = { onSaveAppearance(code, null, null) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("lang_chip_$code"),
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsCard(
                        icon = { Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (isEn) "Background Color Theme" else "背景顏色主題",
                        subtitle = if (isEn) "Choose a comfortable palette for field use" else "依戶外或夜間調查環境挑選柔和配色",
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppBgTheme.entries.forEach { themeOpt ->
                                FilterChip(
                                    selected = bgTheme == themeOpt.key,
                                    onClick = { onSaveAppearance(null, themeOpt.key, null) },
                                    label = { Text(themeOpt.label(appLanguage)) },
                                    modifier = Modifier.testTag("theme_chip_${themeOpt.key}"),
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsCard(
                        icon = { Icon(Icons.Outlined.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (isEn) "Text Size" else "文字大小",
                        subtitle = if (isEn) "Adjust readability across all screens" else "調整全站字體縮放比例以提升戶外可讀性",
                    ) {
                        val scales = listOf(
                            "small" to (if (isEn) "Small" else "小"),
                            "normal" to (if (isEn) "Normal" else "標準"),
                            "large" to (if (isEn) "Large" else "大"),
                            "xlarge" to (if (isEn) "X-Large" else "特大"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            scales.forEach { (key, label) ->
                                FilterChip(
                                    selected = fontScale == key,
                                    onClick = { onSaveAppearance(null, null, key) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("font_chip_$key"),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isEn) "Preview: Taiwan Blue Magpie (Urocissa caerulea) · H' = 1.84"
                                else "預覽：臺灣藍鵲（Urocissa caerulea）· 香農多樣性 H' = 1.84",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            1 -> {
                // Collapsible Custom Terms & Fields Tab
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isEn) "Tap any section to expand & edit" else "點選各類別即可展開新增、改名或刪除",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { showResetConfirm = true },
                            enabled = !isSaving && anyCustom,
                            modifier = Modifier.testTag("reset_terms_button"),
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isEn) "Reset All" else "全部還原預設")
                        }
                    }
                }

                TermCategory.entries.forEach { cat ->
                    item(key = cat.name) {
                        val expanded = expandedCategory == cat
                        val list = listFor(cat)
                        val customized = isCustomFor(cat)

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedCategory = if (expanded) null else cat
                                            newTermInput = ""
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("term_accordion_${cat.name.lowercase()}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.label(isEn),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${list.size} / 40 ${if (customized) "（已自訂）" else "（預設）"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (customized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = if (expanded) "收合" else "展開",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = newTermInput,
                                                onValueChange = { newTermInput = it.take(40) },
                                                label = { Text(if (isEn) "Add item" else "新增項目") },
                                                placeholder = { Text(cat.hint) },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("custom_term_input"),
                                            )
                                            Button(
                                                onClick = {
                                                    val trimmed = newTermInput.trim()
                                                    when {
                                                        trimmed.isEmpty() -> onNotify("請輸入名詞內容", true)
                                                        list.size >= 40 -> onNotify("每個類別最多可設定 40 項", true)
                                                        list.any { it == trimmed } -> onNotify("清單中已有「$trimmed」", true)
                                                        else -> {
                                                            saveFor(cat, list + trimmed)
                                                            newTermInput = ""
                                                        }
                                                    }
                                                },
                                                enabled = !isSaving,
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .height(54.dp)
                                                    .testTag("add_custom_term_button"),
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (isEn) "Add" else "新增")
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column {
                                                list.forEachIndexed { idx, term ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Text(
                                                            text = term,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            IconButton(
                                                                onClick = {
                                                                    editingTermPair = Triple(cat, idx, term)
                                                                    renameInput = term
                                                                },
                                                                enabled = !isSaving,
                                                            ) {
                                                                Icon(Icons.Outlined.Edit, contentDescription = "重新命名 $term", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    if (list.size <= 1) {
                                                                        onNotify("每個類別至少須保留 1 項", true)
                                                                    } else {
                                                                        saveFor(cat, list.filterIndexed { i, _ -> i != idx })
                                                                    }
                                                                },
                                                                enabled = !isSaving,
                                                            ) {
                                                                Icon(
                                                                    Icons.Outlined.DeleteOutline,
                                                                    contentDescription = "刪除 $term",
                                                                    tint = if (list.size > 1) MaterialTheme.colorScheme.error
                                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                                    modifier = Modifier.size(20.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (idx < list.lastIndex) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // System & Updates Tab: GitHub Releases Updater + Changelog + Account
                item {
                    SettingsCard(
                        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (isEn) "Check for Updates" else "檢查版本更新",
                        subtitle = "GitHub Releases（${AppUpdater.GITHUB_REPO}）",
                        modifier = Modifier.testTag("app_update_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (!isCheckingUpdate) {
                                        isCheckingUpdate = true
                                        updateStatusText = null
                                        updateStatusIsError = false
                                        scope.launch {
                                            val result = AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                                            isCheckingUpdate = false
                                            when (result) {
                                                is UpdateCheckResult.UpdateAvailable -> {
                                                    availableRelease = result.release
                                                    updateStatusText = "發現新版 ${result.release.versionTag}！"
                                                    updateStatusIsError = false
                                                }
                                                is UpdateCheckResult.UpToDate -> {
                                                    updateStatusText = "目前已是最新版本（v${result.currentVersion} / 線上 ${result.latestTag}）"
                                                    updateStatusIsError = false
                                                    onNotify("目前已是最新版本", false)
                                                }
                                                is UpdateCheckResult.NotFound -> {
                                                    updateStatusText = result.message
                                                    updateStatusIsError = true
                                                }
                                                is UpdateCheckResult.Error -> {
                                                    updateStatusText = result.message
                                                    updateStatusIsError = true
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !isCheckingUpdate,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("check_update_button"),
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isEn) "Checking…" else "檢查中…")
                                } else {
                                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isEn) "Check Update" else "檢查更新")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val opened = AppUpdater.openDownloadPage(context, AppUpdater.RELEASES_PAGE_URL)
                                    if (!opened) onNotify("無法開啟瀏覽器，請手動前往 GitHub Releases", true)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_releases_button"),
                            ) {
                                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEn) "Releases" else "前往下載", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (!updateStatusText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (updateStatusIsError) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!updateStatusIsError) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = updateStatusText.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (updateStatusIsError) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Changelog Card
                item {
                    SettingsCard(
                        icon = { Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (isEn) "Changelog" else "版本更新日誌",
                        subtitle = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        modifier = Modifier.testTag("changelog_card"),
                    ) {
                        EcoChangelog.entries.forEachIndexed { idx, entry ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (idx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (idx == 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(entry.version, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            if (idx == 0) {
                                                FieldBadge("最新", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                                            }
                                        }
                                        Text(entry.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    entry.items.forEach { (tag, desc) ->
                                        val (bg, fg) = when (tag) {
                                            "新增" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                            "優化" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                            else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FieldBadge(tag, bg, fg)
                                            Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Account Card
                item {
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = userDisplayName.take(1).uppercase().ifBlank { "U" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(userDisplayName.ifBlank { "生態調查員" }, style = MaterialTheme.typography.titleSmall)
                                    if (userEmail.isNotBlank()) {
                                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_sign_out_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isEn) "Sign Out" else "登出 Google 帳號")
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingTermPair != null) {
        val (cat, editIdx, oldTerm) = editingTermPair!!
        val list = listFor(cat)
        AlertDialog(
            onDismissRequest = { editingTermPair = null },
            title = { Text("重新命名「$oldTerm」") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it.take(40) },
                    label = { Text("新名稱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = { TextButton(onClick = { editingTermPair = null }) { Text("取消") } },
            confirmButton = {
                Button(onClick = {
                    val trimmed = renameInput.trim()
                    when {
                        trimmed.isEmpty() -> onNotify("名稱不可為空白", true)
                        list.anyIndexedDuplicate(editIdx, trimmed) -> onNotify("清單中已有「$trimmed」", true)
                        else -> {
                            saveFor(cat, list.toMutableList().apply { this[editIdx] = trimmed })
                            editingTermPair = null
                        }
                    }
                }) { Text("儲存") }
            },
        )
    }

    if (availableRelease != null) {
        val release = availableRelease!!
        val downloadTarget = release.apkDownloadUrl ?: release.htmlUrl
        AlertDialog(
            onDismissRequest = { availableRelease = null },
            icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("發現新版本 ${release.versionTag}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(release.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (release.publishedDate.isNotBlank()) {
                        Text("發布日期：${release.publishedDate}（目前安裝：v${BuildConfig.VERSION_NAME}）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                        Text(release.notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            },
            dismissButton = { TextButton(onClick = { availableRelease = null }) { Text("稍後再說") } },
            confirmButton = {
                Button(
                    onClick = {
                        if (!AppUpdater.openDownloadPage(context, downloadTarget)) onNotify("無法開啟下載連結", true)
                        availableRelease = null
                    },
                    modifier = Modifier.testTag("download_update_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (release.apkDownloadUrl != null) "前往下載 APK" else "開啟 Release 頁")
                }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("恢復所有預設名詞與項目？") },
            text = { Text("這將把行為、棲地、微棲地、性質測量、水質與底質項目全部還原為預設值，歷史記錄不會受影響。") },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("取消") } },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllTerminology()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                ) { Text("確認還原") }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon()
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            content()
        }
    }
}

private fun List<String>.anyIndexedDuplicate(excludeIndex: Int, value: String): Boolean =
    this.indices.any { it != excludeIndex && this[it] == value }
