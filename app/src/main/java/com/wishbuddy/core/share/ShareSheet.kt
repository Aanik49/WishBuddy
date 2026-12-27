package com.wishbuddy.core.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil3.compose.AsyncImage
import com.wishbuddy.R
import java.io.File

/** The apps on the mock; each shows only when installed. Listed in the manifest's <queries> too. */
private val targets = listOf("com.whatsapp", "com.facebook.orca", "com.facebook.katana", "com.instagram.android")

/** Sends one picture to [packageName], or to the system chooser when it is null. */
private fun Context.send(uri: Uri, mimeType: String, packageName: String?) {
    val send = Intent(Intent.ACTION_SEND).setType(mimeType).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage(packageName)
    send.clipData = ClipData.newRawUri(null, uri)
    try {
        startActivity(if (packageName == null) Intent.createChooser(send, null) else send)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, R.string.action_failed, Toast.LENGTH_LONG).show()
    }
}

/** "Share Your Wish", as on the mock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(path: String, uri: Uri, mimeType: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps = remember {
        val packages = context.packageManager
        targets.mapNotNull { name ->
            runCatching {
                val info = packages.getApplicationInfo(name, 0)
                Triple(name, packages.getApplicationLabel(info).toString(), packages.getApplicationIcon(info).toBitmap(144, 144).asImageBitmap())
            }.getOrNull()
        }
    }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.share_title), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            AsyncImage(File(path), null, Modifier.size(180.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                apps.forEach { (name, label, icon) ->
                    Column(Modifier.clickable { context.send(uri, mimeType, name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(icon, null, Modifier.size(48.dp))
                        Text(label, fontSize = 11.sp)
                    }
                }
            }
            Column(Modifier.clickable { context.send(uri, mimeType, null) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                    Text("•••", fontWeight = FontWeight.ExtraBold)
                }
                Text(stringResource(R.string.more_options), fontSize = 11.sp)
            }
            Button(
                onDismiss, Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface),
            ) { Text(stringResource(R.string.cancel)) }
        }
    }
}
