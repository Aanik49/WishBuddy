package com.wishbuddy.data.repository

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** [tag] is empty when the app follows the phone's language. */
enum class AppLanguage(val tag: String) { SYSTEM(""), ENGLISH("en"), BANGLA("bn") }

/** [name] and [photoPath] are null until the user edits their profile. Light is the default look. */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.LIGHT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val name: String? = null,
    val photoPath: String? = null,
)

private val Context.dataStore by preferencesDataStore("settings")
private val THEME = stringPreferencesKey("theme")
private val LANGUAGE = stringPreferencesKey("language")
private val NAME = stringPreferencesKey("profile_name")
private val PHOTO = stringPreferencesKey("profile_photo")

// Takes a plain Context because the activity needs the language before Hilt is ready.
class SettingsRepository(private val context: Context) {
    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            ThemeChoice.entries.find { it.name == prefs[THEME] } ?: ThemeChoice.LIGHT,
            AppLanguage.entries.find { it.name == prefs[LANGUAGE] } ?: AppLanguage.SYSTEM,
            prefs[NAME],
            prefs[PHOTO],
        )
    }

    suspend fun setTheme(theme: ThemeChoice) {
        context.dataStore.edit { it[THEME] = theme.name }
    }

    /** Copies a picked picture into private storage, because picker access does not last. */
    suspend fun setProfile(name: String, newPhoto: Uri?) {
        val photo = newPhoto?.let { uri ->
            withContext(Dispatchers.IO) {
                // A new file name each time, so image caches never show the old picture.
                val file = File(context.filesDir, "profile_${System.currentTimeMillis()}")
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
                input.use { from -> file.outputStream().use(from::copyTo) }
                context.filesDir.listFiles { old -> old.name.startsWith("profile_") && old != file }?.forEach { it.delete() }
                file.absolutePath
            }
        }
        context.dataStore.edit {
            if (name.isBlank()) it.remove(NAME) else it[NAME] = name.trim()
            if (photo != null) it[PHOTO] = photo
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[LANGUAGE] = language.name }
    }
}
