const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = (ms = 5000) => new Date(Date.now() - ms);
const future = (ms = 60000) => new Date(Date.now() + ms);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function makeThread(ownerUid, ts = past()) {
  return {
    title: "Physics Class",
    groupChat: true,
    ownerUid,
    memberUids: [ownerUid],
    memberNames: { [ownerUid]: "Alice" },
    lastMessagePreview: "",
    starredByUids: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeDoc(ownerUid, ts = past()) {
  return {
    title: "Lesson Notes",
    blocks: [
      { id: "b1", type: "H1", text: "Chapter 1", checked: false, bold: false, italic: false },
    ],
    previewText: "Chapter 1",
    ownerUid,
    ownerName: "Alice",
    memberUids: [ownerUid],
    starredByUids: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeWhiteboard(ownerUid, ts = past()) {
  return {
    title: "Diagram",
    ownerUid,
    ownerName: "Alice",
    strokes: [
      { id: "s1", tool: "PEN", colorArgb: 4278190080, strokeWidth: 4.0, xs: [10.0, 20.0], ys: [15.0, 25.0] },
    ],
    shapes: [],
    stickies: [],
    texts: [],
    memberUids: [ownerUid],
    starredByUids: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeMeeting(hostUid, status = "UPCOMING", ts = past()) {
  return {
    title: "Math Live",
    description: "Algebra review",
    scheduledStartMillis: Date.now() + 3600000,
    durationMinutes: 60,
    hostUid,
    hostName: "Alice",
    memberUids: [hostUid],
    waitingRoomEnabled: true,
    passcodeEnabled: false,
    status,
    starredByUids: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot access any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("threads").get());
  await assertFails(db.collection("docs").get());
  await assertFails(db.collection("whiteboards").get());
  await assertFails(db.collection("meetings").get());
  await assertFails(db.collection("inviteCodes").doc("ABCDEF").get());
  await assertFails(db.collection("threads").doc("t1").set(makeThread(ALICE_UID)));
});

test("Users: owner create/update, immutable createdAt, reject cross-user and ghost fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      status: "AVAILABLE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Sharma",
      status: "BUSY",
      updatedAt: past(1000),
    })
  );

  // Immutable createdAt
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: past(500),
      updatedAt: past(500),
    })
  );

  // Future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: future(),
    })
  );

  // Ghost field & @DocumentId id
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      uid: BOB_UID,
      displayName: "Bob",
      status: "AVAILABLE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ status: "AWAY", updatedAt: past(500) }));
});

test("Threads & inviteCodes: create, share code, single-doc lookup only, valid/invalid self-join", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(10000);

  await assertSucceeds(alice.collection("threads").doc("t1").set(makeThread(ALICE_UID, ts)));

  // Unfiltered list denied; filtered list allowed
  await assertFails(alice.collection("threads").get());
  await assertSucceeds(alice.collection("threads").where("memberUids", "array-contains", ALICE_UID).get());

  // Non-member cannot read
  await assertFails(bob.collection("threads").doc("t1").get());

  // Alice creates invite code
  await assertSucceeds(
    alice.collection("inviteCodes").doc("ABCD23").set({
      targetType: "THREAD",
      targetId: "t1",
      ownerUid: ALICE_UID,
      createdAt: past(2000),
    })
  );
  await assertSucceeds(
    alice.collection("threads").doc("t1").update({ joinCode: "ABCD23", updatedAt: past(1500) })
  );

  // Non-owner cannot create invite code for Alice's thread
  await assertFails(
    bob.collection("inviteCodes").doc("WXYZ45").set({
      targetType: "THREAD",
      targetId: "t1",
      ownerUid: BOB_UID,
      createdAt: past(1500),
    })
  );

  // Invite codes: single-doc get allowed, list strictly denied
  await assertSucceeds(bob.collection("inviteCodes").doc("ABCD23").get());
  await assertFails(bob.collection("inviteCodes").get());

  // Forged invite code rejected
  await assertFails(
    bob.collection("threads").doc("t1").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`memberNames.${BOB_UID}`]: "Bob",
      lastJoinCode: "ZZZZ99",
      updatedAt: past(1000),
    })
  );

  // Self-join trying to rename Alice rejected
  await assertFails(
    bob.collection("threads").doc("t1").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`memberNames.${ALICE_UID}`]: "Hacked",
      [`memberNames.${BOB_UID}`]: "Bob",
      lastJoinCode: "ABCD23",
      updatedAt: past(1000),
    })
  );

  // Valid self-join succeeds
  await assertSucceeds(
    bob.collection("threads").doc("t1").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`memberNames.${BOB_UID}`]: "Bob",
      lastJoinCode: "ABCD23",
      updatedAt: past(900),
    })
  );

  // Bob can now read thread
  await assertSucceeds(bob.collection("threads").doc("t1").get());
  // Bob cannot delete Alice's thread
  await assertFails(bob.collection("threads").doc("t1").delete());
});

test("Messages: member can read prior history after join, edit own, react, non-member denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = past(10000);

  await assertSucceeds(alice.collection("threads").doc("t1").set(makeThread(ALICE_UID, ts)));
  await assertSucceeds(
    alice.collection("threads").doc("t1").collection("messages").doc("m1").set({
      threadId: "t1",
      memberUids: [ALICE_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Welcome class",
      reactions: {},
      starredByUids: [],
      edited: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Add Bob via invite code
  await assertSucceeds(
    alice.collection("inviteCodes").doc("JOIN22").set({
      targetType: "THREAD",
      targetId: "t1",
      ownerUid: ALICE_UID,
      createdAt: past(5000),
    })
  );
  await assertSucceeds(
    bob.collection("threads").doc("t1").update({
      memberUids: [ALICE_UID, BOB_UID],
      [`memberNames.${BOB_UID}`]: "Bob",
      lastJoinCode: "JOIN22",
      updatedAt: past(4000),
    })
  );

  // Bob sees prior message and can react, cannot edit Alice's text
  await assertSucceeds(bob.collection("threads").doc("t1").collection("messages").get());
  await assertSucceeds(
    bob.collection("threads").doc("t1").collection("messages").doc("m1").update({
      reactions: { "👍": ["Bob"] },
      updatedAt: past(3000),
    })
  );
  await assertFails(
    bob.collection("threads").doc("t1").collection("messages").doc("m1").update({
      text: "Tampered",
      edited: true,
      updatedAt: past(2000),
    })
  );

  // Alice can edit own message
  await assertSucceeds(
    alice.collection("threads").doc("t1").collection("messages").doc("m1").update({
      text: "Welcome physics class",
      edited: true,
      updatedAt: past(1000),
    })
  );

  // Charlie cannot read or send
  await assertFails(charlie.collection("threads").doc("t1").collection("messages").get());
});

test("Docs & Whiteboards: native collections, member edit, cross-user denied, valid join", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(10000);

  await assertSucceeds(alice.collection("docs").doc("d1").set(makeDoc(ALICE_UID, ts)));
  await assertFails(bob.collection("docs").doc("d1").get());
  await assertFails(alice.collection("docs").get());
  await assertSucceeds(alice.collection("docs").where("memberUids", "array-contains", ALICE_UID).get());

  await assertSucceeds(
    alice.collection("inviteCodes").doc("DOC234").set({
      targetType: "DOC",
      targetId: "d1",
      ownerUid: ALICE_UID,
      createdAt: past(4000),
    })
  );
  await assertSucceeds(
    bob.collection("docs").doc("d1").update({
      memberUids: [ALICE_UID, BOB_UID],
      lastJoinCode: "DOC234",
      updatedAt: past(3000),
    })
  );
  await assertSucceeds(
    bob.collection("docs").doc("d1").update({
      title: "Shared Lesson Notes",
      updatedAt: past(2000),
    })
  );

  await assertSucceeds(alice.collection("whiteboards").doc("w1").set(makeWhiteboard(ALICE_UID, ts)));
  await assertFails(bob.collection("whiteboards").doc("w1").get());
  await assertSucceeds(
    alice.collection("inviteCodes").doc("WBD234").set({
      targetType: "WHITEBOARD",
      targetId: "w1",
      ownerUid: ALICE_UID,
      createdAt: past(4000),
    })
  );
  await assertSucceeds(
    bob.collection("whiteboards").doc("w1").update({
      memberUids: [ALICE_UID, BOB_UID],
      lastJoinCode: "WBD234",
      updatedAt: past(3000),
    })
  );
  await assertSucceeds(bob.collection("whiteboards").doc("w1").get());
});

test("Meetings: forbid plaintext passcode, enforce PAST terminal state lock, host-only attendance", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = past(10000);

  // Plaintext passcode rejected
  await assertFails(
    alice.collection("meetings").doc("1234567890").set({
      ...makeMeeting(ALICE_UID, "UPCOMING", ts),
      passcode: "secret123",
    })
  );

  await assertSucceeds(
    alice.collection("meetings").doc("1234567890").set(makeMeeting(ALICE_UID, "UPCOMING", ts))
  );

  // Share upcoming meeting with Bob
  await assertSucceeds(
    alice.collection("inviteCodes").doc("MTG234").set({
      targetType: "MEETING",
      targetId: "1234567890",
      ownerUid: ALICE_UID,
      createdAt: past(8000),
    })
  );
  await assertSucceeds(
    bob.collection("meetings").doc("1234567890").update({
      memberUids: [ALICE_UID, BOB_UID],
      lastJoinCode: "MTG234",
      updatedAt: past(7000),
    })
  );

  // Attendance: host creates/lists; Bob cannot create or list
  await assertSucceeds(
    alice.collection("meetings").doc("1234567890").collection("attendance").doc("r1").set({
      meetingId: "1234567890",
      hostUid: ALICE_UID,
      participantIdentity: BOB_UID,
      participantName: "Bob",
      joinedAtMillis: Date.now() - 60000,
      durationSeconds: 0,
      createdAt: past(6000),
      updatedAt: past(6000),
    })
  );
  await assertSucceeds(
    alice
      .collection("meetings")
      .doc("1234567890")
      .collection("attendance")
      .where("hostUid", "==", ALICE_UID)
      .get()
  );
  await assertFails(
    bob
      .collection("meetings")
      .doc("1234567890")
      .collection("attendance")
      .where("hostUid", "==", ALICE_UID)
      .get()
  );
  await assertFails(
    bob.collection("meetings").doc("1234567890").collection("attendance").doc("r2").set({
      meetingId: "1234567890",
      hostUid: BOB_UID,
      participantIdentity: BOB_UID,
      participantName: "Bob",
      joinedAtMillis: Date.now() - 60000,
      durationSeconds: 0,
      createdAt: past(5000),
      updatedAt: past(5000),
    })
  );

  // Mark meeting PAST
  await assertSucceeds(
    alice.collection("meetings").doc("1234567890").update({
      status: "PAST",
      endedAtMillis: Date.now() - 1000,
      updatedAt: past(2000),
    })
  );

  // Terminal state lock: cannot reopen or edit title, CAN toggle star
  await assertFails(
    alice.collection("meetings").doc("1234567890").update({
      status: "UPCOMING",
      updatedAt: past(1000),
    })
  );
  await assertFails(
    alice.collection("meetings").doc("1234567890").update({
      title: "Edited After End",
      updatedAt: past(1000),
    })
  );
  await assertSucceeds(
    bob.collection("meetings").doc("1234567890").update({
      starredByUids: [BOB_UID],
      updatedAt: past(1000),
    })
  );
});
