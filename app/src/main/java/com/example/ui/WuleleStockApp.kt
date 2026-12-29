package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.UserRole
import com.example.ui.components.PinSwitchDialog
import com.example.ui.components.ReceiptDialog
import com.example.ui.components.RolePillButton
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AlertRed
import com.example.ui.theme.PayGreen
import com.example.ui.theme.PayGreenDark
import com.example.ui.theme.WuleleStockTheme

@Composable
fun WuleleStockApp(
    viewModel: PosViewModel,
    onSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pinDialogTargetRole by remember { mutableStateOf<UserRole?>(null) }
    var isFreshCheckoutReceipt by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PosEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is PosEvent.CheckoutSuccess -> {
                    isFreshCheckoutReceipt = true
                    snackbarHostState.showSnackbar("Transaksi ${event.receipt.transaction.invoiceNumber} berhasil!")
                }
            }
        }
    }

    if (uiState.currentDestination != AppDestination.POS) {
        BackHandler { viewModel.navigateTo(AppDestination.POS) }
    }

    WuleleStockTheme(darkTheme = uiState.settings.darkMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                },
                topBar = {
                    WuleleTopHeader(
                        storeName = uiState.settings.storeName,
                        activeRole = uiState.settings.activeRole,
                        syncStatus = uiState.cloudSyncStatus,
                        onRoleClick = {
                            if (uiState.isOwner) {
                                viewModel.switchToCashierDirectly()
                            } else {
                                pinDialogTargetRole = UserRole.OWNER
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = uiState.currentDestination == dest
                                val badgeCount = when (dest) {
                                    AppDestination.INVENTORY -> uiState.lowStockCount
                                    AppDestination.HISTORY -> uiState.unpaidKasbonCount
                                    else -> 0
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(dest) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge(containerColor = AlertRed, contentColor = Color.White) {
                                                        Text("$badgeCount")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = dest.label
                                            )
                                        }
                                    },
                                    label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.size(8.dp))
                            AppDestination.entries.forEach { dest ->
                                val selected = uiState.currentDestination == dest
                                val badgeCount = when (dest) {
                                    AppDestination.INVENTORY -> uiState.lowStockCount
                                    AppDestination.HISTORY -> uiState.unpaidKasbonCount
                                    else -> 0
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(dest) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge(containerColor = AlertRed, contentColor = Color.White) {
                                                        Text("$badgeCount")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = dest.label
                                            )
                                        }
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (uiState.currentDestination) {
                            AppDestination.POS -> PosScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updatePosSearch,
                                onBarcodeScan = viewModel::addBarcodeToCart,
                                onCategorySelect = viewModel::selectPosCategory,
                                onAddToCart = viewModel::addToCart,
                                onUpdateQty = viewModel::updateCartQuantity,
                                onRemoveItem = viewModel::removeFromCart,
                                onClearCart = viewModel::clearCart,
                                onUpdateItemDiscount = viewModel::updateItemDiscount,
                                onUpdateCartDiscount = viewModel::updateCartDiscount,
                                onToggleTax = viewModel::toggleCartTax,
                                onCheckout = viewModel::processCheckout
                            )

                            AppDestination.INVENTORY -> InventoryScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updateInventorySearch,
                                onCategorySelect = viewModel::selectInventoryCategory,
                                onToggleLowStock = viewModel::toggleInventoryLowStockOnly,
                                onSaveProduct = viewModel::saveProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onAdjustStock = viewModel::adjustStock,
                                onSaveCategory = { name -> viewModel.saveCategory(name) },
                                onDeleteCategory = viewModel::deleteCategory
                            )

                            AppDestination.REPORTS -> ReportsScreen(
                                uiState = uiState,
                                onSelectPeriod = viewModel::selectReportPeriod,
                                onRequestOwnerAccess = { pinDialogTargetRole = UserRole.OWNER },
                                onNotify = viewModel::notifyMessage
                            )

                            AppDestination.HISTORY -> HistoryScreen(
                                uiState = uiState,
                                onOpenReceipt = { tx ->
                                    isFreshCheckoutReceipt = false
                                    viewModel.showReceipt(tx)
                                },
                                onSettleKasbon = viewModel::settleKasbon
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onSwitchToOwner = { pinDialogTargetRole = UserRole.OWNER },
                                onSwitchToCashier = viewModel::switchToCashierDirectly,
                                onUpdateCredentials = viewModel::updateAccountCredentials,
                                onSaveStoreInfo = viewModel::updateStoreInfo,
                                onSaveTax = viewModel::updateDefaultTax,
                                onSavePrinter = viewModel::updatePrinter,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onSyncNow = viewModel::syncNow,
                                onSignOut = onSignOut,
                                onNotify = viewModel::notifyMessage
                            )
                        }
                    }
                }
            }
        }

        uiState.activeReceipt?.let { receipt ->
            ReceiptDialog(
                receipt = receipt,
                settings = uiState.settings,
                isFreshCheckout = isFreshCheckoutReceipt,
                onWidthChange = viewModel::updatePrinterWidth,
                onMessage = viewModel::notifyMessage,
                onDismiss = {
                    isFreshCheckoutReceipt = false
                    viewModel.showReceipt(null)
                }
            )
        }

        pinDialogTargetRole?.let { targetRole ->
            PinSwitchDialog(
                targetRole = targetRole,
                onDismiss = { pinDialogTargetRole = null },
                onSubmitPin = { pin, onResult ->
                    viewModel.switchRoleWithPin(targetRole, pin, onResult)
                }
            )
        }
    }
}

@Composable
private fun WuleleTopHeader(
    storeName: String,
    activeRole: UserRole,
    syncStatus: CloudSyncStatus,
    onRoleClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.wulele_phone_emblem),
                            contentDescription = "Logo Wulele Phone",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "WuleleStock",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = storeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val (icon, tint, label) = when (syncStatus) {
                                CloudSyncStatus.Syncing -> Triple(Icons.Rounded.Sync, MaterialTheme.colorScheme.primary, "Sync...")
                                is CloudSyncStatus.Synced -> Triple(Icons.Rounded.CloudDone, PayGreenDark, "Cloud OK")
                                is CloudSyncStatus.Error -> Triple(Icons.Rounded.CloudOff, AlertRed, "Offline")
                                CloudSyncStatus.Idle -> Triple(Icons.Rounded.CloudDone, MaterialTheme.colorScheme.onSurfaceVariant, "Cloud")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                RolePillButton(
                    role = activeRole,
                    onClick = onRoleClick,
                    modifier = Modifier.testTag("top_role_pill")
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private fun destinationIcon(dest: AppDestination, selected: Boolean): ImageVector {
    return when (dest) {
        AppDestination.POS -> if (selected) Icons.Rounded.PointOfSale else Icons.Outlined.PointOfSale
        AppDestination.INVENTORY -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
        AppDestination.REPORTS -> if (selected) Icons.Rounded.Assessment else Icons.Outlined.Assessment
        AppDestination.HISTORY -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
        AppDestination.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
}
