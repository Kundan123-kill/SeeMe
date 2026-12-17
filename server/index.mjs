import crypto from "node:crypto";
import http from "node:http";
import { AccessToken, RoomServiceClient } from "livekit-server-sdk";
import {
  createRateLimiter,
  hashPasscode,
  isValidRoomName,
  sanitizeDisplayName,
  sanitizeIdentity,
  signHostToken,
  verifyHostToken,
  verifyPasscode,
} from "./security.mjs";

const PORT = Number(process.env.PORT || 8787);
const NODE_ENV = process.env.NODE_ENV || "development";
const LIVEKIT_URL = (process.env.LIVEKIT_URL || "").trim();
const LIVEKIT_API_KEY = (process.env.LIVEKIT_API_KEY || "").trim();
const LIVEKIT_API_SECRET = (process.env.LIVEKIT_API_SECRET || "").trim();

let HOST_TOKEN_SECRET = (process.env.HOST_TOKEN_SECRET || "").trim();
if (!HOST_TOKEN_SECRET) {
  if (NODE_ENV === "production") {
    console.error("FATAL: HOST_TOKEN_SECRET must be set when NODE_ENV=production.");
    process.exit(1);
  }
  HOST_TOKEN_SECRET = crypto.randomBytes(32).toString("hex");
  console.warn("WARNING: Using ephemeral HOST_TOKEN_SECRET (development mode only).");
}

const ROOM_TTL_MS = 12 * 60 * 60 * 1000;
const httpLiveKitUrl = LIVEKIT_URL.replace(/^wss:/i, "https:").replace(/^ws:/i, "http:");
const roomService =
  httpLiveKitUrl && LIVEKIT_API_KEY && LIVEKIT_API_SECRET
    ? new RoomServiceClient(httpLiveKitUrl, LIVEKIT_API_KEY, LIVEKIT_API_SECRET)
    : null;

/**
 * In-memory room registry (for single-instance deployment).
 * roomName -> {
 *   hostIdentity, passcodeHash, waitingRoomEnabled, locked,
 *   allowUnmute, allowScreenShare, allowChat,
 *   admitted: Set<string>, waiting: Map<string, {identity, name, requestedAt}>,
 *   updatedAt: number
 * }
 */
const rooms = new Map();
const checkRateLimit = createRateLimiter({ maxRequests: 120, windowMs: 60_000 });

function pruneExpiredRooms() {
  const now = Date.now();
  for (const [key, state] of rooms) {
    if (now - state.updatedAt > ROOM_TTL_MS) {
      rooms.delete(key);
    }
  }
}

setInterval(pruneExpiredRooms, 15 * 60 * 1000).unref();

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
  });
  res.end(body);
}

function readJson(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > 16_384) {
        reject(new Error("Payload too large"));
        req.destroy();
      }
    });
    req.on("end", () => {
      try {
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(new Error("Invalid JSON"));
      }
    });
    req.on("error", reject);
  });
}

function clientIp(req) {
  const forwarded = req.headers["x-forwarded-for"];
  if (typeof forwarded === "string" && forwarded.trim()) {
    return forwarded.split(",")[0].trim();
  }
  return req.socket?.remoteAddress || "unknown";
}

function buildGuestGrant(roomName, state, admitted) {
  if (!admitted) {
    return {
      roomJoin: true,
      room: roomName,
      hidden: true,
      canPublish: false,
      canSubscribe: false,
      canPublishData: false,
      roomAdmin: false,
    };
  }
  const canPublishSources = ["camera"];
  if (state?.allowUnmute !== false) canPublishSources.push("microphone");
  if (state?.allowScreenShare !== false) canPublishSources.push("screen_share", "screen_share_audio");
  return {
    roomJoin: true,
    room: roomName,
    hidden: false,
    canPublish: true,
    canPublishSources,
    canSubscribe: true,
    canPublishData: true,
    roomAdmin: false,
  };
}

async function applyPolicyToParticipants(roomName, state) {
  if (!roomService) return;
  try {
    const list = await roomService.listParticipants(roomName);
    for (const p of list) {
      if (p.identity === state.hostIdentity) continue;
      if (state.waiting.has(p.identity)) continue;
      const canPublishSources = [1]; // CAMERA
      if (state.allowUnmute) canPublishSources.push(2); // MICROPHONE
      if (state.allowScreenShare) canPublishSources.push(3, 4); // SCREEN_SHARE, SCREEN_SHARE_AUDIO
      await roomService.updateParticipant(roomName, p.identity, {
        permission: {
          canPublish: true,
          canSubscribe: true,
          canPublishData: true,
          hidden: false,
          canPublishSources,
        },
      });
      if (!state.allowUnmute) {
        for (const track of p.tracks || []) {
          if (track.type === 0 && !track.muted) {
            await roomService.mutePublishedTrack(roomName, p.identity, track.sid, true);
          }
        }
      }
    }
  } catch {
    // Room may not have active LiveKit participants yet.
  }
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);

  if (req.method === "GET" && url.pathname === "/health") {
    return sendJson(res, 200, {
      ok: true,
      service: "seeme-token-server",
      configured: Boolean(roomService),
      activeRooms: rooms.size,
    });
  }

  if (!checkRateLimit(clientIp(req))) {
    return sendJson(res, 429, { error: "Too many requests. Please wait a moment." });
  }

  if (!LIVEKIT_URL || !LIVEKIT_API_KEY || !LIVEKIT_API_SECRET || !roomService) {
    return sendJson(res, 503, { error: "LiveKit credentials are not configured on the server." });
  }

  try {
    // 1. Host creates (or re-claims with valid hostToken) a room and receives a host JWT
    if (req.method === "POST" && url.pathname === "/api/room/create") {
      const body = await readJson(req);
      const roomName = body.roomName;
      const hostIdentity = sanitizeIdentity(body.hostIdentity || body.participantIdentity);
      const hostName = sanitizeDisplayName(body.hostName || body.participantName);
      if (!isValidRoomName(roomName)) {
        return sendJson(res, 400, { error: "roomName must be a 10-digit meeting ID." });
      }
      if (hostIdentity.length < 2) {
        return sendJson(res, 400, { error: "hostIdentity is required." });
      }

      const existing = rooms.get(roomName);
      if (existing && existing.hostIdentity !== hostIdentity) {
        return sendJson(res, 409, { error: "This meeting room is already hosted by another user." });
      }
      if (existing && !verifyHostToken(req.headers.authorization, roomName, hostIdentity, HOST_TOKEN_SECRET)) {
        // Allow same host identity to reclaim only after expiry or with valid host token.
        if (Date.now() - existing.updatedAt < 60 * 60 * 1000) {
          return sendJson(res, 403, { error: "Valid host authorization required to reclaim this room." });
        }
      }

      const rawPasscode = typeof body.passcode === "string" ? body.passcode.trim() : "";
      const passcodeHash = body.passcodeEnabled && rawPasscode ? hashPasscode(rawPasscode) : null;
      const state = {
        hostIdentity,
        passcodeHash,
        waitingRoomEnabled: Boolean(body.waitingRoomEnabled),
        locked: Boolean(body.locked),
        allowUnmute: body.allowUnmute !== false,
        allowScreenShare: body.allowScreenShare !== false,
        allowChat: body.allowChat !== false,
        admitted: existing?.admitted || new Set(),
        waiting: existing?.waiting || new Map(),
        updatedAt: Date.now(),
      };
      rooms.set(roomName, state);

      const at = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET, {
        identity: hostIdentity,
        name: hostName,
        ttl: "4h",
        metadata: JSON.stringify({ isHost: true }),
      });
      at.addGrant({
        roomJoin: true,
        room: roomName,
        canPublish: true,
        canSubscribe: true,
        canPublishData: true,
        roomAdmin: true,
      });

      const token = await at.toJwt();
      const hostToken = signHostToken(roomName, hostIdentity, HOST_TOKEN_SECRET);
      return sendJson(res, 200, { token, url: LIVEKIT_URL, hostToken, waiting: false });
    }

    // 2. Guest joins a room (never trusts client-supplied isHost!)
    if (req.method === "POST" && url.pathname === "/api/token") {
      const body = await readJson(req);
      const roomName = body.roomName;
      const identity = sanitizeIdentity(body.participantIdentity);
      const name = sanitizeDisplayName(body.participantName);
      const passcode = typeof body.passcode === "string" ? body.passcode.trim() : "";

      if (!isValidRoomName(roomName)) {
        return sendJson(res, 400, { error: "roomName must be a 10-digit meeting ID." });
      }
      if (identity.length < 2) {
        return sendJson(res, 400, { error: "participantIdentity is required." });
      }

      const state = rooms.get(roomName);
      const isVerifiedHost =
        Boolean(state) &&
        state.hostIdentity === identity &&
        verifyHostToken(req.headers.authorization, roomName, identity, HOST_TOKEN_SECRET);

      if (state && !isVerifiedHost) {
        state.updatedAt = Date.now();
        if (state.locked && !state.admitted.has(identity)) {
          return sendJson(res, 423, { error: "This meeting is locked by the host." });
        }
        if (state.passcodeHash && !verifyPasscode(passcode, state.passcodeHash)) {
          return sendJson(res, 401, { error: "Incorrect or missing meeting passcode." });
        }
      }

      const needsWaiting = Boolean(state && !isVerifiedHost && state.waitingRoomEnabled && !state.admitted.has(identity));
      if (needsWaiting) {
        state.waiting.set(identity, { identity, name, requestedAt: Date.now() });
      }

      const at = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET, {
        identity,
        name,
        ttl: "4h",
        metadata: JSON.stringify({ isHost: isVerifiedHost }),
      });

      if (isVerifiedHost) {
        at.addGrant({
          roomJoin: true,
          room: roomName,
          canPublish: true,
          canSubscribe: true,
          canPublishData: true,
          roomAdmin: true,
        });
      } else {
        at.addGrant(buildGuestGrant(roomName, state, !needsWaiting));
      }

      const token = await at.toJwt();
      return sendJson(res, 200, {
        token,
        url: LIVEKIT_URL,
        waiting: needsWaiting,
      });
    }

    // 3. Host-only room actions
    if (req.method === "POST" && url.pathname.startsWith("/api/room/")) {
      const action = url.pathname.slice("/api/room/".length);
      const body = await readJson(req);
      const roomName = body.roomName;
      const hostIdentity = sanitizeIdentity(body.hostIdentity);
      const targetIdentity = sanitizeIdentity(body.targetIdentity);

      if (!isValidRoomName(roomName) || !verifyHostToken(req.headers.authorization, roomName, hostIdentity, HOST_TOKEN_SECRET)) {
        return sendJson(res, 403, { error: "Invalid host authorization." });
      }

      const state = rooms.get(roomName) || {
        hostIdentity,
        passcodeHash: null,
        waitingRoomEnabled: false,
        locked: false,
        allowUnmute: true,
        allowScreenShare: true,
        allowChat: true,
        admitted: new Set(),
        waiting: new Map(),
        updatedAt: Date.now(),
      };
      state.updatedAt = Date.now();
      rooms.set(roomName, state);

      if (action === "policy") {
        if (typeof body.locked === "boolean") state.locked = body.locked;
        if (typeof body.waitingRoomEnabled === "boolean") state.waitingRoomEnabled = body.waitingRoomEnabled;
        if (typeof body.allowUnmute === "boolean") state.allowUnmute = body.allowUnmute;
        if (typeof body.allowScreenShare === "boolean") state.allowScreenShare = body.allowScreenShare;
        if (typeof body.allowChat === "boolean") state.allowChat = body.allowChat;
        await applyPolicyToParticipants(roomName, state);
        return sendJson(res, 200, { ok: true });
      }

      if (action === "waiting") {
        const guests = Array.from(state.waiting.values()).sort((a, b) => a.requestedAt - b.requestedAt);
        return sendJson(res, 200, { guests });
      }

      if (action === "admit") {
        const targets = targetIdentity ? [targetIdentity] : Array.from(state.waiting.keys());
        for (const id of targets) {
          state.waiting.delete(id);
          state.admitted.add(id);
          const canPublishSources = [1];
          if (state.allowUnmute) canPublishSources.push(2);
          if (state.allowScreenShare) canPublishSources.push(3, 4);
          await roomService
            .updateParticipant(roomName, id, {
              permission: {
                canPublish: true,
                canSubscribe: true,
                canPublishData: true,
                hidden: false,
                canPublishSources,
              },
            })
            .catch(() => {});
        }
        return sendJson(res, 200, { ok: true });
      }

      if (action === "deny" && targetIdentity) {
        state.waiting.delete(targetIdentity);
        state.admitted.delete(targetIdentity);
        await roomService.removeParticipant(roomName, targetIdentity).catch(() => {});
        return sendJson(res, 200, { ok: true });
      }

      if (action === "mute") {
        const participants = targetIdentity
          ? [await roomService.getParticipant(roomName, targetIdentity)]
          : (await roomService.listParticipants(roomName)).filter((p) => p.identity !== hostIdentity);
        for (const p of participants) {
          for (const track of p.tracks || []) {
            if (track.type === 0 && !track.muted) {
              await roomService.mutePublishedTrack(roomName, p.identity, track.sid, true);
            }
          }
        }
        return sendJson(res, 200, { ok: true });
      }

      if (action === "remove" && targetIdentity) {
        state.admitted.delete(targetIdentity);
        state.waiting.delete(targetIdentity);
        await roomService.removeParticipant(roomName, targetIdentity);
        return sendJson(res, 200, { ok: true });
      }

      if (action === "end") {
        rooms.delete(roomName);
        await roomService.deleteRoom(roomName).catch(() => {});
        return sendJson(res, 200, { ok: true });
      }

      return sendJson(res, 404, { error: "Unknown room action." });
    }

    sendJson(res, 404, { error: "Not found" });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Server error";
    const status = message === "Invalid JSON" || message === "Payload too large" ? 400 : 500;
    sendJson(res, status, { error: message });
  }
});

server.listen(PORT, () => {
  console.log(`SEEME token server listening on port ${PORT} (${NODE_ENV})`);
});
