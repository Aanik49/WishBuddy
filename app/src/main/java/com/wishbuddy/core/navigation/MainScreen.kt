package com.wishbuddy.core.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wishbuddy.feature.buddies.BuddyViewModel
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.wishbuddy.feature.buddies.BuddyFormScreen
import com.wishbuddy.feature.buddies.BuddyListScreen
import com.wishbuddy.feature.buddies.CreateForDialog
import com.wishbuddy.feature.create.CreateScreen
import com.wishbuddy.feature.home.HomeScreen
import com.wishbuddy.feature.mywishes.MyWishesScreen
import com.wishbuddy.feature.stickereditor.EditorScreen
import com.wishbuddy.feature.settings.SettingsScreen
import com.wishbuddy.feature.stickers.GalleryScreen
import com.wishbuddy.data.repository.StickerFilter
import com.wishbuddy.feature.keyboard.KeyboardSetupScreen
import com.wishbuddy.feature.stickers.LocalKeyboardSetup
import com.wishbuddy.feature.stickers.StickersViewModel

private const val SETTINGS = "settings"
private const val KEYBOARD = "keyboard"
private const val EDITOR = "editor"
private const val BUDDY = "buddy"

@Composable
fun MainScreen(openBuddy: Long = 0, onBuddyOpened: () -> Unit = {}, stickers: StickersViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    var createFor by rememberSaveable { mutableStateOf(0L) }
    val entry by navController.currentBackStackEntryAsState()
    val current = Destination.entries.find { it.route == entry?.destination?.route } ?: Destination.HOME

    fun open(destination: Destination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun editor(project: Long = 0, poster: Boolean = false, buddy: Long = 0, motion: String = "") {
        navController.navigate("$EDITOR/$project?poster=$poster&buddy=$buddy&motion=$motion")
    }

    // A tapped reminder asks what to make, then opens the studio prefilled.
    LaunchedEffect(openBuddy) {
        if (openBuddy != 0L) {
            createFor = openBuddy
            onBuddyOpened()
        }
    }
    if (createFor != 0L) {
        val buddies: BuddyViewModel = hiltViewModel()
        val all by buddies.buddies.collectAsStateWithLifecycle()
        all?.find { it.entity.id == createFor }?.let { buddy ->
            CreateForDialog(buddy.entity.name, { createFor = 0 }) { poster ->
                createFor = 0
                editor(poster = poster, buddy = buddy.entity.id)
            }
        }
    }

    // Screens with a purple header need white status icons; the rest follow the theme.
    val view = LocalView.current
    val route = entry?.destination?.route
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    LaunchedEffect(route, darkTheme) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val purple = route == null || route.startsWith(EDITOR) ||
            route in listOf(Destination.HOME.route, Destination.STICKERS.route, Destination.WISHES.route, Destination.BUDDIES.route)
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme && !purple
    }

    // Fade through: the old page is gone before the new one appears, so the two never overlap.
    val enter = fadeIn(tween(160, delayMillis = 60))
    val exit = fadeOut(tween(60))
    val showBar = route == null || Destination.entries.any { it.route == route }
    val barPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BarSpace

    // Pages fill the whole screen and the bar floats above them, so nothing resizes when it hides.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box {
      CompositionLocalProvider(LocalBarPadding provides barPadding, LocalKeyboardSetup provides { navController.navigate(KEYBOARD) }) {
        NavHost(
            navController,
            Destination.HOME.route,
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { enter },
            popExitTransition = { exit },
        ) {
            composable(Destination.HOME.route) {
                HomeScreen(
                    stickers,
                    onOpenStickers = {
                        stickers.setFilter(it)
                        open(Destination.STICKERS)
                    },
                    onCreate = { open(Destination.CREATE) },
                    onSettings = { navController.navigate(SETTINGS) },
                    onBuddies = { open(Destination.BUDDIES) },
                    onBuddy = { createFor = it },
                    onWishes = { open(Destination.WISHES) },
                )
            }
            composable(Destination.STICKERS.route) { GalleryScreen(stickers, onBack = { open(Destination.HOME) }) }
            composable(SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
            composable(KEYBOARD) { KeyboardSetupScreen(onBack = { navController.popBackStack() }) }
            composable(Destination.CREATE.route) {
                CreateScreen(
                    onSticker = { editor() }, onPoster = { editor(poster = true) },
                    onGif = { editor(motion = "gif") }, onVideo = { editor(motion = "video") },
                )
            }
            composable(Destination.WISHES.route) {
                val all by stickers.stickers.collectAsStateWithLifecycle()
                MyWishesScreen(
                    all,
                    onBack = { open(Destination.HOME) },
                    onEdit = { editor(project = it) },
                    onCreate = { open(Destination.CREATE) },
                    onCategory = {
                        stickers.setFilter(StickerFilter(category = it))
                        open(Destination.STICKERS)
                    },
                )
            }
            composable(Destination.BUDDIES.route) {
                BuddyListScreen(
                    onEdit = { navController.navigate("$BUDDY/$it") },
                    onCreateFor = { buddy, poster -> editor(poster = poster, buddy = buddy) },
                )
            }
            composable("$BUDDY/{id}") { entry ->
                BuddyFormScreen(entry.arguments?.getString("id")?.toLongOrNull() ?: 0, onClose = { navController.popBackStack() })
            }
            composable("$EDITOR/{projectId}?poster={poster}&buddy={buddy}&motion={motion}") { EditorScreen(onClose = { navController.popBackStack() }) }
        }
      }
        AnimatedVisibility(showBar, Modifier.align(Alignment.BottomCenter), enter = enter, exit = exit) {
            CurvedNavBar(current, ::open)
        }
      }
    }
}
