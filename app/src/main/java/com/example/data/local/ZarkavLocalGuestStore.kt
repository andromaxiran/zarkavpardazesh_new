package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.model.ExplorationReport
import com.example.data.model.TenderEvaluation
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

private const val TAG = "ZarkavLocalGuestStore"

class ZarkavLocalGuestStore(private val context: Context) {

    private val ioLock = Any()

    private val file: File
        get() = File(context.filesDir, "zarkav_guest_cache.json")

    private val _reports = MutableStateFlow<List<ExplorationReport>>(emptyList())
    private val _tenders = MutableStateFlow<List<TenderEvaluation>>(emptyList())

    init {
        loadFromDisk()
    }

    fun observeReports(): Flow<List<ExplorationReport>> = _reports.asStateFlow()

    fun observeTenders(): Flow<List<TenderEvaluation>> = _tenders.asStateFlow()

    suspend fun saveReport(report: ExplorationReport): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val id = report.id.ifBlank { "local_rep_${UUID.randomUUID().toString().take(8)}" }
            val now = Timestamp(Date())
            val saved = report.copy(
                id = id,
                userId = "guest",
                createdAt = report.createdAt ?: now,
                updatedAt = now,
            )
            _reports.value = listOf(saved) + _reports.value.filterNot { it.id == id }
            persistToDisk()
            id
        }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            _reports.value = _reports.value.filterNot { it.id == reportId }
            persistToDisk()
        }
    }

    suspend fun saveTender(evaluation: TenderEvaluation): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val id = evaluation.id.ifBlank { "local_ten_${UUID.randomUUID().toString().take(8)}" }
            val now = Timestamp(Date())
            val saved = evaluation.copy(
                id = id,
                userId = "guest",
                createdAt = evaluation.createdAt ?: now,
                updatedAt = now,
            )
            _tenders.value = listOf(saved) + _tenders.value.filterNot { it.id == id }
            persistToDisk()
            id
        }
    }

    suspend fun deleteTender(tenderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            _tenders.value = _tenders.value.filterNot { it.id == tenderId }
            persistToDisk()
        }
    }

    private fun loadFromDisk(): Unit = synchronized(ioLock) {
        try {
            if (!file.exists()) return
            val raw = file.readText()
            if (raw.isBlank()) return
            val root = JSONObject(raw)

            val reportsArray = root.optJSONArray("reports") ?: JSONArray()
            val loadedReports = buildList {
                for (i in 0 until reportsArray.length()) {
                    val o = reportsArray.optJSONObject(i) ?: continue
                    val mineralsArr = o.optJSONArray("targetMinerals") ?: JSONArray()
                    val minerals = (0 until mineralsArr.length()).mapNotNull {
                        mineralsArr.optString(it).takeIf { s -> s.isNotBlank() }
                    }
                    val tsMillis = o.optLong("createdAtMs", System.currentTimeMillis())
                    val ts = Timestamp(Date(tsMillis))
                    add(
                        ExplorationReport(
                            id = o.optString("id"),
                            userId = "guest",
                            title = o.optString("title"),
                            centerLat = o.optDouble("centerLat"),
                            centerLon = o.optDouble("centerLon"),
                            areaKm2 = o.optDouble("areaKm2"),
                            polygonSummary = o.optString("polygonSummary"),
                            tectonicBelt = o.optString("tectonicBelt"),
                            mineralPotentialScore = o.optInt("mineralPotentialScore"),
                            dominantAlteration = o.optString("dominantAlteration"),
                            alterationsSummary = o.optString("alterationsSummary"),
                            faultsSummary = o.optString("faultsSummary"),
                            mineralIndicesSummary = o.optString("mineralIndicesSummary"),
                            geologySummary = o.optString("geologySummary"),
                            recommendedNextSteps = o.optString("recommendedNextSteps"),
                            targetMinerals = minerals,
                            createdAt = ts,
                            updatedAt = ts,
                        )
                    )
                }
            }
            _reports.value = loadedReports

            val tendersArray = root.optJSONArray("tenders") ?: JSONArray()
            val loadedTenders = buildList {
                for (i in 0 until tendersArray.length()) {
                    val o = tendersArray.optJSONObject(i) ?: continue
                    val tsMillis = o.optLong("createdAtMs", System.currentTimeMillis())
                    val ts = Timestamp(Date(tsMillis))
                    add(
                        TenderEvaluation(
                            id = o.optString("id"),
                            userId = "guest",
                            tenderCode = o.optString("tenderCode"),
                            title = o.optString("title"),
                            province = o.optString("province"),
                            targetMineral = o.optString("targetMineral"),
                            centerLat = o.optDouble("centerLat"),
                            centerLon = o.optDouble("centerLon"),
                            areaHectares = o.optDouble("areaHectares"),
                            feasibilityScore = o.optInt("feasibilityScore"),
                            geologicalMatch = o.optString("geologicalMatch"),
                            riskAssessment = o.optString("riskAssessment"),
                            biddingRecommendation = o.optString("biddingRecommendation"),
                            status = o.optString("status", "EVALUATED"),
                            createdAt = ts,
                            updatedAt = ts,
                        )
                    )
                }
            }
            _tenders.value = loadedTenders
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to read guest cache", t)
        }
    }

    private fun persistToDisk(): Unit = synchronized(ioLock) {
        try {
            val reportsArray = JSONArray()
            _reports.value.forEach { r ->
                reportsArray.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("centerLat", r.centerLat)
                        put("centerLon", r.centerLon)
                        put("areaKm2", r.areaKm2)
                        put("polygonSummary", r.polygonSummary)
                        put("tectonicBelt", r.tectonicBelt)
                        put("mineralPotentialScore", r.mineralPotentialScore)
                        put("dominantAlteration", r.dominantAlteration)
                        put("alterationsSummary", r.alterationsSummary)
                        put("faultsSummary", r.faultsSummary)
                        put("mineralIndicesSummary", r.mineralIndicesSummary)
                        put("geologySummary", r.geologySummary)
                        put("recommendedNextSteps", r.recommendedNextSteps)
                        put("targetMinerals", JSONArray(r.targetMinerals))
                        put("createdAtMs", r.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }

            val tendersArray = JSONArray()
            _tenders.value.forEach { t ->
                tendersArray.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("tenderCode", t.tenderCode)
                        put("title", t.title)
                        put("province", t.province)
                        put("targetMineral", t.targetMineral)
                        put("centerLat", t.centerLat)
                        put("centerLon", t.centerLon)
                        put("areaHectares", t.areaHectares)
                        put("feasibilityScore", t.feasibilityScore)
                        put("geologicalMatch", t.geologicalMatch)
                        put("riskAssessment", t.riskAssessment)
                        put("biddingRecommendation", t.biddingRecommendation)
                        put("status", t.status)
                        put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }

            val root = JSONObject().apply {
                put("reports", reportsArray)
                put("tenders", tendersArray)
            }
            file.parentFile?.mkdirs()
            file.writeText(root.toString())
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to persist guest cache", t)
        }
    }
}
