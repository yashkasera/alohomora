package io.github.yashkasera.alohomora.desktop.data.devtools

import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.desktop.domain.config.ConfigKind
import io.github.yashkasera.alohomora.desktop.domain.config.ConfigScope
import io.github.yashkasera.alohomora.desktop.domain.config.ConfigStore
import io.github.yashkasera.alohomora.desktop.domain.repository.DevToolsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

// The desktop owns the catalog; the phone keeps a read-only copy in memory. Pushed on every
// connect (deepLinkSupported flips back to true) and whenever the catalog is edited.
internal class DeepLinkCatalogSync(
    private val repository: DevToolsRepository,
    private val configStore: ConfigStore,
    catalogEdits: Flow<Any?>,
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val teamPulls = MutableStateFlow(0)

    init {
        scope.launch {
            combine(repository.deepLinkSupported, catalogEdits, teamPulls) { supported, _, _ -> supported }
                .collectLatest { supported ->
                    if (supported) repository.setDeepLinkCatalog(loadCatalog())
                }
        }
    }

    private suspend fun loadCatalog(): List<DeepLinkDef> =
        (
            configStore.list(ConfigKind.DeepLinks, ConfigScope.LOCAL) +
                configStore.list(ConfigKind.DeepLinks, ConfigScope.TEAM)
            ).map { it.value }.distinctBy { it.id }

    /** A team-repo pull changes TEAM defs without touching the editor's state. */
    fun onTeamCatalogChanged() {
        teamPulls.value++
    }

    fun close() = scope.cancel()
}
