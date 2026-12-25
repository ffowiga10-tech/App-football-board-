const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_guest_456";
const CHARLIE_UID = "charlie_outsider_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validMatchPayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomCode: "AB12CD",
    boardMode: "foosball",
    status: "waiting",
    hostUid: ALICE_UID,
    hostName: "Alice",
    memberUids: [ALICE_UID],
    targetGoals: 5,
    homeScore: 0,
    awayScore: 0,
    ballX: 0,
    ballY: 0,
    ballZ: 0,
    ballVx: 0,
    ballVy: 0,
    homeRodOffsets: [0, 0, 0, 0],
    homeRodKick: [0, 0, 0, 0],
    awayRodOffsets: [0, 0, 0, 0],
    awayRodKick: [0, 0, 0, 0],
    guestSlideDir: 0,
    guestActiveRod: 2,
    guestKickSeq: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Player One",
    provider: "google",
    avatarColor: "#DC3E45",
    matchesPlayed: 0,
    wins: 0,
    goalsScored: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write profiles or matches", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(db.collection("matches").doc("AB12CD").set(validMatchPayload()));
  await assertFails(db.collection("matches").where("status", "==", "waiting").get());
});

test("User profile enforces strict owner isolation and immutable provider/createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Allowed partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 1,
      matchesPlayed: 1,
      goalsScored: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject provider tampering and ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      provider: "github",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Match lifecycle: create, quick-match query, guest join, host sync, guest input, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Host creates waiting match
  await assertSucceeds(aliceDb.collection("matches").doc("AB12CD").set(validMatchPayload()));

  // Guest runs aligned quick-match query
  await assertSucceeds(
    bobDb
      .collection("matches")
      .where("status", "==", "waiting")
      .where("boardMode", "==", "foosball")
      .get()
  );

  // Host cannot join their own match
  await assertFails(
    aliceDb.collection("matches").doc("AB12CD").update({
      guestUid: ALICE_UID,
      guestName: "Alice",
      memberUids: [ALICE_UID, ALICE_UID],
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Guest joins waiting room
  await assertSucceeds(
    bobDb.collection("matches").doc("AB12CD").update({
      guestUid: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider cannot read active match
  await assertFails(charlieDb.collection("matches").doc("AB12CD").get());

  // Host syncs ball & scores
  await assertSucceeds(
    aliceDb.collection("matches").doc("AB12CD").update({
      ballX: 0.42,
      ballY: -0.15,
      ballZ: 0.02,
      ballVx: 1.5,
      ballVy: -0.3,
      homeRodOffsets: [0.1, -0.2, 0.05, 0.0],
      homeRodKick: [0, 0.8, 0, 0],
      homeScore: 1,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Guest cannot forge score updates
  await assertFails(
    bobDb.collection("matches").doc("AB12CD").update({
      awayScore: 5,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Guest sends valid 4-button rod controls
  await assertSucceeds(
    bobDb.collection("matches").doc("AB12CD").update({
      guestSlideDir: 1,
      guestActiveRod: 3,
      guestKickSeq: 4,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Host ends match
  await assertSucceeds(
    aliceDb.collection("matches").doc("AB12CD").update({
      status: "finished",
      winnerUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locking prevents further updates
  await assertFails(
    bobDb.collection("matches").doc("AB12CD").update({
      guestSlideDir: -1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Chat messages and emoji reactions enforce participant isolation and strict bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("matches").doc("RM99ZZ").set(validMatchPayload({ roomCode: "RM99ZZ" })));
  await assertSucceeds(
    bobDb.collection("matches").doc("RM99ZZ").update({
      guestUid: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const msgRef = aliceDb.collection("matches").doc("RM99ZZ").collection("messages").doc("m1");
  await assertSucceeds(
    msgRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Good luck!",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Aligned participant query succeeds
  await assertSucceeds(
    bobDb
      .collection("matches")
      .doc("RM99ZZ")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Outsider cannot read or post chat
  await assertFails(
    charlieDb.collection("matches").doc("RM99ZZ").collection("messages").doc("m2").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: CHARLIE_UID,
      senderName: "Eve",
      text: "Spam",
      createdAt: new Date(Date.now() - 400),
    })
  );

  // Oversized message rejected
  await assertFails(
    bobDb.collection("matches").doc("RM99ZZ").collection("messages").doc("m3").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "a".repeat(161),
      createdAt: new Date(Date.now() - 400),
    })
  );

  // Valid emoji reaction succeeds; invalid emoji fails
  await assertSucceeds(
    bobDb.collection("matches").doc("RM99ZZ").collection("reactions").doc("r1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      team: "AWAY",
      emoji: "🔥",
      createdAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobDb.collection("matches").doc("RM99ZZ").collection("reactions").doc("r2").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      team: "AWAY",
      emoji: "💀",
      createdAt: new Date(Date.now() - 300),
    })
  );

  // Messages are immutable
  await assertFails(msgRef.update({ text: "Edited" }));
  await assertFails(msgRef.delete());
});
