package com.wishbuddy.feature.mywishes

import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.semantics.Role
import com.wishbuddy.core.designsystem.Category
import com.wishbuddy.data.repository.Sticker
import androidx.compose.foundation.layout.height
import androidx.compose.ui.viewinterop.AndroidView
import com.wishbuddy.data.creation.mimeType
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

private fun Context.shareAll(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    startActivity(Intent.createChooser(send, null))
}

private enum class Page { OVERVIEW, MY_STICKERS, ALL }

/** A sticker mood on the mock, backed by a real sticker category. */
private class Mood(val label: Int, val art: Int, val category: Category)

private val moods = listOf(
    Mood(R.string.cat_love, R.drawable.mood_love, Category.LOVE),
    Mood(R.string.mood_celebrate, R.drawable.mood_celebrate, Category.CONGRATULATIONS),
    Mood(R.string.mood_cool, R.drawable.mood_cool, Category.FUNNY),
    Mood(R.string.mood_sleepy, R.drawable.mood_sleepy, Category.GOOD_NIGHT),
    Mood(R.string.mood_hug, R.drawable.mood_hug, Category.FRIENDSHIP),
    Mood(R.string.mood_winner, R.drawable.mood_winner, Category.MOTIVATION),
)

private val Card = Color(0xFF2B1D88)
private val CardEdge = Color(0xFF4C35B8)
private val Accent = Color(0xFF6431F4)
private val Soft = Color(0xFFB8AAF5)

@Composable
fun MyWishesScreen(
    stickers: List<Sticker>,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onCreate: () -> Unit,
    onCategory: (String?) -> Unit,
    viewModel: MyWishesViewModel = hiltViewModel(),
) {
    val loaded by viewModel.projects.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var tab by rememberSaveable { mutableStateOf(WishTab.ALL) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projects = loaded.orEmpty()
    val back = {
        when {
            searching -> {
                searching = false
                query = ""
            }
            page != Page.OVERVIEW -> page = Page.OVERVIEW
            else -> onBack()
        }
    }
    BackHandler(searching || page != Page.OVERVIEW) { back() }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF160F66), Color(0xFF1C1272), Color(0xFF150E5C))))
            .statusBarsPadding()
            .padding(bottom = LocalBarPadding.current),
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Color.White) }
            Text(stringResource(R.string.nav_wishes), Modifier.weight(1f), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            IconButton({
                searching = !searching
                query = ""
            }) { Icon(painterResource(if (searching) R.drawable.ic_close else R.drawable.ic_search), stringResource(R.string.search), tint = Color.White) }
        }
        if (searching) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search), color = Soft) }, singleLine = true, shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Soft, unfocusedBorderColor = CardEdge, cursorColor = Color.White),
            )
        }
        when {
            searching || page == Page.ALL -> {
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
                val shown = projects.filter { tab.matches(it) && it.title.contains(query.trim(), ignoreCase = true) }
                Creations(shown, if (projects.isEmpty()) R.string.wishes_empty else R.string.no_match, loaded != null, viewModel, Modifier.weight(1f)) { openId = it }
            }
            else -> Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Banner()
                Toggle(page) { page = it }
                if (page == Page.OVERVIEW) {
                    Section(R.drawable.ic_wishes_filled, R.string.nav_wishes, { page = Page.ALL }) {
                        if (loaded != null) Wishes(projects, onCreate) { openId = it }
                    }
                    Section(R.drawable.ic_stickers, R.string.my_stickers, { onCategory(null) }) {
                        moods.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { mood ->
                                    val count = stickers.count { it.category == mood.category.key }
                                    MoodTile(mood, count, Modifier.weight(1f)) { onCategory(mood.category.key) }
                                }
                            }
                        }
                    }
                } else {
                    val mine = projects.filter(WishTab.STICKERS.matches)
                    Section(R.drawable.ic_stickers, R.string.my_stickers, null) {
                        if (mine.isEmpty()) {
                            Text(stringResource(R.string.no_stickers_yet), color = Soft)
                            CreateButton(onCreate)
                        }
                        mine.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { Thumb(it, Modifier.weight(1f)) { openId = it.id } }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }

    projects.find { it.id == openId }?.let { project ->
        Details(project, viewModel, onEdit) { openId = null }
    }
}

@Composable
private fun Banner() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.my_wishes_and), color = Color.White, fontSize = 25.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.nav_stickers), color = Color(0xFFB794FF), fontSize = 36.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
        }
        Image(painterResource(R.drawable.panda_wishes), null, Modifier.size(132.dp))
    }
}

@Composable
private fun Toggle(page: Page, onPick: (Page) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Card).border(1.dp, CardEdge, CircleShape).padding(4.dp)) {
        listOf(
            Triple(Page.OVERVIEW, R.string.nav_wishes, R.drawable.ic_wishes_filled),
            Triple(Page.MY_STICKERS, R.string.my_stickers, R.drawable.ic_stickers),
        ).forEach { (value, label, icon) ->
            val tint = if (page == value) Color.White else Soft
            Row(
                Modifier.weight(1f).clip(CircleShape).background(if (page == value) Accent else Color.Transparent)
                    .selectable(page == value, role = Role.Tab) { onPick(value) }.padding(vertical = 12.dp),
                Arrangement.Center, Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tint)
                Text(stringResource(label), Modifier.padding(start = 8.dp), color = tint, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun Section(icon: Int, title: Int, onSeeAll: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp, CardEdge, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF8B46F5)), Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(20.dp), tint = Color.White)
            }
            Text(stringResource(title), Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            if (onSeeAll != null) {
                Text(
                    stringResource(R.string.see_all) + "  \u2192",
                    Modifier.clip(CircleShape).border(1.dp, CardEdge, CircleShape).clickable(onClick = onSeeAll).padding(horizontal = 14.dp, vertical = 7.dp),
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        HorizontalDivider(color = CardEdge)
        content()
    }
}

/** The mock's empty state, or the latest creations once there are some. */
@Composable
private fun Wishes(projects: List<ProjectEntity>, onCreate: () -> Unit, onOpen: (Long) -> Unit) {
    if (projects.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.panda_star), null, Modifier.weight(0.8f).height(130.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.no_wishes_title), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.no_wishes_text), color = Soft, fontSize = 12.sp, lineHeight = 17.sp)
                CreateButton(onCreate)
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val latest = projects.sortedByDescending { it.updatedAt }.take(3)
            latest.forEach { Thumb(it, Modifier.weight(1f)) { onOpen(it.id) } }
            repeat(3 - latest.size) { Spacer(Modifier.weight(1f)) }
        }
        CreateButton(onCreate)
    }
}

@Composable
private fun CreateButton(onClick: () -> Unit) {
    Text(
        "+  " + stringResource(R.string.create_wish),
        Modifier.fillMaxWidth().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFFFD54A), Color(0xFFFFA928))))
            .clickable(onClick = onClick).padding(vertical = 12.dp),
        color = Navy, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
    )
}

@Composable
private fun MoodTile(mood: Mood, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape).background(Color(0xFF3A2A9C)).border(1.dp, CardEdge, shape).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(mood.art), null, Modifier.fillMaxWidth().height(72.dp).padding(top = 6.dp))
            Text(stringResource(mood.label), Modifier.padding(top = 4.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
        Text(
            count.toString(),
            Modifier.align(Alignment.TopEnd).padding(5.dp).background(Accent, CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun Creations(
    shown: List<ProjectEntity>,
    empty: Int,
    loaded: Boolean,
    viewModel: MyWishesViewModel,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
) {
    val context = LocalContext.current
    Box(modifier) {
        if (loaded && shown.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.panda_star), null, Modifier.size(180.dp))
                Text(stringResource(empty), color = Color.White, textAlign = TextAlign.Center)
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = { it.id }) { project -> Thumb(project, Modifier) { onOpen(project.id) } }
        }
    }
    if (shown.size > 1) {
        Button(
            { context.shareAll(shown.mapNotNull { project -> project.exportPath?.let(viewModel::shareUri) }) },
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        ) { Text(stringResource(R.string.share_all)) }
    }
}

@Composable
private fun Thumb(project: ProjectEntity, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.aspectRatio(0.9f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick)) {
        AsyncImage(project.exportPath?.let { File(still(it)) }, project.title, Modifier.fillMaxSize().padding(8.dp))
        if (project.exportPath?.endsWith(".mp4") == true) Text("\u25B6", Modifier.align(Alignment.Center), color = Color.White, fontSize = 34.sp)
        if (project.isFavorite) Text("\u2665", Modifier.align(Alignment.TopEnd).padding(8.dp), color = Color(0xFFF02D7D), fontSize = 20.sp)
        if (project.isDraft) {
            Text(
                stringResource(R.string.draft),
                Modifier.align(Alignment.TopStart).padding(8.dp).background(Navy, CircleShape).padding(horizontal = 8.dp),
                color = Color.White, fontSize = 11.sp,
            )
        }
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
        viewModel.shareUri(path)?.let { ShareSheet(still(path), it, mimeType(path)) { sharing = false } }
    } else {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(project.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (path?.endsWith(".mp4") == true) VideoPreview(path)
                    else AsyncImage(path?.let(::File), project.title, Modifier.fillMaxWidth().aspectRatio(1f))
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

private fun still(path: String) = if (path.endsWith(".mp4")) "$path.png" else path

@Composable
private fun VideoPreview(path: String) {
    AndroidView(
        { context ->
            VideoView(context).apply {
                setVideoPath(path)
                setOnPreparedListener {
                    it.isLooping = true
                    start()
                }
            }
        },
        Modifier.fillMaxWidth().height(300.dp),
    )
}
