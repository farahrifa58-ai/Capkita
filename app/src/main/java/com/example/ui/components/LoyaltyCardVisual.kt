package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FormatUtils
import com.example.data.LoyaltyCard
import com.example.data.StampProgram
import com.example.ui.theme.CardThemePalette
import com.example.ui.theme.cardThemeForKey
import kotlin.math.ceil

fun stampIconForKey(key: String): ImageVector = when (key) {
    "coffee" -> Icons.Rounded.LocalCafe
    "star" -> Icons.Rounded.Star
    "bakery" -> Icons.Rounded.BakeryDining
    "heart" -> Icons.Rounded.Favorite
    else -> Icons.Rounded.AutoAwesome
}

@Composable
fun LoyaltyStampCardView(
    shopName: String,
    programTitle: String,
    rewardText: String,
    targetStamps: Int,
    stampedCount: Int,
    themeKey: String,
    stampIconKey: String,
    cardStyle: String = "classic",
    customBackgroundBitmap: Bitmap? = null,
    customerName: String? = null,
    customerPhone: String? = null,
    voucherCode: String? = null,
    stampDates: List<String> = emptyList(),
    rewardReady: Boolean = stampedCount >= targetStamps,
    modifier: Modifier = Modifier,
    showFullGrid: Boolean = true
) {
    val palette = cardThemeForKey(themeKey)
    val safeTarget = targetStamps.coerceIn(3, 20)
    val safeStamped = stampedCount.coerceIn(0, safeTarget)

    when (cardStyle) {
        "custom" -> {
            if (customBackgroundBitmap != null) {
                CustomImageStampCard(
                    bitmap = customBackgroundBitmap,
                    shopName = shopName,
                    programTitle = programTitle,
                    rewardText = rewardText,
                    targetStamps = safeTarget,
                    stampedCount = safeStamped,
                    palette = palette,
                    stampIconKey = stampIconKey,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    voucherCode = voucherCode,
                    stampDates = stampDates,
                    rewardReady = rewardReady,
                    showFullGrid = showFullGrid,
                    modifier = modifier
                )
            } else {
                ClassicTicketStampCard(
                    shopName, programTitle, rewardText, safeTarget, safeStamped,
                    palette, stampIconKey, customerName, customerPhone, voucherCode,
                    stampDates, rewardReady, showFullGrid, modifier
                )
            }
        }
        "minimal" -> MinimalModernStampCard(
            shopName, programTitle, rewardText, safeTarget, safeStamped,
            palette, stampIconKey, customerName, customerPhone, voucherCode,
            stampDates, rewardReady, showFullGrid, modifier
        )
        "vintage" -> VintageKraftStampCard(
            shopName, programTitle, rewardText, safeTarget, safeStamped,
            palette, stampIconKey, customerName, customerPhone, voucherCode,
            stampDates, rewardReady, showFullGrid, modifier
        )
        else -> ClassicTicketStampCard(
            shopName, programTitle, rewardText, safeTarget, safeStamped,
            palette, stampIconKey, customerName, customerPhone, voucherCode,
            stampDates, rewardReady, showFullGrid, modifier
        )
    }
}

@Composable
private fun ClassicTicketStampCard(
    shopName: String,
    programTitle: String,
    rewardText: String,
    safeTarget: Int,
    safeStamped: Int,
    palette: CardThemePalette,
    stampIconKey: String,
    customerName: String?,
    customerPhone: String?,
    voucherCode: String?,
    stampDates: List<String>,
    rewardReady: Boolean,
    showFullGrid: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            val headerTitleColor = if (palette.isLightHeader) Color(0xFF052E16) else Color.White
            val headerSubColor = if (palette.isLightHeader) Color(0xFF064E3B) else palette.accent
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = listOf(palette.start, palette.end)))
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                CardHeaderContent(shopName, programTitle, rewardText, safeStamped, safeTarget, headerTitleColor, headerSubColor)
            }
            val seamBg = MaterialTheme.colorScheme.background
            val dashColor = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val midY = size.height / 2f
                    drawLine(
                        color = dashColor,
                        start = Offset(24.dp.toPx(), midY),
                        end = Offset(size.width - 24.dp.toPx(), midY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                    drawCircle(color = seamBg, radius = 9.dp.toPx(), center = Offset(0f, midY))
                    drawCircle(color = seamBg, radius = 9.dp.toPx(), center = Offset(size.width, midY))
                }
            }
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                CustomerStripIfPresent(customerName, customerPhone)
                if (showFullGrid) {
                    StampGrid(safeTarget, safeStamped, stampDates, palette, stampIconKey, squareTiles = false)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                RewardFooterBar(safeTarget, safeStamped, rewardReady, voucherCode, palette)
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MinimalModernStampCard(
    shopName: String,
    programTitle: String,
    rewardText: String,
    safeTarget: Int,
    safeStamped: Int,
    palette: CardThemePalette,
    stampIconKey: String,
    customerName: String?,
    customerPhone: String?,
    voucherCode: String?,
    stampDates: List<String>,
    rewardReady: Boolean,
    showFullGrid: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            // Sleek top accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(Brush.horizontalGradient(listOf(palette.start, palette.end)))
            )
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                CardHeaderContent(
                    shopName = shopName,
                    programTitle = programTitle,
                    rewardText = rewardText,
                    stamped = safeStamped,
                    target = safeTarget,
                    titleColor = Color(0xFF1F1612),
                    rewardColor = palette.ink,
                    pillBg = palette.surface,
                    pillFg = palette.ink
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.ink.copy(alpha = 0.14f))
                )
                Spacer(modifier = Modifier.height(14.dp))
                CustomerStripIfPresent(customerName, customerPhone, darkSurface = false)
                if (showFullGrid) {
                    StampGrid(safeTarget, safeStamped, stampDates, palette, stampIconKey, squareTiles = true)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                RewardFooterBar(safeTarget, safeStamped, rewardReady, voucherCode, palette)
            }
        }
    }
}

@Composable
private fun VintageKraftStampCard(
    shopName: String,
    programTitle: String,
    rewardText: String,
    safeTarget: Int,
    safeStamped: Int,
    palette: CardThemePalette,
    stampIconKey: String,
    customerName: String?,
    customerPhone: String?,
    voucherCode: String?,
    stampDates: List<String>,
    rewardReady: Boolean,
    showFullGrid: Boolean,
    modifier: Modifier = Modifier
) {
    val kraftBg = Color(0xFFF3E7D3)
    val inkBrown = Color(0xFF3E2A1F)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = kraftBg,
        border = BorderStroke(2.dp, palette.ink.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .padding(8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(kraftBg)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRoundRect(
                    color = palette.ink.copy(alpha = 0.35f),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                )
            }
            Column(modifier = Modifier.padding(14.dp)) {
                CardHeaderContent(
                    shopName = shopName,
                    programTitle = programTitle,
                    rewardText = rewardText,
                    stamped = safeStamped,
                    target = safeTarget,
                    titleColor = inkBrown,
                    rewardColor = palette.ink,
                    pillBg = palette.ink,
                    pillFg = Color.White
                )
                Spacer(modifier = Modifier.height(14.dp))
                CustomerStripIfPresent(customerName, customerPhone, darkSurface = false)
                if (showFullGrid) {
                    StampGrid(safeTarget, safeStamped, stampDates, palette, stampIconKey, squareTiles = false)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                RewardFooterBar(safeTarget, safeStamped, rewardReady, voucherCode, palette)
            }
        }
    }
}

@Composable
private fun CustomImageStampCard(
    bitmap: Bitmap,
    shopName: String,
    programTitle: String,
    rewardText: String,
    targetStamps: Int,
    stampedCount: Int,
    palette: CardThemePalette,
    stampIconKey: String,
    customerName: String?,
    customerPhone: String?,
    voucherCode: String?,
    stampDates: List<String>,
    rewardReady: Boolean,
    showFullGrid: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Desain stiker custom $programTitle",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            // Soft dark gradient scrim so stamp slots & text stay ultra readable on ANY custom artwork
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xB818110D),
                                Color(0x9618110D),
                                Color(0xCC18110D)
                            )
                        )
                    )
            )
            Column(modifier = Modifier.padding(18.dp)) {
                CardHeaderContent(shopName, programTitle, rewardText, stampedCount, targetStamps, Color.White, palette.accent)
                Spacer(modifier = Modifier.height(14.dp))
                CustomerStripIfPresent(customerName, customerPhone, darkSurface = true)
                if (showFullGrid) {
                    StampGrid(targetStamps, stampedCount, stampDates, palette, stampIconKey, squareTiles = false, lightModeSlots = false)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                RewardFooterBar(targetStamps, stampedCount, rewardReady, voucherCode, palette)
            }
        }
    }
}

@Composable
private fun CardHeaderContent(
    shopName: String,
    programTitle: String,
    rewardText: String,
    stamped: Int,
    target: Int,
    titleColor: Color,
    rewardColor: Color,
    pillBg: Color = Color.White.copy(alpha = 0.2f),
    pillFg: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shopName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = titleColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = programTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = rewardColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = rewardText,
                    style = MaterialTheme.typography.bodySmall,
                    color = rewardColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = pillBg
        ) {
            Text(
                text = "$stamped/$target",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = pillFg,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun CustomerStripIfPresent(
    customerName: String?,
    customerPhone: String?,
    darkSurface: Boolean? = null
) {
    if (customerName.isNullOrBlank()) return
    val textMain = when (darkSurface) {
        true -> Color.White
        false -> Color(0xFF1F1612)
        null -> MaterialTheme.colorScheme.onSurface
    }
    val textSub = when (darkSurface) {
        true -> Color.White.copy(alpha = 0.78f)
        false -> Color(0xFF6B5A4F)
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("PELANGGAN", style = MaterialTheme.typography.labelSmall, color = textSub)
            Text(
                text = customerName,
                style = MaterialTheme.typography.titleMedium,
                color = textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!customerPhone.isNullOrBlank()) {
            Text(FormatUtils.displayPhone(customerPhone), style = MaterialTheme.typography.labelSmall, color = textSub)
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
}

@Composable
private fun RewardFooterBar(
    target: Int,
    stamped: Int,
    rewardReady: Boolean,
    voucherCode: String?,
    palette: CardThemePalette
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (rewardReady) MaterialTheme.colorScheme.tertiaryContainer else palette.surface,
        border = if (rewardReady) BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val remaining = (target - stamped).coerceAtLeast(0)
            Text(
                text = if (rewardReady) "HADIAH SIAP DITUKAR!"
                else "Kurang $remaining cap lagi untuk gratis",
                style = MaterialTheme.typography.labelLarge,
                color = if (rewardReady) MaterialTheme.colorScheme.onTertiaryContainer else palette.ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!voucherCode.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = voucherCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6B5A4F)
                )
            }
        }
    }
}

@Composable
private fun StampGrid(
    safeTarget: Int,
    safeStamped: Int,
    stampDates: List<String>,
    palette: CardThemePalette,
    stampIconKey: String,
    squareTiles: Boolean,
    lightModeSlots: Boolean = true
) {
    val cols = 5
    val rows = ceil(safeTarget.toFloat() / cols).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    if (idx < safeTarget) {
                        StampSlot(
                            index = idx,
                            isStamped = idx < safeStamped,
                            isNewest = idx < safeStamped && idx == safeStamped - 1,
                            isFreeSlot = idx == safeTarget - 1,
                            dateLabel = stampDates.getOrNull(idx),
                            palette = palette,
                            icon = stampIconForKey(stampIconKey),
                            squareTile = squareTiles,
                            lightMode = lightModeSlots,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StampSlot(
    index: Int,
    isStamped: Boolean,
    isNewest: Boolean,
    isFreeSlot: Boolean,
    dateLabel: String?,
    palette: CardThemePalette,
    icon: ImageVector,
    squareTile: Boolean,
    lightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "stampScale"
    )
    val tilt = if (!squareTile && isStamped) (if (index % 2 == 0) -7f else 6f) else 0f
    val dashedBorderColor = if (lightMode) MaterialTheme.colorScheme.outline else Color.White.copy(alpha = 0.55f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .scale(scale)
                .rotate(tilt),
            contentAlignment = Alignment.Center
        ) {
            if (squareTile) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isStamped) palette.ink else palette.surface,
                    border = if (isStamped) null else BorderStroke(
                        1.dp,
                        if (isFreeSlot) palette.ink else dashedBorderColor.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isStamped -> Icon(icon, "Cap ${index + 1}", tint = Color.White, modifier = Modifier.size(22.dp))
                            isFreeSlot -> Icon(Icons.Rounded.CardGiftcard, "Slot gratis", tint = palette.ink, modifier = Modifier.size(18.dp))
                            else -> Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B5A4F))
                        }
                    }
                }
            } else if (isStamped) {
                val sealColor = if (lightMode) palette.ink else palette.accent
                val fillTint = if (lightMode) palette.ink.copy(alpha = 0.16f) else palette.ink.copy(alpha = 0.65f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f - 2.dp.toPx()
                    drawCircle(color = fillTint, radius = r)
                    drawCircle(color = sealColor, radius = r, style = Stroke(width = 2.4.dp.toPx()))
                    drawCircle(color = sealColor.copy(alpha = 0.72f), radius = r - 4.5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
                }
                Icon(icon, "Cap ${index + 1}", tint = if (lightMode) palette.ink else Color.White, modifier = Modifier.size(22.dp))
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f - 2.dp.toPx()
                    drawCircle(color = if (lightMode) palette.surface else Color.White.copy(alpha = 0.22f), radius = r)
                    drawCircle(
                        color = if (isFreeSlot) palette.accent else dashedBorderColor,
                        radius = r,
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f))
                    )
                }
                if (isFreeSlot) {
                    Icon(Icons.Rounded.CardGiftcard, "Slot gratis", tint = if (lightMode) palette.ink else Color.White, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lightMode) Color(0xFF6B5A4F) else Color.White
                    )
                }
            }
        }
        if (isStamped && !dateLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (lightMode) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun ProgramPreviewBanner(
    program: StampProgram,
    onShowQr: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = cardThemeForKey(program.themeKey)
    val titleInk = if (palette.isLightHeader) Color(0xFF052E16) else Color.White
    val subInk = if (palette.isLightHeader) Color(0xFF14532D) else Color.White.copy(alpha = 0.85f)
    val badgeBg = if (palette.isLightHeader) Color(0xFF052E16).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.2f)
    val rewardInk = if (palette.isLightHeader) Color(0xFF064E3B) else palette.accent

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(colors = listOf(palette.start, palette.end)))
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (program.active) "AKTIF" else "DIJEDA",
                            style = MaterialTheme.typography.labelSmall,
                            color = titleInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = onShowQr,
                        color = Color.White,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Tampilkan QR ${program.programTitle}",
                                tint = palette.ink,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = program.shopName,
                    style = MaterialTheme.typography.labelMedium,
                    color = subInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = program.programTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = titleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${program.targetStamps} cap • ${program.rewardText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = rewardInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = program.qrCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = titleInk.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}

@Composable
fun MiniStampProgressDots(
    stamped: Int,
    target: Int,
    themeKey: String,
    dotSize: Dp = 10.dp
) {
    val palette = cardThemeForKey(themeKey)
    val maxShow = target.coerceAtMost(10)
    val filledCount = ((stamped.toFloat() / target.coerceAtLeast(1)) * maxShow).toInt().coerceIn(0, maxShow)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 0 until maxShow) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(
                        if (i < filledCount) palette.ink
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
fun LoyaltyCardRowSummary(card: LoyaltyCard): String {
    return if (card.rewardReady) "Penuh! Siap tukar hadiah"
    else "${card.stampCount} dari ${card.targetStamps} cap terkumpul"
}
