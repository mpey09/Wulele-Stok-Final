package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PosSettings
import com.example.data.local.ProductEntity
import com.example.data.model.DiscountType
import com.example.data.model.PaymentMethod
import com.example.ui.CartLine
import com.example.ui.CartState
import com.example.ui.WuleleUiState
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StockBadge
import com.example.ui.theme.AlertRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenDark
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    uiState: WuleleUiState,
    onSearchChange: (String) -> Unit,
    onBarcodeScan: (String) -> Unit,
    onCategorySelect: (Long?) -> Unit,
    onAddToCart: (ProductEntity) -> Unit,
    onUpdateQty: (Long, Int) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onClearCart: () -> Unit,
    onUpdateItemDiscount: (Long, DiscountType, Long) -> Unit,
    onUpdateCartDiscount: (DiscountType, Long) -> Unit,
    onToggleTax: (Boolean) -> Unit,
    onCheckout: (PaymentMethod, Long, String, String, String) -> Unit
) {
    var showScanner by remember { mutableStateOf(false) }
    var showPaymentModal by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    var showCartDiscountDialog by remember { mutableStateOf(false) }
    var discountTargetLine by remember { mutableStateOf<CartLine?>(null) }

    val cartQtyMap = remember(uiState.cart.lines) {
        uiState.cart.lines.associate { it.product.id to it.quantity }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitPane = maxWidth >= 720.dp

        if (isSplitPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Pane: Search, Scan, Category Chips, Product Grid
                CatalogPane(
                    uiState = uiState,
                    cartQtyMap = cartQtyMap,
                    onSearchChange = onSearchChange,
                    onOpenScanner = { showScanner = true },
                    onBarcodeSubmit = onBarcodeScan,
                    onCategorySelect = onCategorySelect,
                    onAddToCart = onAddToCart,
                    bottomPadding = 16.dp,
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Right Pane: Persistent Cart Summary
                CartPanelContent(
                    cart = uiState.cart,
                    settings = uiState.settings,
                    onUpdateQty = onUpdateQty,
                    onRemoveItem = onRemoveItem,
                    onClearCart = onClearCart,
                    onEditItemDiscount = { discountTargetLine = it },
                    onOpenCartDiscount = { showCartDiscountDialog = true },
                    onToggleTax = onToggleTax,
                    onProcessPayment = { showPaymentModal = true },
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                )
            }
        } else {
            // Compact Phone Layout: Full Catalog + Sticky Bottom Cart Bar
            Box(modifier = Modifier.fillMaxSize()) {
                CatalogPane(
                    uiState = uiState,
                    cartQtyMap = cartQtyMap,
                    onSearchChange = onSearchChange,
                    onOpenScanner = { showScanner = true },
                    onBarcodeSubmit = onBarcodeScan,
                    onCategorySelect = onCategorySelect,
                    onAddToCart = onAddToCart,
                    bottomPadding = if (uiState.cart.lines.isNotEmpty()) 96.dp else 16.dp,
                    modifier = Modifier.fillMaxSize()
                )

                AnimatedVisibility(
                    visible = uiState.cart.lines.isNotEmpty(),
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    CompactCartBar(
                        itemCount = uiState.cart.totalItemCount,
                        totalAmount = uiState.cart.grandTotal(uiState.settings),
                        onClick = { showCartSheet = true }
                    )
                }
            }
        }
    }

    if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CartPanelContent(
                cart = uiState.cart,
                settings = uiState.settings,
                onUpdateQty = onUpdateQty,
                onRemoveItem = onRemoveItem,
                onClearCart = {
                    onClearCart()
                    showCartSheet = false
                },
                onEditItemDiscount = { discountTargetLine = it },
                onOpenCartDiscount = { showCartDiscountDialog = true },
                onToggleTax = onToggleTax,
                onProcessPayment = {
                    showCartSheet = false
                    showPaymentModal = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
            )
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onCodeEntered = onBarcodeScan
        )
    }

    if (showPaymentModal) {
        PaymentModal(
            storeName = uiState.settings.storeName,
            grandTotal = uiState.cart.grandTotal(uiState.settings),
            isBusy = uiState.isCheckoutBusy,
            onDismiss = { showPaymentModal = false },
            onConfirmPayment = { method, paid, name, phone, notes ->
                showPaymentModal = false
                onCheckout(method, paid, name, phone, notes)
            }
        )
    }

    if (showCartDiscountDialog) {
        DiscountEditorDialog(
            title = "Diskon Transaksi",
            maxAmount = uiState.cart.afterItemDiscount,
            initialType = uiState.cart.cartDiscountType,
            initialValue = uiState.cart.cartDiscountValue,
            onDismiss = { showCartDiscountDialog = false },
            onApply = { type, value ->
                onUpdateCartDiscount(type, value)
                showCartDiscountDialog = false
            }
        )
    }

    discountTargetLine?.let { line ->
        DiscountEditorDialog(
            title = "Diskon Item: ${line.product.name}",
            maxAmount = line.rawLineTotal,
            initialType = line.discountType,
            initialValue = line.discountValue,
            onDismiss = { discountTargetLine = null },
            onApply = { type, value ->
                onUpdateItemDiscount(line.product.id, type, value)
                discountTargetLine = null
            }
        )
    }
}

@Composable
private fun CatalogPane(
    uiState: WuleleUiState,
    cartQtyMap: Map<Long, Int>,
    onSearchChange: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onBarcodeSubmit: (String) -> Unit,
    onCategorySelect: (Long?) -> Unit,
    onAddToCart: (ProductEntity) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 8.dp)
    ) {
        // Search Bar + Barcode Scan Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = uiState.posSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_product_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.posSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (uiState.posSearchQuery.isNotBlank()) {
                            onBarcodeSubmit(uiState.posSearchQuery.trim())
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { event ->
                        // Support hardware USB/Bluetooth HID barcode scanners sending Enter
                        if (event.type == KeyEventType.KeyUp && event.key == Key.Enter && uiState.posSearchQuery.isNotBlank()) {
                            onBarcodeSubmit(uiState.posSearchQuery.trim())
                            true
                        } else false
                    }
                    .testTag("pos_search_input")
            )

            Surface(
                onClick = onOpenScanner,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(54.dp)
                    .testTag("pos_scan_barcode_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = stringResource(R.string.cd_scan_barcode),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Horizontal Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = uiState.posSelectedCategoryId == null,
                    onClick = { onCategorySelect(null) },
                    label = { Text("Semua (${uiState.products.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            items(uiState.categories, key = { it.id }) { cat ->
                val count = uiState.products.count { it.categoryId == cat.id }
                FilterChip(
                    selected = uiState.posSelectedCategoryId == cat.id,
                    onClick = { onCategorySelect(cat.id) },
                    label = { Text("${cat.name} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Product Grid
        val items = uiState.filteredPosProducts
        if (items.isEmpty()) {
            EmptyStateView(
                title = stringResource(R.string.empty_products_title),
                subtitle = stringResource(R.string.empty_products_subtitle),
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = bottomPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(items, key = { it.id }) { product ->
                    ProductGridCard(
                        product = product,
                        qtyInCart = cartQtyMap[product.id] ?: 0,
                        onClick = { onAddToCart(product) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductGridCard(
    product: ProductEntity,
    qtyInCart: Int,
    onClick: () -> Unit
) {
    val isOut = product.stock <= 0
    Card(
        onClick = onClick,
        enabled = !isOut,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        ),
        border = if (qtyInCart > 0) BorderStroke(2.dp, PayGreen) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (qtyInCart > 0) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ProductThumbnail(
                    product = product,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f),
                    cornerRadius = 12
                )
                StockBadge(
                    stock = product.stock,
                    minStockAlert = product.minStockAlert,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
                if (qtyInCart > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(PayGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$qtyInCart",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (product.variant.isNotBlank()) {
                Text(
                    text = product.variant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.rupiah(product.sellPrice),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isOut) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (isOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCartBar(
    itemCount: Int,
    totalAmount: Long,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = PayGreenDark,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .testTag("compact_cart_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "$itemCount Item di Keranjang",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = Formatters.rupiah(totalAmount),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Bayar",
                    color = PayGreenDark,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CartPanelContent(
    cart: CartState,
    settings: PosSettings,
    onUpdateQty: (Long, Int) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onClearCart: () -> Unit,
    onEditItemDiscount: (CartLine) -> Unit,
    onOpenCartDiscount: () -> Unit,
    onToggleTax: (Boolean) -> Unit,
    onProcessPayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val taxEnabled = cart.effectiveTaxEnabled(settings)
    val taxRate = settings.defaultTaxRatePercent
    val taxAmount = cart.taxAmount(settings)
    val grandTotal = cart.grandTotal(settings)

    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Cart Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Keranjang (${cart.totalItemCount})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            if (cart.lines.isNotEmpty()) {
                TextButton(
                    onClick = onClearCart,
                    modifier = Modifier.testTag("clear_cart_button")
                ) {
                    Text(stringResource(R.string.action_clear_cart), color = AlertRed)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (cart.lines.isEmpty()) {
            EmptyStateView(
                title = stringResource(R.string.empty_cart_title),
                subtitle = stringResource(R.string.empty_cart_subtitle),
                icon = Icons.Rounded.ShoppingCartCheckout,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                items(cart.lines, key = { it.product.id }) { line ->
                    CartLineCard(
                        line = line,
                        onDecrease = { onUpdateQty(line.product.id, line.quantity - 1) },
                        onIncrease = { onUpdateQty(line.product.id, line.quantity + 1) },
                        onRemove = { onRemoveItem(line.product.id) },
                        onDiscountClick = { onEditItemDiscount(line) }
                    )
                }
            }
        }

        // Totals Footer
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryRow("Subtotal", Formatters.rupiah(cart.subtotal))
                if (cart.itemDiscountTotal > 0) {
                    SummaryRow("Diskon Item", "-${Formatters.rupiah(cart.itemDiscountTotal)}", PayGreenDark)
                }

                // Cart Discount Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = cart.lines.isNotEmpty()) { onOpenCartDiscount() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (cart.cartDiscountAmount > 0) "Diskon Transaksi (Ubah)" else "Tambah Diskon",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = if (cart.cartDiscountAmount > 0) "-${Formatters.rupiah(cart.cartDiscountAmount)}" else "Rp 0",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (cart.cartDiscountAmount > 0) PayGreenDark else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // PPN Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(
                            checked = taxEnabled,
                            onCheckedChange = onToggleTax,
                            enabled = cart.lines.isNotEmpty()
                        )
                        Text(
                            text = "PPN $taxRate%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = Formatters.rupiah(taxAmount),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Bayar",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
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
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = onProcessPayment,
            enabled = cart.lines.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PayGreen,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("process_payment_button")
        ) {
            Text(
                text = stringResource(R.string.action_process_payment),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun CartLineCard(
    line: CartLine,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onRemove: () -> Unit,
    onDiscountClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.product.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.rupiah(line.product.sellPrice) +
                            if (line.product.variant.isNotBlank()) " • ${line.product.variant}" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove_item),
                        tint = AlertRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Touch-friendly qty stepper
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onDecrease,
                        modifier = Modifier.testTag("qty_minus_${line.product.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_qty), modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "${line.quantity}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = onIncrease,
                        enabled = line.quantity < line.product.stock,
                        modifier = Modifier.testTag("qty_plus_${line.product.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_increase_qty),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.rupiah(line.finalLineTotal),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onDiscountClick,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp)
                    ) {
                        Text(
                            text = if (line.discountAmount > 0) "Diskon -${Formatters.rupiah(line.discountAmount)}" else "+ Diskon",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (line.discountAmount > 0) PayGreenDark else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

@Composable
private fun DiscountEditorDialog(
    title: String,
    maxAmount: Long,
    initialType: DiscountType,
    initialValue: Long,
    onDismiss: () -> Unit,
    onApply: (DiscountType, Long) -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var input by remember { mutableStateOf(if (initialValue > 0) initialValue.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiscountType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(if (t == DiscountType.AMOUNT) "Nominal (Rp)" else "Persen (%)") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter(Char::isDigit).take(10) },
                    label = { Text(if (type == DiscountType.AMOUNT) "Jumlah Potongan (Rp)" else "Persentase (0-100%)") },
                    prefix = { if (type == DiscountType.AMOUNT) Text("Rp ") },
                    suffix = { if (type == DiscountType.PERCENT) Text("%") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val preview = input.toLongOrNull() ?: 0L
                val safeDiscount = if (type == DiscountType.PERCENT) {
                    (maxAmount * preview.coerceIn(0, 100)) / 100L
                } else {
                    preview.coerceIn(0, maxAmount)
                }
                Text(
                    text = "Potongan diterapkan: ${Formatters.rupiah(safeDiscount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = PayGreenDark
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = input.toLongOrNull() ?: 0L
                    onApply(type, if (type == DiscountType.PERCENT) v.coerceIn(0, 100) else v.coerceIn(0, maxAmount))
                }
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(onClick = { onApply(DiscountType.AMOUNT, 0L) }) {
                    Text("Hapus")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
