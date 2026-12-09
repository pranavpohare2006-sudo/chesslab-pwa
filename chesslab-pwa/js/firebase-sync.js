import { FIRESTORE_DATABASE_ID, getSavedFirebaseWebConfig } from './firebase-config.js';

const SDK_BASE = 'https://www.gstatic.com/firebasejs/11.1.0';
let fbCtx = null;

export function isFirebaseWebConfigured() {
  return Boolean(getSavedFirebaseWebConfig());
}

export async function initFirebaseWeb() {
  if (fbCtx) return fbCtx;
  const cfg = getSavedFirebaseWebConfig();
  if (!cfg) return null;

  const [appMod, authMod, fsMod] = await Promise.all([
    import(`${SDK_BASE}/firebase-app.js`),
    import(`${SDK_BASE}/firebase-auth.js`),
    import(`${SDK_BASE}/firebase-firestore.js`),
  ]);

  const app = appMod.getApps().length ? appMod.getApps()[0] : appMod.initializeApp(cfg);
  const auth = authMod.getAuth(app);
  const db = fsMod.initializeFirestore(app, {}, FIRESTORE_DATABASE_ID);

  fbCtx = { app, auth, db, authMod, fsMod };
  return fbCtx;
}

export function mapFirebaseError(err) {
  const code = err?.code || '';
  switch (code) {
    case 'auth/invalid-email':
      return 'Please enter a valid email address.';
    case 'auth/user-not-found':
      return 'No account found with this email. Tap Create Account to register.';
    case 'auth/wrong-password':
    case 'auth/invalid-credential':
      return 'Incorrect email or password. Double-check your details or tap Forgot Password.';
    case 'auth/email-already-in-use':
      return 'An account already exists with this email. Log in or reset your password.';
    case 'auth/weak-password':
      return 'Password is too weak. Use at least 6 characters with letters and numbers.';
    case 'auth/too-many-requests':
      return 'Too many attempts. Please wait a moment and try again.';
    case 'auth/operation-not-allowed':
      return 'Enable Email/Password in Firebase Console -> Authentication -> Sign-in method.';
    case 'auth/network-request-failed':
      return 'Network connection error. Check your internet and try again.';
    default:
      return err?.message || 'Firebase authentication failed.';
  }
}

export async function syncSnapshotToFirestore(uid, data) {
  const ctx = await initFirebaseWeb();
  if (!ctx || !uid) return;
  const { db, fsMod } = ctx;
  const ts = fsMod.serverTimestamp();
  const profileRef = fsMod.doc(db, 'users', uid);
  const existing = await fsMod.getDoc(profileRef);

  const p = data.profile;
  const profilePayload = {
    userId: uid,
    displayName: (p.displayName || 'Chess Scholar').slice(0, 80),
    rating: p.rating,
    streakDays: p.streakDays,
    puzzlesAttempted: p.puzzlesAttempted,
    puzzlesSolved: p.puzzlesSolved,
    firstTrySolves: p.firstTrySolves,
    avgSolveTimeSec: p.avgSolveTimeSec,
    weeklySolved: p.weeklySolved.slice(0, 7),
    ratingHistory: p.ratingHistory.slice(0, 12),
    boardTheme: p.boardTheme,
    pieceStyle: p.pieceStyle,
    showCoordinates: Boolean(p.showCoordinates),
    soundEnabled: Boolean(p.soundEnabled),
    timerEnabled: Boolean(p.timerEnabled),
    dailyGoal: p.dailyGoal,
    createdAt: existing.exists() ? existing.data().createdAt : ts,
    updatedAt: ts,
  };
  await fsMod.setDoc(profileRef, profilePayload, { merge: true });
}
