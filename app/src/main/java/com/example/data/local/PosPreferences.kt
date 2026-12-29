package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PrinterWidth
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.posDataStore: DataStore<Preferences> by preferencesDataStore(name = "wulelestock_prefs")

data class PosSettings(
    val storeName: String = "WuleleStock Cellular",
    val storeAddress: String = "Jl. Merdeka No. 48, Pusat Spare Part HP",
    val storePhone: String = "0812-3456-7890",
    val receiptFooter: String = "Garansi tes 7 hari. Terima kasih atas kunjungan Anda!",
    val defaultTaxEnabled: Boolean = false,
    val defaultTaxRatePercent: Int = 11,
    val printerWidth: PrinterWidth = PrinterWidth.MM_58,
    val savedPrinterName: String = "",
    val savedPrinterAddress: String = "",
    val activeRole: UserRole = UserRole.OWNER,
    val darkMode: Boolean = false
)

class PosPreferences(private val context: Context) {
    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val STORE_ADDRESS = stringPreferencesKey("store_address")
        val STORE_PHONE = stringPreferencesKey("store_phone")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val TAX_ENABLED = booleanPreferencesKey("tax_enabled")
        val TAX_RATE = intPreferencesKey("tax_rate")
        val PRINTER_WIDTH = stringPreferencesKey("printer_width")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
    }

    val settingsFlow: Flow<PosSettings> = context.posDataStore.data.map { prefs ->
        val widthName = prefs[Keys.PRINTER_WIDTH] ?: PrinterWidth.MM_58.name
        val roleName = prefs[Keys.ACTIVE_ROLE] ?: UserRole.OWNER.name
        PosSettings(
            storeName = prefs[Keys.STORE_NAME] ?: "WuleleStock Cellular",
            storeAddress = prefs[Keys.STORE_ADDRESS] ?: "Jl. Merdeka No. 48, Pusat Spare Part HP",
            storePhone = prefs[Keys.STORE_PHONE] ?: "0812-3456-7890",
            receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: "Garansi tes 7 hari. Terima kasih atas kunjungan Anda!",
            defaultTaxEnabled = prefs[Keys.TAX_ENABLED] ?: false,
            defaultTaxRatePercent = prefs[Keys.TAX_RATE] ?: 11,
            printerWidth = runCatching { PrinterWidth.valueOf(widthName) }.getOrDefault(PrinterWidth.MM_58),
            savedPrinterName = prefs[Keys.PRINTER_NAME] ?: "",
            savedPrinterAddress = prefs[Keys.PRINTER_ADDRESS] ?: "",
            activeRole = runCatching { UserRole.valueOf(roleName) }.getOrDefault(UserRole.OWNER),
            darkMode = prefs[Keys.DARK_MODE] ?: false
        )
    }

    suspend fun updateStoreInfo(name: String, address: String, phone: String, footer: String) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = name.ifBlank { "WuleleStock Cellular" }
            prefs[Keys.STORE_ADDRESS] = address
            prefs[Keys.STORE_PHONE] = phone
            prefs[Keys.RECEIPT_FOOTER] = footer
        }
    }

    suspend fun updateTax(enabled: Boolean, ratePercent: Int) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.TAX_ENABLED] = enabled
            prefs[Keys.TAX_RATE] = ratePercent.coerceIn(0, 25)
        }
    }

    suspend fun updatePrinter(width: PrinterWidth, name: String, address: String) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.PRINTER_WIDTH] = width.name
            prefs[Keys.PRINTER_NAME] = name
            prefs[Keys.PRINTER_ADDRESS] = address
        }
    }

    suspend fun updatePrinterWidth(width: PrinterWidth) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.PRINTER_WIDTH] = width.name
        }
    }

    suspend fun updateActiveRole(role: UserRole) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROLE] = role.name
        }
    }

    suspend fun updateDarkMode(enabled: Boolean) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }
}
