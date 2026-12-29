package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.CategoryEntity
import com.example.data.local.PosSettings
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.PaymentMethod
import com.example.data.model.StockMovementType
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudShopProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val storeName: String = "",
    val storeAddress: String = "",
    val storePhone: String = "",
    val receiptFooter: String = "",
    val defaultTaxEnabled: Boolean = false,
    val defaultTaxRatePercent: Long = 11L
)

data class CloudSnapshotBundle(
    val profile: CloudShopProfile?,
    val categories: List<CategoryEntity>,
    val products: List<ProductEntity>,
    val transactions: List<TransactionEntity>,
    val transactionItems: List<TransactionItemEntity>,
    val stockMovements: List<StockMovementEntity>
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus login dengan Google sebelum mengakses cloud server.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun mapProduct(doc: DocumentSnapshot): ProductEntity? {
        val localId = doc.getLong("localId") ?: return null
        val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return ProductEntity(
            id = localId,
            name = name,
            sku = doc.getString("sku") ?: "",
            barcode = doc.getString("barcode") ?: "",
            variant = doc.getString("variant") ?: "",
            categoryId = doc.getLong("categoryId") ?: 0L,
            costPriceHpp = doc.getLong("costPriceHpp") ?: 0L,
            sellPrice = doc.getLong("sellPrice") ?: 0L,
            stock = (doc.getLong("stock") ?: 0L).toInt(),
            minStockAlert = (doc.getLong("minStockAlert") ?: 5L).toInt(),
            imageResName = doc.getString("imageResName") ?: "img_part_lcd",
            customImageUri = null,
            isActive = doc.getBoolean("active") ?: true,
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
                ?: System.currentTimeMillis()
        )
    }

    private fun mapCategory(doc: DocumentSnapshot): CategoryEntity? {
        val localId = doc.getLong("localId") ?: return null
        val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return CategoryEntity(
            id = localId,
            name = name,
            iconKey = doc.getString("iconKey") ?: "category"
        )
    }

    private fun mapTransaction(doc: DocumentSnapshot): TransactionEntity? {
        val localId = doc.getLong("localId") ?: return null
        val invoice = doc.getString("invoiceNumber")?.takeIf { it.isNotBlank() } ?: return null
        val rawMethod = doc.getString("paymentMethod") ?: PaymentMethod.TUNAI.name
        val safeMethod = PaymentMethod.entries.firstOrNull { it.name == rawMethod }?.name ?: PaymentMethod.TUNAI.name
        val rawRole = doc.getString("cashierRole") ?: UserRole.CASHIER.name
        val safeRole = UserRole.entries.firstOrNull { it.name == rawRole }?.name ?: UserRole.CASHIER.name
        return TransactionEntity(
            id = localId,
            invoiceNumber = invoice,
            timestamp = doc.getLong("timestampMillis") ?: System.currentTimeMillis(),
            subtotal = doc.getLong("subtotal") ?: 0L,
            itemDiscountTotal = doc.getLong("itemDiscountTotal") ?: 0L,
            cartDiscountAmount = doc.getLong("cartDiscountAmount") ?: 0L,
            taxRatePercent = (doc.getLong("taxRatePercent") ?: 0L).toInt(),
            taxAmount = doc.getLong("taxAmount") ?: 0L,
            grandTotal = doc.getLong("grandTotal") ?: 0L,
            totalCostHpp = doc.getLong("totalCostHpp") ?: 0L,
            paymentMethod = safeMethod,
            paidAmount = doc.getLong("paidAmount") ?: 0L,
            changeAmount = doc.getLong("changeAmount") ?: 0L,
            customerName = doc.getString("customerName") ?: "",
            customerPhone = doc.getString("customerPhone") ?: "",
            isDebtSettled = doc.getBoolean("debtSettled") ?: true,
            cashierName = doc.getString("cashierName") ?: "Kasir",
            cashierRole = safeRole,
            notes = doc.getString("notes") ?: ""
        )
    }

    private fun mapTransactionItem(doc: DocumentSnapshot): TransactionItemEntity? {
        val localId = doc.getLong("localId") ?: return null
        val txLocalId = doc.getLong("transactionLocalId") ?: return null
        val productName = doc.getString("productName")?.takeIf { it.isNotBlank() } ?: return null
        return TransactionItemEntity(
            id = localId,
            transactionId = txLocalId,
            productId = doc.getLong("productId") ?: 0L,
            productName = productName,
            variant = doc.getString("variant") ?: "",
            quantity = (doc.getLong("quantity") ?: 1L).toInt().coerceAtLeast(1),
            unitCostHpp = doc.getLong("unitCostHpp") ?: 0L,
            unitSellPrice = doc.getLong("unitSellPrice") ?: 0L,
            itemDiscountAmount = doc.getLong("itemDiscountAmount") ?: 0L,
            lineTotal = doc.getLong("lineTotal") ?: 0L
        )
    }

    private fun mapStockMovement(doc: DocumentSnapshot): StockMovementEntity? {
        val localId = doc.getLong("localId") ?: return null
        val productName = doc.getString("productName")?.takeIf { it.isNotBlank() } ?: return null
        val rawType = doc.getString("type") ?: StockMovementType.ADJUSTMENT.name
        val safeType = StockMovementType.entries.firstOrNull { it.name == rawType }?.name
            ?: StockMovementType.ADJUSTMENT.name
        return StockMovementEntity(
            id = localId,
            productId = doc.getLong("productId") ?: 0L,
            productName = productName,
            type = safeType,
            quantityChange = (doc.getLong("quantityChange") ?: 0L).toInt(),
            stockBefore = (doc.getLong("stockBefore") ?: 0L).toInt(),
            stockAfter = (doc.getLong("stockAfter") ?: 0L).toInt(),
            note = doc.getString("note") ?: "",
            timestamp = doc.getLong("timestampMillis") ?: System.currentTimeMillis(),
            actorName = doc.getString("actorName") ?: "Owner"
        )
    }

    fun observeCloudProducts(expectedUid: String): Flow<List<ProductEntity>> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "User ID changed" }
        val path = "users/$uid/products"
        emitAll(
            userDoc(uid).collection("products")
                .snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull(::mapProduct) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchCloudBundle(expectedUid: String): Result<CloudSnapshotBundle> {
        val path = "users/$expectedUid"
        return try {
            val uid = requireUserId()
            check(uid == expectedUid) { "User ID changed" }
            val profileSnap = userDoc(uid).get().await()
            val profile = if (profileSnap.exists()) {
                CloudShopProfile(
                    userId = profileSnap.getString("userId") ?: uid,
                    displayName = profileSnap.getString("displayName") ?: "",
                    email = profileSnap.getString("email") ?: "",
                    storeName = profileSnap.getString("storeName") ?: "WuleleStock Cellular",
                    storeAddress = profileSnap.getString("storeAddress") ?: "",
                    storePhone = profileSnap.getString("storePhone") ?: "",
                    receiptFooter = profileSnap.getString("receiptFooter") ?: "",
                    defaultTaxEnabled = profileSnap.getBoolean("defaultTaxEnabled") ?: false,
                    defaultTaxRatePercent = profileSnap.getLong("defaultTaxRatePercent") ?: 11L
                )
            } else null

            if (profile == null) {
                return Result.success(
                    CloudSnapshotBundle(
                        profile = null,
                        categories = emptyList(),
                        products = emptyList(),
                        transactions = emptyList(),
                        transactionItems = emptyList(),
                        stockMovements = emptyList()
                    )
                )
            }

            val cats = userDoc(uid).collection("categories").get().await().documents.mapNotNull(::mapCategory)
            val prods = userDoc(uid).collection("products").get().await().documents.mapNotNull(::mapProduct)
            val txs = userDoc(uid).collection("transactions").get().await().documents.mapNotNull(::mapTransaction)
            val items = userDoc(uid).collection("transactionItems").get().await().documents.mapNotNull(::mapTransactionItem)
            val movs = userDoc(uid).collection("stockMovements").get().await().documents.mapNotNull(::mapStockMovement)

            Result.success(CloudSnapshotBundle(profile, cats, prods, txs, items, movs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserShopProfile(
        displayName: String,
        email: String?,
        settings: PosSettings,
        isNewProfile: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank { "Owner Toko" }.take(100)
            val safeStore = settings.storeName.trim().ifBlank { "WuleleStock Cellular" }.take(120)

            val exists = if (isNewProfile) false else ref.get().await().exists()
            if (!exists) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(200),
                    "storeName" to safeStore,
                    "storeAddress" to settings.storeAddress.take(300),
                    "storePhone" to settings.storePhone.take(40),
                    "receiptFooter" to settings.receiptFooter.take(300),
                    "defaultTaxEnabled" to settings.defaultTaxEnabled,
                    "defaultTaxRatePercent" to settings.defaultTaxRatePercent.coerceIn(0, 25).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updatePayload = mapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to email?.take(200),
                    "storeName" to safeStore,
                    "storeAddress" to settings.storeAddress.take(300),
                    "storePhone" to settings.storePhone.take(40),
                    "receiptFooter" to settings.receiptFooter.take(300),
                    "defaultTaxEnabled" to settings.defaultTaxEnabled,
                    "defaultTaxRatePercent" to settings.defaultTaxRatePercent.coerceIn(0, 25).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCategory(category: CategoryEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("categories").document("c_${category.id}")
            docPath = ref.path
            val exists = ref.get().await().exists()
            if (!exists) {
                ref.set(
                    mapOf(
                        "localId" to category.id,
                        "name" to category.name.take(80).ifBlank { "Kategori" },
                        "iconKey" to category.iconKey.take(40).ifBlank { "category" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to category.name.take(80).ifBlank { "Kategori" },
                        "iconKey" to category.iconKey.take(40).ifBlank { "category" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/c_$categoryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("categories").document("c_$categoryId")
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProduct(product: ProductEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("products").document("p_${product.id}")
            docPath = ref.path
            val exists = ref.get().await().exists()
            val safeStock = product.stock.coerceIn(0, 10_000_000).toLong()
            if (!exists) {
                ref.set(
                    mapOf(
                        "localId" to product.id,
                        "name" to product.name.take(150).ifBlank { "Produk" },
                        "sku" to product.sku.take(80),
                        "barcode" to product.barcode.take(80),
                        "variant" to product.variant.take(100),
                        "categoryId" to product.categoryId.coerceAtLeast(0L),
                        "costPriceHpp" to product.costPriceHpp.coerceIn(0L, 1_000_000_000L),
                        "sellPrice" to product.sellPrice.coerceIn(0L, 1_000_000_000L),
                        "stock" to safeStock,
                        "minStockAlert" to product.minStockAlert.coerceIn(0, 1_000_000).toLong(),
                        "imageResName" to product.imageResName.take(80).ifBlank { "img_part_lcd" },
                        "active" to product.isActive,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to product.name.take(150).ifBlank { "Produk" },
                        "sku" to product.sku.take(80),
                        "barcode" to product.barcode.take(80),
                        "variant" to product.variant.take(100),
                        "categoryId" to product.categoryId.coerceAtLeast(0L),
                        "costPriceHpp" to product.costPriceHpp.coerceIn(0L, 1_000_000_000L),
                        "sellPrice" to product.sellPrice.coerceIn(0L, 1_000_000_000L),
                        "stock" to safeStock,
                        "minStockAlert" to product.minStockAlert.coerceIn(0, 1_000_000).toLong(),
                        "imageResName" to product.imageResName.take(80).ifBlank { "img_part_lcd" },
                        "active" to product.isActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProductStock(productId: Long, newStock: Int): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/p_$productId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("products").document("p_$productId")
            docPath = ref.path
            ref.update(
                mapOf(
                    "stock" to newStock.coerceIn(0, 10_000_000).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushTransactionWithItems(txWithItems: TransactionWithItems): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val tx = txWithItems.transaction
            val txRef = userDoc(uid).collection("transactions").document("t_${tx.id}")
            docPath = txRef.path

            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "localId" to tx.id,
                    "invoiceNumber" to tx.invoiceNumber.take(60),
                    "timestampMillis" to tx.timestamp.coerceAtLeast(1L),
                    "subtotal" to tx.subtotal.coerceAtLeast(0L),
                    "itemDiscountTotal" to tx.itemDiscountTotal.coerceAtLeast(0L),
                    "cartDiscountAmount" to tx.cartDiscountAmount.coerceAtLeast(0L),
                    "taxRatePercent" to tx.taxRatePercent.coerceIn(0, 25).toLong(),
                    "taxAmount" to tx.taxAmount.coerceAtLeast(0L),
                    "grandTotal" to tx.grandTotal.coerceAtLeast(0L),
                    "totalCostHpp" to tx.totalCostHpp.coerceAtLeast(0L),
                    "paymentMethod" to tx.paymentMethod,
                    "paidAmount" to tx.paidAmount.coerceAtLeast(0L),
                    "changeAmount" to tx.changeAmount.coerceAtLeast(0L),
                    "customerName" to tx.customerName.take(120),
                    "customerPhone" to tx.customerPhone.take(40),
                    "debtSettled" to tx.isDebtSettled,
                    "cashierName" to tx.cashierName.take(100).ifBlank { "Kasir" },
                    "cashierRole" to tx.cashierRole,
                    "notes" to tx.notes.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            txWithItems.items.forEach { item ->
                val itemRef = userDoc(uid).collection("transactionItems").document("ti_${item.id}")
                batch.set(
                    itemRef,
                    mapOf(
                        "localId" to item.id,
                        "transactionLocalId" to item.transactionId,
                        "productId" to item.productId.coerceAtLeast(0L),
                        "productName" to item.productName.take(150),
                        "variant" to item.variant.take(100),
                        "quantity" to item.quantity.coerceIn(1, 100_000).toLong(),
                        "unitCostHpp" to item.unitCostHpp.coerceAtLeast(0L),
                        "unitSellPrice" to item.unitSellPrice.coerceAtLeast(0L),
                        "itemDiscountAmount" to item.itemDiscountAmount.coerceAtLeast(0L),
                        "lineTotal" to item.lineTotal.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun settleTransactionDebt(txId: Long, grandTotal: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/t_$txId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("transactions").document("t_$txId")
            docPath = ref.path
            ref.update(
                mapOf(
                    "debtSettled" to true,
                    "paidAmount" to grandTotal.coerceAtLeast(0L),
                    "changeAmount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushStockMovement(movement: StockMovementEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stockMovements"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("stockMovements").document("sm_${movement.id}")
            docPath = ref.path
            ref.set(
                mapOf(
                    "localId" to movement.id,
                    "productId" to movement.productId.coerceAtLeast(0L),
                    "productName" to movement.productName.take(150),
                    "type" to movement.type,
                    "quantityChange" to movement.quantityChange.toLong(),
                    "stockBefore" to movement.stockBefore.coerceAtLeast(0).toLong(),
                    "stockAfter" to movement.stockAfter.coerceAtLeast(0).toLong(),
                    "note" to movement.note.take(300),
                    "timestampMillis" to movement.timestamp.coerceAtLeast(1L),
                    "actorName" to movement.actorName.take(100).ifBlank { "Owner" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushFullLocalSnapshot(
        displayName: String,
        email: String?,
        settings: PosSettings,
        categories: List<CategoryEntity>,
        products: List<ProductEntity>,
        transactions: List<TransactionWithItems>,
        movements: List<StockMovementEntity>
    ): Result<Unit> {
        return try {
            upsertUserShopProfile(displayName, email, settings, isNewProfile = true).getOrThrow()
            categories.forEach { upsertCategory(it).getOrThrow() }
            products.forEach { upsertProduct(it).getOrThrow() }
            transactions.forEach { pushTransactionWithItems(it).getOrThrow() }
            movements.forEach { pushStockMovement(it).getOrThrow() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "unauthenticated"}")
            Result.failure(e)
        }
    }
}
