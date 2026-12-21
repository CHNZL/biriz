const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_teacher_123";
const MOTHER_UID = "mother_parent_1";
const FATHER_UID = "father_parent_2";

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

test("Public access allowed: unauthenticated read and write succeed for smart board", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("board_sessions").doc("BRZ94K7P").set({
      sessionCode: "BRZ94K7P",
      status: "CONNECTED",
      isConnected: true,
      updatedAt: Date.now(),
    })
  );
  await assertSucceeds(unauthDb.collection("board_sessions").doc("BRZ94K7P").get());
  await assertFails(unauthDb.collection("classrooms").get());
});

test("Authenticated teacher access: write and read succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("classrooms").doc("c1").set({
      schoolName: "ATATÜRK İLKOKULU",
      gradeLevel: 4,
      section: "A",
      teacherId: ALICE_UID,
    })
  );
  await assertSucceeds(aliceDb.collection("classrooms").doc("c1").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      role: "TEACHER",
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Daily quiz submissions: second parent cannot overwrite existing submission; teacher can update", async () => {
  const teacherDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const motherDb = testEnv.authenticatedContext(MOTHER_UID, { email: "mother@example.com" }).firestore();
  const fatherDb = testEnv.authenticatedContext(FATHER_UID, { email: "father@example.com" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    teacherDb.collection("classrooms").doc("c1").set({
      schoolName: "ATATÜRK İLKOKULU",
      gradeLevel: 4,
      section: "A",
      teacherId: ALICE_UID,
      teacherEmail: "alice@example.com",
    })
  );

  const subId = "quiz_dec18_omer";
  const subRefMother = motherDb.collection("classrooms").doc("c1").collection("daily_quiz_submissions").doc(subId);
  const subRefFather = fatherDb.collection("classrooms").doc("c1").collection("daily_quiz_submissions").doc(subId);
  const subRefTeacher = teacherDb.collection("classrooms").doc("c1").collection("daily_quiz_submissions").doc(subId);

  // Unauthenticated cannot create or read submissions
  await assertFails(
    unauthDb.collection("classrooms").doc("c1").collection("daily_quiz_submissions").doc(subId).set({
      id: subId,
      quizId: "quiz_dec18",
      studentId: "omer",
      correctCount: 5,
    })
  );

  // First parent (mother) creates the submission
  await assertSucceeds(
    subRefMother.set({
      id: subId,
      quizId: "quiz_dec18",
      studentId: "omer",
      submittedByParentEmail: "mother@example.com",
      correctCount: 5,
      wrongCount: 0,
      totalStarsEarned: 7,
      isLateSubmission: false,
      completedAt: 1766050000000,
    })
  );

  // Second parent (father) cannot overwrite via set(..., merge) or update()
  await assertFails(
    subRefFather.set(
      {
        id: subId,
        quizId: "quiz_dec18",
        studentId: "omer",
        submittedByParentEmail: "father@example.com",
        correctCount: 1,
        wrongCount: 4,
        totalStarsEarned: 1,
        isLateSubmission: false,
        completedAt: 1766060000000,
      },
      { merge: true }
    )
  );
  await assertFails(
    subRefFather.update({
      correctCount: 1,
      wrongCount: 4,
    })
  );
  await assertFails(subRefFather.delete());

  // Classroom teacher CAN update (e.g. recoverMissedQuizStars) and delete
  await assertSucceeds(
    subRefTeacher.set({ isLateSubmission: false, totalStarsEarned: 7 }, { merge: true })
  );
  await assertSucceeds(subRefTeacher.delete());
});

