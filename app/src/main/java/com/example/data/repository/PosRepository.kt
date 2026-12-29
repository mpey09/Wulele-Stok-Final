package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TransactionWithItems
import com.example.data.local.UserAccountEntity
import com.example.data.local.WuleleDatabase
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.StockMovementType
import com.example.data.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

data class CheckoutItemInput(
    val product: ProductEntity,
    val quantity: Int,
    val itemDiscountAmount: Long
)

data class CheckoutRequest(
    val items: List<CheckoutItemInput>,
    val cartDiscountAmount: Long,
    val taxRatePercent: Int,
    val paymentMethod: PaymentMethod,
    val paidAmount: Long,
    val customerName: String,
    val customerPhone: String,
    val notes: String,
    val cashierName: String,
    val cashierRole: UserRole
)

data class DailySalesPoint(
    val label: String,
    val dayStartMillis: Long,
    val totalSales: Long,
    val grossProfit: Long,
    val txCount: Int
)

data class TopProductStat(
    val productName: String,
    val variant: String,
    val totalQty: Int,
    val totalRevenue: Long
)

data class PaymentBreakdownStat(
    val method: PaymentMethod,
    val count: Int,
    val totalAmount: Long
)

data class DashboardReport(
    val period: ReportPeriod,
    val grossSales: Long,
    val totalDiscounts: Long,
    val netSales: Long,
    val totalTax: Long,
    val totalCostHpp: Long,
    val grossProfit: Long,
    val profitMarginPercent: Float,
    val transactionCount: Int,
    val outstandingDebtTotal: Long,
    val outstandingDebtCount: Int,
    val topProducts: List<TopProductStat>,
    val dailySalesLast7Days: List<DailySalesPoint>,
    val paymentBreakdown: List<PaymentBreakdownStat>,
    val bestSellerName: String
)

class PosRepository(private val db: WuleleDatabase) {
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val products: Flow<List<ProductEntity>> = db.productDao().observeActive()
    val lowStockProducts: Flow<List<ProductEntity>> = db.productDao().observeLowStock()
    val transactions: Flow<List<TransactionWithItems>> = db.transactionDao().observeAllWithItems()
    val stockMovements: Flow<List<StockMovementEntity>> = db.stockMovementDao().observeRecent()
    val userAccounts: Flow<List<UserAccountEntity>> = db.userAccountDao().observeAll()

    suspend fun findProductByBarcodeOrSku(code: String): ProductEntity? {
        val clean = code.trim()
        if (clean.isEmpty()) return null
        return db.productDao().findByBarcodeOrSku(clean)
    }

    suspend fun getCategoriesOnce(): List<CategoryEntity> = db.categoryDao().getAllOnce()
    suspend fun getProductsOnce(): List<ProductEntity> = db.productDao().getAllOnce()
    suspend fun getTransactionsOnce(): List<TransactionWithItems> = db.transactionDao().getAllWithItemsOnce()
    suspend fun getMovementsOnce(): List<StockMovementEntity> = db.stockMovementDao().getAllOnce()

    suspend fun applyCloudBundle(
        categories: List<CategoryEntity>,
        products: List<ProductEntity>,
        transactions: List<TransactionEntity>,
        transactionItems: List<TransactionItemEntity>,
        movements: List<StockMovementEntity>
    ) {
        db.withTransaction {
            if (categories.isNotEmpty()) db.categoryDao().insertAll(categories)
            if (products.isNotEmpty()) db.productDao().insertAll(products)
            transactions.forEach { db.transactionDao().insertTransaction(it) }
            if (transactionItems.isNotEmpty()) db.transactionDao().insertItems(transactionItems)
            if (movements.isNotEmpty()) db.stockMovementDao().insertAll(movements)
        }
    }

    suspend fun upsertCloudProducts(products: List<ProductEntity>) {
        if (products.isNotEmpty()) {
            db.productDao().insertAll(products)
        }
    }

    suspend fun saveCategory(category: CategoryEntity): CategoryEntity {
        val id = if (category.id == 0L) {
            db.categoryDao().insert(category)
        } else {
            db.categoryDao().update(category)
            category.id
        }
        return category.copy(id = id)
    }

    suspend fun deleteCategory(categoryId: Long) {
        db.categoryDao().deleteById(categoryId)
    }

    suspend fun saveProduct(product: ProductEntity, actorName: String): Pair<ProductEntity, StockMovementEntity?> {
        return db.withTransaction {
            val isNew = product.id == 0L
            val saved = product.copy(updatedAt = System.currentTimeMillis())
            val id = db.productDao().insert(saved)
            val savedProduct = saved.copy(id = id)
            val mov = if (isNew && product.stock > 0) {
                val movement = StockMovementEntity(
                    productId = id,
                    productName = product.name,
                    type = StockMovementType.IN.name,
                    quantityChange = product.stock,
                    stockBefore = 0,
                    stockAfter = product.stock,
                    note = "Stok awal produk baru",
                    actorName = actorName
                )
                val movId = db.stockMovementDao().insert(movement)
                movement.copy(id = movId)
            } else null
            savedProduct to mov
        }
    }

    suspend fun deleteProduct(productId: Long): ProductEntity? {
        db.productDao().softDelete(productId)
        return db.productDao().getById(productId)
    }

    suspend fun adjustStock(
        productId: Long,
        type: StockMovementType,
        quantityDelta: Int,
        note: String,
        actorName: String
    ): Result<Pair<ProductEntity, StockMovementEntity>> = runCatching {
        db.withTransaction {
            val product = db.productDao().getById(productId)
                ?: throw IllegalStateException("Produk tidak ditemukan")
            val signedDelta = when (type) {
                StockMovementType.IN -> kotlin.math.abs(quantityDelta)
                StockMovementType.OUT -> -kotlin.math.abs(quantityDelta)
                StockMovementType.ADJUSTMENT -> quantityDelta
                StockMovementType.SALE -> -kotlin.math.abs(quantityDelta)
            }
            val after = (product.stock + signedDelta).coerceAtLeast(0)
            val actualDelta = after - product.stock
            val now = System.currentTimeMillis()
            db.productDao().updateStock(productId, after, now)
            val mov = StockMovementEntity(
                productId = productId,
                productName = product.name,
                type = type.name,
                quantityChange = actualDelta,
                stockBefore = product.stock,
                stockAfter = after,
                note = note.ifBlank { type.label },
                timestamp = now,
                actorName = actorName
            )
            val movId = db.stockMovementDao().insert(mov)
            product.copy(stock = after, updatedAt = now) to mov.copy(id = movId)
        }
    }

    data class CheckoutOutcome(
        val receipt: TransactionWithItems,
        val updatedProducts: List<ProductEntity>,
        val stockMovements: List<StockMovementEntity>
    )

    suspend fun checkout(request: CheckoutRequest): Result<CheckoutOutcome> = runCatching {
        require(request.items.isNotEmpty()) { "Keranjang masih kosong" }
        val now = System.currentTimeMillis()
        val startOfDay = Formatters.startOfDay(now)

        db.withTransaction {
            // Re-validate stocks atomically inside transaction
            request.items.forEach { item ->
                val fresh = db.productDao().getById(item.product.id)
                    ?: throw IllegalStateException("${item.product.name} tidak tersedia")
                if (fresh.stock < item.quantity) {
                    throw IllegalStateException("Stok ${fresh.name} tersisa ${fresh.stock}")
                }
            }

            val subtotal = request.items.sumOf { it.product.sellPrice * it.quantity }
            val itemDiscountTotal = request.items.sumOf { it.itemDiscountAmount.coerceAtLeast(0L) }
            val afterItemDisc = (subtotal - itemDiscountTotal).coerceAtLeast(0L)
            val safeCartDisc = request.cartDiscountAmount.coerceIn(0L, afterItemDisc)
            val taxable = (afterItemDisc - safeCartDisc).coerceAtLeast(0L)
            val taxAmount = if (request.taxRatePercent > 0) {
                (taxable * request.taxRatePercent) / 100L
            } else {
                0L
            }
            val grandTotal = taxable + taxAmount
            val totalCostHpp = request.items.sumOf { it.product.costPriceHpp * it.quantity }
            val isKasbon = request.paymentMethod == PaymentMethod.KASBON
            val paid = if (isKasbon) 0L else request.paidAmount.coerceAtLeast(grandTotal)
            val change = if (isKasbon) 0L else (paid - grandTotal).coerceAtLeast(0L)

            val todaySeq = db.transactionDao().countSince(startOfDay) + 1
            val invoiceNumber = "WS-${Formatters.invoiceDatePrefix(now)}-${todaySeq.toString().padStart(3, '0')}"

            val txEntity = TransactionEntity(
                invoiceNumber = invoiceNumber,
                timestamp = now,
                subtotal = subtotal,
                itemDiscountTotal = itemDiscountTotal,
                cartDiscountAmount = safeCartDisc,
                taxRatePercent = request.taxRatePercent,
                taxAmount = taxAmount,
                grandTotal = grandTotal,
                totalCostHpp = totalCostHpp,
                paymentMethod = request.paymentMethod.name,
                paidAmount = paid,
                changeAmount = change,
                customerName = request.customerName.trim(),
                customerPhone = request.customerPhone.trim(),
                isDebtSettled = !isKasbon,
                cashierName = request.cashierName,
                cashierRole = request.cashierRole.name,
                notes = request.notes.trim()
            )
            val txId = db.transactionDao().insertTransaction(txEntity)

            val txItems = request.items.map { input ->
                val rawLine = input.product.sellPrice * input.quantity
                val safeDisc = input.itemDiscountAmount.coerceIn(0L, rawLine)
                TransactionItemEntity(
                    transactionId = txId,
                    productId = input.product.id,
                    productName = input.product.name,
                    variant = input.product.variant,
                    quantity = input.quantity,
                    unitCostHpp = input.product.costPriceHpp,
                    unitSellPrice = input.product.sellPrice,
                    itemDiscountAmount = safeDisc,
                    lineTotal = rawLine - safeDisc
                )
            }
            db.transactionDao().insertItems(txItems)

            val updatedProducts = mutableListOf<ProductEntity>()
            val createdMovements = mutableListOf<StockMovementEntity>()

            // Deduct stock and record stock movement
            request.items.forEach { input ->
                val fresh = db.productDao().getById(input.product.id)!!
                val newStock = (fresh.stock - input.quantity).coerceAtLeast(0)
                db.productDao().updateStock(fresh.id, newStock, now)
                updatedProducts.add(fresh.copy(stock = newStock, updatedAt = now))
                val mov = StockMovementEntity(
                    productId = fresh.id,
                    productName = fresh.name,
                    type = StockMovementType.SALE.name,
                    quantityChange = -input.quantity,
                    stockBefore = fresh.stock,
                    stockAfter = newStock,
                    note = "Penjualan $invoiceNumber",
                    timestamp = now,
                    actorName = request.cashierName
                )
                val movId = db.stockMovementDao().insert(mov)
                createdMovements.add(mov.copy(id = movId))
            }

            val fullReceipt = db.transactionDao().getByIdWithItems(txId)
                ?: TransactionWithItems(txEntity.copy(id = txId), txItems)
            CheckoutOutcome(fullReceipt, updatedProducts, createdMovements)
        }
    }

    suspend fun markDebtSettled(transactionId: Long): Long? {
        val tx = db.transactionDao().getByIdWithItems(transactionId)?.transaction ?: return null
        db.transactionDao().markDebtSettled(transactionId)
        return tx.grandTotal
    }

    suspend fun verifyPin(role: UserRole, pin: String): UserAccountEntity? {
        val account = db.userAccountDao().getByRole(role.name) ?: return null
        return if (account.pinHash == Formatters.hashPin(pin)) account else null
    }

    suspend fun updateUserCredentials(account: UserAccountEntity, newName: String, newPin: String?) {
        val updatedHash = if (!newPin.isNullOrBlank()) Formatters.hashPin(newPin) else account.pinHash
        db.userAccountDao().updateCredentials(account.id, newName.ifBlank { account.displayName }, updatedHash)
    }

    fun buildReport(allTransactions: List<TransactionWithItems>, period: ReportPeriod): DashboardReport {
        val now = System.currentTimeMillis()
        val cutoff = period.days?.let { days ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = Formatters.startOfDay(now)
                add(Calendar.DAY_OF_YEAR, -(days - 1))
            }
            cal.timeInMillis
        }

        val filtered = if (cutoff != null) {
            allTransactions.filter { it.transaction.timestamp >= cutoff }
        } else {
            allTransactions
        }

        val grossSales = filtered.sumOf { it.transaction.subtotal }
        val totalDiscounts = filtered.sumOf { it.transaction.itemDiscountTotal + it.transaction.cartDiscountAmount }
        val netSales = (grossSales - totalDiscounts).coerceAtLeast(0L)
        val totalTax = filtered.sumOf { it.transaction.taxAmount }
        val totalCostHpp = filtered.sumOf { it.transaction.totalCostHpp }
        val grossProfit = netSales - totalCostHpp
        val margin = if (netSales > 0) (grossProfit.toFloat() / netSales.toFloat()) * 100f else 0f

        val unpaidDebts = allTransactions.filter {
            it.transaction.paymentMethod == PaymentMethod.KASBON.name && !it.transaction.isDebtSettled
        }

        val productAgg = mutableMapOf<String, TopProductStat>()
        filtered.forEach { tx ->
            tx.items.forEach { item ->
                val key = "${item.productName}|${item.variant}"
                val prev = productAgg[key]
                productAgg[key] = TopProductStat(
                    productName = item.productName,
                    variant = item.variant,
                    totalQty = (prev?.totalQty ?: 0) + item.quantity,
                    totalRevenue = (prev?.totalRevenue ?: 0L) + item.lineTotal
                )
            }
        }
        val topProducts = productAgg.values.sortedByDescending { it.totalQty }.take(6)

        val paymentBreakdown = PaymentMethod.entries.mapNotNull { method ->
            val matching = filtered.filter { it.transaction.paymentMethod == method.name }
            if (matching.isEmpty()) null else PaymentBreakdownStat(
                method = method,
                count = matching.size,
                totalAmount = matching.sumOf { it.transaction.grandTotal }
            )
        }.sortedByDescending { it.totalAmount }

        // Always compute 7-day trend from allTransactions
        val last7Days = (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = Formatters.startOfDay(now)
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val dayStart = cal.timeInMillis
            val dayEnd = dayStart + 86_400_000L
            val dayTx = allTransactions.filter { it.transaction.timestamp in dayStart until dayEnd }
            DailySalesPoint(
                label = Formatters.dayShort(dayStart),
                dayStartMillis = dayStart,
                totalSales = dayTx.sumOf { it.transaction.grandTotal },
                grossProfit = dayTx.sumOf { it.transaction.grossProfit },
                txCount = dayTx.size
            )
        }

        return DashboardReport(
            period = period,
            grossSales = grossSales,
            totalDiscounts = totalDiscounts,
            netSales = netSales,
            totalTax = totalTax,
            totalCostHpp = totalCostHpp,
            grossProfit = grossProfit,
            profitMarginPercent = margin,
            transactionCount = filtered.size,
            outstandingDebtTotal = unpaidDebts.sumOf { it.transaction.grandTotal },
            outstandingDebtCount = unpaidDebts.size,
            topProducts = topProducts,
            dailySalesLast7Days = last7Days,
            paymentBreakdown = paymentBreakdown,
            bestSellerName = topProducts.firstOrNull()?.productName ?: "-"
        )
    }
}
