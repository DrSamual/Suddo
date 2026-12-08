const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shuddho_123";
const BOB_UID = "bob_shuddho_456";
const ADMIN_UID = "admin_shuddho_001";
const ADMIN_EMAIL = "abdullahgalib0@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function validProductPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    barcode: "7622210449283",
    name: "KitKat 4 Finger Milk Chocolate",
    brand: "KitKat",
    imageUrl: "https://images.openfoodfacts.org/images/products/762/221/044/9283/front_en.jpg",
    quantity: "41.5g",
    categories: "Snacks, Sweet snacks, Chocolate bars",
    originCountry: "Switzerland",
    motherCompany: "Nestle S.A.",
    motherCompanyCountry: "Switzerland",
    corporateDetails: "Nestle S.A. parent conglomerate",
    healthGrade: "POOR",
    healthScore: 34,
    healthSummary: "High sugar and saturated fat.",
    nutriScore: "e",
    novaGroup: 4,
    energyKcal: 518.0,
    sugarGrams: 49.0,
    fatGrams: 27.0,
    saturatedFatGrams: 15.0,
    sodiumMg: 85.0,
    proteinGrams: 6.5,
    halalStatus: "HALAL",
    halalDetails: "No haram ingredients detected.",
    ingredientsText: "Sugar, wheat flour, skimmed milk powder, cocoa butter",
    additives: ["en:e322"],
    allergens: ["en:milk", "en:gluten"],
    aiThinkingAnalysis: "Deep corporate and nutrition analysis.",
    dataSource: "OpenFoodFacts + Gemini AI",
    aiAnalyzed: true,
    contributedBy: uid,
    scanCount: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validUserScanPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    barcode: "7622210449283",
    name: "KitKat 4 Finger Milk Chocolate",
    brand: "KitKat",
    motherCompany: "Nestle S.A.",
    healthGrade: "POOR",
    healthScore: 34,
    halalStatus: "HALAL",
    imageUrl: "https://images.openfoodfacts.org/images/products/762/221/044/9283/front_en.jpg",
    bookmarked: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSponsoredPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    name: "Khaas Food Pure Honey",
    brandAndCountry: "Khaas Food (Bangladesh)",
    categoryKeywords: "sweet, chocolate, spread, breakfast",
    reasonBn: "শতভাগ খাঁটি ও দেশীয় প্রাকৃতিক বিকল্প।",
    reasonEn: "100% pure local Bangladeshi natural alternative.",
    actionUrl: "https://khaasfood.com",
    bangladeshi: true,
    active: true,
    priority: 10,
    impressions: 0,
    clicks: 0,
    createdBy: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validVerifiedBrandPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    brandName: "Meril",
    motherCompany: "Square Toiletries Ltd.",
    country: "Bangladesh",
    verificationTipBn: "SQUARE হলোগ্রাম ও স্পষ্ট ব্যাচ কোড দেখে নিন।",
    verificationTipEn: "Verify SQUARE hologram seal and laser batch print.",
    officialUrl: "https://squaretoiletries.com",
    active: true,
    verifiedBy: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validReportPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    barcode: "8941100501009",
    productName: "Meril Lip Balm",
    reason: "WRONG_INFO",
    details: "Quantity shows 10g instead of 4.8g.",
    reporterUid: uid,
    reporterEmail: "alice@example.com",
    status: "OPEN",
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").doc("7622210449283").get());
  await assertFails(unauthDb.collection("sponsored_alternatives").where("active", "==", true).get());
  await assertFails(unauthDb.collection("verified_brands").where("active", "==", true).get());
  await assertFails(unauthDb.collection("app_config").doc("settings").get());
  await assertFails(unauthDb.collection("product_reports").doc("rep_1").set(validReportPayload(ALICE_UID)));
});

test("Products & User Scans: shared lookup + per-user scan isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("products").doc("7622210449283").set(validProductPayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("products").doc("7622210449283").get());
  await assertSucceeds(bobDb.collection("products").doc("7622210449283").update({
    scanCount: 2,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(bobDb.collection("products").doc("7622210449283").delete());

  const aliceScans = aliceDb.collection("users").doc(ALICE_UID).collection("scans");
  await assertSucceeds(aliceScans.doc("7622210449283").set(validUserScanPayload(ALICE_UID)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").get());
});

test("Sponsored Alternatives & Verified Brands: admin manages, spoofed email blocked, users read active & increment metrics by max +1", async () => {
  const adminDb = adminContext().firestore();
  const spoofDb = spoofedAdminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Spoofed unverified admin email rejected
  await assertFails(spoofDb.collection("sponsored_alternatives").doc("camp_1").set(validSponsoredPayload("spoof_uid")));
  await assertFails(aliceDb.collection("sponsored_alternatives").doc("camp_1").set(validSponsoredPayload(ALICE_UID)));

  // Verified Admin creates active sponsored campaign & verified brand
  await assertSucceeds(adminDb.collection("sponsored_alternatives").doc("camp_1").set(validSponsoredPayload(ADMIN_UID)));
  await assertSucceeds(adminDb.collection("verified_brands").doc("meril").set(validVerifiedBrandPayload(ADMIN_UID)));

  // Regular user queries active items & increments impression by +1
  await assertSucceeds(aliceDb.collection("sponsored_alternatives").where("active", "==", true).get());
  await assertSucceeds(aliceDb.collection("verified_brands").where("active", "==", true).get());
  await assertFails(aliceDb.collection("sponsored_alternatives").get()); // unfiltered list blocked

  await assertSucceeds(aliceDb.collection("sponsored_alternatives").doc("camp_1").update({
    impressions: 1,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Regular user cannot spike impressions by +100 or change campaign name
  await assertFails(aliceDb.collection("sponsored_alternatives").doc("camp_1").update({
    impressions: 100,
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(aliceDb.collection("sponsored_alternatives").doc("camp_1").update({
    name: "Hijacked",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Product Reports & App Config: users create OPEN reports & read own, admin resolves & manages settings", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // User creates report with status OPEN
  await assertSucceeds(aliceDb.collection("product_reports").doc("rep_1").set(validReportPayload(ALICE_UID)));
  await assertFails(aliceDb.collection("product_reports").doc("rep_2").set(validReportPayload(ALICE_UID, { status: "RESOLVED" })));

  // User can query own reports; cannot query all or read Bob's
  await assertSucceeds(aliceDb.collection("product_reports").where("reporterUid", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("product_reports").doc("rep_1").get());
  await assertFails(aliceDb.collection("product_reports").get());

  // User cannot resolve own report; Admin lists all and resolves
  await assertFails(aliceDb.collection("product_reports").doc("rep_1").update({
    status: "RESOLVED",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(adminDb.collection("product_reports").get());
  await assertSucceeds(adminDb.collection("product_reports").doc("rep_1").update({
    status: "RESOLVED",
    adminNote: "Updated weight to 4.8g",
    updatedAt: new Date(Date.now() - 500),
  }));

  // App Config: Admin writes, users read
  await assertFails(aliceDb.collection("app_config").doc("settings").set({
    dailyFreeAiLimit: 99,
    sponsoredAdsEnabled: false,
    announcementBn: "",
    announcementEn: "",
    updatedBy: ALICE_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(adminDb.collection("app_config").doc("settings").set({
    dailyFreeAiLimit: 5,
    sponsoredAdsEnabled: true,
    announcementBn: "স্বাগতম",
    announcementEn: "Welcome",
    updatedBy: ADMIN_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(aliceDb.collection("app_config").doc("settings").get());
});
