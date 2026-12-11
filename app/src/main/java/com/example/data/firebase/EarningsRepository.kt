package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.EarningRecord
import com.example.data.model.OjolPlatform
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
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

class EarningsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "Pengguna harus masuk dengan Google terlebih dahulu."
        }
        return uid
    }

    fun observeEarnings(userId: String): Flow<List<EarningRecord>> = flow {
        require(userId.isNotBlank()) { "User ID tidak boleh kosong." }
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "users/$userId/earnings"

        emitAll(
            db.collection("users")
                .document(userId)
                .collection("earnings")
                .orderBy("dateMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EarningRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<EarningRecord> { it.dateMillis }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun addEarning(
        platform: OjolPlatform,
        amount: Long,
        bonusAmount: Long,
        expenseAmount: Long,
        orderCount: Long,
        dateMillis: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/earnings"
        return try {
            val uid = requireUserId()
            validateInput(amount, bonusAmount, expenseAmount, orderCount, dateMillis, note)
            val docRef = db.collection("users")
                .document(uid)
                .collection("earnings")
                .document()
            docPath = docRef.path

            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val payload = mapOf(
                "userId" to uid,
                "platform" to platform.name,
                "amount" to amount,
                "bonusAmount" to bonusAmount,
                "expenseAmount" to expenseAmount,
                "orderCount" to orderCount,
                "dateMillis" to dateMillis,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEarning(
        earningId: String,
        platform: OjolPlatform,
        amount: Long,
        bonusAmount: Long,
        expenseAmount: Long,
        orderCount: Long,
        dateMillis: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/earnings/$earningId"
        return try {
            val uid = requireUserId()
            require(earningId.isNotBlank()) { "ID catatan tidak boleh kosong." }
            validateInput(amount, bonusAmount, expenseAmount, orderCount, dateMillis, note)
            val docRef = db.collection("users")
                .document(uid)
                .collection("earnings")
                .document(earningId)
            docPath = docRef.path

            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val updates = mapOf<String, Any>(
                "platform" to platform.name,
                "amount" to amount,
                "bonusAmount" to bonusAmount,
                "expenseAmount" to expenseAmount,
                "orderCount" to orderCount,
                "dateMillis" to dateMillis,
                "note" to (cleanNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEarning(earningId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/earnings/$earningId"
        return try {
            val uid = requireUserId()
            require(earningId.isNotBlank()) { "ID catatan tidak boleh kosong." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("earnings")
                .document(earningId)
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

    private fun validateInput(
        amount: Long,
        bonusAmount: Long,
        expenseAmount: Long,
        orderCount: Long,
        dateMillis: Long,
        note: String?
    ) {
        require(amount in 1L..50_000_000L) {
            "Pendapatan harus antara Rp 1 hingga Rp 50.000.000."
        }
        require(bonusAmount in 0L..20_000_000L) {
            "Bonus harus antara Rp 0 hingga Rp 20.000.000."
        }
        require(expenseAmount in 0L..20_000_000L) {
            "Pengeluaran harus antara Rp 0 hingga Rp 20.000.000."
        }
        require(orderCount in 1L..200L) {
            "Jumlah order harus antara 1 hingga 200."
        }
        require(dateMillis > 0L) {
            "Tanggal tidak valid."
        }
        val trimmedNoteLength = note?.trim()?.length ?: 0
        require(trimmedNoteLength <= 200) {
            "Catatan maksimal 200 karakter."
        }
    }
}
