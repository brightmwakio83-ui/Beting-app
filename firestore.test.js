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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "SharpAlice",
    virtualBalance: 1000.0,
    houseMarginPercent: 5.0,
    totalVolume: 0.0,
    totalPayouts: 0.0,
    houseProfit: 0.0,
    wonCount: 0,
    lostCount: 0,
    currentStreak: 0,
    lastBonusEpochDay: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSlipPayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    matchSummary: "Arsenal vs Chelsea",
    selectionCount: 1,
    legs: [
      {
        matchId: "m_epl_1",
        matchTitle: "Arsenal vs Chelsea",
        sport: "SOCCER",
        pickLabel: "Arsenal Win",
        offeredOdds: 1.85,
        fairProbability: 0.51,
      },
    ],
    stake: 100.0,
    combinedOdds: 1.85,
    combinedFairProb: 0.51,
    vigPercent: 5.0,
    potentialPayout: 185.0,
    expectedVigProfit: 5.65,
    status: "ACTIVE",
    actualPayout: 0.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardPayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    handle: "SharpAlice",
    netProfit: 245.5,
    winRate: 62.5,
    totalSlips: 8,
    currentStreak: 3,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("slips").get()
  );
  await assertFails(unauth.collection("leaderboard").get());
});

test("User profile: owner create, partial update, immutable guards, cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);

  // Create valid profile
  await assertSucceeds(ref.set(validProfilePayload(ALICE_UID)));

  // Reject listing /users
  await assertFails(alice.collection("users").get());

  // Valid partial update
  await assertSucceeds(
    ref.update({
      virtualBalance: 900.0,
      houseMarginPercent: 7.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read or write
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      virtualBalance: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    ref.update({
      virtualBalance: 850.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject vig > 20%
  await assertFails(
    ref.update({
      houseMarginPercent: 25.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Claim daily bonus with optional bonusStreak
  await assertSucceeds(
    ref.update({
      virtualBalance: 1100.0,
      lastBonusEpochDay: Math.floor(Date.now() / 86400000),
      bonusStreak: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative bonusStreak
  await assertFails(
    ref.update({
      bonusStreak: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Prediction slips: create ACTIVE, list owned, settle once, lock terminal state", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const slipRef = alice.collection("users").doc(ALICE_UID).collection("slips").doc("slip_1");

  // Empty list query succeeds for owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("slips").get()
  );

  // Cross-user list denied
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("slips").get()
  );

  // Reject slip containing forbidden @DocumentId field `id`
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("slips").doc("slip_bad").set({
      id: "slip_bad",
      ...validSlipPayload(ALICE_UID),
    })
  );

  // Reject creating already-WON slip
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("slips").doc("slip_cheated").set({
      ...validSlipPayload(ALICE_UID),
      status: "WON",
      actualPayout: 185.0,
    })
  );

  // Valid ACTIVE slip creation
  await assertSucceeds(slipRef.set(validSlipPayload(ALICE_UID)));

  // Valid query matching repository
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("slips")
      .orderBy("createdAt", "desc")
      .limit(50)
      .get()
  );

  // Cross-user read denied
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("slips").doc("slip_1").get()
  );

  // Settle ACTIVE -> WON
  await assertSucceeds(
    slipRef.update({
      status: "WON",
      actualPayout: 185.0,
      outcomeNote: "Simulated win: Arsenal Win landed.",
      settledAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locking: cannot update settled slip again
  await assertFails(
    slipRef.update({
      status: "LOST",
      actualPayout: 0.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner can delete settled slip
  await assertSucceeds(slipRef.delete());
});

test("Leaderboard: signed-in read, owner-only write, zero spoofing", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID))
  );

  // Bob cannot overwrite Alice's leaderboard row
  await assertFails(
    bob.collection("leaderboard").doc(ALICE_UID).update({
      netProfit: -9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot spoof Alice's userId under Bob's doc ID
  await assertFails(
    bob.collection("leaderboard").doc(BOB_UID).set(validLeaderboardPayload(ALICE_UID))
  );

  // Reject PII ghost field (email)
  await assertFails(
    bob.collection("leaderboard").doc(BOB_UID).set({
      ...validLeaderboardPayload(BOB_UID),
      email: "bob@example.com",
    })
  );

  // Unbounded list query is denied
  await assertFails(
    bob.collection("leaderboard").orderBy("netProfit", "desc").get()
  );

  // Signed-in bounded leaderboard query matches repository
  await assertSucceeds(
    bob.collection("leaderboard").orderBy("netProfit", "desc").limit(50).get()
  );
});
