package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EnvironmentalRecord
import com.example.data.ExcelExporter
import com.example.data.Observation
import com.example.data.SharedEntry
import com.example.data.SharedProject
import com.example.data.SurveyProject
import com.example.ui.components.FieldBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SharedHubContent(
    currentUserId: String,
    currentUserEmail: String,
    surveys: List<SurveyProject>,
    observations: List<Observation>,
    envRecords: List<EnvironmentalRecord>,
    sharedProjects: List<SharedProject>,
    selectedProjectId: String?,
    sharedEntries: List<SharedEntry>,
    availableBehaviors: List<String>,
    availableHabitats: List<String>,
    isSaving: Boolean,
    onSelectProject: (String?) -> Unit,
    onPublishSurvey: (SurveyProject, List<String>, Boolean) -> Unit,
    onUpdateCollaborators: (String, List<String>, Boolean) -> Unit,
    onUpdateProjectInfo: (String, String, String, String) -> Unit,
    onAddSharedObservation: (String, String, String, String, Int, String, String, String, String) -> Unit,
    onDeleteSharedProject: (String) -> Unit,
    onDeleteSharedEntry: (String, String) -> Unit,
    onNotify: (String, Boolean) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPublishDialog by remember { mutableStateOf(false) }
    var showAddEntryDialog by remember { mutableStateOf(false) }
    var editingProjectInfo by remember { mutableStateOf<SharedProject?>(null) }
    var managingCollabProject by remember { mutableStateOf<SharedProject?>(null) }

    val activeProject = remember(sharedProjects, selectedProjectId) {
        sharedProjects.firstOrNull { it.id == selectedProjectId }
    }

    val saveSharedExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val project = activeProject ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ExcelExporter.writeSharedProjectXlsxToStream(out, project, sharedEntries)
                        } ?: error("無法開啟目標檔案")
                    }
                }
                res.onSuccess {
                    onNotify("已匯出共享專案「${project.title}」Excel 報表", false)
                }.onFailure { err ->
                    onNotify("匯出失敗：${err.localizedMessage ?: "未知錯誤"}", true)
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
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "共享資料協作平台",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "選擇要共享的調查專案並輸入協作者 Google Email，對方登入後即可查看並共同編輯內容。也可開啟公開檢視讓所有登入使用者瀏覽。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Button(
                    onClick = { showPublishDialog = true },
                    enabled = surveys.isNotEmpty() && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("publish_shared_project_button"),
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (surveys.isEmpty()) "請先建立調查專案" else "發布我的調查專案到共享平台")
                }
            }
        }

        if (activeProject != null) {
            val isOwner = activeProject.ownerId == currentUserId
            val isCollaborator = currentUserEmail.isNotBlank() &&
                activeProject.collaboratorEmails.any { it.equals(currentUserEmail, ignoreCase = true) }
            val canEdit = isOwner || isCollaborator

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeProject.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "發起人：${activeProject.ownerName} · ${activeProject.surveyDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onSelectProject(null) }) {
                            Text("返回列表")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldBadge(activeProject.primaryHabitat, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        if (activeProject.isPublicReadable) {
                            FieldBadge("公開檢視", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        FieldBadge("協作者 ${activeProject.collaboratorEmails.size} 人", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                    }

                    if (activeProject.notes.isNotBlank()) {
                        Text(activeProject.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }

                    if (canEdit) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAddEntryDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("add_shared_entry_button"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("協作新增")
                            }
                            OutlinedButton(
                                onClick = { editingProjectInfo = activeProject },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("編輯專案")
                            }
                        }
                    }

                    // Export Shared Project to Excel (.xlsx) & Share
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                saveSharedExcelLauncher.launch(
                                    ExcelExporter.defaultExcelFileName("共享_${activeProject.title}")
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("export_shared_excel_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("匯出 Excel")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching {
                                            ExcelExporter.createShareSharedProjectExcelIntent(
                                                context,
                                                activeProject,
                                                sharedEntries,
                                            )
                                        }
                                    }
                                    res.onSuccess { intent ->
                                        context.startActivity(Intent.createChooser(intent, "分享共享專案 Excel 報表"))
                                    }.onFailure { err ->
                                        onNotify("無法分享：${err.localizedMessage ?: "未知錯誤"}", true)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_shared_excel_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("分享報表")
                        }
                    }

                    if (isOwner) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { managingCollabProject = activeProject }) {
                                Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("管理協作者與公開權限")
                            }
                            TextButton(onClick = { onDeleteSharedProject(activeProject.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("移除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "協作記錄清單（${sharedEntries.size} 筆）",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (sharedEntries.isEmpty()) {
                        Text("尚無共享記錄，點擊上方「協作新增」開始共同調查。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        sharedEntries.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (entry.entryType == "environment") {
                                        Text("環境資料 · ${entry.observedAtText}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        val envText = (entry.waterValues.entries + entry.substrateValues.entries)
                                            .joinToString(" · ") { "${it.key}:${it.value}" }
                                        if (envText.isNotBlank()) {
                                            Text(envText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    } else {
                                        Text("${entry.speciesName} ×${entry.totalCount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${entry.taxonGroup} · ${entry.primaryBehavior} · ${entry.authorName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (isOwner || entry.authorId == currentUserId) {
                                    IconButton(onClick = { onDeleteSharedEntry(activeProject.id, entry.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "刪除記錄", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        } else {
            if (sharedProjects.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "目前尚無共享專案。你可以發布自己的專案邀請夥伴協作，或等待他人將你的 Google Email（$currentUserEmail）加入協作者。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                sharedProjects.forEach { proj ->
                    val isMine = proj.ownerId == currentUserId
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProject(proj.id) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                FieldBadge(
                                    text = if (isMine) "我發布的" else if (proj.isPublicReadable) "公開專案" else "受邀協作",
                                    containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text(
                                text = "發起人：${proj.ownerName} · ${proj.location.ifBlank { proj.primaryHabitat }} · ${proj.surveyDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        var selectedSurvey by remember { mutableStateOf(surveys.first()) }
        var emailsInput by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text("發布調查到共享平台") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("選擇要共享的調查專案：", style = MaterialTheme.typography.labelMedium)
                    surveys.forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSurvey = s }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = selectedSurvey.id == s.id, onCheckedChange = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedTextField(
                        value = emailsInput,
                        onValueChange = { emailsInput = it },
                        label = { Text("協作者 Google Email（以逗號分隔）") },
                        placeholder = { Text("friend1@gmail.com, friend2@gmail.com") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("允許其他登入者公開瀏覽", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showPublishDialog = false }) { Text("取消") } },
            confirmButton = {
                Button(
                    onClick = {
                        val emails = emailsInput.split(',', ' ', ';', '\n').map { it.trim().lowercase() }.filter { it.contains("@") }
                        onPublishSurvey(selectedSurvey, emails, isPublic)
                        showPublishDialog = false
                    },
                ) {
                    Text("確認發布")
                }
            },
        )
    }

    if (managingCollabProject != null) {
        val target = managingCollabProject!!
        var emailsInput by remember(target) { mutableStateOf(target.collaboratorEmails.joinToString(", ")) }
        var isPublic by remember(target) { mutableStateOf(target.isPublicReadable) }
        AlertDialog(
            onDismissRequest = { managingCollabProject = null },
            title = { Text("管理共享權限") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = emailsInput,
                        onValueChange = { emailsInput = it },
                        label = { Text("協作者 Email（逗號分隔）") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("公開瀏覽", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
            },
            dismissButton = { TextButton(onClick = { managingCollabProject = null }) { Text("取消") } },
            confirmButton = {
                Button(
                    onClick = {
                        val emails = emailsInput.split(',', ' ', ';', '\n').map { it.trim().lowercase() }.filter { it.contains("@") }
                        onUpdateCollaborators(target.id, emails, isPublic)
                        managingCollabProject = null
                    },
                ) { Text("儲存") }
            },
        )
    }

    if (editingProjectInfo != null) {
        val target = editingProjectInfo!!
        var title by remember(target) { mutableStateOf(target.title) }
        var location by remember(target) { mutableStateOf(target.location) }
        var notes by remember(target) { mutableStateOf(target.notes) }
        AlertDialog(
            onDismissRequest = { editingProjectInfo = null },
            title = { Text("共同編輯專案資訊") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("專案名稱") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it.take(120) }, label = { Text("地點") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("協作備註") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { editingProjectInfo = null }) { Text("取消") } },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onUpdateProjectInfo(target.id, title, location, notes)
                        editingProjectInfo = null
                    }
                }) { Text("儲存") }
            },
        )
    }

    if (showAddEntryDialog && activeProject != null) {
        var spName by remember { mutableStateOf("") }
        var sciName by remember { mutableStateOf("") }
        var countText by remember { mutableStateOf("1") }
        var behavior by remember { mutableStateOf(availableBehaviors.firstOrNull() ?: "覓食") }
        var habitat by remember { mutableStateOf(availableHabitats.firstOrNull() ?: activeProject.primaryHabitat) }
        var notes by remember { mutableStateOf("") }
        val timeText = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()) }

        AlertDialog(
            onDismissRequest = { showAddEntryDialog = false },
            title = { Text("協作新增觀察記錄") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = spName, onValueChange = { spName = it.take(80) }, label = { Text("物種名稱 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sciName, onValueChange = { sciName = it.take(100) }, label = { Text("學名（選填）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = countText, onValueChange = { countText = it.filter { ch -> ch.isDigit() } }, label = { Text("數量") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = behavior, onValueChange = { behavior = it.take(40) }, label = { Text("主要行為") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = habitat, onValueChange = { habitat = it.take(40) }, label = { Text("棲地") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("備註") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showAddEntryDialog = false }) { Text("取消") } },
            confirmButton = {
                Button(onClick = {
                    if (spName.isNotBlank()) {
                        onAddSharedObservation(
                            activeProject.id,
                            spName.trim(),
                            sciName.trim(),
                            "鳥類",
                            countText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            behavior.trim().ifBlank { "覓食" },
                            habitat.trim().ifBlank { activeProject.primaryHabitat },
                            timeText,
                            notes.trim(),
                        )
                        showAddEntryDialog = false
                    }
                }) { Text("新增") }
            },
        )
    }
}
