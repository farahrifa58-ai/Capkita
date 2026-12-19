package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.graphics.toArgb
import com.example.R
import com.example.data.FormatUtils
import com.example.data.LoyaltyCard
import com.example.data.StampProgram
import com.example.ui.theme.cardThemeForKey
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

object StickerImageRenderer {

    fun renderLoyaltyCardBitmap(context: Context, card: LoyaltyCard): Bitmap {
        val width = 1080
        val target = card.targetStamps.toInt().coerceIn(3, 20)
        val cols = 5
        val rows = ceil(target.toFloat() / cols).toInt()
        val height = 910 + rows * 170

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = cardThemeForKey(card.themeKey)

        val displayTf = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF
        val bodyTf = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val monoTf = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        // Warm outer cream background
        canvas.drawColor(Color.parseColor("#FBF6F0"))

        val outerRect = RectF(44f, 44f, width - 44f, height - 44f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(30, 31, 22, 18)
        }
        canvas.drawRoundRect(RectF(52f, 58f, width - 36f, height - 30f), 54f, 54f, shadowPaint)

        val cardStyleKey = card.cardStyle.ifBlank { "classic" }
        val customBg = if (cardStyleKey == "custom") CustomStickerStore.loadBitmap(context, card.programId) else null

        // Ticket card background
        val paperBgColor = if (cardStyleKey == "vintage") Color.parseColor("#F3E7D3") else Color.WHITE
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paperBgColor }
        canvas.drawRoundRect(outerRect, 54f, 54f, paperPaint)

        val headerHeight = 310f
        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(outerRect, 54f, 54f, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        if (customBg != null) {
            // Draw center-cropped custom uploaded sticker artwork + readability scrim
            val dst = outerRect
            val srcRatio = customBg.width.toFloat() / customBg.height.toFloat()
            val dstRatio = dst.width() / dst.height()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (customBg.height * dstRatio).toInt()
                val x0 = (customBg.width - cropW) / 2
                android.graphics.Rect(x0, 0, x0 + cropW, customBg.height)
            } else {
                val cropH = (customBg.width / dstRatio).toInt()
                val y0 = (customBg.height - cropH) / 2
                android.graphics.Rect(0, y0, customBg.width, y0 + cropH)
            }
            canvas.drawBitmap(customBg, srcRect, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawRect(dst, Paint().apply {
                shader = LinearGradient(
                    0f, dst.top, 0f, dst.bottom,
                    Color.argb(185, 24, 17, 13),
                    Color.argb(205, 24, 17, 13),
                    Shader.TileMode.CLAMP
                )
            })
        } else if (cardStyleKey == "minimal") {
            canvas.drawRect(44f, 44f, width - 44f, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    44f, 0f, width - 44f, 0f,
                    palette.start.toArgb(),
                    palette.end.toArgb(),
                    Shader.TileMode.CLAMP
                )
            })
        } else if (cardStyleKey == "vintage") {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.ink.toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 6f
                alpha = 140
            }
            canvas.drawRoundRect(RectF(66f, 66f, width - 66f, height - 66f), 40f, 40f, framePaint)
        } else {
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 44f, width.toFloat(), headerHeight + 44f,
                    palette.start.toArgb(),
                    palette.end.toArgb(),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(44f, 44f, width - 44f, 44f + headerHeight, headerPaint)
            val decorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(26, 255, 255, 255)
            }
            canvas.drawCircle(width - 130f, 110f, 140f, decorPaint)
            canvas.drawCircle(width - 280f, 320f, 95f, decorPaint)
        }
        canvas.restore()

        val useLightHeaderText = ((cardStyleKey == "classic" && !palette.isLightHeader) || customBg != null)
        val useLightBodyText = (customBg != null)
        val headerMainColor = when {
            useLightHeaderText -> Color.WHITE
            cardStyleKey == "classic" && palette.isLightHeader -> Color.parseColor("#052E16")
            else -> Color.parseColor("#1F1612")
        }
        val headerSubColor = when {
            useLightHeaderText -> palette.accent.toArgb()
            cardStyleKey == "classic" && palette.isLightHeader -> Color.parseColor("#064E3B")
            else -> palette.ink.toArgb()
        }
        val bodyMainColor = if (useLightBodyText) Color.WHITE else Color.parseColor("#1F1612")
        val bodyMutedColor = if (useLightBodyText) Color.argb(210, 255, 255, 255) else Color.parseColor("#6B5A4F")

        // Header text
        val shopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightHeaderText) Color.argb(220, 255, 255, 255) else bodyMutedColor
            textSize = 32f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawText(card.shopName.uppercase(), 92f, 130f, shopPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerMainColor
            textSize = 54f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
        }
        canvas.drawText(card.programTitle.take(26), 92f, 206f, titlePaint)

        val rewardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerSubColor
            textSize = 30f
            typeface = Typeface.create(bodyTf, Typeface.NORMAL)
        }
        canvas.drawText("Hadiah: ${card.rewardText.take(36)}", 92f, 266f, rewardPaint)

        // Ticket counter pill on top right
        val pillRect = RectF(width - 290f, 92f, width - 88f, 178f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                useLightHeaderText -> Color.argb(48, 255, 255, 255)
                cardStyleKey == "classic" && palette.isLightHeader -> Color.argb(38, 5, 46, 22)
                cardStyleKey == "vintage" -> palette.ink.toArgb()
                else -> palette.surface.toArgb()
            }
        }
        canvas.drawRoundRect(pillRect, 43f, 43f, pillPaint)
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                useLightHeaderText || cardStyleKey == "vintage" -> Color.WHITE
                cardStyleKey == "classic" && palette.isLightHeader -> Color.parseColor("#052E16")
                else -> palette.ink.toArgb()
            }
            textSize = 38f
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${card.stampCount}/${card.targetStamps}", pillRect.centerX(), pillRect.centerY() + 13f, countPaint)

        // Perforated ticket notches (classic only)
        val dividerY = 44f + headerHeight
        if (cardStyleKey == "classic") {
            val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBF6F0") }
            canvas.drawCircle(44f, dividerY, 24f, notchPaint)
            canvas.drawCircle(width - 44f, dividerY, 24f, notchPaint)
        }

        // Customer info strip
        val nameLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyMutedColor
            textSize = 26f
            typeface = bodyTf
        }
        canvas.drawText("PELANGGAN", 92f, dividerY + 68f, nameLabelPaint)

        val customerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyMainColor
            textSize = 40f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
        }
        canvas.drawText(card.customerName.take(28), 92f, dividerY + 116f, customerPaint)

        val phonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyMutedColor
            textSize = 28f
            typeface = monoTf
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(FormatUtils.displayPhone(card.customerPhone), width - 92f, dividerY + 112f, phonePaint)

        // Dashed rule
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightBodyText) Color.argb(90, 255, 255, 255) else Color.parseColor("#E8DDD0")
            strokeWidth = 3f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
        }
        val gridTop = dividerY + 154f
        canvas.drawLine(88f, gridTop, width - 88f, gridTop, dashPaint)

        // Stamp slots grid
        val innerWidth = width - 176f
        val cellW = innerWidth / cols
        val cellH = 166f
        val radius = 58f

        val stampedCount = card.stampCount.toInt().coerceIn(0, target)
        val inkColor = palette.ink.toArgb()
        val sealStrokeColor = if (useLightBodyText) palette.accent.toArgb() else inkColor

        for (i in 0 until target) {
            val col = i % cols
            val row = i / cols
            val cx = 88f + col * cellW + cellW / 2f
            val cy = gridTop + 44f + row * cellH + cellH / 2f - 10f

            if (cardStyleKey == "minimal") {
                val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
                if (i < stampedCount) {
                    canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor })
                    drawStarPath(canvas, cx, cy - 4f, 22f, 10f, Color.WHITE)
                    val numText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 18f
                        typeface = Typeface.create(monoTf, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("CAP ${i + 1}", cx, cy + 34f, numText)
                } else {
                    canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface.toArgb() })
                    canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (i == target - 1) inkColor else Color.parseColor("#D7C8B5")
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    })
                    val slotText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (i == target - 1) inkColor else Color.parseColor("#9C8B7D")
                        textSize = if (i == target - 1) 21f else 28f
                        typeface = Typeface.create(bodyTf, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(if (i == target - 1) "GRATIS" else "${i + 1}", cx, cy + 9f, slotText)
                }
            } else if (i < stampedCount) {
                canvas.save()
                val tilt = if (i % 2 == 0) -7f else 6f
                canvas.rotate(tilt, cx, cy)

                val fillStamp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (useLightBodyText) {
                        Color.argb(170, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
                    } else {
                        Color.argb(30, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
                    }
                }
                canvas.drawCircle(cx, cy, radius, fillStamp)
                canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = sealStrokeColor
                    style = Paint.Style.STROKE
                    strokeWidth = 5.5f
                })
                canvas.drawCircle(cx, cy, radius - 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = sealStrokeColor
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                })

                val starColor = if (useLightBodyText) Color.WHITE else inkColor
                drawStarPath(canvas, cx, cy - 4f, 22f, 10f, starColor)
                val numText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = starColor
                    textSize = 18f
                    typeface = Typeface.create(monoTf, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("CAP ${i + 1}", cx, cy + 34f, numText)
                canvas.restore()
            } else {
                canvas.drawCircle(cx, cy, radius - 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (useLightBodyText) Color.argb(60, 255, 255, 255) else palette.surface.toArgb()
                })
                canvas.drawCircle(cx, cy, radius - 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (i == target - 1) sealStrokeColor else if (useLightBodyText) Color.argb(140, 255, 255, 255) else Color.parseColor("#D7C8B5")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
                })
                val isLast = i == target - 1
                val slotText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (useLightBodyText) Color.WHITE else if (isLast) inkColor else Color.parseColor("#9C8B7D")
                    textSize = if (isLast) 21f else 28f
                    typeface = Typeface.create(bodyTf, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(if (isLast) "GRATIS" else "${i + 1}", cx, cy + 9f, slotText)
            }

            if (i < stampedCount) {
                val dateStr = card.stampDates.getOrNull(i).orEmpty()
                if (dateStr.isNotEmpty()) {
                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = bodyMutedColor
                        textSize = 20f
                        typeface = bodyTf
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(dateStr, cx, cy + radius + 24f, datePaint)
                }
            }
        }

        // Bottom reward status banner
        val bannerTop = gridTop + 56f + rows * cellH
        val bannerRect = RectF(88f, bannerTop, width - 88f, bannerTop + 124f)
        val bannerBg = if (card.rewardReady) Color.parseColor("#FEF3C7") else palette.surface.toArgb()
        val bannerBorder = if (card.rewardReady) Color.parseColor("#D97706") else Color.parseColor("#E8DDD0")
        canvas.drawRoundRect(bannerRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bannerBg })
        canvas.drawRoundRect(
            bannerRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bannerBorder
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )

        val remaining = (target - stampedCount).coerceAtLeast(0)
        val statusHeadline = if (card.rewardReady) {
            "HADIAH SIAP DITUKAR!"
        } else {
            "Kurang $remaining cap lagi untuk ${card.rewardText.take(26)}"
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (card.rewardReady) Color.parseColor("#78350F") else Color.parseColor("#1F1612")
            textSize = if (card.rewardReady) 34f else 28f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(statusHeadline, bannerRect.centerX(), bannerRect.centerY() - 6f, statusPaint)

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B5A4F")
            textSize = 24f
            typeface = monoTf
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("KODE: ${card.voucherCode}  •  CapKita Digital", bannerRect.centerX(), bannerRect.centerY() + 34f, codePaint)

        // Subtle repeating anti-edit watermark across the ticket
        val sealCode = SealCodeUtils.computeSealCode(card)
        canvas.save()
        canvas.clipPath(clipPath)
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightBodyText) Color.argb(26, 255, 255, 255) else Color.argb(14, 31, 22, 18)
            textSize = 24f
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.rotate(-18f, width / 2f, height / 2f)
        var wy = -200f
        while (wy < height + 300f) {
            var wx = -300f
            while (wx < width + 300f) {
                canvas.drawText("$sealCode  •  CAPKITA", wx, wy, watermarkPaint)
                wx += 420f
            }
            wy += 190f
        }
        canvas.restore()

        // Tamper-evident security seal strip with mini verification QR
        val sealTop = bannerRect.bottom + 26f
        val sealRect = RectF(88f, sealTop, width - 88f, sealTop + 124f)
        val sealStripBg = if (useLightBodyText) Color.argb(170, 24, 17, 13) else Color.parseColor("#EFE5D8")
        val sealStripBorder = if (useLightBodyText) palette.accent.toArgb() else Color.parseColor("#D7C8B5")
        canvas.drawRoundRect(sealRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sealStripBg })
        canvas.drawRoundRect(
            sealRect, 24f, 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sealStripBorder
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
        )

        val miniQrSize = 92
        val qrBgRect = RectF(sealRect.left + 16f, sealRect.centerY() - 50f, sealRect.left + 116f, sealRect.centerY() + 50f)
        canvas.drawRoundRect(qrBgRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val miniQr = QrUtils.generateQrBitmap(
            content = SealCodeUtils.buildSealQrPayload(card),
            sizePx = miniQrSize,
            foregroundColor = Color.parseColor("#1F1612"),
            backgroundColor = Color.WHITE
        )
        canvas.drawBitmap(miniQr, qrBgRect.left + 4f, qrBgRect.top + 4f, null)

        val sealTextX = qrBgRect.right + 24f
        val sealLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightBodyText) palette.accent.toArgb() else palette.ink.toArgb()
            textSize = 20f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("SEGEL ANTI-EDIT RESMI", sealTextX, sealRect.top + 40f, sealLabelPaint)

        val sealValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightBodyText) Color.WHITE else Color.parseColor("#1F1612")
            textSize = 36f
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawText(sealCode, sealTextX, sealRect.top + 79f, sealValuePaint)

        val sealHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyMutedColor
            textSize = 18f
            typeface = bodyTf
        }
        canvas.drawText("Wajib cocok dengan data di aplikasi CapKita saat tukar hadiah", sealTextX, sealRect.top + 106f, sealHintPaint)

        return bitmap
    }

    fun renderQrPosterBitmap(context: Context, program: StampProgram): Bitmap {
        val width = 1080
        val height = 1420
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = cardThemeForKey(program.themeKey)

        val displayTf = ResourcesCompat.getFont(context, R.font.fraunces) ?: Typeface.SERIF
        val bodyTf = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val monoTf = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                palette.start.toArgb(),
                palette.end.toArgb(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardRect = RectF(64f, 64f, width - 64f, height - 64f)
        canvas.drawRoundRect(cardRect, 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBF6F0") })

        val shopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ink.toArgb()
            textSize = 36f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(program.shopName.uppercase(), width / 2f, 170f, shopPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F1612")
            textSize = 58f
            typeface = Typeface.create(displayTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(program.programTitle.take(24), width / 2f, 250f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B5A4F")
            textSize = 34f
            typeface = bodyTf
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Scan QR • Kumpulkan ${program.targetStamps} Cap", width / 2f, 316f, subtitlePaint)

        // Reward pill
        val pill = RectF(140f, 358f, width - 140f, 444f)
        canvas.drawRoundRect(pill, 43f, 43f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface.toArgb() })
        val rewText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ink.toArgb()
            textSize = 32f
            typeface = Typeface.create(bodyTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(program.rewardText.take(30), width / 2f, pill.centerY() + 12f, rewText)

        // QR Frame
        val qrSize = 580
        val qrFrame = RectF(
            (width - qrSize) / 2f - 32f,
            496f,
            (width + qrSize) / 2f + 32f,
            496f + qrSize + 64f
        )
        canvas.drawRoundRect(qrFrame, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val qrBmp = QrUtils.generateQrBitmap(
            content = QrUtils.buildWhatsAppQrUrl(program),
            sizePx = qrSize,
            foregroundColor = Color.parseColor("#1F1612"),
            backgroundColor = Color.WHITE
        )
        canvas.drawBitmap(qrBmp, (width - qrSize) / 2f, 528f, null)

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F1612")
            textSize = 44f
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(program.qrCode, width / 2f, 1218f, codePaint)

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B5A4F")
            textSize = 25f
            typeface = bodyTf
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("1. Scan pakai Kamera HP  2. Kirim Nama & WA  3. Terima Stiker Cap!", width / 2f, 1290f, footPaint)

        if (QrUtils.hasValidSellerWhatsApp(program)) {
            val waPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#15803D")
                textSize = 24f
                typeface = Typeface.create(bodyTf, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Tanpa instal aplikasi • Langsung ke WhatsApp ${FormatUtils.displayPhone(program.shopPhone)}", width / 2f, 1332f, waPaint)
        }

        return bitmap
    }

    private fun drawStarPath(canvas: Canvas, cx: Float, cy: Float, outerR: Float, innerR: Float, color: Int) {
        val path = Path()
        val points = 5
        for (i in 0 until points * 2) {
            val angle = Math.toRadians((i * 36.0) - 90.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        })
    }
}
