const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

function validAlarmPayload(uid, ts) {
  return {
    userId: uid,
    localId: 1,
    hour: 6,
    minute: 30,
    label: "Morning Workout",
    enabled: true,
    repeatDaysMask: 62,
    ringtoneTitle: "Cosmic Pulse",
    vibrate: true,
    snoozeMinutes: 5,
    maxSnoozeCount: 3,
    missionType: "MATH",
    missionDifficulty: "MEDIUM",
    missionConfigJson: "{\"questionCount\":3}",
    volumePercent: 90,
    gradualVolume: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated access is denied across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("alarms").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("alarms")
      .doc("alarm_1")
      .set(validAlarmPayload(ALICE_UID, past))
  );
});

test("Owner can create, update, list, and delete alarms with Kotlin-mirrored payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const alarmsCol = aliceDb.collection("users").doc(ALICE_UID).collection("alarms");

  // Empty subcollection list succeeds
  await assertSucceeds(alarmsCol.get());

  // Create alarm without @DocumentId `id` key (also verifies PUSHUP mission enum)
  await assertSucceeds(alarmsCol.doc("alarm_1").set({
    ...validAlarmPayload(ALICE_UID, created),
    missionType: "PUSHUP",
  }));

  // Partial update succeeds while preserving createdAt & userId
  await assertSucceeds(
    alarmsCol.doc("alarm_1").update({
      enabled: false,
      label: "Rest Day",
      missionType: "SAPATA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List populated alarms succeeds
  await assertSucceeds(alarmsCol.get());

  // Reject immutable createdAt modification
  await assertFails(
    alarmsCol.doc("alarm_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId `id` injection on create
  await assertFails(
    alarmsCol.doc("alarm_2").set({
      ...validAlarmPayload(ALICE_UID, created),
      id: "alarm_2",
    })
  );

  // Reject invalid mission enum
  await assertFails(
    alarmsCol.doc("alarm_3").set({
      ...validAlarmPayload(ALICE_UID, created),
      missionType: "INVALID_MISSION",
    })
  );

  // Reject future timestamp
  await assertFails(
    alarmsCol.doc("alarm_4").set({
      ...validAlarmPayload(ALICE_UID, new Date(Date.now() + 60000)),
    })
  );

  await assertSucceeds(alarmsCol.doc("alarm_1").delete());
});

test("Cross-user access to alarms, history, and preferences is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("alarms")
      .doc("bob_alarm")
      .set(validAlarmPayload(BOB_UID, created));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("preferences")
      .doc("main")
      .set({
        userId: BOB_UID,
        bedtimeHour: 22,
        bedtimeMinute: 30,
        wakeHour: 6,
        wakeMinute: 30,
        targetSleepMinutes: 480,
        themeMode: "DARK",
        languageCode: "en",
        defaultVolume: 85,
        defaultVibrate: true,
        defaultMissionDifficulty: "MEDIUM",
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("alarms").doc("bob_alarm").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("alarms").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("alarms")
      .doc("bob_alarm")
      .update({ label: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("preferences").doc("main").get()
  );
});

test("Owner can create and read history and preferences backups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const histRef = aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("hist_1");
  await assertSucceeds(
    histRef.set({
      userId: ALICE_UID,
      alarmLabel: "Wake Up",
      scheduledTimeMillis: 1732790000000,
      dismissedTimeMillis: 1732790060000,
      missionType: "BARCODE",
      snoozeCount: 1,
      sleepDurationMinutes: 450,
      createdAt: created,
    })
  );
  // History is append-only (no update)
  await assertFails(histRef.update({ snoozeCount: 0 }));

  const prefRef = aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("main");
  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      bedtimeHour: 23,
      bedtimeMinute: 0,
      wakeHour: 7,
      wakeMinute: 0,
      targetSleepMinutes: 480,
      themeMode: "DARK",
      languageCode: "en",
      defaultVolume: 90,
      defaultVibrate: true,
      defaultMissionDifficulty: "MEDIUM",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    prefRef.update({
      themeMode: "LIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
