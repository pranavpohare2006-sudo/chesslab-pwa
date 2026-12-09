import { drawLineChart, renderInteractiveBoard } from './board-ui.js';
import {
  STARTING_FEN,
  applyMoveUnchecked,
  exportPgn,
  parseFen,
  parsePgnMoves,
  pieceSignature,
  toFen,
} from './chess-engine.js';
import { getSavedFirebaseWebConfig } from './firebase-config.js';
import { renderPdfPageToCanvas } from './pdf-service.js';
import { BOARD_THEMES, PIECE_STYLES } from './pieces-svg.js';
import { getGeminiBrowserKey, getPdfBuffer } from './storage.js';
import { esc } from './views-primary.js';

export function renderSpacedRepetition(container, state, actions) {
  const { data } = state;
  const now = Date.now();
  const due = data.puzzles.filter((p) => p.nextReviewEpochMs <= now || p.savedForRevision);
  const mastered = data.puzzles.filter((p) => p.srsIntervalDays >= 7 && p.solved);
  const weakThemes = data.puzzles
    .filter((p) => p.incorrectCount > 0)
    .map((p) => `${p.theme} (${p.incorrectCount} misses)`);

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Spaced Repetition (SRS)</h2>
          <p class="section-sub">Lock tactical patterns into long-term memory with 1d, 3d, 7d &amp; 30d intervals.</p>
        </div>
        <span class="pill amber">${due.length} Due Today</span>
      </div>

      <div class="grid-stats">
        <div class="stat-tile"><div class="stat-label">Due Queue</div><div class="stat-val" style="color:var(--amber);">${due.length}</div></div>
        <div class="stat-tile"><div class="stat-label">Mastered (7d+)</div><div class="stat-val" style="color:var(--emerald);">${mastered.length}</div></div>
        <div class="stat-tile"><div class="stat-label">Total Tracked</div><div class="stat-val">${data.puzzles.length}</div></div>
      </div>

      <div class="card stack">
        <h3>Tactical Weakness Detector</h3>
        <p class="section-sub">${weakThemes.length ? esc(weakThemes.join(' • ')) : 'No recurring tactical errors detected yet. Great accuracy!'}</p>
      </div>

      <div class="stack">
        ${data.puzzles
          .map(
            (z) => `
            <div class="card stack">
              <div class="row-between">
                <div>
                  <div class="row">
                    <span class="pill ${z.nextReviewEpochMs <= now ? 'amber' : 'emerald'}">
                      ${z.nextReviewEpochMs <= now ? 'Due Now' : `Interval: ${z.srsIntervalDays}d`}
                    </span>
                    <span class="pill muted">${esc(z.bookTitle)}</span>
                  </div>
                  <h3 style="margin-top:6px;">${esc(z.puzzleNumber)} — ${esc(z.theme)}</h3>
                </div>
                <button class="btn btn-primary btn-sm srs-solve" data-id="${esc(z.id)}">Solve Now</button>
              </div>
              <div class="row">
                ${[1, 3, 7, 30]
                  .map(
                    (d) => `<button class="btn btn-outline btn-sm srs-int" data-id="${esc(z.id)}" data-days="${d}">${d}d</button>`
                  )
                  .join('')}
              </div>
            </div>`
          )
          .join('')}
      </div>
    </div>
  `;

  container.querySelectorAll('.srs-solve').forEach((el) =>
    el.addEventListener('click', () => actions.openPuzzle(el.dataset.id))
  );
  container.querySelectorAll('.srs-int').forEach((el) =>
    el.addEventListener('click', () => actions.scheduleSrs(el.dataset.id, Number(el.dataset.days)))
  );
}

export function renderProgress(container, state) {
  const { data } = state;
  const p = data.profile;
  const acc = p.puzzlesAttempted > 0 ? Math.round((p.puzzlesSolved / p.puzzlesAttempted) * 100) : 0;
  const firstTry = p.puzzlesSolved > 0 ? Math.round((p.firstTrySolves / p.puzzlesSolved) * 100) : 0;

  const motifMap = new Map();
  data.puzzles.forEach((z) => {
    const cur = motifMap.get(z.theme) || { total: 0, solved: 0 };
    cur.total += 1;
    if (z.solved) cur.solved += 1;
    motifMap.set(z.theme, cur);
  });

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>My Chess Progress</h2>
          <p class="section-sub">Track tactical accuracy, rating growth, motif mastery &amp; book completion.</p>
        </div>
        <span class="pill">Rating ${p.rating}</span>
      </div>

      <div class="grid-stats">
        <div class="stat-tile"><div class="stat-label">Accuracy</div><div class="stat-val" style="color:var(--lime);">${acc}%</div></div>
        <div class="stat-tile"><div class="stat-label">First-Try Rate</div><div class="stat-val">${firstTry}%</div></div>
        <div class="stat-tile"><div class="stat-label">Avg Solve Time</div><div class="stat-val">${p.avgSolveTimeSec}s</div></div>
        <div class="stat-tile"><div class="stat-label">Study Streak</div><div class="stat-val" style="color:var(--amber);">${p.streakDays}d</div></div>
      </div>

      <div class="card stack">
        <div class="row-between">
          <h3>Rating Progression</h3>
          <span class="pill emerald">${p.ratingHistory?.[0] || p.rating} → ${p.rating}</span>
        </div>
        <canvas id="prog-rating-chart" class="chart-canvas"></canvas>
      </div>

      <div class="grid-2">
        <div class="card stack">
          <h3>Tactical Motif Mastery</h3>
          ${Array.from(motifMap.entries())
            .map(([theme, st]) => {
              const pct = Math.round((st.solved / Math.max(1, st.total)) * 100);
              return `
              <div>
                <div class="row-between section-sub" style="margin-bottom:4px;">
                  <span>${esc(theme)}</span><span>${st.solved}/${st.total} (${pct}%)</span>
                </div>
                <div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div>
              </div>`;
            })
            .join('')}
        </div>

        <div class="card stack">
          <h3>Book Completion</h3>
          ${data.books
            .map((b) => {
              const pct = Math.min(100, Math.round((b.currentPage / Math.max(1, b.pageCount)) * 100));
              return `
              <div>
                <div class="row-between section-sub" style="margin-bottom:4px;">
                  <span>${esc(b.title)}</span><span>p.${b.currentPage}/${b.pageCount} (${pct}%)</span>
                </div>
                <div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div>
              </div>`;
            })
            .join('')}
        </div>
      </div>
    </div>
  `;

  drawLineChart(container.querySelector('#prog-rating-chart'), p.ratingHistory || [p.rating]);
}

const EXPLORER_MODES = [
  ['FEN', 'FEN'],
  ['MOVES', 'Moves / PGN'],
  ['OPENING', 'Opening'],
  ['BALANCE', 'Piece Balance'],
  ['BOOK', 'Book / Page'],
  ['BOARD', 'Setup Board'],
];

export function renderPositionExplorer(container, state, actions) {
  const { data, explorerMode, explorerQuery, explorerFen, profileFlipped } = state;
  const setupBoard = parseFen(explorerFen) || parseFen(STARTING_FEN);
  const setupSig = pieceSignature(setupBoard);

  const items = [
    ...data.diagrams.map((d) => ({
      kind: 'Diagram',
      id: d.id,
      title: d.diagramLabel,
      subtitle: `${d.bookTitle} • ${d.chapter} (p.${d.pageNumber})`,
      fen: d.fen,
      opening: d.openingName || '',
      sig: parseFen(d.fen) ? pieceSignature(parseFen(d.fen)) : '',
    })),
    ...data.puzzles.map((z) => ({
      kind: 'Puzzle',
      id: z.id,
      title: `${z.puzzleNumber} — ${z.theme}`,
      subtitle: `${z.bookTitle} • ${z.chapter} (p.${z.pageNumber})`,
      fen: z.fen,
      opening: z.theme,
      sig: parseFen(z.fen) ? pieceSignature(parseFen(z.fen)) : '',
      movesText: z.solutionMoves.join(' '),
    })),
  ];

  const q = explorerQuery.trim().toLowerCase();
  const matches = items.filter((it) => {
    if (explorerMode === 'BOARD') {
      const targetPart = explorerFen.split(' ')[0];
      return it.fen.split(' ')[0] === targetPart || it.sig === setupSig;
    }
    if (!q) return true;
    if (explorerMode === 'FEN') return it.fen.toLowerCase().includes(q);
    if (explorerMode === 'MOVES') return (it.movesText || '').toLowerCase().includes(q);
    if (explorerMode === 'OPENING') return it.opening.toLowerCase().includes(q) || it.title.toLowerCase().includes(q);
    if (explorerMode === 'BALANCE') return it.sig.toLowerCase().includes(q);
    return it.subtitle.toLowerCase().includes(q) || it.title.toLowerCase().includes(q);
  });

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Position Explorer</h2>
          <p class="section-sub">Search your chess books by FEN, PGN moves, opening, material balance, or interactive board setup.</p>
        </div>
        <span class="pill">${matches.length} Matches</span>
      </div>

      <div class="chips">
        ${EXPLORER_MODES.map(([k, lbl]) => `<button class="chip ${explorerMode === k ? 'active' : ''}" data-em="${k}">${lbl}</button>`).join('')}
      </div>

      ${
        explorerMode === 'BOARD'
          ? `
        <div class="card stack">
          <div class="row-between">
            <strong>Interactive Setup Search (Signature: <span class="mono" style="color:var(--lime);">${esc(setupSig)}</span>)</strong>
            <button class="btn btn-outline btn-sm" id="exp-reset-board">Reset Board</button>
          </div>
          <div id="exp-board-mount"></div>
        </div>`
          : `
        <div class="row">
          <input id="exp-query" class="input" style="flex:1;" placeholder="Filter by ${esc(explorerMode)}..." value="${esc(explorerQuery)}" />
          ${
            explorerMode === 'MOVES'
              ? `<button class="btn btn-outline btn-sm" id="exp-pgn-resolve">Parse PGN</button>`
              : ''
          }
        </div>`
      }

      <div class="stack">
        ${matches
          .map(
            (m) => `
            <div class="card row-between">
              <div style="flex:1;min-width:210px;">
                <div class="row">
                  <span class="pill ${m.kind === 'Puzzle' ? '' : 'sky'}">${m.kind}</span>
                  <span class="pill muted mono">${esc(m.sig)}</span>
                </div>
                <h3 style="margin-top:6px;">${esc(m.title)}</h3>
                <p class="section-sub">${esc(m.subtitle)}</p>
                <p class="mono section-sub" style="margin-top:4px;word-break:break-all;">${esc(m.fen)}</p>
              </div>
              <div class="row">
                <button class="btn btn-outline btn-sm exp-engine" data-fen="${esc(m.fen)}">Engine</button>
                ${
                  m.kind === 'Puzzle'
                    ? `<button class="btn btn-primary btn-sm exp-solve" data-id="${esc(m.id)}">Solve</button>`
                    : ''
                }
              </div>
            </div>`
          )
          .join('')}
      </div>
    </div>
  `;

  if (explorerMode === 'BOARD') {
    renderInteractiveBoard(container.querySelector('#exp-board-mount'), {
      board: setupBoard,
      flipped: profileFlipped,
      boardTheme: data.profile.boardTheme,
      pieceStyle: data.profile.pieceStyle,
      showCoordinates: data.profile.showCoordinates,
      interactive: true,
      onMove: (move) => {
        const next = applyMoveUnchecked(setupBoard, move);
        actions.setExplorerFen(toFen(next));
      },
    });
    container.querySelector('#exp-reset-board')?.addEventListener('click', () => actions.setExplorerFen(STARTING_FEN));
  }

  container.querySelectorAll('[data-em]').forEach((el) =>
    el.addEventListener('click', () => actions.setExplorerMode(el.dataset.em))
  );
  container.querySelector('#exp-query')?.addEventListener('input', (e) => actions.setExplorerQuery(e.target.value));
  container.querySelector('#exp-pgn-resolve')?.addEventListener('click', () => {
    const res = parsePgnMoves(explorerQuery);
    if (res) {
      actions.setExplorerFen(toFen(res.board));
      actions.setExplorerMode('BOARD');
    } else {
      actions.toast('Enter valid SAN moves like 1. e4 c5 2. Nf3');
    }
  });
  container.querySelectorAll('.exp-engine').forEach((el) =>
    el.addEventListener('click', () => actions.openEngineWithFen(el.dataset.fen))
  );
  container.querySelectorAll('.exp-solve').forEach((el) =>
    el.addEventListener('click', () => actions.openPuzzle(el.dataset.id))
  );
}

export function renderPdfReader(container, state, actions) {
  const { data, selectedBookId, readerState, profileFlipped } = state;
  const book = data.books.find((b) => b.id === selectedBookId) || data.books[0];
  const board = parseFen(readerState.boardFen) || parseFen(STARTING_FEN);
  const page = book?.currentPage || 1;
  const showPdf = readerState.mobilePane === 'PDF' || readerState.mobilePane === 'SPLIT';
  const showBoard = readerState.mobilePane === 'BOARD' || readerState.mobilePane === 'SPLIT';

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Split-Screen PDF Reader</h2>
          <p class="section-sub">Read real PDF pages alongside a live legal chessboard &amp; page bookmarks.</p>
        </div>
        <select id="rd-book-sel" class="select" style="max-width:280px;">
          ${data.books.map((b) => `<option value="${esc(b.id)}" ${b.id === book?.id ? 'selected' : ''}>${esc(b.title)}</option>`).join('')}
        </select>
      </div>

      <div class="segmented" style="grid-template-columns:1fr 1fr 1fr;">
        <button class="seg-btn ${readerState.mobilePane === 'SPLIT' ? 'active' : ''}" data-pane="SPLIT">Split View</button>
        <button class="seg-btn ${readerState.mobilePane === 'PDF' ? 'active' : ''}" data-pane="PDF">PDF Page</button>
        <button class="seg-btn ${readerState.mobilePane === 'BOARD' ? 'active' : ''}" data-pane="BOARD">Chessboard</button>
      </div>

      ${
        book
          ? `
        <div class="${readerState.mobilePane === 'SPLIT' ? 'grid-2' : 'stack'}">
          ${
            showPdf
              ? `
            <div class="card stack">
              <div class="row-between">
                <strong>Page ${page} of ${book.pageCount}</strong>
                <div class="row">
                  <button class="btn btn-outline btn-sm" id="rd-prev">◀ Prev</button>
                  <button class="btn btn-outline btn-sm" id="rd-next">Next ▶</button>
                  <button class="btn btn-outline btn-sm" id="rd-zout">-</button>
                  <button class="btn btn-outline btn-sm" id="rd-zin">+</button>
                </div>
              </div>

              <div class="chips">
                ${(book.chapters || [])
                  .map(
                    (c) => `<button class="chip ${page >= c.startPage && page <= c.endPage ? 'active' : ''}" data-jmp="${c.startPage}">${esc(c.title)} (p.${c.startPage})</button>`
                  )
                  .join('')}
              </div>

              ${
                book.hasLocalPdf
                  ? `<div class="pdf-stage"><canvas id="rd-pdf-canvas" class="pdf-canvas"></canvas></div>`
                  : `<div class="card-sub stack">
                      <span class="pill sky">Extracted Study Passage (p.${page})</span>
                      <p style="line-height:1.55;">${esc(book.aiOverview)}</p>
                      <label class="btn btn-primary btn-sm" for="rd-attach-pdf">Attach Local PDF for Full Page Rendering</label>
                      <input id="rd-attach-pdf" type="file" accept="application/pdf,.pdf" hidden />
                    </div>`
              }
              ${
                readerState.extractedPageText
                  ? `<div class="card-sub section-sub" style="max-height:130px;overflow:auto;"><strong>Page ${page} Text:</strong> ${esc(readerState.extractedPageText.slice(0, 500))}</div>`
                  : ''
              }
            </div>`
              : ''
          }

          ${
            showBoard
              ? `
            <div class="card stack">
              <div class="row-between">
                <strong>Synced Interactive Board</strong>
                <div class="row">
                  <button class="btn btn-outline btn-sm" id="rd-reset-b">Reset</button>
                  <button class="btn btn-outline btn-sm" id="rd-flip-b">Flip</button>
                  <button class="btn btn-primary btn-sm" id="rd-add-bm">★ Bookmark Page</button>
                </div>
              </div>
              <div id="rd-board-mount"></div>
              <p class="mono section-sub" style="word-break:break-all;">${esc(readerState.boardFen)}</p>
              <div class="stack">
                <strong>Saved Bookmarks (${data.bookmarks.filter((m) => m.bookId === book.id).length})</strong>
                ${data.bookmarks
                  .filter((m) => m.bookId === book.id)
                  .map(
                    (m) => `
                    <div class="card-sub row-between">
                      <div>
                        <strong>p.${m.pageNumber} — ${esc(m.chapter)}</strong>
                        <div class="section-sub">${esc(m.userNote || m.highlightText)}</div>
                      </div>
                      <button class="btn btn-outline btn-sm rd-jump-bm" data-pg="${m.pageNumber}" data-fen="${esc(m.linkedFen)}">Go</button>
                    </div>`
                  )
                  .join('')}
              </div>
            </div>`
              : ''
          }
        </div>`
          : ''
      }
    </div>
  `;

  if (book && showBoard) {
    renderInteractiveBoard(container.querySelector('#rd-board-mount'), {
      board,
      flipped: profileFlipped,
      boardTheme: data.profile.boardTheme,
      pieceStyle: data.profile.pieceStyle,
      showCoordinates: data.profile.showCoordinates,
      interactive: true,
      onMove: (move) => actions.readerPlayMove(move),
    });
  }

  if (book?.hasLocalPdf && showPdf) {
    const canvas = container.querySelector('#rd-pdf-canvas');
    if (canvas) {
      getPdfBuffer(book.id).then(async (buf) => {
        if (!buf) return;
        try {
          const info = await renderPdfPageToCanvas(buf, page, canvas, readerState.zoom);
          actions.setReaderExtractedText(info.extractedText);
        } catch {
          // Handled silently if page fails
        }
      });
    }
  }

  container.querySelector('#rd-book-sel')?.addEventListener('change', (e) => actions.openReader(e.target.value));
  container.querySelectorAll('[data-pane]').forEach((el) =>
    el.addEventListener('click', () => actions.setReaderPane(el.dataset.pane))
  );
  container.querySelector('#rd-prev')?.addEventListener('click', () => actions.setReaderPage(book.id, Math.max(1, page - 1)));
  container.querySelector('#rd-next')?.addEventListener('click', () => actions.setReaderPage(book.id, Math.min(book.pageCount, page + 1)));
  container.querySelector('#rd-zout')?.addEventListener('click', () => actions.setReaderZoom(-0.2));
  container.querySelector('#rd-zin')?.addEventListener('click', () => actions.setReaderZoom(0.2));
  container.querySelectorAll('[data-jmp]').forEach((el) =>
    el.addEventListener('click', () => actions.setReaderPage(book.id, Number(el.dataset.jmp)))
  );
  container.querySelector('#rd-reset-b')?.addEventListener('click', () => actions.setReaderBoardFen(STARTING_FEN));
  container.querySelector('#rd-flip-b')?.addEventListener('click', () => actions.toggleFlip());
  container.querySelector('#rd-add-bm')?.addEventListener('click', () => {
    const note = window.prompt(`Bookmark note for ${book.title} p.${page}:`, 'Key tactical position to revisit');
    if (note !== null) actions.addBookmark(book, page, note, readerState.boardFen);
  });
  container.querySelectorAll('.rd-jump-bm').forEach((el) =>
    el.addEventListener('click', () => {
      actions.setReaderPage(book.id, Number(el.dataset.pg));
      if (el.dataset.fen) actions.setReaderBoardFen(el.dataset.fen);
    })
  );
  container.querySelector('#rd-attach-pdf')?.addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    if (file) actions.attachPdfToBook(book.id, file);
  });
}

const HUB_ITEMS = [
  ['ai_analyzer', 'AI Book Analyzer', '9 knowledge domains & grounded book Q&A', 'AI'],
  ['diagram_recognition', 'Diagram Recognition', 'Verify OCR scans, edit boards & validate FEN', 'OCR'],
  ['smart_study', 'Smart Study Mode', 'Filtered sessions by book, motif, mistakes or timer', 'STUDY'],
  ['engine_analysis', 'Engine Analysis', 'Eval bar, candidate lines, opening ID & PGN', 'ENGINE'],
  ['spaced_repetition', 'Spaced Repetition', '1d / 3d / 7d / 30d memory scheduling', 'SRS'],
  ['progress', 'My Chess Progress', 'Rating graph, accuracy & motif mastery', 'STATS'],
  ['position_explorer', 'Position Explorer', 'Search by FEN, PGN, balance or setup board', 'SEARCH'],
  ['settings', 'Settings & Cloud', 'Themes, sounds, Firebase sync & Gemini key', 'SETUP'],
];

export function renderAcademyHub(container, _state, actions) {
  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>ChessLab Tools &amp; Modules</h2>
          <p class="section-sub">Access every ChessLab 2.0 study, analysis, and recognition module.</p>
        </div>
      </div>
      <div class="grid-hub">
        ${HUB_ITEMS.map(
          ([route, title, desc, tag]) => `
          <button class="card stack" style="text-align:left;cursor:pointer;" data-nav="${route}">
            <div class="row-between">
              <span class="pill">${tag}</span>
              <span style="color:var(--lime);font-weight:700;">Open →</span>
            </div>
            <h3>${title}</h3>
            <p class="section-sub">${desc}</p>
          </button>`
        ).join('')}
      </div>
    </div>
  `;
  container.querySelectorAll('[data-nav]').forEach((el) =>
    el.addEventListener('click', () => actions.navigate(el.dataset.nav))
  );
}

export function renderSettings(container, state, actions) {
  const { data, sessionUser } = state;
  const p = data.profile;
  const savedFb = getSavedFirebaseWebConfig();
  const savedGemini = getGeminiBrowserKey();

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Settings &amp; Cloud Sync</h2>
          <p class="section-sub">Customize board appearance, puzzle behavior, backups &amp; optional cloud integrations.</p>
        </div>
      </div>

      <div class="card stack">
        <h3>Board &amp; Pieces</h3>
        <label class="stat-label">Board Theme</label>
        <div class="chips">
          ${Object.entries(BOARD_THEMES)
            .map(([k, v]) => `<button class="chip ${p.boardTheme === k ? 'active' : ''}" data-theme="${k}">${v.label}</button>`)
            .join('')}
        </div>
        <label class="stat-label">Piece Style</label>
        <div class="chips">
          ${Object.entries(PIECE_STYLES)
            .map(([k, v]) => `<button class="chip ${p.pieceStyle === k ? 'active' : ''}" data-pstyle="${k}">${v}</button>`)
            .join('')}
        </div>
        <div class="row">
          <button class="btn btn-outline btn-sm" id="set-coords">Coordinates: ${p.showCoordinates ? 'ON' : 'OFF'}</button>
          <button class="btn btn-outline btn-sm" id="set-sound">Move Sound: ${p.soundEnabled ? 'ON' : 'OFF'}</button>
          <button class="btn btn-outline btn-sm" id="set-timer">Puzzle Timer: ${p.timerEnabled ? 'ON' : 'OFF'}</button>
        </div>
        <div class="row">
          <span>Daily Puzzle Goal: <strong>${p.dailyGoal}</strong></span>
          <button class="btn btn-outline btn-sm" id="set-goal-minus">-2</button>
          <button class="btn btn-outline btn-sm" id="set-goal-plus">+2</button>
        </div>
      </div>

      <div class="card stack">
        <h3>Optional Cloud Sync &amp; AI Key (Browser-Local)</h3>
        <p class="section-sub">Keys stay strictly in your phone browser's localStorage and are never baked into app source files.</p>
        <label class="stat-label">Firebase Web Config JSON (Optional for Cloud Sync)</label>
        <textarea id="set-fb-json" class="textarea mono" placeholder='{"apiKey":"...","authDomain":"gen-lang-client-0435220198.firebaseapp.com","projectId":"gen-lang-client-0435220198","appId":"..."}'>${savedFb ? esc(JSON.stringify(savedFb)) : ''}</textarea>
        <label class="stat-label">Gemini API Key (Optional for Cloud AI Explanations)</label>
        <input id="set-gem-key" class="input mono" type="password" placeholder="Paste Gemini API key..." value="${esc(savedGemini)}" />
        <div class="row">
          <button class="btn btn-primary btn-sm" id="set-save-integrations">Save Integration Settings</button>
          <button class="btn btn-outline btn-sm" id="set-export-pgn">Export Study PGN</button>
        </div>
      </div>

      <div class="card row-between">
        <div>
          <strong>${esc(sessionUser?.email || p.displayName)}</strong>
          <div class="section-sub">${sessionUser?.mode === 'firebase' ? 'Signed in via Firebase Auth' : 'Local Encrypted Browser Account'}</div>
        </div>
        <button class="btn btn-danger btn-sm" id="set-signout">Sign Out</button>
      </div>
    </div>
  `;

  container.querySelectorAll('[data-theme]').forEach((el) =>
    el.addEventListener('click', () => actions.updateProfile({ boardTheme: el.dataset.theme }))
  );
  container.querySelectorAll('[data-pstyle]').forEach((el) =>
    el.addEventListener('click', () => actions.updateProfile({ pieceStyle: el.dataset.pstyle }))
  );
  container.querySelector('#set-coords')?.addEventListener('click', () =>
    actions.updateProfile({ showCoordinates: !p.showCoordinates })
  );
  container.querySelector('#set-sound')?.addEventListener('click', () =>
    actions.updateProfile({ soundEnabled: !p.soundEnabled })
  );
  container.querySelector('#set-timer')?.addEventListener('click', () =>
    actions.updateProfile({ timerEnabled: !p.timerEnabled })
  );
  container.querySelector('#set-goal-minus')?.addEventListener('click', () =>
    actions.updateProfile({ dailyGoal: Math.max(2, p.dailyGoal - 2) })
  );
  container.querySelector('#set-goal-plus')?.addEventListener('click', () =>
    actions.updateProfile({ dailyGoal: Math.min(50, p.dailyGoal + 2) })
  );
  container.querySelector('#set-save-integrations')?.addEventListener('click', () => {
    const fbRaw = container.querySelector('#set-fb-json')?.value || '';
    const gemRaw = container.querySelector('#set-gem-key')?.value || '';
    actions.saveIntegrations(fbRaw, gemRaw);
  });
  container.querySelector('#set-export-pgn')?.addEventListener('click', () => {
    const pgn = data.puzzles.map((z) => exportPgn(z.solutionMoves, z.fen, { event: z.bookTitle })).join('\n\n');
    navigator.clipboard?.writeText(pgn).catch(() => {});
    actions.toast('All puzzle solutions exported to clipboard as PGN!');
  });
  container.querySelector('#set-signout')?.addEventListener('click', () => actions.signOut());
}
