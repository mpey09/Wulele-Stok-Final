package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "category"
)

@Entity(
    tableName = "products",
    indices = [Index(value = ["categoryId"]), Index(value = ["barcode"])]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sku: String,
    val barcode: String,
    val variant: String = "",
    val categoryId: Long,
    val costPriceHpp: Long,
    val sellPrice: Long,
    val stock: Int,
    val minStockAlert: Int = 5,
    val imageResName: String = "img_part_lcd",
    val customImageUri: String? = null,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isLowStock: Boolean get() = stock <= minStockAlert
    val profitPerUnit: Long get() = sellPrice - costPriceHpp
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val timestamp: Long,
    val subtotal: Long,
    val itemDiscountTotal: Long,
    val cartDiscountAmount: Long,
    val taxRatePercent: Int,
    val taxAmount: Long,
    val grandTotal: Long,
    val totalCostHpp: Long,
    val paymentMethod: String,
    val paidAmount: Long,
    val changeAmount: Long,
    val customerName: String = "",
    val customerPhone: String = "",
    val isDebtSettled: Boolean = true,
    val cashierName: String,
    val cashierRole: String,
    val notes: String = ""
) {
    val grossProfit: Long get() = (subtotal - itemDiscountTotal - cartDiscountAmount) - totalCostHpp
}

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["transactionId"]), Index(value = ["productId"])]
)
data class TransactionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val productId: Long,
    val productName: String,
    val variant: String,
    val quantity: Int,
    val unitCostHpp: Long,
    val unitSellPrice: Long,
    val itemDiscountAmount: Long,
    val lineTotal: Long
)

@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["productId"]), Index(value = ["timestamp"])]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val type: String,
    val quantityChange: Int,
    val stockBefore: Int,
    val stockAfter: Int,
    val note: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actorName: String
)

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val role: String,
    val pinHash: String,
    val isActive: Boolean = true
)
