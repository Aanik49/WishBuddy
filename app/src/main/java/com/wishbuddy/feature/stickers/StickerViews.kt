package com.wishbuddy.feature.stickers

import com.wishbuddy.core.designsystem.BrandPurple
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.height
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.data.repository.Sticker

/** Opens the keyboard setup screen; provided by the navigation host. */
val LocalKeyboardSetup = staticCompositionLocalOf<() -> Unit> { {} }

/** A square sticker on a soft card, so white outlines stay visible in both themes. */
@Composable
fun StickerTile(sticker: Sticker, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.aspectRatio(1f).shadow(3.dp, MaterialTheme.shapes.medium).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(6.dp),
    ) {
        AsyncImage("file:///android_asset/${sticker.assetPath}", sticker.name, Modifier.fillMaxSize())
    }
}

@Composable
fun StickerRow(stickers: List<Sticker>, onClick: (Sticker) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(stickers, key = { it.id }) { StickerTile(it, { onClick(it) }, Modifier.width(108.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerSheet(
    sticker: Sticker,
    all: List<Sticker>,
    viewModel: StickersViewModel,
    onOpen: (Sticker) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val failed = { context.toast(R.string.action_failed) }
    var saving by rememberSaveable { mutableStateOf<String?>(null) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(sticker.mimeType)) { uri ->
        val chosen = all.find { it.id == saving }
        if (uri != null && chosen != null) viewModel.saveTo(chosen, uri, { context.toast(R.string.saved_file) }, failed)
    }
    val related = all.filter { it.category == sticker.category && it.id != sticker.id }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                "file:///android_asset/${sticker.assetPath}",
                sticker.name,
                Modifier.size(240.dp),
            )
            val save = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    viewModel.saveToGallery(sticker, { context.toast(R.string.saved) }, failed)
                } else {
                    saving = sticker.id
                    pickFile.launch(sticker.assetPath.substringAfterLast('/'))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(save, Modifier.weight(1f).height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = BrandPurple, contentColor = Color.White)) {
                    ButtonContent(R.drawable.ic_download, R.string.save)
                }
                Button(
                    { viewModel.share(sticker, { context.shareImage(it, sticker.mimeType) }, failed) },
                    Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF02D7D), contentColor = Color.White),
                ) { ButtonContent(R.drawable.ic_share, R.string.share) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton({ viewModel.toggleFavorite(sticker) }, Modifier.weight(1f)) {
                    Icon(
                        painterResource(if (sticker.isFavorite) R.drawable.ic_wishes_filled else R.drawable.ic_wishes),
                        null,
                        Modifier.size(18.dp),
                        tint = if (sticker.isFavorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (sticker.isFavorite) R.string.in_favorites else R.string.favorite))
                }
                FilledTonalButton({ viewModel.share(sticker, { context.copyImage(it) }, failed) }, Modifier.weight(1f)) {
                    ButtonContent(R.drawable.ic_copy, R.string.copy)
                }
            }
            val keyboardSetup = LocalKeyboardSetup.current
            TextButton({
                onDismiss()
                keyboardSetup()
            }) { Text(stringResource(R.string.use_in_keyboard)) }
            if (related.isNotEmpty()) {
                Text(stringResource(R.string.related), Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold)
                StickerRow(related, onOpen)
            }
        }
    }
}

@Composable
private fun ButtonContent(icon: Int, label: Int) {
    Icon(painterResource(icon), null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(stringResource(label))
}

private fun Context.toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

private fun Context.shareImage(uri: Uri, mimeType: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(mimeType)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, null))
}

private fun Context.copyImage(uri: Uri) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(contentResolver, "sticker", uri))
    toast(R.string.copied)
}
