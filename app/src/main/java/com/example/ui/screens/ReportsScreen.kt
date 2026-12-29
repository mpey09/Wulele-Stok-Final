package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ReportPeriod
import com.example.data.repository.DailySalesPoint
import com.example.ui.WuleleUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.DeepTeal
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenDark
import com.example.util.CsvExporter
import com.example.util.Formatters

@Composable
fun ReportsScreen(
    uiState: WuleleUiState,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onRequestOwnerAccess: () -> Unit,
    onNotify: (String, Boolean) -> Unit
) {
    val context = LocalContext.current

    if (!uiState.isOwner) {
        EmptyStateView(
            title = "Akses Khusus Owner",
            subtitle = "Laporan laba rugi, HPP, dan ekspor CSV hanya dapat dilihat oleh akun Owner.",
            icon = Icons.Rounded.Lock,
            actionLabel = "Masuk sebagai Owner",
            onAction = onRequestOwnerAccess,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    val report = uiState.report ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & Export CSV Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dashboard Laporan",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Ringkasan omzet, laba rugi & stok terlaris",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        CsvExporter.exportSalesCsv(context, uiState.transactions)
                            .onSuccess { fileName -> onNotify("Ekspor $fileName siap dibagikan", false) }
                            .onFailure { err -> onNotify(err.message ?: "Gagal ekspor CSV", true) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_csv))
                }
            }
        }

        // Period Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportPeriod.entries) { period ->
                    FilterChip(
                        selected = uiState.reportPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(period.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // 4 KPI Cards (2x2 on compact, 4x1 on wide)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 700.dp
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiCard(
                            title = "Total Penjualan",
                            value = Formatters.rupiahCompact(report.netSales),
                            subtitle = "${report.period.label}",
                            icon = Icons.Rounded.Wallet,
                            accentColor = DeepTeal,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            title = "Laba Kotor",
                            value = Formatters.rupiahCompact(report.grossProfit),
                            subtitle = "Margin ${String.format("%.1f", report.profitMarginPercent)}%",
                            icon = Icons.Rounded.TrendingUp,
                            accentColor = PayGreenDark,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            title = "Jumlah Transaksi",
                            value = "${report.transactionCount}",
                            subtitle = "Nota selesai",
                            icon = Icons.Rounded.ReceiptLong,
                            accentColor = BrandTeal,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            title = "Produk Terlaris",
                            value = report.bestSellerName,
                            subtitle = "${report.topProducts.firstOrNull()?.totalQty ?: 0} terjual",
                            icon = Icons.Rounded.Star,
                            accentColor = Color(0xFFD97706),
                            isTextValue = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = "Total Penjualan",
                                value = Formatters.rupiahCompact(report.netSales),
                                subtitle = report.period.label,
                                icon = Icons.Rounded.Wallet,
                                accentColor = DeepTeal,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = "Laba Kotor",
                                value = Formatters.rupiahCompact(report.grossProfit),
                                subtitle = "Margin ${String.format("%.1f", report.profitMarginPercent)}%",
                                icon = Icons.Rounded.TrendingUp,
                                accentColor = PayGreenDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = "Jumlah Transaksi",
                                value = "${report.transactionCount}",
                                subtitle = "Nota tercatat",
                                icon = Icons.Rounded.ReceiptLong,
                                accentColor = BrandTeal,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = "Produk Terlaris",
                                value = report.bestSellerName,
                                subtitle = "${report.topProducts.firstOrNull()?.totalQty ?: 0} terjual",
                                icon = Icons.Rounded.Star,
                                accentColor = Color(0xFFD97706),
                                isTextValue = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 7-Day Sales Line Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tren Penjualan 7 Hari Terakhir",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Total 7 hari: ${Formatters.rupiah(report.dailySalesLast7Days.sumOf { it.totalSales })}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Assessment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    SalesLineChart(
                        points = report.dailySalesLast7Days,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )
                }
            }
        }

        // Simple Profit & Loss Statement
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Laba Rugi Sederhana (${report.period.label})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportLine("Penjualan Kotor", Formatters.rupiah(report.grossSales))
                    ReportLine("Total Diskon", "-${Formatters.rupiah(report.totalDiscounts)}", PayGreenDark)
                    ReportLine("Penjualan Bersih", Formatters.rupiah(report.netSales), MaterialTheme.colorScheme.onSurface, bold = true)
                    ReportLine("Total HPP (Harga Modal)", "-${Formatters.rupiah(report.totalCostHpp)}", AlertRed)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportLine(
                        "Laba Kotor (Margin ${String.format("%.1f", report.profitMarginPercent)}%)",
                        Formatters.rupiah(report.grossProfit),
                        PayGreenDark,
                        bold = true
                    )
                    if (report.totalTax > 0) {
                        ReportLine("PPN Terkumpul", Formatters.rupiah(report.totalTax))
                    }
                    if (report.outstandingDebtCount > 0) {
                        ReportLine(
                            "Piutang Kasbon (${report.outstandingDebtCount} nota)",
                            Formatters.rupiah(report.outstandingDebtTotal),
                            AlertRed
                        )
                    }
                }
            }
        }

        // Top Selling Products
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Produk Terlaris", style = MaterialTheme.typography.titleMedium)
                    if (report.topProducts.isEmpty()) {
                        Text(
                            text = "Belum ada penjualan pada periode ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxQty = report.topProducts.maxOf { it.totalQty }.coerceAtLeast(1)
                        report.topProducts.forEachIndexed { idx, stat ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${stat.productName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${stat.totalQty} pcs • ${Formatters.rupiahCompact(stat.totalRevenue)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { stat.totalQty.toFloat() / maxQty.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = if (idx == 0) PayGreen else BrandTeal,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Payment Method Breakdown
        if (report.paymentBreakdown.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Metode Pembayaran", style = MaterialTheme.typography.titleMedium)
                        report.paymentBreakdown.forEach { stat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stat.method.label} (${stat.count}x)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = Formatters.rupiah(stat.totalAmount),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full Export Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        CsvExporter.exportSalesCsv(context, uiState.transactions)
                            .onSuccess { onNotify("Ekspor $it siap dibagikan", false) }
                            .onFailure { onNotify(it.message ?: "Gagal ekspor CSV", true) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV Penjualan")
                }
                OutlinedButton(
                    onClick = {
                        CsvExporter.exportInventoryCsv(context, uiState.products, uiState.categories)
                            .onSuccess { onNotify("Ekspor $it siap dibagikan", false) }
                            .onFailure { onNotify(it.message ?: "Gagal ekspor CSV", true) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV Stok")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isTextValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(
                text = value,
                style = if (isTextValue) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium).copy(
                fontFamily = JetBrainsMono,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = valueColor
        )
    }
}

@Composable
private fun SalesLineChart(
    points: List<DailySalesPoint>,
    modifier: Modifier = Modifier
) {
    val lineColor = BrandTeal
    val pointColor = DeepTeal
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = (points.maxOfOrNull { it.totalSales } ?: 0L).coerceAtLeast(100_000L)

    Column(modifier = modifier) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Compact Y-Axis Labels
            Column(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(150.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.rupiahCompact(maxVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.rupiahCompact(maxVal / 2),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Rp 0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(150.dp)
            ) {
                val w = size.width
                val h = size.height
                val topPad = 12f
                val bottomPad = 12f
                val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

                // Grid lines
                for (i in 0..2) {
                    val y = topPad + chartH * (i / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                }

                if (points.isEmpty()) return@Canvas

                val stepX = if (points.size > 1) w / (points.size - 1) else w
                val coords = points.mapIndexed { idx, p ->
                    val x = idx * stepX
                    val ratio = (p.totalSales.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val y = topPad + chartH * (1f - ratio)
                    Offset(x, y)
                }

                // Gradient fill path
                val fillPath = Path().apply {
                    moveTo(coords.first().x, topPad + chartH)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )

                // Stroke line path
                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )

                // Data dots
                coords.forEach { pt ->
                    drawCircle(color = Color.White, radius = 8f, center = pt)
                    drawCircle(color = pointColor, radius = 5.5f, center = pt)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-axis day labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 58.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
