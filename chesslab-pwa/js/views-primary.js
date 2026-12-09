import { renderInteractiveBoard, drawWeeklyChart } from './board-ui.js';
import { parseFen, toFen, validateFen, analyzePosition } from './chess-engine.js';
import { renderPdfPageToCanvas } from './pdf-service.js';
import { getPdfBuffer } from './storage.js';

export function esc(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function formatBytes(bytes) {
  if (!bytes) return '0 MB';
  const mb = bytes / (1024 * 1024);
  return mb >= 1 ? `${mb.toFixed(1)} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;
}

const PIPELINE_STEPS = [
  ['UPLOADED', 'Uploaded'],
  ['EXTRACTING', 'Extracting text'],
  ['RECOGNIZING_DIAGRAMS', 'Recognizing diagrams'],
  ['EXTRACTING_MOVES', 'Extracting moves'],
  ['VERIFYING_POSITIONS', 'Verifying positions'],
  ['READY', 'Ready to study'],
];

export function renderAuthScreen(root, state, actions) {
  const { authMode, authMessage, authError, authBusy, firebaseReady, pendingVerifyEmail } = state;
  root.innerHTML = `
    <div class="auth-wrap">
      <div class="auth-box">
        <div class="hero-banner">
          <div class="row">
            <img src="./icons/icon-192.png" alt="ChessLab 2.0" style="width:46px;height:46px;border-radius:12px;" />
            <div>
              <h1>ChessLab 2.0</h1>
              <p class="section-sub">AI Chess Book Intelligence &amp; Training PWA</p>
            </div>
          </div>
          <div class="row" style="margin-top:12px;">
            <span class="pill">${firebaseReady ? 'Firebase Cloud Ready' : 'Offline-First PWA'}</span>
            <span class="pill sky">Android Chrome Installable</span>
          </div>
        </div>

        <div class="card stack">
          ${
            authMode === 'VERIFY_EMAIL'
              ? `
                <h2>Verify Your Email</h2>
                <p class="section-sub">We sent a verification link to <strong>${esc(pendingVerifyEmail)}</strong>. Open your inbox, tap the link, and press Confirm below.</p>
                ${authError ? `<div class="card-sub" style="border-color:var(--crimson);color:var(--crimson);">${esc(authError)}</div>` : ''}
                ${authMessage ? `<div class="card-sub" style="border-color:var(--lime);color:var(--lime);">${esc(authMessage)}</div>` : ''}
                <button class="btn btn-primary" id="btn-check-verified" ${authBusy ? 'disabled' : ''}>I Verified My Email</button>
                <button class="btn btn-outline" id="btn-resend-verify" ${authBusy ? 'disabled' : ''}>Resend Verification Email</button>
                <button class="btn btn-outline" id="btn-back-login">Back to Sign In</button>
              `
              : authMode === 'FORGOT_PASSWORD'
              ? `
                <h2>Reset Password</h2>
                <p class="section-sub">Enter your account email to receive reset instructions.</p>
                <input id="auth-email" class="input" type="email" placeholder="you@example.com" value="${esc(state.authEmailDraft)}" />
                ${authError ? `<div class="card-sub" style="border-color:var(--crimson);color:var(--crimson);">${esc(authError)}</div>` : ''}
                ${authMessage ? `<div class="card-sub" style="border-color:var(--lime);color:var(--lime);">${esc(authMessage)}</div>` : ''}
                <button class="btn btn-primary" id="btn-send-reset" ${authBusy ? 'disabled' : ''}>${authBusy ? 'Sending...' : 'Send Reset Link'}</button>
                <button class="btn btn-outline" id="btn-back-login">Back to Sign In</button>
              `
              : `
                <div class="segmented" role="tablist">
                  <button class="seg-btn ${authMode === 'LOGIN' ? 'active' : ''}" id="tab-login">Log In</button>
                  <button class="seg-btn ${authMode === 'SIGN_UP' ? 'active' : ''}" id="tab-signup">Create Account</button>
                </div>
                ${
                  authMode === 'SIGN_UP'
                    ? `<input id="auth-name" class="input" type="text" placeholder="Display name (e.g. Mikhail)" value="${esc(state.authNameDraft)}" />`
                    : ''
                }
                <input id="auth-email" class="input" type="email" placeholder="Email address" value="${esc(state.authEmailDraft)}" />
                <input id="auth-pass" class="input" type="password" placeholder="Password (6+ characters)" />
                ${
                  authMode === 'SIGN_UP'
                    ? `<input id="auth-pass2" class="input" type="password" placeholder="Confirm password" />`
                    : ''
                }
                ${authError ? `<div class="card-sub" style="border-color:var(--crimson);color:var(--crimson);">${esc(authError)}</div>` : ''}
                ${authMessage ? `<div class="card-sub" style="border-color:var(--lime);color:var(--lime);">${esc(authMessage)}</div>` : ''}
                <button class="btn btn-primary" id="btn-auth-submit" ${authBusy ? 'disabled' : ''}>
                  ${authBusy ? 'Please wait...' : authMode === 'SIGN_UP' ? 'Create Account' : 'Log In'}
                </button>
                ${
                  authMode === 'LOGIN'
                    ? `<button class="btn btn-outline btn-sm" id="btn-forgot-pw">Forgot Password?</button>`
                    : ''
                }
                <p class="section-sub" style="text-align:center;">
                  ${
                    firebaseReady
                      ? 'Connected to Firebase Authentication & Firestore.'
                      : 'Local encrypted browser account active. Add Firebase Web config in Settings anytime for cloud sync.'
                  }
                </p>
              `
          }
        </div>
      </div>
    </div>
  `;

  root.querySelector('#tab-login')?.addEventListener('click', () => actions.setAuthMode('LOGIN'));
  root.querySelector('#tab-signup')?.addEventListener('click', () => actions.setAuthMode('SIGN_UP'));
  root.querySelector('#btn-forgot-pw')?.addEventListener('click', () => actions.setAuthMode('FORGOT_PASSWORD'));
  root.querySelector('#btn-back-login')?.addEventListener('click', () => actions.setAuthMode('LOGIN'));

  root.querySelector('#btn-auth-submit')?.addEventListener('click', () => {
    const email = root.querySelector('#auth-email')?.value || '';
    const pass = root.querySelector('#auth-pass')?.value || '';
    const pass2 = root.querySelector('#auth-pass2')?.value || '';
    const name = root.querySelector('#auth-name')?.value || '';
    if (authMode === 'SIGN_UP') actions.signUp(name, email, pass, pass2);
    else actions.logIn(email, pass);
  });

  root.querySelector('#btn-send-reset')?.addEventListener('click', () => {
    const email = root.querySelector('#auth-email')?.value || '';
    actions.sendReset(email);
  });
  root.querySelector('#btn-check-verified')?.addEventListener('click', () => actions.checkVerified());
  root.querySelector('#btn-resend-verify')?.addEventListener('click', () => actions.resendVerify());
}

export function renderCommandCenter(container, state, actions) {
  const { data } = state;
  const p = data.profile;
  const acc = p.puzzlesAttempted > 0 ? Math.round((p.puzzlesSolved / p.puzzlesAttempted) * 100) : 0;
  const recentBook = data.books[0];
  const nextPuzzle = data.puzzles.find((z) => !z.solved) || data.puzzles[0];
  const duePuzzles = data.puzzles.filter((z) => z.savedForRevision || z.nextReviewEpochMs <= Date.now());

  container.innerHTML = `
    <div class="stack">
      <div class="hero-banner">
        <div class="row-between">
          <div>
            <span class="pill">COMMAND CENTER</span>
            <h2 style="margin-top:8px;">Welcome back, ${esc(p.displayName)}</h2>
            <p class="section-sub">Daily goal: ${p.puzzlesSolved} puzzles solved • ${p.streakDays}-day study streak</p>
          </div>
          <div style="text-align:right;">
            <div class="stat-label">ChessLab Rating</div>
            <div class="stat-val" style="color:var(--lime);font-size:1.75rem;">${p.rating}</div>
          </div>
        </div>
      </div>

      <div class="grid-stats">
        <div class="stat-tile"><div class="stat-label">Uploaded Books</div><div class="stat-val">${data.books.length}</div></div>
        <div class="stat-tile"><div class="stat-label">Extracted Puzzles</div><div class="stat-val">${data.puzzles.length}</div></div>
        <div class="stat-tile"><div class="stat-label">Solved / Accuracy</div><div class="stat-val">${p.puzzlesSolved} (${acc}%)</div></div>
        <div class="stat-tile"><div class="stat-label">Study Streak</div><div class="stat-val" style="color:var(--amber);">${p.streakDays} days</div></div>
      </div>

      <div class="grid-2">
        <div class="card highlight stack">
          <div class="row-between">
            <div>
              <span class="pill sky">CONTINUE READING</span>
              <h3 style="margin-top:6px;">${esc(recentBook?.title || 'Upload a PDF Book')}</h3>
              <p class="section-sub">${recentBook ? `${esc(recentBook.author)} • Page ${recentBook.currentPage}/${recentBook.pageCount}` : 'Add your first chess PDF'}</p>
            </div>
          </div>
          ${
            recentBook
              ? `<div class="progress-track"><div class="progress-fill" style="width:${Math.min(100, Math.round((recentBook.currentPage / Math.max(1, recentBook.pageCount)) * 100))}%"></div></div>`
              : ''
          }
          <div class="row">
            <button class="btn btn-primary" id="cc-read-btn">Open Reader</button>
            <button class="btn btn-outline" id="cc-upload-btn">Upload PDF</button>
          </div>
        </div>

        <div class="card stack">
          <div>
            <span class="pill">CONTINUE SOLVING</span>
            <h3 style="margin-top:6px;">${esc(nextPuzzle?.puzzleNumber || 'Puzzle Arena')} — ${esc(nextPuzzle?.theme || '')}</h3>
            <p class="section-sub">${esc(nextPuzzle?.bookTitle || '')} • ${esc(nextPuzzle?.chapter || '')}</p>
          </div>
          <div class="row">
            <button class="btn btn-primary" id="cc-solve-btn">Solve Next Puzzle</button>
            <button class="btn btn-outline" id="cc-smart-btn">Smart Study</button>
          </div>
        </div>
      </div>

      <div class="grid-2">
        <div class="card stack">
          <h3>Recently Studied Chapters</h3>
          ${data.books
            .slice(0, 3)
            .map(
              (b) => `
              <div class="card-sub row-between">
                <div>
                  <strong>${esc(b.chapters?.[0]?.title || b.title)}</strong>
                  <div class="section-sub">${esc(b.title)} • ${esc(b.chapters?.[0]?.concept || b.category)}</div>
                </div>
                <button class="btn btn-outline btn-sm cc-open-book" data-id="${esc(b.id)}">Study</button>
              </div>`
            )
            .join('')}
        </div>

        <div class="card stack">
          <div class="row-between">
            <h3>Suggested Revision (${duePuzzles.length} due)</h3>
            <button class="btn btn-outline btn-sm" id="cc-srs-btn">Spaced Queue</button>
          </div>
          ${duePuzzles
            .slice(0, 3)
            .map(
              (z) => `
              <div class="card-sub row-between">
                <div>
                  <strong>${esc(z.theme)}</strong>
                  <div class="section-sub">${esc(z.bookTitle)} • p.${z.pageNumber}</div>
                </div>
                <button class="btn btn-primary btn-sm cc-solve-id" data-id="${esc(z.id)}">Solve</button>
              </div>`
            )
            .join('')}
        </div>
      </div>

      <div class="card stack">
        <div class="row-between">
          <h3>Weekly Learning Graph</h3>
          <span class="pill">Puzzles Solved / Day</span>
        </div>
        <canvas id="weekly-chart" class="chart-canvas"></canvas>
      </div>
    </div>
  `;

  drawWeeklyChart(container.querySelector('#weekly-chart'), p.weeklySolved || [0, 0, 0, 0, 0, 0, 0]);
  container.querySelector('#cc-read-btn')?.addEventListener('click', () => {
    if (recentBook) actions.openReader(recentBook.id);
    else actions.navigate('library');
  });
  container.querySelector('#cc-upload-btn')?.addEventListener('click', () => actions.navigate('library'));
  container.querySelector('#cc-solve-btn')?.addEventListener('click', () => actions.openPuzzle(nextPuzzle?.id));
  container.querySelector('#cc-smart-btn')?.addEventListener('click', () => actions.navigate('smart_study'));
  container.querySelector('#cc-srs-btn')?.addEventListener('click', () => actions.navigate('spaced_repetition'));
  container.querySelectorAll('.cc-open-book').forEach((btn) =>
    btn.addEventListener('click', () => actions.openReader(btn.dataset.id))
  );
  container.querySelectorAll('.cc-solve-id').forEach((btn) =>
    btn.addEventListener('click', () => actions.openPuzzle(btn.dataset.id))
  );
}

export function renderLibrary(container, state, actions) {
  const { data, libSearch, libFilter } = state;
  const filtered = data.books.filter((b) => {
    const q = libSearch.trim().toLowerCase();
    const hitSearch = !q || b.title.toLowerCase().includes(q) || b.author.toLowerCase().includes(q);
    const hitCat =
      libFilter === 'ALL' ||
      (libFilter === 'BOOKMARKED' && b.bookmarked) ||
      (libFilter === 'READY' && b.processingStage === 'READY') ||
      b.category === libFilter;
    return hitSearch && hitCat;
  });

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Digital Chess Library</h2>
          <p class="section-sub">Upload chess PDFs directly from your phone storage or drag &amp; drop.</p>
        </div>
        <span class="pill">${data.books.length} Books</span>
      </div>

      <label class="dropzone" id="pdf-dropzone" for="pdf-file-input">
        <div style="font-size:1.7rem;">📚</div>
        <div style="flex:1;">
          <strong>Tap to Upload Chess Book PDF</strong>
          <div class="section-sub">Extracts page count, text, chapters, FEN positions &amp; SAN notation locally on device</div>
        </div>
        <span class="btn btn-primary btn-sm">Choose PDF</span>
        <input id="pdf-file-input" type="file" accept="application/pdf,.pdf" hidden />
      </label>

      <input id="lib-search" class="input" type="search" placeholder="Search by book title or author..." value="${esc(libSearch)}" />

      <div class="chips">
        ${['ALL', 'BOOKMARKED', 'TACTICS', 'ENDGAME', 'STRATEGY', 'OPENING', 'READY']
          .map((c) => `<button class="chip ${libFilter === c ? 'active' : ''}" data-filter="${c}">${c}</button>`)
          .join('')}
      </div>

      <div class="stack">
        ${filtered
          .map((b) => {
            const stageIdx = Math.max(0, PIPELINE_STEPS.findIndex(([k]) => k === b.processingStage));
            const readPct = Math.min(100, Math.round((b.currentPage / Math.max(1, b.pageCount)) * 100));
            return `
            <div class="card stack">
              <div class="row-between">
                <div style="flex:1;min-width:200px;">
                  <div class="row">
                    <span class="pill">${esc(b.category)}</span>
                    ${b.hasLocalPdf ? '<span class="pill sky">PDF Stored Offline</span>' : '<span class="pill muted">Curated Starter</span>'}
                  </div>
                  <h3 style="margin-top:8px;">${esc(b.title)}</h3>
                  <p class="section-sub">${esc(b.author)} • ${b.pageCount} pages • ${formatBytes(b.fileSizeBytes)}</p>
                </div>
                <div class="row">
                  <button class="btn btn-outline btn-sm lib-bm" data-id="${esc(b.id)}">${b.bookmarked ? '★ Saved' : '☆ Bookmark'}</button>
                  <button class="btn btn-danger btn-sm lib-del" data-id="${esc(b.id)}">Remove</button>
                </div>
              </div>

              <div class="chips">
                ${
                  b.processingStage === 'EXTRACT_ERROR'
                    ? '<span class="pill crimson">Extraction Failed</span>'
                    : b.processingStage === 'NEEDS_OCR'
                    ? '<span class="pill amber">Scanned — Needs OCR</span>'
                    : b.processingStage === 'PARTIAL_OCR'
                    ? `<span class="pill sky">Partially Indexed (${b.processingProgress}%)</span>`
                    : PIPELINE_STEPS.map(([k, lbl], idx) => `<span class="pill ${idx <= stageIdx ? 'emerald' : 'muted'}">${lbl}</span>`).join('')
                }
              </div>
              ${b.processingError ? `<p class="section-sub" style="color:var(--crimson);">${esc(b.processingError)}</p>` : ''}

              <div>
                <div class="row-between section-sub" style="margin-bottom:5px;">
                  <span>Indexed: ${b.processingProgress}%</span>
                  <span>Reading progress: p.${b.currentPage}/${b.pageCount} (${readPct}%)</span>
                </div>
                <div class="progress-track"><div class="progress-fill" style="width:${b.processingProgress}%"></div></div>
              </div>

              <div class="row">
                <button class="btn btn-primary btn-sm lib-read" data-id="${esc(b.id)}">Open PDF Reader</button>
                <button class="btn btn-outline btn-sm lib-ai" data-id="${esc(b.id)}">AI Book Analyzer</button>
              </div>
            </div>`;
          })
          .join('')}
      </div>
    </div>
  `;

  const fileInput = container.querySelector('#pdf-file-input');
  fileInput?.addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    if (file) actions.uploadPdf(file);
  });

  const dz = container.querySelector('#pdf-dropzone');
  dz?.addEventListener('dragover', (e) => {
    e.preventDefault();
    dz.classList.add('dragover');
  });
  dz?.addEventListener('dragleave', () => dz.classList.remove('dragover'));
  dz?.addEventListener('drop', (e) => {
    e.preventDefault();
    dz.classList.remove('dragover');
    const file = e.dataTransfer?.files?.[0];
    if (file) actions.uploadPdf(file);
  });

  container.querySelector('#lib-search')?.addEventListener('input', (e) => actions.setLibSearch(e.target.value));
  container.querySelectorAll('[data-filter]').forEach((el) =>
    el.addEventListener('click', () => actions.setLibFilter(el.dataset.filter))
  );
  container.querySelectorAll('.lib-bm').forEach((el) =>
    el.addEventListener('click', () => actions.toggleBookBookmark(el.dataset.id))
  );
  container.querySelectorAll('.lib-del').forEach((el) =>
    el.addEventListener('click', () => actions.deleteBook(el.dataset.id))
  );
  container.querySelectorAll('.lib-read').forEach((el) =>
    el.addEventListener('click', () => actions.openReader(el.dataset.id))
  );
  container.querySelectorAll('.lib-ai').forEach((el) =>
    el.addEventListener('click', () => actions.openAnalyzer(el.dataset.id))
  );
}

const AI_DOMAINS = [
  'Chapters',
  'Chess Principles',
  'Opening Theory',
  'Middlegame Strategy',
  'Endgame Theory',
  'Tactical Motifs',
  'Annotated Games',
  'Chess Positions',
  'Exercises & Solutions',
];

export function renderAiAnalyzer(container, state, actions) {
  const { data, selectedBookId, aiDomain, aiMessages, aiBusy, bookIndexMeta } = state;
  const book = data.books.find((b) => b.id === selectedBookId) || data.books[0];
  const bookDiagrams = data.diagrams.filter((d) => !book || d.bookId === book.id);
  const bookPuzzles = data.puzzles.filter((p) => !book || p.bookId === book.id);
  const idxMeta = book && bookIndexMeta?.bookId === book.id ? bookIndexMeta : null;
  const chapters = book?.chapters || [];

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>AI Book Analyzer</h2>
          <p class="section-sub">Retrieves actual PDF pages first and strictly separates extracted book text from explanations.</p>
        </div>
        <span class="pill">${state.hasGeminiKey ? 'Gemini + PDF Grounded' : 'Local PDF Search Mode'}</span>
      </div>

      <div class="card stack">
        <div class="row-between">
          <label class="stat-label">Active Chess Book</label>
          <div class="row">
            ${
              book?.hasLocalPdf && idxMeta?.unscannedCount > 0 && !idxMeta?.busy
                ? `<button class="btn btn-outline btn-sm" id="ai-ocr-more-btn">OCR Next Pages (${idxMeta.unscannedCount} left)</button>`
                : ''
            }
            ${
              book?.hasLocalPdf
                ? `<button class="btn btn-outline btn-sm" id="ai-reindex-btn" ${idxMeta?.busy ? 'disabled' : ''}>${idxMeta?.busy ? esc(idxMeta.progressText || 'Indexing PDF...') : 'Re-index PDF'}</button>`
                : ''
            }
          </div>
        </div>
        <select id="ai-book-sel" class="select">
          ${data.books.map((b) => `<option value="${esc(b.id)}" ${b.id === book?.id ? 'selected' : ''}>${esc(b.title)} — ${esc(b.author)}</option>`).join('')}
        </select>

        <div class="chips">
          ${AI_DOMAINS.map((d) => `<button class="chip ${aiDomain === d ? 'active' : ''}" data-domain="${esc(d)}">${esc(d)}</button>`).join('')}
        </div>

        ${
          book
            ? `
          <div class="card-sub stack">
            <div class="row-between">
              <strong>${esc(aiDomain)} — ${esc(book.title)}</strong>
              <span class="pill sky">${chapters.length} Chapters • ${idxMeta?.exercisesCount ?? bookPuzzles.length} Exercises</span>
            </div>
            ${
              idxMeta
                ? `<div class="section-sub">${
                    idxMeta.busy
                      ? esc(idxMeta.progressText)
                      : idxMeta.isScannedLikely
                      ? `⚠ Scanned PDF (${idxMeta.pageCount} pages, 0 decoded text/OCR pages). Use PDF Reader or OCR.`
                      : `Indexed ${idxMeta.readablePages}/${idxMeta.pageCount} pages (${idxMeta.ocrPagesCount || 0} via OCR • ${idxMeta.totalChars} chars).`
                  }</div>`
                : ''
            }
            <p class="section-sub">${esc(book.aiOverview)}</p>
            ${
              chapters.length > 0
                ? `<div class="stack">
                    ${chapters
                      .map(
                        (c) => `
                        <div class="row-between" style="font-size:0.86rem;gap:8px;">
                          <span>${esc(c.title)} <span style="color:var(--muted);">(${esc(c.concept)})</span></span>
                          <button class="chip ai-jump-pg" data-book="${esc(book.id)}" data-pg="${c.startPage}">p.${c.startPage}-${c.endPage}</button>
                        </div>`
                      )
                      .join('')}
                  </div>`
                : `<p class="section-sub" style="color:var(--amber);">Chapter structure not detected</p>`
            }
            ${
              bookDiagrams.length
                ? `<div class="section-sub">Linked positions: ${bookDiagrams.map((d) => `${esc(d.diagramLabel)} (p.${d.pageNumber})`).join(' • ')}</div>`
                : ''
            }
          </div>`
            : ''
        }
      </div>

      <div class="card stack">
        <h3>Ask About This Book</h3>
        <div class="chips">
          ${[
            'Explain the main concepts taught in this chess book, organized by chapter.',
            'Summarize chapters',
            'Find exercises & solutions',
            'Check page 1',
          ]
            .map((qp) => `<button class="chip ai-quick-q" data-q="${esc(qp)}">${esc(qp.length > 36 ? `${qp.slice(0, 34)}…` : qp)}</button>`)
            .join('')}
        </div>
        <div class="row">
          <input id="ai-q-input" class="input" style="flex:1;min-width:200px;" placeholder="Ask about chapters, concepts, page numbers, exercises, or solutions..." />
          <button class="btn btn-primary" id="ai-ask-btn" ${aiBusy ? 'disabled' : ''}>${aiBusy ? 'Reading PDF...' : 'Ask Book AI'}</button>
        </div>
        <div class="stack">
          ${aiMessages
            .map(
              (m) => `
              <div class="card-sub stack" style="border-color:${m.role === 'user' ? 'var(--border)' : 'rgba(163,230,53,0.45)'};">
                <div class="row-between">
                  <span class="pill ${m.role === 'user' ? 'muted' : ''}">${m.role === 'user' ? 'Your Question' : esc(m.sourceTag || 'Grounded Answer')}</span>
                  ${m.citation ? `<span class="mono section-sub">${esc(m.citation)}</span>` : ''}
                </div>
                ${
                  m.extracted
                    ? `<div><strong style="color:var(--sky);font-size:0.78rem;">1. ORIGINAL EXTRACTED BOOK CONTENT</strong><p style="margin-top:4px;white-space:pre-line;">${esc(m.extracted)}</p></div>`
                    : ''
                }
                ${
                  m.explanation
                    ? `<div><strong style="color:var(--lime);font-size:0.78rem;">${m.role === 'user' ? 'QUESTION' : '2. AI EXPLANATION'}</strong><p style="margin-top:4px;white-space:pre-line;">${esc(m.explanation)}</p></div>`
                    : `<p>${esc(m.text || '')}</p>`
                }
                ${
                  m.engineNote
                    ? `<div style="border-top:1px solid var(--border);padding-top:6px;"><strong style="color:var(--amber);font-size:0.76rem;">3. OPTIONAL CHESS-ENGINE ANALYSIS</strong><p class="mono" style="margin-top:4px;font-size:0.82rem;">${esc(m.engineNote)}</p></div>`
                    : ''
                }
                ${
                  m.role === 'assistant' && (m.offerPdfReader || m.offerSettings || m.needsManualDiagram || m.verifiedFen || (m.citedPages && m.citedPages.length))
                    ? `<div class="row" style="margin-top:4px;">
                        ${(m.citedPages || []).slice(0, 3).map((pg) => `<button class="btn btn-outline btn-sm ai-jump-pg" data-book="${esc(book?.id || '')}" data-pg="${pg}">Open PDF Reader p.${pg}</button>`).join('')}
                        ${m.offerSettings ? `<button class="btn btn-outline btn-sm ai-open-settings">Add Gemini Key in Settings</button>` : ''}
                        ${m.needsManualDiagram ? `<button class="btn btn-outline btn-sm ai-open-diag">Verify Diagram Manually</button>` : ''}
                        ${m.verifiedFen ? `<button class="btn btn-sky btn-sm ai-open-eng" data-fen="${esc(m.verifiedFen)}">Open Position in Engine</button>` : ''}
                      </div>`
                    : ''
                }
              </div>`
            )
            .join('')}
        </div>
      </div>
    </div>
  `;

  container.querySelector('#ai-book-sel')?.addEventListener('change', (e) => actions.selectBook(e.target.value));
  container.querySelector('#ai-ocr-more-btn')?.addEventListener('click', () => {
    if (book) actions.runRemainingOcr(book.id);
  });
  container.querySelector('#ai-reindex-btn')?.addEventListener('click', () => {
    if (book) actions.reindexBook(book.id);
  });
  container.querySelectorAll('[data-domain]').forEach((el) =>
    el.addEventListener('click', () => actions.setAiDomain(el.dataset.domain))
  );
  container.querySelectorAll('.ai-quick-q').forEach((el) =>
    el.addEventListener('click', () => actions.askBookQuestion(book?.id, el.dataset.q))
  );
  container.querySelectorAll('.ai-jump-pg').forEach((el) =>
    el.addEventListener('click', () => actions.openReaderAtPage(el.dataset.book, Number(el.dataset.pg)))
  );
  container.querySelectorAll('.ai-open-diag').forEach((el) =>
    el.addEventListener('click', () => actions.navigate('diagram_recognition'))
  );
  container.querySelectorAll('.ai-open-settings').forEach((el) =>
    el.addEventListener('click', () => actions.navigate('settings'))
  );
  container.querySelectorAll('.ai-open-eng').forEach((el) =>
    el.addEventListener('click', () => actions.openEngineWithFen(el.dataset.fen))
  );
  container.querySelector('#ai-ask-btn')?.addEventListener('click', () => {
    const q = container.querySelector('#ai-q-input')?.value || '';
    if (q.trim()) actions.askBookQuestion(book?.id, q.trim());
  });
}

const BRUSH_PIECES = [
  { key: 'wK', label: '♔' }, { key: 'wQ', label: '♕' }, { key: 'wR', label: '♖' },
  { key: 'wB', label: '♗' }, { key: 'wN', label: '♘' }, { key: 'wP', label: '♙' },
  { key: 'bK', label: '♚' }, { key: 'bQ', label: '♛' }, { key: 'bR', label: '♜' },
  { key: 'bB', label: '♝' }, { key: 'bN', label: '♞' }, { key: 'bP', label: '♟' },
  { key: 'ERASE', label: '✕' },
];

export function renderDiagramRecognition(container, state, actions) {
  const { data, selectedDiagramId, diagEditFen, diagBrush, diagClass, diagTurn, profileFlipped } = state;
  const diag = data.diagrams.find((d) => d.id === selectedDiagramId) || data.diagrams[0];
  const activeFen = diagEditFen || diag?.fen || '8/8/8/8/8/8/8/8 w - - 0 1';
  const validation = validateFen(activeFen);
  const board = parseFen(activeFen) || parseFen('rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1');
  const currentBook = data.books.find((b) => b.id === diag?.bookId);

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Chess Diagram Recognition</h2>
          <p class="section-sub">Verify extracted PDF diagrams, fix low-confidence scans, validate FEN &amp; classify positions.</p>
        </div>
      </div>

      <div class="chips">
        ${data.diagrams
          .map(
            (d) => `
            <button class="chip ${d.id === diag?.id ? 'active' : ''}" data-diag="${esc(d.id)}">
              ${esc(d.diagramLabel)} (${d.confidence}%) ${d.verified ? '✓' : '⚠'}
            </button>`
          )
          .join('')}
      </div>

      ${
        diag
          ? `
        ${
          diag.confidence < 85 && !diag.verified
            ? `<div class="card-sub" style="border-color:var(--amber);color:var(--amber);">
                ⚠ Low recognition confidence (${diag.confidence}%). Compare with the book context below and tap squares to correct pieces before saving.
              </div>`
            : ''
        }

        <div class="grid-2">
          <div class="card stack">
            <div class="row-between">
              <h3>Interactive Reconstruction</h3>
              <span class="pill ${validation.valid ? 'emerald' : 'crimson'}">${validation.valid ? 'FEN Valid' : 'Invalid FEN'}</span>
            </div>
            <div id="diag-board-mount"></div>
            <div class="row">
              <button class="btn btn-outline btn-sm" id="diag-turn-btn">Turn: ${board.turn === 'w' ? 'White' : 'Black'}</button>
              <button class="btn btn-outline btn-sm" id="diag-flip-btn">Flip Board</button>
              <button class="btn btn-outline btn-sm" id="diag-clear-brush">${diagBrush ? `Brush: ${diagBrush} (Done)` : 'Enable Piece Brush'}</button>
            </div>
            ${
              diagBrush
                ? `<div class="row" style="gap:6px;">
                    ${BRUSH_PIECES.map(
                      (bp) => `<button class="btn btn-sm ${diagBrush === bp.key ? 'btn-primary' : 'btn-outline'}" data-brush="${bp.key}" style="min-width:44px;">${bp.label}</button>`
                    ).join('')}
                  </div>`
                : ''
            }
          </div>

          <div class="card stack">
            <h3>Original Book Reference &amp; Classification</h3>
            <p class="section-sub">${esc(diag.bookTitle)} • ${esc(diag.chapter)} • p.${diag.pageNumber}</p>
            <div class="card-sub">
              <strong style="font-size:0.78rem;color:var(--sky);">EXTRACTED BOOK CONTEXT</strong>
              <p style="margin-top:4px;font-size:0.9rem;">${esc(diag.extractedText)}</p>
            </div>
            ${
              currentBook?.hasLocalPdf
                ? `<div class="pdf-stage" style="min-height:180px;max-height:260px;"><canvas id="diag-pdf-preview" class="pdf-canvas"></canvas></div>`
                : `<div class="card-sub section-sub">Upload a local PDF in Library to preview the exact scanned page #${diag.pageNumber} side-by-side here.</div>`
            }

            <label class="stat-label">Diagram Classification</label>
            <div class="chips">
              ${['EXAMPLE', 'POSITION', 'GAME_DIAGRAM', 'EXERCISE']
                .map((c) => `<button class="chip ${diagClass === c ? 'active' : ''}" data-cls="${c}">${c.replace('_', ' ')}</button>`)
                .join('')}
            </div>

            <label class="stat-label">FEN String</label>
            <input id="diag-fen-input" class="input mono" value="${esc(activeFen)}" />
            ${!validation.valid ? `<p style="color:var(--crimson);font-size:0.84rem;">${esc(validation.reason)}</p>` : ''}

            <div class="row">
              <button class="btn btn-primary" id="diag-save-btn" ${validation.valid ? '' : 'disabled'}>Save Verified Position</button>
              <button class="btn btn-sky" id="diag-engine-btn" ${validation.valid ? '' : 'disabled'}>Send to Engine</button>
            </div>
          </div>
        </div>`
          : ''
      }
    </div>
  `;

  if (diag) {
    renderInteractiveBoard(container.querySelector('#diag-board-mount'), {
      board,
      flipped: profileFlipped,
      boardTheme: data.profile.boardTheme,
      pieceStyle: data.profile.pieceStyle,
      showCoordinates: data.profile.showCoordinates,
      interactive: !diagBrush,
      onSquareTapOverride: diagBrush
        ? ({ r, f }) => {
            const copy = parseFen(activeFen);
            if (!copy) return;
            if (diagBrush === 'ERASE') copy.grid[r][f] = null;
            else copy.grid[r][f] = { c: diagBrush[0], t: diagBrush[1] };
            actions.setDiagFen(toFen(copy));
          }
        : null,
      onMove: (move) => {
        const next = parseFen(activeFen);
        if (!next) return;
        const p = next.grid[move.from.r][move.from.f];
        next.grid[move.from.r][move.from.f] = null;
        next.grid[move.to.r][move.to.f] = move.promo ? { c: next.turn, t: move.promo } : p;
        next.turn = next.turn === 'w' ? 'b' : 'w';
        actions.setDiagFen(toFen(next));
      },
    });

    if (currentBook?.hasLocalPdf) {
      const canvas = container.querySelector('#diag-pdf-preview');
      if (canvas) {
        getPdfBuffer(currentBook.id).then((buf) => {
          if (buf) renderPdfPageToCanvas(buf, diag.pageNumber, canvas, 0.7).catch(() => {});
        });
      }
    }
  }

  container.querySelectorAll('[data-diag]').forEach((el) =>
    el.addEventListener('click', () => actions.selectDiagram(el.dataset.diag))
  );
  container.querySelector('#diag-turn-btn')?.addEventListener('click', () => {
    const b = parseFen(activeFen);
    if (!b) return;
    b.turn = b.turn === 'w' ? 'b' : 'w';
    actions.setDiagFen(toFen(b));
  });
  container.querySelector('#diag-flip-btn')?.addEventListener('click', () => actions.toggleFlip());
  container.querySelector('#diag-clear-brush')?.addEventListener('click', () =>
    actions.setDiagBrush(diagBrush ? null : 'wN')
  );
  container.querySelectorAll('[data-brush]').forEach((el) =>
    el.addEventListener('click', () => actions.setDiagBrush(el.dataset.brush))
  );
  container.querySelectorAll('[data-cls]').forEach((el) =>
    el.addEventListener('click', () => actions.setDiagClass(el.dataset.cls))
  );
  container.querySelector('#diag-fen-input')?.addEventListener('change', (e) => actions.setDiagFen(e.target.value));
  container.querySelector('#diag-save-btn')?.addEventListener('click', () =>
    actions.saveDiagramVerification(diag.id, activeFen, diagClass)
  );
  container.querySelector('#diag-engine-btn')?.addEventListener('click', () => actions.openEngineWithFen(activeFen));
}
