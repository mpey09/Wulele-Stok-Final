package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionWithItems
import java.io.File

object CsvExporter {
    private fun escape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    fun exportSalesCsv(
        context: Context,
        transactions: List<TransactionWithItems>
    ): Result<String> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("No Invoice,Tanggal,Kasir,Pelanggan,Metode Bayar,Status,Subtotal,Diskon,PPN,Total Bayar,Total HPP,Laba Kotor")
        transactions.forEach { txWithItems ->
            val tx = txWithItems.transaction
            val status = if (tx.isDebtSettled) "Lunas" else "Belum Lunas"
            val totalDisc = tx.itemDiscountTotal + tx.cartDiscountAmount
            sb.appendLine(
                listOf(
                    escape(tx.invoiceNumber),
                    escape(Formatters.dateTime(tx.timestamp)),
                    escape(tx.cashierName),
                    escape(tx.customerName),
                    escape(tx.paymentMethod),
                    escape(status),
                    tx.subtotal,
                    totalDisc,
                    tx.taxAmount,
                    tx.grandTotal,
                    tx.totalCostHpp,
                    tx.grossProfit
                ).joinToString(",")
            )
        }

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "WuleleStock_Laporan_${Formatters.invoiceDatePrefix()}.csv"
        val file = File(exportsDir, fileName)
        file.writeText(sb.toString(), Charsets.UTF_8)

        shareCsv(context, file, "Ekspor Laporan Penjualan CSV")
        fileName
    }

    fun exportInventoryCsv(
        context: Context,
        products: List<ProductEntity>,
        categories: List<CategoryEntity>
    ): Result<String> = runCatching {
        val catMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Nama Produk,Varian,Kategori,SKU,Barcode,HPP,Harga Jual,Margin,Stok,Batas Stok Menipis")
        products.forEach { p ->
            sb.appendLine(
                listOf(
                    escape(p.name),
                    escape(p.variant),
                    escape(catMap[p.categoryId]?.name ?: "-"),
                    escape(p.sku),
                    escape(p.barcode),
                    p.costPriceHpp,
                    p.sellPrice,
                    p.profitPerUnit,
                    p.stock,
                    p.minStockAlert
                ).joinToString(",")
            )
        }

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "WuleleStock_Inventaris_${Formatters.invoiceDatePrefix()}.csv"
        val file = File(exportsDir, fileName)
        file.writeText(sb.toString(), Charsets.UTF_8)

        shareCsv(context, file, "Ekspor Data Inventaris CSV")
        fileName
    }

    private fun shareCsv(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
