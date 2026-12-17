import { test } from "node:test";
import assert from "node:assert/strict";
import {
  HOST_TOKEN_TTL_MS,
  createRateLimiter,
  hashPasscode,
  isValidRoomName,
  signHostToken,
  verifyHostToken,
  verifyPasscode,
} from "./security.mjs";

test("room name validation requires exactly 10 digits", () => {
  assert.equal(isValidRoomName("1234567890"), true);
  assert.equal(isValidRoomName("12345"), false);
  assert.equal(isValidRoomName("123456789a"), false);
  assert.equal(isValidRoomName(null), false);
});

test("scrypt passcode hashing uses random salt and verifies securely", () => {
  const h1 = hashPasscode("482910");
  const h2 = hashPasscode("482910");
  assert.notEqual(h1, h2);
  assert.equal(verifyPasscode("482910", h1), true);
  assert.equal(verifyPasscode("000000", h1), false);
  assert.equal(verifyPasscode("482910", "malformed"), false);
});

test("host token verifies within TTL and rejects tampering, wrong room, or expiry", () => {
  const secret = "test-secret-key-at-least-32-chars";
  const now = 1_700_000_000_000;
  const token = signHostToken("1234567890", "user:abc:123", secret, now);
  const header = `Bearer ${token}`;

  assert.equal(verifyHostToken(header, "1234567890", "user:abc:123", secret, now + 1000), true);
  assert.equal(verifyHostToken(header, "9999999999", "user:abc:123", secret, now + 1000), false);
  assert.equal(verifyHostToken(header, "1234567890", "other", secret, now + 1000), false);
  assert.equal(verifyHostToken(header, "1234567890", "user:abc:123", "wrong-secret", now + 1000), false);
  assert.equal(verifyHostToken(header, "1234567890", "user:abc:123", secret, now + HOST_TOKEN_TTL_MS + 1), false);
  assert.equal(verifyHostToken("Bearer " + token.slice(0, -1) + "X", "1234567890", "user:abc:123", secret, now + 1000), false);
});

test("rate limiter blocks requests above cap and resets after window", () => {
  const check = createRateLimiter({ maxRequests: 2, windowMs: 1000 });
  assert.equal(check("1.2.3.4", 0), true);
  assert.equal(check("1.2.3.4", 100), true);
  assert.equal(check("1.2.3.4", 200), false);
  assert.equal(check("5.6.7.8", 200), true);
  assert.equal(check("1.2.3.4", 1000), true);
});
