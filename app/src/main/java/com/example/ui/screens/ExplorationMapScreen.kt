package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.geology.IranGeologyCatalog
import com.example.data.model.AlterationType
import com.example.data.model.ExplorationReport
import com.example.data.model.LatLon
import com.example.data.model.RegionContextSummary
import com.example.ui.ExplorationAiState
import com.example.ui.MapLayerConfig
import kotlin.math.max
import kotlin.math.min

private enum class MapDrawMode {
    VERTEX_POLYGON,
    QUICK_BOX,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorationMapScreen(
    selectedPolygon: List<LatLon>,
    layerConfig: MapLayerConfig,
    regionContext: RegionContextSummary?,
    aiState: ExplorationAiState,
    onToggleBelts: () -> Unit,
    onToggleAlterations: () -> Unit,
    onToggleFaults: () -> Unit,
    onToggleIndices: () -> Unit,
    onAddVertex: (LatLon) -> Unit,
    onCreateBox: (LatLon) -> Unit,
    onSelectPreset: (List<LatLon>) -> Unit,
    onUndoVertex: () -> Unit,
    onClearPolygon: () -> Unit,
    onAnalyzeRegion: (String) -> Unit,
    onDismissAiResult: () -> Unit,
    onExportPdf: (ExplorationReport) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drawMode by remember { mutableStateOf(MapDrawMode.VERTEX_POLYGON) }
    var regionTitle by remember { mutableStateOf("") }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    if (aiState is ExplorationAiState.Completed) {
        BackHandler { onDismissAiResult() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Layer Toggle Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LayerFilterChip(
                selected = layerConfig.showAlterations,
                label = "آلتراسیون‌ها",
                onClick = onToggleAlterations,
                tag = "chip_layer_alterations",
            )
            LayerFilterChip(
                selected = layerConfig.showFaults,
                label = "گسل‌ها",
                onClick = onToggleFaults,
                tag = "chip_layer_faults",
            )
            LayerFilterChip(
                selected = layerConfig.showIndices,
                label = "اندیس‌های معدنی",
                onClick = onToggleIndices,
                tag = "chip_layer_indices",
            )
            LayerFilterChip(
                selected = layerConfig.showBelts,
                label = "پهنه‌های زمین‌شناسی",
                onClick = onToggleBelts,
                tag = "chip_layer_belts",
            )
        }

        // Preset Mineral Districts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IranGeologyCatalog.presetRegions.forEachIndexed { idx, (name, poly) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelectPreset(poly)
                            regionTitle = name
                        }
                        .testTag("preset_region_$idx"),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Interactive GIS Map Canvas
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A131C)),
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val canvasWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val canvasHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                fun latLonToScreen(pt: LatLon): Offset {
                    val normX = ((pt.lon - IranGeologyCatalog.MIN_LON) /
                        (IranGeologyCatalog.MAX_LON - IranGeologyCatalog.MIN_LON)).toFloat()
                    val normY = (1.0 - (pt.lat - IranGeologyCatalog.MIN_LAT) /
                        (IranGeologyCatalog.MAX_LAT - IranGeologyCatalog.MIN_LAT)).toFloat()
                    val baseX = normX * canvasWidthPx
                    val baseY = normY * canvasHeightPx
                    val cx = canvasWidthPx / 2f
                    val cy = canvasHeightPx / 2f
                    return Offset(
                        x = (baseX - cx) * zoomScale + cx + panOffset.x,
                        y = (baseY - cy) * zoomScale + cy + panOffset.y,
                    )
                }

                fun screenToLatLon(offset: Offset): LatLon {
                    val cx = canvasWidthPx / 2f
                    val cy = canvasHeightPx / 2f
                    val baseX = (offset.x - panOffset.x - cx) / zoomScale + cx
                    val baseY = (offset.y - panOffset.y - cy) / zoomScale + cy
                    val normX = (baseX / canvasWidthPx).coerceIn(0f, 1f)
                    val normY = (baseY / canvasHeightPx).coerceIn(0f, 1f)
                    val lon = IranGeologyCatalog.MIN_LON +
                        normX * (IranGeologyCatalog.MAX_LON - IranGeologyCatalog.MIN_LON)
                    val lat = IranGeologyCatalog.MAX_LAT -
                        normY * (IranGeologyCatalog.MAX_LAT - IranGeologyCatalog.MIN_LAT)
                    return LatLon(lat = lat, lon = lon)
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(zoomScale, panOffset) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                zoomScale = (zoomScale * zoom).coerceIn(1f, 4.5f)
                                val maxPanX = canvasWidthPx * (zoomScale - 1f) * 0.6f + 60f
                                val maxPanY = canvasHeightPx * (zoomScale - 1f) * 0.6f + 60f
                                panOffset = Offset(
                                    x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                    y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                                )
                            }
                        }
                        .pointerInput(drawMode, zoomScale, panOffset) {
                            detectTapGestures { tapOffset ->
                                val geo = screenToLatLon(tapOffset)
                                when (drawMode) {
                                    MapDrawMode.VERTEX_POLYGON -> onAddVertex(geo)
                                    MapDrawMode.QUICK_BOX -> onCreateBox(geo)
                                }
                            }
                        }
                        .testTag("zarkav_gis_map_canvas"),
                ) {
                    // Coordinate Graticule Grid
                    val gridPaintColor = Color(0x2238BDF8)
                    for (lonStep in 44..63 step 2) {
                        val pTop = latLonToScreen(LatLon(IranGeologyCatalog.MAX_LAT, lonStep.toDouble()))
                        val pBot = latLonToScreen(LatLon(IranGeologyCatalog.MIN_LAT, lonStep.toDouble()))
                        drawLine(gridPaintColor, pTop, pBot, strokeWidth = 1f)
                    }
                    for (latStep in 25..39 step 2) {
                        val pLeft = latLonToScreen(LatLon(latStep.toDouble(), IranGeologyCatalog.MIN_LON))
                        val pRight = latLonToScreen(LatLon(latStep.toDouble(), IranGeologyCatalog.MAX_LON))
                        drawLine(gridPaintColor, pLeft, pRight, strokeWidth = 1f)
                    }

                    // Iran Territorial Outline
                    val boundaryPath = Path()
                    IranGeologyCatalog.iranBoundary.forEachIndexed { i, pt ->
                        val p = latLonToScreen(pt)
                        if (i == 0) boundaryPath.moveTo(p.x, p.y) else boundaryPath.lineTo(p.x, p.y)
                    }
                    boundaryPath.close()
                    drawPath(boundaryPath, color = Color(0xFF132230))
                    drawPath(boundaryPath, color = Color(0xFF47637D), style = Stroke(width = 2.2f))

                    // Geological Belts
                    if (layerConfig.showBelts) {
                        val beltColors = listOf(
                            Color(0x2BEAB308),
                            Color(0x2814B8A6),
                            Color(0x26F97316),
                            Color(0x24A855F7),
                            Color(0x2622C55E),
                        )
                        IranGeologyCatalog.geologicalBelts.forEachIndexed { idx, belt ->
                            val path = Path()
                            belt.polygon.forEachIndexed { i, pt ->
                                val p = latLonToScreen(pt)
                                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                            }
                            path.close()
                            drawPath(path, color = beltColors[idx % beltColors.size])
                        }
                    }

                    // Hydrothermal Alteration Zones
                    if (layerConfig.showAlterations) {
                        IranGeologyCatalog.alterationZones.forEach { alt ->
                            val centerPx = latLonToScreen(alt.center)
                            val radiusPx = (alt.radiusKm / 111.0 * (size.height / 15.2) * zoomScale)
                                .toFloat()
                                .coerceIn(10f, 52f)
                            val altColor = when (alt.type) {
                                AlterationType.PHYLLIC -> Color(0x55FACC15)
                                AlterationType.ARGILLIC -> Color(0x55FB923C)
                                AlterationType.PROPYLITIC -> Color(0x552DD4BF)
                                AlterationType.SILICIC_GOSSAN -> Color(0x55F87171)
                            }
                            drawCircle(color = altColor, radius = radiusPx, center = centerPx)
                            drawCircle(
                                color = altColor.copy(alpha = 0.85f),
                                radius = radiusPx,
                                center = centerPx,
                                style = Stroke(width = 1.4f),
                            )
                        }
                    }

                    // Structural Fault Lineaments
                    if (layerConfig.showFaults) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 7f), 0f)
                        IranGeologyCatalog.faultLineaments.forEach { fault ->
                            val faultPath = Path()
                            fault.points.forEachIndexed { i, pt ->
                                val p = latLonToScreen(pt)
                                if (i == 0) faultPath.moveTo(p.x, p.y) else faultPath.lineTo(p.x, p.y)
                            }
                            drawPath(
                                path = faultPath,
                                color = Color(0xFF38BDF8),
                                style = Stroke(width = 2.4f, pathEffect = dashEffect),
                            )
                        }
                    }

                    // Mineral Indices
                    if (layerConfig.showIndices) {
                        IranGeologyCatalog.mineralIndices.forEach { idxPt ->
                            val p = latLonToScreen(idxPt.location)
                            drawCircle(color = Color(0xFF0B1218), radius = 6.5f, center = p)
                            drawCircle(color = Color(0xFFFDE047), radius = 4.2f, center = p)
                        }
                    }

                    // User-Selected Exploration Polygon
                    if (selectedPolygon.isNotEmpty()) {
                        val polyPath = Path()
                        selectedPolygon.forEachIndexed { i, pt ->
                            val p = latLonToScreen(pt)
                            if (i == 0) polyPath.moveTo(p.x, p.y) else polyPath.lineTo(p.x, p.y)
                        }
                        if (selectedPolygon.size >= 3) {
                            polyPath.close()
                            drawPath(polyPath, color = Color(0x4DEAB308))
                        }
                        drawPath(
                            path = polyPath,
                            color = Color(0xFFFACC15),
                            style = Stroke(width = 3.2f),
                        )
                        selectedPolygon.forEach { pt ->
                            val p = latLonToScreen(pt)
                            drawCircle(color = Color(0xFF0B1218), radius = 7f, center = p)
                            drawCircle(color = Color(0xFFFACC15), radius = 4.5f, center = p)
                        }
                    }
                }

                // Top-left GIS badge
                Surface(
                    color = Color(0xCC0B1218),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (drawMode == MapDrawMode.VERTEX_POLYGON) {
                            "حالت رسم چندضلعی: روی نقشه لمس کنید"
                        } else {
                            "حالت انتخاب سریع: لمس برای محدوده مربعی"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE9EFF5),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                // Zoom & Reset Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MapOverlayIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = "بزرگ‌نمایی نقشه",
                        onClick = { zoomScale = min(4.5f, zoomScale + 0.5f) },
                        tag = "map_zoom_in",
                    )
                    MapOverlayIconButton(
                        icon = Icons.Filled.Remove,
                        contentDescription = "کوچک‌نمایی نقشه",
                        onClick = {
                            zoomScale = max(1f, zoomScale - 0.5f)
                            if (zoomScale == 1f) panOffset = Offset.Zero
                        },
                        tag = "map_zoom_out",
                    )
                    MapOverlayIconButton(
                        icon = Icons.Filled.MyLocation,
                        contentDescription = "بازنشانی نمای نقشه",
                        onClick = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        tag = "map_reset_view",
                    )
                }
            }
        }

        // Drawing Mode & Polygon Edit Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = drawMode == MapDrawMode.VERTEX_POLYGON,
                onClick = { drawMode = MapDrawMode.VERTEX_POLYGON },
                label = { Text("رسم چندضلعی") },
                modifier = Modifier.testTag("mode_polygon_chip"),
            )
            FilterChip(
                selected = drawMode == MapDrawMode.QUICK_BOX,
                onClick = { drawMode = MapDrawMode.QUICK_BOX },
                label = { Text("محدوده سریع") },
                modifier = Modifier.testTag("mode_box_chip"),
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = onUndoVertex,
                enabled = selectedPolygon.isNotEmpty(),
                modifier = Modifier.testTag("undo_vertex_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "حذف آخرین نقطه",
                )
            }
            IconButton(
                onClick = onClearPolygon,
                enabled = selectedPolygon.isNotEmpty(),
                modifier = Modifier.testTag("clear_polygon_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "پاک کردن محدوده",
                )
            }
        }

        // Live Geological Telemetry Summary Card
        if (regionContext != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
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
                        Text(
                            text = regionContext.dominantBelt.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${"%.1f".format(regionContext.areaKm2)} km²",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Text(
                        text = "مرکز: ${"%.4f".format(regionContext.center.lat)}° N , ${"%.4f".format(regionContext.center.lon)}° E  •  رئوس: ${selectedPolygon.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatBadge(
                            label = "آلتراسیون",
                            value = "${regionContext.nearbyAlterations.size}",
                            modifier = Modifier.weight(1f),
                        )
                        StatBadge(
                            label = "گسل",
                            value = "${regionContext.nearbyFaults.size}",
                            modifier = Modifier.weight(1f),
                        )
                        StatBadge(
                            label = "اندیس",
                            value = "${regionContext.nearbyMineralIndices.size}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Region Title & Analyze Trigger
        OutlinedTextField(
            value = regionTitle,
            onValueChange = { regionTitle = it },
            label = { Text("نام محدوده اکتشافی (اختیاری)") },
            placeholder = { Text("مثلاً: پتانسیل مس غرب رفسنجان") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("region_title_input"),
        )

        Button(
            onClick = { onAnalyzeRegion(regionTitle) },
            enabled = selectedPolygon.size >= 3 && aiState !is ExplorationAiState.Analyzing,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("analyze_region_button"),
        ) {
            if (aiState is ExplorationAiState.Analyzing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("در حال تحلیل زمین‌شناسی هوشمند (${aiState.streamedChars} کاراکتر)...")
            } else {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تحلیل هوشمند آلتراسیون، گسل و پتانسیل معدنی",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (aiState is ExplorationAiState.Error) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exploration_ai_error"),
            ) {
                Text(
                    text = aiState.message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }

    // AI Analysis Result Modal Sheet
    if (aiState is ExplorationAiState.Completed) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissAiResult,
            sheetState = sheetState,
        ) {
            ExplorationResultSheetContent(
                report = aiState.report,
                savedToCloud = aiState.savedToCloud,
                onExportPdf = { onExportPdf(aiState.report) },
                onClose = onDismissAiResult,
            )
        }
    }
}

@Composable
private fun LayerFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    tag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(
                imageVector = if (selected) Icons.Filled.Layers else Icons.Filled.Timeline,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun MapOverlayIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        color = Color(0xCC121C24),
        shape = CircleShape,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag),
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color(0xFFE9EFF5),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ExplorationResultSheetContent(
    report: ExplorationReport,
    savedToCloud: Boolean,
    onExportPdf: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${report.tectonicBelt} • ${if (savedToCloud) "ذخیره ابری شد" else "آماده خروجی"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_exploration_result"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "بستن")
            }
        }

        // Potential Score Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "امتیاز پتانسیل معدنی",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "${report.mineralPotentialScore}/100",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LinearProgressIndicator(
                    progress = { report.mineralPotentialScore / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "آلتراسیون غالب: ${report.dominantAlteration}  |  اهداف: ${report.targetMinerals.joinToString("، ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnalysisDetailBlock("۱. تحلیل آلتراسیون‌ها", report.alterationsSummary)
        AnalysisDetailBlock("۲. تحلیل گسل‌ها و ساختارهای تکتونیکی", report.faultsSummary)
        AnalysisDetailBlock("۳. اندیس‌های معدنی و کانی‌زایی", report.mineralIndicesSummary)
        AnalysisDetailBlock("۴. وضعیت زمین‌شناسی منطقه", report.geologySummary)
        AnalysisDetailBlock("۵. گام‌های پیشنهادی اکتشاف", report.recommendedNextSteps)

        FilledTonalButton(
            onClick = onExportPdf,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .testTag("export_exploration_pdf_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("تولید و اشتراک‌گذاری گزارش PDF")
        }
    }
}

@Composable
fun AnalysisDetailBlock(
    title: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
