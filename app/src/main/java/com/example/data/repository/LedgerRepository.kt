package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.model.UserPreferences
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.BengaliFormat
import com.google.firebase.Firebase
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

class LedgerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("হিসাব সংরক্ষণের আগে Google দিয়ে লগইন করুন।")
    }

    private fun transactionsCollection(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    private fun preferencesDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document("preferences")

    fun observeTransactions(userId: String): Flow<List<LedgerEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/transactions"
        emitAll(
            transactionsCollection(userId)
                .orderBy("dateEpochMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerEntry::class.java,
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

    fun observePreferences(userId: String): Flow<UserPreferences> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/settings/preferences"
        emitAll(
            preferencesDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        UserPreferences(userId = userId)
                    } else {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserPreferences(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: LedgerCategory,
        paymentMethod: PaymentMethod,
        note: String?,
        dateEpochMillis: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { category.labelBn }.take(80)
            require(amount > 0.0 && amount <= 1_000_000_000.0) {
                "সঠিক পরিমাণ লিখুন (০ এর বেশি)।"
            }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val safeDate = dateEpochMillis.coerceAtLeast(0L)
            val docRef = transactionsCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.name,
                "paymentMethod" to paymentMethod.name,
                "note" to cleanNote,
                "dateEpochMillis" to safeDate,
                "dateKey" to BengaliFormat.toDateKey(safeDate),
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

    suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: LedgerCategory,
        paymentMethod: PaymentMethod,
        note: String?,
        dateEpochMillis: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID must not be blank" }
            val cleanTitle = title.trim().ifBlank { category.labelBn }.take(80)
            require(amount > 0.0 && amount <= 1_000_000_000.0) {
                "সঠিক পরিমাণ লিখুন (০ এর বেশি)।"
            }
            val cleanNote = note?.trim()?.take(200)
            val safeDate = dateEpochMillis.coerceAtLeast(0L)
            val docRef = transactionsCollection(uid).document(transactionId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.name,
                "paymentMethod" to paymentMethod.name,
                "dateEpochMillis" to safeDate,
                "dateKey" to BengaliFormat.toDateKey(safeDate),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote.isNullOrEmpty()) {
                updates["note"] = FieldValue.delete()
            } else {
                updates["note"] = cleanNote
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID must not be blank" }
            val docRef = transactionsCollection(uid).document(transactionId)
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

    suspend fun savePreferences(
        monthlyBudget: Double,
        useBengaliDigits: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val validBudget = monthlyBudget.coerceIn(0.0, 1_000_000_000.0)
            val docRef = preferencesDoc(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "monthlyBudget" to validBudget,
                        "useBengaliDigits" to useBengaliDigits,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthlyBudget" to validBudget,
                        "useBengaliDigits" to useBengaliDigits,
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
