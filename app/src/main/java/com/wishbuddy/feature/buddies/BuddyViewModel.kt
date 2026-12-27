package com.wishbuddy.feature.buddies

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wishbuddy.data.buddy.BuddyRepository
import com.wishbuddy.data.creation.CreationRepository
import com.wishbuddy.data.local.BuddyEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BuddyViewModel @Inject constructor(
    private val repository: BuddyRepository,
    private val creations: CreationRepository,
) : ViewModel() {
    /** Null while the database is still being read, so a form never starts from blank by mistake. */
    val buddies = repository.buddies.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val wishTypes = repository.wishTypes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun importPhoto(uri: Uri, onDone: (String) -> Unit, onError: () -> Unit) = run(onError) { onDone(creations.importPhoto(uri)) }

    /** [customType] creates a new wish type and uses it. */
    fun save(buddy: BuddyEntity, customType: String?, onDone: () -> Unit, onError: () -> Unit) = run(onError) {
        val typeId = if (customType == null) buddy.wishTypeId else repository.addWishType(customType)
        repository.save(buddy.copy(wishTypeId = typeId))
        onDone()
    }

    fun delete(buddy: BuddyEntity, onDone: () -> Unit, onError: () -> Unit) = run(onError) {
        repository.delete(buddy)
        onDone()
    }

    private fun run(onError: () -> Unit, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Buddies", "Action failed", e)
                onError()
            }
        }
    }
}
