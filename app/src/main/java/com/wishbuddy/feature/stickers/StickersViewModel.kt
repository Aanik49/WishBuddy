package com.wishbuddy.feature.stickers

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wishbuddy.data.repository.Sticker
import com.wishbuddy.data.repository.StickerFilter
import com.wishbuddy.data.repository.StickerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StickersViewModel @Inject constructor(private val repository: StickerRepository) : ViewModel() {
    val stickers = repository.stickers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filter = MutableStateFlow(StickerFilter())
    val filter = _filter.asStateFlow()

    fun setFilter(filter: StickerFilter) = _filter.update { filter }

    fun toggleFavorite(sticker: Sticker) {
        viewModelScope.launch { repository.setFavorite(sticker.id, !sticker.isFavorite) }
    }

    fun share(sticker: Sticker, onReady: (Uri) -> Unit, onError: () -> Unit) =
        attempt(sticker, onError) { onReady(repository.shareUri(sticker)) }

    fun saveToGallery(sticker: Sticker, onDone: () -> Unit, onError: () -> Unit) =
        attempt(sticker, onError) {
            repository.saveToGallery(sticker)
            onDone()
        }

    fun saveTo(sticker: Sticker, target: Uri, onDone: () -> Unit, onError: () -> Unit) =
        attempt(sticker, onError) {
            repository.write(sticker, target)
            onDone()
        }

    private fun attempt(sticker: Sticker, onError: () -> Unit, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                repository.markUsed(sticker.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // File, provider and receiving-app failures all end the same way for the user.
                Log.w("Stickers", "Action failed for ${sticker.id}", e)
                onError()
            }
        }
    }
}
