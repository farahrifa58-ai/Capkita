package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RequestStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String): RequestStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class StampProgram(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val shopName: String = "",
    val programTitle: String = "",
    val rewardText: String = "",
    val targetStamps: Long = 10L,
    val themeKey: String = "terracotta",
    val cardStyle: String = "classic",
    val stampIconKey: String = "coffee",
    val qrCode: String = "",
    val shopPhone: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StampRequest(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val requesterUid: String = "",
    val programId: String = "",
    val programTitle: String = "",
    val shopName: String = "",
    val targetStamps: Long = 10L,
    val rewardText: String = "",
    val themeKey: String = "terracotta",
    val cardStyle: String = "classic",
    val stampIconKey: String = "coffee",
    val customerName: String = "",
    val customerPhone: String = "",
    val note: String = "",
    val status: String = RequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RequestStatus get() = RequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LoyaltyCard(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val customerUid: String = "",
    val programId: String = "",
    val shopName: String = "",
    val programTitle: String = "",
    val rewardText: String = "",
    val targetStamps: Long = 10L,
    val themeKey: String = "terracotta",
    val cardStyle: String = "classic",
    val stampIconKey: String = "coffee",
    val customerName: String = "",
    val customerPhone: String = "",
    val stampCount: Long = 0L,
    val totalStampsEarned: Long = 0L,
    val totalRedeemed: Long = 0L,
    val voucherCode: String = "",
    val stampDates: List<String> = emptyList(),
    val rewardReady: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Redemption(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val customerUid: String = "",
    val cardId: String = "",
    val programId: String = "",
    val shopName: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val rewardText: String = "",
    val voucherCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class StampIconOption(val key: String, val label: String)

val StampIconOptions = listOf(
    StampIconOption("coffee", "Kopi"),
    StampIconOption("star", "Bintang"),
    StampIconOption("bakery", "Roti/Kue"),
    StampIconOption("heart", "Favorit"),
    StampIconOption("sparkle", "Spesial")
)

data class CardStyleOption(val key: String, val label: String, val desc: String)

val CardStyleOptions = listOf(
    CardStyleOption("classic", "Tiket Klasik", "Header gradien & sobekan"),
    CardStyleOption("minimal", "Minimalis", "Bersih & modern"),
    CardStyleOption("vintage", "Kraft Vintage", "Kertas retro berbingkai"),
    CardStyleOption("custom", "Gambar Custom", "Upload desain sendiri")
)

object FormatUtils {
    private val random = SecureRandom()
    private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val localeId = Locale("in", "ID")

    fun normalizeIndonesianPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62${digits.drop(1)}"
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun displayPhone(normalized: String): String {
        val digits = normalized.filter { it.isDigit() }
        return if (digits.startsWith("62") && digits.length >= 10) {
            "0${digits.drop(2)}"
        } else {
            digits
        }
    }

    fun buildProgramCode(shopName: String): String {
        val prefix = shopName.uppercase(Locale.US)
            .filter { it.isLetterOrDigit() }
            .take(5)
            .ifEmpty { "CAP" }
        val suffix = buildString {
            repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        return "$prefix$suffix"
    }

    fun buildVoucherCode(): String {
        val suffix = buildString {
            repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        return "CK-$suffix"
    }

    fun buildCardDocumentId(programId: String, normalizedPhone: String): String {
        val safeProg = programId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40)
        val safePhone = normalizedPhone.filter { it.isDigit() }.take(20)
        return "card_${safeProg}_${safePhone}"
    }

    fun shortStampDate(date: Date = Date()): String =
        SimpleDateFormat("d MMM", localeId).format(date)

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = (timestamp ?: Timestamp.now()).toDate()
        return SimpleDateFormat("d MMM yyyy, HH:mm", localeId).format(date)
    }

    fun formatRelativeTime(timestamp: Timestamp?): String {
        val ts = timestamp ?: return "Baru saja"
        val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Baru saja"
            minutes < 60L -> "$minutes mnt lalu"
            hours < 24L -> "$hours jam lalu"
            days < 7L -> "$days hari lalu"
            else -> SimpleDateFormat("d MMM", localeId).format(ts.toDate())
        }
    }

    fun isSameLocalDay(timestamp: Timestamp?): Boolean {
        val date = timestamp?.toDate() ?: return false
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        return fmt.format(date) == fmt.format(Date())
    }
}
