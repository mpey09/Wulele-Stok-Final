package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.UserAccountEntity
import com.example.data.model.PrinterWidth
import com.example.data.model.UserRole
import com.example.ui.CloudSyncStatus
import com.example.ui.WuleleUiState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayGreenDark
import com.example.util.CsvExporter
import com.example.util.Formatters
import com.example.util.PairedPrinter
import com.example.util.ReceiptPrinterHelper
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: WuleleUiState,
    onSwitchToOwner: () -> Unit,
    onSwitchToCashier: () -> Unit,
    onUpdateCredentials: (UserAccountEntity, String, String?) -> Unit,
    onSaveStoreInfo: (String, String, String, String) -> Unit,
    onSaveTax: (Boolean, Int) -> Unit,
    onSavePrinter: (PrinterWidth, String, String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var storeAddress by remember(settings.storeAddress) { mutableStateOf(settings.storeAddress) }
    var storePhone by remember(settings.storePhone) { mutableStateOf(settings.storePhone) }
    var footer by remember(settings.receiptFooter) { mutableStateOf(settings.receiptFooter) }

    var taxEnabled by remember(settings.defaultTaxEnabled) { mutableStateOf(settings.defaultTaxEnabled) }
    var taxRateInput by remember(settings.defaultTaxRatePercent) { mutableStateOf(settings.defaultTaxRatePercent.toString()) }

    var showPrinterPicker by remember { mutableStateOf(false) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var editingAccount by remember { mutableStateOf<UserAccountEntity?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pairedPrinters = ReceiptPrinterHelper.getPairedPrinters(context)
            showPrinterPicker = true
        } else {
            onNotify("Izin Bluetooth diperlukan untuk mencari printer thermal", true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cloud Account & Sync Card
        item {
            val statusText = when (val st = uiState.cloudSyncStatus) {
                CloudSyncStatus.Idle -> "Menunggu sinkronisasi..."
                CloudSyncStatus.Syncing -> "Sedang menyinkronkan ke cloud..."
                is CloudSyncStatus.Synced -> "Tersinkron • ${Formatters.dateTime(st.timestampMillis)}"
                is CloudSyncStatus.Error -> "Offline / Gagal: ${st.message}"
            }
            val statusColor = when (uiState.cloudSyncStatus) {
                is CloudSyncStatus.Synced -> PayGreenDark
                is CloudSyncStatus.Error -> AlertRed
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            SettingsCard(
                title = "Akun Cloud & Sinkronisasi",
                icon = when (uiState.cloudSyncStatus) {
                    is CloudSyncStatus.Error -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.CloudDone
                }
            ) {
                Text(
                    text = uiState.cloudUserName.ifBlank { "Akun Google" },
                    style = MaterialTheme.typography.titleSmall
                )
                if (uiState.cloudUserEmail.isNotBlank()) {
                    Text(
                        text = uiState.cloudUserEmail,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = uiState.cloudSyncStatus != CloudSyncStatus.Syncing,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sync_now_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sinkronkan")
                    }
                    OutlinedButton(
                        onClick = { showSignOutConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Keluar")
                    }
                }
            }
        }
        // Multi-User Role Switcher
        item {
            SettingsCard(
                title = "Akun & Peran (Multi-Role)",
                icon = if (uiState.isOwner) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Badge
            ) {
                Text(
                    text = "Aktif: ${uiState.activeCashierName} (${settings.activeRole.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (uiState.isOwner) {
                        "Owner dapat melihat HPP, laba rugi, ubah harga, kelola kategori & pengaturan toko."
                    } else {
                        "Kasir hanya dapat memproses transaksi, melihat stok & mencetak struk."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.isOwner) {
                        OutlinedButton(
                            onClick = onSwitchToCashier,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Ganti ke Kasir")
                        }
                    } else {
                        Button(
                            onClick = onSwitchToOwner,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Masuk Owner (PIN)")
                        }
                    }
                }
                if (uiState.isOwner && uiState.userAccounts.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Kelola Nama & PIN Pengguna", style = MaterialTheme.typography.labelMedium)
                    uiState.userAccounts.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(acc.displayName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                Text("Role: ${acc.role}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { editingAccount = acc }) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ubah PIN")
                            }
                        }
                    }
                }
            }
        }

        // Bluetooth Thermal Printer
        item {
            SettingsCard(
                title = "Printer Thermal Bluetooth",
                icon = Icons.Rounded.Print
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrinterWidth.entries.forEach { width ->
                        FilterChip(
                            selected = settings.printerWidth == width,
                            onClick = { onSavePrinter(width, settings.savedPrinterName, settings.savedPrinterAddress) },
                            label = { Text("Kertas ${width.label}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text(
                    text = if (settings.savedPrinterName.isNotBlank()) {
                        "Terpilih: ${settings.savedPrinterName} (${settings.savedPrinterAddress})"
                    } else {
                        "Belum ada printer dipilih. Pasangkan printer 58mm/80mm di pengaturan Bluetooth Android."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !ReceiptPrinterHelper.hasBluetoothConnectPermission(context)
                            ) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                pairedPrinters = ReceiptPrinterHelper.getPairedPrinters(context)
                                showPrinterPicker = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Printer")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val sample = "=== TEST PRINT ===\n${settings.storeName}\nWuleleStock POS\nPrinter ${settings.printerWidth.label} OK!\n\n"
                                ReceiptPrinterHelper.printViaBluetooth(
                                    context,
                                    settings.savedPrinterAddress,
                                    sample
                                ).onSuccess {
                                    onNotify("Test print berhasil dikirim", false)
                                }.onFailure { err ->
                                    onNotify(err.message ?: "Gagal test print", true)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Test Print")
                    }
                }
            }
        }

        // Store Info & Receipt Header/Footer (Owner only edit)
        if (uiState.isOwner) {
            item {
                SettingsCard(
                    title = "Identitas Toko & Struk",
                    icon = Icons.Rounded.Storefront
                ) {
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Nama Toko") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = storeAddress,
                        onValueChange = { storeAddress = it },
                        label = { Text("Alamat Toko") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = storePhone,
                        onValueChange = { storePhone = it },
                        label = { Text("No. Telepon / WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = footer,
                        onValueChange = { footer = it },
                        label = { Text("Catatan Footer Struk") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveStoreInfo(storeName, storeAddress, storePhone, footer) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Info Toko")
                    }
                }
            }

            // Default PPN Settings
            item {
                SettingsCard(
                    title = "Pajak (PPN) Default",
                    icon = Icons.Rounded.Percent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aktifkan PPN otomatis di kasir", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                    }
                    OutlinedTextField(
                        value = taxRateInput,
                        onValueChange = { taxRateInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Tarif PPN (%)") },
                        suffix = { Text("%") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveTax(taxEnabled, (taxRateInput.toIntOrNull() ?: 11).coerceIn(0, 25)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Simpan Pengaturan PPN")
                    }
                }
            }
        }

        // Display & Offline Backup
        item {
            SettingsCard(
                title = "Tampilan & Data Offline",
                icon = Icons.Rounded.DarkMode
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode Gelap (Dark Mode)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.darkMode, onCheckedChange = onToggleDarkMode)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Database Lokal: ${uiState.products.size} produk • ${uiState.transactions.size} transaksi tersimpan aman di perangkat (Offline-First).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.isOwner) {
                    OutlinedButton(
                        onClick = {
                            CsvExporter.exportInventoryCsv(context, uiState.products, uiState.categories)
                                .onSuccess { onNotify("Backup $it siap disimpan", false) }
                                .onFailure { onNotify(it.message ?: "Gagal ekspor backup", true) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Inventaris ke CSV")
                    }
                }
            }
        }
    }

    if (showPrinterPicker) {
        AlertDialog(
            onDismissRequest = { showPrinterPicker = false },
            title = { Text("Pilih Printer Bluetooth") },
            text = {
                if (pairedPrinters.isEmpty()) {
                    Text(
                        "Tidak ada perangkat Bluetooth yang terpasang. Pastikan Bluetooth aktif dan printer sudah di-pair melalui Pengaturan Android."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairedPrinters.forEach { printer ->
                            OutlinedButton(
                                onClick = {
                                    onSavePrinter(settings.printerWidth, printer.name, printer.address)
                                    showPrinterPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                                    Text(printer.name, fontWeight = FontWeight.Bold)
                                    Text(printer.address, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrinterPicker = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    editingAccount?.let { account ->
        var newName by remember { mutableStateOf(account.displayName) }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = { Text("Ubah Akun ${account.role}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nama Tampilan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("PIN Baru (kosongkan jika tetap)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCredentials(account, newName, newPin.takeIf { it.length >= 4 })
                        editingAccount = null
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingAccount = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Keluar dari Akun Cloud?") },
            text = {
                Text("Data lokal tetap aman di perangkat. Anda perlu masuk kembali dengan Google untuk menyinkronkan data ke cloud.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutConfirm = false },
                    modifier = Modifier.testTag("cancel_sign_out_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}
