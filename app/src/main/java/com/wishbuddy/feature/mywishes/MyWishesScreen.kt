package com.wishbuddy.feature.mywishes

import com.wishbuddy.core.navigation.LocalBarPadding
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Navy
import com.wishbuddy.core.share.ShareSheet
import com.wishbuddy.data.creation.CreationRepository
import com.wishbuddy.data.local.ProjectEntity
import com.wishbuddy.data.local.ProjectType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

enum class WishTab(val label: Int, val matches: (ProjectEntity) -> Boolean) {
    ALL(R.string.all, { true }),
    STICKERS(R.string.nav_stickers, { it.type == ProjectType.STICKER && !it.isDraft }),
    POSTERS(R.string.tab_posters, { it.type == ProjectType.POSTER && !it.isDraft }),
    GIFS(R.string.tab_gifs, { it.type == ProjectType.GIF && !it.isDraft }),
    VIDEOS(R.string.tab_videos, { it.type == ProjectType.VIDEO && !it.isDraft }),
    DRAFTS(R.string.tab_drafts, { it.isDraft }),
    FAVORITES(R.string.tab_favorites, { it.isFavorite }),
}

@HiltViewModel
class MyWishesViewModel @Inject constructor(private val repository: CreationRepository) : ViewModel() {
    val projects = repository.projects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun delete(project: ProjectEntity) = run { repository.delete(project) }

    fun rename(id: Long, title: String) = run { repository.rename(id, title) }

    fun setFavorite(id: Long, favorite: Boolean) = run { repository.setFavorite(id, favorite) }

    fun saveToPhone(path: String, onDone: (Boolean) -> Unit) = run {
        val saved = try {
            repository.saveToGallery(path)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MyWishes", "Cannot export $path", e)
            false
        }
        onDone(saved)
    }

    /** Null when the file is gone. */
    fun shareUri(path: String): Uri? = runCatching { repository.shareUri(path) }
        .onFailure { Log.w("MyWishes", "Cannot share $path", it) }.getOrNull()

    private fun run(action: suspend () -> Unit) {
        viewModelScope.launch { action() }
    }
}

private fun mimeType(path: String) = when (val extension = File(path).extension) {
    "jpg" -> "image/jpeg"
    else -> "image/$extension"
}

private fun Context.shareAll(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    startActivity(Intent.createChooser(send, null))
}

@Composable
fun MyWishesScreen(onEdit: (Long) -> Unit, onCreate: () -> Unit, viewModel: MyWishesViewModel = hiltViewModel()) {
    val loaded by viewModel.projects.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(WishTab.ALL) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val projects = loaded.orEmpty()
    val shown = projects.filter { tab.matches(it) && it.title.contains(query.trim(), ignoreCase = true) }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1780), Color(0xFF5B2FC0), Color(0xFF9A5FE0))))
            .statusBarsPadding()
            .padding(bottom = LocalBarPadding.current),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_wishes), Modifier.weight(1f), fontSize = 24.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
            IconButton({
                searching = !searching
                query = ""
            }) { Icon(painterResource(if (searching) R.drawable.ic_close else R.drawable.ic_search), stringResource(R.string.search), tint = Color.White) }
            val create = stringResource(R.string.create_title)
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFFF4D97)).clickable(onClick = onCreate)
                    .semantics { contentDescription = create },
                contentAlignment = Alignment.Center,
            ) { Text("+", color = Color.White, fontSize = 26.sp) }
        }
        if (searching) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search), color = Color.White) }, singleLine = true,
            )
        }
        LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WishTab.entries) { entry ->
                Text(
                    stringResource(entry.label),
                    Modifier.clip(CircleShape).background(if (tab == entry) Color.White else Color(0x40FFFFFF))
                        .clickable { tab = entry }.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = if (tab == entry) Navy else Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Box(Modifier.weight(1f)) {
            if (loaded != null && shown.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.panda_painter), null, Modifier.size(180.dp))
                    Text(stringResource(if (projects.isEmpty()) R.string.wishes_empty else R.string.no_match), color = Color.White, textAlign = TextAlign.Center)
                }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shown, key = { it.id }) { project ->
                    Box(Modifier.aspectRatio(0.9f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface).clickable { openId = project.id }) {
                        AsyncImage(project.exportPath?.let(::File), project.title, Modifier.fillMaxSize().padding(8.dp))
                        if (project.isFavorite) Text("♥", Modifier.align(Alignment.TopEnd).padding(8.dp), color = Color(0xFFF02D7D), fontSize = 20.sp)
                        if (project.isDraft) {
                            Text(
                                stringResource(R.string.draft),
                                Modifier.align(Alignment.TopStart).padding(8.dp).background(Navy, CircleShape).padding(horizontal = 8.dp),
                                color = Color.White, fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }
        if (shown.size > 1) {
            Button(
                { context.shareAll(shown.mapNotNull { project -> project.exportPath?.let(viewModel::shareUri) }) },
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            ) { Text(stringResource(R.string.share_all)) }
        }
    }

    projects.find { it.id == openId }?.let { project ->
        Details(project, viewModel, onEdit) { openId = null }
    }
}

@Composable
private fun Details(project: ProjectEntity, viewModel: MyWishesViewModel, onEdit: (Long) -> Unit, onClose: () -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val path = project.exportPath

    if (renaming) {
        var title by rememberSaveable { mutableStateOf(project.title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.rename)) },
            text = { OutlinedTextField(title, { title = it.take(60) }, singleLine = true) },
            confirmButton = {
                TextButton({
                    viewModel.rename(project.id, title.trim())
                    renaming = false
                }, enabled = title.isNotBlank()) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ renaming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    } else if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = {
                TextButton({
                    viewModel.delete(project)
                    onClose()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    } else if (sharing && path != null) {
        viewModel.shareUri(path)?.let { ShareSheet(path, it, mimeType(path)) { sharing = false } }
    } else {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(project.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AsyncImage(path?.let(::File), project.title, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(stringResource(R.string.created_on, DateFormat.getDateInstance().format(Date(project.createdAt))), fontSize = 12.sp)
                    Action(R.string.edit) {
                        onClose()
                        onEdit(project.id)
                    }
                    Action(R.string.share) { sharing = true }
                    Action(if (project.isFavorite) R.string.in_favorites else R.string.favorite) { viewModel.setFavorite(project.id, !project.isFavorite) }
                    Action(R.string.rename) { renaming = true }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && path != null) {
                        Action(R.string.save_device) {
                            viewModel.saveToPhone(path) { saved ->
                                Toast.makeText(context, if (saved) R.string.saved else R.string.action_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    Action(R.string.delete) { deleting = true }
                }
            },
            confirmButton = { TextButton(onClose) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun Action(label: Int, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth()) { Text(stringResource(label)) }
}
