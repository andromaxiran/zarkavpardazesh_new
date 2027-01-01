package com.example.data.geology

import com.example.data.model.AlterationType
import com.example.data.model.AlterationZone
import com.example.data.model.FaultLineament
import com.example.data.model.GeologicalBelt
import com.example.data.model.LatLon
import com.example.data.model.MineralIndexPoint
import com.example.data.model.RegionContextSummary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object IranGeologyCatalog {

    // Bounding box of Iran for the interactive GIS canvas
    const val MIN_LAT = 24.8
    const val MAX_LAT = 40.0
    const val MIN_LON = 43.8
    const val MAX_LON = 63.6

    // Simplified accurate Iran territorial polygon for map base rendering
    val iranBoundary: List<LatLon> = listOf(
        LatLon(39.78, 44.78),
        LatLon(39.38, 45.45),
        LatLon(38.88, 46.52),
        LatLon(39.42, 48.02),
        LatLon(38.43, 48.88),
        LatLon(37.45, 49.65),
        LatLon(36.70, 51.35),
        LatLon(36.85, 53.95),
        LatLon(37.40, 54.00),
        LatLon(38.12, 56.18),
        LatLon(37.65, 58.38),
        LatLon(36.60, 60.45),
        LatLon(35.30, 61.18),
        LatLon(33.55, 60.58),
        LatLon(31.42, 61.78),
        LatLon(29.85, 60.86),
        LatLon(28.32, 62.75),
        LatLon(27.15, 63.28),
        LatLon(25.15, 61.52),
        LatLon(25.30, 59.05),
        LatLon(25.72, 57.62),
        LatLon(27.12, 56.32),
        LatLon(26.55, 54.78),
        LatLon(27.45, 52.68),
        LatLon(28.98, 50.83),
        LatLon(30.05, 49.95),
        LatLon(29.95, 48.55),
        LatLon(31.02, 47.95),
        LatLon(32.55, 47.25),
        LatLon(33.92, 45.45),
        LatLon(35.15, 46.12),
        LatLon(36.45, 45.48),
        LatLon(37.82, 44.62),
        LatLon(39.38, 44.12),
        LatLon(39.78, 44.78),
    )

    val geologicalBelts: List<GeologicalBelt> = listOf(
        GeologicalBelt(
            id = "udma",
            name = "کمربند ماگمایی ارومیه-دختر",
            description = "کمربند آتشفشانی-نفوذی ائوسن-میوسن، میزبان بزرگ‌ترین ذخایر مس پورفیری، مولیبدن و طلای اپی‌ترمال ایران.",
            primaryCommodities = listOf("مس (Cu)", "طلا (Au)", "مولیبدن (Mo)"),
            polygon = listOf(
                LatLon(38.9, 46.2),
                LatLon(36.5, 49.2),
                LatLon(34.2, 51.0),
                LatLon(31.8, 53.5),
                LatLon(29.5, 56.0),
                LatLon(28.3, 57.6),
                LatLon(27.8, 56.5),
                LatLon(29.0, 54.8),
                LatLon(31.2, 52.3),
                LatLon(33.8, 49.7),
                LatLon(36.0, 47.8),
                LatLon(38.2, 45.4),
            ),
        ),
        GeologicalBelt(
            id = "ssz",
            name = "زون دگرگونی سنندج-سیرجان",
            description = "زون برشی و دگرگونی فعال با پتانسیل بالای طلای کوهزاد، سنگ‌آهن مگنتیتی، سرب-روی و کرومیت.",
            primaryCommodities = listOf("طلا (Au)", "سنگ‌آهن (Fe)", "سرب و روی (Pb-Zn)"),
            polygon = listOf(
                LatLon(37.0, 45.3),
                LatLon(35.0, 47.2),
                LatLon(33.0, 49.4),
                LatLon(30.8, 51.8),
                LatLon(28.8, 55.2),
                LatLon(28.0, 54.4),
                LatLon(30.1, 50.8),
                LatLon(32.3, 48.2),
                LatLon(34.4, 46.2),
                LatLon(36.3, 44.8),
            ),
        ),
        GeologicalBelt(
            id = "central_iran",
            name = "پهنه ایران مرکزی و بلوک لوت",
            description = "پهنه کانی‌زایی چندفلزی شامل زون بافق-ساغند (آهن و آپاتیت)، سرب-روی و مس-طلای شرق لوت.",
            primaryCommodities = listOf("سنگ‌آهن (Fe)", "سرب و روی (Pb-Zn)", "مس و طلا (Cu-Au)", "لیتیوم (Li)"),
            polygon = listOf(
                LatLon(35.6, 52.5),
                LatLon(35.4, 59.8),
                LatLon(32.5, 60.5),
                LatLon(29.8, 59.5),
                LatLon(30.2, 55.6),
                LatLon(32.4, 53.4),
                LatLon(34.2, 51.8),
            ),
        ),
        GeologicalBelt(
            id = "alborz",
            name = "زون البرز و آذربایجان غربی",
            description = "کمربند کوهزایی شمالی با ذخایر بوکسیت، زغال‌سنگ، سرب و روی، طلای اپی‌ترمال و مس اسکارن.",
            primaryCommodities = listOf("طلا (Au)", "بوکسیت (Al)", "زغال‌سنگ", "سرب و روی"),
            polygon = listOf(
                LatLon(38.8, 47.2),
                LatLon(37.4, 50.0),
                LatLon(36.5, 53.5),
                LatLon(37.3, 57.5),
                LatLon(36.2, 58.2),
                LatLon(35.4, 53.2),
                LatLon(35.9, 49.6),
                LatLon(37.5, 46.8),
            ),
        ),
        GeologicalBelt(
            id = "makran",
            name = "کمربند افیولیتی مکران و جنوب شرق",
            description = "مجموعه‌های افیولیتی و ملانژ رنگی، مستعد کرومیت انبانی، منگنز و کانسارهای مس تیپ قبرسی.",
            primaryCommodities = listOf("کرومیت (Cr)", "منگنز (Mn)", "مس (Cu)"),
            polygon = listOf(
                LatLon(28.6, 57.3),
                LatLon(28.2, 62.5),
                LatLon(25.4, 61.5),
                LatLon(25.8, 57.6),
            ),
        ),
    )

    val alterationZones: List<AlterationZone> = listOf(
        AlterationZone("alt_sungun", "آلتراسیون فیلیک-پتاسیک سونگون", AlterationType.PHYLLIC, LatLon(38.68, 46.71), 42.0, 92),
        AlterationZone("alt_takab", "آلتراسیون سیلیسی-آرژیلیک تکاب", AlterationType.SILICIC_GOSSAN, LatLon(36.72, 47.14), 38.0, 88),
        AlterationZone("alt_tarom", "آلتراسیون آرژیلیک-فیلیک طارم", AlterationType.ARGILLIC, LatLon(36.82, 48.92), 34.0, 79),
        AlterationZone("alt_delijan", "آلتراسیون پروپیلیتیک دلیجان-کاشان", AlterationType.PROPYLITIC, LatLon(33.95, 50.88), 46.0, 74),
        AlterationZone("alt_ardestan", "آلتراسیون فیلیک-آرژیلیک اردستان", AlterationType.PHYLLIC, LatLon(33.34, 52.38), 40.0, 81),
        AlterationZone("alt_anarak", "آلتراسیون سیلیسی-اکسیدی انارک", AlterationType.SILICIC_GOSSAN, LatLon(33.31, 53.70), 48.0, 83),
        AlterationZone("alt_bafq", "آلتراسیون سدیک-کلسیک بافق", AlterationType.PROPYLITIC, LatLon(31.65, 55.45), 55.0, 90),
        AlterationZone("alt_sarcheshmeh", "آلتراسیون پورفیری سرچشمه-رفسنجان", AlterationType.PHYLLIC, LatLon(29.97, 55.87), 58.0, 96),
        AlterationZone("alt_meyduk", "آلتراسیون آرژیلیک-فیلیک میدوک", AlterationType.ARGILLIC, LatLon(30.42, 55.17), 38.0, 89),
        AlterationZone("alt_sirjan", "گوسان و اسکارن آهن سیرجان", AlterationType.SILICIC_GOSSAN, LatLon(29.18, 55.38), 44.0, 87),
        AlterationZone("alt_jiroft", "آلتراسیون پروپیلیتیک-مس جیرفت", AlterationType.PROPYLITIC, LatLon(28.58, 57.58), 46.0, 82),
        AlterationZone("alt_taftan", "آلتراسیون اسید-سولفات تفتان-سراوان", AlterationType.ARGILLIC, LatLon(28.58, 61.12), 52.0, 85),
        AlterationZone("alt_khaf", "اسکارن و گوسان خواف-سنگان", AlterationType.SILICIC_GOSSAN, LatLon(34.48, 60.28), 48.0, 91),
        AlterationZone("alt_ferdows", "آلتراسیون آرژیلیک-طلای فردوس-قائن", AlterationType.ARGILLIC, LatLon(33.85, 58.42), 45.0, 80),
    )

    val faultLineaments: List<FaultLineament> = listOf(
        FaultLineament(
            id = "flt_tabriz",
            name = "گسل شمال تبریز",
            points = listOf(LatLon(38.9, 45.2), LatLon(38.2, 46.2), LatLon(37.6, 47.4)),
            faultType = "امتدادلغز راست‌بر",
            strikeAzimuth = "NW-SE (N52°W)",
        ),
        FaultLineament(
            id = "flt_zagros",
            name = "گسل اصلی جوان زاگرس (MZT)",
            points = listOf(
                LatLon(35.3, 46.2),
                LatLon(33.8, 48.3),
                LatLon(32.1, 50.4),
                LatLon(30.3, 52.7),
                LatLon(28.3, 55.4),
            ),
            faultType = "راندگی-امتدادلغز",
            strikeAzimuth = "NW-SE (N45°W)",
        ),
        FaultLineament(
            id = "flt_doruneh",
            name = "گسل بزرگ درونه",
            points = listOf(
                LatLon(34.6, 54.0),
                LatLon(35.1, 56.5),
                LatLon(35.3, 58.6),
                LatLon(35.0, 60.8),
            ),
            faultType = "امتدادلغز چپ‌بر",
            strikeAzimuth = "E-W / ENE",
        ),
        FaultLineament(
            id = "flt_nayband",
            name = "سامانه گسلی نایبند",
            points = listOf(
                LatLon(33.6, 57.1),
                LatLon(32.1, 57.5),
                LatLon(30.4, 57.8),
                LatLon(28.8, 58.0),
            ),
            faultType = "امتدادلغز راست‌بر",
            strikeAzimuth = "N-S (N10°W)",
        ),
        FaultLineament(
            id = "flt_dehshir",
            name = "گسل دهشیر-بافت",
            points = listOf(
                LatLon(32.4, 53.5),
                LatLon(31.0, 54.5),
                LatLon(29.3, 56.1),
                LatLon(28.4, 57.2),
            ),
            faultType = "امتدادلغز راست‌بر",
            strikeAzimuth = "NNW-SSE",
        ),
        FaultLineament(
            id = "flt_alborz",
            name = "گسل مشا-فیروزکوه",
            points = listOf(LatLon(36.1, 50.6), LatLon(35.8, 52.1), LatLon(35.9, 53.4)),
            faultType = "معکوس با مولفه چپ‌بر",
            strikeAzimuth = "WNW-ESE",
        ),
    )

    val mineralIndices: List<MineralIndexPoint> = listOf(
        MineralIndexPoint("idx_sungun", "مس سونگون", "مس و مولیبدن", "Cu", LatLon(38.69, 46.71), "ارومیه-دختر", "ذخیره فعال"),
        MineralIndexPoint("idx_zarshuran", "طلای زرشوران", "طلا و آرسنیک", "Au", LatLon(36.73, 47.13), "سنندج-سیرجان", "کانسار شناخته‌شده"),
        MineralIndexPoint("idx_angouran", "سرب و روی انگوران", "سرب و روی", "Pb-Zn", LatLon(36.61, 47.41), "سنندج-سیرجان", "ذخیره کلاس جهانی"),
        MineralIndexPoint("idx_muteh", "طلای موته", "طلا", "Au", LatLon(33.63, 50.80), "سنندج-سیرجان", "کانسار فعال"),
        MineralIndexPoint("idx_chador", "آهن چادرملو", "سنگ‌آهن", "Fe", LatLon(32.28, 55.50), "ایران مرکزی", "ذخیره فعال"),
        MineralIndexPoint("idx_mehdiabad", "مهدی‌آباد یزد", "سرب، روی و باریت", "Zn-Pb", LatLon(31.48, 55.02), "ایران مرکزی", "پروژه عظیم"),
        MineralIndexPoint("idx_sarcheshmeh", "مس سرچشمه", "مس پورفیری", "Cu", LatLon(29.97, 55.87), "ارومیه-دختر", "بزرگ‌ترین ذخیره مس"),
        MineralIndexPoint("idx_meyduk", "مس میدوک", "مس و طلا", "Cu", LatLon(30.42, 55.17), "ارومیه-دختر", "ذخیره فعال"),
        MineralIndexPoint("idx_golgohar", "آهن گل‌گهر", "سنگ‌آهن مگنتیت", "Fe", LatLon(29.10, 55.31), "سنندج-سیرجان", "قطب سنگ‌آهن"),
        MineralIndexPoint("idx_sangan", "آهن سنگان", "سنگ‌آهن اسکارن", "Fe", LatLon(34.47, 60.29), "بلوک لوت-خواف", "قطب شرق ایران"),
        MineralIndexPoint("idx_faryab", "کرومیت فاریاب", "کرومیت", "Cr", LatLon(28.08, 57.33), "مکران-بافت", "ذخیره استراتژیک"),
        MineralIndexPoint("idx_chehelkureh", "مس چهل‌کوره", "مس و طلا", "Cu-Au", LatLon(29.75, 60.15), "بلوک لوت", "اندیس امیدبخش"),
        MineralIndexPoint("idx_jajarm", "بوکسیت جاجرم", "بوکسیت", "Al", LatLon(37.04, 56.40), "البرز شرقی", "ذخیره فعال"),
        MineralIndexPoint("idx_hamedan_li", "پگماتیت لیتیوم همدان", "لیتیوم و قلع", "Li", LatLon(34.71, 48.55), "سنندج-سیرجان", "پهنه پگماتیتی"),
    )

    val presetRegions: List<Pair<String, List<LatLon>>> = listOf(
        "محدوده مس پورفیری رفسنجان" to listOf(
            LatLon(30.25, 55.45),
            LatLon(30.25, 56.10),
            LatLon(29.75, 56.10),
            LatLon(29.75, 55.45),
        ),
        "پهنه طلای تکاب - زرشوران" to listOf(
            LatLon(36.92, 46.90),
            LatLon(36.92, 47.48),
            LatLon(36.45, 47.48),
            LatLon(36.45, 46.90),
        ),
        "پهنه آهن و چندفلزی بافق" to listOf(
            LatLon(32.10, 55.15),
            LatLon(32.10, 55.85),
            LatLon(31.40, 55.85),
            LatLon(31.40, 55.15),
        ),
        "زون مس-مولیبدن ارسباران" to listOf(
            LatLon(38.88, 46.38),
            LatLon(38.88, 47.02),
            LatLon(38.45, 47.02),
            LatLon(38.45, 46.38),
        ),
    )

    fun computeCentroid(points: List<LatLon>): LatLon {
        if (points.isEmpty()) return LatLon(32.42, 53.68)
        val avgLat = points.sumOf { it.lat } / points.size
        val avgLon = points.sumOf { it.lon } / points.size
        return LatLon(avgLat, avgLon)
    }

    fun haversineKm(a: LatLon, b: LatLon): Double {
        val r = 6371.0
        val dLat = (b.lat - a.lat) * PI / 180.0
        val dLon = (b.lon - a.lon) * PI / 180.0
        val lat1 = a.lat * PI / 180.0
        val lat2 = b.lat * PI / 180.0
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2.0 * r * atan2(sqrt(h), sqrt(1.0 - h))
    }

    fun computePerimeterKm(points: List<LatLon>): Double {
        if (points.size < 2) return 0.0
        var sum = 0.0
        for (i in points.indices) {
            val next = points[(i + 1) % points.size]
            sum += haversineKm(points[i], next)
        }
        return sum
    }

    fun computePolygonAreaKm2(points: List<LatLon>): Double {
        if (points.size < 3) return 0.0
        val centroid = computeCentroid(points)
        val kmPerDegLat = 111.32
        val kmPerDegLon = 111.32 * cos(centroid.lat * PI / 180.0)
        var area = 0.0
        for (i in points.indices) {
            val p1 = points[i]
            val p2 = points[(i + 1) % points.size]
            val x1 = (p1.lon - centroid.lon) * kmPerDegLon
            val y1 = (p1.lat - centroid.lat) * kmPerDegLat
            val x2 = (p2.lon - centroid.lon) * kmPerDegLon
            val y2 = (p2.lat - centroid.lat) * kmPerDegLat
            area += (x1 * y2 - x2 * y1)
        }
        return abs(area) / 2.0
    }

    private fun pointToSegmentDistanceKm(p: LatLon, a: LatLon, b: LatLon): Double {
        val latScale = 111.32
        val lonScale = 111.32 * cos(p.lat * PI / 180.0)
        val px = (p.lon - a.lon) * lonScale
        val py = (p.lat - a.lat) * latScale
        val bx = (b.lon - a.lon) * lonScale
        val by = (b.lat - a.lat) * latScale
        val lenSq = bx * bx + by * by
        if (lenSq == 0.0) return sqrt(px * px + py * py)
        val t = max(0.0, min(1.0, (px * bx + py * by) / lenSq))
        val dx = px - t * bx
        val dy = py - t * by
        return sqrt(dx * dx + dy * dy)
    }

    fun pointInPolygon(point: LatLon, polygon: List<LatLon>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].lon
            val yi = polygon[i].lat
            val xj = polygon[j].lon
            val yj = polygon[j].lat
            val intersect = ((yi > point.lat) != (yj > point.lat)) &&
                (point.lon < (xj - xi) * (point.lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-9) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    fun summarizeRegionContext(points: List<LatLon>): RegionContextSummary {
        val center = computeCentroid(points)
        val area = computePolygonAreaKm2(points)
        val perimeter = computePerimeterKm(points)
        val radiusThresholdKm = max(90.0, sqrt(area) * 1.5 + 45.0)

        val belt = geologicalBelts.firstOrNull { pointInPolygon(center, it.polygon) }
            ?: geologicalBelts.minByOrNull { b -> haversineKm(center, computeCentroid(b.polygon)) }
            ?: geologicalBelts.first()

        val nearbyAlterations = alterationZones
            .filter { haversineKm(center, it.center) <= radiusThresholdKm + it.radiusKm }
            .sortedBy { haversineKm(center, it.center) }

        val nearbyFaults = faultLineaments
            .filter { fault ->
                fault.points.zipWithNext().any { (a, b) ->
                    pointToSegmentDistanceKm(center, a, b) <= radiusThresholdKm
                }
            }

        val nearbyIndices = mineralIndices
            .filter { haversineKm(center, it.location) <= radiusThresholdKm * 1.4 }
            .sortedBy { haversineKm(center, it.location) }

        return RegionContextSummary(
            center = center,
            areaKm2 = area,
            perimeterKm = perimeter,
            dominantBelt = belt,
            nearbyAlterations = nearbyAlterations,
            nearbyFaults = nearbyFaults,
            nearbyMineralIndices = nearbyIndices,
        )
    }
}
