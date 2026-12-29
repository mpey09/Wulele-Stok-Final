package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TransactionWithItems
import com.example.data.model.PaymentMethod
import com.example.ui.WuleleUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OnPayGreenContainer
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenContainer
import com.example.util.Formatters

private enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    UNPAID_KASBON("Kasbon Belum Lunas"),
    TUNAI("Tunai"),
    QRIS("QRIS"),
    NON_CASH("Transfer / Kartu")
}

@Composable
fun HistoryScreen(
    uiState: WuleleUiState,
    onOpenReceipt: (TransactionWithItems) -> Unit,
    onSettleKasbon: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filtered = remember(uiState.transactions, searchQuery, activeFilter) {
        uiState.transactions.filter { txWithItems ->
            val tx = txWithItems.transaction
            val matchFilter = when (activeFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.UNPAID_KASBON -> tx.paymentMethod == PaymentMethod.KASBON.name && !tx.isDebtSettled
                HistoryFilter.TUNAI -> tx.paymentMethod == PaymentMethod.TUNAI.name
                HistoryFilter.QRIS -> tx.paymentMethod == PaymentMethod.QRIS.name
                HistoryFilter.NON_CASH -> tx.paymentMethod == PaymentMethod.TRANSFER.name || tx.paymentMethod == PaymentMethod.DEBIT_KREDIT.name
            }
            val q = searchQuery.trim()
            val matchSearch = q.isEmpty() ||
                tx.invoiceNumber.contains(q, ignoreCase = true) ||
                tx.customerName.contains(q, ignoreCase = true) ||
                tx.cashierName.contains(q, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari no. invoice atau pelanggan...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HistoryFilter.entries) { filter ->
                val countLabel = if (filter == HistoryFilter.UNPAID_KASBON && uiState.unpaidKasbonCount > 0) {
                    " (${uiState.unpaidKasbonCount})"
                } else ""
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text("${filter.label}$countLabel") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (filter == HistoryFilter.UNPAID_KASBON) AlertRed else MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                title = stringResource(R.string.empty_transactions_title),
                subtitle = stringResource(R.string.empty_transactions_subtitle),
                icon = Icons.Rounded.ReceiptLong,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.transaction.id }) { txWithItems ->
                    TransactionHistoryCard(
                        txWithItems = txWithItems,
                        showProfit = uiState.isOwner,
                        onOpenReceipt = { onOpenReceipt(txWithItems) },
                        onSettleKasbon = { onSettleKasbon(txWithItems.transaction.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionHistoryCard(
    txWithItems: TransactionWithItems,
    showProfit: Boolean,
    onOpenReceipt: () -> Unit,
    onSettleKasbon: () -> Unit
) {
    val tx = txWithItems.transaction
    val isUnpaid = tx.paymentMethod == PaymentMethod.KASBON.name && !tx.isDebtSettled
    val methodLabel = runCatching { PaymentMethod.valueOf(tx.paymentMethod).shortLabel }.getOrDefault(tx.paymentMethod)

    Card(
        onClick = onOpenReceipt,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isUnpaid) 1.5.dp else 1.dp,
            color = if (isUnpaid) AlertRed.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${tx.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tx.invoiceNumber,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isUnpaid) AlertRedContainer else PayGreenContainer
                ) {
                    Text(
                        text = if (isUnpaid) "Kasbon Belum Lunas" else methodLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isUnpaid) AlertRed else OnPayGreenContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = Formatters.dateTime(tx.timestamp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val itemSummary = txWithItems.items.take(2).joinToString(", ") { "${it.quantity}x ${it.productName}" } +
                        if (txWithItems.items.size > 2) " +${txWithItems.items.size - 2} lagi" else ""
                    Text(
                        text = itemSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.customerName.isNotBlank()) {
                        Text(
                            text = "Pelanggan: ${tx.customerName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.rupiah(tx.grandTotal),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (showProfit) {
                        Text(
                            text = "Laba ${Formatters.rupiahCompact(tx.grossProfit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = PayGreen
                        )
                    }
                }
            }

            if (isUnpaid) {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onSettleKasbon,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PayGreen, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tandai Kasbon Lunas", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
