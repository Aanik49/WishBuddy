package com.wishbuddy.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.wishbuddy.R

/** Each category has its own colours so the app is not purple everywhere. */
enum class Category(val key: String, @StringRes val label: Int, val color: Color, @DrawableRes val icon: Int) {
    BIRTHDAY("birthday", R.string.cat_birthday, Color(0xFFE8327A), R.drawable.icon_birthday),
    LOVE("love", R.string.cat_love, Color(0xFFFF6F61), R.drawable.icon_love),
    FUNNY("funny", R.string.cat_funny, Color(0xFFF97316), R.drawable.icon_funny),
    GOOD_MORNING("good_morning", R.string.cat_good_morning, Color(0xFFF59E0B), R.drawable.icon_morning),
    GOOD_NIGHT("good_night", R.string.cat_good_night, Color(0xFF2E3A8C), R.drawable.icon_night),
    FRIENDSHIP("friendship", R.string.cat_friendship, Color(0xFFF0556B), R.drawable.icon_friendship),
    THANK_YOU("thank_you", R.string.cat_thank_you, Color(0xFF0F9D8A), R.drawable.icon_flowers),
    CONGRATULATIONS("congratulations", R.string.cat_congratulations, Color(0xFF7C3AED), R.drawable.icon_trophy),
    EID("eid", R.string.cat_eid, Color(0xFF047857), R.drawable.icon_mosque),
    RAMADAN("ramadan", R.string.cat_ramadan, Color(0xFF065F46), R.drawable.icon_lantern),
    ANNIVERSARY("anniversary", R.string.cat_anniversary, Color(0xFFBE185D), R.drawable.icon_gift),
    WEDDING("wedding", R.string.cat_wedding, Color(0xFF9D174D), R.drawable.icon_rings),
    ISLAMIC("islamic", R.string.cat_islamic, Color(0xFFB7862A), R.drawable.icon_mosque),
    MOTIVATION("motivation", R.string.cat_motivation, Color(0xFF1D4ED8), R.drawable.icon_motivation),
    SORRY("sorry", R.string.cat_sorry, Color(0xFF4F46E5), R.drawable.icon_sorry),
    GET_WELL("get_well", R.string.cat_get_well, Color(0xFF0D9488), R.drawable.icon_getwell),
}
