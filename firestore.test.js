const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_temple_123";
const BOB_UID = "bob_temple_456";
const CHARLIE_UID = "charlie_temple_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "Jade Explorer",
    friendCode: "JADE99",
    gold: 250,
    highestLevel: 2,
    bestScore: 14500,
    totalStars: 5,
    equippedTurretSkin: "turret_jade_frog",
    equippedMarbleSkin: "marble_classic",
    equippedEffect: "fx_emerald_spark",
    languageCode: "AZ",
    ownedItems: ["turret_jade_frog", "marble_classic", "fx_emerald_spark"],
    powerUpBomb: 2,
    powerUpSlow: 2,
    powerUpLaser: 2,
    powerUpReverse: 1,
    levelStars: { "1": 3, "2": 2 },
    levelScores: { "1": 9500, "2": 14500 },
    friendUids: [],
    duelWins: 1,
    duelPlayed: 2,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboard(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "Jade Explorer",
    friendCode: "JADE99",
    bestScore: 14500,
    highestLevel: 2,
    totalStars: 5,
    duelWins: 1,
    equippedTurretSkin: "turret_jade_frog",
    publicVisible: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validWaitingRoom(hostUid, ts = new Date(Date.now() - 2000)) {
  return {
    hostUid: hostUid,
    hostName: "Alice",
    guestUid: "",
    guestName: "",
    memberUids: [hostUid],
    levelId: 1,
    seed: 123456,
    status: "WAITING",
    hostScore: 0,
    guestScore: 0,
    hostCombo: 0,
    guestCombo: 0,
    hostDanger: 0,
    guestDanger: 0,
    hostAttacks: 0,
    guestAttacks: 0,
    hostFinished: false,
    guestFinished: false,
    winnerUid: "",
    createdAt: ts,
    updatedAt: ts,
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

// 1. Unauthenticated denial
test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(
    unauthDb.collection("leaderboards").where("publicVisible", "==", true).get()
  );
  await assertFails(unauthDb.collection("duelRooms").doc("AB12CD").set(validWaitingRoom(ALICE_UID)));
});

// 2. User profile owner CRUD, cross-user isolation, and schema guards
test("User profile: owner create/update works; cross-user, ghost fields, future timestamps, and id injection fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gold: 500,
      bestScore: 22000,
      languageCode: "TR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      gold: 99999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp & @DocumentId 'id' injection
  const badFuture = validProfile(BOB_UID, new Date(Date.now() + 60000));
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(badFuture));
  const withId = { ...validProfile(BOB_UID), id: BOB_UID };
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(withId));
});

// 3. Leaderboard read/query alignment & owner-only write
test("Leaderboard: filtered publicVisible query succeeds; unfiltered query fails; only owner writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(ALICE_UID).set(validLeaderboard(ALICE_UID, created))
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    bobDb.collection("leaderboards").where("publicVisible", "==", true).get()
  );

  // Friend code lookup query matching Kotlin repository succeeds
  await assertSucceeds(
    bobDb
      .collection("leaderboards")
      .where("publicVisible", "==", true)
      .where("friendCode", "==", "JADE99")
      .get()
  );

  // Unfiltered list fails
  await assertFails(bobDb.collection("leaderboards").get());

  // Cross-user overwrite fails
  await assertFails(
    bobDb.collection("leaderboards").doc(ALICE_UID).update({
      bestScore: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// 4. Live 1v1 Duel Rooms lifecycle, member isolation, and terminal locking
test("DuelRoom: create -> guest join -> live telemetry updates -> finish -> terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Host creates WAITING room
  await assertSucceeds(
    aliceDb.collection("duelRooms").doc("ZUM42X").set(validWaitingRoom(ALICE_UID, created))
  );

  // Invalid room code rejected
  await assertFails(
    aliceDb.collection("duelRooms").doc("bad").set(validWaitingRoom(ALICE_UID, created))
  );

  // Guest can get WAITING room and join it
  await assertSucceeds(bobDb.collection("duelRooms").doc("ZUM42X").get());
  await assertSucceeds(
    bobDb.collection("duelRooms").doc("ZUM42X").update({
      guestUid: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Non-member Charlie cannot read or tamper with active PLAYING room
  await assertFails(charlieDb.collection("duelRooms").doc("ZUM42X").get());
  await assertFails(
    charlieDb.collection("duelRooms").doc("ZUM42X").update({
      hostScore: 9999,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Host updates own score; cannot tamper with guestScore
  await assertSucceeds(
    aliceDb.collection("duelRooms").doc("ZUM42X").update({
      hostScore: 4200,
      hostCombo: 4,
      hostDanger: 32,
      hostAttacks: 1,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertFails(
    aliceDb.collection("duelRooms").doc("ZUM42X").update({
      guestScore: 500,
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Guest updates own score and finishes match
  await assertSucceeds(
    bobDb.collection("duelRooms").doc("ZUM42X").update({
      guestScore: 5800,
      guestCombo: 5,
      guestDanger: 20,
      guestFinished: true,
      status: "FINISHED",
      winnerUid: BOB_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Terminal state lock: no further updates after FINISHED
  await assertFails(
    aliceDb.collection("duelRooms").doc("ZUM42X").update({
      hostScore: 99999,
      winnerUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Scoped memberUids list query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("duelRooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("duelRooms").get());
});
