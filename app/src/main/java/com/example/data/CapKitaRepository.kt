package com.example.data

import android.content.Context
import com.example.R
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
import java.util.Locale

class CapKitaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operation, path)
        }
        throw error
    }

    // --- Real-time Streams (aligned strictly with firestore.rules `allow list`) ---

    fun observePrograms(ownerUid: String): Flow<List<StampProgram>> = flow {
        val path = "programs"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StampProgram::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(ownerUid, OperationType.LIST, path)
        )
    }

    fun observeIncomingRequests(ownerUid: String): Flow<List<StampRequest>> = flow {
        val path = "stampRequests"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StampRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(ownerUid, OperationType.LIST, path)
        )
    }

    fun observeMySentRequests(requesterUid: String): Flow<List<StampRequest>> = flow {
        val path = "stampRequests"
        emitAll(
            db.collection(path)
                .whereEqualTo("requesterUid", requesterUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StampRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(requesterUid, OperationType.LIST, path)
        )
    }

    fun observeSellerCards(ownerUid: String): Flow<List<LoyaltyCard>> = flow {
        val path = "loyaltyCards"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LoyaltyCard::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(ownerUid, OperationType.LIST, path)
        )
    }

    fun observeRedemptions(ownerUid: String): Flow<List<Redemption>> = flow {
        val path = "redemptions"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Redemption::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(ownerUid, OperationType.LIST, path)
        )
    }

    // --- QR Lookup ---

    suspend fun lookupProgramByCode(rawCode: String): Result<StampProgram?> {
        val cleanCode = rawCode.trim()
            .substringAfter("code=", rawCode.trim())
            .substringBefore("&")
            .uppercase(Locale.US)
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .take(40)
        if (cleanCode.length < 4) {
            return Result.failure(IllegalArgumentException("Kode QR tidak valid."))
        }
        val path = "programs/$cleanCode"
        return try {
            requireUserId()
            val snap = db.collection("programs").document(cleanCode).get().await()
            val program = snap.toObject(
                StampProgram::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(program)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- Program CRUD ---

    suspend fun saveProgram(
        existingId: String?,
        shopName: String,
        programTitle: String,
        rewardText: String,
        targetStamps: Int,
        themeKey: String,
        cardStyle: String = "classic",
        stampIconKey: String,
        shopPhone: String,
        active: Boolean = true
    ): Result<String> {
        val cleanShop = shopName.trim().take(60)
        val cleanTitle = programTitle.trim().take(80)
        val cleanReward = rewardText.trim().take(100)
        val cleanTarget = targetStamps.coerceIn(3, 20)
        val cleanPhone = FormatUtils.normalizeIndonesianPhone(shopPhone).take(20)
        val cleanStyle = cardStyle.takeIf { it in listOf("classic", "minimal", "vintage", "custom") } ?: "classic"

        if (cleanShop.isEmpty() || cleanTitle.isEmpty() || cleanReward.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama toko, judul stiker, dan hadiah wajib diisi."))
        }

        return if (existingId.isNullOrBlank()) {
            val code = FormatUtils.buildProgramCode(cleanShop)
            val path = "programs/$code"
            try {
                val uid = requireUserId()
                val payload = buildMap<String, Any> {
                    put("ownerUid", uid)
                    put("shopName", cleanShop)
                    put("programTitle", cleanTitle)
                    put("rewardText", cleanReward)
                    put("targetStamps", cleanTarget.toLong())
                    put("themeKey", themeKey)
                    put("cardStyle", cleanStyle)
                    put("stampIconKey", stampIconKey)
                    put("qrCode", code)
                    if (cleanPhone.isNotBlank()) put("shopPhone", cleanPhone)
                    put("active", active)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                db.collection("programs").document(code).set(payload).await()
                Result.success(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
                Result.failure(e)
            }
        } else {
            val path = "programs/$existingId"
            try {
                requireUserId()
                val updates = buildMap<String, Any> {
                    put("shopName", cleanShop)
                    put("programTitle", cleanTitle)
                    put("rewardText", cleanReward)
                    put("targetStamps", cleanTarget.toLong())
                    put("themeKey", themeKey)
                    put("cardStyle", cleanStyle)
                    put("stampIconKey", stampIconKey)
                    if (cleanPhone.isNotBlank()) put("shopPhone", cleanPhone)
                    put("active", active)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                db.collection("programs").document(existingId).update(updates).await()
                Result.success(existingId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, path)
                Result.failure(e)
            }
        }
    }

    suspend fun toggleProgramActive(programId: String, active: Boolean): Result<Unit> {
        val path = "programs/$programId"
        return try {
            requireUserId()
            db.collection("programs").document(programId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProgram(programId: String): Result<Unit> {
        val path = "programs/$programId"
        return try {
            requireUserId()
            db.collection("programs").document(programId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Buyer Stamp Request ---

    suspend fun submitStampRequest(
        program: StampProgram,
        customerName: String,
        rawPhone: String,
        note: String
    ): Result<String> {
        val cleanName = customerName.trim().take(60)
        val normalizedPhone = FormatUtils.normalizeIndonesianPhone(rawPhone)
        val cleanNote = note.trim().take(120)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama pembeli wajib diisi."))
        }
        if (normalizedPhone.length < 8 || normalizedPhone.length > 20) {
            return Result.failure(IllegalArgumentException("Nomor HP / WhatsApp tidak valid."))
        }
        if (!program.active) {
            return Result.failure(IllegalStateException("Program stiker sedang tidak aktif."))
        }

        val docRef = db.collection("stampRequests").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val payload = buildMap<String, Any> {
                put("ownerUid", program.ownerUid)
                put("requesterUid", uid)
                put("programId", program.id)
                put("programTitle", program.programTitle.take(80))
                put("shopName", program.shopName.take(60))
                put("targetStamps", program.targetStamps.coerceIn(3L, 20L))
                put("rewardText", program.rewardText.take(100))
                put("themeKey", program.themeKey)
                put("cardStyle", program.cardStyle.ifBlank { "classic" })
                put("stampIconKey", program.stampIconKey)
                put("customerName", cleanName)
                put("customerPhone", normalizedPhone)
                if (cleanNote.isNotBlank()) put("note", cleanNote)
                put("status", RequestStatus.PENDING.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Seller Approval (atomic transaction prevents double stamping) ---

    suspend fun approveStampRequest(request: StampRequest): Result<LoyaltyCard> {
        val cardId = FormatUtils.buildCardDocumentId(request.programId, request.customerPhone)
        val reqRef = db.collection("stampRequests").document(request.id)
        val cardRef = db.collection("loyaltyCards").document(cardId)
        val todayLabel = FormatUtils.shortStampDate()

        return try {
            val uid = requireUserId()
            check(uid == request.ownerUid) { "Hanya penjual pemilik QR yang dapat menyetujui stempel." }

            val existingCardSnap = db.collection("loyaltyCards")
                .whereEqualTo("ownerUid", uid)
                .whereEqualTo("programId", request.programId)
                .whereEqualTo("customerPhone", request.customerPhone)
                .limit(1)
                .get()
                .await()
            val existingCardRef = existingCardSnap.documents.firstOrNull()?.reference

            val updatedCard = db.runTransaction { tx ->
                // Read existing docs BEFORE any writes
                val reqSnap = tx.get(reqRef)
                val currentStatus = reqSnap.getString("status") ?: ""
                check(currentStatus == RequestStatus.PENDING.name) {
                    "Permintaan ini sudah diproses sebelumnya."
                }
                val cardSnap = if (existingCardRef != null) tx.get(existingCardRef) else null
                val target = request.targetStamps.coerceIn(3L, 20L)

                if (existingCardRef != null && cardSnap != null && cardSnap.exists()) {
                    val prevCount = (cardSnap.getLong("stampCount") ?: 0L).coerceIn(0L, 20L)
                    val prevTotal = cardSnap.getLong("totalStampsEarned") ?: prevCount
                    val prevRedeemed = cardSnap.getLong("totalRedeemed") ?: 0L
                    val prevDates = (cardSnap.get("stampDates") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    val newCount = (prevCount + 1L).coerceAtMost(target)
                    val newDates = if (prevDates.size < target.toInt()) {
                        (prevDates + todayLabel).take(20)
                    } else {
                        prevDates.take(20)
                    }
                    val rewardReady = newCount >= target
                    val voucher = cardSnap.getString("voucherCode").orEmpty()
                        .ifBlank { FormatUtils.buildVoucherCode() }
                    val customerUid = cardSnap.getString("customerUid") ?: request.requesterUid

                    tx.update(
                        existingCardRef,
                        mapOf(
                            "customerName" to request.customerName.take(60),
                            "customerPhone" to request.customerPhone,
                            "stampCount" to newCount,
                            "totalStampsEarned" to (prevTotal + 1L),
                            "totalRedeemed" to prevRedeemed,
                            "voucherCode" to voucher,
                            "stampDates" to newDates,
                            "rewardReady" to rewardReady,
                            "programTitle" to request.programTitle.take(80),
                            "shopName" to request.shopName.take(60),
                            "rewardText" to request.rewardText.take(100),
                            "targetStamps" to target,
                            "themeKey" to request.themeKey,
                            "cardStyle" to request.cardStyle.ifBlank { "classic" },
                            "stampIconKey" to request.stampIconKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        reqRef,
                        mapOf(
                            "status" to RequestStatus.APPROVED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    LoyaltyCard(
                        id = existingCardRef.id,
                        ownerUid = uid,
                        customerUid = customerUid,
                        programId = request.programId,
                        shopName = request.shopName,
                        programTitle = request.programTitle,
                        rewardText = request.rewardText,
                        targetStamps = target,
                        themeKey = request.themeKey,
                        cardStyle = request.cardStyle.ifBlank { "classic" },
                        stampIconKey = request.stampIconKey,
                        customerName = request.customerName,
                        customerPhone = request.customerPhone,
                        stampCount = newCount,
                        totalStampsEarned = prevTotal + 1L,
                        totalRedeemed = prevRedeemed,
                        voucherCode = voucher,
                        stampDates = newDates,
                        rewardReady = rewardReady
                    )
                } else {
                    val voucher = FormatUtils.buildVoucherCode()
                    val newDates = listOf(todayLabel)
                    val rewardReady = 1L >= target
                    val createPayload = mapOf(
                        "ownerUid" to uid,
                        "customerUid" to request.requesterUid,
                        "programId" to request.programId,
                        "shopName" to request.shopName.take(60),
                        "programTitle" to request.programTitle.take(80),
                        "rewardText" to request.rewardText.take(100),
                        "targetStamps" to target,
                        "themeKey" to request.themeKey,
                        "cardStyle" to request.cardStyle.ifBlank { "classic" },
                        "stampIconKey" to request.stampIconKey,
                        "customerName" to request.customerName.take(60),
                        "customerPhone" to request.customerPhone,
                        "stampCount" to 1L,
                        "totalStampsEarned" to 1L,
                        "totalRedeemed" to 0L,
                        "voucherCode" to voucher,
                        "stampDates" to newDates,
                        "rewardReady" to rewardReady,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(cardRef, createPayload)
                    tx.update(
                        reqRef,
                        mapOf(
                            "status" to RequestStatus.APPROVED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    LoyaltyCard(
                        id = cardId,
                        ownerUid = uid,
                        customerUid = request.requesterUid,
                        programId = request.programId,
                        shopName = request.shopName,
                        programTitle = request.programTitle,
                        rewardText = request.rewardText,
                        targetStamps = target,
                        themeKey = request.themeKey,
                        cardStyle = request.cardStyle.ifBlank { "classic" },
                        stampIconKey = request.stampIconKey,
                        customerName = request.customerName,
                        customerPhone = request.customerPhone,
                        stampCount = 1L,
                        totalStampsEarned = 1L,
                        totalRedeemed = 0L,
                        voucherCode = voucher,
                        stampDates = newDates,
                        rewardReady = rewardReady
                    )
                }
            }.await()

            Result.success(updatedCard)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "stampRequests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun rejectStampRequest(request: StampRequest): Result<Unit> {
        val path = "stampRequests/${request.id}"
        return try {
            requireUserId()
            db.collection("stampRequests").document(request.id).update(
                mapOf(
                    "status" to RequestStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun issueStampDirectly(
        program: StampProgram,
        customerName: String,
        rawPhone: String
    ): Result<LoyaltyCard> {
        val cleanName = customerName.trim().take(60)
        val normalizedPhone = FormatUtils.normalizeIndonesianPhone(rawPhone)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama pembeli wajib diisi."))
        }
        if (normalizedPhone.length < 8 || normalizedPhone.length > 20) {
            return Result.failure(IllegalArgumentException("Nomor HP / WhatsApp tidak valid."))
        }
        val cardId = FormatUtils.buildCardDocumentId(program.id, normalizedPhone)
        val cardRef = db.collection("loyaltyCards").document(cardId)
        val todayLabel = FormatUtils.shortStampDate()

        return try {
            val uid = requireUserId()
            check(uid == program.ownerUid) { "Hanya penjual pemilik program yang dapat memberi stempel." }

            val existingCardSnap = db.collection("loyaltyCards")
                .whereEqualTo("ownerUid", uid)
                .whereEqualTo("programId", program.id)
                .whereEqualTo("customerPhone", normalizedPhone)
                .limit(1)
                .get()
                .await()
            val existingCardRef = existingCardSnap.documents.firstOrNull()?.reference
            val target = program.targetStamps.coerceIn(3L, 20L)

            val updatedCard = if (existingCardRef != null) {
                db.runTransaction { tx ->
                    val cardSnap = tx.get(existingCardRef)
                    val prevCount = (cardSnap.getLong("stampCount") ?: 0L).coerceIn(0L, 20L)
                    check(prevCount < target) {
                        "Kartu $cleanName sudah penuh ($prevCount/$target)! Tukar hadiah gratis dulu di menu Pelanggan."
                    }
                    val prevTotal = cardSnap.getLong("totalStampsEarned") ?: prevCount
                    val prevRedeemed = cardSnap.getLong("totalRedeemed") ?: 0L
                    val prevDates = (cardSnap.get("stampDates") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    val newCount = (prevCount + 1L).coerceAtMost(target)
                    val newDates = (prevDates + todayLabel).take(20)
                    val rewardReady = newCount >= target
                    val voucher = cardSnap.getString("voucherCode").orEmpty()
                        .ifBlank { FormatUtils.buildVoucherCode() }
                    val customerUid = cardSnap.getString("customerUid") ?: uid

                    tx.update(
                        existingCardRef,
                        mapOf(
                            "customerName" to cleanName,
                            "customerPhone" to normalizedPhone,
                            "stampCount" to newCount,
                            "totalStampsEarned" to (prevTotal + 1L),
                            "totalRedeemed" to prevRedeemed,
                            "voucherCode" to voucher,
                            "stampDates" to newDates,
                            "rewardReady" to rewardReady,
                            "programTitle" to program.programTitle.take(80),
                            "shopName" to program.shopName.take(60),
                            "rewardText" to program.rewardText.take(100),
                            "targetStamps" to target,
                            "themeKey" to program.themeKey,
                            "cardStyle" to program.cardStyle.ifBlank { "classic" },
                            "stampIconKey" to program.stampIconKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    LoyaltyCard(
                        id = existingCardRef.id,
                        ownerUid = uid,
                        customerUid = customerUid,
                        programId = program.id,
                        shopName = program.shopName,
                        programTitle = program.programTitle,
                        rewardText = program.rewardText,
                        targetStamps = target,
                        themeKey = program.themeKey,
                        cardStyle = program.cardStyle.ifBlank { "classic" },
                        stampIconKey = program.stampIconKey,
                        customerName = cleanName,
                        customerPhone = normalizedPhone,
                        stampCount = newCount,
                        totalStampsEarned = prevTotal + 1L,
                        totalRedeemed = prevRedeemed,
                        voucherCode = voucher,
                        stampDates = newDates,
                        rewardReady = rewardReady
                    )
                }.await()
            } else {
                val voucher = FormatUtils.buildVoucherCode()
                val newDates = listOf(todayLabel)
                val rewardReady = 1L >= target

                cardRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "customerUid" to uid,
                        "programId" to program.id,
                        "shopName" to program.shopName.take(60),
                        "programTitle" to program.programTitle.take(80),
                        "rewardText" to program.rewardText.take(100),
                        "targetStamps" to target,
                        "themeKey" to program.themeKey,
                        "cardStyle" to program.cardStyle.ifBlank { "classic" },
                        "stampIconKey" to program.stampIconKey,
                        "customerName" to cleanName,
                        "customerPhone" to normalizedPhone,
                        "stampCount" to 1L,
                        "totalStampsEarned" to 1L,
                        "totalRedeemed" to 0L,
                        "voucherCode" to voucher,
                        "stampDates" to newDates,
                        "rewardReady" to rewardReady,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                LoyaltyCard(
                    id = cardId,
                    ownerUid = uid,
                    customerUid = uid,
                    programId = program.id,
                    shopName = program.shopName,
                    programTitle = program.programTitle,
                    rewardText = program.rewardText,
                    targetStamps = target,
                    themeKey = program.themeKey,
                    cardStyle = program.cardStyle.ifBlank { "classic" },
                    stampIconKey = program.stampIconKey,
                    customerName = cleanName,
                    customerPhone = normalizedPhone,
                    stampCount = 1L,
                    totalStampsEarned = 1L,
                    totalRedeemed = 0L,
                    voucherCode = voucher,
                    stampDates = newDates,
                    rewardReady = rewardReady
                )
            }

            Result.success(updatedCard)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "loyaltyCards/$cardId")
            Result.failure(e)
        }
    }

    suspend fun addManualStamp(card: LoyaltyCard): Result<LoyaltyCard> {
        val path = "loyaltyCards/${card.id}"
        val todayLabel = FormatUtils.shortStampDate()
        return try {
            val uid = requireUserId()
            check(uid == card.ownerUid) { "Akses ditolak." }
            val target = card.targetStamps.coerceIn(3L, 20L)
            if (card.stampCount >= target) {
                return Result.failure(IllegalStateException("Kartu sudah penuh! Tukar hadiah gratis terlebih dahulu."))
            }
            val newCount = (card.stampCount + 1L).coerceAtMost(target)
            val newDates = (card.stampDates + todayLabel).take(20)
            val rewardReady = newCount >= target

            db.collection("loyaltyCards").document(card.id).update(
                mapOf(
                    "stampCount" to newCount,
                    "totalStampsEarned" to (card.totalStampsEarned + 1L),
                    "stampDates" to newDates,
                    "rewardReady" to rewardReady,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                card.copy(
                    stampCount = newCount,
                    totalStampsEarned = card.totalStampsEarned + 1L,
                    stampDates = newDates,
                    rewardReady = rewardReady
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeStamp(card: LoyaltyCard): Result<LoyaltyCard> {
        val path = "loyaltyCards/${card.id}"
        return try {
            val uid = requireUserId()
            check(uid == card.ownerUid) { "Akses ditolak." }
            if (card.stampCount <= 0L) {
                return Result.failure(IllegalStateException("Jumlah cap sudah 0."))
            }
            val newCount = (card.stampCount - 1L).coerceAtLeast(0L)
            val newDates = if (card.stampDates.isNotEmpty()) card.stampDates.dropLast(1) else emptyList()
            val newTotal = (card.totalStampsEarned - 1L).coerceAtLeast(0L)
            val rewardReady = newCount >= card.targetStamps

            db.collection("loyaltyCards").document(card.id).update(
                mapOf(
                    "stampCount" to newCount,
                    "totalStampsEarned" to newTotal,
                    "stampDates" to newDates,
                    "rewardReady" to rewardReady,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                card.copy(
                    stampCount = newCount,
                    totalStampsEarned = newTotal,
                    stampDates = newDates,
                    rewardReady = rewardReady
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetCardStamps(card: LoyaltyCard): Result<LoyaltyCard> {
        val path = "loyaltyCards/${card.id}"
        return try {
            val uid = requireUserId()
            check(uid == card.ownerUid) { "Akses ditolak." }
            db.collection("loyaltyCards").document(card.id).update(
                mapOf(
                    "stampCount" to 0L,
                    "stampDates" to emptyList<String>(),
                    "rewardReady" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                card.copy(
                    stampCount = 0L,
                    stampDates = emptyList(),
                    rewardReady = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomerCard(card: LoyaltyCard): Result<Unit> {
        val path = "loyaltyCards/${card.id}"
        return try {
            val uid = requireUserId()
            check(uid == card.ownerUid) { "Akses ditolak." }
            db.collection("loyaltyCards").document(card.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemReward(card: LoyaltyCard): Result<LoyaltyCard> {
        val cardRef = db.collection("loyaltyCards").document(card.id)
        val redemptionRef = db.collection("redemptions").document()
        return try {
            val uid = requireUserId()
            check(uid == card.ownerUid) { "Akses ditolak." }
            if (!card.rewardReady && card.stampCount < card.targetStamps) {
                return Result.failure(IllegalStateException("Jumlah stempel belum mencukupi untuk ditukar."))
            }
            val newVoucher = FormatUtils.buildVoucherCode()
            val newRedeemed = card.totalRedeemed + 1L

            db.runBatch { batch ->
                batch.set(
                    redemptionRef,
                    mapOf(
                        "ownerUid" to uid,
                        "customerUid" to card.customerUid,
                        "cardId" to card.id,
                        "programId" to card.programId,
                        "shopName" to card.shopName.take(60),
                        "customerName" to card.customerName.take(60),
                        "customerPhone" to card.customerPhone,
                        "rewardText" to card.rewardText.take(100),
                        "voucherCode" to card.voucherCode.ifBlank { newVoucher },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    cardRef,
                    mapOf(
                        "stampCount" to 0L,
                        "totalRedeemed" to newRedeemed,
                        "stampDates" to emptyList<String>(),
                        "rewardReady" to false,
                        "voucherCode" to newVoucher,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                card.copy(
                    stampCount = 0L,
                    totalRedeemed = newRedeemed,
                    stampDates = emptyList(),
                    rewardReady = false,
                    voucherCode = newVoucher
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "loyaltyCards/${card.id}")
            Result.failure(e)
        }
    }
}
