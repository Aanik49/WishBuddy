package com.wishbuddy.feature.settings

import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Path
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wishbuddy.BuildConfig
import com.wishbuddy.R
import com.wishbuddy.feature.stickers.LocalKeyboardSetup
import com.wishbuddy.core.designsystem.Navy
import com.wishbuddy.core.designsystem.ProfilePhoto
import com.wishbuddy.data.repository.AppLanguage
import com.wishbuddy.data.repository.ThemeChoice

private enum class Popup { PROFILE, LANGUAGE, APPEARANCE, STORAGE, ABOUT, HELP, RATE, PRIVACY, TERMS }

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val made by viewModel.madeStickers.collectAsStateWithLifecycle()
    var popup by rememberSaveable { mutableStateOf<Popup?>(null) }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current

    // As in the mock the banner leaves no blank space: it grows into whatever the rows do not use.
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
      val screen = constraints.maxHeight
      Layout(
          contents = listOf<@Composable () -> Unit>(
              {
      Column {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = colors.onBackground) }
            Text(stringResource(R.string.settings), fontSize = 24.sp, color = colors.onBackground, fontWeight = FontWeight.ExtraBold)
        }

        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surface)
                .clickable { popup = Popup.PROFILE }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfilePhoto(settings.photoPath, 78.dp, stringResource(R.string.profile))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(settings.name ?: stringResource(R.string.default_name), fontSize = 20.sp, color = colors.onSurface, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.made_stickers, made), fontSize = 13.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.edit_profile), fontSize = 14.sp, color = colors.primary, fontWeight = FontWeight.Bold)
                    Icon(painterResource(R.drawable.ic_arrow), null, Modifier.padding(start = 6.dp).size(16.dp), tint = colors.primary)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        val keyboardSetup = LocalKeyboardSetup.current
        val indigo = Color(0xFF3A2FD0)
        val violet = Color(0xFFA22BD6)
        SettingRow(R.drawable.ic_language, indigo, R.string.language, stringResource(R.string.language_value)) { popup = Popup.LANGUAGE }
        SettingRow(R.drawable.ic_moon, indigo, R.string.appearance, stringResource(R.string.appearance_value)) { popup = Popup.APPEARANCE }
        SettingRow(R.drawable.ic_bell, violet, R.string.notifications) { context.openNotificationSettings() }
        SettingRow(R.drawable.ic_folder, indigo, R.string.storage_backup) {
            viewModel.measureCache()
            popup = Popup.STORAGE
        }
        SettingRow(R.drawable.ic_keyboard, violet, R.string.keyboard_title, onClick = keyboardSetup)
        SettingRow(R.drawable.ic_info, indigo, R.string.about) { popup = Popup.ABOUT }
        SettingRow(R.drawable.ic_help, indigo, R.string.help) { popup = Popup.HELP }
        SettingRow(R.drawable.ic_star, violet, R.string.rate, divider = false) { popup = Popup.RATE }

      }
              },
              { Banner() },
          ),
          modifier = Modifier.verticalScroll(rememberScrollState()),
      ) { (rowsContent, bannerContent), bounds ->
          val rows = rowsContent.first().measure(bounds.copy(minHeight = 0))
          val space = maxOf(170.dp.roundToPx(), screen - rows.height)
          val banner = bannerContent.first().measure(Constraints.fixed(bounds.maxWidth, space))
          layout(bounds.maxWidth, rows.height + space) {
              rows.place(0, 0)
              banner.place(0, rows.height)
          }
      }
    }

    val close = { popup = null }
    when (popup) {
        Popup.PROFILE -> ProfileDialog(settings.name.orEmpty(), settings.photoPath, close) { name, photo ->
            viewModel.setProfile(name, photo) { Toast.makeText(context, R.string.action_failed, Toast.LENGTH_LONG).show() }
            close()
        }
        Popup.LANGUAGE -> {
            val activity = LocalActivity.current
            ChoiceDialog(
                R.string.language,
                listOf(AppLanguage.SYSTEM to R.string.follow_phone, AppLanguage.ENGLISH to R.string.lang_english, AppLanguage.BANGLA to R.string.lang_bangla),
                settings.language, close,
            ) { language ->
                close()
                if (language != settings.language) viewModel.setLanguage(language) { activity?.recreate() }
            }
        }
        Popup.APPEARANCE -> ChoiceDialog(
            R.string.appearance,
            listOf(ThemeChoice.LIGHT to R.string.light, ThemeChoice.DARK to R.string.dark, ThemeChoice.SYSTEM to R.string.follow_phone),
            settings.theme, close,
        ) {
            viewModel.setTheme(it)
            close()
        }
        Popup.STORAGE -> {
            val bytes by viewModel.cacheBytes.collectAsStateWithLifecycle()
            InfoDialog(
                R.string.storage_backup,
                stringResource(R.string.cache_size, Formatter.formatShortFileSize(context, bytes)) + "\n\n" + stringResource(R.string.backup_text),
                close,
                R.string.clear_cache to viewModel::clearCache,
            )
        }
        Popup.ABOUT -> InfoDialog(
            R.string.about,
            stringResource(R.string.about_text) + "\n\n" + stringResource(R.string.version, BuildConfig.VERSION_NAME),
            close,
            R.string.privacy to { popup = Popup.PRIVACY },
            R.string.terms to { popup = Popup.TERMS },
        )
        Popup.HELP -> InfoDialog(R.string.help, stringResource(R.string.help_text), close)
        Popup.RATE -> InfoDialog(R.string.rate, stringResource(R.string.rate_text), close)
        Popup.PRIVACY -> InfoDialog(R.string.privacy, stringResource(R.string.privacy_text), close)
        Popup.TERMS -> InfoDialog(R.string.terms, stringResource(R.string.terms_text), close)
        null -> Unit
    }
}

@Composable
private fun Banner() {
    BoxWithConstraints(Modifier.drawBehind { leaves() }) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(150.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFFE08A), Color(0xFFFFC34D))))
                .drawBehind { leaves() },
        )
        val panda = minOf(maxHeight, 205.dp)
        Image(
            painterResource(R.drawable.panda_banner), null,
            Modifier.align(Alignment.BottomStart).padding(start = 8.dp).size(panda),
            contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter,
        )
        Box(Modifier.align(Alignment.BottomEnd).padding(start = panda + 8.dp, end = 12.dp).height(150.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.keep_spreading), fontSize = 20.sp, lineHeight = 28.sp, color = Navy, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** The mock's leaves: a tall fan behind the panda, rooted in the bottom-left corner. */
private fun DrawScope.leaves() {
    val root = Offset(10.dp.toPx(), size.height)
    val tall = minOf(size.height * 0.95f, 250.dp.toPx())
    listOf(
        Triple(-28f, 0.78f, Color(0xFF3E9B45)), Triple(4f, 1f, Color(0xFF5CB85C)),
        Triple(36f, 0.82f, Color(0xFF8BCF6E)), Triple(68f, 0.62f, Color(0xFF4CAF50)),
    ).forEach { (turn, scale, color) ->
        val length = tall * scale
        val half = length * 0.24f
        val leaf = Path().apply {
            moveTo(root.x, root.y)
            cubicTo(root.x - half * 1.5f, root.y - length * 0.35f, root.x - half, root.y - length * 0.8f, root.x, root.y - length)
            cubicTo(root.x + half, root.y - length * 0.8f, root.x + half * 1.5f, root.y - length * 0.35f, root.x, root.y)
        }
        rotate(turn, root) {
            drawPath(leaf, color)
            drawLine(Color.White.copy(alpha = 0.45f), root, Offset(root.x, root.y - length * 0.85f), 2.dp.toPx())
        }
    }
}

@Composable
private fun SettingRow(icon: Int, tint: Color, title: Int, value: String? = null, divider: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = Color.White)
        }
        Text(stringResource(title), Modifier.weight(1f).padding(start = 14.dp), fontSize = 16.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
        if (value != null) Text(value, fontSize = 13.sp, color = colors.primary)
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.padding(start = 8.dp).size(18.dp), tint = colors.primary)
    }
    if (divider) HorizontalDivider(Modifier.padding(start = 72.dp, end = 24.dp), color = colors.primary.copy(alpha = 0.12f))
}

@Composable
private fun ProfileDialog(currentName: String, photoPath: String?, onDismiss: () -> Unit, onSave: (String, Uri?) -> Unit) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    var picked by rememberSaveable { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) picked = it }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_profile)) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfilePhoto(picked ?: photoPath, 96.dp, stringResource(R.string.change_photo), Modifier.clickable { pick() })
                TextButton({ pick() }) { Text(stringResource(R.string.change_photo)) }
                OutlinedTextField(name, { name = it.take(30) }, label = { Text(stringResource(R.string.your_name)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ onSave(name, picked) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun <T> ChoiceDialog(title: Int, options: List<Pair<T, Int>>, selected: T, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(Modifier.fillMaxWidth().clickable { onSelect(value) }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(value == selected, { onSelect(value) })
                        Text(stringResource(label))
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun InfoDialog(title: Int, body: String, onDismiss: () -> Unit, vararg actions: Pair<Int, () -> Unit>) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(body)
                actions.forEach { (label, action) -> TextButton(action) { Text(stringResource(label)) } }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

private fun Context.openNotificationSettings() =
    startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, packageName))
