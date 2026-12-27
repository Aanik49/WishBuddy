package com.wishbuddy.feature.motion

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.data.creation.Anim
import com.wishbuddy.data.creation.Effect
import com.wishbuddy.data.creation.LayerType
import com.wishbuddy.data.creation.Music
import com.wishbuddy.data.creation.SAMPLE_RATE
import com.wishbuddy.data.creation.Tint
import com.wishbuddy.data.creation.artLibrary
import com.wishbuddy.data.creation.synthesize
import com.wishbuddy.feature.stickereditor.DesignCanvas
import com.wishbuddy.feature.stickereditor.EditorViewModel
import com.wishbuddy.feature.stickereditor.LayerControls
import com.wishbuddy.feature.stickereditor.PictureGrid
import com.wishbuddy.feature.stickereditor.Sheet
import com.wishbuddy.feature.stickereditor.Swatches
import com.wishbuddy.feature.stickereditor.TextEntry
import com.wishbuddy.feature.stickereditor.Tool
import com.wishbuddy.feature.stickereditor.emojis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Panel { LENGTH, SPEED, FILTER, EFFECT, MUSIC, STICKERS, ART, EMOJI, BACKGROUND, MORE }

private val Night = Color(0xFF17104F)
private val Violet = Color(0xFF7C3AED)
private val speeds = listOf(0.5f to "0.5×", 1f to "1×", 2f to "2×")

/** "Create GIF" / "Create Video" as on the mock: dark page, frame strip, tools and a large export button. */
@Composable
fun MotionScreen(viewModel: EditorViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val failed = { Toast.makeText(context, R.string.action_failed, Toast.LENGTH_LONG).show() }
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var typing by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var playing by rememberSaveable { mutableStateOf(false) }
    var time by remember { mutableFloatStateOf(0f) }
    val design = viewModel.design
    val video = design.video
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addPhoto(uri, failed)
    }
    val leave = { if (viewModel.history.past.isEmpty()) onClose() else leaving = true }
    BackHandler(onBack = { if (playing) playing = false else leave() })

    // Editing shows everything at rest; previewing runs the clock in a loop.
    LaunchedEffect(playing, design.duration) {
        if (!playing) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1e9f % design.duration }
    }
    if (playing && video && design.music != Music.NONE) Player(design.music, design.duration)

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB794FF), surface = Color(0xFF241A66), background = Night)) {
        Column(Modifier.fillMaxSize().background(Night).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(leave) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Color.White) }
                Text(
                    stringResource(if (video) R.string.create_video else R.string.create_gif),
                    Modifier.weight(1f), fontSize = 19.sp, maxLines = 1, color = Color.White, fontWeight = FontWeight.ExtraBold,
                )
                if (viewModel.history.past.isNotEmpty()) {
                    TextButton(viewModel::undo) { Text(stringResource(R.string.undo), color = Color.White, fontSize = 12.sp) }
                }
                Text(
                    stringResource(if (playing) R.string.stop else R.string.preview),
                    Modifier.padding(horizontal = 10.dp).clip(CircleShape).background(Violet)
                        .clickable { playing = !playing }.padding(horizontal = 18.dp, vertical = 8.dp),
                    color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
                )
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).weight(1f), contentAlignment = Alignment.Center) {
                DesignCanvas(viewModel, if (playing) ({ time }) else null)
            }
            // The clip at a glance; tapping it starts the preview.
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(6) { i ->
                    Canvas(
                        Modifier.weight(1f).height(54.dp).clip(MaterialTheme.shapes.extraSmall).background(Color.White)
                            .border(1.dp, Color(0xFF9B6BFF), MaterialTheme.shapes.extraSmall).clickable { playing = true },
                    ) {
                        // Cropped to fill the frame, as on the mock.
                        val width = maxOf(size.width, size.height * design.ratio)
                        drawIntoCanvas {
                            it.nativeCanvas.translate((size.width - width) / 2, (size.height - width / design.ratio) / 2)
                            viewModel.renderer.draw(it.nativeCanvas, width.toInt(), design, design.duration * (i + 0.5f) / 6)
                        }
                    }
                }
            }
            val selected = viewModel.selected
            if (selected != null && !playing) {
                Column(Modifier.fillMaxWidth().heightIn(max = 190.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Anim.entries.forEach { anim ->
                            FilterChip(selected.anim == anim, { viewModel.update { it.copy(anim = anim) } }, { Text(stringResource(animName(anim))) })
                        }
                    }
                    LayerControls(selected, viewModel) { typing = selected.id }
                    if (selected.type == LayerType.TEXT) Swatches(selected.color) { color -> viewModel.update { it.copy(color = color) } }
                }
            }
            // The mock's four tools; everything else sits under More.
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                MockTool(R.drawable.ic_text, R.string.add_text) { typing = 0 }
                MockTool(R.drawable.ic_trim, R.string.trim) { panel = Panel.LENGTH }
                MockTool(R.drawable.ic_speed, R.string.speed) { panel = Panel.SPEED }
                MockTool(R.drawable.ic_filter, R.string.filter) { panel = Panel.FILTER }
                MockTool(R.drawable.ic_more, R.string.more) { panel = Panel.MORE }
            }
            Button(
                {
                    playing = false
                    viewModel.export(failed)
                },
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
                enabled = !viewModel.busy && design.layers.isNotEmpty(),
            ) { Text(stringResource(if (video) R.string.export_video else R.string.export_gif), fontWeight = FontWeight.ExtraBold) }
            TextButton(
                { viewModel.saveDraft(failed) { Toast.makeText(context, R.string.saved_draft, Toast.LENGTH_LONG).show() } },
                Modifier.align(Alignment.CenterHorizontally), enabled = !viewModel.busy && design.layers.isNotEmpty(),
            ) { Text(stringResource(R.string.save_draft), color = Color.White) }
        }
    }

    typing?.let { id ->
        val layer = design.layers.find { it.id == id }
        TextEntry(layer?.content.orEmpty(), { typing = null }) { text ->
            typing = null
            if (text.isNotBlank()) {
                if (layer == null) viewModel.add(LayerType.TEXT, text, 0.11f) else viewModel.change(design.replace(layer.copy(content = text)))
            }
        }
    }

    val close = { panel = null }
    val add = { type: LayerType, content: String, size: Float ->
        viewModel.add(type, content, size)
        panel = null
    }
    when (panel) {
        Panel.LENGTH -> Choices(close, R.string.trim, listOf(5, 10, 15).map { it to stringResource(R.string.seconds, it) }, design.duration) {
            viewModel.change(design.copy(duration = it))
        }
        Panel.SPEED -> Choices(close, R.string.speed, speeds, design.speed) { viewModel.change(design.copy(speed = it)) }
        Panel.FILTER -> Choices(close, R.string.filter, Tint.entries.map { it to stringResource(tintName(it)) }, design.tint) {
            viewModel.change(design.copy(tint = it))
        }
        Panel.EFFECT -> Choices(close, R.string.effect, Effect.entries.map { it to stringResource(effectName(it)) }, design.effect) {
            viewModel.change(design.copy(effect = it))
        }
        Panel.MUSIC -> Choices(close, R.string.music, Music.entries.map { it to stringResource(musicName(it)) }, design.music) {
            viewModel.change(design.copy(music = it))
        }
        Panel.STICKERS -> Sheet(close) {
            val stickers by viewModel.stickers.collectAsStateWithLifecycle()
            PictureGrid(stickers.map { it.assetPath to "file:///android_asset/${it.assetPath}" }) { add(LayerType.STICKER, it, 0.45f) }
        }
        Panel.ART -> Sheet(close) { PictureGrid(artLibrary.map { it.key to it.value }) { add(LayerType.ART, it, 0.5f) } }
        Panel.EMOJI -> Sheet(close) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                emojis.forEach { Text(it, Modifier.clickable { add(LayerType.EMOJI, it, 0.2f) }.padding(10.dp), fontSize = 30.sp) }
            }
        }
        Panel.BACKGROUND -> Sheet(close) {
            Text(stringResource(R.string.tool_background), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
            Swatches(design.background) { viewModel.change(design.copy(background = it, background2 = 0)) }
            Text(stringResource(R.string.blend_to), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
            Swatches(design.background2) { viewModel.change(design.copy(background2 = it)) }
        }
        Panel.MORE -> Sheet(close) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                Tool("✨", R.string.effect) { panel = Panel.EFFECT }
                if (video) Tool("♪", R.string.music) { panel = Panel.MUSIC }
                Tool("😊", R.string.nav_stickers) { panel = Panel.STICKERS }
                Tool("🐼", R.string.tool_art) { panel = Panel.ART }
                Tool("😀", R.string.tool_emoji) { panel = Panel.EMOJI }
                Tool("📷", R.string.tool_photo) {
                    panel = null
                    photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                Tool("▨", R.string.tool_background) { panel = Panel.BACKGROUND }
            }
        }
        null -> Unit
    }

    viewModel.progress?.let { done ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.exporting)) },
            text = {
                Column {
                    LinearProgressIndicator({ done }, Modifier.fillMaxWidth())
                    Text("${(done * 100).toInt()}%", Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(viewModel::cancelExport) { Text(stringResource(R.string.cancel)) } },
        )
    }
    viewModel.exported?.let { path -> Exported(viewModel, path, failed) }

    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text)) },
            confirmButton = { TextButton(onClose) { Text(stringResource(R.string.discard)) } },
            dismissButton = { TextButton({ leaving = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

fun animName(anim: Anim) = when (anim) {
    Anim.NONE -> R.string.none
    Anim.FADE -> R.string.anim_fade
    Anim.SLIDE -> R.string.anim_slide
    Anim.ZOOM -> R.string.anim_zoom
    Anim.BOUNCE -> R.string.anim_bounce
    Anim.FLOAT -> R.string.anim_float
    Anim.REVEAL -> R.string.anim_reveal
}

private fun effectName(effect: Effect) = when (effect) {
    Effect.NONE -> R.string.none
    Effect.CONFETTI -> R.string.effect_confetti
    Effect.HEARTS -> R.string.effect_hearts
    Effect.STARS -> R.string.effect_stars
}

private fun tintName(tint: Tint) = when (tint) {
    Tint.NONE -> R.string.none
    Tint.WARM -> R.string.tint_warm
    Tint.COOL -> R.string.tint_cool
    Tint.MONO -> R.string.tint_mono
}

private fun musicName(music: Music) = when (music) {
    Music.NONE -> R.string.none
    Music.PARTY -> R.string.music_party
    Music.GENTLE -> R.string.music_gentle
    Music.CHEER -> R.string.music_cheer
}

@Composable
private fun <T> Choices(onDismiss: () -> Unit, title: Int, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Sheet(onDismiss) {
        Text(stringResource(title), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) -> FilterChip(value == selected, { onPick(value) }, { Text(label) }) }
        }
    }
}

@Composable
private fun MockTool(icon: Int, label: Int, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = Color.White)
        Text(stringResource(label), Modifier.padding(top = 4.dp), fontSize = 11.sp, color = Color.White)
    }
}

/** Plays the chosen tune on a loop while the preview runs. */
@Composable
private fun Player(music: Music, seconds: Int) {
    var samples by remember(music, seconds) { mutableStateOf<ShortArray?>(null) }
    LaunchedEffect(music, seconds) { samples = withContext(Dispatchers.Default) { synthesize(music, seconds) } }
    val pcm = samples ?: return
    DisposableEffect(pcm) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        track.setLoopPoints(0, pcm.size, -1)
        track.play()
        onDispose { track.release() }
    }
}

@Composable
private fun Exported(viewModel: EditorViewModel, path: String, failed: () -> Unit) {
    val context = LocalContext.current
    var sharing by rememberSaveable { mutableStateOf(false) }
    val mime = if (path.endsWith(".mp4")) "video/mp4" else "image/gif"
    if (sharing) {
        com.wishbuddy.core.share.ShareSheet(viewModel.thumbnail(path), viewModel.shareUri(path), mime) { sharing = false }
        return
    }
    AlertDialog(
        onDismissRequest = { viewModel.exported = null },
        title = { Text(stringResource(R.string.saved_wishes)) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AsyncImage(java.io.File(viewModel.thumbnail(path)), null, Modifier.height(260.dp))
                TextButton({ sharing = true }) { Text(stringResource(R.string.share)) }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    TextButton({
                        viewModel.saveExported(path, failed) { Toast.makeText(context, R.string.saved, Toast.LENGTH_LONG).show() }
                    }) { Text(stringResource(R.string.save_device)) }
                }
            }
        },
        confirmButton = { TextButton({ viewModel.exported = null }) { Text(stringResource(R.string.ok)) } },
    )
}
