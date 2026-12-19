package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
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
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class CafeFirestoreRepository(private val db: FirebaseFirestore) {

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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        shopName: String,
        ownerName: String,
        phone: String,
        address: String,
        upiNote: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim().take(100).ifBlank { "My Cyber Cafe" }
            val email = (auth.currentUser?.email ?: "").take(160)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to cleanShop,
                    "ownerName" to ownerName.trim().take(100),
                    "phone" to phone.filter { it.isDigit() || it == '+' }.take(20),
                    "address" to address.trim().take(240),
                    "upiNote" to upiNote.trim().take(120),
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "shopName" to cleanShop,
                    "ownerName" to ownerName.trim().take(100),
                    "phone" to phone.filter { it.isDigit() || it == '+' }.take(20),
                    "address" to address.trim().take(240),
                    "upiNote" to upiNote.trim().take(120),
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeCustomers(userId: String): Flow<List<CustomerEntry>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/customers"
        emitAll(
            db.collection("users").document(userId).collection("customers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCustomer(entry: CustomerEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers"
        return try {
            val uid = requireUserId()
            val cleanName = entry.name.trim().take(100)
            val cleanService = entry.serviceName.trim().take(120)
            require(cleanName.isNotEmpty() && cleanService.isNotEmpty()) {
                "Customer name and service are required"
            }
            val safeTotal = entry.totalCharge.coerceIn(0.0, 1_000_000.0)
            val safePaid = entry.paidAmount.coerceIn(0.0, safeTotal)
            val safeToken = entry.tokenNo.coerceIn(1, 99_999)
            val docRef = db.collection("users").document(uid).collection("customers").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "tokenNo" to safeToken,
                "name" to cleanName,
                "phone" to entry.phone.filter { it.isDigit() }.take(20),
                "serviceName" to cleanService,
                "serviceCategory" to sanitizeCategory(entry.serviceCategory),
                "totalCharge" to safeTotal,
                "paidAmount" to safePaid,
                "status" to if (entry.status == CustomerStatus.COMPLETED.displayName) "Completed" else "Pending",
                "docStatus" to if (entry.docStatus == DocStatus.COLLECTED.displayName) "Collected" else "Pending",
                "deliveryMode" to if (entry.deliveryMode == DeliveryMode.WHATSAPP_PDF.displayName) "WhatsApp PDF" else "Pickup",
                "notes" to entry.notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomer(customerId: String, entry: CustomerEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers/$customerId"
        return try {
            val uid = requireUserId()
            require(customerId.isNotBlank()) { "Customer ID is required" }
            val cleanName = entry.name.trim().take(100)
            val cleanService = entry.serviceName.trim().take(120)
            require(cleanName.isNotEmpty() && cleanService.isNotEmpty()) {
                "Customer name and service are required"
            }
            val safeTotal = entry.totalCharge.coerceIn(0.0, 1_000_000.0)
            val safePaid = entry.paidAmount.coerceIn(0.0, safeTotal)
            val docRef = db.collection("users").document(uid).collection("customers").document(customerId)
            docPath = docRef.path
            val updates = mapOf(
                "tokenNo" to entry.tokenNo.coerceIn(1, 99_999),
                "name" to cleanName,
                "phone" to entry.phone.filter { it.isDigit() }.take(20),
                "serviceName" to cleanService,
                "serviceCategory" to sanitizeCategory(entry.serviceCategory),
                "totalCharge" to safeTotal,
                "paidAmount" to safePaid,
                "status" to if (entry.status == CustomerStatus.COMPLETED.displayName) "Completed" else "Pending",
                "docStatus" to if (entry.docStatus == DocStatus.COLLECTED.displayName) "Collected" else "Pending",
                "deliveryMode" to if (entry.deliveryMode == DeliveryMode.WHATSAPP_PDF.displayName) "WhatsApp PDF" else "Pickup",
                "notes" to entry.notes.trim().take(300),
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

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers/$customerId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("customers").document(customerId)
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

    fun observeExpenses(userId: String): Flow<List<ExpenseEntry>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users").document(userId).collection("expenses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ExpenseEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpense(title: String, category: String, amount: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty() && amount > 0.0 && amount <= 1_000_000.0) {
                "Valid title and amount required"
            }
            val docRef = db.collection("users").document(uid).collection("expenses").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.trim().take(40).ifBlank { "Other" },
                    "amount" to amount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("expenses").document(expenseId)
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

    fun observeGlobalNotifications(userId: String): Flow<List<GlobalNotificationDoc>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "global_notifications"
        emitAll(
            db.collection("global_notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GlobalNotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeApplicants(userId: String): Flow<List<ApplicantProfile>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/applicants"
        emitAll(
            db.collection("users").document(userId).collection("applicants")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ApplicantProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addApplicant(profile: ApplicantProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applicants"
        return try {
            val uid = requireUserId()
            val cleanName = profile.fullName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Applicant full name is required" }
            val docRef = db.collection("users").document(uid).collection("applicants").document()
            docPath = docRef.path
            val payload = applicantPayloadMap(uid, profile, cleanName, includeCreatedAt = true)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApplicant(applicantId: String, profile: ApplicantProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applicants/$applicantId"
        return try {
            val uid = requireUserId()
            require(applicantId.isNotBlank()) { "Applicant ID is required" }
            val cleanName = profile.fullName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Applicant full name is required" }
            val docRef = db.collection("users").document(uid).collection("applicants").document(applicantId)
            docPath = docRef.path
            val updates = applicantPayloadMap(uid, profile, cleanName, includeCreatedAt = false)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApplicant(applicantId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applicants/$applicantId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("applicants").document(applicantId)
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

    private fun applicantPayloadMap(
        uid: String,
        p: ApplicantProfile,
        cleanName: String,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "fullName" to cleanName,
            "fatherName" to p.fatherName.trim().take(120),
            "motherName" to p.motherName.trim().take(120),
            "dob" to p.dob.trim().take(30),
            "gender" to p.gender.trim().take(30),
            "category" to p.category.trim().take(40).ifBlank { "General" },
            "aadhaarLast4" to p.aadhaarLast4.trim().take(40),
            "pan" to p.pan.trim().uppercase().take(20),
            "mobile" to p.mobile.filter { it.isDigit() || it == '+' }.take(20),
            "email" to p.email.trim().take(160),
            "address" to p.address.trim().take(300),
            "pin" to p.pin.filter { it.isDigit() }.take(12),
            "state" to p.state.trim().take(60),
            "qualification" to p.qualification.trim().take(120),
            "rollOrRegNo" to p.rollOrRegNo.trim().take(80),
            "photoPreset" to p.photoPreset.trim().take(40).ifBlank { ResizePreset.SSC_PHOTO.id },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["userId"] = uid
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun sanitizeCategory(raw: String): String {
        return ServiceCategory.entries.firstOrNull { it.displayName == raw }?.displayName
            ?: ServiceCategory.OTHER.displayName
    }
}
