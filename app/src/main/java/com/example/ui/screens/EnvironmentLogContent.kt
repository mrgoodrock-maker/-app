package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EnvironmentalRecord
import com.example.data.SurveyProject
import com.example.ui.components.FieldBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EnvironmentLogCards(
    selectedSurvey: SurveyProject?,
    envRecords: List<EnvironmentalRecord>,
    waterMetrics: List<String>,
    substrateMetrics: List<String>,
    isSaving: Boolean,
    appLanguage: String,
    onSaveEnvironment: (
        surveyId: String,
        surveyTitle: String,
        recordedAtText: String,
        waterValues: Map<String, String>,
        substrateValues: Map<String, String>,
        notes: String,
    ) -> Unit,
    onDeleteEnvironment: (String) -> Unit,
    onNotify: (String, Boolean) -> Unit,
) {
    val isEn = appLanguage == "en"
    val defaultTime = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
    }
    var recordedAtText by remember { mutableStateOf(defaultTime) }
    var envNotes by remember { mutableStateOf("") }
    val waterMap = remember { mutableStateMapOf<String, String>() }
    val substrateMap = remember { mutableStateMapOf<String, String>() }
    var deletingRecord by remember { mutableStateOf<EnvironmentalRecord?>(null) }

    val surveyRecords = remember(envRecords, selectedSurvey?.id) {
        if (selectedSurvey == null) emptyList()
        else envRecords.filter { it.surveyId == selectedSurvey.id }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Water Quality Card
        EnvCard(
            title = if (isEn) "Water Quality Parameters" else "水質項目記錄",
            icon = {
                Icon(
                    Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
            },
            subtitle = if (isEn) "Customize metrics & counts in Settings" else "可於「設定 → 名詞與欄位」自訂水質項目與數量",
        ) {
            MetricInputGrid(
                metrics = waterMetrics,
                valuesMap = waterMap,
                placeholder = if (isEn) "Enter value" else "輸入數值",
            )
        }

        // Substrate Card
        EnvCard(
            title = if (isEn) "Substrate Parameters" else "底質項目記錄",
            icon = {
                Icon(
                    Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
            },
            subtitle = if (isEn) "Customize metrics & counts in Settings" else "可於「設定 → 名詞與欄位」自訂底質項目與數量",
        ) {
            MetricInputGrid(
                metrics = substrateMetrics,
                valuesMap = substrateMap,
                placeholder = if (isEn) "Enter % or value" else "輸入比例或數值",
            )
        }

        // Timestamp & Notes Card
        EnvCard(
            title = if (isEn) "Time & Notes" else "測量時間與備註",
            icon = null,
            subtitle = null,
        ) {
            OutlinedTextField(
                value = recordedAtText,
                onValueChange = { recordedAtText = it.take(30) },
                label = { Text(if (isEn) "Recorded Time" else "測量時間") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = envNotes,
                onValueChange = { envNotes = it.take(1000) },
                label = { Text(if (isEn) "Notes (weather, flow, tide…)" else "環境備註（流速、潮汐、感官描述等）") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Submit Button
        Button(
            onClick = {
                val survey = selectedSurvey
                if (survey == null) {
                    onNotify(if (isEn) "Please select a survey first." else "請先選擇調查專案。", true)
                    return@Button
                }
                val cleanWater = waterMap.filter { it.key.isNotBlank() && it.value.isNotBlank() }.mapValues { it.value.trim() }
                val cleanSub = substrateMap.filter { it.key.isNotBlank() && it.value.isNotBlank() }.mapValues { it.value.trim() }
                if (cleanWater.isEmpty() && cleanSub.isEmpty() && envNotes.isBlank()) {
                    onNotify(
                        if (isEn) "Enter at least one water/substrate value or note."
                        else "請至少填寫一項水質、底質數值或環境備註。",
                        true,
                    )
                    return@Button
                }
                onSaveEnvironment(
                    survey.id,
                    survey.title,
                    recordedAtText.trim().ifBlank { defaultTime },
                    cleanWater,
                    cleanSub,
                    envNotes.trim(),
                )
                waterMap.clear()
                substrateMap.clear()
                envNotes = ""
                recordedAtText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("save_environment_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isEn) "Saving…" else "儲存中…")
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (isEn) "Save Environmental Data" else "儲存環境資料",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // Recent Environmental Records for Active Survey
        if (surveyRecords.isNotEmpty()) {
            EnvCard(
                title = if (isEn) "Recent Records (${surveyRecords.size})" else "本專案環境資料記錄（${surveyRecords.size} 筆）",
                icon = null,
                subtitle = null,
            ) {
                surveyRecords.forEachIndexed { idx, rec ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FieldBadge(
                                text = rec.recordedAtText.ifBlank { "未記錄時間" },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = { deletingRecord = rec },
                                enabled = !isSaving,
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = if (isEn) "Delete environment record" else "刪除環境資料",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (rec.waterValues.isNotEmpty()) {
                            Text(
                                text = (if (isEn) "Water: " else "水質：") + rec.waterValues.entries.joinToString(" · ") { "${it.key} ${it.value}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (rec.substrateValues.isNotEmpty()) {
                            Text(
                                text = (if (isEn) "Substrate: " else "底質：") + rec.substrateValues.entries.joinToString(" · ") { "${it.key} ${it.value}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (rec.notes.isNotBlank()) {
                            Text(
                                text = rec.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (idx < surveyRecords.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    if (deletingRecord != null) {
        val target = deletingRecord!!
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            title = { Text(if (isEn) "Delete record?" else "刪除環境資料？") },
            text = {
                Text(
                    if (isEn) "Delete environmental record from ${target.recordedAtText}?"
                    else "確定要刪除 ${target.recordedAtText} 的水質／底質記錄嗎？"
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingRecord = null }) {
                    Text(if (isEn) "Cancel" else "取消")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEnvironment(target.id)
                        deletingRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(if (isEn) "Delete" else "確認刪除")
                }
            },
        )
    }
}

@Composable
private fun MetricInputGrid(
    metrics: List<String>,
    valuesMap: MutableMap<String, String>,
    placeholder: String,
) {
    val rows = remember(metrics) { metrics.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { metric ->
                    OutlinedTextField(
                        value = valuesMap[metric].orEmpty(),
                        onValueChange = { valuesMap[metric] = it.take(40) },
                        label = { Text(metric, maxLines = 1) },
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EnvCard(
    title: String,
    icon: (@Composable () -> Unit)?,
    subtitle: String?,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    icon?.invoke()
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}
