const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const EVE_UID = "eve_uid_3";
const ADMIN_UID = "admin_uid_0";
const ADMIN_EMAIL = "piyushkdawar00@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function validUserAccount(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    anonymousName: "MidnightFox42",
    avatarId: "fox",
    ageConfirmed: true,
    guidelinesAccepted: true,
    privacyAccepted: true,
    preferredLanguage: "en",
    appLanguage: "en",
    country: "India",
    gender: "Prefer not to say",
    preferredGender: "Any",
    interests: ["Music", "Technology"],
    recentMatchedUids: [],
    suspended: false,
    strikes: 0,
    totalChats: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPublicProfile(uid, online = true) {
  const ts = pastDate();
  return {
    userId: uid,
    anonymousName: "MidnightFox42",
    avatarId: "fox",
    interests: ["Music", "Technology"],
    preferredLanguage: "en",
    country: "India",
    gender: "Prefer not to say",
    online,
    lastActiveAt: ts,
    updatedAt: ts,
  };
}

function validQueueEntry(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    anonymousName: "MidnightFox42",
    avatarId: "fox",
    interests: ["Music", "Technology"],
    preferredLanguage: "en",
    country: "India",
    gender: "Prefer not to say",
    preferredGender: "Any",
    relaxPreferences: false,
    blockedUids: [],
    recentMatchedUids: [],
    status: "waiting",
    enteredAt: ts,
    updatedAt: ts,
  };
}

function validChatRoom(uid1, uid2) {
  const ts = pastDate();
  return {
    participantUids: [uid1, uid2],
    participantNames: { [uid1]: "MidnightFox42", [uid2]: "CosmicCat19" },
    participantAvatars: { [uid1]: "fox", [uid2]: "cat" },
    sharedInterests: ["Music"],
    roomType: "stranger",
    status: "active",
    mediaConsent: { [uid1]: "none", [uid2]: "none" },
    typingUids: [],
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("publicProfiles").where("online", "==", true).get());
  await assertFails(unauth.collection("matchmakingQueue").where("status", "==", "waiting").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserAccount(ALICE_UID)));
});

test("User accounts isolate PII, prevent self-unsuspension, and allow owner pref updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserAccount(ALICE_UID)));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      strikes: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...validUserAccount(BOB_UID),
      suspended: true,
    })
  );

  // Valid owner update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      anonymousName: "CosmicCat99",
      interests: ["Gaming", "Anime"],
      updatedAt: pastDate(500),
    })
  );
});

test("Public profiles enforce filtered online list query and deny unfiltered list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, true))
  );
  await assertSucceeds(
    aliceDb.collection("publicProfiles").where("online", "==", true).get()
  );
  await assertFails(aliceDb.collection("publicProfiles").get());
});

test("Matchmaking queue enforces atomic room creation on match claim", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("matchmakingQueue").doc(ALICE_UID).set(validQueueEntry(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("matchmakingQueue").doc(BOB_UID).set(validQueueEntry(BOB_UID))
  );

  // Filtered waiting query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("matchmakingQueue").where("status", "==", "waiting").get()
  );
  await assertFails(bobDb.collection("matchmakingQueue").get());

  // Claiming Alice's queue without creating chatRooms/{roomId} atomically MUST fail
  await assertFails(
    bobDb.collection("matchmakingQueue").doc(ALICE_UID).update({
      status: "matched",
      matchedRoomId: "room_fake",
      matchedPartnerUid: BOB_UID,
      updatedAt: pastDate(500),
    })
  );

  // Atomic batch creating chatRoom + claiming both queue entries succeeds
  const roomId = "room_alice_bob";
  const batch = bobDb.batch();
  batch.set(bobDb.collection("chatRooms").doc(roomId), validChatRoom(BOB_UID, ALICE_UID));
  batch.update(bobDb.collection("matchmakingQueue").doc(ALICE_UID), {
    status: "matched",
    matchedRoomId: roomId,
    matchedPartnerUid: BOB_UID,
    updatedAt: pastDate(500),
  });
  batch.update(bobDb.collection("matchmakingQueue").doc(BOB_UID), {
    status: "matched",
    matchedRoomId: roomId,
    matchedPartnerUid: ALICE_UID,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());
});

test("Private chat messages and disappearing media block non-participants and admins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const roomId = "room_1";
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc(roomId).set(validChatRoom(ALICE_UID, BOB_UID))
  );

  const ts = pastDate(500);
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc(roomId).collection("messages").doc("msg_1").set({
      roomId,
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Hello stranger!",
      reactions: {},
      readBy: [ALICE_UID],
      deleted: false,
      flaggedLink: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Participants can list using where("memberUids", "array-contains", uid)
  await assertSucceeds(
    bobDb
      .collection("chatRooms")
      .doc(roomId)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Outsider Eve cannot read Alice/Bob messages, run unfiltered list, query Alice's messages, or write
  await assertFails(
    eveDb.collection("chatRooms").doc(roomId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    eveDb.collection("chatRooms").doc(roomId).collection("messages").get()
  );
  await assertFails(
    eveDb
      .collection("chatRooms")
      .doc(roomId)
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    eveDb.collection("chatRooms").doc(roomId).collection("messages").doc("msg_eve").set({
      roomId,
      senderId: EVE_UID,
      memberUids: [EVE_UID, BOB_UID],
      type: "text",
      text: "Intruder",
      reactions: {},
      readBy: [EVE_UID],
      deleted: false,
      flaggedLink: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin CANNOT browse private messages!
  await assertFails(
    adminDb.collection("chatRooms").doc(roomId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    adminDb.collection("chatRooms").doc(roomId).collection("messages").get()
  );

  // Media item: participants can view/expire/wipe; outsider cannot
  await assertSucceeds(
    aliceDb.collection("media").doc("media_1").set({
      roomId,
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      mediaType: "photo",
      payloadBase64: "abc123",
      expiryMode: "once",
      durationSec: 0,
      viewedBy: [],
      expired: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(eveDb.collection("media").doc("media_1").get());
  await assertSucceeds(
    bobDb.collection("media").doc("media_1").update({
      viewedBy: [BOB_UID],
      expired: true,
      payloadBase64: "",
      updatedAt: pastDate(200),
    })
  );
});

test("Connection requests hide one-sided likes until mutual acceptance", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const ts = pastDate(500);
  await assertSucceeds(
    aliceDb.collection("connectionRequests").doc(`${ALICE_UID}__${BOB_UID}`).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "MidnightFox42",
      fromAvatar: "fox",
      roomId: "room_1",
      createdAt: ts,
    })
  );

  // Bob CANNOT check if Alice liked him before Bob likes Alice
  await assertFails(
    bobDb.collection("connectionRequests").doc(`${ALICE_UID}__${BOB_UID}`).get()
  );

  // Bob sends reciprocal request
  await assertSucceeds(
    bobDb.collection("connectionRequests").doc(`${BOB_UID}__${ALICE_UID}`).set({
      fromUid: BOB_UID,
      toUid: ALICE_UID,
      fromName: "CosmicCat19",
      fromAvatar: "cat",
      roomId: "room_1",
      createdAt: ts,
    })
  );

  // Now Bob can verify Alice's reciprocal request and create the mutual connection
  await assertSucceeds(
    bobDb.collection("connectionRequests").doc(`${ALICE_UID}__${BOB_UID}`).get()
  );
  await assertSucceeds(
    bobDb.collection("connections").doc(`${ALICE_UID}__${BOB_UID}`).set({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "MidnightFox42", [BOB_UID]: "CosmicCat19" },
      memberAvatars: { [ALICE_UID]: "fox", [BOB_UID]: "cat" },
      nicknames: {},
      roomId: "room_1",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Admin security: verified admin email succeeds, unverified spoof fails, premium spoof fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext(EVE_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(500);
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reportedUid: BOB_UID,
      reportedName: "CosmicCat19",
      roomId: "room_1",
      category: "Harassment",
      details: "Rude messages",
      evidenceSnippet: "bad text",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed unverified admin fails
  await assertFails(spoofAdminDb.collection("reports").get());
  await assertFails(
    spoofAdminDb.collection("reports").doc("rep_1").update({
      status: "action_taken",
      reviewedBy: EVE_UID,
      updatedAt: pastDate(200),
    })
  );

  // Verified admin succeeds
  await assertSucceeds(verifiedAdminDb.collection("reports").get());
  await assertSucceeds(
    verifiedAdminDb.collection("reports").doc("rep_1").update({
      status: "action_taken",
      reviewedBy: ADMIN_UID,
      updatedAt: pastDate(200),
    })
  );

  // Subscription spoofing denied
  await assertFails(
    aliceDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      plan: "premium",
      status: "active",
      provider: "razorpay",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      plan: "free",
      status: "inactive",
      provider: "none",
      updatedAt: ts,
    })
  );
});
