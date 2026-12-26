package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.Observation
import com.example.data.PhotoStorage
import com.example.data.SurveyProject
import com.example.ui.components.FieldBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private enum class PhotoFolderMode(val label: String) {
    LOCATION("依地點"),
    TAXON("依物種類群"),
    SPECIES("依物種名"),
}

@Composable
fun PhotoLibraryContent(
    surveys: List<SurveyProject>,
    observations: List<Observation>,
    currentUserName: String,
    onNotify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var folderMode by remember { mutableStateOf(PhotoFolderMode.LOCATION) }
    var selectedObsIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val surveyLocations = remember(surveys) {
        surveys.associate { it.id to it.location.ifBlank { it.title } }
    }

    val photoObservations = remember(observations) {
        observations.filter { obs ->
            obs.photoLocalPath.isNotBlank() && PhotoStorage.existingFile(obs.photoLocalPath) != null
        }
    }

    val groupedFolders = remember(photoObservations, folderMode, surveyLocations) {
        photoObservations.groupBy { obs ->
            when (folderMode) {
                PhotoFolderMode.LOCATION -> surveyLocations[obs.surveyId] ?: obs.surveyTitle.ifBlank { "未分類地點" }
                PhotoFolderMode.TAXON -> obs.taxonGroup.ifBlank { "未分類類群" }
                PhotoFolderMode.SPECIES -> obs.speciesName.ifBlank { "未命名物種" }
            }
        }.toSortedMap()
    }

    val selectedList = remember(photoObservations, selectedObsIds) {
        photoObservations.filter { it.id in selectedObsIds }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            val targets = if (selectedList.isNotEmpty()) selectedList else photoObservations
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ZipOutputStream(out).use { zip ->
                                val usedNames = mutableSetOf<String>()
                                targets.forEach { obs ->
                                    val file = PhotoStorage.existingFile(obs.photoLocalPath) ?: return@forEach
                                    val folder = when (folderMode) {
                                        PhotoFolderMode.LOCATION -> surveyLocations[obs.surveyId] ?: obs.surveyTitle.ifBlank { "未分類地點" }
                                        PhotoFolderMode.TAXON -> obs.taxonGroup.ifBlank { "未分類類群" }
                                        PhotoFolderMode.SPECIES -> obs.speciesName.ifBlank { "未命名物種" }
                                    }.replace(Regex("[\\\\/:*?\"<>|]+"), "_")
                                    var entryName = "$folder/${obs.standardizedPhotoName(currentUserName)}"
                                    var suffix = 2
                                    while (!usedNames.add(entryName)) {
                                        entryName = "$folder/${obs.standardizedPhotoName(currentUserName).removeSuffix(".jpg")}_$suffix.jpg"
                                        suffix++
                                    }
                                    zip.putNextEntry(ZipEntry(entryName))
                                    file.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        } ?: error("無法開啟目標檔案")
                    }
                }
                res.onSuccess {
                    onNotify("已將 ${targets.size} 張照片打包匯出（可直接存至 Google 雲端硬碟資料夾）", false)
                }.onFailure { err ->
                    onNotify("匯出 ZIP 失敗：${err.localizedMessage ?: "未知錯誤"}", true)
                }
            }
        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "照片資料庫（共 ${photoObservations.size} 張）",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "檔名自動包含：物種名_學名_類群_拍攝時間_調查人。可選取特定資料夾或照片，匯出至 Google 雲端硬碟指定資料夾或直接分享上傳。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (photoObservations.isEmpty()) {
                                onNotify("目前尚無照片可匯出", true)
                            } else {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                exportZipLauncher.launch("生態誌照片庫_$stamp.zip")
                            }
                        },
                        enabled = photoObservations.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("export_photos_zip_button"),
                    ) {
                        Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (selectedList.isNotEmpty()) "存至雲端 (${selectedList.size})" else "全部存至雲端",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val targets = if (selectedList.isNotEmpty()) selectedList else photoObservations
                            if (targets.isEmpty()) {
                                onNotify("目前尚無照片可上傳", true)
                                return@FilledTonalButton
                            }
                            scope.launch {
                                val urisRes = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val shareDir = File(context.cacheDir, "photo_exports").apply { mkdirs() }
                                        val uris = ArrayList<Uri>()
                                        targets.take(30).forEach { obs ->
                                            val src = PhotoStorage.existingFile(obs.photoLocalPath) ?: return@forEach
                                            val dest = File(shareDir, obs.standardizedPhotoName(currentUserName))
                                            src.copyTo(dest, overwrite = true)
                                            uris.add(
                                                FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    dest,
                                                )
                                            )
                                        }
                                        uris
                                    }
                                }
                                urisRes.onSuccess { uris ->
                                    if (uris.isEmpty()) {
                                        onNotify("找不到可分享的本機照片檔案", true)
                                    } else {
                                        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = "image/jpeg"
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                            putExtra(Intent.EXTRA_SUBJECT, "生態誌照片上傳（${uris.size} 張）")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "選擇 Google 雲端硬碟上傳位置"))
                                    }
                                }.onFailure { err ->
                                    onNotify("準備照片失敗：${err.localizedMessage ?: "未知錯誤"}", true)
                                }
                            }
                        },
                        enabled = photoObservations.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_photos_drive_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("雲端分享", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Folder grouping mode chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhotoFolderMode.entries.forEach { mode ->
                    FilterChip(
                        selected = folderMode == mode,
                        onClick = { folderMode = mode },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            if (selectedObsIds.isNotEmpty()) {
                TextButton(onClick = { selectedObsIds = emptySet() }) {
                    Text("取消選取")
                }
            }
        }

        if (photoObservations.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "目前尚無已附加照片的觀察記錄。前往「記錄」拍照或從相簿選取後，照片將自動依資料夾整理於此。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            groupedFolders.forEach { (folderName, itemsInFolder) ->
                val folderIds = itemsInFolder.map { it.id }.toSet()
                val allFolderSelected = folderIds.isNotEmpty() && folderIds.all { it in selectedObsIds }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedObsIds = if (allFolderSelected) selectedObsIds - folderIds
                                    else selectedObsIds + folderIds
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FieldBadge("${itemsInFolder.size} 張", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Checkbox(
                                checked = allFolderSelected,
                                onCheckedChange = null,
                            )
                        }

                        itemsInFolder.forEach { obs ->
                            val isSelected = obs.id in selectedObsIds
                            val file = remember(obs.photoLocalPath) { PhotoStorage.existingFile(obs.photoLocalPath) }
                            val stdName = remember(obs, currentUserName) { obs.standardizedPhotoName(currentUserName) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedObsIds = if (isSelected) selectedObsIds - obs.id else selectedObsIds + obs.id
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(modifier = Modifier.size(56.dp)) {
                                    if (file != null) {
                                        AsyncImage(
                                            model = file,
                                            contentDescription = obs.speciesName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${obs.speciesName} · ${obs.taxonGroup}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stdName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
