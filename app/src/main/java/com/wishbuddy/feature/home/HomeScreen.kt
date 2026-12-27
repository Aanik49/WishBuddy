package com.wishbuddy.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Baloo
import com.wishbuddy.core.designsystem.Category
import com.wishbuddy.core.designsystem.Navy
import com.wishbuddy.core.designsystem.ProfilePhoto
import com.wishbuddy.data.repository.StickerFilter
import coil3.compose.AsyncImage
import com.wishbuddy.feature.buddies.BuddyViewModel
import com.wishbuddy.feature.buddies.OccasionRow
import com.wishbuddy.feature.mywishes.MyWishesViewModel
import java.io.File
import com.wishbuddy.feature.settings.SettingsViewModel
import com.wishbuddy.feature.stickers.SectionTitle
import com.wishbuddy.feature.stickers.StickerRow
import com.wishbuddy.feature.stickers.StickerSheet
import com.wishbuddy.feature.stickers.StickersViewModel

private class QuickAction(val label: Int, val icon: Int, val top: Color, val bottom: Color, val text: Color)

private val quickActions = listOf(
    QuickAction(R.string.create_sticker, R.drawable.icon_smiley, Color(0xFF8FA6FF), Color(0xFF5B74F0), Color.White),
    QuickAction(R.string.create_poster, R.drawable.icon_poster, Color(0xFFFFB3E6), Color(0xFFF77FD0), Color(0xFF4A1070)),
    QuickAction(R.string.create_gif, R.drawable.icon_gif, Color(0xFFFFD48A), Color(0xFFF9AE45), Color(0xFF4A1C00)),
    QuickAction(R.string.create_video, R.drawable.icon_video, Color(0xFF8AF0D0), Color(0xFF35CFA6), Color(0xFF07402F)),
)

@Composable
fun HomeScreen(
    viewModel: StickersViewModel,
    onOpenStickers: (StickerFilter) -> Unit,
    onCreate: () -> Unit,
    onSettings: () -> Unit,
    onBuddies: () -> Unit,
    onBuddy: (Long) -> Unit,
    onWishes: () -> Unit,
    profile: SettingsViewModel = hiltViewModel(),
    buddyModel: BuddyViewModel = hiltViewModel(),
    wishes: MyWishesViewModel = hiltViewModel(),
) {
    val buddies by buddyModel.buddies.collectAsStateWithLifecycle()
    val projects by wishes.projects.collectAsStateWithLifecycle()
    val upcoming = buddies.orEmpty().filter { it.days != null }.take(3)
    val recent = projects.orEmpty().take(10)
    val all by viewModel.stickers.collectAsStateWithLifecycle()
    val settings by profile.settings.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val popular = remember(all) { all.filter { it.isPopular } }
    val used = remember(all) { all.filter { it.lastUsedAt != null }.sortedByDescending { it.lastUsedAt }.take(10) }

    Box {
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        item { Header(settings.photoPath, { onOpenStickers(StickerFilter()) }, onSettings, onCreate) }
        item { TitleRow(R.string.quick_actions, onCreate) }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.forEach { action ->
                    Column(
                        Modifier.weight(1f).heightIn(min = 112.dp).shadow(4.dp, MaterialTheme.shapes.medium)
                            .background(Brush.verticalGradient(listOf(action.top, action.bottom)), MaterialTheme.shapes.medium)
                            .clip(MaterialTheme.shapes.medium).clickable(onClick = onCreate).padding(6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(painterResource(action.icon), null, Modifier.size(56.dp))
                        Text(stringResource(action.label), color = action.text, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        item { TitleRow(R.string.popular_categories) { onOpenStickers(StickerFilter()) } }
        item {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(Category.entries) { category ->
                    Column(
                        Modifier.width(80.dp).shadow(3.dp, MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onOpenStickers(StickerFilter(category = category.key)) }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(painterResource(category.icon), null, Modifier.size(52.dp))
                        Text(stringResource(category.label), fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        item { TitleRow(R.string.popular_stickers) { onOpenStickers(StickerFilter()) } }
        item { Box(Modifier.padding(horizontal = 16.dp)) { StickerRow(popular) { openId = it.id } } }
        if (used.isNotEmpty()) {
            item { SectionTitle(R.string.recently_used, Modifier.padding(16.dp)) }
            item { Box(Modifier.padding(horizontal = 16.dp)) { StickerRow(used) { openId = it.id } } }
        }
        if (upcoming.isNotEmpty()) {
            item { TitleRow(R.string.upcoming_occasions, onBuddies) }
            items(upcoming, key = { "buddy${it.entity.id}" }) { buddy ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    OccasionRow(buddy, onBuddies) { onBuddy(buddy.entity.id) }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { TitleRow(R.string.recently_created, onWishes) }
            item {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recent) { project ->
                        AsyncImage(
                            project.exportPath?.let(::File), project.title,
                            Modifier.size(100.dp).clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surface).clickable(onClick = onWishes).padding(6.dp),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
        // Keeps the clock readable once the purple header has scrolled away.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color(0xFF1C1266)))
    }

    all.find { it.id == openId }?.let { sticker ->
        StickerSheet(sticker, all, viewModel, onOpen = { openId = it.id }, onDismiss = { openId = null })
    }
}

@Composable
private fun Header(photoPath: String?, onSearch: () -> Unit, onProfile: () -> Unit, onCreate: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF1C1266), Color(0xFF3B1E9C), Color(0xFF7A42C6), Color(0x00F6F1FF))))
            .drawBehind {
                // The warm sunset glow on the right of the mock.
                val center = Offset(size.width, size.height * 0.45f)
                drawCircle(Brush.radialGradient(listOf(Color(0x99FF9A5C), Color.Transparent), center, size.width * 0.55f), size.width * 0.55f, center)
            }
            .statusBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.panda_head), null, Modifier.size(52.dp).background(Color.White, CircleShape).padding(3.dp))
            Text("Wish\nBuddy", Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontSize = 22.sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold)
            IconButton(onSearch) {
                Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search), Modifier.size(30.dp), tint = Color.White)
            }
            IconButton(onProfile, Modifier.padding(start = 6.dp)) {
                ProfilePhoto(photoPath, 44.dp, stringResource(R.string.profile))
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.hello), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.hello_sub) + " 😊", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Banner(onCreate)
    }
}

/** The card and its button lean a little, as in the mock. */
@Composable
private fun Banner(onCreate: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().rotate(-1.6f).shadow(10.dp, shape)
            .background(Brush.linearGradient(listOf(Color(0xFF3B1FB0), Color(0xFF2458D8), Color(0xFF22A8E8))), shape)
            .drawBehind { confetti() }
            .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).rotate(-1.4f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.banner_title),
                color = Color.White, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFamily = Baloo, shadow = Shadow(Color(0x80100860), Offset(0f, 5f), 4f)),
            )
            Row(
                Modifier.rotate(-1.5f).shadow(6.dp, CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFB81F))), CircleShape)
                    .clip(CircleShape).clickable(onClick = onCreate).padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.banner_action), color = Navy, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Icon(painterResource(R.drawable.ic_arrow), null, Modifier.padding(start = 6.dp).size(18.dp), tint = Navy)
            }
        }
        Image(painterResource(R.drawable.panda_gift), null, Modifier.size(140.dp))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.confetti() {
    val colors = listOf(Color(0xFFFFD34D), Color(0xFFFF6FA5), Color(0xFF6FF0C8), Color(0xFFFFFFFF))
    repeat(26) { i ->
        val at = Offset(size.width * ((i * 37 + 11) % 100) / 100f, size.height * ((i * 53 + 7) % 100) / 100f)
        rotate(i * 41f, at) {
            drawRect(colors[i % colors.size].copy(alpha = 0.7f), at, Size(4.dp.toPx(), 9.dp.toPx()))
        }
    }
}

@Composable
private fun TitleRow(title: Int, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, Modifier.weight(1f))
        Row(Modifier.clickable(onClick = onSeeAll), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.see_all), fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Icon(painterResource(R.drawable.ic_arrow), null, Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
