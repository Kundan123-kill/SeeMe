import crypto from "node:crypto";

export const HOST_TOKEN_TTL_MS = 6 * 60 * 60 * 1000; // 6 hours
const SCRYPT_KEYLEN = 32;

export function isValidRoomName(value) {
  return typeof value === "string" && /^\d{10}$/.test(value);
}

export function sanitizeIdentity(value) {
  if (typeof value !== "string") return "";
  return value.trim().slice(0, 128);
}

export function sanitizeDisplayName(value) {
  if (typeof value !== "string") return "Guest";
  const trimmed = value.trim().slice(0, 50);
  return trimmed.length > 0 ? trimmed : "Guest";
}

export function hashPasscode(passcode) {
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(String(passcode), salt, SCRYPT_KEYLEN).toString("hex");
  return `${salt}:${derived}`;
}

export function verifyPasscode(passcode, storedHash) {
  if (typeof passcode !== "string" || typeof storedHash !== "string") return false;
  const parts = storedHash.split(":");
  if (parts.length !== 2) return false;
  const [salt, expectedHex] = parts;
  if (!salt || !expectedHex) return false;
  try {
    const actual = crypto.scryptSync(passcode, salt, SCRYPT_KEYLEN);
    const expected = Buffer.from(expectedHex, "hex");
    return actual.length === expected.length && crypto.timingSafeEqual(actual, expected);
  } catch {
    return false;
  }
}

export function signHostToken(roomName, hostIdentity, secret, nowMs = Date.now()) {
  const expiresAt = nowMs + HOST_TOKEN_TTL_MS;
  const payload = `${roomName}:${hostIdentity}:${expiresAt}`;
  const encoded = Buffer.from(payload, "utf8").toString("base64url");
  const sig = crypto.createHmac("sha256", secret).update(encoded).digest("base64url");
  return `${encoded}.${sig}`;
}

export function verifyHostToken(authHeader, roomName, hostIdentity, secret, nowMs = Date.now()) {
  if (typeof authHeader !== "string" || !authHeader.startsWith("Bearer ")) return false;
  if (!secret || !roomName || !hostIdentity) return false;
  const token = authHeader.slice("Bearer ".length).trim();
  const parts = token.split(".");
  if (parts.length !== 2) return false;
  const [encoded, providedSig] = parts;
  const expectedSig = crypto.createHmac("sha256", secret).update(encoded).digest("base64url");
  const a = Buffer.from(providedSig, "utf8");
  const b = Buffer.from(expectedSig, "utf8");
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return false;

  try {
    const decoded = Buffer.from(encoded, "base64url").toString("utf8");
    const lastColon = decoded.lastIndexOf(":");
    const firstColon = decoded.indexOf(":");
    if (firstColon <= 0 || lastColon <= firstColon) return false;
    const tokenRoom = decoded.slice(0, firstColon);
    const tokenIdentity = decoded.slice(firstColon + 1, lastColon);
    const expiresAt = Number(decoded.slice(lastColon + 1));
    if (!Number.isFinite(expiresAt) || expiresAt < nowMs) return false;
    return tokenRoom === roomName && tokenIdentity === hostIdentity;
  } catch {
    return false;
  }
}

export function createRateLimiter({ maxRequests = 60, windowMs = 60_000 } = {}) {
  const buckets = new Map();
  return function check(key, nowMs = Date.now()) {
    const entry = buckets.get(key);
    if (!entry || nowMs - entry.startedAt >= windowMs) {
      buckets.set(key, { count: 1, startedAt: nowMs });
      if (buckets.size > 5000) {
        for (const [k, v] of buckets) {
          if (nowMs - v.startedAt >= windowMs) buckets.delete(k);
        }
      }
      return true;
    }
    if (entry.count >= maxRequests) return false;
    entry.count += 1;
    return true;
  };
}
