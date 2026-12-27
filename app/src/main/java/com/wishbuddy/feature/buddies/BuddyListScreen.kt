package com.wishbuddy.feature.buddies

import com.wishbuddy.core.navigation.LocalBarPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Navy
import com.wishbuddy.data.buddy.Buddy
import com.wishbuddy.data.buddy.wishTypeName
import java.io.File

fun wishTypeIcon(key: String?): Int = when (key) {
    "birthday" -> R.drawable.icon_birthday
    "wedding_anniversary", "relationship_anniversary" -> R.drawable.icon_love
    "marriage" -> R.drawable.icon_rings
    "friendship_day" -> R.drawable.icon_friendship
    "graduation" -> R.drawable.icon_trophy
    "work_anniversary" -> R.drawable.icon_motivation
    else -> R.drawable.icon_gift
}

@Composable
fun daysText(days: Long?): String = when (days) {
    null -> stringResource(R.string.days_passed)
    0L -> stringResource(R.string.days_today)
    1L -> stringResource(R.string.days_tomorrow)
    else -> stringResource(R.string.days_in, days.toInt())
}

/** The buddy's photo, or the occasion's icon as on the mock. */
@Composable
fun BuddyAvatar(buddy: Buddy, size: Dp) {
    val path = buddy.entity.photoPath
    if (path == null) {
        Image(painterResource(wishTypeIcon(buddy.type.builtInKey)), null, Modifier.size(size))
    } else {
        AsyncImage(File(path), null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    }
}

/** One white occasion card, shared with the Home screen. */
@Composable
fun OccasionRow(buddy: Buddy, onOpen: () -> Unit, onCreate: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BuddyAvatar(buddy, 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            val occasion = context.wishTypeName(buddy.type.builtInKey, buddy.type.name)
            Text(stringResource(R.string.occasion_of, buddy.entity.name, occasion), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text(daysText(buddy.days), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        }
        val description = stringResource(R.string.create_for, buddy.entity.name)
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFFF9F1C)).clickable(onClick = onCreate)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { Text("★", color = Color.White, fontSize = 18.sp) }
    }
}

/** Asks what to make before opening the studio. */
@Composable
fun CreateForDialog(name: String, onDismiss: () -> Unit, onPick: (poster: Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_for, name)) },
        confirmButton = { TextButton({ onPick(false) }) { Text(stringResource(R.string.create_sticker)) } },
        dismissButton = { TextButton({ onPick(true) }) { Text(stringResource(R.string.create_poster)) } },
    )
}

@Composable
fun BuddyListScreen(onEdit: (Long) -> Unit, onCreateFor: (buddy: Long, poster: Boolean) -> Unit, viewModel: BuddyViewModel = hiltViewModel()) {
    val loaded by viewModel.buddies.collectAsStateWithLifecycle()
    val types by viewModel.wishTypes.collectAsStateWithLifecycle()
    var all by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var type by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by rememberSaveable { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val buddies = loaded.orEmpty()
    val shown = buddies.filter {
        (all || it.days != null) && (type == null || it.type.id == type) && it.entity.name.contains(query.trim(), ignoreCase = true)
    }.let { list -> if (all) list.sortedBy { it.entity.name.lowercase() } else list }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A1780), Color(0xFF6B35C4), Color(0xFFB98BEF), Color(0xFFF1E7FF))))
            .statusBarsPadding()
            .padding(bottom = LocalBarPadding.current),
    ) {
      LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_buddies), Modifier.weight(1f), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                // Search and the type filter stay out of the way until asked for, keeping the mock's layout.
                IconButton({
                    searching = !searching
                    query = ""
                    type = null
                }) { Icon(painterResource(if (searching) R.drawable.ic_close else R.drawable.ic_search), stringResource(R.string.search), tint = Color.White) }
                val add = stringResource(R.string.add_buddy)
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(Color(0xFFFF4D97)).clickable { onEdit(0) }
                        .semantics { contentDescription = add },
                    contentAlignment = Alignment.Center,
                ) { Text("+", color = Color.White, fontSize = 26.sp) }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF4A22B0), Color(0xFF8A3FD6))))
                    .clickable { onEdit(0) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("📅", fontSize = 34.sp)
                Text(stringResource(R.string.dates_banner), Modifier.weight(1f).padding(start = 12.dp), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Icon(painterResource(R.drawable.ic_chevron), null, tint = Color.White)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(false to R.string.upcoming, true to R.string.all).forEach { (value, label) ->
                    Text(
                        stringResource(label),
                        Modifier.weight(1f).clip(CircleShape).background(if (all == value) Color.White else Color(0x55FFFFFF))
                            .clickable { all = value }.padding(9.dp),
                        color = Navy, textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        if (searching) {
            item {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.search_buddies)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                    singleLine = true, shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(types.filter { wishType -> buddies.any { it.type.id == wishType.id } }) { wishType ->
                        FilterChip(
                            type == wishType.id,
                            { type = if (type == wishType.id) null else wishType.id },
                            { Text(context.wishTypeName(wishType.builtInKey, wishType.name)) },
                            colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
                        )
                    }
                }
            }
        }
        items(shown, key = { it.entity.id }) { buddy ->
            OccasionRow(buddy, { onEdit(buddy.entity.id) }) { creating = buddy.entity.id }
        }
        if (loaded != null && shown.isEmpty()) {
            item {
                Text(
                    stringResource(if (buddies.isEmpty()) R.string.buddies_empty else R.string.no_match),
                    Modifier.fillMaxWidth().padding(16.dp), color = Color.White, textAlign = TextAlign.Center,
                )
            }
        }
      }
      // As in the mock the banner sits at the bottom; only the list above it scrolls.
      Row(
          Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
              .background(Brush.horizontalGradient(listOf(Color(0xFFFFE08A), Color(0xFFFFB84D)))),
          verticalAlignment = Alignment.CenterVertically,
      ) {
          Image(painterResource(R.drawable.panda_banner), null, Modifier.size(120.dp))
          Text(stringResource(R.string.celebrate), Modifier.weight(1f).padding(12.dp), color = Navy, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold)
      }
    }

    buddies.find { it.entity.id == creating }?.let { buddy ->
        CreateForDialog(buddy.entity.name, { creating = null }) { poster ->
            creating = null
            onCreateFor(buddy.entity.id, poster)
        }
    }
}
