package io.github.mustypit.rifttracker.ui

import android.app.Activity
import androidx.compose.runtime.mutableStateListOf
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView

/** The phone is on its side: screens put their parts beside each other instead of under each other. */
@Composable
internal fun isSideways() = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * On its side, the app keeps clear of the camera and of navigation buttons down a side. Beside the camera, and behind the
 * clock and battery, it's paper, or black on a dark screen ([StatusIcons]).
 */
@Composable
internal fun Modifier.sidewaysRoom(): Modifier = (if (StatusIcons.white == true) C.Black else C.Paper).let { edge ->
    background(edge)
        // First: before Android 11 the camera's side also counts as a navigation bar.
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .background(C.Paper) // shows through Android's own strip behind the navigation buttons
        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
        .background(edge)
        .windowInsetsPadding(WindowInsets.statusBars)
        .background(C.Paper)
}

/** White or dark clock and battery for the screen on top; without a wish, they follow the theme. */
internal object StatusIcons {
    private val wishes = mutableStateListOf<Pair<Any, Boolean>>()
    val white: Boolean? get() = wishes.lastOrNull()?.second

    /** While it's on screen: [white] ones (over art, on dark screens), or the theme's again on something opened over that. */
    @Composable
    fun Wish(white: Boolean) = DisposableEffect(white) {
        val mine = Any() to white
        wishes += mine
        onDispose { wishes.removeAll { it.first === mine.first } }
    }
}

/** Keeps the screen upright however the phone is held, for the counter (owner: scoring is always upright). */
@Composable
internal fun KeepUpright() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Not while Android recreates the activity to turn it: letting go then would turn it back on its side.
        onDispose { if (activity?.isChangingConfigurations == false) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}
