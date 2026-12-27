package com.wishbuddy.feature.stickers

import com.wishbuddy.core.designsystem.PageGradient
import com.wishbuddy.core.navigation.LocalBarPadding
import com.wishbuddy.core.designsystem.Navy
import com.wishbuddy.data.repository.PROFESSIONAL
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Category
import com.wishbuddy.data.local.StickerLanguage
import com.wishbuddy.data.repository.matching

@Composable
fun GalleryScreen(viewModel: StickersViewModel, onBack: () -> Unit) {
    val all by viewModel.stickers.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = remember(all, filter) { all.matching(filter).sortedByDescending { it.createdAt } }
    var searching by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(PageGradient)) {
      Column(Modifier.statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Color.White) }
            Text(stringResource(R.string.gallery_title), Modifier.weight(1f), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            IconButton({
                searching = !searching
                if (!searching) viewModel.setFilter(filter.copy(query = ""))
            }) { Icon(painterResource(if (searching) R.drawable.ic_close else R.drawable.ic_search), stringResource(R.string.search), tint = Color.White) }
        }
        if (searching || filter.query.isNotEmpty()) {
            OutlinedTextField(
                filter.query,
                { viewModel.setFilter(filter.copy(query = it)) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
        // Language and favourites are not on the mock's chip row, so they appear with search.
        if (searching) {
            ChipRow {
                items(listOf(null to R.string.all, StickerLanguage.BANGLA to R.string.lang_bangla, StickerLanguage.ENGLISH to R.string.lang_english)) { (language, label) ->
                    HeaderChip(stringResource(label), filter.language == language) { viewModel.setFilter(filter.copy(language = language)) }
                }
                item { HeaderChip(stringResource(R.string.favorites) + " ♥", filter.favoritesOnly) { viewModel.setFilter(filter.copy(favoritesOnly = !filter.favoritesOnly)) } }
            }
        }
        ChipRow {
            item { HeaderChip(stringResource(R.string.all), filter.category == null) { viewModel.setFilter(filter.copy(category = null)) } }
            val chips = listOf(Category.FUNNY.key to R.string.chip_fun, Category.LOVE.key to R.string.cat_love, PROFESSIONAL to R.string.chip_professional) +
                Category.entries.filter { it != Category.FUNNY && it != Category.LOVE }.map { it.key to it.label }
            items(chips) { (key, label) ->
                HeaderChip(stringResource(label), filter.category == key) {
                    viewModel.setFilter(filter.copy(category = key.takeIf { it != filter.category }))
                }
            }
        }
        GalleryBanner()
      }

        LazyVerticalGrid(
            GridCells.Fixed(3),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + LocalBarPadding.current),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (all.isNotEmpty() && shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.no_results), Modifier.padding(vertical = 24.dp), color = Color.White)
                }
            }
            items(shown, key = { it.id }, contentType = { "sticker" }) { StickerTile(it, { openId = it.id }) }
        }
    }

    all.find { it.id == openId }?.let { sticker ->
        StickerSheet(sticker, all, viewModel, onOpen = { openId = it.id }, onDismiss = { openId = null })
    }
}

@Composable
private fun ChipRow(content: LazyListScope.() -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun HeaderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clip(CircleShape)
            .background(if (selected) Color(0xFF9B4DFF) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 7.dp),
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun GalleryBanner() {
    // A pink-to-violet frame around a yellow card, with the winking panda breaking out of it.
    Box(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.medium)
            .background(Brush.horizontalGradient(listOf(Color(0xFFB65BE0), Color(0xFFFF4D97), Color(0xFF6A4BFF)))),
    ) {
        Box(
            Modifier.padding(8.dp).fillMaxSize().clip(MaterialTheme.shapes.medium)
                .background(Brush.horizontalGradient(listOf(Color(0xFFFFC94D), Color(0xFFFFD873), Color(0x00FFD873)))),
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 24.dp)) {
            Text(stringResource(R.string.banner_stickers), color = Navy, fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.share_happiness), Modifier.padding(top = 4.dp), color = Navy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Image(painterResource(R.drawable.panda_gallery), null, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).size(146.dp))
    }
}

@Composable
fun SectionTitle(title: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(title),
        modifier,
        // Sits on Home's purple gradient; the shadow keeps it readable where that turns pale.
        style = MaterialTheme.typography.titleMedium.copy(shadow = Shadow(Color(0x992A1780), Offset(0f, 2f), 6f)),
        color = Color.White,
        fontWeight = FontWeight.Bold,
    )
}
