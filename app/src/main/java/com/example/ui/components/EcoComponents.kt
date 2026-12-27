package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChartType
import com.example.data.CountStat
import com.example.data.EcoCatalog
import com.example.data.RarefactionPoint
import com.example.data.SpeciesPhoto
import com.example.data.SpeciesPhotoApi
import com.example.data.SurveyProject
import com.example.ui.theme.ChartCreek
import com.example.ui.theme.ChartForest
import com.example.ui.theme.ChartMossLight
import com.example.ui.theme.ChartOchre
import com.example.ui.theme.ChartPlum
import com.example.ui.theme.ChartSage
import com.example.ui.theme.ChartSlate
import com.example.ui.theme.ChartTerracotta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val EcoChartPalette = listOf(
    ChartForest,
    ChartTerracotta,
    ChartCreek,
    ChartOchre,
    ChartSage,
    ChartPlum,
    ChartMossLight,
    ChartSlate,
)

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FieldBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun EcoEmptyState(
    title: String,
    subtitle: String,
    buttonLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_state)
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = R.drawable.img_empty_state,
                contentDescription = "生態觀察手繪筆記本插圖",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (buttonLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_state_action_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
fun BehaviorDonutChart(
    stats: List<CountStat>,
    totalLabel: String,
    totalValue: String,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val colors = EcoChartPalette

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = 22.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )

                var startAngle = -90f
                stats.take(7).forEachIndexed { idx, stat ->
                    val sweep = (stat.ratio * 360f).coerceAtLeast(1.5f)
                    drawArc(
                        color = colors[idx % colors.size],
                        startAngle = startAngle,
                        sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = totalValue,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = totalLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stats.take(6).forEachIndexed { idx, stat ->
                val pct = (stat.ratio * 100f).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(colors[idx % colors.size], CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stat.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${stat.count} ($pct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun ChartTypeSelectorRow(
    selectedType: ChartType,
    onSelect: (ChartType) -> Unit,
    language: String = "zh-TW",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChartType.entries.forEach { type ->
            FilterChip(
                selected = selectedType == type,
                onClick = { onSelect(type) },
                label = {
                    Text(
                        text = type.label(language),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                modifier = Modifier.testTag("chart_type_${type.name.lowercase()}"),
            )
        }
    }
}

@Composable
fun CustomizableStatChart(
    stats: List<CountStat>,
    chartType: ChartType,
    totalLabel: String,
    totalValue: String,
    modifier: Modifier = Modifier,
    countUnit: String = "隻",
) {
    val colors = EcoChartPalette
    if (stats.isEmpty()) {
        Text(
            text = "尚無資料",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 8.dp),
        )
        return
    }
    when (chartType) {
        ChartType.PIE -> {
            BehaviorDonutChart(
                stats = stats,
                totalLabel = totalLabel,
                totalValue = totalValue,
                modifier = modifier,
            )
        }
        ChartType.BAR -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stats.take(8).forEachIndexed { idx, stat ->
                    val pct = (stat.ratio * 100f).toInt()
                    HorizontalBarRow(
                        label = stat.label,
                        countText = "${stat.count} $countUnit ($pct%)",
                        ratio = stat.ratio,
                        color = colors[idx % colors.size],
                        subtitle = if (stat.secondaryCount > 0) "涵蓋 ${stat.secondaryCount} 項次分類" else null,
                    )
                }
            }
        }
        ChartType.LINE -> {
            val lineStats = stats.take(8)
            val maxVal = lineStats.maxOf { it.count }.coerceAtLeast(1L).toFloat()
            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                ) {
                    val padTop = 18.dp.toPx()
                    val padBottom = 14.dp.toPx()
                    val padX = 20.dp.toPx()
                    val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    for (i in 0..3) {
                        val y = padTop + (i / 3f) * chartH
                        drawLine(
                            color = gridColor.copy(alpha = if (i == 3) 0.9f else 0.4f),
                            start = Offset(padX, y),
                            end = Offset(padX + chartW, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val stepX = if (lineStats.size <= 1) 0f else chartW / (lineStats.size - 1)
                    val pts = lineStats.mapIndexed { idx, s ->
                        val x = if (lineStats.size <= 1) padX + chartW / 2f else padX + idx * stepX
                        val y = padTop + (1f - (s.count.toFloat() / maxVal)) * chartH
                        Offset(x, y)
                    }

                    if (pts.size >= 2) {
                        val fillPath = Path().apply {
                            moveTo(pts.first().x, padTop + chartH)
                            pts.forEach { lineTo(it.x, it.y) }
                            lineTo(pts.last().x, padTop + chartH)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(primaryColor.copy(alpha = 0.25f), Color.Transparent),
                                startY = padTop,
                                endY = padTop + chartH,
                            ),
                        )
                        val strokePath = Path().apply {
                            pts.forEachIndexed { idx, p ->
                                if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                            }
                        }
                        drawPath(
                            path = strokePath,
                            color = primaryColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    pts.forEachIndexed { idx, p ->
                        drawCircle(color = Color.White, radius = 6.dp.toPx(), center = p)
                        drawCircle(color = colors[idx % colors.size], radius = 4.dp.toPx(), center = p)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    lineStats.forEachIndexed { idx, stat ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(colors[idx % colors.size], CircleShape)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${stat.label}: ${stat.count}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(
                    text = "※ $totalLabel：$totalValue（折線圖依數量由高至低排列）",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor,
                )
            }
        }
    }
}

/**
 * Loads a real licensed biological photograph from iNaturalist / Wikimedia
 * and renders its source + attribution badge directly inside the photo bottom edge.
 */
@Composable
fun AttributedSpeciesPhoto(
    scientificName: String,
    commonName: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    badgePrefix: String = "",
    compact: Boolean = false,
) {
    var photo by remember(scientificName, commonName) { mutableStateOf<SpeciesPhoto?>(null) }
    var loaded by remember(scientificName, commonName) { mutableStateOf(false) }

    LaunchedEffect(scientificName, commonName) {
        loaded = false
        photo = SpeciesPhotoApi.fetchPhoto(scientificName, commonName)
        loaded = true
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(if (compact) 12.dp else 16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val current = photo
        if (current != null && current.imageUrl.isNotBlank()) {
            AsyncImage(
                model = current.imageUrl,
                contentDescription = "${commonName.ifBlank { scientificName }} 真實生物照片（${current.sourceName}）",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            // Attribution overlay inside photo bottom edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 4.dp else 7.dp),
            ) {
                val creditText = if (compact) {
                    "${badgePrefix}${current.sourceName}"
                } else {
                    "${badgePrefix}出處：${current.sourceName}｜${current.attribution}"
                }
                Text(
                    text = creditText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 9.sp else 11.sp),
                    color = Color.White,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp),
            ) {
                Icon(
                    imageVector = if (loaded) Icons.Outlined.BrokenImage else Icons.Outlined.PhotoCamera,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compact) 20.dp else 28.dp),
                )
                if (!compact) {
                    Text(
                        text = if (loaded) "暫無授權生物照片" else "載入真實物種照片中…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun HorizontalBarRow(
    label: String,
    countText: String,
    ratio: Float,
    color: Color,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0.03f, 1f))
                    .height(9.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(color),
            )
        }
    }
}

@Composable
fun RarefactionCurveChart(
    points: List<RarefactionPoint>,
    totalSpecies: Int,
    totalIndividuals: Long,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val accentDotColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val areaTopColor = lineColor.copy(alpha = 0.24f)
    val areaBottomColor = lineColor.copy(alpha = 0.02f)

    if (points.size < 2 || totalIndividuals < 2L) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = modifier.fillMaxWidth(),
        ) {
            Text(
                text = "目前樣本個體數不足（至少需要 2 隻／株個體），新增更多觀察記錄後將自動繪製物種稀釋曲線。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    val maxN = points.last().sampleIndividuals.coerceAtLeast(1).toFloat()
    val maxS = maxOf(points.maxOf { it.expectedSpecies }, totalSpecies.toDouble(), 1.0).toFloat()
    val minS = 0f
    val midPoint = points[points.size / 2]

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Y-axis ticks
            Column(
                modifier = Modifier
                    .width(36.dp)
                    .height(176.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "${"%.0f".format(maxS)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${"%.1f".format(maxS / 2f)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            // Curve Canvas
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(176.dp),
            ) {
                val padTop = 10.dp.toPx()
                val padBottom = 10.dp.toPx()
                val padStart = 4.dp.toPx()
                val padEnd = 8.dp.toPx()
                val chartW = (size.width - padStart - padEnd).coerceAtLeast(1f)
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                fun toX(n: Int): Float = padStart + ((n - 1f) / (maxN - 1f).coerceAtLeast(1f)) * chartW
                fun toY(s: Double): Float = padTop + (1f - ((s.toFloat() - minS) / (maxS - minS).coerceAtLeast(0.01f))) * chartH

                // Horizontal reference gridlines
                for (i in 0..4) {
                    val y = padTop + (i / 4f) * chartH
                    drawLine(
                        color = gridColor.copy(alpha = if (i == 4) 0.9f else 0.45f),
                        start = Offset(padStart, y),
                        end = Offset(padStart + chartW, y),
                        strokeWidth = if (i == 4) 1.5.dp.toPx() else 1.dp.toPx(),
                    )
                }
                // Left axis line
                drawLine(
                    color = gridColor.copy(alpha = 0.9f),
                    start = Offset(padStart, padTop),
                    end = Offset(padStart, padTop + chartH),
                    strokeWidth = 1.5.dp.toPx(),
                )

                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = toX(pt.sampleIndividuals)
                    val y = toY(pt.expectedSpecies)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, padTop + chartH)
                        fillPath.lineTo(x, y)
                    } else {
                        val prev = points[idx - 1]
                        val prevX = toX(prev.sampleIndividuals)
                        val prevY = toY(prev.expectedSpecies)
                        val ctrlX = (prevX + x) / 2f
                        linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                        fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                    }
                }
                val lastX = toX(points.last().sampleIndividuals)
                fillPath.lineTo(lastX, padTop + chartH)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(areaTopColor, areaBottomColor),
                        startY = padTop,
                        endY = padTop + chartH,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // Key anchor dots (start, mid, end)
                val highlightPoints = listOf(points.first(), midPoint, points.last())
                highlightPoints.forEach { pt ->
                    val cx = toX(pt.sampleIndividuals)
                    val cy = toY(pt.expectedSpecies)
                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = accentDotColor, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                }
            }
        }
        // X-axis tick labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "n = ${points.first().sampleIndividuals}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "n = ${midPoint.sampleIndividuals} (${"%.1f".format(midPoint.expectedSpecies)} 種)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "n = ${points.last().sampleIndividuals}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Quick summary footer
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "抽樣個體數 (n) → 預期物種數 E[Sₙ]",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "S = $totalSpecies 種 / N = $totalIndividuals",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SurveyFormDialog(
    initialSurvey: SurveyProject? = null,
    availableHabitats: List<String> = EcoCatalog.habitats,
    availableMorphometrics: List<String> = EcoCatalog.morphometrics,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        location: String,
        surveyDate: String,
        weather: String,
        primaryHabitat: String,
        notes: String,
        enabledLogFields: List<String>,
        enabledMorphometrics: List<String>,
    ) -> Unit,
) {
    val defaultDate = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
    val habitatOptions = remember(availableHabitats, initialSurvey?.primaryHabitat) {
        val base = availableHabitats.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.habitats }
        val existing = initialSurvey?.primaryHabitat?.trim().orEmpty()
        if (existing.isNotEmpty() && existing !in base) listOf(existing) + base else base
    }
    val morphOptions = remember(availableMorphometrics, initialSurvey?.enabledMorphometrics) {
        val base = availableMorphometrics.filter { it.isNotBlank() }.ifEmpty { EcoCatalog.morphometrics }
        val extras = initialSurvey?.enabledMorphometrics.orEmpty().filter { it.isNotBlank() && it !in base }
        base + extras
    }

    var title by remember(initialSurvey) { mutableStateOf(initialSurvey?.title.orEmpty()) }
    var location by remember(initialSurvey) { mutableStateOf(initialSurvey?.location.orEmpty()) }
    var surveyDate by remember(initialSurvey) { mutableStateOf(initialSurvey?.surveyDate?.ifBlank { defaultDate } ?: defaultDate) }
    var weather by remember(initialSurvey) { mutableStateOf(initialSurvey?.weather?.ifBlank { "晴" } ?: "晴") }
    var primaryHabitat by remember(initialSurvey, habitatOptions) {
        mutableStateOf(initialSurvey?.primaryHabitat?.ifBlank { habitatOptions.first() } ?: habitatOptions.first())
    }
    var notes by remember(initialSurvey) { mutableStateOf(initialSurvey?.notes.orEmpty()) }
    var enabledFields by remember(initialSurvey) {
        mutableStateOf(initialSurvey?.effectiveLogFields() ?: com.example.data.QuickLogField.defaultSelection)
    }
    var enabledMorphs by remember(initialSurvey, morphOptions) {
        mutableStateOf(initialSurvey?.effectiveMorphometrics(morphOptions)?.toSet() ?: morphOptions.toSet())
    }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSurvey == null) "新增調查專案" else "編輯調查專案",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(80)
                        if (it.isNotBlank()) showError = false
                    },
                    label = { Text("調查名稱 *") },
                    placeholder = { Text("例如：大安森林公園春季鳥調") },
                    singleLine = true,
                    isError = showError && title.isBlank(),
                    supportingText = if (showError && title.isBlank()) {
                        { Text("請輸入調查名稱") }
                    } else null,
                    leadingIcon = { Icon(Icons.Outlined.Terrain, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("survey_title_input"),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(120) },
                    label = { Text("樣區 / 地點") },
                    placeholder = { Text("例如：北側生態池步道 0K–1.2K") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = surveyDate,
                    onValueChange = { surveyDate = it.take(20) },
                    label = { Text("調查日期 *") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("主要棲地環境（可於「設定」自定義）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    habitatOptions.forEach { hab ->
                        FilterChip(
                            selected = primaryHabitat == hab,
                            onClick = { primaryHabitat = hab },
                            label = { Text(hab, style = MaterialTheme.typography.bodySmall) },
                        )
                    }
                }
                Text("天氣狀況", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EcoCatalog.weathers.forEach { w ->
                        FilterChip(
                            selected = weather == w,
                            onClick = { weather = w },
                            label = { Text(w, style = MaterialTheme.typography.bodySmall) },
                        )
                    }
                }
                Text("快速生態記錄顯示欄位（此專案專用）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    com.example.data.QuickLogField.entries.forEach { field ->
                        val selected = field in enabledFields
                        FilterChip(
                            selected = selected,
                            onClick = {
                                enabledFields = if (selected) {
                                    if (field == com.example.data.QuickLogField.TAXON_SPECIES) enabledFields
                                    else enabledFields - field
                                } else {
                                    enabledFields + field
                                }
                            },
                            label = { Text(field.label.substringBefore("（"), style = MaterialTheme.typography.bodySmall) },
                        )
                    }
                }
                if (com.example.data.QuickLogField.MORPHOMETRICS in enabledFields) {
                    Text("啟用之個體性質測量項目", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        morphOptions.forEach { m ->
                            val selected = m in enabledMorphs
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    enabledMorphs = if (selected) enabledMorphs - m else enabledMorphs + m
                                },
                                label = { Text(m, style = MaterialTheme.typography.bodySmall) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(1000) },
                    label = { Text("備註（調查人、路線說明等）") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        showError = true
                    } else {
                        val fieldIds = com.example.data.QuickLogField.entries.filter { it in enabledFields }.map { it.name }
                        val morphIds = morphOptions.filter { it in enabledMorphs }
                        onConfirm(
                            title.trim(),
                            location.trim(),
                            surveyDate.trim().ifBlank { defaultDate },
                            weather,
                            primaryHabitat,
                            notes.trim(),
                            fieldIds,
                            morphIds,
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("survey_save_button"),
            ) {
                Text(if (isSaving) "儲存中…" else "儲存")
            }
        },
    )
}
