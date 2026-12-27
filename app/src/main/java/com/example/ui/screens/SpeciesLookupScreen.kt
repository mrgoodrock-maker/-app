package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.AppUpdater
import com.example.data.EBirdApi
import com.example.data.TaicolApi
import com.example.data.TaicolSpecies
import com.example.ui.components.AttributedSpeciesPhoto
import com.example.ui.components.FieldBadge
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private enum class SpeciesSourceFilter(val label: String) {
    ALL("全部"),
    TAICOL("TaiCOL"),
    EBIRD("eBird"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesLookupContent(
    onApplySpecies: (commonName: String, scientificName: String, taxonGroup: String) -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceFilter by remember { mutableStateOf(SpeciesSourceFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isOnlineResult by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(TaicolApi.localSearch("")) }
    var selectedSpecies by remember { mutableStateOf<TaicolSpecies?>(null) }

    fun loadDefaultForSource(source: SpeciesSourceFilter) {
        isOnlineResult = false
        results = when (source) {
            SpeciesSourceFilter.ALL -> {
                (TaicolApi.localSearch("") + EBirdApi.taiwanBirdFallback.map { it.toTaicolSpecies() })
                    .distinctBy { it.scientificName.lowercase().ifBlank { it.commonName } }
            }
            SpeciesSourceFilter.TAICOL -> TaicolApi.localSearch("")
            SpeciesSourceFilter.EBIRD -> EBirdApi.taiwanBirdFallback.map { it.toTaicolSpecies() }
        }
    }

    fun performSearch(targetSource: SpeciesSourceFilter = sourceFilter) {
        val q = query.trim()
        if (q.isEmpty()) {
            loadDefaultForSource(targetSource)
            return
        }
        isSearching = true
        scope.launch {
            val taicolDef = async<Pair<List<TaicolSpecies>, Boolean>> {
                if (targetSource == SpeciesSourceFilter.EBIRD) Pair(emptyList<TaicolSpecies>(), false)
                else TaicolApi.searchSpecies(q)
            }
            val ebirdDef = async<Pair<List<TaicolSpecies>, Boolean>> {
                if (targetSource == SpeciesSourceFilter.TAICOL) Pair(emptyList<TaicolSpecies>(), false)
                else EBirdApi.searchBirds(q).let { (list, online) ->
                    list.map { it.toTaicolSpecies() } to online
                }
            }
            val (taicolItems, taicolOnline) = taicolDef.await()
            val (ebirdItems, ebirdOnline) = ebirdDef.await()
            val merged = (taicolItems + ebirdItems)
                .distinctBy { "${it.sourceDatabase}_${it.scientificName.lowercase()}_${it.commonName}" }
            isSearching = false
            isOnlineResult = taicolOnline || ebirdOnline
            results = merged
            if (!isOnlineResult && merged.isEmpty()) {
                onNotify("離線名錄找不到「$q」，請確認網路連線後再試", true)
            }
        }
    }

    LaunchedEffect(Unit) {
        loadDefaultForSource(sourceFilter)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "物種查詢（TaiCOL 臺灣物種名錄 + eBird）",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "整合 TaiCOL / TBN 與 eBird 鳥類名錄查詢，並自動帶入 iNaturalist / Wikimedia 真實授權生物照片與出處標註。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FieldBadge(
                        text = if (isOnlineResult) "線上即時名錄" else "內建參考名錄（離線可用）",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(
                        onClick = { AppUpdater.openDownloadPage(context, "https://taicol.tw/zh-hant/") },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TaiCOL", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { AppUpdater.openDownloadPage(context, "https://ebird.org/region/TW") },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("eBird", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Database Source Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpeciesSourceFilter.entries.forEach { src ->
                FilterChip(
                    selected = sourceFilter == src,
                    onClick = {
                        sourceFilter = src
                        selectedSpecies = null
                        if (query.isBlank()) loadDefaultForSource(src) else performSearch(src)
                    },
                    label = { Text(src.label) },
                    modifier = Modifier.testTag("species_source_${src.name.lowercase()}"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("輸入俗名、英文名或學名，如：藍鵲、黑臉琵鷺、Urocissa") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            query = ""
                            loadDefaultForSource(sourceFilter)
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "清除")
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { performSearch() }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("taicol_search_input"),
            )
            Button(
                onClick = { performSearch() },
                enabled = !isSearching,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("taicol_search_button"),
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("查詢")
                }
            }
        }

        selectedSpecies?.let { sp ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AttributedSpeciesPhoto(
                        scientificName = sp.scientificName,
                        commonName = sp.commonName,
                        height = 200.dp,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sp.commonName, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            if (sp.scientificName.isNotBlank()) {
                                Text(sp.scientificName, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                            }
                        }
                        IconButton(onClick = { selectedSpecies = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = "關閉詳情")
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val isEbird = sp.sourceDatabase.equals("eBird", ignoreCase = true)
                        FieldBadge(
                            text = if (isEbird) "eBird" else "TaiCOL",
                            containerColor = if (isEbird) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (isEbird) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        FieldBadge(sp.taxonGroup, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                        if (sp.ebirdSpeciesCode.isNotBlank()) {
                            FieldBadge("代碼: ${sp.ebirdSpeciesCode}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                        } else if (sp.taicolTaxonId.isNotBlank()) {
                            FieldBadge("ID: ${sp.taicolTaxonId}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                        }
                        if (sp.endemism.isNotBlank()) {
                            FieldBadge(sp.endemism, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        if (sp.protectedStatus.isNotBlank()) {
                            FieldBadge(sp.protectedStatus, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }

                    val taxChain = listOfNotNull(
                        sp.kingdom.takeIf { it.isNotBlank() }?.let { "界：$it" },
                        sp.phylum.takeIf { it.isNotBlank() }?.let { "門：$it" },
                        sp.className.takeIf { it.isNotBlank() }?.let { "綱：$it" },
                        sp.order.takeIf { it.isNotBlank() }?.let { "目：$it" },
                        sp.family.takeIf { it.isNotBlank() }?.let { "科：$it" },
                        sp.taxonRank.takeIf { it.isNotBlank() }?.let { "階層：$it" },
                    ).joinToString("  ·  ")
                    if (taxChain.isNotBlank()) {
                        Text(taxChain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onApplySpecies(sp.commonName, sp.scientificName, sp.taxonGroup) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("apply_taicol_species_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("帶入快速記錄")
                        }
                        FilledTonalButton(
                            onClick = { AppUpdater.openDownloadPage(context, sp.taicolUrl()) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (sp.sourceDatabase.equals("eBird", ignoreCase = true)) "eBird" else "TaiCOL")
                        }
                    }
                }
            }
        }

        if (results.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "查無符合的物種，請嘗試其他關鍵字或直接開啟 TaiCOL / eBird 官網。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            Text(
                text = "共顯示 ${results.size} 筆物種（點選卡片檢視大圖與來源出處）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            results.forEach { sp ->
                val isEbird = sp.sourceDatabase.equals("eBird", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedSpecies = sp },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AttributedSpeciesPhoto(
                            scientificName = sp.scientificName,
                            commonName = sp.commonName,
                            height = 64.dp,
                            compact = true,
                            modifier = Modifier.width(64.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(sp.commonName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                FieldBadge(
                                    text = if (isEbird) "eBird" else sp.taxonGroup,
                                    containerColor = if (isEbird) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = if (isEbird) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (sp.scientificName.isNotBlank()) {
                                Text(
                                    text = sp.scientificName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (sp.family.isNotBlank() || sp.endemism.isNotBlank()) {
                                Text(
                                    text = listOf(sp.family, sp.endemism).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { onApplySpecies(sp.commonName, sp.scientificName, sp.taxonGroup) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("帶入")
                        }
                    }
                }
            }
        }
    }
}

