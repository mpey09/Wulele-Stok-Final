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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.model.StockMovementType
import com.example.ui.WuleleUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StockBadge
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenContainer
import com.example.ui.theme.PayGreenDark
import com.example.util.Formatters

@Composable
fun InventoryScreen(
    uiState: WuleleUiState,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (Long?) -> Unit,
    onToggleLowStock: () -> Unit,
    onSaveProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onAdjustStock: (ProductEntity, StockMovementType, Int, String) -> Unit,
    onSaveCategory: (String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCreateProduct by remember { mutableStateOf(false) }
    var stockTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deleteTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    val categoryMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Daftar Produk (${uiState.products.size})") },
                    icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Log Stok In/Out") },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                // Search + Manage Category Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = uiState.inventorySearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Cari nama, SKU, barcode...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.inventorySearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inventory_search_input")
                    )
                    if (uiState.isOwner) {
                        OutlinedButton(
                            onClick = { showCategoryDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kategori")
                        }
                    }
                }

                // Filter Chips (Low Stock Alert + Categories)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = uiState.inventoryLowStockOnly,
                            onClick = onToggleLowStock,
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Menipis (${uiState.lowStockCount})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AlertRed,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_low_stock_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.inventorySelectedCategoryId == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("Semua") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    items(uiState.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = uiState.inventorySelectedCategoryId == cat.id,
                            onClick = { onCategorySelect(cat.id) },
                            label = { Text(cat.name) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val products = uiState.filteredInventoryProducts
                if (products.isEmpty()) {
                    EmptyStateView(
                        title = stringResource(R.string.empty_products_title),
                        subtitle = "Tidak ada produk yang cocok dengan filter saat ini.",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(products, key = { it.id }) { product ->
                            InventoryProductRow(
                                product = product,
                                categoryName = categoryMap[product.categoryId]?.name ?: "-",
                                showCostPrice = uiState.isOwner,
                                onAdjustStock = { stockTargetProduct = product },
                                onEdit = { editingProduct = product },
                                onDelete = { deleteTargetProduct = product }
                            )
                        }
                    }
                }
            } else {
                // Stock Movement History Tab
                if (uiState.stockMovements.isEmpty()) {
                    EmptyStateView(
                        title = "Belum Ada Mutasi Stok",
                        subtitle = "Setiap stok masuk, keluar, atau penjualan akan tercatat otomatis.",
                        icon = Icons.Rounded.SwapVert,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(uiState.stockMovements, key = { it.id }) { movement ->
                            StockMovementRow(movement)
                        }
                    }
                }
            }
        }

        // FAB Add Product (Owner only)
        if (selectedTab == 0 && uiState.isOwner) {
            ExtendedFloatingActionButton(
                onClick = { showCreateProduct = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_product), fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_product_fab")
            )
        }
    }

    if (showCreateProduct) {
        ProductEditorDialog(
            existing = null,
            categories = uiState.categories,
            onDismiss = { showCreateProduct = false },
            onSave = {
                onSaveProduct(it)
                showCreateProduct = false
            }
        )
    }

    editingProduct?.let { product ->
        ProductEditorDialog(
            existing = product,
            categories = uiState.categories,
            onDismiss = { editingProduct = null },
            onSave = {
                onSaveProduct(it)
                editingProduct = null
            }
        )
    }

    stockTargetProduct?.let { product ->
        StockAdjustmentDialog(
            product = product,
            onDismiss = { stockTargetProduct = null },
            onSubmit = { type, qty, note ->
                onAdjustStock(product, type, qty, note)
                stockTargetProduct = null
            }
        )
    }

    deleteTargetProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { deleteTargetProduct = null },
            title = { Text("Hapus Produk?") },
            text = { Text("Produk \"${product.name}\" akan dihapus dari katalog kasir. Riwayat transaksi lama tetap aman.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(product)
                        deleteTargetProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetProduct = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showCategoryDialog) {
        ManageCategoriesDialog(
            categories = uiState.categories,
            onDismiss = { showCategoryDialog = false },
            onAddCategory = onSaveCategory,
            onDeleteCategory = onDeleteCategory
        )
    }
}

@Composable
private fun InventoryProductRow(
    product: ProductEntity,
    categoryName: String,
    showCostPrice: Boolean,
    onAdjustStock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLow = product.isLowStock
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isLow) 1.5.dp else 1.dp,
            color = if (isLow) AlertRed.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_item_${product.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProductThumbnail(
                product = product,
                modifier = Modifier.size(64.dp),
                cornerRadius = 12
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLow) {
                        Surface(color = AlertRedContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Menipis",
                                color = AlertRed,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "$categoryName • ${product.sku}" + if (product.variant.isNotBlank()) " • ${product.variant}" else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jual: ${Formatters.rupiah(product.sellPrice)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (showCostPrice) {
                        Text(
                            text = "HPP: ${Formatters.rupiah(product.costPriceHpp)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StockBadge(stock = product.stock, minStockAlert = product.minStockAlert)
                    if (showCostPrice) {
                        Text(
                            text = "Laba +${Formatters.rupiah(product.profitPerUnit)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = PayGreenDark
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onAdjustStock,
                    modifier = Modifier.testTag("adjust_stock_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddBox,
                        contentDescription = stringResource(R.string.cd_add_stock),
                        tint = PayGreenDark
                    )
                }
                if (showCostPrice) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_product),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_product),
                                tint = AlertRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMovementRow(movement: StockMovementEntity) {
    val isPositive = movement.quantityChange >= 0
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (isPositive) PayGreenContainer else AlertRedContainer,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPositive) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = if (isPositive) PayGreenDark else AlertRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = movement.productName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${movement.note} • ${movement.actorName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.dateTime(movement.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isPositive) "+" else "") + "${movement.quantityChange}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isPositive) PayGreenDark else AlertRed
                )
                Text(
                    text = "${movement.stockBefore} → ${movement.stockAfter}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onSubmit: (StockMovementType, Int, String) -> Unit
) {
    var type by remember { mutableStateOf(StockMovementType.IN) }
    var qtyInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val qty = qtyInput.toIntOrNull() ?: 0
    val afterStock = when (type) {
        StockMovementType.IN -> product.stock + qty
        StockMovementType.OUT -> (product.stock - qty).coerceAtLeast(0)
        else -> product.stock + qty
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Stok: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Stok saat ini: ${product.stock} unit",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == StockMovementType.IN,
                        onClick = { type = StockMovementType.IN },
                        label = { Text("Stok Masuk") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PayGreen,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = type == StockMovementType.OUT,
                        onClick = { type = StockMovementType.OUT },
                        label = { Text("Stok Keluar") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlertRed,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter(Char::isDigit).take(5) },
                    label = { Text("Jumlah Unit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (Misal: Kulakan Supplier / Rusak)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Estimasi stok akhir: $afterStock unit",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(type, qty, note) },
                enabled = qty > 0
            ) {
                Text("Simpan Stok")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun ManageCategoriesDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Kategori Baru") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddCategory(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank(),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("Tambah")
                    }
                }
                HorizontalDivider()
                categories.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cat.name, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onDeleteCategory(cat) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus ${cat.name}", tint = AlertRed)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai")
            }
        }
    )
}
