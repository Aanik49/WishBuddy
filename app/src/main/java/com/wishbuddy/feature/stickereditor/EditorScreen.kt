package com.wishbuddy.feature.stickereditor

import com.wishbuddy.data.creation.Music
import com.wishbuddy.feature.motion.MotionScreen
import com.wishbuddy.feature.motion.motionTemplates
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wishbuddy.R
import com.wishbuddy.core.share.ShareSheet
import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.ExportFormat
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType
import com.wishbuddy.data.creation.TextFont
import com.wishbuddy.data.creation.TextSide
import com.wishbuddy.data.creation.artLibrary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val swatches = listOf(
    Color.White, Color(0xFF17124F), Color(0xFF000000), Color(0xFF6C2BD9), Color(0xFF2458D8), Color(0xFF38BDF8),
    Color(0xFF0F9D8A), Color(0xFF65A30D), Color(0xFFFFC93C), Color(0xFFF97316), Color(0xFFE11D48), Color(0xFFF02D7D),
)

internal val emojis = "😀 😍 😂 😎 🥳 😘 🥰 😴 🙏 👍 👏 💪 ❤️ 💖 🌹 🌸 🎂 🎉 🎈 🎁 ⭐ ✨ 🌙 ☀️ ☕ 🕌 🏆 💐".split(' ')

private enum class Panel { ART, STICKERS, FRAMES, EMOJI, BACKGROUND, SHAPE, SAVE }

private val shapes = listOf("1:1" to (1080 to 1080), "4:5" to (1080 to 1350), "16:9" to (1920 to 1080), "9:16" to (1080 to 1920))
private const val MIN_PIXELS = 100
private const val MAX_PIXELS = 2048

@Composable
fun EditorScreen(onClose: () -> Unit, viewModel: EditorViewModel = hiltViewModel()) {
    if (!viewModel.started) {
        if (viewModel.buddyId != 0L) BuddyPrefill(viewModel) else TemplatePicker(viewModel, onClose)
        return
    }
    if (viewModel.design.animated) {
        MotionScreen(viewModel, onClose)
        return
    }
    val context = LocalContext.current
    val failed = { Toast.makeText(context, R.string.action_failed, Toast.LENGTH_LONG).show() }
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var typing by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addPhoto(uri, failed)
    }
    val leave = { if (viewModel.history.past.isEmpty()) onClose() else leaving = true }
    BackHandler(onBack = leave)
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF2A1780)).statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(leave) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Color.White) }
            Text(
                stringResource(if (viewModel.design.poster) R.string.edit_poster else R.string.edit_sticker),
                Modifier.weight(1f), fontSize = 19.sp, maxLines = 1, color = Color.White, fontWeight = FontWeight.ExtraBold,
            )
            HistoryButton("↶", R.string.undo, viewModel.history.past.isNotEmpty(), viewModel::undo)
            HistoryButton("↷", R.string.redo, viewModel.history.future.isNotEmpty(), viewModel::redo)
            val done = stringResource(R.string.done)
            val ready = viewModel.design.layers.isNotEmpty()
            Box(
                Modifier.padding(horizontal = 10.dp, vertical = 8.dp).size(38.dp).clip(CircleShape)
                    .background(if (ready) Color(0xFF6C2BD9) else Color(0x40FFFFFF))
                    .clickable(enabled = ready) { panel = Panel.SAVE }.semantics { contentDescription = done },
                contentAlignment = Alignment.Center,
            ) { Text("✓", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).weight(1f), contentAlignment = Alignment.Center) {
            DesignCanvas(viewModel)
            if (viewModel.busy) CircularProgressIndicator()
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            viewModel.selected?.let { LayerControls(it, viewModel) { typing = it.id } }
        }
        Row(
            Modifier.fillMaxWidth().background(colors.surface).horizontalScroll(rememberScrollState()).padding(vertical = 4.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Tool("Aa", R.string.tool_text) { typing = 0 }
            Tool("😊", R.string.nav_stickers) { panel = Panel.STICKERS }
            Tool("🖼️", R.string.frame) { panel = Panel.FRAMES }
            Tool("▨", R.string.tool_background) { panel = Panel.BACKGROUND }
            Tool("🐼", R.string.tool_art) { panel = Panel.ART }
            Tool("😀", R.string.tool_emoji) { panel = Panel.EMOJI }
            Tool("📷", R.string.tool_photo) { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            if (viewModel.design.poster) Tool("📐", R.string.tool_shape) { panel = Panel.SHAPE }
        }
        // The dots colour the selected text, or the background when no text is selected.
        val text = viewModel.selected?.takeIf { it.type == LayerType.TEXT }
        Box(Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 8.dp)) {
            Swatches(text?.color ?: viewModel.design.background) { color ->
                if (text != null) viewModel.update { it.copy(color = color) }
                else viewModel.change(viewModel.design.copy(background = color, background2 = 0))
            }
        }
    }

    typing?.let { id ->
        val layer = viewModel.design.layers.find { it.id == id }
        TextEntry(layer?.content.orEmpty(), { typing = null }) { text ->
            typing = null
            if (text.isNotBlank()) {
                if (layer == null) viewModel.add(LayerType.TEXT, text, 0.14f)
                else viewModel.change(viewModel.design.replace(layer.copy(content = text)))
            }
        }
    }

    when (panel) {
        Panel.ART -> Sheet({ panel = null }) {
            LazyVerticalGrid(GridCells.Adaptive(76.dp), Modifier.heightIn(max = 360.dp).padding(12.dp)) {
                items(artLibrary.entries.toList(), key = { it.key }) { (key, resource) ->
                    Image(
                        painterResource(resource),
                        key.replace('_', ' '),
                        Modifier.size(76.dp).clickable {
                            viewModel.add(LayerType.ART, key, 0.45f)
                            panel = null
                        }.padding(6.dp),
                    )
                }
            }
        }
        Panel.STICKERS -> Sheet({ panel = null }) {
            val stickers by viewModel.stickers.collectAsStateWithLifecycle()
            LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.heightIn(max = 400.dp).padding(12.dp)) {
                items(stickers, key = { it.id }) { sticker ->
                    AsyncImage(
                        "file:///android_asset/${sticker.assetPath}",
                        sticker.name,
                        Modifier.size(84.dp).clickable {
                            viewModel.add(LayerType.STICKER, sticker.assetPath, 0.4f)
                            panel = null
                        }.padding(6.dp),
                    )
                }
            }
        }
        Panel.SHAPE -> Sheet({ panel = null }) {
            ShapePicker(viewModel.design.width, viewModel.design.height) { width, height ->
                viewModel.change(viewModel.design.resized(width, height))
                panel = null
            }
        }
        Panel.EMOJI -> Sheet({ panel = null }) {
            LazyVerticalGrid(GridCells.Adaptive(56.dp), Modifier.heightIn(max = 320.dp).padding(12.dp)) {
                items(emojis) { emoji ->
                    Text(
                        emoji,
                        Modifier.clickable {
                            viewModel.add(LayerType.EMOJI, emoji, 0.2f)
                            panel = null
                        }.padding(10.dp),
                        fontSize = 30.sp,
                    )
                }
            }
        }
        Panel.BACKGROUND -> Sheet({ panel = null }) {
            Text(stringResource(R.string.tool_background), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
            FilterChip(
                viewModel.design.background == 0,
                { viewModel.change(viewModel.design.copy(background = 0)) },
                { Text(stringResource(R.string.transparent)) },
                Modifier.padding(horizontal = 16.dp),
            )
            Swatches(viewModel.design.background) { viewModel.change(viewModel.design.copy(background = it, background2 = 0)) }
            if (viewModel.design.background != 0) {
                Text(stringResource(R.string.blend_to), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
                Swatches(viewModel.design.background2) { viewModel.change(viewModel.design.copy(background2 = it)) }
            }
        }
        Panel.FRAMES -> Sheet({ panel = null }) {
            Text(stringResource(R.string.frame), Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
            FilterChip(
                viewModel.design.frame == 0,
                { viewModel.change(viewModel.design.copy(frame = 0)) },
                { Text(stringResource(R.string.none)) },
                Modifier.padding(horizontal = 16.dp),
            )
            Swatches(viewModel.design.frame) { viewModel.change(viewModel.design.copy(frame = it)) }
        }
        Panel.SAVE -> Sheet({ panel = null }) {
            SaveActions(viewModel, context, failed) { panel = null }
        }
        null -> Unit
    }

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

@Composable
private fun BuddyPrefill(viewModel: EditorViewModel) {
    val buddy by viewModel.buddy.collectAsStateWithLifecycle(null)
    val found = buddy ?: return
    val greeting = stringResource(
        when (found.type.builtInKey) {
            "birthday" -> R.string.greet_birthday
            "wedding_anniversary", "relationship_anniversary", "work_anniversary" -> R.string.greet_anniversary
            "marriage" -> R.string.greet_marriage
            "friendship_day" -> R.string.greet_friendship
            "graduation" -> R.string.greet_graduation
            else -> R.string.greet_other
        },
    )
    LaunchedEffect(found) { viewModel.start(buddyDesign(found.type.builtInKey, greeting, found.entity.name, viewModel.poster)) }
}

@Composable
private fun TemplatePicker(viewModel: EditorViewModel, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var shape by rememberSaveable { mutableStateOf(1080 to 1080) }
    var custom by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.background).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF2A1780)).statusBarsPadding().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = Color.White) }
            Text(stringResource(R.string.choose_template), fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
        if (viewModel.poster) {
            LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shapes) { (label, pixels) -> FilterChip(!custom && shape == pixels, { shape = pixels; custom = false }, { Text(label) }) }
                item { FilterChip(custom, { custom = true }, { Text(stringResource(R.string.custom_size)) }) }
            }
            if (custom) {
                ShapePicker(shape.first, shape.second, chips = false) { width, height -> shape = width to height }
                Text("${shape.first} × ${shape.second}", Modifier.padding(horizontal = 16.dp), color = colors.onBackground)
            }
        }
        val video = viewModel.motion == "video"
        val choices = if (viewModel.motion != null) motionTemplates.map { it.label to it.design.copy(video = video, music = if (video) it.design.music else Music.NONE) }
        else if (viewModel.poster) posterTemplates.map { it.label to it.design.resized(shape.first, shape.second) }
        else stickerTemplates.map { R.string.blank_canvas to it }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(choices) { (label, template) ->
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.aspectRatio(template.ratio).clip(MaterialTheme.shapes.medium).background(colors.surface)
                        .clickable { viewModel.start(template) },
                    contentAlignment = Alignment.Center,
                ) {
                    Preview(viewModel, template, Modifier.fillMaxSize())
                    if (template.layers.isEmpty() && !viewModel.poster && viewModel.motion == null) Text(stringResource(R.string.blank_canvas), color = Color(0xFF17124F), fontWeight = FontWeight.Bold)
                }
                if (viewModel.poster || viewModel.motion != null) Text(stringResource(label), color = colors.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
        }
    }
}

@Composable
private fun Preview(viewModel: EditorViewModel, design: Design, modifier: Modifier) {
    Canvas(modifier) { drawIntoCanvas { viewModel.renderer.draw(it.nativeCanvas, size.width.toInt(), design) } }
}

/** Tap selects; one finger moves, two fingers resize and rotate the selected item. */
@Composable
internal fun DesignCanvas(viewModel: EditorViewModel, clock: (() -> Float)? = null) {
    BoxWithConstraints {
        val ratio = viewModel.design.ratio
        val side = minOf(maxWidth, maxHeight * ratio)
        val current by rememberUpdatedState(viewModel)
        Canvas(
            Modifier.size(side, side / ratio).clip(MaterialTheme.shapes.medium)
                // Checkerboard shows which parts will be transparent.
                .drawBehind {
                    val cell = 14.dp.toPx()
                    drawRect(Color.White)
                    for (column in 0..(size.width / cell).toInt()) {
                        for (row in 0..(size.height / cell).toInt()) {
                            if ((column + row) % 2 == 0) drawRect(Color(0xFFE6E1F2), Offset(column * cell, row * cell), Size(cell, cell))
                        }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val width = size.width
                        val hit = current.design.layers.lastOrNull { layer ->
                            val box = current.renderer.bounds(layer, width, size.height)
                            // Undo the layer's rotation so the box test stays axis-aligned.
                            val angle = Math.toRadians(-layer.rotation.toDouble())
                            val dx = down.position.x - box.centerX()
                            val dy = down.position.y - box.centerY()
                            val x = dx * cos(angle) - dy * sin(angle)
                            val y = dx * sin(angle) + dy * cos(angle)
                            abs(x) <= box.width() / 2 && abs(y) <= box.height() / 2
                        }
                        // A second finger often lands outside a small item, so a miss keeps the selection until release.
                        if (hit != null) current.selectedId = hit.id
                        var moved = 0f
                        var recorded = false
                        do {
                            val event = awaitPointerEvent()
                            val pan = event.calculatePan()
                            val zoom = event.calculateZoom()
                            val turn = event.calculateRotation()
                            moved += pan.getDistance() + abs(zoom - 1f) * width + abs(turn)
                            val layer = current.selected
                            if (layer != null && moved > viewConfiguration.touchSlop) {
                                if (!recorded) current.checkpoint()
                                recorded = true
                                current.show(
                                    current.design.replace(
                                        layer.copy(
                                            x = (layer.x + pan.x / width).coerceIn(0f, 1f),
                                            y = (layer.y + pan.y / size.height).coerceIn(0f, 1f),
                                            size = (layer.size * zoom).coerceIn(0.05f, 1.5f),
                                            rotation = (layer.rotation + turn) % 360,
                                        ),
                                    ),
                                )
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (hit == null && !recorded) current.selectedId = null
                    }
                },
        ) {
            val width = size.width.toInt()
            // Reading the clock here redraws each frame without recomposing the screen.
            drawIntoCanvas { viewModel.renderer.draw(it.nativeCanvas, width, viewModel.design, clock?.invoke()) }
            viewModel.selected?.takeIf { clock == null }?.let { layer ->
                val box = viewModel.renderer.bounds(layer, width, size.height.toInt())
                rotate(layer.rotation, Offset(box.centerX(), box.centerY())) {
                    drawRect(Color(0xFF6C2BD9), Offset(box.left, box.top), Size(box.width(), box.height()), style = Stroke(2.dp.toPx()))
                }
            }
        }
    }
}

@Composable
internal fun LayerControls(layer: Layer, viewModel: EditorViewModel, onEditText: () -> Unit) {
    val isText = layer.type == LayerType.TEXT
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isText) item { TextButton(onEditText) { Text(stringResource(R.string.edit)) } }
        item { TextButton({ viewModel.change(viewModel.design.add(layer.copy(x = layer.x + 0.05f, y = layer.y + 0.05f))) }) { Text(stringResource(R.string.duplicate)) } }
        item { TextButton({ viewModel.change(viewModel.design.toFront(layer.id)) }) { Text(stringResource(R.string.to_front)) } }
        item { TextButton({ viewModel.change(viewModel.design.remove(layer.id)) }) { Text(stringResource(R.string.delete)) } }
    }
    SliderRow(R.string.size, layer.size, 0.05f..1.5f, viewModel) { layer.copy(size = it) }
    SliderRow(R.string.rotate, layer.rotation, -180f..180f, viewModel) { layer.copy(rotation = it) }
    if (!isText) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(TextFont.entries) { font ->
            val label = when (font) {
                TextFont.ROUNDED -> R.string.font_rounded
                TextFont.SANS -> R.string.font_sans
                TextFont.SERIF -> R.string.font_serif
                TextFont.HANDWRITTEN -> R.string.font_hand
            }
            FilterChip(layer.font == font, { viewModel.update { it.copy(font = font) } }, { Text(stringResource(label)) })
        }
        items(TextSide.entries) { side ->
            val label = when (side) {
                TextSide.LEFT -> R.string.align_left
                TextSide.CENTER -> R.string.align_center
                TextSide.RIGHT -> R.string.align_right
            }
            FilterChip(layer.side == side, { viewModel.update { it.copy(side = side) } }, { Text(stringResource(label)) })
        }
        item { FilterChip(layer.outline, { viewModel.update { it.copy(outline = !it.outline) } }, { Text(stringResource(R.string.outline)) }) }
    }
}

/** A whole drag is one undo step. */
@Composable
private fun SliderRow(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, viewModel: EditorViewModel, edit: (Float) -> Layer) {
    var dragging by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.padding(end = 8.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground)
        Slider(
            value.coerceIn(range),
            {
                if (!dragging) viewModel.checkpoint()
                dragging = true
                viewModel.show(viewModel.design.replace(edit(it)))
            },
            Modifier.weight(1f),
            valueRange = range,
            onValueChangeFinished = { dragging = false },
        )
    }
}

@Composable
internal fun Swatches(selected: Int, onPick: (Int) -> Unit) {
    LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(swatches) { color ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(color)
                    .border(if (selected == color.toArgb()) 4.dp else 1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .clickable { onPick(color.toArgb()) },
            )
        }
    }
}

@Composable
private fun HistoryButton(symbol: String, label: Int, enabled: Boolean, onClick: () -> Unit) {
    val description = stringResource(label)
    IconButton(onClick, Modifier.semantics { contentDescription = description }, enabled = enabled) { Text(symbol, fontSize = 24.sp, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f)) }
}

/** Preset ratios plus exact pixels, kept within what a phone can export. */
@Composable
private fun ShapePicker(width: Int, height: Int, chips: Boolean = true, onPick: (Int, Int) -> Unit) {
    var typedWidth by rememberSaveable { mutableStateOf(width.toString()) }
    var typedHeight by rememberSaveable { mutableStateOf(height.toString()) }
    val w = typedWidth.toIntOrNull()?.takeIf { it in MIN_PIXELS..MAX_PIXELS }
    val h = typedHeight.toIntOrNull()?.takeIf { it in MIN_PIXELS..MAX_PIXELS }
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (chips) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shapes) { (label, pixels) ->
                    FilterChip(width to height == pixels, { onPick(pixels.first, pixels.second) }, { Text(label) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val number = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(typedWidth, { typedWidth = it.take(4) }, Modifier.weight(1f), label = { Text(stringResource(R.string.width_px)) }, isError = w == null, keyboardOptions = number, singleLine = true)
            OutlinedTextField(typedHeight, { typedHeight = it.take(4) }, Modifier.weight(1f), label = { Text(stringResource(R.string.height_px)) }, isError = h == null, keyboardOptions = number, singleLine = true)
            TextButton({ onPick(w!!, h!!) }, enabled = w != null && h != null) { Text(stringResource(R.string.ok)) }
        }
    }
}

@Composable
internal fun Tool(symbol: String, label: Int, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(symbol, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(label), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Column(Modifier.padding(bottom = 16.dp)) { content() } }
}

@Composable
internal fun TextEntry(initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tool_text)) },
        text = { OutlinedTextField(text, { text = it.take(120) }, placeholder = { Text(stringResource(R.string.text_hint)) }, maxLines = 4) },
        confirmButton = { TextButton({ onDone(text.trim()) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SaveActions(viewModel: EditorViewModel, context: Context, failed: () -> Unit, done: () -> Unit) {
    var format by rememberSaveable { mutableStateOf(ExportFormat.PNG) }
    var sharing by rememberSaveable { mutableStateOf<String?>(null) }
    sharing?.let { path -> ShareSheet(path, viewModel.shareUri(path), format.mimeType) { sharing = null } }
    val toast = { message: Int -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val ratio = viewModel.design.ratio
        Preview(viewModel, viewModel.design, Modifier.size(minOf(200f, 200f * ratio).dp, minOf(200f, 200f / ratio).dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportFormat.entries.filter { it != if (viewModel.design.poster) ExportFormat.WEBP else ExportFormat.JPEG }.forEach { FilterChip(format == it, { format = it }, { Text(it.name) }) }
        }
        Button({
            viewModel.save(format, failed) {
                toast(R.string.saved_wishes)
                done()
            }
        }, Modifier.fillMaxWidth(), enabled = !viewModel.busy) { Text(stringResource(R.string.save_wishes)) }
        OutlinedButton({
            viewModel.save(format, failed, draft = true) {
                toast(R.string.saved_draft)
                done()
            }
        }, Modifier.fillMaxWidth(), enabled = !viewModel.busy) { Text(stringResource(R.string.save_draft)) }
        Button({
            viewModel.save(format, failed) {
                sharing = it
            }
        }, Modifier.fillMaxWidth(), enabled = !viewModel.busy) { Text(stringResource(R.string.share)) }
        // Older phones can still share the file to a gallery or files app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Button({
                viewModel.save(format, failed) {
                    viewModel.saveToGallery(it)
                    toast(R.string.saved)
                    done()
                }
            }, Modifier.fillMaxWidth(), enabled = !viewModel.busy) { Text(stringResource(R.string.save_device)) }
        }
    }
}

/** A grid of pictures; [items] pairs what gets added with what is shown. */
@Composable
internal fun PictureGrid(items: List<Pair<String, Any>>, onPick: (String) -> Unit) {
    LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.heightIn(max = 380.dp).padding(12.dp)) {
        items(items) { (key, model) ->
            AsyncImage(model, key.substringAfterLast('/').substringBefore('.').replace('_', ' '), Modifier.size(80.dp).clickable { onPick(key) }.padding(6.dp))
        }
    }
}
