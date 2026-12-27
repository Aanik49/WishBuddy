package com.wishbuddy.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wishbuddy.R
import java.io.File

/** The user's picture, or the panda until they choose one. */
@Composable
fun ProfilePhoto(path: Any?, size: Dp, description: String?, modifier: Modifier = Modifier) {
    AsyncImage(
        model = when (path) {
            null -> R.drawable.panda_head
            is String -> File(path)
            else -> path
        },
        contentDescription = description,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(CircleShape).background(Color(0xFFEDE4FF)).border(2.dp, Color.White, CircleShape),
    )
}
