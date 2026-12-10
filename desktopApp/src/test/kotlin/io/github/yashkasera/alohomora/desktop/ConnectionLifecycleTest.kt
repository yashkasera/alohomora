package io.github.yashkasera.alohomora.desktop

import io.github.yashkasera.alohomora.common.DevToolsMessage
import io.github.yashkasera.alohomora.common.DevToolsProtocol
import io.github.yashkasera.alohomora.common.MockRule
import io.github.yashkasera.alohomora.common.SetMockRulesMessage
import io.github.yashkasera.alohomora.desktop.data.devtools.DevToolsRemoteDataSource
import io.github.yashkasera.alohomora.desktop.data.devtools.DevToolsRepositoryImpl
import io.github.yashkasera.alohomora.desktop.data.local.BuildMetadataStore
import io.github.yashkasera.alohomora.desktop.data.local.CacheStore
import io.github.yashkasera.alohomora.desktop.data.local.DatabaseSnapshotStore
import io.github.yashkasera.alohomora.desktop.data.local.ErrorStore
import io.github.yashkasera.alohomora.desktop.data.local.EventStore
import io.github.yashkasera.alohomora.desktop.data.local.FeatureFlagStore
import io.github.yashkasera.alohomora.desktop.data.local.GitHistoryStore
import io.github.yashkasera.alohomora.desktop.data.local.PluginDataStore
import io.github.yashkasera.alohomora.desktop.data.local.ReplayStore
import io.github.yashkasera.alohomora.desktop.data.local.SpanStore
import io.github.yashkasera.alohomora.desktop.data.local.TrafficStore
import io.github.yashkasera.alohomora.desktop.domain.model.DevToolsConnection
import io.github.yashkasera.alohomora.desktop.domain.model.DevToolsTarget
import io.github.yashkasera.alohomora.devtools.DevToolsByteChannel
import io.github.yashkasera.alohomora.devtools.DevToolsSocket
import io.github.yashkasera.alohomora.common.EnvelopeRead
import java.util.Collections
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConnectionLifecycleTest {

    private class RecordingChannel : DevToolsByteChannel {
        val frames: MutableList<DevToolsMessage> = Collections.synchronizedList(mutableListOf())
        fun snapshot(): List<DevToolsMessage> = synchronized(frames) { frames.toList() }
        override suspend fun readFully(dest: ByteArray, offset: Int, length: Int) = false
        override suspend fun write(bytes: ByteArray) {
            DevToolsProtocol.decodeFrame(bytes)?.let { frames += it }
        }
        override fun close() = Unit
    }

    // Holds every session open until cancelled, so the repository sits in AwaitingAuth.
    private class FakeRemote : DevToolsRemoteDataSource() {
        val channels = Collections.synchronizedList(mutableListOf<RecordingChannel>())
        override suspend fun connect(host: String, port: Int): DevToolsSocket =
            DevToolsSocket.over(RecordingChannel().also { channels += it })

        override suspend fun processConnection(
            connection: DevToolsSocket,
            onMessage: suspend (DevToolsMessage) -> Unit,
        ): EnvelopeRead = awaitCancellation()
    }

    private fun repository(remote: DevToolsRemoteDataSource) = DevToolsRepositoryImpl(
        remoteDataSource = remote,
        eventStore = EventStore(),
        errorStore = ErrorStore(),
        spanStore = SpanStore(),
        trafficStore = TrafficStore(),
        databaseStore = DatabaseSnapshotStore(),
        cacheStore = CacheStore(),
        featureFlagStore = FeatureFlagStore(),
        pluginDataStore = PluginDataStore(),
        buildMetadataStore = BuildMetadataStore(),
        gitHistoryStore = GitHistoryStore(),
        replayStore = ReplayStore(),
    )

    private suspend fun DevToolsRepositoryImpl.awaitState(predicate: (DevToolsConnection) -> Boolean) =
        withTimeout(5_000) { connectionState.first(predicate) }

    @Test
    fun `reconnect after a cancelled prompt keeps the device id the pairing is saved under`() = runBlocking {
        val repo = repository(FakeRemote())
        repo.switchDevice(DevToolsTarget.Tcp("127.0.0.1", 1), "emulator-5554")
        repo.awaitState { it is DevToolsConnection.AwaitingAuth }

        repo.disconnect()
        repo.awaitState { it is DevToolsConnection.Disconnected }
        withTimeout(5_000) { while (repo.currentDeviceId.value != null) delay(10) }
        assertNull(repo.currentDeviceId.value)

        repo.reconnect()
        repo.awaitState { it is DevToolsConnection.AwaitingAuth }
        assertEquals("emulator-5554", repo.currentDeviceId.value)
        repo.close()
    }

    @Test
    fun `outbound frames reach the device in the order they were sent`() = runBlocking {
        val remote = FakeRemote()
        val repo = repository(remote)
        repo.switchDevice(DevToolsTarget.Tcp("127.0.0.1", 1), "emulator-5554")
        repo.awaitState { it is DevToolsConnection.AwaitingAuth }

        val sent = (1..200).map { listOf(MockRule(id = "$it", name = "$it", urlPattern = "/$it")) }
        sent.forEach(repo::setMockRules)

        val channel = remote.channels.last()
        withTimeout(5_000) {
            while (channel.snapshot().count { it is SetMockRulesMessage } < sent.size) delay(10)
        }
        val received = channel.snapshot().filterIsInstance<SetMockRulesMessage>().map { it.rules.single().id }
        assertEquals(sent.map { it.single().id }, received)
        repo.close()
    }
}
