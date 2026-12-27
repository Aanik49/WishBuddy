package com.wishbuddy.feature.create

import com.wishbuddy.core.navigation.LocalBarPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Navy

private class Mode(val title: Int, val subtitle: Int, val icon: Int, val start: Color, val end: Color)

private val modes = listOf(
    Mode(R.string.create_sticker, R.string.sticker_sub, R.drawable.icon_smiley, Color(0xFF9B4DFF), Color(0xFF6C2BD9)),
    Mode(R.string.create_poster, R.string.poster_sub, R.drawable.icon_poster, Color(0xFFFF4D97), Color(0xFFE11D6C)),
    Mode(R.string.create_gif, R.string.gif_sub, R.drawable.icon_gif, Color(0xFF35D07F), Color(0xFF12A45C)),
    Mode(R.string.create_video, R.string.video_sub, R.drawable.icon_video, Color(0xFFFFB03A), Color(0xFFF58A12)),
)

@Composable
fun CreateScreen(onSticker: () -> Unit, onPoster: () -> Unit) {
    var soon by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFC75A), Color(0xFFFFE3A8), Color(0xFFFFF1D6))))
            .verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)
            .padding(bottom = LocalBarPadding.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.create_title), color = Navy, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(R.string.create_subtitle), color = Navy, fontSize = 15.sp, textAlign = TextAlign.Center)
        Image(painterResource(R.drawable.panda_painter), null, Modifier.size(180.dp))
        modes.forEach { mode ->
            Row(
                Modifier.fillMaxWidth().shadow(6.dp, MaterialTheme.shapes.medium)
                    .background(Brush.horizontalGradient(listOf(mode.start, mode.end)), MaterialTheme.shapes.medium)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        when (mode.title) {
                            R.string.create_sticker -> onSticker()
                            R.string.create_poster -> onPoster()
                            else -> soon = mode.title
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(mode.icon), null, Modifier.size(52.dp))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(stringResource(mode.title), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(stringResource(mode.subtitle), color = Color.White, fontSize = 13.sp)
                }
            }
        }
        Text(stringResource(R.string.lets_create) + " ✏️", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    }
    soon?.let { title ->
        AlertDialog(
            onDismissRequest = { soon = null },
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(R.string.soon_create)) },
            confirmButton = { TextButton({ soon = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}
