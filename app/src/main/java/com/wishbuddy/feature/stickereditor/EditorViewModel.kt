package com.wishbuddy.feature.stickereditor

import kotlinx.coroutines.Job
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wishbuddy.data.buddy.BuddyRepository
import com.wishbuddy.data.creation.CreationRepository
import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.ExportFormat
import com.wishbuddy.data.creation.History
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType
import com.wishbuddy.data.repository.StickerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repository: CreationRepository,
    stickerRepository: StickerRepository,
    buddyRepository: BuddyRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val renderer get() = repository.renderer
    val stickers = stickerRepository.stickers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Which template list to offer before a design exists. */
    val poster = saved.get<String>("poster") == "true"

    /** "gif" or "video" when the editor was opened to animate. */
    val motion = saved.get<String>("motion")?.takeIf { it == "gif" || it == "video" }

    /** 0 to 1 while a clip is being encoded. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var exported by mutableStateOf<String?>(null)
    private var exporting: Job? = null

    /** Set when the editor was opened for a buddy. */
    val buddyId = saved.get<String>("buddy")?.toLongOrNull() ?: 0L
    val buddy = buddyRepository.buddies.map { list -> list.find { it.entity.id == buddyId } }

    var design by mutableStateOf(Design())
        private set
    var history by mutableStateOf(History<Design>())
        private set
    var selectedId by mutableStateOf<Long?>(null)

    /** False until a template is chosen or a saved project has loaded. */
    var started by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set

    private var projectId = saved.get<String>("projectId")?.toLongOrNull() ?: 0L

    val selected: Layer? get() = design.layers.find { it.id == selectedId }

    init {
        // The draft survives Android killing the app in the background.
        val draft = saved.get<String>(DRAFT)
        if (draft != null) {
            design = Design.fromJson(draft)
            started = true
        } else if (projectId != 0L) {
            viewModelScope.launch {
                repository.load(projectId)?.let { design = Design.fromJson(it.dataJson) }
                started = true
            }
        }
    }

    fun start(template: Design) {
        design = template
        saved[DRAFT] = template.toJson()
        started = true
    }

    /** Remembers the current state so the next [show] calls can be undone as one step. */
    fun checkpoint() {
        history = history.record(design)
    }

    fun show(next: Design) {
        design = next
        saved[DRAFT] = next.toJson()
    }

    fun change(next: Design) {
        checkpoint()
        show(next)
    }

    fun add(type: LayerType, content: String, size: Float) {
        change(design.add(Layer(0, type, content, size = size)))
        selectedId = design.layers.last().id
    }

    fun update(edit: (Layer) -> Layer) {
        selected?.let { change(design.replace(edit(it))) }
    }

    fun undo() {
        history.undo(design)?.let { (past, state) ->
            history = past
            show(state)
        }
    }

    fun redo() {
        history.redo(design)?.let { (past, state) ->
            history = past
            show(state)
        }
    }

    fun addPhoto(uri: Uri, onError: () -> Unit) = run(onError) {
        add(LayerType.PHOTO, repository.importPhoto(uri), 0.7f)
    }

    /** Saves to My Wishes, then hands over the exported file's path. */
    fun save(format: ExportFormat, onError: () -> Unit, draft: Boolean = false, onSaved: suspend (String) -> Unit) = run(onError) {
        projectId = repository.save(projectId, title, design, format, draft)
        saved["projectId"] = projectId.toString()
        repository.load(projectId)?.exportPath?.let { onSaved(it) }
    }

    fun shareUri(path: String) = repository.shareUri(path)

    fun thumbnail(path: String) = repository.thumbnail(path)

    private val title get() = design.layers.firstOrNull { it.type == LayerType.TEXT }?.content?.lineSequence()?.first() ?: "Wish"

    fun export(onError: () -> Unit) {
        progress = 0f
        exporting = run(onError) {
            try {
                keep(repository.saveMotion(projectId, title, design, draft = false) { progress = it })
            } finally {
                progress = null
            }
        }
    }

    fun cancelExport() {
        exporting?.cancel()
    }

    fun saveDraft(onError: () -> Unit, onSaved: () -> Unit) {
        run(onError) {
            projectId = repository.saveMotion(projectId, title, design, draft = true) {}.first
            saved["projectId"] = projectId.toString()
            onSaved()
        }
    }

    private fun keep(result: Pair<Long, String>) {
        projectId = result.first
        saved["projectId"] = projectId.toString()
        exported = result.second
    }

    fun saveExported(path: String, onError: () -> Unit, onDone: () -> Unit) {
        run(onError) {
            repository.saveToGallery(path)
            onDone()
        }
    }

    suspend fun saveToGallery(path: String) = repository.saveToGallery(path)

    private fun run(onError: () -> Unit, action: suspend () -> Unit): Job? {
        if (busy) return null
        busy = true
        return viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Editor", "Action failed", e)
                onError()
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        const val DRAFT = "draft"
    }
}
