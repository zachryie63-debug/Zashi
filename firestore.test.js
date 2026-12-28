const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";
const CAROL = "carol_uid_003";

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

function nowPast(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users are denied all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("directory").where("discoverable", "==", true).limit(20).get());
  await assertFails(db.collection("chats").where("memberUids", "array-contains", ALICE).get());
  await assertFails(db.collection("calls").where("participantUids", "array-contains", ALICE).get());
});

test("User private profile enforces strict ownership and rejects cross-user PII reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice Nova",
      username: "alicenova",
      email: "alice@example.com",
      statusText: "Available on ZASHI",
      online: true,
      discoverable: true,
      notificationsEnabled: true,
      readReceiptsEnabled: true,
      showOnlineStatus: true,
      lastSeen: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      statusText: "Coding in Kotlin",
      updatedAt: nowPast(1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isAdmin: true,
      updatedAt: nowPast(1000),
    })
  );

  // Cross-user PII read rejected
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Directory enforces discoverable filter and query limit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice Nova",
      username: "alicenova",
      usernameLower: "alicenova",
      statusText: "Online",
      online: true,
      discoverable: true,
      lastSeen: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query discoverable users with limit <= 50
  await assertSucceeds(
    bobDb.collection("directory").where("discoverable", "==", true).limit(30).get()
  );

  // Unfiltered or oversized query rejected
  await assertFails(bobDb.collection("directory").get());
  await assertFails(bobDb.collection("directory").where("discoverable", "==", true).limit(100).get());
  // Bob cannot modify Alice's entry
  await assertFails(bobDb.collection("directory").doc(ALICE).update({ statusText: "Hacked", updatedAt: nowPast(1000) }));
});

test("Friends and AI messages subcollections are owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("friends").doc(BOB).set({
      friendUid: BOB,
      displayName: "Bob Zee",
      username: "bobzee",
      statusText: "Hello ZASHI",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("friends").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("friends").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("ai_messages").doc("ai_1").set({
      role: "USER",
      text: "Hello ZASHI AI",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("ai_messages").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("ai_messages").get());
});

test("Chats and messages restrict access strictly to memberUids and enforce aligned queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      type: "PRIVATE",
      title: "",
      createdBy: ALICE,
      memberUids: [ALICE, BOB],
      readByUids: [ALICE],
      peerDisplayName: "Bob Zee",
      lastMessageText: "Hey Bob!",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE,
      lastMessageSenderName: "Alice Nova",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member query succeeds; unfiltered query fails; outsider fails
  await assertSucceeds(aliceDb.collection("chats").where("memberUids", "array-contains", ALICE).get());
  await assertFails(aliceDb.collection("chats").get());
  await assertFails(carolDb.collection("chats").doc("chat_ab").get());

  // Message create by Alice
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").set({
      chatId: "chat_ab",
      senderId: ALICE,
      senderName: "Alice Nova",
      memberUids: [ALICE, BOB],
      type: "TEXT",
      text: "Hey Bob!",
      status: "SENT",
      deliveredToUids: [ALICE],
      readByUids: [ALICE],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_bad").set({
      id: "msg_bad",
      chatId: "chat_ab",
      senderId: ALICE,
      senderName: "Alice Nova",
      memberUids: [ALICE, BOB],
      type: "TEXT",
      text: "Bad id",
      status: "SENT",
      deliveredToUids: [ALICE],
      readByUids: [ALICE],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can list with memberUids filter and mark message READ
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_ab").collection("messages").where("memberUids", "array-contains", BOB).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      status: "READ",
      deliveredToUids: [ALICE, BOB],
      readByUids: [ALICE, BOB],
      updatedAt: nowPast(1000),
    })
  );

  // Carol cannot read or write messages
  await assertFails(carolDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").get());
  // Bob cannot edit Alice's message text
  await assertFails(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: nowPast(1000),
    })
  );
});

test("Calls restrict access to participants and lock terminal states", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE,
      callerName: "Alice Nova",
      calleeId: BOB,
      calleeName: "Bob Zee",
      participantUids: [ALICE, BOB],
      callType: "VIDEO",
      status: "RINGING",
      durationSeconds: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("calls").where("participantUids", "array-contains", BOB).get());
  await assertFails(carolDb.collection("calls").doc("call_1").get());

  // Bob accepts and then ends call
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "CONNECTED",
      updatedAt: nowPast(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 42,
      updatedAt: nowPast(1000),
    })
  );
  // Terminal state locked
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "RINGING",
      updatedAt: nowPast(500),
    })
  );
});
