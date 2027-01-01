package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Terrain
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.geology.IranGeologyCatalog
import com.example.data.model.BaseMapStyle
import com.example.data.model.CadastreBlock
import com.example.data.model.ExplorationReport
import com.example.data.model.GsiFeature
import com.example.data.model.LatLon
import com.example.data.model.RegionContextSummary
import com.example.ui.ExplorationAiState
import com.example.ui.GeoPortalState
import com.example.ui.MapLayerConfig
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private enum class MapDrawMode(val jsId: String, val label: String) {
    VERTEX_POLYGON("polygon", "رسم چندضلعی"),
    QUICK_BOX("box", "محدوده سریع"),
    PAN_EXPLORE("pan", "کاوش و جابجایی"),
}

private class ZarkavMapWebView(context: Context) : WebView(context) {
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        when (event?.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_POINTER_DOWN -> parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.onTouchEvent(event)
    }
}

private class ZarkavJsBridge(
    private val onPolygonJsonReceived: (List<LatLon>) -> Unit,
) {
    @JavascriptInterface
    fun onPolygonUpdated(jsonArrayString: String) {
        val parsed = runCatching {
            val arr = JSONArray(jsonArrayString)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lat = o.optDouble("lat", Double.NaN)
                    val lon = o.optDouble("lon", Double.NaN)
                    if (!lat.isNaN() && !lon.isNaN()) {
                        add(LatLon(lat, lon))
                    }
                }
            }
        }.getOrNull() ?: return
        onPolygonJsonReceived(parsed)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorationMapScreen(
    baseMapStyle: BaseMapStyle,
    selectedPolygon: List<LatLon>,
    layerConfig: MapLayerConfig,
    regionContext: RegionContextSummary?,
    aiState: ExplorationAiState,
    geoPortalState: GeoPortalState,
    onChangeBaseMap: (BaseMapStyle) -> Unit,
    onToggleBelts: () -> Unit,
    onToggleAlterations: () -> Unit,
    onToggleFaults: () -> Unit,
    onToggleIndices: () -> Unit,
    onToggleCadastre: () -> Unit,
    onReplacePolygon: (List<LatLon>) -> Unit,
    onSelectPreset: (List<LatLon>) -> Unit,
    onUndoVertex: () -> Unit,
    onClearPolygon: () -> Unit,
    onQueryGeoPortals: () -> Unit,
    onAnalyzeOffline: (String) -> Unit,
    onAnalyzeRegion: (String) -> Unit,
    onDismissAiResult: () -> Unit,
    onExportPdf: (ExplorationReport) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drawMode by remember { mutableStateOf(MapDrawMode.VERTEX_POLYGON) }
    var regionTitle by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<ZarkavMapWebView?>(null) }
    var mapPageReady by remember { mutableStateOf(false) }

    val latestOnReplacePolygon by rememberUpdatedState(onReplacePolygon)

    val geologyJson = remember { buildGeologyCatalogJson() }
    val polygonJson = remember(selectedPolygon) { buildPolygonJson(selectedPolygon) }
    val portalResult = (geoPortalState as? GeoPortalState.Loaded)?.result
    val cadastreJson = remember(portalResult?.cadastreBlocks) {
        buildCadastreJson(portalResult?.cadastreBlocks.orEmpty())
    }
    val gsiJson = remember(portalResult?.gsiFeatures) {
        buildGsiJson(portalResult?.gsiFeatures.orEmpty())
    }

    LaunchedEffect(mapPageReady, baseMapStyle) {
        if (mapPageReady) {
            webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.setBaseMap('${baseMapStyle.id}');", null)
        }
    }

    LaunchedEffect(mapPageReady, drawMode) {
        if (mapPageReady) {
            webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.setDrawMode('${drawMode.jsId}');", null)
        }
    }

    LaunchedEffect(mapPageReady, layerConfig) {
        if (mapPageReady) {
            webViewRef?.evaluateJavascript(
                "window.zarkavMap && window.zarkavMap.setLayersConfig(${layerConfig.showBelts}, ${layerConfig.showAlterations}, ${layerConfig.showFaults}, ${layerConfig.showIndices}, ${layerConfig.showCadastre});",
                null
            )
        }
    }

    LaunchedEffect(mapPageReady, polygonJson) {
        if (mapPageReady) {
            val quoted = JSONObject.quote(polygonJson)
            webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.setSelectedPolygon($quoted, false);", null)
        }
    }

    LaunchedEffect(mapPageReady, cadastreJson, gsiJson) {
        if (mapPageReady) {
            webViewRef?.evaluateJavascript(
                "window.zarkavMap && window.zarkavMap.setCadastreData(${JSONObject.quote(cadastreJson)}, ${JSONObject.quote(gsiJson)});",
                null
            )
        }
    }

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
        // Base Map Switcher (AlpineQuest-style Satellite / Topo / Streets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BaseMapStyle.entries.forEach { style ->
                val icon = when (style) {
                    BaseMapStyle.SATELLITE -> Icons.Filled.SatelliteAlt
                    BaseMapStyle.TOPO -> Icons.Filled.Terrain
                    BaseMapStyle.OSM -> Icons.Filled.Public
                }
                FilterChip(
                    selected = baseMapStyle == style,
                    onClick = { onChangeBaseMap(style) },
                    label = { Text(style.faTitle, maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("basemap_${style.id}"),
                )
            }
        }

        // Geological & Cadastre Layer Chips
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
                label = "اندیس‌ها",
                onClick = onToggleIndices,
                tag = "chip_layer_indices",
            )
            LayerFilterChip(
                selected = layerConfig.showBelts,
                label = "پهنه‌ها",
                onClick = onToggleBelts,
                tag = "chip_layer_belts",
            )
            LayerFilterChip(
                selected = layerConfig.showCadastre,
                label = "کاداستر",
                onClick = onToggleCadastre,
                tag = "chip_layer_cadastre",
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
                            if (mapPageReady) {
                                val q = JSONObject.quote(buildPolygonJson(poly))
                                webViewRef?.evaluateJavascript(
                                    "window.zarkavMap && window.zarkavMap.setSelectedPolygon($q, true);",
                                    null
                                )
                            }
                        }
                        .testTag("preset_region_$idx"),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Interactive Leaflet Satellite / Topo WebView Map
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A131C)),
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val context = LocalContext.current
                val bridge = remember {
                    ZarkavJsBridge { pts ->
                        latestOnReplacePolygon(pts)
                    }
                }
                val canRenderWebView = remember {
                    runCatching {
                        WebView(context).destroy()
                        true
                    }.getOrDefault(false)
                }

                if (canRenderWebView) {
                    AndroidView(
                        factory = { ctx ->
                            ZarkavMapWebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.allowFileAccess = true
                                settings.allowContentAccess = false
                                settings.builtInZoomControls = false
                                settings.displayZoomControls = false
                                addJavascriptInterface(bridge, "ZarkavBridge")
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean = true

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        mapPageReady = true
                                        view?.evaluateJavascript(
                                            "window.zarkavMap && window.zarkavMap.setGeologyData(${JSONObject.quote(geologyJson)});",
                                            null
                                        )
                                        view?.evaluateJavascript(
                                            "window.zarkavMap && window.zarkavMap.setBaseMap('${baseMapStyle.id}');",
                                            null
                                        )
                                        view?.evaluateJavascript(
                                            "window.zarkavMap && window.zarkavMap.setDrawMode('${drawMode.jsId}');",
                                            null
                                        )
                                        view?.evaluateJavascript(
                                            "window.zarkavMap && window.zarkavMap.setLayersConfig(${layerConfig.showBelts}, ${layerConfig.showAlterations}, ${layerConfig.showFaults}, ${layerConfig.showIndices}, ${layerConfig.showCadastre});",
                                            null
                                        )
                                        view?.evaluateJavascript(
                                            "window.zarkavMap && window.zarkavMap.setSelectedPolygon(${JSONObject.quote(polygonJson)}, true);",
                                            null
                                        )
                                    }
                                }
                                loadUrl("file:///android_asset/zarkav_map.html")
                                webViewRef = this
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("zarkav_gis_map_canvas"),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("zarkav_gis_map_canvas"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "نقشه ماهواره‌ای Leaflet آماده نمایش",
                            color = Color(0xFFE9EFF5),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                // Mode hint pill
                Surface(
                    color = Color(0xCC0B1218),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = when (drawMode) {
                            MapDrawMode.VERTEX_POLYGON -> "رسم چندضلعی: روی نقشه لمس کنید"
                            MapDrawMode.QUICK_BOX -> "انتخاب سریع: لمس برای بلوک مربعی"
                            MapDrawMode.PAN_EXPLORE -> "حالت کاوش: نقشه را بکشید و زوم کنید"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE9EFF5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                // Zoom & Reset Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MapOverlayIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = "بزرگ‌نمایی نقشه",
                        onClick = { webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.zoomIn();", null) },
                        tag = "map_zoom_in",
                    )
                    MapOverlayIconButton(
                        icon = Icons.Filled.Remove,
                        contentDescription = "کوچک‌نمایی نقشه",
                        onClick = { webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.zoomOut();", null) },
                        tag = "map_zoom_out",
                    )
                    MapOverlayIconButton(
                        icon = Icons.Filled.MyLocation,
                        contentDescription = "نمای کل ایران",
                        onClick = { webViewRef?.evaluateJavascript("window.zarkavMap && window.zarkavMap.resetView();", null) },
                        tag = "map_reset_view",
                    )
                }
            }
        }

        // Drawing Mode Chips (own spacious row so letters never stack!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapDrawMode.entries.forEach { mode ->
                FilterChip(
                    selected = drawMode == mode,
                    onClick = { drawMode = mode },
                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("mode_${mode.jsId}_chip"),
                )
            }
        }

        // Polygon Undo / Clear Buttons (equal-width spacious buttons, never squished)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onUndoVertex,
                enabled = selectedPolygon.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("undo_vertex_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("حذف آخرین نقطه", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onClearPolygon,
                enabled = selectedPolygon.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("clear_polygon_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("پاک کردن محدوده", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f", regionContext.areaKm2)} km²",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = "مرکز: ${String.format(Locale.US, "%.4f", regionContext.center.lat)}° N , ${String.format(Locale.US, "%.4f", regionContext.center.lon)}° E  •  رئوس: ${selectedPolygon.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatBadge("آلتراسیون", "${regionContext.nearbyAlterations.size}", Modifier.weight(1f))
                        StatBadge("گسل", "${regionContext.nearbyFaults.size}", Modifier.weight(1f))
                        StatBadge("اندیس", "${regionContext.nearbyMineralIndices.size}", Modifier.weight(1f))
                    }
                }
            }
        }

        // Cadastre & GSI Query Status Card
        if (geoPortalState is GeoPortalState.Loaded) {
            val res = geoPortalState.result
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("نتیجه استعلام کاداستر و سازمان زمین‌شناسی", style = MaterialTheme.typography.titleSmall)
                    if (res.cadastreStatusMessage.isNotBlank()) {
                        Text(res.cadastreStatusMessage, style = MaterialTheme.typography.bodySmall)
                    }
                    if (res.gsiStatusMessage.isNotBlank()) {
                        Text(res.gsiStatusMessage, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Region Title & Analysis Actions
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

        // 1. Instant Built-in Lightweight Prospectivity Engine (works offline!)
        Button(
            onClick = { onAnalyzeOffline(regionTitle) },
            enabled = selectedPolygon.size >= 3,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("analyze_offline_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ارزیابی سریع بومی و امتیاز محدوده",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 2. Cloud Gemini AI Deep Geological Synthesis
        FilledTonalButton(
            onClick = { onAnalyzeRegion(regionTitle) },
            enabled = selectedPolygon.size >= 3 && aiState !is ExplorationAiState.Analyzing,
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("analyze_region_button"),
        ) {
            if (aiState is ExplorationAiState.Analyzing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "در حال تحلیل ابری (${aiState.streamedChars})...",
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تحلیل پیشرفته هوش مصنوعی (آنلاین)",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Query Cadastre & GSI Portals for Selected Polygon
        OutlinedButton(
            onClick = onQueryGeoPortals,
            enabled = selectedPolygon.size >= 3 && geoPortalState !is GeoPortalState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("query_geoportals_button"),
        ) {
            if (geoPortalState is GeoPortalState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("در حال استعلام کاداستر و GSI...", maxLines = 1, softWrap = false)
            } else {
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "استعلام کاداستر و سازمان زمین‌شناسی",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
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

private fun buildPolygonJson(points: List<LatLon>): String {
    val arr = JSONArray()
    points.forEach { pt ->
        arr.put(JSONObject().apply {
            put("lat", pt.lat)
            put("lon", pt.lon)
        })
    }
    return arr.toString()
}

private fun buildGeologyCatalogJson(): String {
    val beltsArr = JSONArray()
    IranGeologyCatalog.geologicalBelts.forEach { b ->
        val pts = JSONArray()
        b.polygon.forEach { p ->
            pts.put(JSONObject().put("lat", p.lat).put("lon", p.lon))
        }
        beltsArr.put(
            JSONObject().apply {
                put("name", b.name)
                put("description", b.description)
                put("polygon", pts)
            }
        )
    }
    val altArr = JSONArray()
    IranGeologyCatalog.alterationZones.forEach { a ->
        altArr.put(
            JSONObject().apply {
                put("name", a.name)
                put("type", a.type.name)
                put("lat", a.center.lat)
                put("lon", a.center.lon)
                put("radiusKm", a.radiusKm)
                put("intensity", a.intensityPercent)
            }
        )
    }
    val faultArr = JSONArray()
    IranGeologyCatalog.faultLineaments.forEach { f ->
        val pts = JSONArray()
        f.points.forEach { p -> pts.put(JSONObject().put("lat", p.lat).put("lon", p.lon)) }
        faultArr.put(
            JSONObject().apply {
                put("name", f.name)
                put("faultType", f.faultType)
                put("strike", f.strikeAzimuth)
                put("points", pts)
            }
        )
    }
    val idxArr = JSONArray()
    IranGeologyCatalog.mineralIndices.forEach { m ->
        idxArr.put(
            JSONObject().apply {
                put("name", m.name)
                put("mineral", m.mineral)
                put("status", m.status)
                put("lat", m.location.lat)
                put("lon", m.location.lon)
            }
        )
    }
    return JSONObject().apply {
        put("belts", beltsArr)
        put("alterations", altArr)
        put("faults", faultArr)
        put("indices", idxArr)
    }.toString()
}

private fun buildCadastreJson(blocks: List<CadastreBlock>): String {
    val arr = JSONArray()
    blocks.forEach { b ->
        val poly = JSONArray()
        b.polygon.forEach { p -> poly.put(JSONObject().put("lat", p.lat).put("lon", p.lon)) }
        arr.put(
            JSONObject().apply {
                put("blockCode", b.blockCode)
                put("title", b.title)
                put("mineral", b.mineral)
                put("status", b.status)
                put("center", JSONObject().put("lat", b.center.lat).put("lon", b.center.lon))
                put("polygon", poly)
            }
        )
    }
    return arr.toString()
}

private fun buildGsiJson(features: List<GsiFeature>): String {
    val arr = JSONArray()
    features.forEach { f ->
        arr.put(
            JSONObject().apply {
                put("name", f.name)
                put("category", f.category)
                put("detail", f.detail)
                put("lat", f.location.lat)
                put("lon", f.location.lon)
            }
        )
    }
    return arr.toString()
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
        label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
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
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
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
                    text = "${report.tectonicBelt} • ${if (savedToCloud) "ذخیره ابری شد" else "ذخیره روی دستگاه"}",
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
                        maxLines = 1,
                        softWrap = false,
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
                .height(48.dp)
                .padding(bottom = 8.dp)
                .testTag("export_exploration_pdf_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("تولید و اشتراک‌گذاری گزارش PDF", maxLines = 1, softWrap = false)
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
