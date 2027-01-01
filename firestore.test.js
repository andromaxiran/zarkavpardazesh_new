const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_zarkav_123";
const BOB_UID = "bob_zarkav_456";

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

function buildExplorationPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "محدوده مس رفسنجان",
    centerLat: 29.97,
    centerLon: 55.87,
    areaKm2: 1850.5,
    polygonSummary: "(30.250, 55.450) -> (30.250, 56.100) -> (29.750, 56.100)",
    tectonicBelt: "کمربند ماگمایی ارومیه-دختر",
    mineralPotentialScore: 88,
    dominantAlteration: "فیلیک - پتاسیک",
    alterationsSummary: "زون فیلیک گسترده همراه با سیلیسی‌شدن",
    faultsSummary: "تقاطع خطواره‌های شمال‌غرب - جنوب‌شرق",
    mineralIndicesSummary: "اندیس مس پورفیری و مولیبدن",
    geologySummary: "مجموعه‌های آتشفشانی ائوسن و توده‌های نفوذی میوسن",
    recommendedNextSteps: "نمونه‌برداری ژئوشیمیایی و برداشت مغناطیس‌سنجی",
    targetMinerals: ["مس", "مولیبدن", "طلا"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildTenderPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    tenderCode: "1405-8821",
    title: "بلوک اکتشافی سرچشمه",
    province: "کرمان",
    targetMineral: "مس پورفیری",
    centerLat: 29.97,
    centerLon: 55.87,
    areaHectares: 450.0,
    feasibilityScore: 84,
    geologicalMatch: "انطباق بالا با زون آلتراسیون فیلیک",
    riskAssessment: "ریسک دسترسی متوسط به دلیل توپوگرافی کوهستانی",
    biddingRecommendation: "تایید فنی اولیه برای بررسی میدانی",
    status: "EVALUATED",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write exploration_reports or tender_evaluations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("exploration_reports").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exploration_reports")
      .doc("rep_1")
      .set(buildExplorationPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tender_evaluations").get()
  );
});

test("Owner can create, list, partially update, and delete exploration_reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("exploration_reports");

  // Empty list query succeeds
  await assertSucceeds(col.orderBy("createdAt", "desc").get());

  // Valid Kotlin-aligned create succeeds
  await assertSucceeds(col.doc("rep_1").set(buildExplorationPayload(ALICE_UID)));

  // Valid partial update succeeds
  await assertSucceeds(
    col.doc("rep_1").update({
      title: "محدوده مس غرب رفسنجان (به‌روزرسانی)",
      recommendedNextSteps: "حفاری اکتشافی فاز یک",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    col.doc("rep_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field injection or ghost fields
  await assertFails(
    col.doc("rep_2").set(buildExplorationPayload(ALICE_UID, { id: "rep_2" }))
  );
  await assertFails(
    col.doc("rep_3").set(buildExplorationPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject out-of-range mineralPotentialScore
  await assertFails(
    col.doc("rep_4").set(buildExplorationPayload(ALICE_UID, { mineralPotentialScore: 150 }))
  );

  // Delete succeeds for owner
  await assertSucceeds(col.doc("rep_1").delete());
});

test("Owner can create, list, update non-archived, and enforce ARCHIVED lock on tender_evaluations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("tender_evaluations");

  await assertSucceeds(col.doc("ten_1").set(buildTenderPayload(ALICE_UID)));
  await assertSucceeds(col.orderBy("createdAt", "desc").get());

  // Archive tender
  await assertSucceeds(
    col.doc("ten_1").update({
      status: "ARCHIVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents updates after ARCHIVED
  await assertFails(
    col.doc("ten_1").update({
      title: "Modified after archive",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's reports and tenders", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exploration_reports")
      .doc("alice_rep")
      .set(buildExplorationPayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tender_evaluations")
      .doc("alice_ten")
      .set(buildTenderPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("exploration_reports").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("exploration_reports").doc("alice_rep").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exploration_reports")
      .doc("alice_rep")
      .delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tender_evaluations").get()
  );
});
