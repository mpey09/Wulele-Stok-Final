package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PaymentMethod
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OnPayGreenContainer
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenContainer
import com.example.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentModal(
    storeName: String,
    grandTotal: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmPayment: (
        method: PaymentMethod,
        paidAmount: Long,
        customerName: String,
        customerPhone: String,
        notes: String
    ) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var paidInput by remember { mutableStateOf(grandTotal.toString()) }
    var paidAmount by remember { mutableLongStateOf(grandTotal) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val change = paidAmount - grandTotal
    val isCashSufficient = selectedMethod != PaymentMethod.TUNAI || paidAmount >= grandTotal
    val isKasbonValid = selectedMethod != PaymentMethod.KASBON || customerName.isNotBlank()
    val canSubmit = !isBusy && isCashSufficient && isKasbonValid

    val quickAmounts = remember(grandTotal) {
        listOf(
            "Pas" to grandTotal,
            "50rb" to 50_000L,
            "100rb" to 100_000L,
            "150rb" to 150_000L,
            "200rb" to 200_000L,
            "500rb" to 500_000L
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pembayaran",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Pilih metode bayar & konfirmasi nominal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                // Total Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Tagihan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = Formatters.rupiah(grandTotal),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Payment Methods
                Text(
                    text = "Metode Pembayaran",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val isSelected = selectedMethod == method
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedMethod = method },
                            leadingIcon = {
                                Icon(
                                    imageVector = methodIcon(method),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = method.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pay_method_${method.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when (selectedMethod) {
                    PaymentMethod.TUNAI -> {
                        Text(
                            text = "Nominal Uang Diterima",
                            style = MaterialTheme.typography.titleSmall
                        )
                        OutlinedTextField(
                            value = paidInput,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit).take(12)
                                paidInput = digits
                                paidAmount = digits.toLongOrNull() ?: 0L
                            },
                            prefix = { Text("Rp ", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold) },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_amount_input")
                        )

                        // Quick Amount Buttons
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            quickAmounts.forEach { (label, amount) ->
                                OutlinedButton(
                                    onClick = {
                                        paidAmount = amount
                                        paidInput = amount.toString()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_cash_${label.lowercase()}")
                                ) {
                                    Text(label, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Large High-Contrast Change Display
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (change >= 0) PayGreenContainer else AlertRedContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (change >= 0) "KEMBALIAN" else "UANG KURANG",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = if (change >= 0) OnPayGreenContainer else AlertRed
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = Formatters.rupiah(kotlin.math.abs(change)),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (change >= 0) OnPayGreenContainer else AlertRed
                                )
                            }
                        }
                    }

                    PaymentMethod.QRIS -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "QRIS • $storeName",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF0F172A)
                                )
                                QrisMatrixGraphic(
                                    seed = grandTotal,
                                    modifier = Modifier.size(148.dp)
                                )
                                Text(
                                    text = "Minta pelanggan scan QRIS lalu pastikan notifikasi dana masuk.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF475569)
                                )
                            }
                        }
                    }

                    PaymentMethod.TRANSFER, PaymentMethod.DEBIT_KREDIT -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (selectedMethod == PaymentMethod.TRANSFER)
                                        "Konfirmasi Transfer Bank" else "Konfirmasi Mesin EDC / Kartu",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Pastikan nominal ${Formatters.rupiah(grandTotal)} telah terverifikasi sebelum menekan tombol selesai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    PaymentMethod.KASBON -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Transaksi akan dicatat sebagai Piutang (Belum Lunas) di menu Riwayat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Customer Info (required for Kasbon, optional for others)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = {
                            Text(if (selectedMethod == PaymentMethod.KASBON) "Nama Pelanggan *" else "Pelanggan (Opsional)")
                        },
                        leadingIcon = { Icon(Icons.Rounded.PersonOutline, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("payment_customer_name")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it.filter { c -> c.isDigit() || c == '+' } },
                        label = { Text("No. WA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(0.85f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Transaksi (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Big Emerald Confirm Button
                Button(
                    onClick = {
                        val finalPaid = if (selectedMethod == PaymentMethod.TUNAI) paidAmount else grandTotal
                        onConfirmPayment(selectedMethod, finalPaid, customerName, customerPhone, notes)
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PayGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("confirm_payment_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedMethod == PaymentMethod.KASBON) {
                            "Simpan Kasbon • ${Formatters.rupiah(grandTotal)}"
                        } else {
                            "Selesaikan & Bayar • ${Formatters.rupiah(grandTotal)}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

private fun methodIcon(method: PaymentMethod): ImageVector {
    return when (method) {
        PaymentMethod.TUNAI -> Icons.Rounded.Payments
        PaymentMethod.QRIS -> Icons.Rounded.QrCode2
        PaymentMethod.DEBIT_KREDIT -> Icons.Rounded.CreditCard
        PaymentMethod.TRANSFER -> Icons.Rounded.AccountBalance
        PaymentMethod.KASBON -> Icons.Rounded.ReceiptLong
    }
}

@Composable
private fun QrisMatrixGraphic(seed: Long, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cells = 17
        val cellW = size.width / cells
        val cellH = size.height / cells
        val dark = Color(0xFF0F172A)

        fun drawFinder(startCol: Int, startRow: Int) {
            drawRect(dark, Offset(startCol * cellW, startRow * cellH), Size(cellW * 5, cellH * 5))
            drawRect(Color.White, Offset((startCol + 1) * cellW, (startRow + 1) * cellH), Size(cellW * 3, cellH * 3))
            drawRect(dark, Offset((startCol + 1.8f) * cellW, (startRow + 1.8f) * cellH), Size(cellW * 1.4f, cellH * 1.4f))
        }

        drawFinder(0, 0)
        drawFinder(cells - 5, 0)
        drawFinder(0, cells - 5)

        var hash = (seed xor 0x5A3C91L)
        for (r in 0 until cells) {
            for (c in 0 until cells) {
                val inTopLeft = r < 6 && c < 6
                val inTopRight = r < 6 && c >= cells - 6
                val inBottomLeft = r >= cells - 6 && c < 6
                if (!inTopLeft && !inTopRight && !inBottomLeft) {
                    hash = (hash * 1103515245L + 12345L) and 0x7FFFFFFFL
                    if ((hash % 3L) == 0L || ((r + c) % 2 == 0 && (hash % 2L) == 0L)) {
                        drawRect(dark, Offset(c * cellW, r * cellH), Size(cellW * 0.92f, cellH * 0.92f))
                    }
                }
            }
        }
    }
}
