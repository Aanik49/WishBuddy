package com.wishbuddy.feature.keyboard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ContentInfoCompat
import androidx.core.view.OnReceiveContentListener
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.wishbuddy.R

private fun Context.keyboardEnabled() = getSystemService(InputMethodManager::class.java)
    .enabledInputMethodList.any { it.component == ComponentName(this, WishKeyboardService::class.java) }

/** How to turn the keyboard on, what it does with typing, and a field to try it in. */
@Composable
fun KeyboardSetupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(context.keyboardEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = context.keyboardEnabled() }
    var received by remember { mutableStateOf<Uri?>(null) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = colors.onBackground) }
            Text(stringResource(R.string.keyboard_title), color = colors.onBackground, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.keyboard_intro), color = colors.onBackground)
            Button({ context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }, Modifier.fillMaxWidth()) {
                Text(stringResource(if (enabled) R.string.keyboard_enabled else R.string.keyboard_enable))
            }
            Button({ context.getSystemService(InputMethodManager::class.java).showInputMethodPicker() }, Modifier.fillMaxWidth(), enabled = enabled) {
                Text(stringResource(R.string.keyboard_choose))
            }
            Text(stringResource(R.string.keyboard_try), color = colors.onBackground, fontWeight = FontWeight.Bold)
            val hint = stringResource(R.string.keyboard_try_hint)
            val textColor = colors.onBackground.toArgb()
            // A plain EditText: it can say it takes pictures, which is what a chat app does.
            AndroidView(
                { viewContext ->
                    EditText(viewContext).apply {
                        this.hint = hint
                        setTextColor(textColor)
                        setHintTextColor(textColor and 0x00FFFFFF or 0x80000000.toInt())
                        ViewCompat.setOnReceiveContentListener(
                            this,
                            arrayOf("image/*"),
                            OnReceiveContentListener { _, payload ->
                                val split = payload.partition { it.uri != null }
                                split.first?.let { content: ContentInfoCompat -> received = content.clip.getItemAt(0).uri }
                                split.second
                            },
                        )
                    }
                },
                Modifier.fillMaxWidth(),
            )
            received?.let { AsyncImage(it, stringResource(R.string.keyboard_try), Modifier.size(160.dp).align(Alignment.CenterHorizontally)) }
            Text(stringResource(R.string.keyboard_support_note), color = colors.onSurfaceVariant, fontSize = 13.sp)
            Text(stringResource(R.string.keyboard_privacy_title), color = colors.onBackground, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.keyboard_privacy), Modifier.padding(bottom = 24.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}
