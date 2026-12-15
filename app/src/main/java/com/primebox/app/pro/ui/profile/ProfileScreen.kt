package com.primebox.app.pro.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.primebox.app.pro.ui.settings.SettingsRootScreen

@Composable
fun ProfileScreen(
    onNavigateToPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsRootScreen(
        onNavigateToPage = onNavigateToPage,
        modifier = modifier
    )
}
