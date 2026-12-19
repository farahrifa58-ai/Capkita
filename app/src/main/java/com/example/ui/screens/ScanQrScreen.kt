package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.StampProgram
import com.example.ui.components.LoyaltyStampCardView
import com.example.ui.theme.WhatsAppGreen
import com.example.util.CustomStickerStore
import com.example.util.QrUtils

@Composable
fun ScanQrScreen(
    ownPrograms: List<StampProgram>,
    preselectedProgram: StampProgram?,
    isSubmitBusy: Boolean,
    onClearPreselected: () -> Unit,
    onCreateProgram: () -> Unit,
    onShowQr: (StampProgram) -> Unit,
    onIssueStamp: (program: StampProgram, customerName: String, customerPhone: String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val activePrograms = remember(ownPrograms) { ownPrograms.filter { it.active } }

    var selectedProgram by remember(preselectedProgram, activePrograms) {
        mutableStateOf(preselectedProgram ?: activePrograms.firstOrNull())
    }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var pasteNotice by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preselectedProgram) {
        if (preselectedProgram != null) {
            selectedProgram = preselectedProgram
            onClearPreselected()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "TERIMA DARI WHATSAPP",
                    style = MaterialTheme.typography.labelSmall,
                    color = WhatsAppGreen
                )
                Text(
                    text = "Catat +1 Cap WA",
                    style = MaterialTheme.typography.displaySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tempel pesan permintaan dari WhatsApp pembeli (atau isi manual), lalu tekan Setujui & Cap untuk langsung kirim gambar stikernya!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activePrograms.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Belum Ada Program Stiker Aktif",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Buat program stiker lengkap dengan No. WA Toko terlebih dahulu agar kode QR WhatsApp siap digunakan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onCreateProgram,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buat Program Stiker")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // One-tap Paste incoming WhatsApp message auto-parser!
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = WhatsAppGreen.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(WhatsAppGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Salin Pesan dari WhatsApp",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = pasteNotice ?: "Otomatis isi kode kartu, nama & no. WA",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pasteNotice != null) WhatsAppGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val clip = clipboardManager.getText()?.text.orEmpty()
                            if (clip.isBlank()) {
                                pasteNotice = "Clipboard masih kosong."
                            } else {
                                val parsed = QrUtils.parseIncomingWhatsAppMessage(clip)
                                if (parsed.programCode.isNotBlank()) {
                                    activePrograms.firstOrNull {
                                        it.qrCode.equals(parsed.programCode, ignoreCase = true)
                                    }?.let { selectedProgram = it }
                                }
                                if (parsed.customerName.isNotBlank()) customerName = parsed.customerName
                                if (parsed.customerPhone.isNotBlank()) customerPhone = parsed.customerPhone
                                localError = null
                                pasteNotice = if (parsed.customerName.isNotBlank() || parsed.customerPhone.isNotBlank()) {
                                    "Data otomatis terisi!"
                                } else {
                                    "Format tidak terbaca, silakan isi manual."
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("paste_wa_message_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tempel")
                    }
                }
            }
        }

        // Program picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pilih Kartu Stiker",
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activePrograms, key = { it.id }) { program ->
                        val selected = selectedProgram?.id == program.id
                        Surface(
                            onClick = { selectedProgram = program },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text(
                                    text = program.programTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = "${program.targetStamps} cap • ${program.qrCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        val prog = selectedProgram ?: activePrograms.first()

        // Form fields
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it; localError = null },
                        label = { Text("Nama Pembeli") },
                        placeholder = { Text("Contoh: Budi Santoso") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("wa_customer_name_input")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it; localError = null },
                        label = { Text("No. HP / WhatsApp Pembeli") },
                        placeholder = { Text("0812xxxxxxxx") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("wa_customer_phone_input")
                    )

                    if (localError != null) {
                        Text(
                            text = localError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            val digits = customerPhone.filter { it.isDigit() }
                            when {
                                customerName.trim().isEmpty() ->
                                    localError = "Nama pembeli wajib diisi."
                                digits.length < 8 ->
                                    localError = "Masukkan nomor WA pembeli yang valid."
                                else -> {
                                    onIssueStamp(prog, customerName, customerPhone) {
                                        customerName = ""
                                        customerPhone = ""
                                        pasteNotice = null
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("issue_wa_stamp_button")
                    ) {
                        if (isSubmitBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onSecondary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Setujui & Cap (+1)", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = { onShowQr(prog) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tampilkan Poster QR WA")
                    }
                }
            }
        }

        // Live card preview
        item {
            val customBg = remember(prog.id, prog.cardStyle) {
                if (prog.cardStyle == "custom") CustomStickerStore.loadBitmap(context, prog.id) else null
            }
            LoyaltyStampCardView(
                shopName = prog.shopName,
                programTitle = prog.programTitle,
                rewardText = prog.rewardText,
                targetStamps = prog.targetStamps.toInt(),
                stampedCount = 1,
                themeKey = prog.themeKey,
                cardStyle = prog.cardStyle,
                customBackgroundBitmap = customBg,
                stampIconKey = prog.stampIconKey,
                customerName = customerName.ifBlank { null },
                customerPhone = customerPhone.ifBlank { null }
            )
        }
    }
}
