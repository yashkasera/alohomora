package io.github.yashkasera.alohomora.desktop.app

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import io.github.yashkasera.alohomora.desktop.data.devtools.DeepLinkCatalogSync
import io.github.yashkasera.alohomora.desktop.data.adb.AdbRepositoryImpl
import io.github.yashkasera.alohomora.desktop.data.config.ConfigStoreFacade
import io.github.yashkasera.alohomora.desktop.data.devtools.DevToolsRemoteDataSource
import io.github.yashkasera.alohomora.desktop.data.devtools.DevToolsRepositoryImpl
import io.github.yashkasera.alohomora.desktop.data.local.BuildMetadataStore
import io.github.yashkasera.alohomora.desktop.data.local.CacheRepositoryImpl
import io.github.yashkasera.alohomora.desktop.data.local.CacheStore
import io.github.yashkasera.alohomora.desktop.data.local.DatabaseRepositoryImpl
import io.github.yashkasera.alohomora.desktop.data.local.DatabaseSnapshotStore
import io.github.yashkasera.alohomora.desktop.data.local.ErrorStore
import io.github.yashkasera.alohomora.desktop.data.local.EventStore
import io.github.yashkasera.alohomora.desktop.data.local.FeatureFlagStore
import io.github.yashkasera.alohomora.desktop.data.local.GitHistoryStore
import io.github.yashkasera.alohomora.desktop.data.local.MockSessionStore
import io.github.yashkasera.alohomora.desktop.data.local.PluginDataStore
import io.github.yashkasera.alohomora.desktop.data.local.ReplayStore
import io.github.yashkasera.alohomora.desktop.data.local.SpanStore
import io.github.yashkasera.alohomora.desktop.data.local.TrafficStore
import io.github.yashkasera.alohomora.desktop.data.logcat.LogcatRepositoryImpl
import io.github.yashkasera.alohomora.desktop.domain.service.SlackShareService
import io.github.yashkasera.alohomora.desktop.domain.usecase.ClearLogcatUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.ConnectDevToolsUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.DeactivateDeviceUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.DisconnectDevToolsUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.EvaluateJourneyUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.InstallApkUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.ObserveLogcatUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RefreshDevicesUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.ReplayTrafficUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestCacheDeleteUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestCacheRefreshUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestCacheUpdateUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestCacheValueUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestDatabaseSchemaUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestDatabaseTableUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestDatabaseUpdateUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RequestInitialStateUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RunAdbCommandUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.SelectDeviceUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.StartLogcatUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.StopLogcatUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.SwitchDevToolsDeviceUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.UninstallPackageUseCase
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.CacheViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DatabaseViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DevToolsViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DevicesViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.EventsViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.FeatureFlagViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.JourneyViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.LogcatViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.NetworkRulesViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.PluginDataViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.TracesViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.TrafficViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class DesktopAppComposition(
    sharedAdbRepository: io.github.yashkasera.alohomora.desktop.domain.repository.AdbRepository? = null,
    sharedConfigRepoManager: io.github.yashkasera.alohomora.desktop.data.config.ConfigRepoManager? = null,
) {
    val devicesViewModel: DevicesViewModel

    /**
     * Shared by every window, because it owns the adb forwards that keep two devices off one host
     * port. The view model over it is per window: sharing that too sent one window's snackbars,
     * dashboard and developer options to every other.
     */
    val adbRepository: io.github.yashkasera.alohomora.desktop.domain.repository.AdbRepository
    val devToolsViewModel: DevToolsViewModel
    val logcatViewModel: LogcatViewModel
    val databaseViewModel: DatabaseViewModel
    val cacheViewModel: CacheViewModel
    val featureFlagsViewModel: FeatureFlagViewModel
    val pluginDataViewModel: PluginDataViewModel
    val tracesViewModel: TracesViewModel
    val eventsViewModel: EventsViewModel
    val trafficViewModel: TrafficViewModel
    val networkRulesViewModel: NetworkRulesViewModel
    val journeyViewModel: JourneyViewModel
    val deepLinkCatalogViewModel: io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DeepLinkCatalogViewModel
    private val deepLinkCatalogSync: DeepLinkCatalogSync
    val configRepoViewModel: io.github.yashkasera.alohomora.desktop.presentation.viewmodel.ConfigRepoViewModel

    /** The config repo is one global clone, so this is app-scoped and shared across windows. */
    val configRepoManager: io.github.yashkasera.alohomora.desktop.data.config.ConfigRepoManager

    /** App-scoped config store (LOCAL + the shared team clone), exposed for the MCP server. */
    val configStore: io.github.yashkasera.alohomora.desktop.domain.config.ConfigStore

    /** True when this composition created the config-repo manager and must shut it down. */
    private val ownsConfigRepoManager: Boolean = sharedConfigRepoManager == null

    /** Everything [close] has to release. Held so per-window teardown is complete. */
    /**
     * This window's captured data, exposed read-only for the app-scoped MCP server.
     *
     * The MCP server is one listener for the whole app but data is per-device-window, so
     * [io.github.yashkasera.alohomora.desktop.mcp.DeviceSessionRegistry] pulls this off each open
     * session. Returns the interface, not the impl, so nothing outside this class can mutate device
     * state through it.
     */
    val devToolsRepository: io.github.yashkasera.alohomora.desktop.domain.repository.DevToolsRepository
        field: DevToolsRepositoryImpl

    private val slackHttpClientRef: HttpClient


    init {
        val eventStore = EventStore()
        val errorStore = ErrorStore()
        val spanStore = SpanStore()
        val trafficStore = TrafficStore()
        val databaseSnapshotStore = DatabaseSnapshotStore()
        val cacheStore = CacheStore()
        val featureFlagStore = FeatureFlagStore()
        val pluginDataStore = PluginDataStore()
        val buildMetadataStore = BuildMetadataStore()
        val gitHistoryStore = GitHistoryStore()
        val replayStore = ReplayStore()

        val devToolsRepository = DevToolsRepositoryImpl(
            remoteDataSource = DevToolsRemoteDataSource(),
            eventStore = eventStore,
            errorStore = errorStore,
            spanStore = spanStore,
            trafficStore = trafficStore,
            databaseStore = databaseSnapshotStore,
            cacheStore = cacheStore,
            featureFlagStore = featureFlagStore,
            pluginDataStore = pluginDataStore,
            buildMetadataStore = buildMetadataStore,
            gitHistoryStore = gitHistoryStore,
            replayStore = replayStore,
        )

        this.devToolsRepository = devToolsRepository

        val adbRepository = sharedAdbRepository ?: AdbRepositoryImpl()
        this.adbRepository = adbRepository
        val logcatRepository = LogcatRepositoryImpl()
        val databaseRepository =
            DatabaseRepositoryImpl(
                databaseSnapshotStore,
            )
        val cacheRepository = CacheRepositoryImpl(cacheStore)

        val connectDevToolsUseCase = ConnectDevToolsUseCase(devToolsRepository)
        val disconnectDevToolsUseCase = DisconnectDevToolsUseCase(devToolsRepository)
        val switchDevToolsDeviceUseCase = SwitchDevToolsDeviceUseCase(devToolsRepository)
        val requestInitialStateUseCase = RequestInitialStateUseCase(devToolsRepository)
        val requestDatabaseSchemaUseCase = RequestDatabaseSchemaUseCase(devToolsRepository)
        val requestDatabaseTableUseCase = RequestDatabaseTableUseCase(devToolsRepository)
        val requestDatabaseUpdateUseCase = RequestDatabaseUpdateUseCase(devToolsRepository)
        val requestCacheValueUseCase = RequestCacheValueUseCase(devToolsRepository)
        val requestCacheUpdateUseCase = RequestCacheUpdateUseCase(devToolsRepository)
        val requestCacheDeleteUseCase = RequestCacheDeleteUseCase(devToolsRepository)
        val requestCacheRefreshUseCase = RequestCacheRefreshUseCase(devToolsRepository)
        val replayTrafficUseCase = ReplayTrafficUseCase(devToolsRepository)

        val observeLogcatUseCase = ObserveLogcatUseCase(logcatRepository)
        val startLogcatUseCase = StartLogcatUseCase(logcatRepository)
        val stopLogcatUseCase = StopLogcatUseCase()
        val clearLogcatUseCase = ClearLogcatUseCase(logcatRepository)

        // Platform default trust, deliberately. This client carries the Slack webhook URL, which
        // is itself the credential, plus shared cURL text that can hold tokens; a trust-all
        // manager handed both to anyone able to present a certificate on the path.
        val slackHttpClient = HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
        slackHttpClientRef = slackHttpClient
        val slackShareService = SlackShareService(slackHttpClient)

        devicesViewModel = DevicesViewModel(
            repository = adbRepository,
            refreshDevicesUseCase = RefreshDevicesUseCase(adbRepository),
            selectDeviceUseCase = SelectDeviceUseCase(adbRepository),
            deactivateDeviceUseCase = DeactivateDeviceUseCase(adbRepository),
            runAdbCommandUseCase = RunAdbCommandUseCase(adbRepository),
            installApkUseCase = InstallApkUseCase(adbRepository),
            uninstallPackageUseCase = UninstallPackageUseCase(adbRepository),
        )

        devToolsViewModel = DevToolsViewModel(
            repository = devToolsRepository,
            connectUseCase = connectDevToolsUseCase,
            disconnectUseCase = disconnectDevToolsUseCase,
            switchDeviceUseCase = switchDevToolsDeviceUseCase,
            requestInitialStateUseCase = requestInitialStateUseCase,
            requestDatabaseSchemaUseCase = requestDatabaseSchemaUseCase,
            requestDatabaseTableUseCase = requestDatabaseTableUseCase,
            requestCacheValueUseCase = requestCacheValueUseCase,
            replayTrafficUseCase = replayTrafficUseCase,
            slackShareService = slackShareService,
        )

        logcatViewModel = LogcatViewModel(
            repository = logcatRepository,
            observeLogcatUseCase = observeLogcatUseCase,
            startLogcatUseCase = startLogcatUseCase,
            stopLogcatUseCase = stopLogcatUseCase,
            clearLogcatUseCase = clearLogcatUseCase,
        )

        databaseViewModel = DatabaseViewModel(
            repository = databaseRepository,
            requestDatabaseSchemaUseCase = requestDatabaseSchemaUseCase,
            requestDatabaseTableUseCase = requestDatabaseTableUseCase,
            requestDatabaseUpdateUseCase = requestDatabaseUpdateUseCase,
        )

        cacheViewModel = CacheViewModel(
            repository = cacheRepository,
            requestCacheValueUseCase = requestCacheValueUseCase,
            requestCacheUpdateUseCase = requestCacheUpdateUseCase,
            requestCacheDeleteUseCase = requestCacheDeleteUseCase,
            requestCacheRefreshUseCase = requestCacheRefreshUseCase,
        )

        featureFlagsViewModel =
            FeatureFlagViewModel(repository = devToolsRepository)
        pluginDataViewModel = PluginDataViewModel(repository = devToolsRepository)
        tracesViewModel = TracesViewModel(repository = devToolsRepository)
        eventsViewModel = EventsViewModel(repository = devToolsRepository)
        trafficViewModel = TrafficViewModel(repository = devToolsRepository)
        configRepoManager = sharedConfigRepoManager
            ?: io.github.yashkasera.alohomora.desktop.data.config.ConfigRepoManager()
        configStore = ConfigStoreFacade(teamProvider = { configRepoManager.teamStore })
        networkRulesViewModel = NetworkRulesViewModel(
            repository = devToolsRepository,
            sessionStore = MockSessionStore(),
            configStore = configStore,
        )
        journeyViewModel = JourneyViewModel(
            configStore = configStore,
            evaluateJourney = EvaluateJourneyUseCase(devToolsRepository),
        )
        deepLinkCatalogViewModel =
            io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DeepLinkCatalogViewModel(configStore)
        deepLinkCatalogSync = DeepLinkCatalogSync(
            repository = devToolsRepository,
            configStore = configStore,
            catalogEdits = deepLinkCatalogViewModel.uiState.map { it.defs }.distinctUntilChanged(),
        )
        configRepoViewModel =
            io.github.yashkasera.alohomora.desktop.presentation.viewmodel.ConfigRepoViewModel(
                manager = configRepoManager,
                onChanged = {
                    journeyViewModel.refresh()
                    deepLinkCatalogViewModel.refresh()
                    deepLinkCatalogSync.onTeamCatalogChanged()
                },
            )
    }

    /**
     * Releases everything this composition allocated. Call exactly once per window close.
     *
     * Previously this closed only [devToolsViewModel], leaking — per closed window — four
     * view-model scopes (one with an Eagerly-started `stateIn` collector), the DevTools
     * repository scope and socket, and the Ktor CIO [HttpClient] with its engine dispatcher
     * and selector threads. Open and close twenty device windows and twenty CIO engines stayed
     * alive for the life of the process.
     */
    fun close() {
        // Each step isolated: one throwing (the mock-set save does I/O) used to skip the rest, leaving
        // the device socket and the Slack client open.
        listOf<() -> Unit>(
            devToolsViewModel::close,
            logcatViewModel::close,
            databaseViewModel::close,
            cacheViewModel::close,
            featureFlagsViewModel::close,
            pluginDataViewModel::close,
            tracesViewModel::close,
            eventsViewModel::close,
            trafficViewModel::close,
            networkRulesViewModel::close,
            journeyViewModel::close,
            deepLinkCatalogViewModel::close,
            deepLinkCatalogSync::close,
            configRepoViewModel::close,
            { if (ownsConfigRepoManager) configRepoManager.shutdown() },
            devToolsRepository::close,
            devicesViewModel::close,
            slackHttpClientRef::close,
        ).forEach { step ->
            runCatching(step).onFailure { println("[Alohomora] Window teardown step failed: $it") }
        }
    }
}
