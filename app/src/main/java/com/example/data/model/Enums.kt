package com.example.data.model

enum class UserRole(val label: String) {
    OWNER("Owner"),
    CASHIER("Kasir")
}

enum class PaymentMethod(val label: String, val shortLabel: String) {
    TUNAI("Tunai", "Tunai"),
    QRIS("QRIS", "QRIS"),
    DEBIT_KREDIT("Debit / Kredit", "Kartu"),
    TRANSFER("Transfer Bank", "Transfer"),
    KASBON("Kasbon / Piutang", "Kasbon")
}

enum class StockMovementType(val label: String) {
    IN("Stok Masuk"),
    OUT("Stok Keluar"),
    SALE("Penjualan"),
    ADJUSTMENT("Penyesuaian")
}

enum class PrinterWidth(val label: String, val charWidth: Int) {
    MM_58("58 mm", 32),
    MM_80("80 mm", 48)
}

enum class AppDestination(val label: String) {
    POS("Kasir"),
    INVENTORY("Inventaris"),
    REPORTS("Laporan"),
    HISTORY("Riwayat"),
    SETTINGS("Pengaturan")
}

enum class ReportPeriod(val label: String, val days: Int?) {
    TODAY("Hari Ini", 1),
    LAST_7_DAYS("7 Hari", 7),
    LAST_30_DAYS("30 Hari", 30),
    ALL("Semua", null)
}

enum class DiscountType(val label: String) {
    AMOUNT("Rp"),
    PERCENT("%")
}
