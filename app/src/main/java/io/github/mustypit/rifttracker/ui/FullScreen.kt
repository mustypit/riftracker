package io.github.mustypit.rifttracker.ui

import android.app.Activity
import android.content.ContextWrapper
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Status and navigation bars hidden (swipe to show) and the screen kept on, for the counter and goldfishing.
 * Hidden again whenever the window gets the focus: older Androids forget it while another window has it, also
 * when the phone is turned (seen on Android 9: the buttons lay over the board).
 */
@Composable
internal fun FullScreen() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        fun hide() {
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        hide()
        val focus = ViewTreeObserver.OnWindowFocusChangeListener { focused -> if (focused) hide() }
        view.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        onDispose {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
            view.keepScreenOn = false
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
