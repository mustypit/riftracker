package io.github.mustypit.rifttracker.ui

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration

/** The phone is on its side: screens put their parts beside each other instead of under each other. */
@Composable
internal fun isSideways() = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * On its side, the app keeps clear of the camera and of navigation buttons down a side. Beside the camera it's black,
 * as in goldfishing, and so is the strip behind the (white) clock and battery.
 */
@Composable
internal fun Modifier.sidewaysRoom(): Modifier = this
    .background(C.Black)
    // First: before Android 11 the camera's side also counts as a navigation bar.
    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    .background(C.Paper) // shows through Android's own strip behind the navigation buttons
    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
    .background(C.Black)
    .windowInsetsPadding(WindowInsets.statusBars)
    .background(C.Paper)
