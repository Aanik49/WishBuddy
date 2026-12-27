package com.wishbuddy.feature.keyboard

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.BrandPurple
import com.wishbuddy.core.designsystem.Category
import com.wishbuddy.data.local.StickerLanguage
import com.wishbuddy.data.repository.Sticker
import com.wishbuddy.data.repository.StickerFilter
import com.wishbuddy.data.repository.matching

private class Tab(val label: Int, val shows: (List<Sticker>) -> List<Sticker>)

private val tabs = listOf(
    Tab(R.string.all) { it },
    Tab(R.string.recent) { all -> all.filter { it.lastUsedAt != null }.sortedByDescending { it.lastUsedAt } },
    Tab(R.string.tab_favorites) { it.matching(StickerFilter(favoritesOnly = true)) },
    Tab(R.string.lang_english) { it.matching(StickerFilter(language = StickerLanguage.ENGLISH)) },
    Tab(R.string.lang_bangla) { it.matching(StickerFilter(language = StickerLanguage.BANGLA)) },
) + Category.entries.map { category -> Tab(category.label) { it.matching(StickerFilter(category = category.key)) } }

private val keyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

@Composable
fun KeyboardPanel(
    stickers: List<Sticker>,
    notice: Notice?,
    onPick: (Sticker) -> Unit,
    onFavorite: (Sticker) -> Unit,
    onShare: (Uri, String) -> Unit,
    onSwitch: () -> Unit,
    onDelete: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    // Null while not searching.
    var query by remember { mutableStateOf<String?>(null) }
    val typed = query
    val shown = remember(stickers, tab, typed) {
        if (typed == null) tabs[tab].shows(stickers) else stickers.matching(StickerFilter(query = typed))
    }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxWidth().background(colors.background).navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ query = if (typed == null) "" else null }) {
                Icon(painterResource(if (typed == null) R.drawable.ic_search else R.drawable.ic_close), stringResource(R.string.search), tint = colors.onBackground)
            }
            if (typed == null) {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(tabs) { index, entry ->
                        Text(
                            stringResource(entry.label),
                            Modifier.clip(CircleShape).background(if (tab == index) BrandPurple else colors.surface)
                                .clickable { tab = index }.padding(horizontal = 12.dp, vertical = 7.dp),
                            color = if (tab == index) Color.White else colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                Text(typed.ifEmpty { stringResource(R.string.search_hint) }, Modifier.weight(1f), color = colors.onBackground, maxLines = 1)
            }
        }

        notice?.let {
            Row(Modifier.fillMaxWidth().background(colors.secondaryContainer).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (it is Notice.Copied) R.string.keyboard_copied else R.string.action_failed),
                    Modifier.weight(1f).padding(vertical = 6.dp), color = colors.onSecondaryContainer, fontSize = 12.sp,
                )
                if (it is Notice.Copied) TextButton({ onShare(it.uri, it.mime) }) { Text(stringResource(R.string.share)) }
            }
        }

        Box(Modifier.fillMaxWidth().height(if (typed == null) 232.dp else 96.dp)) {
            if (shown.isEmpty()) {
                Text(stringResource(R.string.no_match), Modifier.align(Alignment.Center).padding(16.dp), color = colors.onBackground, textAlign = TextAlign.Center)
            }
            LazyVerticalGrid(
                GridCells.Adaptive(76.dp),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.id }) { sticker -> Tile(sticker, onPick, onFavorite) }
            }
        }

        if (typed != null) {
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                keyRows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                        row.forEach { letter -> Key(letter.toString(), Modifier.weight(1f, fill = false)) { query = typed + letter } }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                    Key(stringResource(R.string.key_space), Modifier.size(180.dp, 40.dp)) { query = "$typed " }
                    Key("\u232B", Modifier.size(64.dp, 40.dp)) { query = typed.dropLast(1) }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton(onSwitch) { Text(stringResource(R.string.keyboard_switch)) }
            Text(stringResource(R.string.keyboard_hold_hint), color = colors.onSurfaceVariant, fontSize = 11.sp)
            TextButton(onDelete) { Text("\u232B", fontSize = 20.sp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(sticker: Sticker, onPick: (Sticker) -> Unit, onFavorite: (Sticker) -> Unit) {
    Box(
        Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surface)
            .combinedClickable(onLongClick = { onFavorite(sticker) }, onClick = { onPick(sticker) }).padding(4.dp),
    ) {
        AsyncImage("file:///android_asset/${sticker.assetPath}", sticker.name, Modifier.fillMaxSize())
        if (sticker.isFavorite) Text("\u2665", Modifier.align(Alignment.TopEnd), color = Color(0xFFF02D7D), fontSize = 14.sp)
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(40.dp).clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick), Alignment.Center) {
        Text(label, Modifier.padding(horizontal = 11.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
    }
}
