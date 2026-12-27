package com.wishbuddy.feature

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wishbuddy.R
import com.wishbuddy.core.designsystem.Baloo

/** The art holds the panda and lettering; the tagline is placed by screen height to sit below them. */
@Composable
fun SplashScreen() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.splash_art),
            contentDescription = stringResource(R.string.mascot_description),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxWidth().height(96.dp).offset(y = maxHeight * 0.76f - 48.dp).padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.tagline),
                color = Color.White,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontFamily = Baloo,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color(0x99150A5C), blurRadius = 12f)),
            )
        }
    }
}
