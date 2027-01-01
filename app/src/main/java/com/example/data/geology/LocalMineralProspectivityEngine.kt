package com.example.data.geology

import com.example.data.model.AlterationType
import com.example.data.model.CadastreBlock
import com.example.data.model.ExplorationReport
import com.example.data.model.GsiFeature
import com.example.data.model.LatLon
import com.example.data.model.RegionContextSummary
import com.example.data.model.TenderEvaluation
import com.example.data.model.TenderStatus
import java.util.Locale
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Fast, lightweight, on-device geological prospectivity scoring engine.
 * Evaluates spatial overlap with Iranian tectonic belts, hydrothermal alteration halos,
 * fault proximity/intersections, known mineral indices, and any fetched Cadastre/GSI features.
 */
object LocalMineralProspectivityEngine {

    private fun beltFavorabilityScore(beltId: String): Int = when (beltId) {
        "udma" -> 21
        "central_iran" -> 20
        "ssz" -> 19
        "alborz" -> 16
        "makran" -> 15
        else -> 14
    }

    fun evaluateExplorationRegion(
        userId: String,
        title: String,
        polygon: List<LatLon>,
        summary: RegionContextSummary,
        cadastreBlocks: List<CadastreBlock> = emptyList(),
        gsiFeatures: List<GsiFeature> = emptyList(),
    ): ExplorationReport {
        val center = summary.center
        val beltPts = beltFavorabilityScore(summary.dominantBelt.id)

        // Hydrothermal alteration score (0..32)
        val alterationScoreRaw = summary.nearbyAlterations.take(4).sumOf { alt ->
            val distKm = IranGeologyCatalog.haversineKm(center, alt.center)
            val decay = exp(-distKm / (alt.radiusKm.coerceAtLeast(15.0) * 1.4))
            val typeWeight = when (alt.type) {
                AlterationType.PHYLLIC -> 1.15
                AlterationType.SILICIC_GOSSAN -> 1.10
                AlterationType.ARGILLIC -> 0.95
                AlterationType.PROPYLITIC -> 0.85
            }
            (alt.intensityPercent / 100.0) * 26.0 * decay * typeWeight
        }
        val alterationPts = alterationScoreRaw.roundToInt().coerceIn(4, 32)

        // Structural fault intersection & density score (0..22)
        val faultPts = when (summary.nearbyFaults.size) {
            0 -> 6
            1 -> 14
            2 -> 19
            else -> 22
        }

        // Mineral indices & fetched GSI/Cadastre evidence score (0..25)
        val indexScoreRaw = summary.nearbyMineralIndices.take(4).sumOf { idx ->
            val distKm = IranGeologyCatalog.haversineKm(center, idx.location)
            18.0 * exp(-distKm / 65.0)
        }
        val externalEvidenceBonus = (cadastreBlocks.size * 2 + gsiFeatures.size * 2).coerceAtMost(7)
        val indexPts = (indexScoreRaw.roundToInt() + externalEvidenceBonus).coerceIn(4, 25)

        val totalScore = (beltPts + alterationPts + faultPts + indexPts).coerceIn(22, 97)

        val dominantAlt = summary.nearbyAlterations.firstOrNull()?.let {
            "${it.type.faName} (${it.intensityPercent}%)"
        } ?: "دگرسانی زمینه‌ای پهنه (پروپیلیتیک/آرژیلیک)"

        val altDetail = if (summary.nearbyAlterations.isEmpty()) {
            "در شعاع نزدیک این محدوده، هاله آلتراسیون شاخصی در کاتالوگ پایه ثبت نشده است؛ بررسی تصاویر ماهواره‌ای ASTER / Sentinel-2 برای تفکیک اکسید آهن، رس و سیلیس توصیه می‌شود."
        } else {
            summary.nearbyAlterations.take(3).joinToString("؛ ") { alt ->
                val d = String.format(Locale.US, "%.1f", IranGeologyCatalog.haversineKm(center, alt.center))
                "${alt.name} با تیپ ${alt.type.faName} (شدت ${alt.intensityPercent}% در فاصله $d کیلومتری)"
            }
        }

        val faultDetail = if (summary.nearbyFaults.isEmpty()) {
            "گسل اصلی ثبت‌شده در فاصله نزدیک مشاهده نشد؛ در مقیاس ۱:۲۵۰۰۰ بررسی شکستگی‌ها و خطواره‌های محلی ضروری است."
        } else {
            summary.nearbyFaults.take(3).joinToString("؛ ") { f ->
                "${f.name} (${f.faultType} با روند ${f.strikeAzimuth})"
            }
        }

        val gsiLine = if (gsiFeatures.isNotEmpty()) {
            " همچنین ${gsiFeatures.size} عارضه زمین‌شناسی از پایگاه متصل دریافت شد (${gsiFeatures.take(2).joinToString("، ") { it.name }})."
        } else {
            ""
        }
        val cadastreLine = if (cadastreBlocks.isNotEmpty()) {
            " تعداد ${cadastreBlocks.size} محدوده کاداستر در مجاورت ثبت شده است."
        } else {
            ""
        }

        val indicesDetail = if (summary.nearbyMineralIndices.isEmpty()) {
            "اندیس معدنی ثبت‌شده‌ای در مجاورت مستقیم یافت نشد.$gsiLine$cadastreLine"
        } else {
            summary.nearbyMineralIndices.take(4).joinToString("؛ ") { m ->
                val d = String.format(Locale.US, "%.1f", IranGeologyCatalog.haversineKm(center, m.location))
                "${m.name} (${m.mineral} - ${m.status}، فاصله $d کیلومتر)"
            } + gsiLine + cadastreLine
        }

        val geologySummary = buildString {
            append("محدوده انتخاب‌شده با مساحت ")
            append(String.format(Locale.US, "%.2f", summary.areaKm2))
            append(" کیلومترمربع در «${summary.dominantBelt.name}» واقع شده است. ")
            append(summary.dominantBelt.description)
            append(" امتیاز محاسبه‌شده توسط موتور ارزیابی بومی زرکاو: $totalScore از ۱۰۰ ")
            append("(امتیاز پهنه: $beltPts، آلتراسیون: $alterationPts، ساختار/گسل: $faultPts، اندیس و شواهد: $indexPts).")
        }

        val nextSteps = when {
            totalScore >= 78 -> "اولویت بالا: انجام پردازش دورسنجی ASTER/Landsat-8 (نسبت‌بندی باندی)، نمونه‌برداری ژئوشیمیایی سیستماتیک (تراشه سنگی و رسوبات آبراهه‌ای) و برداشت ژئوفیزیک IP/RS پیش از حفاری اکتشافی."
            totalScore >= 58 -> "اولویت متوسط تا خوب: تهیه نقشه زمین‌شناسی ۱:۱۰۰۰۰، تطبیق محدوده با لایه کاداستر معادن برای بررسی آزاد بودن پهنه و نمونه‌برداری شناسایی از زون‌های گسلی و دگرسانی."
            else -> "اولویت پایش اولیه: بررسی کانی‌شناسی صحرایی و استعلام همپوشانی محدوده‌های کاداستر پیش از سرمایه‌گذاری عملیات تفصیلی."
        }

        val polygonText = polygon.joinToString(" -> ") {
            String.format(Locale.US, "(%.3f, %.3f)", it.lat, it.lon)
        }.take(500)

        return ExplorationReport(
            userId = userId,
            title = title.take(120),
            centerLat = center.lat,
            centerLon = center.lon,
            areaKm2 = summary.areaKm2,
            polygonSummary = polygonText,
            tectonicBelt = summary.dominantBelt.name,
            mineralPotentialScore = totalScore,
            dominantAlteration = dominantAlt.take(80),
            alterationsSummary = altDetail,
            faultsSummary = faultDetail,
            mineralIndicesSummary = indicesDetail,
            geologySummary = geologySummary,
            recommendedNextSteps = nextSteps,
            targetMinerals = summary.dominantBelt.primaryCommodities.take(5),
        )
    }

    fun evaluateTenderZone(
        userId: String,
        tenderCode: String,
        title: String,
        province: String,
        targetMineral: String,
        lat: Double,
        lon: Double,
        areaHectares: Double,
        notes: String,
        summary: RegionContextSummary,
        cadastreBlocks: List<CadastreBlock> = emptyList(),
        gsiFeatures: List<GsiFeature> = emptyList(),
    ): TenderEvaluation {
        val baseReport = evaluateExplorationRegion(
            userId = userId,
            title = title,
            polygon = listOf(
                LatLon(lat + 0.05, lon - 0.05),
                LatLon(lat + 0.05, lon + 0.05),
                LatLon(lat - 0.05, lon + 0.05),
                LatLon(lat - 0.05, lon - 0.05),
            ),
            summary = summary,
            cadastreBlocks = cadastreBlocks,
            gsiFeatures = gsiFeatures,
        )

        val mineralMatchBonus = if (summary.dominantBelt.primaryCommodities.any {
                targetMineral.contains(it.substringBefore(" ").trim(), ignoreCase = true)
            }
        ) 6 else 0

        val areaScoreBonus = if (areaHectares in 50.0..5000.0) 3 else 0
        val finalScore = (baseReport.mineralPotentialScore + mineralMatchBonus + areaScoreBonus).coerceIn(25, 98)

        val geologicalMatch = buildString {
            append("محدوده مزایده‌ای در ${summary.dominantBelt.name} قرار دارد و با ماده معدنی «$targetMineral» ")
            append(if (mineralMatchBonus > 0) "هم‌خوانی زمین‌شناسی بسیار مطلوبی نشان می‌دهد. " else "نیازمند تطبیق کانی‌شناسی صحرایی است. ")
            append(baseReport.alterationsSummary)
        }

        val riskAssessment = buildString {
            append("مساحت محدوده ")
            append(String.format(Locale.US, "%.1f", areaHectares))
            append(" هکتار برآورد شده است. ")
            if (summary.nearbyFaults.isNotEmpty()) {
                append("حضور سامانه گسلی (${summary.nearbyFaults.first().name}) ضمن تقویت کانی‌زایی می‌تواند نیاز به مطالعات پایداری دیواره و ژئوتکنیک ایجاد کند. ")
            }
            if (cadastreBlocks.isNotEmpty()) {
                append("تعداد ${cadastreBlocks.size} پلاک کاداستر در مجاورت شناسایی شد؛ تداخل محدوده بررسی شود. ")
            }
            if (notes.isNotBlank()) {
                append("توضیحات آگهی: ${notes.take(180)}")
            }
        }

        val biddingAdvice = when {
            finalScore >= 76 -> "ارزش فنی بالا ($finalScore/100): پیش از ارائه قیمت در مزایده، بازدید صحرایی کوتاه، بررسی معارضین کاداستر و برآورد هزینه حفاری مغزه‌گیری انجام شود."
            finalScore >= 55 -> "ارزش فنی متوسط ($finalScore/100): شرکت در مزایده مشروط به راستی‌آزمایی عیار سطحی و استعلام کامل وضعیت دسترسی جاده و معارض محیط‌زیستی."
            else -> "ریسک اکتشافی بالا ($finalScore/100): بدون داده‌های ژئوشیمیایی و اسناد فنی تکمیلی پیشنهاد رقابتی سنگین توصیه نمی‌شود."
        }

        return TenderEvaluation(
            userId = userId,
            tenderCode = tenderCode,
            title = title,
            province = province,
            targetMineral = targetMineral,
            centerLat = lat,
            centerLon = lon,
            areaHectares = areaHectares,
            feasibilityScore = finalScore,
            geologicalMatch = geologicalMatch,
            riskAssessment = riskAssessment,
            biddingRecommendation = biddingAdvice,
            status = TenderStatus.EVALUATED.name,
        )
    }
}
