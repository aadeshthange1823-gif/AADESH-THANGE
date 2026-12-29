package com.example.data

import android.content.Context
import com.example.R
import com.example.core.Formatters
import com.example.core.ImageUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EnquiryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before continuing.")
    }

    fun observeMyEnquiries(userId: String): Flow<List<VehicleEnquiry>> = flow {
        val path = "enquiries"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VehicleEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllEnquiries(): Flow<List<VehicleEnquiry>> = flow {
        val path = "enquiries"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VehicleEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePhotos(enquiryId: String, ownerUserId: String, isAdmin: Boolean): Flow<List<EnquiryPhoto>> = flow {
        val path = "enquiries/$enquiryId/photos"
        val baseQuery = db.collection("enquiries").document(enquiryId).collection("photos")
        val query = if (isAdmin) baseQuery else baseQuery.whereEqualTo("ownerUserId", ownerUserId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(EnquiryPhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitEnquiry(
        draft: VehicleEnquiry,
        photos: List<LocalCapturedPhoto>
    ): Result<String> {
        var docPath = "enquiries"
        return try {
            val uid = requireUserId()
            require(draft.customerName.trim().isNotEmpty()) { "Customer name is required." }
            require(draft.customerPhone.trim().length >= 5) { "Enter a valid phone number." }

            val enquiryRef = db.collection("enquiries").document()
            docPath = enquiryRef.path
            val referenceCode = draft.referenceCode.ifBlank { Formatters.generateReferenceCode() }

            val rawPayload: Map<String, Any?> = mapOf(
                "userId" to uid,
                "referenceCode" to referenceCode.take(32),
                "customerName" to draft.customerName.trim().take(120),
                "customerPhone" to draft.customerPhone.trim().take(24),
                "customerEmail" to draft.customerEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                "customerCity" to draft.customerCity?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "financeType" to draft.financeType.trim().take(60),
                "vehicleSummary" to draft.vehicleSummary?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                "notes" to draft.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "status" to if (draft.status == EnquiryStatus.MANUAL_VALUATION_REQUIRED.name) {
                    EnquiryStatus.MANUAL_VALUATION_REQUIRED.name
                } else {
                    EnquiryStatus.PENDING.name
                },
                "valuationIncluded" to draft.valuationIncluded,
                "existingLoanStatus" to draft.existingLoanStatus,
                "existingLoanAmount" to draft.existingLoanAmount?.coerceIn(0.0, 500_000_000.0),
                "existingLenderName" to draft.existingLenderName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "manufacturingYear" to draft.manufacturingYear?.coerceIn(1980, 2030),
                "kilometresDriven" to draft.kilometresDriven?.coerceIn(0, 5_000_000),
                "customerCondition" to draft.customerCondition?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                "aiBrand" to draft.aiBrand?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "aiModel" to draft.aiModel?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "aiVariant" to draft.aiVariant?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "aiCondition" to draft.aiCondition?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "aiOdometerReading" to draft.aiOdometerReading?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "aiConfidence" to draft.aiConfidence?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                "aiNotes" to draft.aiNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(1200),
                "valuationDate" to draft.valuationDate.takeIf { it.isNotBlank() }?.take(40),
                "valuationStatus" to draft.valuationStatus,
                "estimatedMarketValue" to draft.estimatedMarketValue?.coerceIn(0.0, 500_000_000.0),
                "estimatedPriceMin" to draft.estimatedPriceMin?.coerceIn(0.0, 500_000_000.0),
                "estimatedPriceMax" to draft.estimatedPriceMax?.coerceIn(0.0, 500_000_000.0),
                "potentialFinanceAmount50" to draft.potentialFinanceAmount50?.coerceIn(0.0, 250_000_000.0),
                "valuationConfidence" to draft.valuationConfidence?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                "valuationDataSource" to draft.valuationDataSource?.trim()?.takeIf { it.isNotEmpty() }?.take(240),
                "photoCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            enquiryRef.set(payload).await()

            var uploadedCount = 0
            photos.take(8).forEach { localPhoto ->
                val bmp = ImageUtils.decodeFileBitmap(localPhoto.filePath, maxEdge = 480)
                val base64 = bmp?.let { ImageUtils.encodeThumbnailBase64(it) }
                if (base64 != null) {
                    val photoRef = enquiryRef.collection("photos").document()
                    val photoPayload = mapOf(
                        "ownerUserId" to uid,
                        "slot" to localPhoto.slot.name,
                        "label" to localPhoto.label.take(80),
                        "mimeType" to "image/jpeg",
                        "thumbnailBase64" to base64,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    photoRef.set(photoPayload).await()
                    uploadedCount++
                }
            }

            if (uploadedCount > 0) {
                enquiryRef.update(
                    mapOf(
                        "photoCount" to uploadedCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(referenceCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEnquiryByAdmin(
        enquiryId: String,
        newStatus: EnquiryStatus,
        valuationStatus: ValuationStatus,
        estimatedMarketValue: Double?,
        estimatedPriceMin: Double?,
        estimatedPriceMax: Double?,
        valuationConfidence: String?,
        valuationDataSource: String?,
        aiCondition: String?,
        adminRemarks: String?
    ): Result<Unit> {
        val docPath = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val reviewerEmail = auth.currentUser?.email.orEmpty().take(160)
            val safeMarketValue = estimatedMarketValue?.takeIf { it >= 0.0 }?.coerceAtMost(500_000_000.0)
            val potential50 = safeMarketValue?.let { Formatters.calculatePotentialFinance50(it) }

            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "valuationStatus" to valuationStatus.name,
                "valuationDate" to Formatters.currentValuationDate(),
                "reviewedByEmail" to reviewerEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            safeMarketValue?.let { updates["estimatedMarketValue"] = it }
            estimatedPriceMin?.takeIf { it >= 0.0 }?.let { updates["estimatedPriceMin"] = it.coerceAtMost(500_000_000.0) }
            estimatedPriceMax?.takeIf { it >= 0.0 }?.let { updates["estimatedPriceMax"] = it.coerceAtMost(500_000_000.0) }
            potential50?.let { updates["potentialFinanceAmount50"] = it.coerceAtMost(250_000_000.0) }
            valuationConfidence?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["valuationConfidence"] = it.take(40) }
            valuationDataSource?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["valuationDataSource"] = it.take(240) }
            aiCondition?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["aiCondition"] = it.take(60) }
            adminRemarks?.trim()?.take(1200)?.let { updates["adminRemarks"] = it }

            db.collection("enquiries").document(enquiryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEnquiry(enquiryId: String): Result<Unit> {
        val docPath = "enquiries/$enquiryId"
        return try {
            requireUserId()
            db.collection("enquiries").document(enquiryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
