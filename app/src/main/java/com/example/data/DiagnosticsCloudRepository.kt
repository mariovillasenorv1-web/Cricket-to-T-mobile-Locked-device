package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudDiagnosticSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceModel: String = "",
    val simState: String = "",
    val simOperator: String = "",
    val networkOperator: String = "",
    val signalSummary: String = "",
    val readinessStatus: String = CarrierReadiness.NO_SIM_DETECTED.name,
    val reportText: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSetupProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val completedChecklistIds: List<String> = emptyList(),
    val completedApnSteps: List<Long> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

interface SetupCloudDataSource {
    fun observeSnapshots(): Flow<List<CloudDiagnosticSnapshot>>
    fun observeSetupProgress(): Flow<CloudSetupProgress?>
    suspend fun saveSnapshot(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?,
        note: String?
    ): Result<String>
    suspend fun updateSnapshotNote(snapshotId: String, note: String): Result<Unit>
    suspend fun deleteSnapshot(snapshotId: String): Result<Unit>
    suspend fun saveSetupProgress(
        completedChecklistIds: Set<String>,
        completedApnSteps: Set<Int>
    ): Result<Unit>
}

class DiagnosticsCloudRepository(
    private val db: FirebaseFirestore
) : SetupCloudDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    override fun observeSnapshots(): Flow<List<CloudDiagnosticSnapshot>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/diagnosticSnapshots"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("diagnosticSnapshots")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        CloudDiagnosticSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeSetupProgress(): Flow<CloudSetupProgress?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/setupProgress/current"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("setupProgress")
                .document("current")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudSetupProgress::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveSnapshot(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?,
        note: String?
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnosticSnapshots"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("diagnosticSnapshots")
                .document()
            docPath = docRef.path

            val modelLabel = "${diagnostics.manufacturer} ${diagnostics.model}".trim().ifBlank { "Unknown" }.take(120)
            val simState = (liveSnapshot?.simStateLabel ?: diagnostics.simStateLabel).ifBlank { "Unknown" }.take(80)
            val simOpName = liveSnapshot?.simOperatorName ?: diagnostics.simOperatorName
            val simOpCode = liveSnapshot?.simOperatorMccMnc ?: diagnostics.simOperatorCode
            val simOp = "$simOpName ($simOpCode)".trim().take(120)
            val netOpName = liveSnapshot?.networkOperatorName ?: diagnostics.networkOperatorName
            val netOpCode = liveSnapshot?.networkOperatorMccMnc ?: diagnostics.networkOperatorCode
            val netOp = "$netOpName ($netOpCode)".trim().take(120)
            val signalText = if (liveSnapshot != null) {
                val dbm = liveSnapshot.primaryDbm?.let { "$it dBm" } ?: "N/A"
                "${liveSnapshot.signalLabel} (${liveSnapshot.signalLevel}/4, $dbm, ${liveSnapshot.primaryTechnology})".take(160)
            } else {
                "${diagnostics.activeTransport} (${if (diagnostics.hasValidatedInternet) "Online" else "Offline"})".take(160)
            }
            val reportText = DiagnosticsReportFormatter.format(diagnostics, liveSnapshot)
                .ifBlank { "Diagnostic report unavailable" }
                .take(12000)
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            val payload = mapOf(
                "userId" to uid,
                "deviceModel" to modelLabel,
                "simState" to simState,
                "simOperator" to simOp,
                "networkOperator" to netOp,
                "signalSummary" to signalText,
                "readinessStatus" to diagnostics.readiness.name,
                "reportText" to reportText,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSnapshotNote(snapshotId: String, note: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnosticSnapshots/$snapshotId"
        return try {
            val uid = requireUserId()
            require(snapshotId.isNotBlank() && snapshotId.length <= 128) {
                "Invalid snapshot ID"
            }
            val docRef = db.collection("users")
                .document(uid)
                .collection("diagnosticSnapshots")
                .document(snapshotId)
            docPath = docRef.path

            val sanitizedNote = note.trim().take(500)
            docRef.update(
                mapOf(
                    "note" to sanitizedNote,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    override suspend fun deleteSnapshot(snapshotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnosticSnapshots/$snapshotId"
        return try {
            val uid = requireUserId()
            require(snapshotId.isNotBlank() && snapshotId.length <= 128) {
                "Invalid snapshot ID"
            }
            val docRef = db.collection("users")
                .document(uid)
                .collection("diagnosticSnapshots")
                .document(snapshotId)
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

    override suspend fun saveSetupProgress(
        completedChecklistIds: Set<String>,
        completedApnSteps: Set<Int>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/setupProgress/current"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("setupProgress")
                .document("current")
            docPath = docRef.path

            val checklistList = completedChecklistIds.take(20).sorted()
            val apnStepsList = completedApnSteps.take(20).sorted().map { it.toLong() }

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "completedChecklistIds" to checklistList,
                        "completedApnSteps" to apnStepsList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "completedChecklistIds" to checklistList,
                        "completedApnSteps" to apnStepsList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
