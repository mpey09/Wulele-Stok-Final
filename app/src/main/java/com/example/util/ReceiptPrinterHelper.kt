package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.PosSettings
import com.example.data.local.TransactionWithItems
import com.example.data.model.PaymentMethod
import com.example.data.model.PrinterWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PairedPrinter(
    val name: String,
    val address: String
)

object ReceiptPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): List<PairedPrinter> {
        if (!hasBluetoothConnectPermission(context)) return emptyList()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = btManager?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { device: BluetoothDevice ->
                PairedPrinter(
                    name = device.name ?: "Printer BT",
                    address = device.address
                )
            }
        }.getOrDefault(emptyList())
    }

    fun formatReceiptText(
        txWithItems: TransactionWithItems,
        settings: PosSettings,
        width: PrinterWidth = settings.printerWidth
    ): String {
        val cols = width.charWidth
        val tx = txWithItems.transaction
        val line = "-".repeat(cols)
        val doubleLine = "=".repeat(cols)
        val sb = StringBuilder()

        fun center(text: String): String {
            val trimmed = text.take(cols)
            val pad = ((cols - trimmed.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + trimmed
        }

        fun pair(left: String, right: String): String {
            val maxLeft = (cols - right.length - 1).coerceAtLeast(6)
            val l = left.take(maxLeft)
            val spaces = (cols - l.length - right.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + right
        }

        sb.appendLine(center(settings.storeName.uppercase()))
        if (settings.storeAddress.isNotBlank()) {
            settings.storeAddress.chunked(cols).forEach { sb.appendLine(center(it.trim())) }
        }
        if (settings.storePhone.isNotBlank()) {
            sb.appendLine(center("Telp: ${settings.storePhone}"))
        }
        sb.appendLine(doubleLine)
        sb.appendLine(pair("No:", tx.invoiceNumber))
        sb.appendLine(pair("Tgl:", Formatters.dateTime(tx.timestamp)))
        sb.appendLine(pair("Kasir:", tx.cashierName))
        if (tx.customerName.isNotBlank()) {
            sb.appendLine(pair("Pelanggan:", tx.customerName))
        }
        sb.appendLine(line)

        txWithItems.items.forEach { item ->
            val title = if (item.variant.isNotBlank()) "${item.productName} (${item.variant})" else item.productName
            sb.appendLine(title.take(cols))
            val qtyPrice = "${item.quantity} x ${Formatters.rupiah(item.unitSellPrice)}"
            sb.appendLine(pair("  $qtyPrice", Formatters.rupiah(item.lineTotal)))
            if (item.itemDiscountAmount > 0) {
                sb.appendLine(pair("  Diskon item", "-${Formatters.rupiah(item.itemDiscountAmount)}"))
            }
        }

        sb.appendLine(line)
        sb.appendLine(pair("Subtotal", Formatters.rupiah(tx.subtotal)))
        val totalDisc = tx.itemDiscountTotal + tx.cartDiscountAmount
        if (totalDisc > 0) {
            sb.appendLine(pair("Diskon", "-${Formatters.rupiah(totalDisc)}"))
        }
        if (tx.taxAmount > 0) {
            sb.appendLine(pair("PPN (${tx.taxRatePercent}%)", Formatters.rupiah(tx.taxAmount)))
        }
        sb.appendLine(doubleLine)
        sb.appendLine(pair("TOTAL", Formatters.rupiah(tx.grandTotal)))
        val methodLabel = runCatching { PaymentMethod.valueOf(tx.paymentMethod).label }.getOrDefault(tx.paymentMethod)
        sb.appendLine(pair("Metode", methodLabel))
        if (tx.paymentMethod == PaymentMethod.KASBON.name && !tx.isDebtSettled) {
            sb.appendLine(pair("Status", "BELUM LUNAS"))
        } else {
            sb.appendLine(pair("Bayar", Formatters.rupiah(tx.paidAmount)))
            sb.appendLine(pair("Kembali", Formatters.rupiah(tx.changeAmount)))
        }
        sb.appendLine(line)
        settings.receiptFooter.chunked(cols).forEach {
            sb.appendLine(center(it.trim()))
        }
        sb.appendLine("\n")
        return sb.toString()
    }

    @SuppressLint("MissingPermission")
    suspend fun printViaBluetooth(
        context: Context,
        printerAddress: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasBluetoothConnectPermission(context)) {
                throw SecurityException("Izin Bluetooth belum diberikan")
            }
            if (printerAddress.isBlank()) {
                throw IllegalArgumentException("Pilih printer thermal Bluetooth di menu Pengaturan terlebih dahulu")
            }
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: throw IllegalStateException("Perangkat tidak mendukung Bluetooth")
            val adapter = btManager.adapter
                ?: throw IllegalStateException("Adapter Bluetooth tidak tersedia")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Nyalakan Bluetooth terlebih dahulu")
            }
            val device = adapter.getRemoteDevice(printerAddress)
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use {
                it.connect()
                val out = it.outputStream
                // ESC/POS initialize
                out.write(byteArrayOf(0x1B, 0x40))
                out.write(receiptText.toByteArray(Charsets.UTF_8))
                // Feed 3 lines
                out.write(byteArrayOf(0x1B, 0x64, 0x03))
                out.flush()
            }
        }
    }

    fun shareViaWhatsApp(context: Context, receiptText: String, customerPhone: String = ""): Boolean {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, receiptText)
            setPackage("com.whatsapp")
        }
        return runCatching {
            if (sendIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(sendIntent)
            } else {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, receiptText)
                }
                context.startActivity(Intent.createChooser(fallback, "Kirim Struk Digital"))
            }
            true
        }.getOrDefault(false)
    }

    fun exportReceiptPdf(
        context: Context,
        txWithItems: TransactionWithItems,
        settings: PosSettings
    ): Result<Unit> = runCatching {
        val text = formatReceiptText(txWithItems, settings, PrinterWidth.MM_80)
        val lines = text.lines()
        val pageWidth = 340
        val lineHeight = 14
        val pageHeight = (lines.size * lineHeight + 60).coerceAtLeast(320)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val paint = Paint().apply {
            typeface = Typeface.MONOSPACE
            textSize = 9.5f
            isAntiAlias = true
            color = android.graphics.Color.BLACK
        }
        var y = 30f
        lines.forEach { line ->
            page.canvas.drawText(line, 18f, y, paint)
            y += lineHeight
        }
        pdf.finishPage(page)

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, "${txWithItems.transaction.invoiceNumber}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Struk ${txWithItems.transaction.invoiceNumber}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Struk PDF"))
    }
}
