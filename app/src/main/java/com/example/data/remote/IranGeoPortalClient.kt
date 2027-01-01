package com.example.data.remote

import com.example.data.geology.IranGeologyCatalog
import com.example.data.model.CadastreBlock
import com.example.data.model.GeoPortalQueryResult
import com.example.data.model.GsiFeature
import com.example.data.model.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Queries real ArcGIS REST / OGC WFS / GeoJSON endpoints for Iran Mining Cadastre
 * and Geological Survey (GSI/NGDIR) proxies configured by the user.
 */
class IranGeoPortalClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun queryRegionPortals(
        polygon: List<LatLon>,
        cadastreEndpoint: String,
        gsiEndpoint: String,
        bearerToken: String = "",
    ): GeoPortalQueryResult = withContext(Dispatchers.IO) {
        if (polygon.isEmpty()) {
            return@withContext GeoPortalQueryResult(
                cadastreStatusMessage = "ابتدا محدوده را روی نقشه مشخص کنید.",
                gsiStatusMessage = "",
            )
        }
        val minLat = polygon.minOf { it.lat }
        val maxLat = polygon.maxOf { it.lat }
        val minLon = polygon.minOf { it.lon }
        val maxLon = polygon.maxOf { it.lon }

        val (cadastreBlocks, cadastreMsg) = if (cadastreEndpoint.isBlank()) {
            emptyList<CadastreBlock>() to "آدرس سرویس کاداستر در تنظیمات ثبت نشده است؛ لایه پایه زرکاو فعال است."
        } else {
            fetchCadastre(cadastreEndpoint.trim(), minLon, minLat, maxLon, maxLat, bearerToken)
        }

        val (gsiFeatures, gsiMsg) = if (gsiEndpoint.isBlank()) {
            emptyList<GsiFeature>() to "آدرس سرویس سازمان زمین‌شناسی در تنظیمات ثبت نشده است؛ کاتالوگ زمین‌شناسی ایران فعال است."
        } else {
            fetchGsi(gsiEndpoint.trim(), minLon, minLat, maxLon, maxLat, bearerToken)
        }

        GeoPortalQueryResult(
            cadastreBlocks = cadastreBlocks,
            gsiFeatures = gsiFeatures,
            cadastreStatusMessage = cadastreMsg,
            gsiStatusMessage = gsiMsg,
        )
    }

    private fun buildSpatialQueryUrl(
        baseUrl: String,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
    ): String {
        val bbox = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", minLon, minLat, maxLon, maxLat)
        val sep = if ("?" in baseUrl) "&" else "?"
        return if (baseUrl.contains("/MapServer", ignoreCase = true) ||
            baseUrl.contains("/FeatureServer", ignoreCase = true)
        ) {
            val queryBase = if (baseUrl.endsWith("/query", ignoreCase = true)) baseUrl else "${baseUrl.trimEnd('/')}/query"
            val qSep = if ("?" in queryBase) "&" else "?"
            "${queryBase}${qSep}where=1%3D1&geometry=$bbox&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&spatialRel=esriSpatialRelIntersects&outFields=*&f=geojson"
        } else {
            "${baseUrl}${sep}bbox=$bbox&minLat=$minLat&maxLat=$maxLat&minLon=$minLon&maxLon=$maxLon"
        }
    }

    private fun executeGet(url: String, bearerToken: String): Result<String> {
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("آدرس باید با https:// یا http:// شروع شود."))
        }
        return try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json, application/geo+json")
                .apply {
                    if (bearerToken.isNotBlank()) {
                        header("Authorization", "Bearer ${bearerToken.trim()}")
                    }
                }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Result.failure(IllegalStateException("خطای سرور (${resp.code})"))
                } else {
                    Result.success(resp.body?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchCadastre(
        baseUrl: String,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
        token: String,
    ): Pair<List<CadastreBlock>, String> {
        val url = buildSpatialQueryUrl(baseUrl, minLon, minLat, maxLon, maxLat)
        val raw = executeGet(url, token).getOrElse { err ->
            return emptyList<CadastreBlock>() to "عدم دسترسی به سرور کاداستر (${err.localizedMessage ?: "خطای شبکه"})."
        }
        val blocks = parseCadastreJson(raw)
        val msg = if (blocks.isEmpty()) {
            "اتصال برقرار شد، اما محدوده کاداستری در این مختصات بازگردانده نشد."
        } else {
            "${blocks.size} محدوده کاداستر از سرویس متصل دریافت و روی نقشه ترسیم شد."
        }
        return blocks to msg
    }

    private fun fetchGsi(
        baseUrl: String,
        minLon: Double,
        minLat: Double,
        maxLon: Double,
        maxLat: Double,
        token: String,
    ): Pair<List<GsiFeature>, String> {
        val url = buildSpatialQueryUrl(baseUrl, minLon, minLat, maxLon, maxLat)
        val raw = executeGet(url, token).getOrElse { err ->
            return emptyList<GsiFeature>() to "عدم دسترسی به پایگاه زمین‌شناسی (${err.localizedMessage ?: "خطای شبکه"})."
        }
        val features = parseGsiJson(raw)
        val msg = if (features.isEmpty()) {
            "اتصال برقرار شد، اما رکورد زمین‌شناسی جدیدی در این بازه مختصاتی یافت نشد."
        } else {
            "${features.size} عارضه/اندیس از پایگاه زمین‌شناسی دریافت و روی نقشه ثبت شد."
        }
        return features to msg
    }

    internal fun parseCadastreJson(raw: String): List<CadastreBlock> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("features")
                    ?: obj.optJSONArray("blocks")
                    ?: obj.optJSONArray("data")
                    ?: JSONArray()
            }
            else -> return emptyList()
        }

        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val props = item.optJSONObject("properties")
                    ?: item.optJSONObject("attributes")
                    ?: item
                val geom = item.optJSONObject("geometry")
                val poly = extractPolygonCoords(geom)
                val center = if (poly.isNotEmpty()) {
                    IranGeologyCatalog.computeCentroid(poly)
                } else {
                    extractPointCoord(geom) ?: LatLon(
                        lat = props.optDouble("centerLat", props.optDouble("lat", 32.0)),
                        lon = props.optDouble("centerLon", props.optDouble("lon", 54.0)),
                    )
                }
                val areaHa = props.optDouble(
                    "areaHectares",
                    props.optDouble("area_ha", IranGeologyCatalog.computePolygonAreaKm2(poly) * 100.0),
                )
                val code = props.optString("blockCode", props.optString("code", props.optString("OBJECTID", "CAD-${i + 1}")))
                val title = props.optString("title", props.optString("name", props.optString("NAME", "پلاک کاداستر $code")))
                val province = props.optString("province", props.optString("OSTAN", ""))
                val mineral = props.optString("mineral", props.optString("MINERAL", "نامشخص"))
                val status = props.optString("status", props.optString("LICENSE_STATUS", "استعلام‌شده"))
                add(
                    CadastreBlock(
                        id = "cad_${i}_$code",
                        blockCode = code,
                        title = title,
                        province = province,
                        mineral = mineral,
                        status = status,
                        center = center,
                        polygon = poly,
                        areaHectares = areaHa,
                        sourceLabel = "Cadastre API",
                    )
                )
            }
        }
    }

    internal fun parseGsiJson(raw: String): List<GsiFeature> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("features")
                    ?: obj.optJSONArray("items")
                    ?: obj.optJSONArray("data")
                    ?: JSONArray()
            }
            else -> return emptyList()
        }

        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val props = item.optJSONObject("properties")
                    ?: item.optJSONObject("attributes")
                    ?: item
                val geom = item.optJSONObject("geometry")
                val pt = extractPointCoord(geom)
                    ?: extractPolygonCoords(geom).firstOrNull()
                    ?: LatLon(
                        lat = props.optDouble("lat", 32.0),
                        lon = props.optDouble("lon", 54.0),
                    )
                val name = props.optString("name", props.optString("NAME", props.optString("unitName", "عارضه ${i + 1}")))
                val category = props.optString("category", props.optString("type", props.optString("UNIT_CODE", "زمین‌شناسی")))
                val detail = props.optString("detail", props.optString("description", props.optString("LITHOLOGY", "")))
                add(
                    GsiFeature(
                        id = "gsi_$i",
                        name = name,
                        category = category,
                        detail = detail,
                        location = pt,
                        sourceLabel = "GSI/NGDIR API",
                    )
                )
            }
        }
    }

    private fun extractPolygonCoords(geom: JSONObject?): List<LatLon> {
        if (geom == null) return emptyList()
        // GeoJSON Polygon or MultiPolygon
        val coords = geom.optJSONArray("coordinates")
        if (coords != null && coords.length() > 0) {
            val firstRing = when {
                coords.optJSONArray(0)?.optJSONArray(0)?.optDouble(0)?.isNaN() == false -> coords.optJSONArray(0)
                coords.optJSONArray(0)?.optJSONArray(0)?.optJSONArray(0) != null -> coords.optJSONArray(0).optJSONArray(0)
                else -> null
            }
            if (firstRing != null) {
                return buildList {
                    for (i in 0 until firstRing.length()) {
                        val pt = firstRing.optJSONArray(i) ?: continue
                        if (pt.length() >= 2) {
                            add(LatLon(lat = pt.optDouble(1), lon = pt.optDouble(0)))
                        }
                    }
                }
            }
        }
        // ArcGIS JSON rings
        val rings = geom.optJSONArray("rings")
        if (rings != null && rings.length() > 0) {
            val ring = rings.optJSONArray(0) ?: return emptyList()
            return buildList {
                for (i in 0 until ring.length()) {
                    val pt = ring.optJSONArray(i) ?: continue
                    if (pt.length() >= 2) {
                        add(LatLon(lat = pt.optDouble(1), lon = pt.optDouble(0)))
                    }
                }
            }
        }
        return emptyList()
    }

    private fun extractPointCoord(geom: JSONObject?): LatLon? {
        if (geom == null) return null
        val coords = geom.optJSONArray("coordinates")
        if (coords != null && coords.length() >= 2 && coords.optJSONArray(0) == null) {
            return LatLon(lat = coords.optDouble(1), lon = coords.optDouble(0))
        }
        if (geom.has("x") && geom.has("y")) {
            return LatLon(lat = geom.optDouble("y"), lon = geom.optDouble("x"))
        }
        return null
    }
}
