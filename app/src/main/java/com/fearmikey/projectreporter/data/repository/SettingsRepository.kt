package com.fearmikey.projectreporter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.fearmikey.projectreporter.util.ReportPageSize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class AppTheme {
    LIGHT, DARK, SYSTEM;

    companion object {
        /** Follows the phone's light/dark setting until the user picks a theme (was DARK before 1.7). */
        val DEFAULT = SYSTEM

        /** The stored choice, or [DEFAULT] when nothing (or something unknown) is stored. */
        fun fromStored(name: String?): AppTheme = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class ColorSchemeOption {
    INDUSTRIAL, MIDNIGHT, OCEAN, FOREST
}

enum class FlashModeOption {
    OFF, ON, AUTO
}

data class ThemeSettings(
    val appTheme: AppTheme,
    val useDynamicColor: Boolean,
    val amoledMode: Boolean,
    val colorSchemeOption: ColorSchemeOption,
    val defaultFlashMode: FlashModeOption,
    val companyLogoUri: String? = null,
    val logoPrimaryColor: Int? = null,
    val logoSecondaryColor: Int? = null,
    val watermarkTimestamp: Boolean = true,
    val watermarkGps: Boolean = false,
    val watermarkProjectDetails: Boolean = true,
    val highContrast: Boolean = false
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val themeKey = stringPreferencesKey("app_theme")
    private val dynamicColorKey = booleanPreferencesKey("use_dynamic_color")
    private val amoledModeKey = booleanPreferencesKey("amoled_mode")
    private val colorSchemeKey = stringPreferencesKey("color_scheme")
    private val flashModeKey = stringPreferencesKey("default_flash_mode")
    private val companyLogoUriKey = stringPreferencesKey("company_logo_uri")
    private val logoPrimaryColorKey = intPreferencesKey("logo_primary_color")
    private val logoSecondaryColorKey = intPreferencesKey("logo_secondary_color")
    private val watermarkTimestampKey = booleanPreferencesKey("watermark_timestamp")
    private val watermarkGpsKey = booleanPreferencesKey("watermark_gps")
    private val watermarkProjectDetailsKey = booleanPreferencesKey("watermark_project_details")
    private val highContrastKey = booleanPreferencesKey("high_contrast")

    val themeSettings: Flow<ThemeSettings> = context.dataStore.data.map { preferences ->
        val appTheme = AppTheme.fromStored(preferences[themeKey])

        val colorSchemeName = preferences[colorSchemeKey] ?: ColorSchemeOption.INDUSTRIAL.name
        val colorSchemeOption = try {
            ColorSchemeOption.valueOf(colorSchemeName)
        } catch (e: Exception) {
            ColorSchemeOption.INDUSTRIAL
        }

        val flashModeName = preferences[flashModeKey] ?: FlashModeOption.OFF.name
        val flashModeOption = try {
            FlashModeOption.valueOf(flashModeName)
        } catch (e: Exception) {
            FlashModeOption.OFF
        }

        ThemeSettings(
            appTheme = appTheme,
            useDynamicColor = preferences[dynamicColorKey] ?: false,
            amoledMode = preferences[amoledModeKey] ?: false,
            colorSchemeOption = colorSchemeOption,
            defaultFlashMode = flashModeOption,
            companyLogoUri = preferences[companyLogoUriKey],
            logoPrimaryColor = preferences[logoPrimaryColorKey],
            logoSecondaryColor = preferences[logoSecondaryColorKey],
            watermarkTimestamp = preferences[watermarkTimestampKey] ?: true,
            watermarkGps = preferences[watermarkGpsKey] ?: false,
            watermarkProjectDetails = preferences[watermarkProjectDetailsKey] ?: true,
            highContrast = preferences[highContrastKey] ?: false
        )
    }

    val appTheme: Flow<AppTheme> = themeSettings.map { it.appTheme }

    private val reportPageSizeKey = stringPreferencesKey("report_page_size")

    /** Paper size for PDF/Word exports; until the user picks one it follows the device region. */
    val reportPageSize: Flow<ReportPageSize> = context.dataStore.data.map { preferences ->
        ReportPageSize.fromStored(preferences[reportPageSizeKey], ReportPageSize.defaultFor(Locale.getDefault()))
    }

    suspend fun setReportPageSize(size: ReportPageSize) {
        context.dataStore.edit { preferences ->
            preferences[reportPageSizeKey] = size.name
        }
    }

    suspend fun setAppTheme(theme: AppTheme) {
        context.dataStore.edit { preferences ->
            preferences[themeKey] = theme.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[dynamicColorKey] = enabled
        }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[amoledModeKey] = enabled
        }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[highContrastKey] = enabled
        }
    }

    suspend fun setColorScheme(option: ColorSchemeOption) {
        context.dataStore.edit { preferences ->
            preferences[colorSchemeKey] = option.name
        }
    }

    suspend fun setDefaultFlashMode(option: FlashModeOption) {
        context.dataStore.edit { preferences ->
            preferences[flashModeKey] = option.name
        }
    }

    suspend fun setWatermarkTimestamp(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[watermarkTimestampKey] = enabled
        }
    }

    suspend fun setWatermarkGps(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[watermarkGpsKey] = enabled
        }
    }

    suspend fun setWatermarkProjectDetails(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[watermarkProjectDetailsKey] = enabled
        }
    }

    suspend fun setCompanyLogo(uri: String?, primaryColor: Int?, secondaryColor: Int?) {
        context.dataStore.edit { preferences ->
            if (uri != null) {
                preferences[companyLogoUriKey] = uri
            } else {
                preferences.remove(companyLogoUriKey)
            }

            if (primaryColor != null) {
                preferences[logoPrimaryColorKey] = primaryColor
            } else {
                preferences.remove(logoPrimaryColorKey)
            }

            if (secondaryColor != null) {
                preferences[logoSecondaryColorKey] = secondaryColor
            } else {
                preferences.remove(logoSecondaryColorKey)
            }
        }
    }
}
