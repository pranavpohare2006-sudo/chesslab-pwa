const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    displayName: "Grandmaster Student",
    rating: 1520,
    streakDays: 6,
    puzzlesAttempted: 42,
    puzzlesSolved: 36,
    firstTrySolves: 30,
    avgSolveTimeSec: 28,
    weeklySolved: [4, 6, 5, 8, 3, 7, 3],
    ratingHistory: [1390, 1425, 1460, 1495, 1520],
    boardTheme: "OBSIDIAN",
    pieceStyle: "STAUNTON",
    showCoordinates: true,
    soundEnabled: true,
    timerEnabled: false,
    dailyGoal: 10,
    createdAt: now,
    updatedAt: now,
  };
}

function validBookPayload(uid, now) {
  return {
    userId: uid,
    title: "My System",
    author: "Aron Nimzowitsch",
    category: "STRATEGY",
    coverKey: "strategy",
    fileSizeBytes: 4200000,
    pageCount: 260,
    currentPage: 14,
    processingStage: "READY",
    processingProgress: 100,
    ocrEnabled: true,
    bookmarked: false,
    chaptersSummary: ["Ch. 1: On the Center|1|22"],
    aiOverview: "Foundational treatise on prophylaxis, overprotection, and blockade.",
    createdAt: now,
    updatedAt: now,
  };
}

function validDiagramPayload(uid, bookId, now) {
  return {
    userId: uid,
    bookId,
    bookTitle: "My System",
    chapter: "Ch. 1: On the Center",
    pageNumber: 14,
    diagramLabel: "Diagram 12",
    fen: "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
    sideToMove: "w",
    classification: "EXAMPLE",
    confidence: 95,
    verified: true,
    openingName: "Ruy Lopez / Italian Setup",
    extractedText: "White controls the central squares.",
    notes: "Key central outpost.",
    createdAt: now,
    updatedAt: now,
  };
}

function validPuzzlePayload(uid, bookId, now) {
  return {
    userId: uid,
    bookId,
    bookTitle: "My System",
    chapter: "Ch. 2: Open Files",
    pageNumber: 34,
    puzzleNumber: "Ex. 14",
    fen: "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R w KQkq - 0 1",
    sideToMove: "w",
    solutionMoves: ["Bg5", "h6", "Bh4"],
    altSolutionMoves: [],
    bookExplanation: "Pinning the knight increases pressure on d5.",
    theme: "Pin",
    difficulty: "INTERMEDIATE",
    confidence: 92,
    verified: true,
    solved: false,
    solvedFirstTry: false,
    incorrectCount: 0,
    savedForRevision: false,
    srsIntervalDays: 1,
    nextReviewEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied all profile, book, diagram, puzzle, bookmark access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("books").doc("b1").set(validBookPayload(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("puzzles").get());
});

test("Authenticated owner: valid creates, list queries, and partial updates succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    rating: 1545,
    puzzlesSolved: 37,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").set(validBookPayload(ALICE_UID, now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").update({
    currentPage: 22,
    bookmarked: true,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("diagrams").doc("diag_1").set(validDiagramPayload(ALICE_UID, "book_1", now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("diagrams").doc("diag_1").update({
    verified: true,
    classification: "PUZZLE",
    confidence: 100,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("puzzles").doc("puz_1").set(validPuzzlePayload(ALICE_UID, "book_1", now)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("puzzles").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("puzzles").doc("puz_1").update({
    solved: true,
    solvedFirstTry: true,
    srsIntervalDays: 3,
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
    userId: ALICE_UID,
    bookId: "book_1",
    bookTitle: "My System",
    pageNumber: 14,
    chapter: "Ch. 1",
    highlightText: "Overprotection of a strong point.",
    userNote: "Review before tournament.",
    linkedFen: "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1",
    createdAt: now,
    updatedAt: now,
  }));
});

test("Cross-user isolation: Bob cannot read, list, or mutate Alice's subcollections", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now));
    await db.collection("users").doc(ALICE_UID).collection("books").doc("book_1").set(validBookPayload(ALICE_UID, now));
    await db.collection("users").doc(ALICE_UID).collection("puzzles").doc("puz_1").set(validPuzzlePayload(ALICE_UID, "book_1", now));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("puzzles").doc("puz_1").update({ solved: true }));
});

test("Security bounds: reject @DocumentId id field, immutable createdAt mutation, ghost fields, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Reject extra 'id' field on create
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_bad").set({
    ...validBookPayload(ALICE_UID, now),
    id: "book_bad",
  }));

  // Reject future timestamp
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_future").set({
    ...validBookPayload(ALICE_UID, new Date(Date.now() + 60000)),
  }));

  // Reject ghost field
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("puzzles").doc("puz_ghost").set({
    ...validPuzzlePayload(ALICE_UID, "book_1", now),
    isAdmin: true,
  }));

  // Valid create, then reject immutable createdAt update
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").set(validBookPayload(ALICE_UID, now)));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").update({
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});
