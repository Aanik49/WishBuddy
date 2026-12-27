package com.wishbuddy.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.wishbuddy.R

enum class Destination(
    val route: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    HOME("home", R.string.nav_home, R.drawable.ic_home),
    STICKERS("stickers", R.string.nav_stickers, R.drawable.ic_stickers),
    CREATE("create", R.string.nav_create, R.drawable.ic_create),
    WISHES("wishes", R.string.nav_wishes, R.drawable.ic_wishes),
    BUDDIES("buddies", R.string.nav_buddies, R.drawable.ic_buddies),
}
