package com.example.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/**
 * Pure security and state helpers covered by JVM unit tests.
 */
object HostPacketGuard {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Parses LiveKit participant metadata JSON strictly (never substring matching).
     */
    fun parseIsHostMetadata(metadata: String?): Boolean {
        val raw = metadata?.trim().orEmpty()
        if (raw.isEmpty() || !raw.startsWith("{")) return false
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val primitive = obj["isHost"]?.jsonPrimitive
            primitive != null && !primitive.isString && primitive.booleanOrNull == true
        }.getOrDefault(false)
    }

    /**
     * Authorizes a host-only data packet by checking the authenticated sender identity
     * against the verified host identity set rather than trusting packet payload fields.
     */
    fun isAuthorizedHostSender(
        senderIdentity: String?,
        verifiedHostIdentities: Set<String>,
        localIdentity: String?,
    ): Boolean {
        val sender = senderIdentity?.trim().orEmpty()
        if (sender.isEmpty()) return false
        if (!localIdentity.isNullOrBlank() && sender == localIdentity) return false
        return sender in verifiedHostIdentities
    }

    /**
     * Resolves the resulting mic/camera enabled state after LiveKit's toggle call.
     * LiveKit's setMicrophoneEnabled / setCameraEnabled returns whether the call succeeded,
     * NOT the new enabled state.
     */
    fun resolveToggleState(
        desired: Boolean,
        previous: Boolean,
        succeeded: Boolean,
    ): Boolean = if (succeeded) desired else previous

    fun computeAttendanceDurationSeconds(joinedAtMillis: Long, leftAtMillis: Long): Int {
        if (leftAtMillis <= joinedAtMillis) return 0
        return ((leftAtMillis - joinedAtMillis) / 1000L).toInt().coerceIn(0, 864_000)
    }

    /**
     * Downsamples and caps a whiteboard document so it stays within LiveKit data-channel limits.
     */
    fun pruneWhiteboardForSync(
        document: WhiteboardDocument,
        maxBytes: Int = 48_000,
    ): WhiteboardDocument {
        fun downsampleStroke(stroke: WbStroke, maxPoints: Int): WbStroke {
            val pts = stroke.points
            if (pts.size <= maxPoints) return stroke
            val step = (pts.size - 1).toFloat() / (maxPoints - 1).coerceAtLeast(1)
            val sampled = ArrayList<WbPoint>(maxPoints)
            for (i in 0 until maxPoints) {
                val idx = (i * step).roundToInt().coerceIn(0, pts.lastIndex)
                sampled.add(pts[idx])
            }
            return stroke.copy(points = sampled)
        }

        var strokes = document.strokes.takeLast(180).map { downsampleStroke(it, 80) }
        val shapes = document.shapes.takeLast(120)
        val stickies = document.stickies.takeLast(60)
        val texts = document.texts.takeLast(60)
        var candidate = WhiteboardDocument(strokes, shapes, stickies, texts)
        while (strokes.size > 1 && WhiteboardCodec.encode(candidate).toByteArray(Charsets.UTF_8).size > maxBytes) {
            val drop = (strokes.size / 4).coerceAtLeast(1)
            strokes = strokes.drop(drop)
            candidate = candidate.copy(strokes = strokes)
        }
        return candidate
    }
}
