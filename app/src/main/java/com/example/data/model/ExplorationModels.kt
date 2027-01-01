package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TenderStatus {
    DRAFT,
    EVALUATED,
    ARCHIVED;

    companion object {
        fun fromRaw(raw: String?): TenderStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class ExplorationReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val centerLat: Double = 0.0,
    val centerLon: Double = 0.0,
    val areaKm2: Double = 0.0,
    val polygonSummary: String = "",
    val tectonicBelt: String = "",
    val mineralPotentialScore: Int = 0,
    val dominantAlteration: String = "",
    val alterationsSummary: String = "",
    val faultsSummary: String = "",
    val mineralIndicesSummary: String = "",
    val geologySummary: String = "",
    val recommendedNextSteps: String = "",
    val targetMinerals: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TenderEvaluation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tenderCode: String = "",
    val title: String = "",
    val province: String = "",
    val targetMineral: String = "",
    val centerLat: Double = 0.0,
    val centerLon: Double = 0.0,
    val areaHectares: Double = 0.0,
    val feasibilityScore: Int = 0,
    val geologicalMatch: String = "",
    val riskAssessment: String = "",
    val biddingRecommendation: String = "",
    val status: String = TenderStatus.EVALUATED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class LatLon(
    val lat: Double,
    val lon: Double,
)

enum class AlterationType(val faName: String) {
    ARGILLIC("آرژیلیک"),
    PHYLLIC("فیلیک"),
    PROPYLITIC("پروپیلیتیک"),
    SILICIC_GOSSAN("سیلیسی و کلاهک آهنی"),
}

data class AlterationZone(
    val id: String,
    val name: String,
    val type: AlterationType,
    val center: LatLon,
    val radiusKm: Double,
    val intensityPercent: Int,
)

data class FaultLineament(
    val id: String,
    val name: String,
    val points: List<LatLon>,
    val faultType: String,
    val strikeAzimuth: String,
)

data class MineralIndexPoint(
    val id: String,
    val name: String,
    val mineral: String,
    val symbol: String,
    val location: LatLon,
    val belt: String,
    val status: String,
)

data class GeologicalBelt(
    val id: String,
    val name: String,
    val description: String,
    val primaryCommodities: List<String>,
    val polygon: List<LatLon>,
)

data class RegionContextSummary(
    val center: LatLon,
    val areaKm2: Double,
    val perimeterKm: Double,
    val dominantBelt: GeologicalBelt,
    val nearbyAlterations: List<AlterationZone>,
    val nearbyFaults: List<FaultLineament>,
    val nearbyMineralIndices: List<MineralIndexPoint>,
)

data class TenderFeedItem(
    val tenderCode: String,
    val title: String,
    val province: String,
    val targetMineral: String,
    val centerLat: Double,
    val centerLon: Double,
    val areaHectares: Double,
    val deadline: String = "",
    val noticeUrl: String = "",
    val notes: String = "",
)

enum class BaseMapStyle(val id: String, val faTitle: String) {
    SATELLITE("satellite", "ماهواره‌ای"),
    TOPO("topo", "توپوگرافی"),
    OSM("osm", "معابر"),
}

data class CadastreBlock(
    val id: String,
    val blockCode: String,
    val title: String,
    val province: String = "",
    val mineral: String = "",
    val status: String = "",
    val center: LatLon,
    val polygon: List<LatLon> = emptyList(),
    val areaHectares: Double = 0.0,
    val sourceLabel: String = "",
)

data class GsiFeature(
    val id: String,
    val name: String,
    val category: String,
    val detail: String,
    val location: LatLon,
    val sourceLabel: String = "",
)

data class GeoPortalQueryResult(
    val cadastreBlocks: List<CadastreBlock> = emptyList(),
    val gsiFeatures: List<GsiFeature> = emptyList(),
    val cadastreStatusMessage: String = "",
    val gsiStatusMessage: String = "",
)

