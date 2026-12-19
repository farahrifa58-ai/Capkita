package com.example.util

import com.example.data.LoyaltyCard
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Generates deterministic tamper-evident seal codes (SG-XXXX-XXXX) tied to a card's exact
 * ownerUid, card ID, voucherCode, stampCount, targetStamps, and totalRedeemed count.
 *
 * Whenever a stamp is added, removed, reset, or redeemed, the seal code immediately changes.
 * If a customer uses AI/image editors to alter the sticker image sent via WhatsApp, the printed
 * seal code will NOT match the seller's live CapKita database.
 */
object SealCodeUtils {

    private const val PREFIX = "SG"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val SEAL_REGEX = Regex("""SG-[A-Z0-9]{4}-[A-Z0-9]{4}""", RegexOption.IGNORE_CASE)

    fun computeSealCode(card: LoyaltyCard): String {
        val secretKey = deriveOwnerKey(card.ownerUid)
        val payload = listOf(
            card.id.ifBlank { "${card.programId}_${card.customerPhone}" },
            card.programId,
            card.customerPhone,
            card.voucherCode.uppercase(),
            card.stampCount.toString(),
            card.targetStamps.toString(),
            card.totalRedeemed.toString()
        ).joinToString("|")

        val macBytes = hmacSha256(secretKey, payload)
        val part1 = bytesToCode(macBytes, offset = 0, length = 4)
        val part2 = bytesToCode(macBytes, offset = 4, length = 4)
        return "$PREFIX-$part1-$part2"
    }

    fun buildSealQrPayload(card: LoyaltyCard): String =
        "CAPKITA-SEAL:${computeSealCode(card)}|${card.voucherCode}|${card.stampCount}/${card.targetStamps}"

    /**
     * Normalizes user input or extracts a seal code from pasted WhatsApp text.
     */
    fun extractSealCode(raw: String): String {
        val cleaned = raw.trim().uppercase()
        val match = SEAL_REGEX.find(cleaned)
        if (match != null) return match.value.uppercase()
        // Allow typing 8 raw alphanumeric characters without dashes
        val compact = cleaned.removePrefix("CAPKITA-SEAL:").substringBefore("|")
            .removePrefix("SG")
            .filter { it.isLetterOrDigit() }
        return if (compact.length == 8) {
            "SG-${compact.substring(0, 4)}-${compact.substring(4, 8)}"
        } else {
            cleaned
        }
    }

    fun verifySealAgainstCards(
        rawInput: String,
        cards: List<LoyaltyCard>
    ): LoyaltyCard? {
        val normalized = extractSealCode(rawInput)
        if (normalized.isBlank()) return null
        return cards.firstOrNull { card ->
            computeSealCode(card).equals(normalized, ignoreCase = true)
        }
    }

    private fun deriveOwnerKey(ownerUid: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest("CapKitaSealV1:$ownerUid".toByteArray(Charsets.UTF_8))
    }

    private fun hmacSha256(keyBytes: ByteArray, message: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8))
    }

    private fun bytesToCode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            val unsigned = bytes[(offset + i) % bytes.size].toInt() and 0xFF
            sb.append(ALPHABET[unsigned % ALPHABET.length])
        }
        return sb.toString()
    }
}
