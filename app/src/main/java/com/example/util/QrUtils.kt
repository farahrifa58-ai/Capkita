package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.data.FormatUtils
import com.example.data.StampProgram
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale

data class ParsedWaStampMessage(
    val programCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val note: String = ""
)

object QrUtils {

    /**
     * Generates a universal https://wa.me/... QR URL so ANY phone camera
     * (without installing CapKita) opens WhatsApp directly to the seller
     * with a pre-filled stamp request template.
     */
    fun buildWhatsAppQrMessage(program: StampProgram): String {
        return "Halo ${program.shopName}!\n" +
            "Saya mau minta +1 Cap Stempel (${program.programTitle}).\n" +
            "Kode: ${program.qrCode}\n" +
            "Nama: \n" +
            "No WA: "
    }

    fun buildWhatsAppQrUrl(program: StampProgram): String {
        val phone = FormatUtils.normalizeIndonesianPhone(program.shopPhone)
        return if (phone.length >= 8) {
            val encoded = Uri.encode(buildWhatsAppQrMessage(program))
            "https://wa.me/$phone?text=$encoded"
        } else {
            // Fallback until seller adds their WhatsApp number
            "capkita://stamp?code=${program.qrCode.uppercase(Locale.US)}"
        }
    }

    fun hasValidSellerWhatsApp(program: StampProgram): Boolean =
        FormatUtils.normalizeIndonesianPhone(program.shopPhone).length >= 8

    fun parseIncomingWhatsAppMessage(raw: String): ParsedWaStampMessage {
        val text = raw.trim()
        var code = ""
        var name = ""
        var phone = ""
        var note = ""

        text.lines().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("Kode:", ignoreCase = true) ->
                    code = parseQrCode(trimmed.substringAfter(":"))
                trimmed.startsWith("Nama:", ignoreCase = true) ->
                    name = trimmed.substringAfter(":").trim().take(60)
                trimmed.startsWith("No WA:", ignoreCase = true) ||
                    trimmed.startsWith("No. WA:", ignoreCase = true) ||
                    trimmed.startsWith("WA:", ignoreCase = true) ||
                    trimmed.startsWith("HP:", ignoreCase = true) ||
                    trimmed.startsWith("No HP:", ignoreCase = true) ||
                    trimmed.startsWith("No. HP:", ignoreCase = true) ->
                    phone = trimmed.substringAfter(":").filter { it.isDigit() || it == '+' }.take(20)
                trimmed.startsWith("Catatan:", ignoreCase = true) ->
                    note = trimmed.substringAfter(":").trim().take(120)
            }
        }

        // Fallback regex if phone appears anywhere in pasted text
        if (phone.isBlank()) {
            val phoneMatch = Regex("""(?:\+62|62|08)[0-9\-\s]{7,16}""").find(text)
            if (phoneMatch != null) {
                phone = phoneMatch.value.filter { it.isDigit() || it == '+' }.take(20)
            }
        }

        return ParsedWaStampMessage(
            programCode = code,
            customerName = name,
            customerPhone = phone,
            note = note
        )
    }

    fun parseQrCode(raw: String): String {
        val trimmed = raw.trim()
        val decoded = try {
            Uri.decode(trimmed)
        } catch (_: Exception) {
            trimmed
        }
        val extracted = when {
            decoded.contains("Kode:", ignoreCase = true) ->
                decoded.substringAfter("Kode:").substringBefore("\n")
            decoded.contains("code=", ignoreCase = true) ->
                decoded.substringAfter("code=").substringBefore("&")
            decoded.contains("/") ->
                decoded.substringAfterLast("/")
            else -> decoded
        }
        return extracted.uppercase(Locale.US)
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .take(40)
    }

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.parseColor("#1F1612"),
        backgroundColor: Int = Color.WHITE
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
            }
            reader.decode(binaryBitmap).text
        } catch (_: Exception) {
            null
        }
    }
}

class QrCodeImageAnalyzer(
    private val onQrDetected: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    @Volatile
    private var lastScanMs: Long = 0L

    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastScanMs < 450L) {
            imageProxy.close()
            return
        }
        try {
            val yPlane = imageProxy.planes.firstOrNull() ?: return
            val buffer = yPlane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            val width = imageProxy.width
            val height = imageProxy.height
            val source = PlanarYUVLuminanceSource(
                data,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(binaryBitmap)
            if (!result.text.isNullOrBlank()) {
                lastScanMs = now
                onQrDetected(result.text)
            }
        } catch (_: Exception) {
            // No QR code in frame — expected on most frames
        } finally {
            reader.reset()
            imageProxy.close()
        }
    }
}
