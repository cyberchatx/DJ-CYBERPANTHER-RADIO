const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_cyberpanther";
const OTHER_UID = "listener_123";
const ADMIN_EMAIL = "KBDJCYBERPANTHER@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function adminCtx() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function unverifiedAdminCtx() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function otherUserCtx() {
  return testEnv.authenticatedContext(OTHER_UID, {
    email: "listener@example.com",
    email_verified: true,
  });
}

test("Station config: admin can create & update; non-admin & unverified admin denied", async () => {
  const now = new Date(Date.now() - 2000);
  const payload = {
    stationName: "DJ CYBERPANTHER RADIO",
    tagline: "0% Werbung • Live Schweiz-Verkehr",
    moderatorStyle: "ENERGETIC",
    autoTrafficEnabled: true,
    trafficIntervalMinutes: 30,
    autoModerationEnabled: true,
    newYearMaxDailyPlays: 4,
    updatedBy: ADMIN_UID,
    updatedAt: now,
  };

  await assertFails(testEnv.unauthenticatedContext().firestore().collection("stations").doc("main").set(payload));
  await assertFails(otherUserCtx().firestore().collection("stations").doc("main").set(payload));
  await assertFails(unverifiedAdminCtx().firestore().collection("stations").doc("main").set({ ...payload, updatedBy: "spoof_uid" }));
  await assertSucceeds(adminCtx().firestore().collection("stations").doc("main").set(payload));
  await assertSucceeds(adminCtx().firestore().collection("stations").doc("main").get());
  await assertSucceeds(testEnv.unauthenticatedContext().firestore().collection("stations").doc("main").get());
});

test("Tracks: Kotlin create, partial update, enabled list query, and security rejections", async () => {
  const created = new Date(Date.now() - 5000);
  const trackPayload = {
    title: "New Year mix",
    artist: "DJ Cyberpanther",
    fileName: "New Year mix.mp3",
    category: "NEW_YEAR_EXCLUSIVE",
    maxDailyPlays: 4,
    enabled: true,
    uploadedBy: ADMIN_UID,
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(otherUserCtx().firestore().collection("stations").doc("main").collection("tracks").doc("ny_1").set(trackPayload));
  await assertFails(adminCtx().firestore().collection("stations").doc("main").collection("tracks").doc("ny_bad").set({ ...trackPayload, id: "ny_bad" }));
  await assertSucceeds(adminCtx().firestore().collection("stations").doc("main").collection("tracks").doc("ny_1").set(trackPayload));

  // Partial update preserves createdAt and uploadedBy
  await assertSucceeds(
    adminCtx().firestore().collection("stations").doc("main").collection("tracks").doc("ny_1").update({
      title: "New Year Mix 2026",
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation must fail
  await assertFails(
    adminCtx().firestore().collection("stations").doc("main").collection("tracks").doc("ny_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Public filtered query (matches Kotlin observeTracks(isAdmin = false)) succeeds; unfiltered fails
  await assertSucceeds(
    testEnv.unauthenticatedContext().firestore().collection("stations").doc("main").collection("tracks").where("enabled", "==", true).get()
  );
  await assertFails(
    testEnv.unauthenticatedContext().firestore().collection("stations").doc("main").collection("tracks").get()
  );
});

test("Daily play counters: admin only write with date format validation", async () => {
  const validPayload = {
    trackId: "track_new_year_mix",
    dateKey: "2026-12-31",
    playCount: 2,
    updatedAt: new Date(Date.now() - 1000),
  };
  await assertFails(otherUserCtx().firestore().collection("stations").doc("main").collection("daily_plays").doc("ny_2026_12_31").set(validPayload));
  await assertSucceeds(adminCtx().firestore().collection("stations").doc("main").collection("daily_plays").doc("ny_2026_12_31").set(validPayload));
  await assertFails(adminCtx().firestore().collection("stations").doc("main").collection("daily_plays").doc("ny_bad").set({ ...validPayload, dateKey: "31.12.2026" }));
});

test("Live broadcast channel: public get, admin-only override write, and validation", async () => {
  const now = new Date(Date.now() - 1000);
  const validBroadcast = {
    trackId: "track_schwiiz_im_bass",
    startedAtMs: Date.now() - 5000,
    durationMs: 413184,
    sequence: 1,
    dateKey: "2026-12-31",
    mode: "ADMIN_OVERRIDE",
    updatedBy: ADMIN_UID,
    updatedAt: now,
  };

  const broadcastRef = (ctx) =>
    ctx.firestore().collection("stations").doc("main").collection("broadcast").doc("live");

  // Unauthenticated, other user, and unverified admin cannot create/update
  await assertFails(broadcastRef(testEnv.unauthenticatedContext()).set(validBroadcast));
  await assertFails(broadcastRef(otherUserCtx()).set(validBroadcast));
  await assertFails(broadcastRef(unverifiedAdminCtx()).set({ ...validBroadcast, updatedBy: "spoof_uid" }));

  // Invalid mode, dateKey, durationMs, or spoofed updatedBy must fail
  await assertFails(broadcastRef(adminCtx()).set({ ...validBroadcast, mode: "PRIVATE" }));
  await assertFails(broadcastRef(adminCtx()).set({ ...validBroadcast, dateKey: "31-12-2026" }));
  await assertFails(broadcastRef(adminCtx()).set({ ...validBroadcast, durationMs: 500 }));
  await assertFails(broadcastRef(adminCtx()).set({ ...validBroadcast, updatedBy: OTHER_UID }));

  // Verified admin can create and update; anyone can get single doc, only admin can list
  await assertSucceeds(broadcastRef(adminCtx()).set(validBroadcast));
  await assertSucceeds(broadcastRef(testEnv.unauthenticatedContext()).get());
  await assertSucceeds(broadcastRef(otherUserCtx()).get());
  await assertFails(
    testEnv.unauthenticatedContext().firestore().collection("stations").doc("main").collection("broadcast").get()
  );
  await assertSucceeds(
    adminCtx().firestore().collection("stations").doc("main").collection("broadcast").get()
  );
  await assertSucceeds(
    broadcastRef(adminCtx()).update({
      mode: "AUTO_SYNC",
      sequence: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(broadcastRef(adminCtx()).delete());
});

