package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CardStyleOptions
import com.example.data.FormatUtils
import com.example.data.LoyaltyCard
import com.example.data.StampIconOptions
import com.example.data.StampProgram
import com.example.ui.theme.CardThemes
import com.example.ui.theme.WhatsAppGreen
import com.example.util.CustomStickerStore
import com.example.util.QrUtils
import com.example.util.SealCodeUtils
import com.example.util.WhatsAppShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramEditorSheet(
    existingProgram: StampProgram?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        shopName: String,
        title: String,
        reward: String,
        target: Int,
        themeKey: String,
        cardStyle: String,
        iconKey: String,
        shopPhone: String,
        active: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val storageKey = existingProgram?.id ?: CustomStickerStore.DRAFT_KEY

    var shopName by remember(existingProgram) { mutableStateOf(existingProgram?.shopName ?: "") }
    var title by remember(existingProgram) { mutableStateOf(existingProgram?.programTitle ?: "") }
    var reward by remember(existingProgram) { mutableStateOf(existingProgram?.rewardText ?: "Gratis 1 Menu Pilihan") }
    var targetStamps by remember(existingProgram) { mutableIntStateOf((existingProgram?.targetStamps ?: 10L).toInt()) }
    var themeKey by remember(existingProgram) { mutableStateOf(existingProgram?.themeKey ?: "sage") }
    var cardStyle by remember(existingProgram) { mutableStateOf(existingProgram?.cardStyle?.ifBlank { "classic" } ?: "classic") }
    var iconKey by remember(existingProgram) { mutableStateOf(existingProgram?.stampIconKey ?: "coffee") }
    var shopPhone by remember(existingProgram) { mutableStateOf(existingProgram?.shopPhone?.let { FormatUtils.displayPhone(it) } ?: "") }
    var active by remember(existingProgram) { mutableStateOf(existingProgram?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var customBgVersion by remember(existingProgram) { mutableIntStateOf(0) }
    val customBgBitmap = remember(storageKey, customBgVersion) {
        CustomStickerStore.loadBitmap(context, storageKey)
    }
    var uploadError by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = CustomStickerStore.saveFromUri(context, storageKey, uri)
            if (saved != null) {
                uploadError = null
                customBgVersion++
                cardStyle = "custom"
            } else {
                uploadError = "Gagal memuat gambar. Coba pilih file JPG atau PNG lain."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingProgram == null) "Buat Program Stiker" else "Edit Program Stiker",
                    style = MaterialTheme.typography.headlineLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            // Live card preview!
            LoyaltyStampCardView(
                shopName = shopName.ifBlank { "Nama Toko Anda" },
                programTitle = title.ifBlank { "Kartu Stempel 10 Cap" },
                rewardText = reward.ifBlank { "Gratis 1 Menu Pilihan" },
                targetStamps = targetStamps,
                stampedCount = 3.coerceAtMost(targetStamps),
                themeKey = themeKey,
                cardStyle = cardStyle,
                customBackgroundBitmap = if (cardStyle == "custom") customBgBitmap else null,
                stampIconKey = iconKey,
                showFullGrid = true
            )

            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it; validationError = null },
                label = { Text("Nama Toko / Usaha") },
                placeholder = { Text("Contoh: Kopi Senja") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("program_shop_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; validationError = null },
                label = { Text("Judul Kartu Stiker") },
                placeholder = { Text("Contoh: Kopi Susu Series") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("program_title_input")
            )

            OutlinedTextField(
                value = reward,
                onValueChange = { reward = it; validationError = null },
                label = { Text("Hadiah Jika Penuh") },
                placeholder = { Text("Contoh: Gratis 1 Es Kopi Susu") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("program_reward_input")
            )

            OutlinedTextField(
                value = shopPhone,
                onValueChange = { shopPhone = it; validationError = null },
                label = { Text("No. WA Toko (Wajib untuk QR)") },
                placeholder = { Text("Contoh: 081234567890") },
                supportingText = { Text("Pembeli scan QR pakai kamera HP langsung chat ke nomor ini.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("program_phone_input")
            )

            // Target stamps stepper
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Jumlah Cap Penuh", style = MaterialTheme.typography.titleSmall)
                        Text("3 sampai 20 stempel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (targetStamps > 3) targetStamps-- },
                            modifier = Modifier.testTag("target_minus_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi jumlah cap")
                        }
                        Text(
                            text = "$targetStamps",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (targetStamps < 20) targetStamps++ },
                            modifier = Modifier.testTag("target_plus_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah jumlah cap")
                        }
                    }
                }
            }

            // Card style / template selector
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tampilan / Tema Stiker", style = MaterialTheme.typography.titleSmall)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CardStyleOptions, key = { it.key }) { styleOpt ->
                    val selected = styleOpt.key == cardStyle
                    Surface(
                        onClick = { cardStyle = styleOpt.key },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("card_style_${styleOpt.key}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = styleOpt.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = styleOpt.desc,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Custom sticker image uploader (visible when custom selected or image uploaded)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (cardStyle == "custom") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gambar Stiker Custom", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (customBgBitmap != null) {
                                    "Gambar terpasang & siap dipakai sebagai latar stiker."
                                } else {
                                    "Upload desain stiker buatan sendiri (JPG/PNG)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("upload_custom_sticker_button")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (customBgBitmap != null) "Ganti Gambar" else "Upload Gambar")
                        }
                        if (customBgBitmap != null) {
                            OutlinedButton(
                                onClick = {
                                    CustomStickerStore.deleteFor(context, storageKey)
                                    customBgVersion++
                                    if (cardStyle == "custom") cardStyle = "classic"
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("remove_custom_sticker_button")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus gambar custom", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Hapus")
                            }
                        }
                    }
                    if (uploadError != null) {
                        Text(
                            text = uploadError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Color palette selector
            Text("Warna Kartu", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CardThemes, key = { it.key }) { theme ->
                    val selected = theme.key == themeKey
                    Surface(
                        onClick = { themeKey = theme.key },
                        shape = CircleShape,
                        color = theme.start,
                        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onBackground) else null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = theme.label, tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Stamp icon selector
            Text("Bentuk Stempel", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StampIconOptions, key = { it.key }) { option ->
                    val selected = option.key == iconKey
                    Surface(
                        onClick = { iconKey = option.key },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = stampIconForKey(option.key),
                                contentDescription = option.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(option.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (existingProgram != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Terima Scan QR", style = MaterialTheme.typography.titleSmall)
                        Text("Matikan untuk menjeda sementara", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val phoneDigits = shopPhone.filter { it.isDigit() }
                    when {
                        shopName.isBlank() || title.isBlank() || reward.isBlank() ->
                            validationError = "Mohon lengkapi nama toko, judul stiker, dan hadiah."
                        phoneDigits.length < 8 ->
                            validationError = "Masukkan No. WA Toko (minimal 8 angka) agar QR langsung mengarah ke WhatsApp Anda."
                        else ->
                            onSave(shopName, title, reward, targetStamps, themeKey, cardStyle, iconKey, shopPhone, active)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_program_button")
            ) {
                Text(
                    text = if (existingProgram == null) "Simpan & Buat QR WA" else "Simpan Perubahan",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hapus Program")
                }
            }
        }
    }
}

@Composable
fun QrPosterDialog(
    program: StampProgram,
    onDismiss: () -> Unit,
    onEditPhone: () -> Unit,
    onOpenQuickStamp: () -> Unit
) {
    val context = LocalContext.current
    val hasWa = remember(program.shopPhone) { QrUtils.hasValidSellerWhatsApp(program) }
    val qrUrl = remember(program.qrCode, program.shopPhone, program.shopName, program.programTitle) {
        QrUtils.buildWhatsAppQrUrl(program)
    }
    val qrBitmap = remember(qrUrl) {
        QrUtils.generateQrBitmap(qrUrl, sizePx = 560)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("QR WhatsApp Kasir", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup QR")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = program.shopName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = program.programTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${program.targetStamps} Cap • ${program.rewardText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (hasWa) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WhatsAppGreen.copy(alpha = 0.13f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Langsung ke WA ${FormatUtils.displayPhone(program.shopPhone)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WhatsAppGreen
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Nomor WA Toko belum diisi. Isi nomor WA agar QR bisa di-scan kamera HP pembeli tanpa instal aplikasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { onDismiss(); onEditPhone() }) {
                                Text("Isi No. WA Toko Sekarang")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 4.dp
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR code WhatsApp untuk ${program.programTitle}",
                        modifier = Modifier
                            .size(230.dp)
                            .padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = program.qrCode,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Pembeli cukup scan pakai kamera HP biasa → langsung membuka chat WA Anda dengan format nama & nomor HP siap kirim!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { WhatsAppShareHelper.shareQrPoster(context, program) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("share_qr_poster_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan Poster QR Cetak")
                }
                if (hasWa) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            WhatsAppShareHelper.openWhatsAppChat(
                                context,
                                program.shopPhone,
                                QrUtils.buildWhatsAppQrMessage(program)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = WhatsAppGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tes Buka Chat WA")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenQuickStamp()
                    }
                ) {
                    Text("Catat Cap dari Pesan WA")
                }
            }
        }
    }
}

@Composable
fun ApprovedShareDialog(
    card: LoyaltyCard,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Stempel Berhasil Dicap!",
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Kartu ${card.customerName} kini ${card.stampCount}/${card.targetStamps} cap. Kirim hasilnya langsung ke WhatsApp!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                val customBg = remember(card.programId, card.cardStyle) {
                    if (card.cardStyle == "custom") CustomStickerStore.loadBitmap(context, card.programId) else null
                }
                LoyaltyStampCardView(
                    shopName = card.shopName,
                    programTitle = card.programTitle,
                    rewardText = card.rewardText,
                    targetStamps = card.targetStamps.toInt(),
                    stampedCount = card.stampCount.toInt(),
                    themeKey = card.themeKey,
                    cardStyle = card.cardStyle,
                    customBackgroundBitmap = customBg,
                    stampIconKey = card.stampIconKey,
                    customerName = card.customerName,
                    customerPhone = card.customerPhone,
                    voucherCode = card.voucherCode,
                    stampDates = card.stampDates,
                    rewardReady = card.rewardReady
                )

                Spacer(modifier = Modifier.height(12.dp))
                SealCodeBadgeCard(card = card)

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { WhatsAppShareHelper.shareLoyaltyCardToWhatsApp(context, card) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("approved_share_wa_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kirim Gambar Stiker ke WA", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        WhatsAppShareHelper.openWhatsAppChat(
                            context,
                            card.customerPhone,
                            WhatsAppShareHelper.buildCardShareMessage(card)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chat WA ${FormatUtils.displayPhone(card.customerPhone)}")
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onDismiss) {
                    Text("Selesai")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailSheet(
    card: LoyaltyCard,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddManualStamp: () -> Unit,
    onRemoveStamp: () -> Unit,
    onResetStamps: () -> Unit,
    onDeleteCard: () -> Unit,
    onRedeemReward: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val customBg = remember(card.programId, card.cardStyle) {
        if (card.cardStyle == "custom") CustomStickerStore.loadBitmap(context, card.programId) else null
    }
    var showResetDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Detail Kartu Stiker", style = MaterialTheme.typography.headlineLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            LoyaltyStampCardView(
                shopName = card.shopName,
                programTitle = card.programTitle,
                rewardText = card.rewardText,
                targetStamps = card.targetStamps.toInt(),
                stampedCount = card.stampCount.toInt(),
                themeKey = card.themeKey,
                cardStyle = card.cardStyle,
                customBackgroundBitmap = customBg,
                stampIconKey = card.stampIconKey,
                customerName = card.customerName,
                customerPhone = card.customerPhone,
                voucherCode = card.voucherCode,
                stampDates = card.stampDates,
                rewardReady = card.rewardReady
            )

            // Lifetime stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard("Total Cap", "${card.totalStampsEarned}", Modifier.weight(1f))
                StatChipCard("Ditukar", "${card.totalRedeemed}x", Modifier.weight(1f))
                StatChipCard("Sisa", "${(card.targetStamps - card.stampCount).coerceAtLeast(0L)} cap", Modifier.weight(1f))
            }

            SealCodeBadgeCard(card = card)

            Button(
                onClick = { WhatsAppShareHelper.shareLoyaltyCardToWhatsApp(context, card) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("detail_share_wa_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kirim Stiker ke WhatsApp", style = MaterialTheme.typography.titleSmall)
            }

            OutlinedButton(
                onClick = {
                    WhatsAppShareHelper.openWhatsAppChat(
                        context,
                        card.customerPhone,
                        WhatsAppShareHelper.buildCardShareMessage(card)
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Chat WhatsApp")
            }

            if (card.rewardReady) {
                Button(
                    onClick = onRedeemReward,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("redeem_reward_button")
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tukar Hadiah Gratis & Reset Kartu")
                }
            }

            // Stamp adjustment stepper (-1 / +1)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Kelola Cap Pelanggan", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRemoveStamp,
                            enabled = !isBusy && card.stampCount > 0L,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("remove_stamp_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Hapus 1 cap", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("-1 Cap")
                        }
                        OutlinedButton(
                            onClick = onAddManualStamp,
                            enabled = !isBusy && card.stampCount < card.targetStamps,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("manual_add_stamp_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah 1 cap", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+1 Cap")
                        }
                    }

                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        enabled = !isBusy && card.stampCount > 0L,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_stamps_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Semua Cap (0)")
                    }
                }
            }

            TextButton(
                onClick = { showDeleteDialog = true },
                enabled = !isBusy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("delete_customer_card_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hapus Kartu Pelanggan")
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Semua Cap?") },
            text = {
                Text("Semua ${card.stampCount} cap pada kartu ${card.customerName} akan dikembalikan ke 0. Tindakan ini tidak bisa dibatalkan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetStamps()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Reset ke 0")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Kartu Pelanggan?") },
            text = {
                Text("Kartu stiker milik ${card.customerName} (${FormatUtils.displayPhone(card.customerPhone)}) akan dihapus permanen dari daftar pelanggan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteCard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun StatChipCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SealCodeBadgeCard(
    card: LoyaltyCard,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sealCode = remember(card.id, card.voucherCode, card.stampCount, card.targetStamps, card.totalRedeemed) {
        SealCodeUtils.computeSealCode(card)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = "Segel keamanan anti-edit",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SEGEL ANTI-EDIT RESMI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = sealCode,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Otomatis berubah jika cap ditambah, dihapus, atau ditukar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(sealCode))
                    Toast.makeText(context, "Kode segel $sealCode disalin", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.testTag("copy_seal_code_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Salin kode segel",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun VerifySealDialog(
    cards: List<LoyaltyCard>,
    onDismiss: () -> Unit,
    onOpenCard: (LoyaltyCard) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var matchedCard by remember { mutableStateOf<LoyaltyCard?>(null) }

    fun runVerify(raw: String) {
        input = raw
        checked = raw.isNotBlank()
        matchedCard = if (raw.isNotBlank()) SealCodeUtils.verifySealAgainstCards(raw, cards) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cek Keaslian Segel", style = MaterialTheme.typography.headlineMedium)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                Text(
                    text = "Masukkan kode segel (contoh: SG-ABCD-1234) dari stiker WhatsApp pembeli untuk memastikan cap tidak diedit dengan AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        checked = false
                    },
                    label = { Text("Kode Segel / Pesan WA") },
                    placeholder = { Text("SG-XXXX-XXXX") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_seal_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) runVerify(clip)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("paste_seal_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tempel")
                    }
                    Button(
                        onClick = { runVerify(input) },
                        enabled = input.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("verify_seal_submit_button")
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Periksa")
                    }
                }

                if (checked) {
                    val found = matchedCard
                    if (found != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_seal_result_valid")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SEGEL ASLI & COCOK",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = "${found.customerName} (${FormatUtils.displayPhone(found.customerPhone)})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${found.programTitle} • Cap asli: ${found.stampCount}/${found.targetStamps} • Kode: ${found.voucherCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { onOpenCard(found) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Buka Kartu Pelanggan")
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_seal_result_invalid")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.GppBad,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SEGEL TIDAK COCOK!",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = "Kode \"${SealCodeUtils.extractSealCode(input)}\" tidak ditemukan pada kartu aktif. Gambar kemungkinan sudah lama (sudah berubah) atau diedit. Cek langsung nomor WA pembeli di tab Pelanggan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
