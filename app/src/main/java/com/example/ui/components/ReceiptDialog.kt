package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.PosSettings
import com.example.data.local.TransactionWithItems
import com.example.data.model.PrinterWidth
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayGreen
import com.example.util.ReceiptPrinterHelper
import kotlinx.coroutines.launch

@Composable
fun ReceiptDialog(
    receipt: TransactionWithItems,
    settings: PosSettings,
    isFreshCheckout: Boolean = false,
    onWidthChange: (PrinterWidth) -> Unit,
    onMessage: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isPrinting by remember { mutableStateOf(false) }

    val receiptText = remember(receipt, settings) {
        ReceiptPrinterHelper.formatReceiptText(receipt, settings, settings.printerWidth)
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
                    .padding(20.dp)
                    .heightIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isFreshCheckout) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = PayGreen,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isFreshCheckout) "Transaksi Berhasil!" else "Struk Digital",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = receipt.transaction.invoiceNumber,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                // Paper Width Switcher (58mm / 80mm)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrinterWidth.entries.forEach { width ->
                        FilterChip(
                            selected = settings.printerWidth == width,
                            onClick = { onWidthChange(width) },
                            label = { Text("Thermal ${width.label}") }
                        )
                    }
                }

                // Realistic Thermal Paper Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 180.dp, max = 330.dp)
                        .background(Color(0xFFFFFDF7), RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = receiptText,
                        color = Color(0xFF1E293B),
                        fontFamily = JetBrainsMono,
                        fontSize = if (settings.printerWidth == PrinterWidth.MM_58) 11.5.sp else 10.sp,
                        lineHeight = 15.sp
                    )
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val ok = ReceiptPrinterHelper.shareViaWhatsApp(
                                context,
                                receiptText,
                                receipt.transaction.customerPhone
                            )
                            if (!ok) onMessage("Gagal membuka aplikasi berbagi", true)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_whatsapp_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            ReceiptPrinterHelper.exportReceiptPdf(context, receipt, settings)
                                .onFailure { onMessage(it.message ?: "Gagal membuat PDF", true) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF", maxLines = 1)
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            isPrinting = true
                            ReceiptPrinterHelper.printViaBluetooth(
                                context = context,
                                printerAddress = settings.savedPrinterAddress,
                                receiptText = receiptText
                            ).onSuccess {
                                onMessage("Struk dikirim ke printer thermal", false)
                            }.onFailure { err ->
                                onMessage(err.message ?: "Printer belum terhubung", true)
                            }
                            isPrinting = false
                        }
                    },
                    enabled = !isPrinting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("receipt_print_button")
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPrinting) "Mencetak..." else "Cetak Thermal Bluetooth",
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PayGreen, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("receipt_done_button")
                ) {
                    Text(
                        text = if (isFreshCheckout) "Transaksi Baru" else "Selesai",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
