package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ZarkavAiService
import com.example.data.geology.IranGeologyCatalog
import com.example.data.local.ZarkavLocalGuestStore
import com.example.data.model.ExplorationReport
import com.example.data.model.LatLon
import com.example.data.model.RegionContextSummary
import com.example.data.model.TenderEvaluation
import com.example.data.model.TenderStatus
import com.example.data.prefs.SettingsRepository
import com.example.data.remote.TenderBackendClient
import com.example.data.repository.ZarkavFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "ZarkavViewModel"

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface ExplorationAiState {
    data object Idle : ExplorationAiState
    data class Analyzing(val streamedChars: Int = 0) : ExplorationAiState
    data class Completed(val report: ExplorationReport, val savedToCloud: Boolean) : ExplorationAiState
    data class Error(val message: String) : ExplorationAiState
}

sealed interface TenderAiState {
    data object Idle : TenderAiState
    data class Evaluating(val streamedChars: Int = 0) : TenderAiState
    data class Completed(val evaluation: TenderEvaluation, val savedToCloud: Boolean) : TenderAiState
    data class Error(val message: String) : TenderAiState
}

sealed interface BackendFeedState {
    data object NotConfigured : BackendFeedState
    data object Loading : BackendFeedState
    data class Loaded(val items: List<com.example.data.model.TenderFeedItem>) : BackendFeedState
    data class Error(val message: String) : BackendFeedState
}

data class MapLayerConfig(
    val showBelts: Boolean = true,
    val showAlterations: Boolean = true,
    val showFaults: Boolean = true,
    val showIndices: Boolean = true,
)

class ZarkavViewModel(
    private val repository: ZarkavFirestoreRepository?,
    private val localGuestStore: ZarkavLocalGuestStore,
    private val aiService: ZarkavAiService,
    private val settingsRepository: SettingsRepository,
    private val tenderBackendClient: TenderBackendClient,
    val currentUserId: String?,
) : ViewModel() {

    val isGuestMode: Boolean = currentUserId.isNullOrBlank() || repository == null

    val reportsState: StateFlow<CloudUiState<List<ExplorationReport>>> =
        (if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeExplorationReports(currentUserId)
        } else {
            localGuestStore.observeReports()
        })
            .map<List<ExplorationReport>, CloudUiState<List<ExplorationReport>>> {
                CloudUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing exploration reports", rootError)
                emit(CloudUiState.Error(rootError.message ?: "خطا در دریافت گزارش‌های اکتشافی"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading,
            )

    val tendersState: StateFlow<CloudUiState<List<TenderEvaluation>>> =
        (if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeTenderEvaluations(currentUserId)
        } else {
            localGuestStore.observeTenders()
        })
            .map<List<TenderEvaluation>, CloudUiState<List<TenderEvaluation>>> {
                CloudUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing tender evaluations", rootError)
                emit(CloudUiState.Error(rootError.message ?: "خطا در دریافت ارزیابی‌های مزایده‌ای"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading,
            )

    val backendUrl: StateFlow<String> = settingsRepository.backendEndpointUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val backendToken: StateFlow<String> = settingsRepository.backendApiToken
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val darkFieldMode: StateFlow<Boolean?> = settingsRepository.darkFieldMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _layerConfig = MutableStateFlow(MapLayerConfig())
    val layerConfig: StateFlow<MapLayerConfig> = _layerConfig.asStateFlow()

    private val _selectedPolygon = MutableStateFlow<List<LatLon>>(
        IranGeologyCatalog.presetRegions.first().second
    )
    val selectedPolygon: StateFlow<List<LatLon>> = _selectedPolygon.asStateFlow()

    val regionContext: StateFlow<RegionContextSummary?> = _selectedPolygon
        .map { pts ->
            if (pts.size >= 3) IranGeologyCatalog.summarizeRegionContext(pts) else null
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = IranGeologyCatalog.summarizeRegionContext(
                IranGeologyCatalog.presetRegions.first().second
            ),
        )

    private val _explorationAiState = MutableStateFlow<ExplorationAiState>(ExplorationAiState.Idle)
    val explorationAiState: StateFlow<ExplorationAiState> = _explorationAiState.asStateFlow()

    private val _tenderAiState = MutableStateFlow<TenderAiState>(TenderAiState.Idle)
    val tenderAiState: StateFlow<TenderAiState> = _tenderAiState.asStateFlow()

    private val _backendFeedState = MutableStateFlow<BackendFeedState>(BackendFeedState.NotConfigured)
    val backendFeedState: StateFlow<BackendFeedState> = _backendFeedState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun toggleBelts() {
        _layerConfig.value = _layerConfig.value.copy(showBelts = !_layerConfig.value.showBelts)
    }

    fun toggleAlterations() {
        _layerConfig.value = _layerConfig.value.copy(showAlterations = !_layerConfig.value.showAlterations)
    }

    fun toggleFaults() {
        _layerConfig.value = _layerConfig.value.copy(showFaults = !_layerConfig.value.showFaults)
    }

    fun toggleIndices() {
        _layerConfig.value = _layerConfig.value.copy(showIndices = !_layerConfig.value.showIndices)
    }

    fun addPolygonVertex(point: LatLon) {
        val clamped = LatLon(
            lat = point.lat.coerceIn(IranGeologyCatalog.MIN_LAT, IranGeologyCatalog.MAX_LAT),
            lon = point.lon.coerceIn(IranGeologyCatalog.MIN_LON, IranGeologyCatalog.MAX_LON),
        )
        _selectedPolygon.value = _selectedPolygon.value + clamped
    }

    fun createBoxAroundPoint(center: LatLon, halfSpanDeg: Double = 0.25) {
        val lat = center.lat.coerceIn(IranGeologyCatalog.MIN_LAT + 0.2, IranGeologyCatalog.MAX_LAT - 0.2)
        val lon = center.lon.coerceIn(IranGeologyCatalog.MIN_LON + 0.2, IranGeologyCatalog.MAX_LON - 0.2)
        _selectedPolygon.value = listOf(
            LatLon(lat + halfSpanDeg, lon - halfSpanDeg),
            LatLon(lat + halfSpanDeg, lon + halfSpanDeg),
            LatLon(lat - halfSpanDeg, lon + halfSpanDeg),
            LatLon(lat - halfSpanDeg, lon - halfSpanDeg),
        )
    }

    fun selectPresetRegion(points: List<LatLon>) {
        _selectedPolygon.value = points
    }

    fun undoLastVertex() {
        val current = _selectedPolygon.value
        if (current.isNotEmpty()) {
            _selectedPolygon.value = current.dropLast(1)
        }
    }

    fun clearPolygon() {
        _selectedPolygon.value = emptyList()
    }

    fun dismissExplorationAiResult() {
        _explorationAiState.value = ExplorationAiState.Idle
    }

    fun dismissTenderAiResult() {
        _tenderAiState.value = TenderAiState.Idle
    }

    fun analyzeSelectedRegion(regionTitle: String) {
        val polygon = _selectedPolygon.value
        if (polygon.size < 3) {
            _snackbarMessage.value = "برای تحلیل محدوده، حداقل ۳ نقطه روی نقشه انتخاب کنید."
            return
        }
        val summary = IranGeologyCatalog.summarizeRegionContext(polygon)
        val safeTitle = regionTitle.trim().ifBlank {
            "محدوده ${summary.dominantBelt.name.take(36)}"
        }

        viewModelScope.launch {
            _explorationAiState.value = ExplorationAiState.Analyzing(0)
            try {
                val aiResult = aiService.analyzeExplorationRegion(
                    title = safeTitle,
                    polygon = polygon,
                    contextSummary = summary,
                    onPartialProgress = { chars ->
                        _explorationAiState.value = ExplorationAiState.Analyzing(chars)
                    },
                )
                val polygonSummary = polygon.joinToString(" -> ") {
                    String.format(Locale.US, "(%.3f, %.3f)", it.lat, it.lon)
                }.take(500)

                val draftReport = ExplorationReport(
                    userId = currentUserId ?: "guest",
                    title = safeTitle.take(120),
                    centerLat = summary.center.lat,
                    centerLon = summary.center.lon,
                    areaKm2 = summary.areaKm2,
                    polygonSummary = polygonSummary,
                    tectonicBelt = summary.dominantBelt.name,
                    mineralPotentialScore = aiResult.mineralPotentialScore,
                    dominantAlteration = aiResult.dominantAlteration,
                    alterationsSummary = aiResult.alterationsSummary,
                    faultsSummary = aiResult.faultsSummary,
                    mineralIndicesSummary = aiResult.mineralIndicesSummary,
                    geologySummary = aiResult.geologySummary,
                    recommendedNextSteps = aiResult.recommendedNextSteps,
                    targetMinerals = aiResult.targetMinerals,
                )

                if (repository != null && !currentUserId.isNullOrBlank()) {
                    val savedId = repository.saveExplorationReport(draftReport).getOrNull()
                    if (savedId != null) {
                        _explorationAiState.value = ExplorationAiState.Completed(
                            report = draftReport.copy(id = savedId),
                            savedToCloud = true,
                        )
                        _snackbarMessage.value = "تحلیل هوشمند انجام و در حساب شما ذخیره شد."
                    } else {
                        _explorationAiState.value = ExplorationAiState.Completed(
                            report = draftReport,
                            savedToCloud = false,
                        )
                        _snackbarMessage.value = "تحلیل آماده شد اما ذخیره ابری با خطا مواجه شد."
                    }
                } else {
                    val localId = localGuestStore.saveReport(draftReport).getOrNull()
                    _explorationAiState.value = ExplorationAiState.Completed(
                        report = if (localId != null) draftReport.copy(id = localId) else draftReport,
                        savedToCloud = false,
                    )
                    _snackbarMessage.value = "تحلیل هوشمند انجام و روی دستگاه ذخیره شد."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Exploration AI timed out", e)
                _explorationAiState.value = ExplorationAiState.Error(
                    "زمان تحلیل هوشمند به پایان رسید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exploration AI failed", e)
                _explorationAiState.value = ExplorationAiState.Error(
                    e.localizedMessage ?: "خطا در تحلیل هوشمند منطقه"
                )
            }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            val result = if (repository != null && !currentUserId.isNullOrBlank()) {
                repository.deleteExplorationReport(reportId)
            } else {
                localGuestStore.deleteReport(reportId)
            }
            if (result.isSuccess) {
                _snackbarMessage.value = "گزارش حذف شد."
            } else {
                _snackbarMessage.value = result.exceptionOrNull()?.localizedMessage ?: "حذف گزارش ناموفق بود."
            }
        }
    }

    fun evaluateTender(
        tenderCode: String,
        title: String,
        province: String,
        targetMineral: String,
        lat: Double,
        lon: Double,
        areaHectares: Double,
        notes: String,
    ) {
        val safeLat = lat.coerceIn(IranGeologyCatalog.MIN_LAT, IranGeologyCatalog.MAX_LAT)
        val safeLon = lon.coerceIn(IranGeologyCatalog.MIN_LON, IranGeologyCatalog.MAX_LON)
        val box = listOf(
            LatLon(safeLat + 0.08, safeLon - 0.08),
            LatLon(safeLat + 0.08, safeLon + 0.08),
            LatLon(safeLat - 0.08, safeLon + 0.08),
            LatLon(safeLat - 0.08, safeLon - 0.08),
        )
        val contextSummary = IranGeologyCatalog.summarizeRegionContext(box)

        viewModelScope.launch {
            _tenderAiState.value = TenderAiState.Evaluating(0)
            try {
                val aiResult = aiService.evaluateTenderZone(
                    tenderCode = tenderCode.ifBlank { "ZRK-${System.currentTimeMillis() % 10000}" },
                    title = title.ifBlank { "محدوده مزایده‌ای ${province.ifBlank { "ایران" }}" },
                    province = province.ifBlank { "نامشخص" },
                    targetMineral = targetMineral.ifBlank { "مس و طلا" },
                    lat = safeLat,
                    lon = safeLon,
                    areaHectares = areaHectares.coerceAtLeast(1.0),
                    notes = notes,
                    contextSummary = contextSummary,
                    onPartialProgress = { chars ->
                        _tenderAiState.value = TenderAiState.Evaluating(chars)
                    },
                )
                val evaluation = TenderEvaluation(
                    userId = currentUserId ?: "guest",
                    tenderCode = tenderCode.ifBlank { "ZRK-${System.currentTimeMillis() % 10000}" },
                    title = title.ifBlank { "محدوده مزایده‌ای ${province.ifBlank { "ایران" }}" },
                    province = province.ifBlank { "نامشخص" },
                    targetMineral = targetMineral.ifBlank { "مس و طلا" },
                    centerLat = safeLat,
                    centerLon = safeLon,
                    areaHectares = areaHectares.coerceAtLeast(1.0),
                    feasibilityScore = aiResult.feasibilityScore,
                    geologicalMatch = aiResult.geologicalMatch,
                    riskAssessment = aiResult.riskAssessment,
                    biddingRecommendation = aiResult.biddingRecommendation,
                    status = TenderStatus.EVALUATED.name,
                )

                if (repository != null && !currentUserId.isNullOrBlank()) {
                    val savedId = repository.saveTenderEvaluation(evaluation).getOrNull()
                    _tenderAiState.value = TenderAiState.Completed(
                        evaluation = if (savedId != null) evaluation.copy(id = savedId) else evaluation,
                        savedToCloud = savedId != null,
                    )
                    _snackbarMessage.value = if (savedId != null) {
                        "ارزیابی محدوده مزایده‌ای ذخیره شد."
                    } else {
                        "ارزیابی انجام شد اما ذخیره ابری ناموفق بود."
                    }
                } else {
                    val localId = localGuestStore.saveTender(evaluation).getOrNull()
                    _tenderAiState.value = TenderAiState.Completed(
                        evaluation = if (localId != null) evaluation.copy(id = localId) else evaluation,
                        savedToCloud = false,
                    )
                    _snackbarMessage.value = "ارزیابی مزایده روی دستگاه ذخیره شد."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tender AI timed out", e)
                _tenderAiState.value = TenderAiState.Error("زمان ارزیابی مزایده به پایان رسید. دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tender AI failed", e)
                _tenderAiState.value = TenderAiState.Error(
                    e.localizedMessage ?: "خطا در ارزیابی محدوده مزایده‌ای"
                )
            }
        }
    }

    fun deleteTenderEvaluation(tenderId: String) {
        viewModelScope.launch {
            val result = if (repository != null && !currentUserId.isNullOrBlank()) {
                repository.deleteTenderEvaluation(tenderId)
            } else {
                localGuestStore.deleteTender(tenderId)
            }
            if (result.isSuccess) {
                _snackbarMessage.value = "ارزیابی مزایده‌ای حذف شد."
            } else {
                _snackbarMessage.value = result.exceptionOrNull()?.localizedMessage ?: "حذف ارزیابی ناموفق بود."
            }
        }
    }

    fun saveBackendConfig(url: String, token: String) {
        viewModelScope.launch {
            settingsRepository.saveBackendConfig(url, token)
            _snackbarMessage.value = "تنظیمات اتصال بک‌اند ذخیره شد."
            if (url.isNotBlank()) {
                fetchTendersFromBackend(url, token)
            } else {
                _backendFeedState.value = BackendFeedState.NotConfigured
            }
        }
    }

    fun fetchTendersFromBackend(
        urlOverride: String? = null,
        tokenOverride: String? = null,
    ) {
        val url = (urlOverride ?: backendUrl.value).trim()
        val token = (tokenOverride ?: backendToken.value).trim()
        if (url.isBlank()) {
            _backendFeedState.value = BackendFeedState.NotConfigured
            return
        }
        viewModelScope.launch {
            _backendFeedState.value = BackendFeedState.Loading
            val res = tenderBackendClient.fetchTendersFromCustomBackend(url, token)
            res.onSuccess { list ->
                _backendFeedState.value = BackendFeedState.Loaded(list)
                _snackbarMessage.value = "${list.size} محدوده از سرور بک‌اند دریافت شد."
            }.onFailure { err ->
                _backendFeedState.value = BackendFeedState.Error(
                    err.localizedMessage ?: "خطا در ارتباط با سرور بک‌اند"
                )
            }
        }
    }

    fun toggleDarkFieldMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDarkFieldMode(enabled)
        }
    }
}
