package com.example.ui.camera

// =============================================================================
//  PROTEZIONE SCHERMATA FLAG_SECURE PER VIEWER "1 VISUAL" (ANTISCREENSHOT)
// =============================================================================

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun View.findDialogWindow(): Window? {
    var cur: android.view.ViewParent? = parent
    while (cur != null) {
        if (cur is DialogWindowProvider) return cur.window
        cur = cur.parent
    }
    return null
}

@Composable
fun SecureWindowEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(enabled, context, view) {
        if (!enabled) return@DisposableEffect onDispose {}

        val activityWindow = context.findActivity()?.window
        val dialogWindow = view.findDialogWindow()
        val windows = listOfNotNull(dialogWindow, activityWindow).distinct()

        val previousFlags = windows.associateWith { w ->
            (w.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        }

        windows.forEach { w ->
            w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        onDispose {
            windows.forEach { w ->
                if (previousFlags[w] == false) {
                    w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }
}
