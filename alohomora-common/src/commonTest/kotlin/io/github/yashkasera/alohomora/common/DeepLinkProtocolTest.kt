package io.github.yashkasera.alohomora.common

import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkOrigin
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import io.github.yashkasera.alohomora.common.deeplink.deepLinkProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DeepLinkProtocolTest {

    private fun roundTrip(message: DevToolsMessage): DevToolsMessage =
        assertNotNull(DevToolsProtocol.decodeFrame(DevToolsProtocol.encodeEnvelope(message)))

    private fun decode(json: String): DevToolsMessage =
        assertNotNull(DevToolsProtocol.decodeEnvelope(json.encodeToByteArray()))

    @Test
    fun `a history snapshot survives the wire`() {
        val visit = DeepLinkVisit("app://home", 42L, DeepLinkOrigin.DESKTOP, error = "No app")
        val decoded = assertIs<DeepLinksSnapshotMessage>(roundTrip(DeepLinksSnapshotMessage(3, listOf(visit))))

        assertEquals(listOf(visit), decoded.history)
    }

    @Test
    fun `an open request defaults to opening on the device`() {
        val decoded = assertIs<RequestOpenDeepLinkMessage>(
            decode("""{ "type": "REQUEST_OPEN_DEEP_LINK", "sequence": 1, "url": "app://x" }"""),
        )

        assertEquals(true, decoded.open)
        assertEquals(DeepLinkOrigin.DESKTOP, decoded.origin)
    }

    @Test
    fun `a record-only request round-trips`() {
        val sent = RequestOpenDeepLinkMessage(url = "app://x", open = false, origin = DeepLinkOrigin.AGENT)
        assertEquals(sent, roundTrip(sent))
    }

    @Test
    fun `the catalog round-trips`() {
        val def = DeepLinkDef(id = "kyc", name = "KYC", module = "onboarding", uriTemplate = "app://kyc/{step}")
        val decoded = assertIs<SetDeepLinkCatalogMessage>(roundTrip(SetDeepLinkCatalogMessage(catalog = listOf(def))))

        assertEquals(listOf(def), decoded.catalog)
    }

    @Test
    fun `a snapshot from an older app has deep links unsupported`() {
        val decoded = assertIs<InitialStateMessage>(
            decode(
                """
                {
                  "type": "INITIAL_STATE",
                  "sequence": 1,
                  "payload": {
                    "events": [],
                    "traffic": [],
                    "databaseSchema": { "databaseName": null, "tables": [], "schemas": [] },
                    "cacheKeys": []
                  }
                }
                """.trimIndent(),
            ),
        )

        assertFalse(decoded.payload.deepLinkSupported)
        assertEquals(emptyList(), decoded.payload.deepLinks)
    }

    @Test
    fun `an unknown origin from a newer peer still decodes`() {
        val decoded = assertIs<DeepLinksSnapshotMessage>(
            decode(
                """{ "type": "SNAPSHOT_DEEP_LINKS", "sequence": 1,
                    "history": [{ "url": "app://x", "openedAtMillis": 1, "origin": "watch" }] }""",
            ),
        )

        assertEquals("watch", decoded.history.single().origin)
    }

    @Test
    fun `a url needs a scheme`() {
        assertEquals("Enter a deep link", deepLinkProblem(" "))
        assertNotNull(deepLinkProblem("home/feed"))
        assertNull(deepLinkProblem("app://home"))
        assertNull(deepLinkProblem("tel:123"))
        assertNotNull(deepLinkProblem("no such scheme://x"))
    }
}
