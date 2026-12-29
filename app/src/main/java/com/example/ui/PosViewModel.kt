package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.PosPreferences
import com.example.data.local.PosSettings
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.TransactionWithItems
import com.example.data.local.UserAccountEntity
import com.example.data.model.AppDestination
import com.example.data.model.DiscountType
import com.example.data.model.PaymentMethod
import com.example.data.model.PrinterWidth
import com.example.data.model.ReportPeriod
import com.example.data.model.StockMovementType
import com.example.data.model.UserRole
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.CheckoutItemInput
import com.example.data.repository.CheckoutRequest
import com.example.data.repository.DashboardReport
import com.example.data.repository.PosRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CloudSyncStatus {
    data object Idle : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val timestampMillis: Long) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

data class CartLine(
    val product: ProductEntity,
    val quantity: Int,
    val discountType: DiscountType = DiscountType.AMOUNT,
    val discountValue: Long = 0L
) {
    val rawLineTotal: Long get() = product.sellPrice * quantity
    val discountAmount: Long
        get() = when (discountType) {
            DiscountType.AMOUNT -> discountValue.coerceIn(0L, rawLineTotal)
            DiscountType.PERCENT -> ((rawLineTotal * discountValue.coerceIn(0L, 100L)) / 100L)
        }
    val finalLineTotal: Long get() = (rawLineTotal - discountAmount).coerceAtLeast(0L)
}

data class CartState(
    val lines: List<CartLine> = emptyList(),
    val cartDiscountType: DiscountType = DiscountType.AMOUNT,
    val cartDiscountValue: Long = 0L,
    val taxOverrideEnabled: Boolean? = null,
    val taxRateOverride: Int? = null
) {
    val totalItemCount: Int get() = lines.sumOf { it.quantity }
    val subtotal: Long get() = lines.sumOf { it.rawLineTotal }
    val itemDiscountTotal: Long get() = lines.sumOf { it.discountAmount }
    val afterItemDiscount: Long get() = (subtotal - itemDiscountTotal).coerceAtLeast(0L)
    val cartDiscountAmount: Long
        get() = when (cartDiscountType) {
            DiscountType.AMOUNT -> cartDiscountValue.coerceIn(0L, afterItemDiscount)
            DiscountType.PERCENT -> ((afterItemDiscount * cartDiscountValue.coerceIn(0L, 100L)) / 100L)
        }
    val taxableBase: Long get() = (afterItemDiscount - cartDiscountAmount).coerceAtLeast(0L)

    fun effectiveTaxEnabled(settings: PosSettings): Boolean = taxOverrideEnabled ?: settings.defaultTaxEnabled
    fun effectiveTaxRate(settings: PosSettings): Int =
        if (effectiveTaxEnabled(settings)) (taxRateOverride ?: settings.defaultTaxRatePercent) else 0

    fun taxAmount(settings: PosSettings): Long {
        val rate = effectiveTaxRate(settings)
        return if (rate > 0) (taxableBase * rate) / 100L else 0L
    }

    fun grandTotal(settings: PosSettings): Long = taxableBase + taxAmount(settings)
}

sealed interface PosEvent {
    data class Message(val text: String, val isError: Boolean = false) : PosEvent
    data class CheckoutSuccess(val receipt: TransactionWithItems) : PosEvent
}

data class WuleleUiState(
    val currentDestination: AppDestination = AppDestination.POS,
    val settings: PosSettings = PosSettings(),
    val categories: List<CategoryEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val lowStockCount: Int = 0,
    val transactions: List<TransactionWithItems> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val userAccounts: List<UserAccountEntity> = emptyList(),
    val cart: CartState = CartState(),
    val posSearchQuery: String = "",
    val posSelectedCategoryId: Long? = null,
    val inventorySearchQuery: String = "",
    val inventorySelectedCategoryId: Long? = null,
    val inventoryLowStockOnly: Boolean = false,
    val reportPeriod: ReportPeriod = ReportPeriod.LAST_7_DAYS,
    val report: DashboardReport? = null,
    val activeReceipt: TransactionWithItems? = null,
    val isCheckoutBusy: Boolean = false,
    val cloudUserName: String = "",
    val cloudUserEmail: String = "",
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.Idle
) {
    val activeAccount: UserAccountEntity?
        get() = userAccounts.firstOrNull { it.role == settings.activeRole.name }
    val activeCashierName: String
        get() = activeAccount?.displayName ?: settings.activeRole.label
    val isOwner: Boolean
        get() = settings.activeRole == UserRole.OWNER
    val filteredPosProducts: List<ProductEntity>
        get() = products.filter { p ->
            val matchCat = posSelectedCategoryId == null || p.categoryId == posSelectedCategoryId
            val q = posSearchQuery.trim()
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.barcode.contains(q, ignoreCase = true) ||
                p.variant.contains(q, ignoreCase = true)
            matchCat && matchQuery
        }
    val filteredInventoryProducts: List<ProductEntity>
        get() = products.filter { p ->
            val matchCat = inventorySelectedCategoryId == null || p.categoryId == inventorySelectedCategoryId
            val matchLow = !inventoryLowStockOnly || p.isLowStock
            val q = inventorySearchQuery.trim()
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.barcode.contains(q, ignoreCase = true) ||
                p.variant.contains(q, ignoreCase = true)
            matchCat && matchLow && matchQuery
        }
    val unpaidKasbonCount: Int
        get() = transactions.count {
            it.transaction.paymentMethod == PaymentMethod.KASBON.name && !it.transaction.isDebtSettled
        }
}

class PosViewModel(
    private val repository: PosRepository,
    private val preferences: PosPreferences,
    private val cloudSync: CloudSyncRepository,
    private val currentUserId: String,
    private val currentUserName: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _events = MutableSharedFlow<PosEvent>()
    val events: SharedFlow<PosEvent> = _events.asSharedFlow()

    private val _localState = MutableStateFlow(LocalFilters())

    data class LocalFilters(
        val currentDestination: AppDestination = AppDestination.POS,
        val cart: CartState = CartState(),
        val posSearchQuery: String = "",
        val posSelectedCategoryId: Long? = null,
        val inventorySearchQuery: String = "",
        val inventorySelectedCategoryId: Long? = null,
        val inventoryLowStockOnly: Boolean = false,
        val reportPeriod: ReportPeriod = ReportPeriod.LAST_7_DAYS,
        val activeReceipt: TransactionWithItems? = null,
        val isCheckoutBusy: Boolean = false,
        val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.Idle
    )

    private val dbFlow = combine(
        repository.categories,
        repository.products,
        repository.transactions,
        repository.stockMovements,
        repository.userAccounts
    ) { cats, prods, txs, movs, users ->
        DbSnapshot(cats, prods, txs, movs, users)
    }

    private data class DbSnapshot(
        val categories: List<CategoryEntity>,
        val products: List<ProductEntity>,
        val transactions: List<TransactionWithItems>,
        val stockMovements: List<StockMovementEntity>,
        val userAccounts: List<UserAccountEntity>
    )

    val uiState: StateFlow<WuleleUiState> = combine(
        dbFlow,
        preferences.settingsFlow,
        _localState
    ) { db, settings, local ->
        val freshProductMap = db.products.associateBy { it.id }
        val syncedLines = local.cart.lines.mapNotNull { line ->
            freshProductMap[line.product.id]?.let { fresh ->
                line.copy(product = fresh, quantity = line.quantity.coerceAtMost(fresh.stock.coerceAtLeast(1)))
            }
        }
        val report = repository.buildReport(db.transactions, local.reportPeriod)
        WuleleUiState(
            currentDestination = local.currentDestination,
            settings = settings,
            categories = db.categories,
            products = db.products,
            lowStockCount = db.products.count { it.isLowStock },
            transactions = db.transactions,
            stockMovements = db.stockMovements,
            userAccounts = db.userAccounts,
            cart = local.cart.copy(lines = syncedLines),
            posSearchQuery = local.posSearchQuery,
            posSelectedCategoryId = local.posSelectedCategoryId,
            inventorySearchQuery = local.inventorySearchQuery,
            inventorySelectedCategoryId = local.inventorySelectedCategoryId,
            inventoryLowStockOnly = local.inventoryLowStockOnly,
            reportPeriod = local.reportPeriod,
            report = report,
            activeReceipt = local.activeReceipt,
            isCheckoutBusy = local.isCheckoutBusy,
            cloudUserName = currentUserName.ifBlank { settings.activeRole.label },
            cloudUserEmail = currentUserEmail,
            cloudSyncStatus = local.cloudSyncStatus
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WuleleUiState(
            cloudUserName = currentUserName,
            cloudUserEmail = currentUserEmail
        )
    )

    init {
        if (currentUserId.isNotBlank()) {
            bootstrapCloudSync()
            observeCloudProductsLive()
        }
    }

    private fun observeCloudProductsLive() {
        viewModelScope.launch {
            cloudSync.observeCloudProducts(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("CloudSync", "Live product sync stopped", fsError ?: error)
                }
                .collect { remoteProducts ->
                    if (remoteProducts.isNotEmpty()) {
                        repository.upsertCloudProducts(remoteProducts)
                    }
                }
        }
    }

    private fun bootstrapCloudSync() {
        viewModelScope.launch {
            _localState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Syncing) }
            val result = cloudSync.fetchCloudBundle(currentUserId)
            result.onSuccess { bundle ->
                if (bundle.profile == null) {
                    // Brand-new cloud user: upload initial local shop data to Firestore
                    val settings = preferences.settingsFlow.first()
                    val cats = repository.getCategoriesOnce()
                    val prods = repository.getProductsOnce()
                    val txs = repository.getTransactionsOnce()
                    val movs = repository.getMovementsOnce()
                    cloudSync.pushFullLocalSnapshot(
                        displayName = currentUserName.ifBlank { "Owner Toko" },
                        email = currentUserEmail.ifBlank { null },
                        settings = settings,
                        categories = cats,
                        products = prods,
                        transactions = txs,
                        movements = movs
                    ).onSuccess {
                        _localState.update {
                            it.copy(cloudSyncStatus = CloudSyncStatus.Synced(System.currentTimeMillis()))
                        }
                    }.onFailure { err ->
                        _localState.update {
                            it.copy(cloudSyncStatus = CloudSyncStatus.Error(err.localizedMessage ?: "Gagal unggah awal"))
                        }
                    }
                } else {
                    // Existing cloud account: pull cloud data into local Room cache
                    val profile = bundle.profile
                    preferences.updateStoreInfo(
                        profile.storeName,
                        profile.storeAddress,
                        profile.storePhone,
                        profile.receiptFooter
                    )
                    preferences.updateTax(
                        profile.defaultTaxEnabled,
                        profile.defaultTaxRatePercent.toInt()
                    )
                    repository.applyCloudBundle(
                        categories = bundle.categories,
                        products = bundle.products,
                        transactions = bundle.transactions,
                        transactionItems = bundle.transactionItems,
                        movements = bundle.stockMovements
                    )
                    _localState.update {
                        it.copy(cloudSyncStatus = CloudSyncStatus.Synced(System.currentTimeMillis()))
                    }
                }
            }.onFailure { err ->
                _localState.update {
                    it.copy(cloudSyncStatus = CloudSyncStatus.Error(err.localizedMessage ?: "Mode offline aktif"))
                }
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _localState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Syncing) }
            val settings = preferences.settingsFlow.first()
            val cats = repository.getCategoriesOnce()
            val prods = repository.getProductsOnce()
            val txs = repository.getTransactionsOnce()
            val movs = repository.getMovementsOnce()
            cloudSync.pushFullLocalSnapshot(
                displayName = currentUserName.ifBlank { "Owner Toko" },
                email = currentUserEmail.ifBlank { null },
                settings = settings,
                categories = cats,
                products = prods,
                transactions = txs,
                movements = movs
            ).onSuccess {
                _localState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Synced(System.currentTimeMillis())) }
                emitMessage("Semua data berhasil disinkronkan ke cloud!")
            }.onFailure { err ->
                _localState.update {
                    it.copy(cloudSyncStatus = CloudSyncStatus.Error(err.localizedMessage ?: "Sinkronisasi gagal"))
                }
                emitMessage("Sinkronisasi gagal: ${err.localizedMessage ?: "Periksa koneksi internet"}", isError = true)
            }
        }
    }

    private fun runCloudPush(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _localState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Syncing) }
            block().onSuccess {
                _localState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Synced(System.currentTimeMillis())) }
            }.onFailure { err ->
                _localState.update {
                    it.copy(cloudSyncStatus = CloudSyncStatus.Error(err.localizedMessage ?: "Menunggu koneksi"))
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _localState.update { it.copy(currentDestination = destination) }
    }

    fun updatePosSearch(query: String) {
        _localState.update { it.copy(posSearchQuery = query) }
    }

    fun selectPosCategory(categoryId: Long?) {
        _localState.update { it.copy(posSelectedCategoryId = categoryId) }
    }

    fun updateInventorySearch(query: String) {
        _localState.update { it.copy(inventorySearchQuery = query) }
    }

    fun selectInventoryCategory(categoryId: Long?) {
        _localState.update { it.copy(inventorySelectedCategoryId = categoryId) }
    }

    fun toggleInventoryLowStockOnly() {
        _localState.update { it.copy(inventoryLowStockOnly = !it.inventoryLowStockOnly) }
    }

    fun selectReportPeriod(period: ReportPeriod) {
        _localState.update { it.copy(reportPeriod = period) }
    }

    fun addToCart(product: ProductEntity) {
        if (product.stock <= 0) {
            emitMessage("Stok ${product.name} habis!", isError = true)
            return
        }
        val currentLines = _localState.value.cart.lines
        val existing = currentLines.firstOrNull { it.product.id == product.id }
        if (existing != null) {
            if (existing.quantity >= product.stock) {
                emitMessage("Maksimal stok ${product.name} (${product.stock}) sudah di keranjang", isError = true)
                return
            }
            val updated = currentLines.map {
                if (it.product.id == product.id) it.copy(quantity = it.quantity + 1) else it
            }
            _localState.update { it.copy(cart = it.cart.copy(lines = updated)) }
        } else {
            _localState.update {
                it.copy(cart = it.cart.copy(lines = currentLines + CartLine(product = product, quantity = 1)))
            }
        }
    }

    fun addBarcodeToCart(code: String) {
        viewModelScope.launch {
            val found = repository.findProductByBarcodeOrSku(code)
            if (found != null) {
                addToCart(found)
                _localState.update { it.copy(posSearchQuery = "") }
                emitMessage("Ditambahkan: ${found.name}")
            } else {
                emitMessage("Barcode/SKU \"$code\" tidak ditemukan", isError = true)
            }
        }
    }

    fun updateCartQuantity(productId: Long, newQty: Int) {
        if (newQty <= 0) {
            removeFromCart(productId)
            return
        }
        _localState.update { state ->
            val updated = state.cart.lines.map { line ->
                if (line.product.id == productId) {
                    val capped = newQty.coerceAtMost(line.product.stock.coerceAtLeast(1))
                    line.copy(quantity = capped)
                } else line
            }
            state.copy(cart = state.cart.copy(lines = updated))
        }
    }

    fun updateItemDiscount(productId: Long, type: DiscountType, value: Long) {
        _localState.update { state ->
            val updated = state.cart.lines.map { line ->
                if (line.product.id == productId) {
                    line.copy(discountType = type, discountValue = value.coerceAtLeast(0L))
                } else line
            }
            state.copy(cart = state.cart.copy(lines = updated))
        }
    }

    fun removeFromCart(productId: Long) {
        _localState.update { state ->
            state.copy(cart = state.cart.copy(lines = state.cart.lines.filterNot { it.product.id == productId }))
        }
    }

    fun clearCart() {
        _localState.update { it.copy(cart = CartState()) }
    }

    fun updateCartDiscount(type: DiscountType, value: Long) {
        _localState.update {
            it.copy(
                cart = it.cart.copy(
                    cartDiscountType = type,
                    cartDiscountValue = value.coerceAtLeast(0L)
                )
            )
        }
    }

    fun toggleCartTax(enabled: Boolean) {
        _localState.update {
            it.copy(cart = it.cart.copy(taxOverrideEnabled = enabled))
        }
    }

    fun processCheckout(
        paymentMethod: PaymentMethod,
        paidAmount: Long,
        customerName: String,
        customerPhone: String,
        notes: String
    ) {
        val state = uiState.value
        val cart = state.cart
        if (cart.lines.isEmpty()) {
            emitMessage("Keranjang masih kosong", isError = true)
            return
        }
        if (paymentMethod == PaymentMethod.KASBON && customerName.isBlank()) {
            emitMessage("Nama pelanggan wajib diisi untuk Kasbon", isError = true)
            return
        }
        val grandTotal = cart.grandTotal(state.settings)
        if (paymentMethod == PaymentMethod.TUNAI && paidAmount < grandTotal) {
            emitMessage("Nominal uang kurang dari total belanja", isError = true)
            return
        }

        _localState.update { it.copy(isCheckoutBusy = true) }
        viewModelScope.launch {
            val result = repository.checkout(
                CheckoutRequest(
                    items = cart.lines.map {
                        CheckoutItemInput(
                            product = it.product,
                            quantity = it.quantity,
                            itemDiscountAmount = it.discountAmount
                        )
                    },
                    cartDiscountAmount = cart.cartDiscountAmount,
                    taxRatePercent = cart.effectiveTaxRate(state.settings),
                    paymentMethod = paymentMethod,
                    paidAmount = paidAmount,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    notes = notes,
                    cashierName = state.activeCashierName,
                    cashierRole = state.settings.activeRole
                )
            )
            _localState.update { it.copy(isCheckoutBusy = false) }
            result.onSuccess { outcome ->
                _localState.update { it.copy(cart = CartState(), activeReceipt = outcome.receipt) }
                _events.emit(PosEvent.CheckoutSuccess(outcome.receipt))
                // Sync transaction, updated stocks & movements to Cloud Firestore
                runCloudPush {
                    cloudSync.pushTransactionWithItems(outcome.receipt).getOrThrow()
                    outcome.updatedProducts.forEach { cloudSync.updateProductStock(it.id, it.stock) }
                    outcome.stockMovements.forEach { cloudSync.pushStockMovement(it) }
                    Result.success(Unit)
                }
            }.onFailure { err ->
                emitMessage(err.message ?: "Gagal menyimpan transaksi", isError = true)
            }
        }
    }

    fun showReceipt(receipt: TransactionWithItems?) {
        _localState.update { it.copy(activeReceipt = receipt) }
    }

    fun settleKasbon(transactionId: Long) {
        viewModelScope.launch {
            val total = repository.markDebtSettled(transactionId)
            emitMessage("Kasbon berhasil ditandai LUNAS")
            if (total != null) {
                runCloudPush { cloudSync.settleTransactionDebt(transactionId, total) }
            }
        }
    }

    fun saveProduct(product: ProductEntity) {
        viewModelScope.launch {
            val (savedProduct, initMovement) = repository.saveProduct(product, uiState.value.activeCashierName)
            emitMessage(if (product.id == 0L) "Produk baru ditambahkan" else "Produk diperbarui")
            runCloudPush {
                cloudSync.upsertProduct(savedProduct).getOrThrow()
                if (initMovement != null) cloudSync.pushStockMovement(initMovement)
                Result.success(Unit)
            }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            val softDeleted = repository.deleteProduct(product.id)
            emitMessage("${product.name} dihapus")
            if (softDeleted != null) {
                runCloudPush { cloudSync.upsertProduct(softDeleted) }
            }
        }
    }

    fun adjustStock(product: ProductEntity, type: StockMovementType, qty: Int, note: String) {
        viewModelScope.launch {
            repository.adjustStock(product.id, type, qty, note, uiState.value.activeCashierName)
                .onSuccess { (updatedProduct, movement) ->
                    emitMessage("Stok ${product.name} diperbarui")
                    runCloudPush {
                        cloudSync.updateProductStock(updatedProduct.id, updatedProduct.stock).getOrThrow()
                        cloudSync.pushStockMovement(movement)
                    }
                }
                .onFailure { emitMessage(it.message ?: "Gagal mengubah stok", isError = true) }
        }
    }

    fun saveCategory(name: String, iconKey: String = "category", existingId: Long = 0L) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val saved = repository.saveCategory(CategoryEntity(id = existingId, name = name.trim(), iconKey = iconKey))
            emitMessage("Kategori \"$name\" disimpan")
            runCloudPush { cloudSync.upsertCategory(saved) }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category.id)
            emitMessage("Kategori \"${category.name}\" dihapus")
            runCloudPush { cloudSync.deleteCategory(category.id) }
        }
    }

    fun switchRoleWithPin(targetRole: UserRole, pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val verified = repository.verifyPin(targetRole, pin)
            if (verified != null) {
                preferences.updateActiveRole(targetRole)
                emitMessage("Beralih ke mode ${targetRole.label} (${verified.displayName})")
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun switchToCashierDirectly() {
        viewModelScope.launch {
            preferences.updateActiveRole(UserRole.CASHIER)
            emitMessage("Beralih ke mode Kasir")
        }
    }

    fun updateAccountCredentials(account: UserAccountEntity, newName: String, newPin: String?) {
        viewModelScope.launch {
            repository.updateUserCredentials(account, newName, newPin)
            emitMessage("Akun ${account.role} diperbarui")
        }
    }

    fun updateStoreInfo(name: String, address: String, phone: String, footer: String) {
        viewModelScope.launch {
            preferences.updateStoreInfo(name, address, phone, footer)
            val updatedSettings = preferences.settingsFlow.first()
            emitMessage("Profil toko disimpan")
            runCloudPush {
                cloudSync.upsertUserShopProfile(
                    displayName = currentUserName.ifBlank { "Owner Toko" },
                    email = currentUserEmail.ifBlank { null },
                    settings = updatedSettings,
                    isNewProfile = false
                )
            }
        }
    }

    fun updateDefaultTax(enabled: Boolean, rate: Int) {
        viewModelScope.launch {
            preferences.updateTax(enabled, rate)
            val updatedSettings = preferences.settingsFlow.first()
            emitMessage("Pengaturan PPN disimpan")
            runCloudPush {
                cloudSync.upsertUserShopProfile(
                    displayName = currentUserName.ifBlank { "Owner Toko" },
                    email = currentUserEmail.ifBlank { null },
                    settings = updatedSettings,
                    isNewProfile = false
                )
            }
        }
    }

    fun updatePrinter(width: PrinterWidth, name: String, address: String) {
        viewModelScope.launch {
            preferences.updatePrinter(width, name, address)
            emitMessage("Pengaturan printer disimpan")
        }
    }

    fun updatePrinterWidth(width: PrinterWidth) {
        viewModelScope.launch {
            preferences.updatePrinterWidth(width)
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateDarkMode(enabled)
        }
    }

    fun notifyMessage(text: String, isError: Boolean = false) {
        emitMessage(text, isError)
    }

    private fun emitMessage(text: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(PosEvent.Message(text, isError))
        }
    }
}
