package io.github.yashkasera.alohomora.presentation.ui.screens.navigation

import androidx.compose.runtime.Composable
import io.github.yashkasera.alohomora.plugin.CustomScreenPlugin
import io.github.yashkasera.alohomora.plugin.InternalPlugin

internal object NavigationPlugin : CustomScreenPlugin, InternalPlugin {
    override val id: String
        get() = "alohomora_navigation_plugin"
    override val title: String
        get() = "Navigation Logs"
    override val description: String
        get() = "SCREEN HISTORY"

    @Composable
    override fun Content() {
        NavigationHistoryScreen()
    }
}
