const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_eco_123";
const BOB_UID = "bob_eco_456";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validSurvey(userId, now = new Date(Date.now() - 5000)) {
  return {
    userId,
    title: "陽明山二子坪春季樣線調查",
    location: "二子坪步道 0K-1.8K",
    surveyDate: "2026-12-26",
    weather: "晴",
    primaryHabitat: "森林/樹冠",
    notes: "清晨 6:30 開始調查",
    createdAt: now,
    updatedAt: now,
  };
}

function validObservation(userId, surveyId, now = new Date(Date.now() - 3000)) {
  return {
    userId,
    surveyId,
    surveyTitle: "陽明山二子坪春季樣線調查",
    speciesName: "台灣藍鵲",
    scientificName: "Urocissa caerulea",
    taxonGroup: "鳥類",
    totalCount: 4,
    primaryBehavior: "覓食",
    behaviorCounts: { 覓食: 3, 棲息: 1 },
    habitat: "森林/樹冠",
    microHabitat: "高層樹冠",
    observedAtText: "2026-12-26 07:15",
    weather: "晴",
    latitude: "25.1842",
    longitude: "121.5221",
    elevationMeters: "820",
    notes: "成群於相思樹枝頭覓食",
    photoLocalPath: "/data/user/0/app/files/survey_photos/obs_1.jpg",
    photoFileName: "obs_1.jpg",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write surveys or observations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("surveys").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("surveys").doc("s1").set(validSurvey(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("observations").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("observations").doc("o1").set(validObservation(ALICE_UID, "s1")));
});

test("Owner can create, list, partially update, and delete survey", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const surveyRef = aliceDb.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_1");

  await assertSucceeds(surveyRef.set(validSurvey(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("surveys").get());

  await assertSucceeds(
    surveyRef.update({
      title: "陽明山二子坪上午調查",
      weather: "多雲",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt must reject mutation
  await assertFails(
    surveyRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra ghost field or @DocumentId 'id' must be rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_2").set({
      ...validSurvey(ALICE_UID),
      id: "survey_2",
    })
  );
  await assertFails(
    surveyRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(surveyRef.delete());
});

test("Observation requires existing parent survey and valid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const surveys = aliceDb.collection("users").doc(ALICE_UID).collection("surveys");
  const obs = aliceDb.collection("users").doc(ALICE_UID).collection("observations");

  // Fails when parent survey does not exist
  await assertFails(obs.doc("obs_orphan").set(validObservation(ALICE_UID, "missing_survey")));

  // Create parent survey first
  await assertSucceeds(surveys.doc("survey_1").set(validSurvey(ALICE_UID)));

  // Valid create and partial update succeed
  await assertSucceeds(obs.doc("obs_1").set(validObservation(ALICE_UID, "survey_1")));
  await assertSucceeds(obs.get());
  await assertSucceeds(
    obs.doc("obs_1").update({
      totalCount: 5,
      behaviorCounts: { 覓食: 3, 棲息: 2 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid totalCount (0) rejected
  await assertFails(
    obs.doc("obs_1").update({
      totalCount: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    obs.doc("obs_future").set(validObservation(ALICE_UID, "survey_1", new Date(Date.now() + 60000)))
  );

  // Oversized speciesName rejected
  await assertFails(
    obs.doc("obs_long").set({
      ...validObservation(ALICE_UID, "survey_1"),
      speciesName: "鳥".repeat(81),
    })
  );

  await assertSucceeds(obs.doc("obs_1").delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_1").set(validSurvey(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("observations").doc("obs_1").set(validObservation(ALICE_UID, "survey_1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("surveys").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("observations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("observations").doc("obs_1").update({ totalCount: 99 }));
});

test("Owner can manage custom terminology and metric preferences; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    prefsRef.set({
      userId: ALICE_UID,
      customBehaviors: ["覓食", "鳴叫", "求偶展示"],
      customHabitats: ["森林/樹冠", "竹林"],
      customMicroHabitats: ["高層樹冠", "苔蘚地面"],
      selectedMetrics: ["RICHNESS", "SHANNON", "RAREFACTION"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    prefsRef.update({
      customBehaviors: ["覓食", "鳴叫", "求偶展示", "警戒"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Oversized list (>40 items) rejected
  await assertFails(
    prefsRef.update({
      customBehaviors: Array.from({ length: 41 }, (_, i) => `行為_${i}`),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
    customBehaviors: ["竄改"],
    updatedAt: new Date(Date.now() - 500),
  }));
});
