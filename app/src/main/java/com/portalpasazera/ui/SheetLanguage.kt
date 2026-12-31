package com.portalpasazera.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

// Material sheets get their own window and may inherit the activity's startup locale.
@Composable
internal fun sheetLanguage(content: @Composable ColumnScope.() -> Unit): @Composable ColumnScope.() -> Unit {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return {
        CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides configuration) {
            content()
        }
    }
}
