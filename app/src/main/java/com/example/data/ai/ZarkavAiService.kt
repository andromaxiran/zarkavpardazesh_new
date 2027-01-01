package com.example.data.ai

import android.util.Log
import com.example.data.model.LatLon
import com.example.data.model.RegionContextSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "ZarkavAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ExplorationAiResult(
    val mineralPotentialScore: Int,
    val dominantAlteration: String,
    val alterationsSummary: String,
    val faultsSummary: String,
    val mineralIndicesSummary: String,
    val geologySummary: String,
    val recommendedNextSteps: String,
    val targetMinerals: List<String>,
)

data class TenderAiResult(
    val feasibilityScore: Int,
    val geologicalMatch: String,
    val riskAssessment: String,
    val biddingRecommendation: String,
)

class ZarkavAiService {

    private val explorationSchema = Schema.obj(
        properties = mapOf(
            "mineralPotentialScore" to Schema.integer(description = "Estimated mineral prospectivity score from 0 to 100"),
            "dominantAlteration" to Schema.string(description = "Dominant hydrothermal alteration zone in Persian"),
            "alterationsSummary" to Schema.string(description = "Detailed hydrothermal alteration analysis (argillic, phyllic, propylitic, silicic/iron oxide) in Persian"),
            "faultsSummary" to Schema.string(description = "Structural geology, fault intersections, and lineaments analysis in Persian"),
            "mineralIndicesSummary" to Schema.string(description = "Known mineral occurrences and prospective deposit models in Persian"),
            "geologySummary" to Schema.string(description = "Regional lithology, stratigraphy, and tectonic setting in Persian"),
            "recommendedNextSteps" to Schema.string(description = "Next-stage exploration workflow (remote sensing, geochemistry, geophysics, drilling) in Persian"),
            "targetMinerals" to Schema.array(
                items = Schema.string(),
                description = "List of 2 to 5 target mineral commodities in Persian (e.g. مس، طلا، مولیبدن)"
            ),
        ),
    )

    private val tenderSchema = Schema.obj(
        properties = mapOf(
            "feasibilityScore" to Schema.integer(description = "Technical and geological attractiveness score for the tender block from 0 to 100"),
            "geologicalMatch" to Schema.string(description = "Geological alignment between tender block coordinates/mineral and regional alterations & faults in Persian"),
            "riskAssessment" to Schema.string(description = "Technical, geological, infrastructure, and exploration risk factors in Persian"),
            "biddingRecommendation" to Schema.string(description = "Due-diligence checklist and technical evaluation advice before bidding in Persian"),
        ),
    )

    private fun createExplorationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = explorationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun createTenderModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = tenderSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryExplorationModel by lazy {
        createExplorationModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackExplorationModel by lazy {
        createExplorationModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryTenderModel by lazy {
        createTenderModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTenderModel by lazy {
        createTenderModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeExplorationRegion(
        title: String,
        polygon: List<LatLon>,
        contextSummary: RegionContextSummary,
        onPartialProgress: (Int) -> Unit = {},
    ): ExplorationAiResult {
        val alterationsText = if (contextSummary.nearbyAlterations.isEmpty()) {
            "در شعاع مستقیم، زون آلتراسیون ثبت‌شده‌ای وجود ندارد؛ ارزیابی بر اساس پهنه زمین‌شناسی انجام شود."
        } else {
            contextSummary.nearbyAlterations.joinToString(" | ") {
                "${it.name} (${it.type.faName}، شدت ${it.intensityPercent}%)"
            }
        }
        val faultsText = if (contextSummary.nearbyFaults.isEmpty()) {
            "گسل اصلی ثبت‌شده‌ای در فاصله نزدیک نیست؛ گسل‌های فرعی پهنه مد نظر قرار گیرند."
        } else {
            contextSummary.nearbyFaults.joinToString(" | ") {
                "${it.name} (${it.faultType}، روند ${it.strikeAzimuth})"
            }
        }
        val indicesText = if (contextSummary.nearbyMineralIndices.isEmpty()) {
            "اندیس معدنی شاخصی در مجاورت ثبت نشده است."
        } else {
            contextSummary.nearbyMineralIndices.joinToString(" | ") {
                "${it.name} (${it.mineral} - ${it.status})"
            }
        }

        val prompt = """
تو یک زمین‌شناس ارشد اکتشاف معدن و متخصص دورسنجی (GIS/Remote Sensing) ایران هستی.
کاربر در سامانه «زرکاو» محدوده‌ای را روی نقشه برای اکتشاف هوشمند انتخاب کرده است.
اطلاعات دقیق محدوده انتخاب‌شده:
- عنوان محدوده: $title
- مختصات مرکز (WGS84): عرض جغرافیایی ${String.format(Locale.US, "%.4f", contextSummary.center.lat)}°، طول جغرافیایی ${String.format(Locale.US, "%.4f", contextSummary.center.lon)}°
- مساحت محدوده: ${String.format(Locale.US, "%.2f", contextSummary.areaKm2)} کیلومترمربع (محیط ${String.format(Locale.US, "%.2f", contextSummary.perimeterKm)} کیلومتر)
- تعداد رئوس چندضلعی: ${polygon.size}
- پهنه تکتونیکی-متالوژنی غالب: ${contextSummary.dominantBelt.name} (${contextSummary.dominantBelt.description})
- کانی‌های شاخص پهنه: ${contextSummary.dominantBelt.primaryCommodities.joinToString("، ")}
- آلتراسیون‌های نزدیک: $alterationsText
- گسل‌ها و خطواره‌های ساختاری نزدیک: $faultsText
- اندیس‌های معدنی مجاور: $indicesText

بر اساس داده‌های زمین‌شناسی ایران و اصول اکتشاف علمی، یک تحلیل دقیق، فنی و کاربردی به زبان فارسی رسمی تولید کن.
نکته مهم: اعداد و امتیازها را واقع‌بینانه بر اساس تراکم آلتراسیون‌ها، تقاطع گسل‌ها، نوع پهنه متالوژنی و اندیس‌های مجاور محاسبه کن.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryExplorationModel,
            fallback = fallbackExplorationModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty()) {
                    buffer.append(delta)
                    onPartialProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("مدل هوش مصنوعی پاسخی برنگرداند.")
        }

        val json = JSONObject(jsonString)
        val mineralsJson = json.optJSONArray("targetMinerals")
        val minerals = if (mineralsJson != null) {
            (0 until mineralsJson.length())
                .mapNotNull { idx -> mineralsJson.optString(idx).takeIf { it.isNotBlank() } }
                .take(8)
        } else {
            contextSummary.dominantBelt.primaryCommodities
        }

        return ExplorationAiResult(
            mineralPotentialScore = json.optInt("mineralPotentialScore", 68).coerceIn(0, 100),
            dominantAlteration = json.optString("dominantAlteration", "فیلیک - آرژیلیک").take(80),
            alterationsSummary = json.optString("alterationsSummary"),
            faultsSummary = json.optString("faultsSummary"),
            mineralIndicesSummary = json.optString("mineralIndicesSummary"),
            geologySummary = json.optString("geologySummary"),
            recommendedNextSteps = json.optString("recommendedNextSteps"),
            targetMinerals = minerals.ifEmpty { contextSummary.dominantBelt.primaryCommodities },
        )
    }

    suspend fun evaluateTenderZone(
        tenderCode: String,
        title: String,
        province: String,
        targetMineral: String,
        lat: Double,
        lon: Double,
        areaHectares: Double,
        notes: String,
        contextSummary: RegionContextSummary,
        onPartialProgress: (Int) -> Unit = {},
    ): TenderAiResult {
        val prompt = """
تو مشاور ارشد زمین‌شناسی اقتصادی و ارزیابی فنی محدوده‌های مزایده‌ای معادن در سامانه «زرکاو» هستی.
یک محدوده مزایده‌ای جهت بررسی فنی و انطباق زمین‌شناسی ثبت شده است:
- کد/شماره آگهی: $tenderCode
- عنوان محدوده: $title
- استان / شهرستان: $province
- ماده معدنی هدف: $targetMineral
- مختصات: عرض ${String.format(Locale.US, "%.4f", lat)}°، طول ${String.format(Locale.US, "%.4f", lon)}°
- مساحت: ${String.format(Locale.US, "%.1f", areaHectares)} هکتار
- توضیحات آگهی: ${notes.ifBlank { "بدون توضیح اضافه" }}

بافت زمین‌شناسی محاسبه‌شده در زرکاو برای این مختصات:
- پهنه متالوژنی: ${contextSummary.dominantBelt.name}
- آلتراسیون‌های اطراف: ${contextSummary.nearbyAlterations.joinToString("، ") { it.name }.ifBlank { "ثبت نشده در پایگاه پایه" }}
- گسل‌های مجاور: ${contextSummary.nearbyFaults.joinToString("، ") { it.name }.ifBlank { "خطواره فرعی" }}
- اندیس‌های اطراف: ${contextSummary.nearbyMineralIndices.joinToString("، ") { "${it.name} (${it.mineral})" }.ifBlank { "فاقد اندیس ثبت‌شده نزدیک" }}

لطفاً گزارش دقیق ارزیابی فنی این محدوده مزایده‌ای را به زبان فارسی تخصصی و شفاف در قالب JSON خروجی بده.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryTenderModel,
            fallback = fallbackTenderModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty()) {
                    buffer.append(delta)
                    onPartialProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("مدل هوش مصنوعی پاسخی برای ارزیابی مزایده برنگرداند.")
        }

        val json = JSONObject(jsonString)
        return TenderAiResult(
            feasibilityScore = json.optInt("feasibilityScore", 65).coerceIn(0, 100),
            geologicalMatch = json.optString("geologicalMatch"),
            riskAssessment = json.optString("riskAssessment"),
            biddingRecommendation = json.optString("biddingRecommendation"),
        )
    }
}
