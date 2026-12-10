package io.github.yashkasera.alohomora.presentation.ui.screens.deeplinks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import io.github.yashkasera.alohomora.deeplink.DeepLinkStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class DeepLinksState(
    val input: String = "",
    val error: String? = null,
    val history: List<DeepLinkVisit> = emptyList(),
    val catalog: List<DeepLinkDef> = emptyList(),
    val showClearConfirmation: Boolean = false,
)

internal class DeepLinksViewModel(private val store: DeepLinkStore) : ViewModel() {
    private val input = MutableStateFlow("")
    private val error = MutableStateFlow<String?>(null)
    private val showClearConfirmation = MutableStateFlow(false)

    val state: StateFlow<DeepLinksState> = combine(
        input,
        error,
        store.history,
        store.catalog,
        showClearConfirmation,
    ) { input, error, history, catalog, confirm ->
        DeepLinksState(input, error, history, catalog, confirm)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeepLinksState())

    fun setInput(value: String) {
        input.value = value
        error.value = null
    }

    // A saved link with params fills the field with an example to edit, never fires a template.
    fun fill(def: DeepLinkDef) = setInput(def.examples.firstOrNull() ?: def.uriTemplate)

    fun open(url: String = input.value) {
        if (url != input.value) setInput(url)
        viewModelScope.launch { error.value = store.open(url) }
    }

    fun remove(url: String) {
        viewModelScope.launch { store.remove(url) }
    }

    fun showClearConfirmation(show: Boolean) {
        showClearConfirmation.value = show
    }

    fun clearHistory() {
        showClearConfirmation.value = false
        viewModelScope.launch { store.remove(null) }
    }
}
