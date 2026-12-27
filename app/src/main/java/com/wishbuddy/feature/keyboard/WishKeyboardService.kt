package com.wishbuddy.feature.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.wishbuddy.core.designsystem.WishBuddyTheme
import com.wishbuddy.data.repository.SettingsRepository
import com.wishbuddy.data.repository.Sticker
import com.wishbuddy.data.repository.StickerRepository
import com.wishbuddy.data.repository.ThemeChoice
import com.wishbuddy.localised
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the panel says after a sticker could not go straight into the chat. */
sealed interface Notice {
    data class Copied(val uri: Uri, val mime: String) : Notice
    data object Failed : Notice
}

/**
 * The optional sticker keyboard. It never reads what is in the text field and keeps nothing that is
 * typed: the letters on its own search keys only filter stickers.
 */
@AndroidEntryPoint
class WishKeyboardService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner {
    @Inject lateinit var repository: StickerRepository

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = savedState.savedStateRegistry

    private var notice by mutableStateOf<Notice?>(null)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localised())

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onCreateInputView(): View {
        // Compose looks these up from the window's root, not from the view it is in.
        window.window!!.decorView.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            setContent {
                val settings by remember { SettingsRepository(applicationContext).settings }.collectAsStateWithLifecycle(null)
                val stickers by remember { repository.stickers }.collectAsStateWithLifecycle(emptyList())
                val choice = settings?.theme ?: ThemeChoice.LIGHT
                WishBuddyTheme(if (choice == ThemeChoice.SYSTEM) isSystemInDarkTheme() else choice == ThemeChoice.DARK) {
                    KeyboardPanel(
                        stickers = stickers,
                        notice = notice,
                        onPick = ::send,
                        onFavorite = { launch { repository.setFavorite(it.id, !it.isFavorite) } },
                        onShare = ::share,
                        onSwitch = ::switchKeyboard,
                        onDelete = { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) },
                    )
                }
            }
        }
    }

    // A full screen editor would push the sticker panel off small screens.
    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!restarting) notice = null
    }

    override fun onWindowShown() {
        super.onWindowShown()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onDestroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    private fun send(sticker: Sticker) {
        val field = currentInputEditorInfo ?: return
        launch {
            val mime = pickMime(sticker.mimeType, EditorInfoCompat.getContentMimeTypes(field))
            val type = mime ?: sticker.mimeType
            val uri = repository.shareUri(sticker, asPng = type != sticker.mimeType)
            // The user may have moved to another field while the file was being written.
            val connection = currentInputConnection.takeIf { currentInputEditorInfo === field }
            val inserted = mime != null && connection != null && InputConnectionCompat.commitContent(
                connection,
                field,
                InputContentInfoCompat(uri, ClipDescription(sticker.name, arrayOf(mime)), null),
                InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                null,
            )
            if (inserted) {
                notice = null
            } else {
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(contentResolver, sticker.name, uri))
                notice = Notice.Copied(uri, type)
            }
            repository.markUsed(sticker.id)
        }
    }

    private fun share(uri: Uri, mime: String) {
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun switchKeyboard() {
        val switched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && switchToPreviousInputMethod()
        if (!switched) getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private fun launch(action: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Keyboard", "Sticker action failed", e)
                notice = Notice.Failed
            }
        }
    }
}
