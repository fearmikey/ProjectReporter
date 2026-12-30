package com.fearmikey.projectreporter.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Sets the status bar icon color of a full-screen dialog. A dialog has its own window, so it
 * doesn't follow the activity's status bar. Call it inside the `Dialog` content.
 *
 * @param darkIcons true when the dialog draws a light color behind the status bar.
 */
@Composable
internal fun DialogStatusBar(darkIcons: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons
    }
}
