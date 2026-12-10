package io.github.yashkasera.alohomora.presentation.ui.screens.overview

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yashkasera.alohomora.common.AttentionItem
import io.github.yashkasera.alohomora.common.mergeAttentionItems
import io.github.yashkasera.alohomora.common.trace.toTraceSummaries
import io.github.yashkasera.alohomora.deeplink.DeepLinkStore
import io.github.yashkasera.alohomora.devtools.DevToolsDefaults
import io.github.yashkasera.alohomora.domain.repository.SpanRepository
import io.github.yashkasera.alohomora.devtools.DevToolsRuntime
import io.github.yashkasera.alohomora.devtools.NetworkRuleEngine
import io.github.yashkasera.alohomora.domain.repository.ErrorRepository
import io.github.yashkasera.alohomora.domain.repository.EventsRepository
import io.github.yashkasera.alohomora.domain.repository.TrafficRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal enum class DevConnectionStatus { Off, Disconnected, AwaitingAuth, Connected }

@Immutable
internal data class OverviewState(
    val serverEnabled: Boolean = false,
    val serverPort: String = DevToolsDefaults.DEFAULT_PORT.toString(),
    val serverError: String? = null,
    val deviceConnectionStatus: DevConnectionStatus = DevConnectionStatus.Off,
    val pendingOtp: String? = null,
    val rememberDevice: Boolean = false,
    val attentionItems: List<AttentionItem> = emptyList(),
    /** Every unviewed error and failed request, not just the ones the pager shows. */
    val attentionTotal: Long = 0L,
    val activeMockRuleCount: Int = 0,
    val trafficCount: Long = 0L,
    val errorCount: Long = 0L,
    val eventCount: Long = 0L,
    val traceCount: Long = 0L,
    val deepLinkCount: Long = 0L,
)

internal sealed class OverviewEvent {
    data class ToggleServer(val enabled: Boolean) : OverviewEvent()
    data class PortChanged(val value: String) : OverviewEvent()
    data class RememberDeviceChanged(val remember: Boolean) : OverviewEvent()
    data object ClearMockRules : OverviewEvent()
    data object MarkAttentionSeen : OverviewEvent()
}

internal class OverviewViewModel(
    private val devToolsRuntime: DevToolsRuntime,
    private val errorRepository: ErrorRepository,
    private val trafficRepository: TrafficRepository,
    private val eventsRepository: EventsRepository,
    private val spanRepository: SpanRepository,
    private val deepLinkStore: DeepLinkStore,
) : ViewModel() {

    private val _state = MutableStateFlow(OverviewState())
    val state: StateFlow<OverviewState> = _state

    init {
        viewModelScope.launch {
            devToolsRuntime.serverState.collect { serverState ->
                val status = when {
                    serverState.isRunning && serverState.hasClient && serverState.pendingOtp != null -> DevConnectionStatus.AwaitingAuth
                    serverState.isRunning && serverState.hasClient -> DevConnectionStatus.Connected
                    serverState.isRunning -> DevConnectionStatus.Disconnected
                    else -> DevConnectionStatus.Off
                }
                _state.value = _state.value.copy(
                    serverEnabled = serverState.isRunning,
                    serverPort = serverState.port?.toString() ?: _state.value.serverPort,
                    serverError = serverState.lastError,
                    deviceConnectionStatus = status,
                    pendingOtp = serverState.pendingOtp,
                    rememberDevice = serverState.rememberDevice,
                )
            }
        }
        viewModelScope.launch {
            combine(
                errorRepository.observeUnviewed(ATTENTION_PAGER_LIMIT),
                trafficRepository.observeUnviewedFailed(ATTENTION_PAGER_LIMIT),
                errorRepository.countUnviewed(),
                trafficRepository.countUnviewedFailed(),
            ) { errors, traffic, errorTotal, trafficTotal ->
                mergeAttentionItems(errors, traffic).take(ATTENTION_PAGER_LIMIT) to errorTotal + trafficTotal
            }.collect { (items, total) ->
                _state.value = _state.value.copy(attentionItems = items, attentionTotal = total)
            }
        }
        viewModelScope.launch {
            NetworkRuleEngine.activeRuleCount.collect { count ->
                _state.value = _state.value.copy(activeMockRuleCount = count)
            }
        }
        viewModelScope.launch {
            combine(
                trafficRepository.count(),
                errorRepository.count(),
                eventsRepository.count(),
            ) { traffic, errors, events ->
                Triple(traffic, errors, events)
            }.collect { (traffic, errors, events) ->
                _state.value = _state.value.copy(
                    trafficCount = traffic,
                    errorCount = errors,
                    eventCount = events,
                )
            }
        }
        viewModelScope.launch {
            // Grouped with the same function as the Traces screen: there is deliberately no SQL
            // definition of a trace on the device.
            combine(
                spanRepository.observeLatestSpans(DevToolsDefaults.SPAN_SNAPSHOT_LIMIT)
                    .map { it.toTraceSummaries().size.toLong() }
                    .flowOn(Dispatchers.Default),
                deepLinkStore.history.map { it.size.toLong() },
            ) { traces, links -> traces to links }
                .collect { (traces, links) ->
                    _state.value = _state.value.copy(traceCount = traces, deepLinkCount = links)
                }
        }
    }

    fun onEvent(event: OverviewEvent) {
        when (event) {
            is OverviewEvent.ToggleServer -> handleToggle(event.enabled)
            is OverviewEvent.RememberDeviceChanged ->
                devToolsRuntime.setRememberDevice(event.remember)

            is OverviewEvent.PortChanged -> {
                _state.value = _state.value.copy(serverPort = event.value, serverError = null)
            }

            is OverviewEvent.ClearMockRules -> NetworkRuleEngine.clear()

            is OverviewEvent.MarkAttentionSeen -> viewModelScope.launch {
                errorRepository.markAllAsViewed()
                trafficRepository.markAllFailedAsViewed()
            }
        }
    }

    private fun handleToggle(enabled: Boolean) {
        if (enabled) {
            val port = _state.value.serverPort.toIntOrNull()
            if (port == null || port <= 0) {
                _state.value =
                    _state.value.copy(serverEnabled = false, serverError = "Invalid port")
                return
            }
            try {
                val started = devToolsRuntime.start(port)
                _state.value = _state.value.copy(
                    serverEnabled = started,
                    serverError = if (started) null else "Failed to start server",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    serverEnabled = false,
                    serverError = e.message ?: "Failed to start server",
                )
            }
        } else {
            try {
                devToolsRuntime.stop()
            } catch (_: Exception) {
                /* no-op */
            }
            _state.value = _state.value.copy(serverEnabled = false)
        }
    }
}

// A pager of 50 cards was unswipeable; the total is shown on the chip instead.
private const val ATTENTION_PAGER_LIMIT = 20
