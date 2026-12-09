package io.github.yashkasera.alohomora.desktop.mcp

import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.Event
import io.github.yashkasera.alohomora.common.NANOS_PER_MILLI
import io.github.yashkasera.alohomora.common.Span
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.desktop.FakeDevToolsRepository
import io.github.yashkasera.alohomora.desktop.domain.model.ReplayState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * The tool projections are the read surface an agent sees, so they are tested directly over a fake
 * repository — filtering, truncation flagging, the out-of-order span flags, and the round-trip
 * timeout — rather than through the transport, which the server test covers.
 */
class AlohomoraMcpToolDataTest {

    @Test
    fun `list_traffic failedOnly keeps 4xx 5xx and no response`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com"),
                entry("2", status = 500, method = "POST", host = "api.example.com"),
                entry("3", status = 404, method = "GET", host = "cdn.example.com"),
                entry("4", status = TrafficEntry.STATUS_NO_RESPONSE, method = "GET", host = "api.example.com"),
            )
        }

        val all = AlohomoraMcpToolData.listTraffic(
            repo,
            null,
            null,
            null,
            failedOnly = false,
            limit = 100,
        )
        assertEquals(4, all.jsonArray.size)

        val failed =
            AlohomoraMcpToolData.listTraffic(repo, null, null, null, failedOnly = true, limit = 100)
        val statuses = failed.jsonArray.map { it.jsonObject["status"]!!.jsonPrimitive.int }.toSet()
        assertEquals(setOf(500, 404, TrafficEntry.STATUS_NO_RESPONSE), statuses)
    }

    @Test
    fun `list tools return the newest items when limited`() {
        // The stores hold newest-first; reversing them made limit return the oldest.
        val events = listOf(
            Event(id = 3, name = "c", properties = null, time = 3),
            Event(id = 2, name = "b", properties = null, time = 2),
            Event(id = 1, name = "a", properties = null, time = 1),
        )
        val repo = FakeDevToolsRepository(events = events).apply {
            traffic.value = listOf(
                entry("3", status = 200, method = "GET", host = "api.example.com"),
                entry("2", status = 200, method = "GET", host = "api.example.com"),
                entry("1", status = 200, method = "GET", host = "api.example.com"),
            )
            errors.value = listOf(
                Error(id = 3, reason = "C: x", stackTrace = "", place = "p", time = 3),
                Error(id = 2, reason = "B: x", stackTrace = "", place = "p", time = 2),
            )
        }

        val traffic = AlohomoraMcpToolData.listTraffic(repo, null, null, null, false, limit = 2)
        assertEquals(listOf("3", "2"), traffic.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content })

        val search = AlohomoraMcpToolData.searchTraffic(repo, "things", limit = 1)
        assertEquals("3", search.jsonArray.single().jsonObject["id"]!!.jsonPrimitive.content)

        val newestEvent = AlohomoraMcpToolData.listEvents(repo, null, limit = 1)
        assertEquals("c", newestEvent.jsonArray.single().jsonObject["name"]!!.jsonPrimitive.content)

        val errors = AlohomoraMcpToolData.listErrors(repo, limit = 1)
        assertEquals(3L, errors.jsonArray.single().jsonObject["id"]!!.jsonPrimitive.long)
    }

    @Test
    fun `list_traffic filters by status method host and limit`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com"),
                entry("2", status = 200, method = "POST", host = "api.example.com"),
                entry("3", status = 200, method = "GET", host = "cdn.example.com"),
            )
        }

        val byStatus = AlohomoraMcpToolData.listTraffic(
            repo,
            status = 200,
            method = null,
            host = null,
            failedOnly = false,
            limit = 100,
        )
        assertEquals(3, byStatus.jsonArray.size)

        val byMethod = AlohomoraMcpToolData.listTraffic(
            repo,
            status = null,
            method = "post",
            host = null,
            failedOnly = false,
            limit = 100,
        )
        assertEquals(1, byMethod.jsonArray.size)

        val byHost = AlohomoraMcpToolData.listTraffic(
            repo,
            status = null,
            method = null,
            host = "cdn",
            failedOnly = false,
            limit = 100,
        )
        assertEquals(1, byHost.jsonArray.size)

        val limited = AlohomoraMcpToolData.listTraffic(
            repo,
            status = null,
            method = null,
            host = null,
            failedOnly = false,
            limit = 2,
        )
        assertEquals(2, limited.jsonArray.size)
    }

    @Test
    fun `get_traffic leaves a binary body out unless asked and keeps its size`() {
        val repo = FakeDevToolsRepository().apply {
            replayState.value = ReplayState(supported = true, binarySupported = true)
            traffic.value = listOf(
                entry("1", status = 200, method = "POST", host = "api.example.com").apply {
                    url = "https://api.example.com/upload"
                    requestBody = TrafficEntry.UNABLE_PARSE_MESSAGE
                    requestBodyBase64 = "iVBORw0KGgo="
                },
            )
        }

        val summary = AlohomoraMcpToolData.getTraffic(repo, "1")!!.jsonObject
        assertEquals("null", summary["entry"]!!.jsonObject["requestBodyBase64"].toString())
        assertEquals(8L, summary["requestBodyBinaryBytes"]!!.jsonPrimitive.long)
        assertEquals("89 50 4E 47 0D 0A 1A 0A", summary["requestBodyHexPreview"]!!.jsonPrimitive.content)
        assertNull(summary["replayBlockedReason"], "binary replay is supported, so nothing blocks it")

        val full = AlohomoraMcpToolData.getTraffic(repo, "1", includeBinaryBody = true)!!.jsonObject
        assertEquals("iVBORw0KGgo=", full["entry"]!!.jsonObject["requestBodyBase64"]!!.jsonPrimitive.content)
    }

    @Test
    fun `get_traffic says why a binary body cannot be replayed by a text only handler`() {
        val repo = FakeDevToolsRepository().apply {
            replayState.value = ReplayState(supported = true, binarySupported = false)
            traffic.value = listOf(
                entry("1", status = 200, method = "POST", host = "api.example.com").apply {
                    url = "https://api.example.com/upload"
                    requestBody = TrafficEntry.UNABLE_PARSE_MESSAGE
                    requestBodyBase64 = "AAE="
                },
            )
        }

        val detail = AlohomoraMcpToolData.getTraffic(repo, "1")!!.jsonObject
        assertEquals("BINARY_REPLAY_UNSUPPORTED", detail["replayBlockedReason"]!!.jsonPrimitive.content)
    }

    @Test
    fun `get_traffic surfaces truncation flags and curl`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com").apply {
                    url = "https://api.example.com/things"
                    requestBodyTruncated = true
                    responseBodyTruncated = false
                },
            )
        }

        val detail = AlohomoraMcpToolData.getTraffic(repo, "1")!!.jsonObject
        assertTrue(detail["requestBodyTruncated"]!!.jsonPrimitive.boolean)
        assertFalse(detail["responseBodyTruncated"]!!.jsonPrimitive.boolean)
        assertTrue(detail["curl"]!!.jsonPrimitive.content.startsWith("curl "))
        assertNull(AlohomoraMcpToolData.getTraffic(repo, "missing"))
    }

    @Test
    fun `get_trace flags orphan and skew from out-of-order spans`() {
        // Deliberately out of order (child, skewed, orphan, then root) — buildTraceTree assembles it.
        val repo = FakeDevToolsRepository().apply {
            spans.value = listOf(
                span("bbbb", parent = "aaaa", name = "child", start = 2000, end = 3000),
                span("eeee", parent = "aaaa", name = "skewed", start = 4000, end = 3500),
                span("cccc", parent = "dddd", name = "orphan", start = 1500, end = 1600),
                span("aaaa", parent = null, name = "root", start = 1000, end = 5000),
            )
        }

        val trace = AlohomoraMcpToolData.getTrace(repo, "trace1")!!.jsonObject
        assertTrue(trace["isComplete"]!!.jsonPrimitive.boolean, "root present so trace is complete")
        assertEquals(4, trace["spanCount"]!!.jsonPrimitive.int)

        val byName =
            trace["spans"]!!.jsonArray.associateBy { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertTrue(byName.getValue("orphan").jsonObject["isOrphan"]!!.jsonPrimitive.boolean)
        assertFalse(byName.getValue("child").jsonObject["isOrphan"]!!.jsonPrimitive.boolean)
        assertTrue(byName.getValue("skewed").jsonObject["hasSkew"]!!.jsonPrimitive.boolean)
        assertFalse(byName.getValue("root").jsonObject["hasSkew"]!!.jsonPrimitive.boolean)

        assertNull(AlohomoraMcpToolData.getTrace(repo, "no-such-trace"))
    }

    @Test
    fun `list_errors titles come from exceptionTypeName`() {
        val repo = FakeDevToolsRepository().apply {
            errors.value = listOf(
                Error(id = 1, place = "checkout", reason = "java.lang.IllegalStateException: boom"),
            )
        }
        val row = AlohomoraMcpToolData.listErrors(repo, 100).jsonArray.single().jsonObject
        assertEquals("IllegalStateException", row["title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `get_build_metadata never leaks the slack webhook`() {
        val repo = FakeDevToolsRepository().apply {
            buildInfo.value = io.github.yashkasera.alohomora.desktop.domain.model.BuildInfo(
                appName = "Demo",
                packageName = "com.demo",
                versionName = "1.2.3",
                versionCode = 4,
                variantName = "debug",
                branch = "main",
                commitSha = "abc123",
                isDirty = false,
                buildTimestampUtc = 0L,
                slackWebhookUrl = "https://hooks.slack.com/services/SECRET",
            )
        }
        val meta = AlohomoraMcpToolData.buildMetadata(repo)!!.jsonObject
        assertEquals("Demo", meta["appName"]!!.jsonPrimitive.content)
        assertFalse("slackWebhookUrl" in meta.keys, "the webhook must never be serialized")
    }

    @Test
    fun `get_cache_value returns a delivered value`() = runTest {
        // Pre-seeded, so the awaited flow already holds the key and the tool returns immediately.
        val repo = FakeDevToolsRepository().apply { deliverCacheValue("token", "xyz") }
        val value = AlohomoraMcpToolData.getCacheValue(repo, "token")!!.jsonObject
        assertEquals("token", value["key"]!!.jsonPrimitive.content)
        assertEquals("xyz", value["value"]!!.jsonPrimitive.content)
    }

    @Test
    fun `get_cache_value times out cleanly when nothing arrives`() = runTest {
        // The fake never delivers, so withTimeoutOrNull expires — under runTest the virtual clock
        // advances instantly, so this asserts the null path without a real 5s wait.
        val repo = FakeDevToolsRepository()
        assertNull(AlohomoraMcpToolData.getCacheValue(repo, "never"))
    }

    @Test
    fun `search_traffic matches URL and response body`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com").apply {
                    url = "https://api.example.com/users"
                    responseBody = """{"name": "Alice"}"""
                },
                entry("2", status = 200, method = "GET", host = "api.example.com").apply {
                    url = "https://api.example.com/orders"
                    responseBody = """{"total": 42}"""
                },
                entry("3", status = 500, method = "POST", host = "cdn.example.com").apply {
                    url = "https://cdn.example.com/upload"
                    responseBody = """{"error": "Alice not found"}"""
                },
            )
        }

        val byUrl = AlohomoraMcpToolData.searchTraffic(repo, "users", 100)
        assertEquals(1, byUrl.jsonArray.size)
        assertEquals("1", byUrl.jsonArray[0].jsonObject["id"]!!.jsonPrimitive.content)

        val byBody = AlohomoraMcpToolData.searchTraffic(repo, "Alice", 100)
        assertEquals(2, byBody.jsonArray.size)
    }

    @Test
    fun `search_traffic matches headers`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com").apply {
                    requestHeaders = mapOf("Authorization" to listOf("Bearer secret-token"))
                },
                entry("2", status = 200, method = "GET", host = "api.example.com"),
            )
        }

        val result = AlohomoraMcpToolData.searchTraffic(repo, "secret-token", 100)
        assertEquals(1, result.jsonArray.size)
        assertEquals("1", result.jsonArray[0].jsonObject["id"]!!.jsonPrimitive.content)
    }

    @Test
    fun `search_traffic is case-insensitive and respects limit`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "API.EXAMPLE.COM"),
                entry("2", status = 200, method = "GET", host = "api.example.com"),
            )
        }

        val all = AlohomoraMcpToolData.searchTraffic(repo, "api.example", 100)
        assertEquals(2, all.jsonArray.size)

        val limited = AlohomoraMcpToolData.searchTraffic(repo, "api.example", 1)
        assertEquals(1, limited.jsonArray.size)
    }

    @Test
    fun `get_timeline interleaves and sorts by time descending`() {
        val repo = FakeDevToolsRepository(
            events = listOf(Event(id = 1, name = "screen_view", properties = null, time = 1500L)),
        ).apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "api.example.com", time = 1000L),
            )
            errors.value = listOf(
                Error(
                    id = 1,
                    place = "main",
                    reason = "NullPointerException: oops",
                    time = 2000L,
                ),
            )
            spans.value = listOf(
                Span(
                    traceId = "t1",
                    spanId = "s1",
                    name = "http.request",
                    startEpochNanos = 500L * NANOS_PER_MILLI,
                    endEpochNanos = 600L * NANOS_PER_MILLI,
                ),
            )
        }

        val timeline = AlohomoraMcpToolData.getTimeline(
            repo,
            since = null,
            until = null,
            kinds = null,
            limit = 100,
        )
        val items = timeline.jsonArray
        assertEquals(4, items.size)

        val kinds = items.map { it.jsonObject["kind"]!!.jsonPrimitive.content }
        val times = items.map { it.jsonObject["time"]!!.jsonPrimitive.long }

        assertEquals(listOf("error", "event", "traffic", "span"), kinds)
        assertEquals(times, times.sortedDescending())
    }

    @Test
    fun `get_timeline filters by time window`() {
        val repo = FakeDevToolsRepository().apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "a.com", time = 1000L),
                entry("2", status = 200, method = "GET", host = "b.com", time = 2000L),
                entry("3", status = 200, method = "GET", host = "c.com", time = 3000L),
            )
        }

        val windowed = AlohomoraMcpToolData.getTimeline(
            repo,
            since = 1500L,
            until = 2500L,
            kinds = null,
            limit = 100,
        )
        assertEquals(1, windowed.jsonArray.size)
        assertEquals(2000L, windowed.jsonArray[0].jsonObject["time"]!!.jsonPrimitive.long)
    }

    @Test
    fun `get_timeline filters by kinds`() {
        val repo = FakeDevToolsRepository(
            events = listOf(Event(id = 1, name = "tap", properties = null, time = 1500L)),
        ).apply {
            traffic.value = listOf(
                entry("1", status = 200, method = "GET", host = "a.com", time = 1000L),
            )
            errors.value = listOf(Error(id = 1, place = "x", reason = "Err: y", time = 2000L))
        }

        val eventsOnly = AlohomoraMcpToolData.getTimeline(
            repo,
            since = null,
            until = null,
            kinds = "event",
            limit = 100,
        )
        assertEquals(1, eventsOnly.jsonArray.size)
        assertEquals("event", eventsOnly.jsonArray[0].jsonObject["kind"]!!.jsonPrimitive.content)

        val mixed = AlohomoraMcpToolData.getTimeline(
            repo,
            since = null,
            until = null,
            kinds = "traffic,error",
            limit = 100,
        )
        assertEquals(2, mixed.jsonArray.size)
    }

    private fun entry(
        id: String,
        status: Int,
        method: String,
        host: String,
        time: Long = id.toLong(),
    ) = TrafficEntry(
        id = id,
        status = status,
        method = method,
        host = host,
        path = "/things",
        time = time,
    )

    private fun span(id: String, parent: String?, name: String, start: Long, end: Long) = Span(
        traceId = "trace1",
        spanId = id,
        parentSpanId = parent,
        name = name,
        startEpochNanos = start,
        endEpochNanos = end,
    )
}
