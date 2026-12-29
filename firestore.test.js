const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/classes`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/exams`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/classes/cls_1`).set({
      name: "G8 Science",
      defaultFee: 2500,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user read and write denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/students/stu_1`).set({
      classId: "cls_1",
      name: "Kasun Perera",
      parentName: "Mr. Perera",
      phone: "0771234567",
      monthlyFee: 2500,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/students/stu_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/students`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/students/stu_1`).update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
});

test("Owner can CRUD exams and examMarks with valid Kotlin payloads", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/exams/exam_1`).set({
      classId: "cls_g8_sci",
      title: "Unit Test 1",
      subject: "Science",
      date: "2026-12-20",
      maxMarks: 100,
      passMarks: 35,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/examMarks/exam_1__stu_1`).set({
      examId: "exam_1",
      classId: "cls_g8_sci",
      studentId: "stu_1",
      marks: 86,
      absent: false,
      note: "Excellent work",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/examMarks/exam_1__stu_1`).update({
      marks: 90,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    db.doc(`users/${ALICE_UID}/exams/exam_bad`).set({
      id: "exam_bad",
      classId: "cls_g8_sci",
      title: "Bad",
      subject: "Science",
      date: "2026-12-20",
      maxMarks: 100,
      passMarks: 35,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject passMarks > maxMarks
  await assertFails(
    db.doc(`users/${ALICE_UID}/exams/exam_bad2`).set({
      classId: "cls_g8_sci",
      title: "Bad Range",
      subject: "Science",
      date: "2026-12-20",
      maxMarks: 50,
      passMarks: 75,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    db.doc(`users/${ALICE_UID}/classes/cls_future`).set({
      name: "Future Class",
      defaultFee: 2500,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
