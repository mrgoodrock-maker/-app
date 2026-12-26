package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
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
import com.example.data.AppUpdater
import com.example.data.EcoChangelog
import com.example.data.ReleaseInfo
import com.example.data.UpdateCheckResult
import com.example.ui.components.FieldBadge
import com.example.ui.components.SectionHeader
import kotlinx.coroutines.launch

private enum class TermCategory(val label: String, val hint: String) {
    BEHAVIOR("行為名詞", "例如：求偶展示、夜棲、育雛餵食"),
    HABITAT("棲地名詞", "例如：亞高山針葉林、紅樹林沼澤"),
    MICRO_HABITAT("微棲地名詞", "例如：枯立木樹洞、苔蘚岩面"),
}

@Composable
fun SettingsScreen(
    userDisplayName: String,
    userEmail: String,
    behaviors: List<String>,
    habitats: List<String>,
    microHabitats: List<String>,
    hasCustomBehaviors: Boolean,
    hasCustomHabitats: Boolean,
    hasCustomMicroHabitats: Boolean,
    isSaving: Boolean,
    onSaveBehaviors: (List<String>) -> Unit,
    onSaveHabitats: (List<String>) -> Unit,
    onSaveMicroHabitats: (List<String>) -> Unit,
    onResetAllTerminology: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    var selectedCategoryIdx by remember { mutableIntStateOf(0) }
    val selectedCategory = TermCategory.entries[selectedCategoryIdx]

    val currentList = when (selectedCategory) {
        TermCategory.BEHAVIOR -> behaviors
        TermCategory.HABITAT -> habitats
        TermCategory.MICRO_HABITAT -> microHabitats
    }
    val currentIsCustom = when (selectedCategory) {
        TermCategory.BEHAVIOR -> hasCustomBehaviors
        TermCategory.HABITAT -> hasCustomHabitats
        TermCategory.MICRO_HABITAT -> hasCustomMicroHabitats
    }
    val saveCurrent: (List<String>) -> Unit = when (selectedCategory) {
        TermCategory.BEHAVIOR -> onSaveBehaviors
        TermCategory.HABITAT -> onSaveHabitats
        TermCategory.MICRO_HABITAT -> onSaveMicroHabitats
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var newTermInput by remember { mutableStateOf("") }
    var editingTermPair by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var updateStatusIsError by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeader(
                title = "設定與更新日誌",
                subtitle = "自訂生態詞庫、管理帳號並檢視版本更新",
                trailing = {
                    FieldBadge(
                        text = "v${BuildConfig.VERSION_NAME}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                },
            )
        }

        // Custom Terminology Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "自定義棲地與行為名詞",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "雲端同步保存，新增記錄與調查專案會即時套用",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Category selector chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TermCategory.entries.forEachIndexed { idx, cat ->
                            FilterChip(
                                selected = selectedCategoryIdx == idx,
                                onClick = {
                                    selectedCategoryIdx = idx
                                    newTermInput = ""
                                },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("term_category_${cat.name.lowercase()}"),
                            )
                        }
                    }

                    // Add new term input row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newTermInput,
                            onValueChange = { newTermInput = it.take(40) },
                            label = { Text("新增${selectedCategory.label}") },
                            placeholder = { Text(selectedCategory.hint) },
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
                                    currentList.size >= 40 -> onNotify("每個類別最多可設定 40 個名詞", true)
                                    currentList.any { it.equals(trimmed, ignoreCase = false) } ->
                                        onNotify("清單中已有「$trimmed」", true)
                                    else -> {
                                        saveCurrent(currentList + trimmed)
                                        newTermInput = ""
                                    }
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("add_custom_term_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("新增")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "目前共 ${currentList.size} / 40 項${if (currentIsCustom) "（已自訂）" else "（預設詞庫）"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { showResetConfirm = true },
                            enabled = !isSaving && (hasCustomBehaviors || hasCustomHabitats || hasCustomMicroHabitats),
                            modifier = Modifier.testTag("reset_terms_button"),
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("恢復預設名詞")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            currentList.forEachIndexed { idx, term ->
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
                                                editingTermPair = idx to term
                                                renameInput = term
                                            },
                                            enabled = !isSaving,
                                        ) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "重新命名 $term",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (currentList.size <= 1) {
                                                    onNotify("每個類別至少須保留 1 個名詞", true)
                                                } else {
                                                    val next = currentList.filterIndexed { i, _ -> i != idx }
                                                    saveCurrent(next)
                                                }
                                            },
                                            enabled = !isSaving,
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "刪除 $term",
                                                tint = if (currentList.size > 1) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                                if (idx < currentList.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }

                    Text(
                        text = "提示：修改或刪除名詞不會更動過去已儲存的歷史觀察記錄。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // App Update Card (GitHub Releases)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_update_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "檢查版本更新",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "來源：GitHub Releases（${AppUpdater.GITHUB_REPO}）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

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
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("檢查中…")
                            } else {
                                Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("檢查更新")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val opened = AppUpdater.openDownloadPage(context, AppUpdater.RELEASES_PAGE_URL)
                                if (!opened) {
                                    onNotify("無法開啟瀏覽器，請手動前往 GitHub Releases", true)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_releases_button"),
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("前往下載", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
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

                    Text(
                        text = "檢查到新版後將開啟瀏覽器下載 APK，下載完成即可直接安裝（相同簽章金鑰可免移除覆蓋更新）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Changelog Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("changelog_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "版本更新日誌",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "目前版本：v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = entry.version,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (idx == 0) {
                                            FieldBadge(
                                                text = "最新",
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                    Text(
                                        text = entry.date,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = entry.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                entry.items.forEach { (tag, desc) ->
                                    val (badgeBg, badgeFg) = when (tag) {
                                        "新增" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        "優化" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FieldBadge(
                                            text = tag,
                                            containerColor = badgeBg,
                                            contentColor = badgeFg,
                                        )
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = userDisplayName.take(1).uppercase().ifBlank { "U" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "生態調查員" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                        Text("登出 Google 帳號")
                    }
                }
            }
        }
    }

    if (editingTermPair != null) {
        val (editIdx, oldTerm) = editingTermPair!!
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
            dismissButton = {
                TextButton(onClick = { editingTermPair = null }) { Text("取消") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInput.trim()
                        when {
                            trimmed.isEmpty() -> onNotify("名稱不可為空白", true)
                            currentList.anyIndexedDuplicate(editIdx, trimmed) ->
                                onNotify("清單中已有「$trimmed」", true)
                            else -> {
                                val next = currentList.toMutableList().apply { this[editIdx] = trimmed }
                                saveCurrent(next)
                                editingTermPair = null
                            }
                        }
                    },
                ) {
                    Text("儲存")
                }
            },
        )
    }

    if (availableRelease != null) {
        val release = availableRelease!!
        val downloadTarget = release.apkDownloadUrl ?: release.htmlUrl
        AlertDialog(
            onDismissRequest = { availableRelease = null },
            icon = {
                Icon(
                    Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("發現新版本 ${release.versionTag}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = release.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (release.publishedDate.isNotBlank()) {
                        Text(
                            text = "發布日期：${release.publishedDate}（目前安裝：v${BuildConfig.VERSION_NAME}）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = release.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (release.apkDownloadUrl == null) {
                        Text(
                            text = "此 Release 尚未偵測到 APK 附件，點擊按鈕將開啟 Release 頁面。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { availableRelease = null }) {
                    Text("稍後再說")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val opened = AppUpdater.openDownloadPage(context, downloadTarget)
                        if (!opened) {
                            onNotify("無法開啟下載連結", true)
                        }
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
            title = { Text("恢復預設生態名詞？") },
            text = {
                Text("這將把行為、棲地與微棲地名詞全部還原為系統預設詞庫，已記錄的歷史觀察資料不會受到影響。")
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("取消") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllTerminology()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Text("確認還原")
                }
            },
        )
    }
}

private fun List<String>.anyIndexedDuplicate(excludeIndex: Int, value: String): Boolean =
    this.indices.any { it != excludeIndex && this[it] == value }
