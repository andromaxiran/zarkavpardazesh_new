package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ExplorationReport
import com.example.data.model.TenderEvaluation
import com.example.data.model.TenderStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ZarkavFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("کاربر برای دسترسی به پایگاه داده باید با گوگل وارد شود.")
    }

    fun observeExplorationReports(userId: String): Flow<List<ExplorationReport>> = flow {
        val currentUid = auth.currentUser?.uid
        require(!currentUid.isNullOrBlank() && currentUid == userId) {
            "دسترسی نامعتبر به گزارش‌های اکتشافی"
        }
        val path = "users/$userId/exploration_reports"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("exploration_reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExplorationReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExplorationReport(report: ExplorationReport): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exploration_reports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("exploration_reports")
                .document()
            docPath = docRef.path

            val safeTitle = report.title.trim().take(120).ifBlank { "محدوده اکتشافی زرکاو" }
            val safeScore = report.mineralPotentialScore.coerceIn(0, 100)
            val safeMinerals = report.targetMinerals.map { it.trim().take(40) }.filter { it.isNotBlank() }.take(10)

            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "centerLat" to report.centerLat.coerceIn(-90.0, 90.0),
                "centerLon" to report.centerLon.coerceIn(-180.0, 180.0),
                "areaKm2" to report.areaKm2.coerceIn(0.0, 1_000_000.0),
                "polygonSummary" to report.polygonSummary.trim().take(500).ifBlank { "محدوده منتخب" },
                "tectonicBelt" to report.tectonicBelt.trim().take(120).ifBlank { "پهنه زمین‌شناسی ایران" },
                "mineralPotentialScore" to safeScore,
                "dominantAlteration" to report.dominantAlteration.trim().take(80).ifBlank { "فیلیک-آرژیلیک" },
                "alterationsSummary" to report.alterationsSummary.trim().take(2000).ifBlank { "نیاز به بررسی تکمیلی" },
                "faultsSummary" to report.faultsSummary.trim().take(2000).ifBlank { "نیاز به بررسی تکمیلی" },
                "mineralIndicesSummary" to report.mineralIndicesSummary.trim().take(2000).ifBlank { "نیاز به بررسی تکمیلی" },
                "geologySummary" to report.geologySummary.trim().take(2500).ifBlank { "نیاز به بررسی تکمیلی" },
                "recommendedNextSteps" to report.recommendedNextSteps.trim().take(2000).ifBlank { "نمونه‌برداری ژئوشیمیایی" },
                "targetMinerals" to safeMinerals,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExplorationReport(
        reportId: String,
        title: String,
        recommendedNextSteps: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exploration_reports/$reportId"
        return try {
            val uid = requireUserId()
            require(reportId.isNotBlank()) { "شناسه گزارش نباید خالی باشد" }
            val safeTitle = title.trim().take(120)
            val safeSteps = recommendedNextSteps.trim().take(2000)
            require(safeTitle.isNotEmpty() && safeSteps.isNotEmpty()) { "عنوان و اقدامات پیشنهادی الزامی است" }

            val docRef = db.collection("users")
                .document(uid)
                .collection("exploration_reports")
                .document(reportId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to safeTitle,
                    "recommendedNextSteps" to safeSteps,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExplorationReport(reportId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exploration_reports/$reportId"
        return try {
            val uid = requireUserId()
            require(reportId.isNotBlank()) { "شناسه گزارش نامعتبر است" }
            val docRef = db.collection("users")
                .document(uid)
                .collection("exploration_reports")
                .document(reportId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeTenderEvaluations(userId: String): Flow<List<TenderEvaluation>> = flow {
        val currentUid = auth.currentUser?.uid
        require(!currentUid.isNullOrBlank() && currentUid == userId) {
            "دسترسی نامعتبر به ارزیابی‌های مزایده‌ای"
        }
        val path = "users/$userId/tender_evaluations"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("tender_evaluations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TenderEvaluation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTenderEvaluation(evaluation: TenderEvaluation): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tender_evaluations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("tender_evaluations")
                .document()
            docPath = docRef.path

            val safeStatus = TenderStatus.fromRaw(evaluation.status).name
            val payload = mapOf(
                "userId" to uid,
                "tenderCode" to evaluation.tenderCode.trim().take(60).ifBlank { "TENDER-01" },
                "title" to evaluation.title.trim().take(160).ifBlank { "محدوده مزایده‌ای" },
                "province" to evaluation.province.trim().take(80).ifBlank { "نامشخص" },
                "targetMineral" to evaluation.targetMineral.trim().take(80).ifBlank { "مس و طلا" },
                "centerLat" to evaluation.centerLat.coerceIn(-90.0, 90.0),
                "centerLon" to evaluation.centerLon.coerceIn(-180.0, 180.0),
                "areaHectares" to evaluation.areaHectares.coerceIn(0.0, 10_000_000.0),
                "feasibilityScore" to evaluation.feasibilityScore.coerceIn(0, 100),
                "geologicalMatch" to evaluation.geologicalMatch.trim().take(2000).ifBlank { "در انتظار بررسی" },
                "riskAssessment" to evaluation.riskAssessment.trim().take(2000).ifBlank { "در انتظار بررسی" },
                "biddingRecommendation" to evaluation.biddingRecommendation.trim().take(2000).ifBlank { "بررسی میدانی پیش از پیشنهاد" },
                "status" to safeStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTenderEvaluation(tenderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tender_evaluations/$tenderId"
        return try {
            val uid = requireUserId()
            require(tenderId.isNotBlank()) { "شناسه ارزیابی نامعتبر است" }
            val docRef = db.collection("users")
                .document(uid)
                .collection("tender_evaluations")
                .document(tenderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
