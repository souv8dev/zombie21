const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ghost_1";
const BOB_UID = "bob_ghost_2";
const CHARLIE_UID = "charlie_ghost_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function buildSavedMatchPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    mapId: "gas_station",
    round: 7,
    points: 4250,
    kills: 64,
    headshots: 21,
    health: 150,
    maxHealth: 250,
    primaryWeaponId: "m1911",
    primaryAmmoInMag: 8,
    primaryReserveAmmo: 64,
    primaryPapped: false,
    secondaryWeaponId: "ray_gun",
    secondaryAmmoInMag: 20,
    secondaryReserveAmmo: 160,
    secondaryPapped: true,
    thirdWeaponId: "",
    thirdAmmoInMag: 0,
    thirdReserveAmmo: 0,
    thirdPapped: false,
    activeSlot: 1,
    grenades: 3,
    perks: ["juggernog", "speed_cola"],
    openedDoors: ["door_garage", "door_station_inside"],
    powerOn: true,
    mysteryBoxUses: 3,
    playerX: 2.5,
    playerZ: -4.0,
    playerYaw: 90.0,
    status: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write profiles, saves, or lobbies", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("savedMatches").get()
  );
  await assertFails(unauthDb.collection("lobbies").doc("GZ4821").get());
  await assertFails(unauthDb.collection("lobbies").get());
});

test("SurvivorProfile create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "Ghost_01",
      bestRound: 12,
      totalKills: 340,
      matchesPlayed: 5,
      aimSensitivity: 1.4,
      touchScale: 1.0,
      invertY: false,
      autoSprint: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bestRound: 18,
      aimSensitivity: 1.8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & cross-user read/write
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      callsign: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SavedMatch CRUD, immutable fields, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const saveRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("savedMatches")
    .doc("save_gas_station");

  await assertSucceeds(saveRef.set(buildSavedMatchPayload(ALICE_UID)));

  // List own savedMatches
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedMatches").get()
  );

  // Cross-user list/get denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedMatches").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("savedMatches")
      .doc("save_gas_station")
      .get()
  );

  // Reject @DocumentId 'id' in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("savedMatches")
      .doc("save_2")
      .set(buildSavedMatchPayload(ALICE_UID, { id: "save_2" }))
  );

  // Valid partial progress update
  await assertSucceeds(
    saveRef.update({
      round: 9,
      points: 7800,
      kills: 102,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Mark match finished -> subsequent updates must fail
  await assertSucceeds(
    saveRef.update({
      status: "finished",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    saveRef.update({
      round: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Online co-op lobby lifecycle, member isolation, and player subcollection sync", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const lobbyRef = aliceDb.collection("lobbies").doc("GZ4821");
  await assertSucceeds(
    lobbyRef.set({
      hostId: ALICE_UID,
      mapId: "gas_station",
      status: "waiting",
      round: 1,
      powerOn: false,
      openedDoors: [],
      memberUids: [ALICE_UID],
      maxPlayers: 4,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered lobbies query must fail
  await assertFails(bobDb.collection("lobbies").get());

  // Bob joins waiting lobby by room code
  await assertSucceeds(
    bobDb.collection("lobbies").doc("GZ4821").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member-filtered lobbies list succeeds for Bob
  await assertSucceeds(
    bobDb
      .collection("lobbies")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob writes his own player state inside lobby
  await assertSucceeds(
    bobDb
      .collection("lobbies")
      .doc("GZ4821")
      .collection("players")
      .doc(BOB_UID)
      .set({
        playerId: BOB_UID,
        lobbyId: "GZ4821",
        callsign: "Survivor_Bob",
        memberUids: [ALICE_UID, BOB_UID],
        posX: 1.5,
        posY: 0.0,
        posZ: 2.0,
        yaw: 45.0,
        posture: "stand",
        weaponId: "m1911",
        health: 100,
        points: 500,
        kills: 0,
        downed: false,
        ready: true,
        updatedAt: new Date(Date.now() - 800),
      })
  );

  // Charlie (non-member) cannot list players unfiltered, get Bob's doc, create a doc in lobby, or overwrite Bob's doc
  await assertFails(
    charlieDb.collection("lobbies").doc("GZ4821").collection("players").get()
  );
  await assertFails(
    charlieDb.collection("lobbies").doc("GZ4821").collection("players").doc(BOB_UID).get()
  );
  await assertFails(
    charlieDb
      .collection("lobbies")
      .doc("GZ4821")
      .collection("players")
      .doc(CHARLIE_UID)
      .set({
        playerId: CHARLIE_UID,
        lobbyId: "GZ4821",
        callsign: "Intruder",
        memberUids: [CHARLIE_UID],
        posX: 0.0,
        posY: 0.0,
        posZ: 0.0,
        yaw: 0.0,
        posture: "stand",
        weaponId: "m1911",
        health: 100,
        points: 500,
        kills: 0,
        downed: false,
        ready: true,
        updatedAt: new Date(Date.now() - 800),
      })
  );
  await assertFails(
    charlieDb
      .collection("lobbies")
      .doc("GZ4821")
      .collection("players")
      .doc(BOB_UID)
      .update({ health: 0 })
  );

  // Alice (member) lists lobby players filtered by memberUids
  await assertSucceeds(
    aliceDb
      .collection("lobbies")
      .doc("GZ4821")
      .collection("players")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});
