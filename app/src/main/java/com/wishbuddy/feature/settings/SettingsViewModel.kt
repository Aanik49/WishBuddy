package com.wishbuddy.feature.settings

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wishbuddy.data.local.ProjectDao
import com.wishbuddy.data.repository.AppLanguage
import com.wishbuddy.data.repository.Settings
import com.wishbuddy.data.repository.SettingsRepository
import com.wishbuddy.data.repository.StickerRepository
import com.wishbuddy.data.repository.ThemeChoice
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val stickers: StickerRepository,
    projects: ProjectDao,
) : ViewModel() {
    private val repository = SettingsRepository(context)
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    val madeStickers = projects.observeStickerCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes = _cacheBytes.asStateFlow()

    fun measureCache() {
        viewModelScope.launch { _cacheBytes.value = withContext(Dispatchers.IO) { stickers.cacheBytes() } }
    }

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    /** [onSaved] runs once the choice is stored, so the activity can restart in the new language. */
    fun setLanguage(language: AppLanguage, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.setLanguage(language)
            onSaved()
        }
    }

    fun setProfile(name: String, photo: Uri?, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.setProfile(name, photo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Settings", "Could not save the profile", e)
                onError()
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            stickers.clearCache()
            measureCache()
        }
    }
}
