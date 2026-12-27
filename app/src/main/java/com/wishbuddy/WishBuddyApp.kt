package com.wishbuddy

import android.app.Application
import android.os.Build
import com.wishbuddy.data.buddy.scheduleReminders
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class WishBuddyApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        scheduleReminders(this)
    }

    // Adds animated GIF playback to Coil.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
            }
            .build()
}
