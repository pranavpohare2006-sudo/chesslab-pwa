import {
  STARTING_FEN,
  applyMoveUnchecked,
  analyzePosition,
  moveToSan,
  parseFen,
  parseSanOrUci,
  toFen,
} from './chess-engine.js';
import { saveFirebaseWebConfig } from './firebase-config.js';
import { initFirebaseWeb, isFirebaseWebConfigured, mapFirebaseError, syncSnapshotToFirestore } from './firebase-sync.js';
import { extractChessSignalsFromText, inspectPdfBuffer } from './pdf-service.js';
import { playChessSound } from './sound.js';
import {
  deletePdfBuffer,
  getGeminiBrowserKey,
  getLocalAccounts,
  getSessionUser,
  hashPassword,
  loadUserData,
  saveLocalAccounts,
  savePdfBuffer,
  saveUserData,
  setGeminiBrowserKey,
  setSessionUser,
} from './storage.js';
import {
  esc,
  renderAiAnalyzer,
  renderAuthScreen,
  renderCommandCenter,
  renderDiagramRecognition,
  renderLibrary,
} from './views-primary.js';
import { renderEngineAnalysis, renderPuzzleArena, renderSmartStudy } from './views-arena.js';
import {
  renderAcademyHub,
  renderPdfReader,
  renderPositionExplorer,
  renderProgress,
  renderSettings,
  renderSpacedRepetition,
} from './views-tools.js';

const ALL_NAV = [
  ['command_center', 'Command Center', 'Home'],
  ['library', 'Digital Library', 'Books'],
  ['puzzle_arena', 'Puzzle Arena', 'Puzzles'],
  ['pdf_reader', 'PDF Reader', 'Reader'],
  ['academy_hub', 'All Tools', 'More'],
  ['ai_analyzer', 'AI Book Analyzer', null],
  ['diagram_recognition', 'Diagram OCR', null],
  ['smart_study', 'Smart Study', null],
  ['engine_analysis', 'Engine Analysis', null],
  ['spaced_repetition', 'Spaced Repetition', null],
  ['progress', 'My Progress', null],
  ['position_explorer', 'Position Explorer', null],
  ['settings', 'Settings & Cloud', null],
];

const appEl = document.getElementById('app');
const toastEl = document.getElementById('toast-container');

let timerHandle = null;
let deferredInstallPrompt = null;

const state = {
  route: 'command_center',
  sessionUser: getSessionUser(),
  firebaseReady: isFirebaseWebConfigured(),
  hasGeminiKey: Boolean(getGeminiBrowserKey()),
  data: null,
  authMode: 'LOGIN',
  authNameDraft: '',
  authEmailDraft: '',
  authError: '',
  authMessage: '',
  authBusy: false,
  pendingVerifyEmail: '',
  pendingFbUser: null,
  installReady: false,
  installDismissed: false,
  profileFlipped: false,
  libSearch: '',
  libFilter: 'ALL',
  selectedBookId: null,
  aiDomain: 'Chapters',
  aiBusy: false,
  aiMessages: [
    {
      role: 'assistant',
      sourceTag: 'Book Intelligence Ready',
      citation: 'ChessLab Grounded Analyzer',
      extracted: 'Select any uploaded chess PDF or curated starter book above to inspect chapters and positions.',
      explanation: 'Ask questions about tactics, openings, or endgames. Answers separate extracted book facts from AI or local engine analysis.',
    },
  ],
  selectedDiagramId: null,
  diagEditFen: '',
  diagBrush: null,
  diagClass: 'POSITION',
  studyScope: 'ALL',
  puzzleSession: {
    puzzleId: null,
    currentFen: STARTING_FEN,
    history: [],
    playedSan: [],
    stepIndex: 0,
    lastMove: null,
    hintSquare: null,
    status: 'READY',
    feedback: '',
    showSolution: false,
    hadMistake: false,
    elapsedSec: 0,
  },
  engineState: {
    startFen: STARTING_FEN,
    fen: STARTING_FEN,
    movesSan: [],
    history: [],
    lastMove: null,
    evalHistory: [0],
  },
  explorerMode: 'FEN',
  explorerQuery: '',
  explorerFen: STARTING_FEN,
  readerState: {
    mobilePane: 'SPLIT',
    zoom: 1.0,
    boardFen: STARTING_FEN,
    extractedPageText: '',
  },
};

function showToast(msg) {
  if (!toastEl) return;
  const item = document.createElement('div');
  item.className = 'toast';
  item.textContent = msg;
  toastEl.appendChild(item);
  setTimeout(() => item.remove(), 3200);
}

function persistData() {
  if (!state.sessionUser || !state.data) return;
  saveUserData(state.sessionUser.uid, state.data);
  if (state.sessionUser.mode === 'firebase') {
    syncSnapshotToFirestore(state.sessionUser.uid, state.data).catch(() => {});
  }
}

function initSessionData() {
  if (!state.sessionUser) {
    state.data = null;
    return;
  }
  state.data = loadUserData(state.sessionUser.uid, state.sessionUser.displayName);
  state.selectedBookId = state.data.books[0]?.id || null;
  state.selectedDiagramId = state.data.diagrams[0]?.id || null;
  if (state.data.diagrams[0]) {
    state.diagEditFen = state.data.diagrams[0].fen;
    state.diagClass = state.data.diagrams[0].classification;
  }
  if (state.data.puzzles[0]) {
    actions.openPuzzle(state.data.puzzles[0].id, false, true);
  }
}

function startPuzzleTimer() {
  clearInterval(timerHandle);
  if (!state.data?.profile?.timerEnabled) return;
  timerHandle = setInterval(() => {
    if (state.route === 'puzzle_arena' && state.puzzleSession.status !== 'SOLVED') {
      state.puzzleSession.elapsedSec += 1;
      const pill = appEl.querySelector('.section-header .pill.amber.mono');
      if (pill) pill.textContent = `${state.puzzleSession.elapsedSec}s`;
    }
  }, 1000);
}

const actions = {
  toast: showToast,
  navigate(route) {
    state.route = route;
    if (window.location.hash !== `#${route}`) {
      window.location.hash = route;
    }
    render();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  },
  toggleFlip() {
    state.profileFlipped = !state.profileFlipped;
    render();
  },
  setAuthMode(mode) {
    state.authMode = mode;
    state.authError = '';
    state.authMessage = '';
    render();
  },
  async signUp(name, email, pass, pass2) {
    const cleanEmail = email.trim().toLowerCase();
    state.authNameDraft = name.trim();
    state.authEmailDraft = cleanEmail;
    state.authError = '';
    state.authMessage = '';
    if (!cleanEmail.includes('@') || !cleanEmail.includes('.')) {
      state.authError = 'Please enter a valid email address.';
      return render();
    }
    if (pass.length < 6) {
      state.authError = 'Password must be at least 6 characters.';
      return render();
    }
    if (pass !== pass2) {
      state.authError = 'Passwords do not match.';
      return render();
    }
    state.authBusy = true;
    render();
    try {
      if (isFirebaseWebConfigured()) {
        const ctx = await initFirebaseWeb();
        const cred = await ctx.authMod.createUserWithEmailAndPassword(ctx.auth, cleanEmail, pass);
        if (name.trim()) await ctx.authMod.updateProfile(cred.user, { displayName: name.trim() });
        await ctx.authMod.sendEmailVerification(cred.user);
        state.pendingFbUser = cred.user;
        state.pendingVerifyEmail = cleanEmail;
        state.authMode = 'VERIFY_EMAIL';
        state.authMessage = 'Account created! Please verify your email link before continuing.';
      } else {
        const accounts = getLocalAccounts();
        if (accounts[cleanEmail]) {
          state.authError = 'An account already exists with this email. Log in or reset password.';
        } else {
          const uid = `local_${cleanEmail.replace(/[^a-z0-9]/g, '_')}`;
          accounts[cleanEmail] = {
            uid,
            email: cleanEmail,
            displayName: name.trim() || 'Chess Scholar',
            hash: await hashPassword(pass),
          };
          saveLocalAccounts(accounts);
          state.sessionUser = { uid, email: cleanEmail, displayName: accounts[cleanEmail].displayName, mode: 'local' };
          setSessionUser(state.sessionUser);
          initSessionData();
          showToast('Account created & signed in!');
        }
      }
    } catch (e) {
      state.authError = mapFirebaseError(e);
    } finally {
      state.authBusy = false;
      render();
    }
  },
  async logIn(email, pass) {
    const cleanEmail = email.trim().toLowerCase();
    state.authEmailDraft = cleanEmail;
    state.authError = '';
    state.authMessage = '';
    if (!cleanEmail || !pass) {
      state.authError = 'Enter both your email and password.';
      return render();
    }
    state.authBusy = true;
    render();
    try {
      if (isFirebaseWebConfigured()) {
        const ctx = await initFirebaseWeb();
        const cred = await ctx.authMod.signInWithEmailAndPassword(ctx.auth, cleanEmail, pass);
        if (!cred.user.emailVerified) {
          state.pendingFbUser = cred.user;
          state.pendingVerifyEmail = cleanEmail;
          state.authMode = 'VERIFY_EMAIL';
          state.authMessage = 'Please verify your email address before entering.';
        } else {
          state.sessionUser = {
            uid: cred.user.uid,
            email: cleanEmail,
            displayName: cred.user.displayName || 'Chess Scholar',
            mode: 'firebase',
          };
          setSessionUser(state.sessionUser);
          initSessionData();
        }
      } else {
        const accounts = getLocalAccounts();
        const acct = accounts[cleanEmail];
        if (!acct) {
          state.authError = 'No account found with this email. Tap Create Account to register.';
        } else if (acct.hash !== (await hashPassword(pass))) {
          state.authError = 'Incorrect password. Please try again or tap Forgot Password.';
        } else {
          state.sessionUser = { uid: acct.uid, email: cleanEmail, displayName: acct.displayName, mode: 'local' };
          setSessionUser(state.sessionUser);
          initSessionData();
        }
      }
    } catch (e) {
      state.authError = mapFirebaseError(e);
    } finally {
      state.authBusy = false;
      render();
    }
  },
  async sendReset(email) {
    const cleanEmail = email.trim().toLowerCase();
    state.authEmailDraft = cleanEmail;
    state.authError = '';
    state.authMessage = '';
    if (!cleanEmail.includes('@')) {
      state.authError = 'Enter a valid email address.';
      return render();
    }
    if (isFirebaseWebConfigured()) {
      state.authBusy = true;
      render();
      try {
        const ctx = await initFirebaseWeb();
        await ctx.authMod.sendPasswordResetEmail(ctx.auth, cleanEmail);
        state.authMessage = 'Password reset link sent to your inbox.';
      } catch (e) {
        state.authError = mapFirebaseError(e);
      } finally {
        state.authBusy = false;
        render();
      }
    } else {
      const accounts = getLocalAccounts();
      if (!accounts[cleanEmail]) {
        state.authError = 'No local browser account found for this email.';
      } else {
        const newPass = window.prompt('Local Account Reset: Enter your new password (6+ chars):');
        if (newPass && newPass.length >= 6) {
          accounts[cleanEmail].hash = await hashPassword(newPass);
          saveLocalAccounts(accounts);
          state.authMessage = 'Local password updated! You can now log in.';
        } else {
          state.authError = 'Password reset cancelled or under 6 characters.';
        }
      }
      render();
    }
  },
  async checkVerified() {
    if (!state.pendingFbUser) return;
    state.authBusy = true;
    render();
    try {
      await state.pendingFbUser.reload();
      if (state.pendingFbUser.emailVerified) {
        state.sessionUser = {
          uid: state.pendingFbUser.uid,
          email: state.pendingVerifyEmail,
          displayName: state.pendingFbUser.displayName || 'Chess Scholar',
          mode: 'firebase',
        };
        setSessionUser(state.sessionUser);
        initSessionData();
      } else {
        state.authError = 'Email is not verified yet. Open the link in your inbox and retry.';
      }
    } catch (e) {
      state.authError = mapFirebaseError(e);
    } finally {
      state.authBusy = false;
      render();
    }
  },
  async resendVerify() {
    if (!state.pendingFbUser) return;
    const ctx = await initFirebaseWeb();
    await ctx.authMod.sendEmailVerification(state.pendingFbUser);
    state.authMessage = 'Verification email resent!';
    render();
  },
  signOut() {
    clearInterval(timerHandle);
    setSessionUser(null);
    state.sessionUser = null;
    state.data = null;
    state.authMode = 'LOGIN';
    render();
  },
  setLibSearch(val) {
    state.libSearch = val;
    render();
  },
  setLibFilter(val) {
    state.libFilter = val;
    render();
  },
  toggleBookBookmark(id) {
    const b = state.data.books.find((x) => x.id === id);
    if (b) {
      b.bookmarked = !b.bookmarked;
      persistData();
      render();
    }
  },
  deleteBook(id) {
    state.data.books = state.data.books.filter((b) => b.id !== id);
    deletePdfBuffer(id);
    persistData();
    showToast('Book removed from library.');
    render();
  },
  async uploadPdf(file) {
    const id = `book_${Date.now()}`;
    const cleanTitle = file.name.replace(/\.pdf$/i, '').replace(/[_-]+/g, ' ').trim() || 'Uploaded Chess Book';
    const buf = await file.arrayBuffer();
    await savePdfBuffer(id, buf);
    const meta = await inspectPdfBuffer(buf);

    const book = {
      id,
      title: cleanTitle,
      author: 'Uploaded PDF',
      category: 'TACTICS',
      pageCount: meta.pageCount || 1,
      currentPage: 1,
      fileSizeBytes: file.size || buf.byteLength,
      processingStage: 'UPLOADED',
      processingProgress: 18,
      ocrEnabled: true,
      bookmarked: false,
      hasLocalPdf: true,
      chapters: [
        { title: 'Ch. 1: Extracted Opening Pages', startPage: 1, endPage: Math.max(1, Math.ceil(meta.pageCount / 2)), concept: 'PDF Text Stream' },
      ],
      aiOverview: meta.firstPageText ? meta.firstPageText.slice(0, 320) : 'PDF stored offline in IndexedDB. Open Split-Screen Reader to inspect pages and board.',
    };
    state.data.books.unshift(book);
    state.selectedBookId = id;
    render();

    const stages = [
      ['EXTRACTING', 36],
      ['RECOGNIZING_DIAGRAMS', 58],
      ['EXTRACTING_MOVES', 78],
      ['VERIFYING_POSITIONS', 92],
      ['READY', 100],
    ];
    for (const [stg, pct] of stages) {
      await new Promise((r) => setTimeout(r, 260));
      book.processingStage = stg;
      book.processingProgress = pct;
      render();
    }

    const signals = extractChessSignalsFromText(meta.firstPageText, cleanTitle, id, 1);
    if (signals.diagrams.length > 0) {
      state.data.diagrams.unshift(...signals.diagrams);
      showToast(`Imported "${cleanTitle}" (${signals.diagrams.length} FEN diagrams extracted).`);
    } else {
      showToast(`"${cleanTitle}" ready to study (${book.pageCount} pages).`);
    }
    persistData();
    render();
  },
  async attachPdfToBook(bookId, file) {
    const book = state.data.books.find((b) => b.id === bookId);
    if (!book) return;
    const buf = await file.arrayBuffer();
    await savePdfBuffer(bookId, buf);
    const meta = await inspectPdfBuffer(buf);
    book.hasLocalPdf = true;
    book.pageCount = meta.pageCount || book.pageCount;
    book.fileSizeBytes = file.size || buf.byteLength;
    persistData();
    showToast('Local PDF attached for full page rendering!');
    render();
  },
  openReader(bookId) {
    state.selectedBookId = bookId;
    state.readerState.extractedPageText = '';
    state.route = 'pdf_reader';
    render();
  },
  openAnalyzer(bookId) {
    state.selectedBookId = bookId;
    state.route = 'ai_analyzer';
    render();
  },
  selectBook(bookId) {
    state.selectedBookId = bookId;
    render();
  },
  setAiDomain(dom) {
    state.aiDomain = dom;
    render();
  },
  async askBookQuestion(bookId, question) {
    const book = state.data.books.find((b) => b.id === bookId) || state.data.books[0];
    state.aiMessages.push({ role: 'user', text: question });
    state.aiBusy = true;
    render();

    const matchedChap =
      book?.chapters?.find((c) => question.toLowerCase().includes(c.concept.split(' ')[0].toLowerCase())) ||
      book?.chapters?.[0];
    const citation = book ? `${book.title} • ${matchedChap?.title || 'Overview'} (p.${matchedChap?.startPage || 1})` : 'ChessLab Corpus';
    const extracted = book?.aiOverview || 'No extracted text available for this selection.';

    const gemKey = getGeminiBrowserKey();
    let explanation = '';
    let sourceTag = 'Grounded Local Book + Engine';

    if (gemKey) {
      try {
        const res = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(gemKey)}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              contents: [
                {
                  parts: [
                    {
                      text: `You are ChessLab AI. Book: "${book?.title}" (${citation}). Extracted summary: "${extracted}". Domain: ${state.aiDomain}. User question: "${question}". Answer concisely and clearly separate book facts from chess explanation.`,
                    },
                  ],
                },
              ],
            }),
          }
        );
        const json = await res.json();
        const candidateText = json?.candidates?.[0]?.content?.parts?.[0]?.text;
        if (candidateText) {
          explanation = candidateText;
          sourceTag = 'Gemini + Book Grounded';
        }
      } catch {
        // Fallback smoothly to grounded local explanation
      }
    }

    if (!explanation) {
      const refDiag = state.data.diagrams.find((d) => d.bookId === book?.id);
      const b = refDiag ? parseFen(refDiag.fen) : parseFen(STARTING_FEN);
      const eng = analyzePosition(b, 2);
      explanation = `Focus on ${matchedChap?.concept || state.aiDomain} in "${book?.title}". Local engine analysis on the chapter's reference position favors ${eng.bestMoveSan} (${eng.evalLabel}) — ${eng.suggestedImprovement}`;
    }

    state.aiMessages.push({
      role: 'assistant',
      sourceTag,
      citation,
      extracted,
      explanation,
    });
    state.aiBusy = false;
    render();
  },
  selectDiagram(id) {
    state.selectedDiagramId = id;
    const d = state.data.diagrams.find((x) => x.id === id);
    if (d) {
      state.diagEditFen = d.fen;
      state.diagClass = d.classification;
    }
    render();
  },
  setDiagFen(fen) {
    state.diagEditFen = fen;
    render();
  },
  setDiagBrush(brush) {
    state.diagBrush = brush;
    render();
  },
  setDiagClass(cls) {
    state.diagClass = cls;
    render();
  },
  saveDiagramVerification(id, fen, cls) {
    const d = state.data.diagrams.find((x) => x.id === id);
    if (!d) return;
    d.fen = fen;
    d.classification = cls;
    d.verified = true;
    d.confidence = Math.max(d.confidence, 96);
    persistData();
    showToast('Verified diagram saved to your library!');
    render();
  },
  openPuzzle(puzzleId, enableTimer = false, stayOnRoute = false) {
    const z = state.data.puzzles.find((x) => x.id === puzzleId) || state.data.puzzles[0];
    if (!z) return;
    if (enableTimer) state.data.profile.timerEnabled = true;
    state.puzzleSession = {
      puzzleId: z.id,
      currentFen: z.fen,
      history: [],
      playedSan: [],
      stepIndex: 0,
      lastMove: null,
      hintSquare: null,
      status: 'READY',
      feedback: '',
      showSolution: false,
      hadMistake: false,
      elapsedSec: 0,
    };
    if (!stayOnRoute) state.route = 'puzzle_arena';
    startPuzzleTimer();
    if (!stayOnRoute) render();
  },
  submitPuzzleMove(move) {
    const z = state.data.puzzles.find((x) => x.id === state.puzzleSession.puzzleId);
    if (!z) return;
    const board = parseFen(state.puzzleSession.currentFen);
    const san = moveToSan(board, move);
    const expectedRaw = z.solutionMoves[state.puzzleSession.stepIndex];
    const clean = (s) => String(s || '').replace(/[+#!?]+/g, '');
    const isAltMatch = state.puzzleSession.stepIndex === 0 && z.altSolutionMoves?.some((a) => clean(a) === clean(san));

    if (clean(san) !== clean(expectedRaw) && !isAltMatch) {
      playChessSound('error', state.data.profile.soundEnabled);
      z.incorrectCount += 1;
      state.puzzleSession.hadMistake = true;
      state.puzzleSession.status = 'WRONG';
      state.puzzleSession.feedback = `${san} is not the book's strongest move. Try again or tap Hint.`;
      persistData();
      return render();
    }

    playChessSound('move', state.data.profile.soundEnabled);
    state.puzzleSession.history.push({
      fen: state.puzzleSession.currentFen,
      playedSan: [...state.puzzleSession.playedSan],
      stepIndex: state.puzzleSession.stepIndex,
      lastMove: state.puzzleSession.lastMove,
    });
    let nextBoard = applyMoveUnchecked(board, move);
    state.puzzleSession.playedSan.push(san);
    state.puzzleSession.lastMove = { from: move.from, to: move.to };
    state.puzzleSession.hintSquare = null;
    state.puzzleSession.stepIndex += 1;

    // Auto-play opponent book reply if line continues
    if (!isAltMatch && state.puzzleSession.stepIndex < z.solutionMoves.length) {
      const replySan = z.solutionMoves[state.puzzleSession.stepIndex];
      const replyMove = parseSanOrUci(nextBoard, replySan);
      if (replyMove) {
        const repSanLabel = moveToSan(nextBoard, replyMove);
        nextBoard = applyMoveUnchecked(nextBoard, replyMove);
        state.puzzleSession.playedSan.push(repSanLabel);
        state.puzzleSession.lastMove = { from: replyMove.from, to: replyMove.to };
        state.puzzleSession.stepIndex += 1;
      }
    }

    state.puzzleSession.currentFen = toFen(nextBoard);
    if (isAltMatch || state.puzzleSession.stepIndex >= z.solutionMoves.length) {
      state.puzzleSession.status = 'SOLVED';
      state.puzzleSession.feedback = 'Puzzle solved! Book explanation unlocked.';
      playChessSound('success', state.data.profile.soundEnabled);
      if (!z.solved) {
        z.solved = true;
        z.solvedFirstTry = !state.puzzleSession.hadMistake;
        state.data.profile.puzzlesAttempted += 1;
        state.data.profile.puzzlesSolved += 1;
        if (z.solvedFirstTry) state.data.profile.firstTrySolves += 1;
        state.data.profile.rating += state.puzzleSession.hadMistake ? 6 : 12;
        state.data.profile.ratingHistory.push(state.data.profile.rating);
        state.data.profile.weeklySolved[6] = (state.data.profile.weeklySolved[6] || 0) + 1;
      }
    } else {
      state.puzzleSession.status = 'ACTIVE';
      state.puzzleSession.feedback = `Good move (${san})! Keep going.`;
    }
    persistData();
    render();
  },
  hintPuzzle() {
    const z = state.data.puzzles.find((x) => x.id === state.puzzleSession.puzzleId);
    const board = parseFen(state.puzzleSession.currentFen);
    const exp = z?.solutionMoves[state.puzzleSession.stepIndex];
    const m = exp ? parseSanOrUci(board, exp) : null;
    if (m) {
      state.puzzleSession.hintSquare = m.from;
      state.puzzleSession.feedback = 'Hint highlighted on the board!';
      render();
    }
  },
  revealPuzzleSolution() {
    state.puzzleSession.showSolution = true;
    render();
  },
  undoPuzzleMove() {
    const prev = state.puzzleSession.history.pop();
    if (!prev) return;
    state.puzzleSession.currentFen = prev.fen;
    state.puzzleSession.playedSan = prev.playedSan;
    state.puzzleSession.stepIndex = prev.stepIndex;
    state.puzzleSession.lastMove = prev.lastMove;
    state.puzzleSession.status = 'READY';
    state.puzzleSession.feedback = 'Move undone.';
    render();
  },
  nextPuzzle() {
    const idx = state.data.puzzles.findIndex((z) => z.id === state.puzzleSession.puzzleId);
    const next = state.data.puzzles[(idx + 1) % state.data.puzzles.length];
    if (next) actions.openPuzzle(next.id);
  },
  togglePuzzleRevision(id) {
    const z = state.data.puzzles.find((x) => x.id === id);
    if (z) {
      z.savedForRevision = !z.savedForRevision;
      persistData();
      render();
    }
  },
  setStudyScope(scope) {
    state.studyScope = scope;
    render();
  },
  openEngineWithFen(fen) {
    state.engineState = {
      startFen: fen,
      fen,
      movesSan: [],
      history: [],
      lastMove: null,
      evalHistory: [analyzePosition(parseFen(fen), 1).evalCp],
    };
    state.route = 'engine_analysis';
    render();
  },
  enginePlayMove(move) {
    const b = parseFen(state.engineState.fen);
    if (!b) return;
    const san = moveToSan(b, move);
    const next = applyMoveUnchecked(b, move);
    const nextFen = toFen(next);
    state.engineState.history.push(state.engineState.fen);
    state.engineState.movesSan.push(san);
    state.engineState.fen = nextFen;
    state.engineState.lastMove = { from: move.from, to: move.to };
    state.engineState.evalHistory.push(analyzePosition(next, 1).evalCp);
    playChessSound('move', state.data.profile.soundEnabled);
    render();
  },
  engineUndo() {
    const prev = state.engineState.history.pop();
    if (!prev) return;
    state.engineState.fen = prev;
    state.engineState.movesSan.pop();
    if (state.engineState.evalHistory.length > 1) state.engineState.evalHistory.pop();
    state.engineState.lastMove = null;
    render();
  },
  loadEnginePgn(res) {
    state.engineState = {
      startFen: STARTING_FEN,
      fen: toFen(res.board),
      movesSan: res.moves,
      history: [STARTING_FEN],
      lastMove: null,
      evalHistory: [0, analyzePosition(res.board, 1).evalCp],
    };
    render();
  },
  scheduleSrs(puzzleId, days) {
    const z = state.data.puzzles.find((x) => x.id === puzzleId);
    if (!z) return;
    z.srsIntervalDays = days;
    z.nextReviewEpochMs = Date.now() + days * 86400000;
    z.savedForRevision = days <= 1;
    persistData();
    showToast(`Scheduled next review in ${days} day(s).`);
    render();
  },
  setExplorerMode(mode) {
    state.explorerMode = mode;
    render();
  },
  setExplorerQuery(q) {
    state.explorerQuery = q;
    render();
  },
  setExplorerFen(fen) {
    state.explorerFen = fen;
    render();
  },
  setReaderPane(pane) {
    state.readerState.mobilePane = pane;
    render();
  },
  setReaderPage(bookId, page) {
    const b = state.data.books.find((x) => x.id === bookId);
    if (b) {
      b.currentPage = page;
      persistData();
      render();
    }
  },
  setReaderZoom(delta) {
    state.readerState.zoom = Math.max(0.6, Math.min(2.0, Number((state.readerState.zoom + delta).toFixed(1))));
    render();
  },
  setReaderBoardFen(fen) {
    state.readerState.boardFen = fen;
    render();
  },
  setReaderExtractedText(txt) {
    state.readerState.extractedPageText = txt;
  },
  readerPlayMove(move) {
    const b = parseFen(state.readerState.boardFen);
    if (!b) return;
    state.readerState.boardFen = toFen(applyMoveUnchecked(b, move));
    playChessSound('move', state.data.profile.soundEnabled);
    render();
  },
  addBookmark(book, page, note, fen) {
    state.data.bookmarks.unshift({
      id: `bm_${Date.now()}`,
      bookId: book.id,
      bookTitle: book.title,
      pageNumber: page,
      chapter: `Page ${page}`,
      highlightText: note || `Saved position from p.${page}`,
      userNote: note,
      linkedFen: fen,
    });
    persistData();
    showToast(`Bookmark saved for page ${page}!`);
    render();
  },
  updateProfile(patch) {
    Object.assign(state.data.profile, patch);
    persistData();
    startPuzzleTimer();
    render();
  },
  saveIntegrations(fbJson, gemKey) {
    if (fbJson.trim()) {
      try {
        const parsed = JSON.parse(fbJson);
        saveFirebaseWebConfig(parsed);
        state.firebaseReady = isFirebaseWebConfigured();
      } catch {
        return showToast('Invalid Firebase JSON format.');
      }
    } else {
      saveFirebaseWebConfig(null);
      state.firebaseReady = false;
    }
    setGeminiBrowserKey(gemKey);
    state.hasGeminiKey = Boolean(getGeminiBrowserKey());
    showToast('Integration settings saved to your browser!');
    render();
  },
};

function render() {
  if (!state.sessionUser || !state.data) {
    renderAuthScreen(appEl, state, actions);
    return;
  }

  const bottomTabs = ALL_NAV.filter(([, , mob]) => Boolean(mob));
  appEl.innerHTML = `
    <div class="shell">
      <aside class="nav-rail" aria-label="Main navigation">
        <div class="rail-brand">
          <img src="./icons/icon-192.png" alt="ChessLab 2.0" />
          <span>ChessLab 2.0</span>
        </div>
        ${ALL_NAV.map(
          ([route, label]) => `
          <button class="rail-btn ${state.route === route ? 'active' : ''}" data-nav="${route}">
            <span>${esc(label)}</span>
          </button>`
        ).join('')}
      </aside>

      <main class="main-area">
        ${
          state.installReady && !state.installDismissed
            ? `
          <div class="install-banner">
            <div>
              <strong>Install ChessLab 2.0 on Android</strong>
              <div class="section-sub">Add to your phone home screen for full-screen offline study.</div>
            </div>
            <div class="row">
              <button class="btn btn-primary btn-sm" id="pwa-install-btn">Install App</button>
              <button class="btn btn-outline btn-sm" id="pwa-dismiss-btn">✕</button>
            </div>
          </div>`
            : ''
        }
        <div id="view-host"></div>
      </main>

      <nav class="bottom-nav" aria-label="Mobile navigation">
        ${bottomTabs
          .map(
            ([route, , mob]) => `
            <button class="bottom-nav-btn ${state.route === route ? 'active' : ''}" data-nav="${route}">
              <span>${esc(mob)}</span>
            </button>`
          )
          .join('')}
      </nav>
    </div>
  `;

  appEl.querySelectorAll('[data-nav]').forEach((el) =>
    el.addEventListener('click', () => actions.navigate(el.dataset.nav))
  );
  appEl.querySelector('#pwa-install-btn')?.addEventListener('click', async () => {
    if (!deferredInstallPrompt) return;
    deferredInstallPrompt.prompt();
    await deferredInstallPrompt.userChoice;
    deferredInstallPrompt = null;
    state.installReady = false;
    render();
  });
  appEl.querySelector('#pwa-dismiss-btn')?.addEventListener('click', () => {
    state.installDismissed = true;
    render();
  });

  const host = appEl.querySelector('#view-host');
  switch (state.route) {
    case 'command_center':
      renderCommandCenter(host, state, actions);
      break;
    case 'library':
      renderLibrary(host, state, actions);
      break;
    case 'ai_analyzer':
      renderAiAnalyzer(host, state, actions);
      break;
    case 'diagram_recognition':
      renderDiagramRecognition(host, state, actions);
      break;
    case 'puzzle_arena':
      renderPuzzleArena(host, state, actions);
      break;
    case 'smart_study':
      renderSmartStudy(host, state, actions);
      break;
    case 'engine_analysis':
      renderEngineAnalysis(host, state, actions);
      break;
    case 'spaced_repetition':
      renderSpacedRepetition(host, state, actions);
      break;
    case 'progress':
      renderProgress(host, state);
      break;
    case 'position_explorer':
      renderPositionExplorer(host, state, actions);
      break;
    case 'pdf_reader':
      renderPdfReader(host, state, actions);
      break;
    case 'academy_hub':
      renderAcademyHub(host, state, actions);
      break;
    case 'settings':
      renderSettings(host, state, actions);
      break;
    default:
      renderCommandCenter(host, state, actions);
  }
}

window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
  state.installReady = true;
  render();
});

if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('./sw.js').catch(() => {});
  });
}

function applyHashRoute() {
  const raw = window.location.hash.replace(/^#/, '').trim();
  if (ALL_NAV.some(([r]) => r === raw)) {
    state.route = raw;
  }
}

window.addEventListener('hashchange', () => {
  applyHashRoute();
  render();
});

function bootApp() {
  try {
    applyHashRoute();
    initSessionData();
    render();
    window.__CHESSLAB_BOOTED__ = true;
  } catch (err) {
    // Recover from corrupted persisted session or starter schema
    setSessionUser(null);
    state.sessionUser = null;
    state.data = null;
    try {
      render();
      window.__CHESSLAB_BOOTED__ = true;
      showToast('Recovered session after startup error.');
    } catch (innerErr) {
      if (typeof window.__CHESSLAB_BOOT_ERROR__ === 'function') {
        window.__CHESSLAB_BOOT_ERROR__(innerErr || err);
      }
    }
  }
}

bootApp();
