const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_kyushu_123";
const BOB_UID = "bob_kyushu_456";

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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("station_stamps").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("station_stamps").doc("hakata").set({
      userId: ALICE_UID,
      stationId: "hakata",
      stationNameJa: "博多",
      stationNameZh: "博多",
      prefecture: "福岡縣",
      unlockedVia: "EXPLORE",
      quizCorrectCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update UserProfile; rejects ghost fields and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "九州旅人",
      totalScore: 0,
      quizzesCompleted: 0,
      bestStreak: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "博多鐵道迷",
      totalScore: 450,
      quizzesCompleted: 1,
      bestStreak: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write rejection
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ totalScore: 9999, updatedAt: now }));
});

test("Owner can create, list, and update StationStamp; rejects non-Kyushu prefecture and @DocumentId id key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_stamps").doc("hakata").set({
      userId: ALICE_UID,
      stationId: "hakata",
      stationNameJa: "博多",
      stationNameZh: "博多",
      prefecture: "福岡縣",
      unlockedVia: "EXPLORE",
      quizCorrectCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_stamps").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_stamps").doc("hakata").update({
      unlockedVia: "QUIZ",
      quizCorrectCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject non-Kyushu prefecture
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_stamps").doc("tokyo").set({
      userId: ALICE_UID,
      stationId: "tokyo",
      stationNameJa: "東京",
      stationNameZh: "東京",
      prefecture: "東京都",
      unlockedVia: "EXPLORE",
      quizCorrectCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject storing @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_stamps").doc("kumamoto").set({
      id: "kumamoto",
      userId: ALICE_UID,
      stationId: "kumamoto",
      stationNameJa: "熊本",
      stationNameZh: "熊本",
      prefecture: "熊本縣",
      unlockedVia: "EXPLORE",
      quizCorrectCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("station_stamps").get());
});

test("Owner can create/update TrainDexEntry and create immutable QuizRunRecord", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("train_dex").doc("jr_kyushu_800").set({
      userId: ALICE_UID,
      trainKey: "jr_kyushu_800",
      trainModel: "JR九州 800系新幹線 つばめ",
      series: "800系",
      operatorName: "JR九州",
      routeName: "九州新幹線",
      bestConfidence: 92,
      recognitionCount: 1,
      summary: "九州新幹線經典紅色燕子塗裝列車。",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("train_dex").doc("jr_kyushu_800").update({
      bestConfidence: 96,
      recognitionCount: 2,
      lastHints: "博多站新幹線月台",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_runs").doc("run_1").set({
      userId: ALICE_UID,
      difficulty: "INTERMEDIATE",
      score: 680,
      correctCount: 4,
      totalQuestions: 5,
      maxStreak: 3,
      createdAt: created,
    })
  );

  // Quiz runs are immutable
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_runs").doc("run_1").update({
      score: 9999,
    })
  );
});
