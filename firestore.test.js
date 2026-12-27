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

test("Owner can manage environmental records and new appearance/metric preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const surveys = aliceDb.collection("users").doc(ALICE_UID).collection("surveys");
  const envCol = aliceDb.collection("users").doc(ALICE_UID).collection("environment");
  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(surveys.doc("survey_env").set({
    ...validSurvey(ALICE_UID, now),
    enabledLogFields: ["TAXON_SPECIES", "COUNT", "MORPHOMETRICS"],
    enabledMorphometrics: ["重量(g)", "甲長(mm)"],
  }));

  await assertSucceeds(envCol.doc("env_1").set({
    userId: ALICE_UID,
    surveyId: "survey_env",
    surveyTitle: "陽明山二子坪春季樣線調查",
    recordedAtText: "2026-12-26 08:30",
    waterValues: { "水溫(°C)": "18.5", "pH": "7.2" },
    substrateValues: { "礫石(%)": "60", "沙質(%)": "40" },
    notes: "水色清澈",
    createdAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(envCol.get());

  await assertSucceeds(prefsRef.set({
    userId: ALICE_UID,
    customMorphometrics: ["重量(g)", "甲長(mm)", "甲寬(mm)"],
    customWaterMetrics: ["水溫(°C)", "pH", "溶氧量 DO(mg/L)"],
    customSubstrateMetrics: ["礫石(%)", "泥質(%)"],
    appLanguage: "zh-TW",
    bgTheme: "moss",
    fontScale: "large",
    createdAt: now,
    updatedAt: now,
  }));

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("environment").get());
});

test("Shared projects allow owner and verified collaborators to collaborate while blocking strangers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789", { email: "charlie@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 3000);

  const projRef = aliceDb.collection("sharedProjects").doc("shared_1");
  await assertSucceeds(projRef.set({
    ownerId: ALICE_UID,
    ownerName: "Alice",
    ownerEmail: "alice@example.com",
    title: "共同調查樣區",
    location: "烏來溪流",
    surveyDate: "2026-12-26",
    weather: "晴",
    primaryHabitat: "溪流/河岸",
    notes: "協作調查專案",
    collaboratorEmails: ["bob@example.com"],
    isPublicReadable: false,
    createdAt: now,
    updatedAt: now,
  }));

  // Bob (invited collaborator) can read, edit notes, and add entries
  const bobProj = bobDb.collection("sharedProjects").doc("shared_1");
  await assertSucceeds(bobProj.get());
  await assertSucceeds(bobProj.update({
    notes: "Bob 更新調查備註",
    updatedAt: new Date(Date.now() - 1000),
  }));
  // Bob cannot modify collaboratorEmails (owner-only)
  await assertFails(bobProj.update({
    collaboratorEmails: ["bob@example.com", "charlie@example.com"],
    updatedAt: new Date(Date.now() - 500),
  }));
  // Bob can add collaborative entry
  await assertSucceeds(bobProj.collection("entries").doc("entry_bob").set({
    projectId: "shared_1",
    authorId: BOB_UID,
    authorName: "Bob",
    authorEmail: "bob@example.com",
    entryType: "observation",
    speciesName: "翠鳥",
    scientificName: "Alcedo atthis",
    taxonGroup: "鳥類",
    totalCount: 2,
    primaryBehavior: "覓食",
    habitat: "溪流/河岸",
    observedAtText: "2026-12-26 09:10",
    morphometrics: { "體長(cm)": "16" },
    waterValues: {},
    substrateValues: {},
    notes: "溪邊捕魚",
    createdAt: now,
    updatedAt: now,
  }));

  // Stranger Charlie cannot read or write non-public project
  await assertFails(charlieDb.collection("sharedProjects").doc("shared_1").get());
  await assertFails(charlieDb.collection("sharedProjects").doc("shared_1").collection("entries").get());
  // Collaborator cannot delete project
  await assertFails(bobProj.delete());
  // Owner can delete project
  await assertSucceeds(projRef.delete());
});

test("Public forum supports signed-in posts, comments, reactions, and enforces author-only edit/delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 3000);

  // Unauthenticated cannot read or write
  await assertFails(unauthDb.collection("forumPosts").get());

  // Alice creates a post
  const postRef = aliceDb.collection("forumPosts").doc("post_1");
  await assertSucceeds(postRef.set({
    authorId: ALICE_UID,
    authorName: "Alice",
    authorEmail: "alice@example.com",
    category: "物種辨識",
    title: "陽明山遇見臺灣藍鵲群聚覓食",
    content: "今天清晨在二子坪看到約 6 隻臺灣藍鵲，附上觀察心得。",
    reactions: {},
    commentCount: 0,
    createdAt: now,
    updatedAt: now,
  }));

  // Bob can read, react, add comment, and bump commentCount by 1
  const bobPostRef = bobDb.collection("forumPosts").doc("post_1");
  await assertSucceeds(bobPostRef.get());
  await assertSucceeds(bobPostRef.update({
    reactions: { "🐦": [BOB_UID] },
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(bobPostRef.collection("comments").doc("c_1").set({
    postId: "post_1",
    authorId: BOB_UID,
    authorName: "Bob",
    content: "太棒的觀察紀錄！",
    reactions: {},
    createdAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(bobPostRef.update({
    commentCount: 1,
    updatedAt: new Date(Date.now() - 900),
  }));

  // Bob cannot edit Alice's title or delete Alice's post
  await assertFails(bobPostRef.update({
    title: "被竄改標題",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(bobPostRef.delete());

  // Alice can also save observation with individualRecords matrix
  const surveyRef = aliceDb.collection("users").doc(ALICE_UID).collection("surveys").doc("survey_m");
  await assertSucceeds(surveyRef.set(validSurvey(ALICE_UID, now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("observations").doc("obs_m").set({
    ...validObservation(ALICE_UID, "survey_m", now),
    speciesName: "臺灣澤蟹",
    individualRecords: [
      { "重量(g)": "12.4", "甲長(mm)": "24.1", "甲寬(mm)": "28.5", "_photoLocalPath": "/tmp/a.jpg", "_photoFileName": "a.jpg" },
      { "重量(g)": "9.8", "甲長(mm)": "20.2", "甲寬(mm)": "24.0" },
    ],
  }));

  // Post author can delete Bob's comment and the post
  await assertSucceeds(postRef.collection("comments").doc("c_1").delete());
  await assertSucceeds(postRef.delete());
});


