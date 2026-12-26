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
import com.example.data.TaicolApi
import com.example.data.TaicolSpecies
import com.example.ui.components.FieldBadge
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesLookupContent(
    onApplySpecies: (commonName: String, scientificName: String, taxonGroup: String) -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isOnlineResult by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(TaicolApi.localSearch("")) }
    var selectedSpecies by remember { mutableStateOf<TaicolSpecies?>(null) }

    fun performSearch() {
        val q = query.trim()
        if (q.isEmpty()) {
            results = TaicolApi.localSearch("")
            isOnlineResult = false
            return
        }
        isSearching = true
        scope.launch {
            val (items, fromOnline) = TaicolApi.searchSpecies(q)
            isSearching = false
            isOnlineResult = fromOnline
            results = items
            if (!fromOnline && items.isEmpty()) {
                onNotify("離線名錄找不到「$q」，請確認網路連線後再試", true)
            }
        }
    }

    LaunchedEffect(Unit) {
        results = TaicolApi.localSearch("")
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "臺灣物種名錄查詢（TaiCOL）",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "輸入中文俗名或學名即可線上查詢 TBN/TaiCOL 分類與保育資訊，離線時自動改用內建常用臺灣物種參考名錄。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FieldBadge(
                        text = if (isOnlineResult) "TaiCOL / TBN 線上即時結果" else "內建參考名錄（離線可用）",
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
                        Text("官網", style = MaterialTheme.typography.labelSmall)
                    }
                }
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
                placeholder = { Text("輸入俗名或學名，如：藍鵲、澤蟹、Geothelphusa") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            query = ""
                            results = TaicolApi.localSearch("")
                            isOnlineResult = false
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                        FieldBadge(sp.taxonGroup, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        if (sp.taicolTaxonId.isNotBlank()) {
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
                            Text("TaiCOL")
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
                    text = "查無符合的物種，請嘗試其他關鍵字或直接開啟 TaiCOL 官網。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            results.forEach { sp ->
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
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(sp.commonName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                FieldBadge(sp.taxonGroup, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            if (sp.scientificName.isNotBlank()) {
                                Text(
                                    text = sp.scientificName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
