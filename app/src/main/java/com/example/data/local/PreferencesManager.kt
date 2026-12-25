package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.PdfTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ticket_settings")

enum class ThemeMode(val labelFr: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre");

    companion object {
        fun fromString(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

data class UserSettings(
    val defaultCurrency: String = "CFA",
    val defaultTemplate: PdfTemplate = PdfTemplate.A4_50,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val duplicataDefault: Boolean = true,
    val showPdfBrandFooter: Boolean = true,
    val lowStockThreshold: Int = 20,
    val lastBackupAt: Long = 0L,
    val licenseAccepted: Boolean = false,
    val licenseReviewPending: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
) {
    val isPinEnabled: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val DEFAULT_TEMPLATE = stringPreferencesKey("default_template")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DUPLICATA_DEFAULT = booleanPreferencesKey("duplicata_default")
        val SHOW_PDF_BRAND_FOOTER = booleanPreferencesKey("show_pdf_brand_footer")
        val LOW_STOCK_THRESHOLD = intPreferencesKey("low_stock_threshold")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LICENSE_ACCEPTED = booleanPreferencesKey("license_accepted")
        val LICENSE_REVIEW_PENDING = booleanPreferencesKey("license_review_pending")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            defaultCurrency = prefs[Keys.DEFAULT_CURRENCY] ?: "CFA",
            defaultTemplate = PdfTemplate.fromKey(prefs[Keys.DEFAULT_TEMPLATE]),
            themeMode = ThemeMode.fromString(prefs[Keys.THEME_MODE]),
            duplicataDefault = prefs[Keys.DUPLICATA_DEFAULT] ?: true,
            showPdfBrandFooter = prefs[Keys.SHOW_PDF_BRAND_FOOTER] ?: true,
            lowStockThreshold = (prefs[Keys.LOW_STOCK_THRESHOLD] ?: 20).coerceIn(1, 5000),
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            licenseAccepted = prefs[Keys.LICENSE_ACCEPTED] ?: false,
            licenseReviewPending = prefs[Keys.LICENSE_REVIEW_PENDING] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
        )
    }

    suspend fun setDefaultCurrency(currency: String) {
        val clean = currency.trim().uppercase().ifEmpty { "CFA" }
        context.dataStore.edit { it[Keys.DEFAULT_CURRENCY] = clean }
    }

    suspend fun setDefaultTemplate(template: PdfTemplate) {
        context.dataStore.edit { it[Keys.DEFAULT_TEMPLATE] = template.key }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDuplicataDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DUPLICATA_DEFAULT] = enabled }
    }

    suspend fun setShowPdfBrandFooter(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_PDF_BRAND_FOOTER] = enabled }
    }

    suspend fun setLowStockThreshold(threshold: Int) {
        context.dataStore.edit { it[Keys.LOW_STOCK_THRESHOLD] = threshold.coerceIn(1, 5000) }
    }

    suspend fun setLastBackupAt(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_AT] = timestampMillis }
    }

    suspend fun setLicenseAccepted(accepted: Boolean) {
        context.dataStore.edit {
            it[Keys.LICENSE_ACCEPTED] = accepted
            if (accepted) it[Keys.LICENSE_REVIEW_PENDING] = false
        }
    }

    suspend fun setLicenseReviewPending(pending: Boolean) {
        context.dataStore.edit { it[Keys.LICENSE_REVIEW_PENDING] = pending }
    }

    suspend fun setPinCredentials(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
        }
    }

    suspend fun clearPinCredentials() {
        context.dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }
}
