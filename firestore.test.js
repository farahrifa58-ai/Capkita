const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SELLER_UID = "seller_kopi_01";
const BUYER_UID = "buyer_budi_02";
const INTRUDER_UID = "intruder_99";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validProgramPayload(ownerUid = SELLER_UID, code = "KOPI10FREE") {
  const ts = nowPast(10000);
  return {
    ownerUid,
    shopName: "Kopi Senja",
    programTitle: "Kopi Susu 10 Cap",
    rewardText: "Gratis 1 Es Kopi Susu Gula Aren",
    targetStamps: 10,
    themeKey: "terracotta",
    stampIconKey: "coffee",
    qrCode: code,
    shopPhone: "6281234567890",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRequestPayload(
  ownerUid = SELLER_UID,
  requesterUid = BUYER_UID,
  programId = "KOPI10FREE"
) {
  const ts = nowPast(5000);
  return {
    ownerUid,
    requesterUid,
    programId,
    programTitle: "Kopi Susu 10 Cap",
    shopName: "Kopi Senja",
    targetStamps: 10,
    rewardText: "Gratis 1 Es Kopi Susu Gula Aren",
    themeKey: "terracotta",
    stampIconKey: "coffee",
    customerName: "Budi Santoso",
    customerPhone: "6281298765432",
    note: "Beli 1 es kopi susu",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCardPayload(
  ownerUid = SELLER_UID,
  customerUid = BUYER_UID,
  programId = "KOPI10FREE"
) {
  const ts = nowPast(4000);
  return {
    ownerUid,
    customerUid,
    programId,
    shopName: "Kopi Senja",
    programTitle: "Kopi Susu 10 Cap",
    rewardText: "Gratis 1 Es Kopi Susu Gula Aren",
    targetStamps: 10,
    themeKey: "terracotta",
    stampIconKey: "coffee",
    customerName: "Budi Santoso",
    customerPhone: "6281298765432",
    stampCount: 1,
    totalStampsEarned: 1,
    totalRedeemed: 0,
    voucherCode: "CK-AB12",
    stampDates: ["18 Des"],
    rewardReady: false,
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("programs").doc("KOPI10FREE").get());
  await assertFails(unauthDb.collection("programs").get());
  await assertFails(unauthDb.collection("stampRequests").get());
  await assertFails(unauthDb.collection("loyaltyCards").get());
  await assertFails(
    unauthDb.collection("programs").doc("KOPI10FREE").set(validProgramPayload())
  );
});

test("Seller creates, updates, and lists own program; buyer can fetch by QR ID only", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();

  // Create valid program (NO @DocumentId `id` field)
  await assertSucceeds(
    sellerDb.collection("programs").doc("KOPI10FREE").set(validProgramPayload())
  );

  // Reject ghost field / id field
  await assertFails(
    sellerDb.collection("programs").doc("BADPROG1").set({
      ...validProgramPayload(SELLER_UID, "BADPROG1"),
      id: "BADPROG1",
    })
  );

  // Reject future timestamp
  await assertFails(
    sellerDb.collection("programs").doc("FUTUREPROG").set({
      ...validProgramPayload(SELLER_UID, "FUTUREPROG"),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Seller updates title & updatedAt (createdAt preserved)
  await assertSucceeds(
    sellerDb.collection("programs").doc("KOPI10FREE").update({
      programTitle: "Kopi Susu Spesial 10 Cap",
      updatedAt: nowPast(500),
    })
  );

  // Seller lists own programs (query aligned with ownerUid)
  await assertSucceeds(
    sellerDb.collection("programs").where("ownerUid", "==", SELLER_UID).get()
  );

  // Unfiltered list fails
  await assertFails(sellerDb.collection("programs").get());

  // Seller creates program with vintage cardStyle and new emerald themeKey
  await assertSucceeds(
    sellerDb.collection("programs").doc("VINTAGE01").set({
      ...validProgramPayload(SELLER_UID, "VINTAGE01"),
      themeKey: "emerald",
      cardStyle: "vintage",
    })
  );

  // Reject invalid cardStyle
  await assertFails(
    sellerDb.collection("programs").doc("BADSTYLE1").set({
      ...validProgramPayload(SELLER_UID, "BADSTYLE1"),
      cardStyle: "neon_hacker",
    })
  );

  // Buyer can GET specific scanned QR program, cannot list seller's programs or edit it
  await assertSucceeds(buyerDb.collection("programs").doc("KOPI10FREE").get());
  await assertFails(buyerDb.collection("programs").get());
  await assertFails(
    buyerDb.collection("programs").doc("KOPI10FREE").update({
      programTitle: "Hacked",
      updatedAt: nowPast(500),
    })
  );
});

test("Stamp request workflow: buyer submits PENDING, seller approves once, terminal lock enforced", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("programs")
      .doc("KOPI10FREE")
      .set(validProgramPayload());
  });

  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  // Buyer cannot spoof ownerUid
  await assertFails(
    buyerDb
      .collection("stampRequests")
      .doc("req_spoof")
      .set(validRequestPayload(INTRUDER_UID, BUYER_UID, "KOPI10FREE"))
  );

  // Buyer cannot self-approve on create
  await assertFails(
    buyerDb.collection("stampRequests").doc("req_self").set({
      ...validRequestPayload(),
      status: "APPROVED",
    })
  );

  // Buyer creates valid PENDING request
  await assertSucceeds(
    buyerDb
      .collection("stampRequests")
      .doc("req_001")
      .set(validRequestPayload())
  );

  // Intruder cannot read PII request
  await assertFails(
    intruderDb.collection("stampRequests").doc("req_001").get()
  );
  await assertFails(
    intruderDb
      .collection("stampRequests")
      .where("ownerUid", "==", SELLER_UID)
      .get()
  );

  // Seller and buyer aligned queries succeed
  await assertSucceeds(
    sellerDb
      .collection("stampRequests")
      .where("ownerUid", "==", SELLER_UID)
      .get()
  );
  await assertSucceeds(
    buyerDb
      .collection("stampRequests")
      .where("requesterUid", "==", BUYER_UID)
      .get()
  );

  // Buyer cannot approve own request
  await assertFails(
    buyerDb.collection("stampRequests").doc("req_001").update({
      status: "APPROVED",
      updatedAt: nowPast(200),
    })
  );

  // Seller approves PENDING -> APPROVED
  await assertSucceeds(
    sellerDb.collection("stampRequests").doc("req_001").update({
      status: "APPROVED",
      updatedAt: nowPast(200),
    })
  );

  // Terminal state lock: seller cannot flip APPROVED -> REJECTED
  await assertFails(
    sellerDb.collection("stampRequests").doc("req_001").update({
      status: "REJECTED",
      updatedAt: nowPast(100),
    })
  );
});

test("Loyalty cards and redemptions enforce PII isolation and owner writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("programs")
      .doc("KOPI10FREE")
      .set(validProgramPayload());
  });

  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  const cardId = "card_KOPI10FREE_6281298765432";

  // Buyer cannot mint stamps on their own card
  await assertFails(
    buyerDb.collection("loyaltyCards").doc(cardId).set(validCardPayload())
  );

  // Seller creates card with 1 stamp via transaction (first-time customer doc does not exist yet)
  await assertSucceeds(
    sellerDb.runTransaction(async (tx) => {
      const cardRef = sellerDb.collection("loyaltyCards").doc(cardId);
      const snap = await tx.get(cardRef);
      if (!snap.exists) {
        tx.set(cardRef, validCardPayload());
      }
    })
  );

  // Seller updates stamp count & rewardReady
  await assertSucceeds(
    sellerDb.collection("loyaltyCards").doc(cardId).update({
      stampCount: 10,
      totalStampsEarned: 10,
      rewardReady: true,
      updatedAt: nowPast(200),
    })
  );

  // Customer can read own card; intruder cannot
  await assertSucceeds(buyerDb.collection("loyaltyCards").doc(cardId).get());
  await assertFails(intruderDb.collection("loyaltyCards").doc(cardId).get());

  // Aligned list queries succeed
  await assertSucceeds(
    sellerDb
      .collection("loyaltyCards")
      .where("ownerUid", "==", SELLER_UID)
      .get()
  );
  await assertSucceeds(
    buyerDb
      .collection("loyaltyCards")
      .where("customerUid", "==", BUYER_UID)
      .get()
  );

  // Redemption log
  await assertSucceeds(
    sellerDb.collection("redemptions").doc("red_001").set({
      ownerUid: SELLER_UID,
      customerUid: BUYER_UID,
      cardId,
      programId: "KOPI10FREE",
      shopName: "Kopi Senja",
      customerName: "Budi Santoso",
      customerPhone: "6281298765432",
      rewardText: "Gratis 1 Es Kopi Susu Gula Aren",
      voucherCode: "CK-AB12",
      createdAt: nowPast(100),
    })
  );
  await assertFails(
    sellerDb.collection("redemptions").doc("red_001").update({
      rewardText: "Altered",
    })
  );
  await assertFails(intruderDb.collection("redemptions").doc("red_001").get());
});
