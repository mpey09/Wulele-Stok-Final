package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.PaymentMethod
import com.example.data.model.StockMovementType
import com.example.data.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

@Database(
    entities = [
        CategoryEntity::class,
        ProductEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        StockMovementEntity::class,
        UserAccountEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WuleleDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun transactionDao(): TransactionDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun userAccountDao(): UserAccountDao

    companion object {
        @Volatile
        private var INSTANCE: WuleleDatabase? = null

        fun getInstance(context: Context): WuleleDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WuleleDatabase::class.java,
                    "wulelestock_pos.db"
                )
                    .addCallback(SeedCallback(context.applicationContext))
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }

    private class SeedCallback(private val context: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val database = getInstance(context)
                seedInitialData(database)
            }
        }
    }
}

private suspend fun seedInitialData(db: WuleleDatabase) {
    if (db.categoryDao().count() > 0) return

    val catLcd = db.categoryDao().insert(CategoryEntity(name = "LCD & Layar", iconKey = "lcd"))
    val catBattery = db.categoryDao().insert(CategoryEntity(name = "Baterai", iconKey = "battery"))
    val catFlex = db.categoryDao().insert(CategoryEntity(name = "Flex & Charger", iconKey = "flex"))
    val catIc = db.categoryDao().insert(CategoryEntity(name = "IC & Mesin", iconKey = "ic"))
    val catAcc = db.categoryDao().insert(CategoryEntity(name = "Alat & Aksesoris", iconKey = "tools"))

    val sampleProducts = listOf(
        ProductEntity(
            name = "LCD Samsung A54",
            sku = "LCD-SAM-A54",
            barcode = "899100100101",
            variant = "OLED Ori",
            categoryId = catLcd,
            costPriceHpp = 420_000,
            sellPrice = 575_000,
            stock = 12,
            minStockAlert = 4,
            imageResName = "img_part_lcd"
        ),
        ProductEntity(
            name = "LCD iPhone 11",
            sku = "LCD-IPH-11",
            barcode = "899100100102",
            variant = "Incell GX",
            categoryId = catLcd,
            costPriceHpp = 235_000,
            sellPrice = 340_000,
            stock = 3,
            minStockAlert = 5,
            imageResName = "img_part_lcd"
        ),
        ProductEntity(
            name = "LCD Redmi Note 11",
            sku = "LCD-XIA-RN11",
            barcode = "899100100103",
            variant = "AMOLED Grade A",
            categoryId = catLcd,
            costPriceHpp = 310_000,
            sellPrice = 445_000,
            stock = 8,
            minStockAlert = 3,
            imageResName = "img_part_lcd"
        ),
        ProductEntity(
            name = "LCD Oppo A16",
            sku = "LCD-OPP-A16",
            barcode = "899100100104",
            variant = "OG Super",
            categoryId = catLcd,
            costPriceHpp = 115_000,
            sellPrice = 185_000,
            stock = 2,
            minStockAlert = 5,
            imageResName = "img_part_lcd"
        ),
        ProductEntity(
            name = "Baterai Redmi Note 10",
            sku = "BAT-XIA-BN59",
            barcode = "899100200201",
            variant = "BN59 5000mAh",
            categoryId = catBattery,
            costPriceHpp = 68_000,
            sellPrice = 120_000,
            stock = 18,
            minStockAlert = 6,
            imageResName = "img_part_battery"
        ),
        ProductEntity(
            name = "Baterai iPhone 12 Pro",
            sku = "BAT-IPH-12P",
            barcode = "899100200202",
            variant = "Zero Cycle 2815mAh",
            categoryId = catBattery,
            costPriceHpp = 145_000,
            sellPrice = 245_000,
            stock = 4,
            minStockAlert = 5,
            imageResName = "img_part_battery"
        ),
        ProductEntity(
            name = "Baterai Samsung A32",
            sku = "BAT-SAM-A32",
            barcode = "899100200203",
            variant = "EB-BA325 Ori",
            categoryId = catBattery,
            costPriceHpp = 75_000,
            sellPrice = 135_000,
            stock = 14,
            minStockAlert = 5,
            imageResName = "img_part_battery"
        ),
        ProductEntity(
            name = "Board Charger Samsung A12",
            sku = "FLX-SAM-A12",
            barcode = "899100300301",
            variant = "USB-C IC Full",
            categoryId = catFlex,
            costPriceHpp = 24_000,
            sellPrice = 55_000,
            stock = 25,
            minStockAlert = 8,
            imageResName = "img_part_flex"
        ),
        ProductEntity(
            name = "Flex Charger Oppo A53",
            sku = "FLX-OPP-A53",
            barcode = "899100300302",
            variant = "Type-C + Mic",
            categoryId = catFlex,
            costPriceHpp = 22_000,
            sellPrice = 50_000,
            stock = 16,
            minStockAlert = 6,
            imageResName = "img_part_flex"
        ),
        ProductEntity(
            name = "Konektor USB-C Universal",
            sku = "FLX-UNI-USBC",
            barcode = "899100300303",
            variant = "16 Pin Pack (5pcs)",
            categoryId = catFlex,
            costPriceHpp = 18_000,
            sellPrice = 40_000,
            stock = 3,
            minStockAlert = 8,
            imageResName = "img_part_flex"
        ),
        ProductEntity(
            name = "IC Power MT6357CRV",
            sku = "IC-MTK-6357",
            barcode = "899100400401",
            variant = "Original New",
            categoryId = catIc,
            costPriceHpp = 32_000,
            sellPrice = 75_000,
            stock = 9,
            minStockAlert = 4,
            imageResName = "img_part_tools"
        ),
        ProductEntity(
            name = "IC Charger PMI632",
            sku = "IC-QLC-632",
            barcode = "899100400402",
            variant = "Code 902-00",
            categoryId = catIc,
            costPriceHpp = 28_000,
            sellPrice = 65_000,
            stock = 11,
            minStockAlert = 4,
            imageResName = "img_part_tools"
        ),
        ProductEntity(
            name = "Tempered Glass Spy",
            sku = "ACC-TG-SPY",
            barcode = "899100500501",
            variant = "Ceramic Anti Intip",
            categoryId = catAcc,
            costPriceHpp = 9_000,
            sellPrice = 25_000,
            stock = 42,
            minStockAlert = 10,
            imageResName = "img_part_tools"
        ),
        ProductEntity(
            name = "Lem LCD T-7000 50ml",
            sku = "ACC-LEM-T7000",
            barcode = "899100500502",
            variant = "Hitam Zhanlida",
            categoryId = catAcc,
            costPriceHpp = 16_000,
            sellPrice = 32_000,
            stock = 15,
            minStockAlert = 5,
            imageResName = "img_part_tools"
        )
    )
    db.productDao().insertAll(sampleProducts)

    // Default accounts: Owner (PIN 1234), Kasir (PIN 0000)
    db.userAccountDao().insertAll(
        listOf(
            UserAccountEntity(
                displayName = "Owner Toko",
                role = UserRole.OWNER.name,
                pinHash = Formatters.hashPin("1234")
            ),
            UserAccountEntity(
                displayName = "Kasir Shift 1",
                role = UserRole.CASHIER.name,
                pinHash = Formatters.hashPin("0000")
            )
        )
    )

    // Seed 7 days of historical transactions so Dashboard KPI & 7-day chart are populated
    val now = Calendar.getInstance()
    val seedDays = listOf(
        // daysAgo, hour, minute, items (idx, qty), method, customer
        SeedTx(6, 10, 15, listOf(0 to 1, 7 to 2), PaymentMethod.TUNAI, ""),
        SeedTx(5, 13, 40, listOf(1 to 2, 12 to 3), PaymentMethod.QRIS, ""),
        SeedTx(4, 11, 20, listOf(2 to 1, 4 to 2, 13 to 1), PaymentMethod.TRANSFER, "Servis Jaya"),
        SeedTx(3, 15, 10, listOf(5 to 1, 1 to 1, 8 to 2), PaymentMethod.TUNAI, ""),
        SeedTx(2, 12, 5, listOf(0 to 2, 10 to 1, 12 to 4), PaymentMethod.DEBIT_KREDIT, ""),
        SeedTx(1, 14, 30, listOf(2 to 1, 6 to 2, 7 to 3), PaymentMethod.QRIS, ""),
        SeedTx(1, 17, 45, listOf(3 to 2, 13 to 2), PaymentMethod.KASBON, "Budi Teknisi"),
        SeedTx(0, 9, 25, listOf(0 to 1, 4 to 1, 12 to 2), PaymentMethod.TUNAI, ""),
        SeedTx(0, 11, 50, listOf(1 to 1, 8 to 2), PaymentMethod.QRIS, "")
    )

    seedDays.forEachIndexed { i, tx ->
        val cal = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -tx.daysAgo)
            set(Calendar.HOUR_OF_DAY, tx.hour)
            set(Calendar.MINUTE, tx.minute)
            set(Calendar.SECOND, 0)
        }
        val ts = cal.timeInMillis
        val pickedItems = tx.items.mapNotNull { (idx, qty) ->
            sampleProducts.getOrNull(idx)?.let { it to qty }
        }
        val subtotal = pickedItems.sumOf { (p, q) -> p.sellPrice * q }
        val totalCost = pickedItems.sumOf { (p, q) -> p.costPriceHpp * q }
        val invoice = "WS-${Formatters.invoiceDatePrefix(ts)}-${(i + 1).toString().padStart(3, '0')}"
        val isKasbon = tx.method == PaymentMethod.KASBON
        val txId = db.transactionDao().insertTransaction(
            TransactionEntity(
                invoiceNumber = invoice,
                timestamp = ts,
                subtotal = subtotal,
                itemDiscountTotal = 0L,
                cartDiscountAmount = 0L,
                taxRatePercent = 0,
                taxAmount = 0L,
                grandTotal = subtotal,
                totalCostHpp = totalCost,
                paymentMethod = tx.method.name,
                paidAmount = if (isKasbon) 0L else subtotal,
                changeAmount = 0L,
                customerName = tx.customer,
                customerPhone = if (isKasbon) "081234567890" else "",
                isDebtSettled = !isKasbon,
                cashierName = "Kasir Shift 1",
                cashierRole = UserRole.CASHIER.name
            )
        )
        db.transactionDao().insertItems(
            pickedItems.mapIndexed { itemIdx, (p, q) ->
                TransactionItemEntity(
                    transactionId = txId,
                    productId = (sampleProducts.indexOf(p) + 1).toLong(),
                    productName = p.name,
                    variant = p.variant,
                    quantity = q,
                    unitCostHpp = p.costPriceHpp,
                    unitSellPrice = p.sellPrice,
                    itemDiscountAmount = 0L,
                    lineTotal = p.sellPrice * q
                )
            }
        )
    }

    db.stockMovementDao().insert(
        StockMovementEntity(
            productId = 1,
            productName = "LCD Samsung A54",
            type = StockMovementType.IN.name,
            quantityChange = 12,
            stockBefore = 0,
            stockAfter = 12,
            note = "Stok awal toko",
            actorName = "Owner Toko"
        )
    )
}

private data class SeedTx(
    val daysAgo: Int,
    val hour: Int,
    val minute: Int,
    val items: List<Pair<Int, Int>>,
    val method: PaymentMethod,
    val customer: String
)
