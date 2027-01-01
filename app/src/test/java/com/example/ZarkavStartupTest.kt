package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.geology.IranGeologyCatalog
import com.example.data.local.ZarkavLocalGuestStore
import com.example.data.model.ExplorationReport
import com.example.data.model.TenderEvaluation
import com.example.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.example.ui.BackendFeedState
import com.example.ui.CloudUiState
import com.example.ui.ExplorationAiState
import com.example.ui.MapLayerConfig
import com.example.ui.TenderAiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExplorationMapScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TendersScreen
import com.example.ui.theme.ZarkavTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZarkavStartupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `firebase generated strings exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        val clientId = context.getString(R.string.default_web_client_id)
        val appId = context.getString(R.string.google_app_id)
        assertTrue(dbId.isNotBlank())
        assertTrue(clientId.isNotBlank())
        assertTrue(appId.isNotBlank())
    }

    @Test
    fun `main activity launches without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertTrue(controller.get() != null)
    }

    @Test
    @Config(sdk = [34], qualifiers = "fa-rIR-xxxhdpi")
    fun `main activity launches cleanly in Persian RTL and xxxhdpi`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertTrue(controller.get() != null)
    }

    @Test
    fun `auth screen composes cleanly`() {
        composeRule.setContent {
            ZarkavTheme(darkTheme = true) {
                AuthScreen(onAuthSuccess = {}, onContinueAsGuest = {})
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `exploration map screen composes cleanly`() {
        val preset = IranGeologyCatalog.presetRegions.first().second
        val summary = IranGeologyCatalog.summarizeRegionContext(preset)
        composeRule.setContent {
            ZarkavTheme(darkTheme = true) {
                ExplorationMapScreen(
                    selectedPolygon = preset,
                    layerConfig = MapLayerConfig(),
                    regionContext = summary,
                    aiState = ExplorationAiState.Idle,
                    onToggleBelts = {},
                    onToggleAlterations = {},
                    onToggleFaults = {},
                    onToggleIndices = {},
                    onAddVertex = {},
                    onCreateBox = {},
                    onSelectPreset = {},
                    onUndoVertex = {},
                    onClearPolygon = {},
                    onAnalyzeRegion = {},
                    onDismissAiResult = {},
                    onExportPdf = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `reports tenders and settings compose cleanly`() {
        composeRule.setContent {
            ZarkavTheme(darkTheme = false) {
                ReportsScreen(
                    reportsState = CloudUiState.Success(
                        listOf(
                            ExplorationReport(
                                id = "rep_1",
                                title = "تست",
                                tectonicBelt = "ارومیه-دختر",
                                mineralPotentialScore = 85,
                                dominantAlteration = "فیلیک",
                            )
                        )
                    ),
                    onExportPdf = {},
                    onDeleteReport = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `tenders screen composes cleanly`() {
        composeRule.setContent {
            ZarkavTheme(darkTheme = true) {
                TendersScreen(
                    tendersState = CloudUiState.Success(
                        listOf(
                            TenderEvaluation(
                                id = "ten_1",
                                tenderCode = "1405",
                                title = "محدوده مس",
                                province = "کرمان",
                                targetMineral = "مس",
                                feasibilityScore = 80,
                            )
                        )
                    ),
                    tenderAiState = TenderAiState.Idle,
                    backendFeedState = BackendFeedState.NotConfigured,
                    backendUrl = "",
                    mapCentroid = null,
                    onRefreshBackendFeed = {},
                    onEvaluateTender = { _, _, _, _, _, _, _, _ -> },
                    onDismissAiResult = {},
                    onDeleteTender = {},
                    onExportTenderPdf = {},
                    onOpenSettings = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `settings screen composes cleanly`() {
        composeRule.setContent {
            ZarkavTheme(darkTheme = true) {
                SettingsScreen(
                    isGuestMode = true,
                    userEmail = null,
                    userName = null,
                    backendUrl = "",
                    backendToken = "",
                    isDarkMode = true,
                    onSaveBackendConfig = { _, _ -> },
                    onToggleDarkMode = {},
                    onSignOut = {},
                    onExitGuestMode = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `guest mode button is visible without scrolling and triggers callback`() {
        var enteredGuest = false
        composeRule.setContent {
            ZarkavTheme(darkTheme = true) {
                AuthScreen(
                    onAuthSuccess = {},
                    onContinueAsGuest = { enteredGuest = true },
                )
            }
        }
        composeRule.onNodeWithTag("guest_mode_button").performClick()
        composeRule.waitForIdle()
        assertTrue(enteredGuest)
    }

    @Test
    fun `settings repository persists guest mode preference`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.setGuestModePreferred(true)
        assertTrue(repo.guestModePreferred.first())
        repo.setGuestModePreferred(false)
        assertTrue(!repo.guestModePreferred.first())
    }

    @Test
    fun `local guest store saves and deletes reports and tenders`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ZarkavLocalGuestStore(context)

        val repId = store.saveReport(
            ExplorationReport(
                title = "گزارش تست مهمان",
                tectonicBelt = "ارومیه-دختر",
                mineralPotentialScore = 78,
            )
        ).getOrThrow()
        assertTrue(store.observeReports().first().any { it.id == repId })
        store.deleteReport(repId).getOrThrow()
        assertTrue(store.observeReports().first().none { it.id == repId })

        val tenId = store.saveTender(
            TenderEvaluation(
                tenderCode = "T-101",
                title = "مزایده تست مهمان",
                feasibilityScore = 82,
            )
        ).getOrThrow()
        assertTrue(store.observeTenders().first().any { it.id == tenId })
        store.deleteTender(tenId).getOrThrow()
        assertTrue(store.observeTenders().first().none { it.id == tenId })
    }
}
