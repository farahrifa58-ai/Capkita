package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.FormatUtils
import com.example.data.LoyaltyCard
import com.example.data.StampProgram
import java.io.File
import java.io.FileOutputStream

object WhatsAppShareHelper {

    fun buildCardShareMessage(card: LoyaltyCard): String {
        val remaining = (card.targetStamps - card.stampCount).coerceAtLeast(0L)
        val seal = SealCodeUtils.computeSealCode(card)
        return if (card.rewardReady) {
            "Halo ${card.customerName}! Selamat ya, kartu stiker *${card.programTitle}* di *${card.shopName}* sudah PENUH (${card.stampCount}/${card.targetStamps} cap)! " +
                "Kamu berhak menukar hadiah: *${card.rewardText}*. Kode voucher: *${card.voucherCode}* • Segel: *$seal*. Terima kasih sudah berlangganan!"
        } else {
            "Halo ${card.customerName}! Cap stempel kamu di *${card.shopName}* (${card.programTitle}) sudah disetujui: *${card.stampCount}/${card.targetStamps} cap*. " +
                "Kurang $remaining cap lagi untuk *${card.rewardText}*! Kode kartu: *${card.voucherCode}* • Segel: *$seal*."
        }
    }

    fun shareLoyaltyCardToWhatsApp(context: Context, card: LoyaltyCard) {
        try {
            val bitmap = StickerImageRenderer.renderLoyaltyCardBitmap(context, card)
            val uri = saveBitmapToCache(context, bitmap, "stiker_${card.voucherCode}.png")
            val message = buildCardShareMessage(card)
            shareImagePreferWhatsApp(context, uri, message, "Kirim Kartu Stiker ke WhatsApp")
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membuat gambar stiker: ${e.localizedMessage}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun shareQrPoster(context: Context, program: StampProgram) {
        try {
            val bitmap = StickerImageRenderer.renderQrPosterBitmap(context, program)
            val uri = saveBitmapToCache(context, bitmap, "qr_${program.qrCode}.png")
            val caption = "Scan QR ini untuk mengumpulkan cap stempel di *${program.shopName}* (${program.programTitle}) — " +
                "${program.targetStamps} cap gratis ${program.rewardText}! Kode: *${program.qrCode}*"
            shareImagePreferWhatsApp(context, uri, caption, "Bagikan Poster QR Stempel")
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membagikan poster QR: ${e.localizedMessage}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String) {
        val phone = FormatUtils.normalizeIndonesianPhone(rawPhone)
        val encoded = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$phone?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "WhatsApp atau browser tidak ditemukan di perangkat ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val dir = File(context.cacheDir, "shared_stickers")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun shareImagePreferWhatsApp(
        context: Context,
        uri: Uri,
        caption: String,
        chooserTitle: String
    ) {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            isPackageInstalled(context, pkg)
        }

        if (waPackage != null) {
            val waIntent = Intent(baseIntent).apply { setPackage(waPackage) }
            try {
                context.startActivity(waIntent)
                return
            } catch (_: Exception) {
                // Fall back to standard chooser
            }
        }

        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
