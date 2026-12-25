package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val DEFAULT_TEMPLATE = stringPreferencesKey("default_template")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DUPLICATA_DEFAULT = booleanPreferencesKey("duplicata_default")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            defaultCurrency = prefs[Keys.DEFAULT_CURRENCY] ?: "CFA",
            defaultTemplate = PdfTemplate.fromKey(prefs[Keys.DEFAULT_TEMPLATE]),
            themeMode = ThemeMode.fromString(prefs[Keys.THEME_MODE]),
            duplicataDefault = prefs[Keys.DUPLICATA_DEFAULT] ?: true,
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
}
