package com.example

import com.example.livekit.LiveKitConfig
import com.example.livekit.LiveKitTokenSigner
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class LiveKitTokenSignerTest {
    @Test
    fun createRoomTokenProducesValidHs256Jwt() {
        val secret = "test-livekit-secret-value-12345"
        val token = LiveKitTokenSigner.createRoomToken(
            apiKey = "APItestkey1234",
            apiSecret = secret,
            roomName = "4829103746",
            participantIdentity = "ks-user-1",
            participantName = "Kundan Sharma",
            isHost = true,
            nowEpochSeconds = 1_797_440_000L,
            ttlSeconds = 3_600L,
        )

        val parts = token.split(".")
        assertEquals(3, parts.size)

        val headerJson = parts[0].decodeBase64()?.utf8().orEmpty()
        val payloadJson = parts[1].decodeBase64()?.utf8().orEmpty()
        assertEquals("""{"alg":"HS256","typ":"JWT"}""", headerJson)
        assertTrue(payloadJson.contains(""""iss":"APItestkey1234""""))
        assertTrue(payloadJson.contains(""""sub":"ks-user-1""""))
        assertTrue(payloadJson.contains(""""name":"Kundan Sharma""""))
        assertTrue(payloadJson.contains(""""room":"4829103746""""))
        assertTrue(payloadJson.contains(""""roomJoin":true"""))
        assertTrue(payloadJson.contains(""""roomAdmin":true"""))
        assertTrue(payloadJson.contains(""""exp":1797443600"""))
        assertTrue(payloadJson.contains(""""nbf":1797439995"""))

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val expectedSig = mac.doFinal("${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8))
            .toByteString()
            .base64Url()
            .trimEnd('=')
        assertEquals(expectedSig, parts[2])
    }

    @Test
    fun configValidatesAndNormalizesUrlsAndPlaceholders() {
        assertFalse(LiveKitConfig.isValidLiveKitUrl("wss://your-project.livekit.cloud"))
        assertTrue(LiveKitConfig.isValidLiveKitUrl("wss://ksmeet-demo.livekit.cloud"))
        assertTrue(LiveKitConfig.isValidLiveKitUrl("https://ksmeet-demo.livekit.cloud/"))
        assertEquals("wss://ksmeet-demo.livekit.cloud", LiveKitConfig.normalizeWsUrl("https://ksmeet-demo.livekit.cloud/"))

        assertFalse(LiveKitConfig.isValidCredential("YOUR_LIVEKIT_API_KEY"))
        assertFalse(LiveKitConfig.isValidCredential("short"))
        assertTrue(LiveKitConfig.isValidCredential("APIab12CD34ef56"))
    }

    @Test
    fun createAdminTokenScopesGrantsByAction() {
        val moderatePayload = LiveKitTokenSigner.createAdminToken(
            apiKey = "APItestkey1234",
            apiSecret = "test-livekit-secret-value-12345",
            roomName = "4829103746",
            allowDelete = false,
            nowEpochSeconds = 1_797_440_000L,
        ).split(".")[1].decodeBase64()?.utf8().orEmpty()
        assertTrue(moderatePayload.contains(""""roomAdmin":true"""))
        assertFalse(moderatePayload.contains("roomCreate"))

        val deletePayload = LiveKitTokenSigner.createAdminToken(
            apiKey = "APItestkey1234",
            apiSecret = "test-livekit-secret-value-12345",
            roomName = "4829103746",
            allowDelete = true,
            nowEpochSeconds = 1_797_440_000L,
        ).split(".")[1].decodeBase64()?.utf8().orEmpty()
        assertTrue(deletePayload.contains(""""roomCreate":true"""))
        assertFalse(deletePayload.contains("roomAdmin"))
    }
}
