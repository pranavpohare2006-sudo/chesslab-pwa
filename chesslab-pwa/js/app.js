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
import { buildGroundedBookAnswer, extractRequestedChapterNum, extractRequestedPages } from './book-qa.js';
import { extractBookIndexFromBuffer, ocrAdditionalPages } from './pdf-service.js';
import { playChessSound } from './sound.js';
import {
  deleteBookIndex,
  deletePdfBuffer,
  getBookIndex,
  getGeminiBrowserKey,
  getLocalAccounts,
  getPdfBuffer,
  getSessionUser,
  hashPassword,
  loadUserData,
  saveBookIndex,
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
  bookIndexMeta: null,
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
    deleteBookIndex(id);
    persistData();
    showToast('Book removed from library.');
    render();
  },
  async ensureBookIndexed(book, forceReindex = false) {
    if (!book || !book.hasLocalPdf) return null;
    if (!forceReindex) {
      const existing = await getBookIndex(book.id);
      if (existing && existing.indexVersion === 3 && existing.ok) {
        state.bookIndexMeta = {
          bookId: book.id,
          busy: false,
          ok: true,
          pageCount: existing.pageCount,
          readablePages: existing.readablePages,
          ocrPagesCount: existing.ocrPagesCount || 0,
          unscannedCount: existing.unscannedPages?.length || 0,
          exercisesCount: existing.exercises?.length || 0,
          totalChars: existing.totalChars,
          isScannedLikely: existing.isScannedLikely,
        };
        return existing;
      }
    }

    const buf = await getPdfBuffer(book.id);
    if (!buf) {
      state.bookIndexMeta = {
        bookId: book.id,
        busy: false,
        ok: false,
        pageCount: book.pageCount,
        readablePages: 0,
        ocrPagesCount: 0,
        unscannedCount: 0,
        exercisesCount: 0,
        totalChars: 0,
        isScannedLikely: false,
      };
      return null;
    }

    state.bookIndexMeta = { bookId: book.id, busy: true, progressText: 'Extracting PDF pages...' };
    render();

    const idx = await extractBookIndexFromBuffer(buf, book.title, book.id, (statusText) => {
      state.bookIndexMeta = {
        bookId: book.id,
        busy: true,
        progressText: statusText,
      };
      const el = appEl.querySelector('#ai-reindex-btn');
      if (el) el.textContent = statusText;
    });

    if (idx.ok) {
      await saveBookIndex(book.id, idx);
      book.pageCount = idx.pageCount || book.pageCount;
      book.chapters = idx.chapters || [];
      if (idx.readablePages === 0) {
        book.processingStage = 'NEEDS_OCR';
        book.processingProgress = 25;
        book.processingError = idx.ocrError || `Scanned PDF (${idx.pageCount} pages): no readable text extracted yet.`;
      } else if ((idx.unscannedPages?.length || 0) > 0) {
        book.processingStage = 'PARTIAL_OCR';
        book.processingProgress = Math.min(95, Math.max(30, Math.round((idx.readablePages / Math.max(1, idx.pageCount)) * 100)));
        book.processingError = idx.ocrError || '';
      } else {
        book.processingStage = 'READY';
        book.processingProgress = 100;
        book.processingError = '';
      }
      const firstReadable = idx.pages.find((p) => p.text && p.text.trim().length > 20);
      book.aiOverview = firstReadable
        ? `Extracted from p.${firstReadable.pageNumber}${firstReadable.source === 'OCR' ? ' (OCR)' : ''}: ${firstReadable.text.replace(/\s+/g, ' ').slice(0, 280)}`
        : `No readable text layer or OCR text recovered across ${idx.pageCount} pages. Open PDF Reader to inspect pages visually.`;

      if (idx.diagrams?.length > 0) {
        const knownIds = new Set(state.data.diagrams.map((d) => d.id));
        const fresh = idx.diagrams.filter((d) => !knownIds.has(d.id));
        if (fresh.length) state.data.diagrams.unshift(...fresh);
      }
      if (idx.exercises?.length > 0) {
        const knownPuz = new Set(state.data.puzzles.map((z) => z.id));
        const verifiedEx = idx.exercises
          .filter((e) => e.verified && !knownPuz.has(e.id))
          .map((e) => ({
            id: e.id,
            bookId: e.bookId,
            bookTitle: e.bookTitle,
            chapter: e.chapter,
            pageNumber: e.pageNumber,
            puzzleNumber: e.puzzleNumber,
            fen: e.fen,
            sideToMove: e.sideToMove,
            solutionMoves: e.solutionMoves,
            altSolutionMoves: [],
            bookExplanation: e.extractedText,
            theme: 'Extracted Book Tactic',
            difficulty: 'INTERMEDIATE',
            confidence: 92,
            verified: true,
            solved: false,
            solvedFirstTry: false,
            incorrectCount: 0,
            savedForRevision: false,
            srsIntervalDays: 1,
            nextReviewEpochMs: Date.now(),
          }));
        if (verifiedEx.length) state.data.puzzles.unshift(...verifiedEx);
      }
      persistData();
    } else {
      book.processingStage = 'EXTRACT_ERROR';
      book.processingProgress = 0;
      book.processingError = idx?.errorReason || 'PDF extraction failed.';
      persistData();
    }

    state.bookIndexMeta = {
      bookId: book.id,
      busy: false,
      ok: idx.ok,
      pageCount: idx.pageCount,
      readablePages: idx.readablePages,
      ocrPagesCount: idx.ocrPagesCount || 0,
      unscannedCount: idx.unscannedPages?.length || 0,
      exercisesCount: idx.exercises?.length || 0,
      totalChars: idx.totalChars,
      isScannedLikely: idx.isScannedLikely,
    };
    render();
    return idx;
  },
  async uploadPdf(file) {
    const id = `book_${Date.now()}`;
    const cleanTitle = file.name.replace(/\.pdf$/i, '').replace(/[_-]+/g, ' ').trim() || 'Uploaded Chess Book';
    const buf = await file.arrayBuffer();
    await savePdfBuffer(id, buf);

    const book = {
      id,
      title: cleanTitle,
      author: 'Uploaded PDF',
      category: 'TACTICS',
      pageCount: 1,
      currentPage: 1,
      fileSizeBytes: file.size || buf.byteLength,
      processingStage: 'EXTRACTING',
      processingProgress: 30,
      processingError: '',
      ocrEnabled: true,
      bookmarked: false,
      hasLocalPdf: true,
      chapters: [],
      aiOverview: 'Extracting PDF pages and structure...',
    };
    state.data.books.unshift(book);
    state.selectedBookId = id;
    render();

    const idx = await actions.ensureBookIndexed(book, true);

    if (idx?.ok) {
      const chNote = idx.chapters.length ? `${idx.chapters.length} chapter(s)` : 'Chapter structure not detected';
      const diagNote = idx.diagrams.length ? `, ${idx.diagrams.length} FEN diagram(s)` : '';
      showToast(`"${cleanTitle}" indexed (${idx.readablePages}/${idx.pageCount} pages, ${chNote}${diagNote}).`);
    } else {
      book.processingStage = 'EXTRACT_ERROR';
      book.processingProgress = 0;
      book.processingError = idx?.errorReason || 'PDF extraction failed.';
      showToast(`"${cleanTitle}" extraction failed: ${book.processingError}`);
    }
    persistData();
    render();
  },
  async attachPdfToBook(bookId, file) {
    const book = state.data.books.find((b) => b.id === bookId);
    if (!book) return;
    const buf = await file.arrayBuffer();
    await savePdfBuffer(bookId, buf);
    book.hasLocalPdf = true;
    book.fileSizeBytes = file.size || buf.byteLength;
    await actions.ensureBookIndexed(book, true);
    persistData();
    showToast('Local PDF attached and indexed!');
    render();
  },
  openReader(bookId) {
    state.selectedBookId = bookId;
    state.readerState.extractedPageText = '';
    state.route = 'pdf_reader';
    render();
  },
  openReaderAtPage(bookId, pageNumber) {
    const targetBook = state.data.books.find((b) => b.id === bookId) || state.data.books[0];
    if (targetBook) {
      state.selectedBookId = targetBook.id;
      targetBook.currentPage = Math.max(1, Math.min(targetBook.pageCount || 1, pageNumber || 1));
      persistData();
    }
    state.readerState.extractedPageText = '';
    state.route = 'pdf_reader';
    render();
  },
  async openAnalyzer(bookId) {
    state.selectedBookId = bookId;
    state.route = 'ai_analyzer';
    render();
    const book = state.data.books.find((b) => b.id === bookId);
    if (book?.hasLocalPdf) {
      await actions.ensureBookIndexed(book, false);
    }
  },
  async selectBook(bookId) {
    state.selectedBookId = bookId;
    state.bookIndexMeta = null;
    render();
    const book = state.data.books.find((b) => b.id === bookId);
    if (book?.hasLocalPdf) {
      await actions.ensureBookIndexed(book, false);
    }
  },
  async reindexBook(bookId) {
    const book = state.data.books.find((b) => b.id === bookId);
    if (!book) return;
    await actions.ensureBookIndexed(book, true);
    showToast('PDF page & OCR index refreshed.');
  },
  async runRemainingOcr(bookId) {
    const book = state.data.books.find((b) => b.id === bookId);
    if (!book?.hasLocalPdf) return;
    const existing = await actions.ensureBookIndexed(book, false);
    const remaining = existing?.unscannedPages?.slice(0, 20) || [];
    if (!remaining.length) return showToast('All pages are already indexed!');
    const buf = await getPdfBuffer(book.id);
    if (!buf) return showToast('PDF file not found in IndexedDB.');

    state.bookIndexMeta = { ...state.bookIndexMeta, busy: true, progressText: `Running OCR on ${remaining.length} pages...` };
    render();

    const updated = await ocrAdditionalPages(buf, existing, remaining, (txt) => {
      state.bookIndexMeta = { ...state.bookIndexMeta, busy: true, progressText: txt };
      const el = appEl.querySelector('#ai-reindex-btn');
      if (el) el.textContent = txt;
    });
    await saveBookIndex(book.id, updated);
    book.chapters = updated.chapters || [];
    if (updated.readablePages === 0) {
      book.processingStage = 'NEEDS_OCR';
      book.processingProgress = 25;
      book.processingError = updated.ocrError || 'No OCR text extracted yet.';
    } else if ((updated.unscannedPages?.length || 0) > 0) {
      book.processingStage = 'PARTIAL_OCR';
      book.processingProgress = Math.min(95, Math.max(30, Math.round((updated.readablePages / Math.max(1, updated.pageCount)) * 100)));
      book.processingError = updated.ocrError || '';
    } else {
      book.processingStage = 'READY';
      book.processingProgress = 100;
      book.processingError = '';
    }
    persistData();
    state.bookIndexMeta = {
      bookId: book.id,
      busy: false,
      ok: updated.ok,
      pageCount: updated.pageCount,
      readablePages: updated.readablePages,
      ocrPagesCount: updated.ocrPagesCount || 0,
      unscannedCount: updated.unscannedPages?.length || 0,
      exercisesCount: updated.exercises?.length || 0,
      totalChars: updated.totalChars,
      isScannedLikely: updated.isScannedLikely,
    };
    showToast(`OCR finished: ${updated.readablePages}/${updated.pageCount} pages now searchable.`);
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

    try {
      let bookIndex = book?.hasLocalPdf ? await actions.ensureBookIndexed(book, false) : null;
      // On-demand OCR if the user asked about specific unscanned scanned-PDF page(s) or chapter(s)
      if (book?.hasLocalPdf && bookIndex?.ok) {
        const reqPages = new Set(extractRequestedPages(question));
        const reqChap = extractRequestedChapterNum(question);
        const qChapters = bookIndex.chapters || [];
        if (reqChap) {
          qChapters
            .filter((c) => c.title.toLowerCase().includes(reqChap))
            .forEach((c) => reqPages.add(c.startPage));
        } else if (/\b(chapter-?wise|by chapter|chapters?|main concepts|summarize|summary)\b/i.test(question)) {
          qChapters.slice(0, 6).forEach((c) => reqPages.add(c.startPage));
        }
        const needOcr = Array.from(reqPages).filter((p) => bookIndex.unscannedPages?.includes(p));
        if (needOcr.length > 0) {
          const buf = await getPdfBuffer(book.id);
          if (buf) {
            bookIndex = await ocrAdditionalPages(buf, bookIndex, needOcr.slice(0, 4), (txt) => {
              state.bookIndexMeta = { ...state.bookIndexMeta, busy: true, progressText: txt };
            });
            await saveBookIndex(book.id, bookIndex);
            book.chapters = bookIndex.chapters;
            persistData();
          }
        }
      }
      const answer = await buildGroundedBookAnswer({
        book,
        bookIndex,
        diagrams: state.data.diagrams,
        puzzles: state.data.puzzles,
        bookmarks: state.data.bookmarks,
        question,
        domain: state.aiDomain,
        geminiKey: getGeminiBrowserKey(),
      });
      state.aiMessages.push({ role: 'assistant', ...answer });
    } catch (err) {
      state.aiMessages.push({
        role: 'assistant',
        sourceTag: 'Extraction Error',
        citation: book?.title || 'Book Analyzer',
        extracted: `Unable to inspect book content: ${err?.message || 'Unknown error.'}`,
        explanation: 'Open the PDF Reader to inspect the file visually.',
        engineNote: '',
        offerPdfReader: true,
        actionPage: book?.currentPage || 1,
      });
    } finally {
      state.aiBusy = false;
      render();
    }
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
    navigator.serviceWorker.register('./sw.js').then((reg) => reg.update?.()).catch(() => {});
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
