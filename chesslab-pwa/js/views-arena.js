import { renderInteractiveBoard, drawLineChart } from './board-ui.js';
import {
  STARTING_FEN,
  analyzePosition,
  applyMoveUnchecked,
  exportPgn,
  moveToSan,
  parseFen,
  parsePgnMoves,
  parseSanOrUci,
  toFen,
  validateFen,
} from './chess-engine.js';
import { esc } from './views-primary.js';

export function renderPuzzleArena(container, state, actions) {
  const { data, puzzleSession, profileFlipped } = state;
  const activePuzzle = data.puzzles.find((p) => p.id === puzzleSession.puzzleId) || data.puzzles[0];
  const board = parseFen(puzzleSession.currentFen || activePuzzle?.fen || STARTING_FEN);
  const solvedDone = puzzleSession.status === 'SOLVED';

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Interactive Puzzle Arena</h2>
          <p class="section-sub">Drag or tap pieces to play legal book solutions. Wrong moves snap back automatically.</p>
        </div>
        ${
          data.profile.timerEnabled
            ? `<span class="pill amber mono">${puzzleSession.elapsedSec}s</span>`
            : `<span class="pill">${activePuzzle?.difficulty || 'TACTIC'}</span>`
        }
      </div>

      <div class="chips">
        ${data.puzzles
          .map(
            (z) => `
            <button class="chip ${z.id === activePuzzle?.id ? 'active' : ''}" data-puz="${esc(z.id)}">
              ${z.solved ? '✓ ' : ''}${esc(z.puzzleNumber)} • ${esc(z.theme)}
            </button>`
          )
          .join('')}
      </div>

      ${
        activePuzzle
          ? `
        <div class="grid-2">
          <div class="card stack">
            <div class="row-between">
              <div>
                <strong>${board.turn === 'w' ? 'White' : 'Black'} to Move</strong>
                <div class="section-sub">${esc(activePuzzle.bookTitle)} • p.${activePuzzle.pageNumber}</div>
              </div>
              <span class="pill ${puzzleSession.status === 'WRONG' ? 'crimson' : solvedDone ? 'emerald' : 'sky'}">
                ${puzzleSession.status === 'WRONG' ? 'Try Again' : solvedDone ? 'Solved!' : `Move ${Math.floor(puzzleSession.stepIndex / 2) + 1}`}
              </span>
            </div>

            <div id="arena-board-mount"></div>

            <div class="row">
              <button class="btn btn-outline btn-sm" id="puz-hint">Hint</button>
              <button class="btn btn-outline btn-sm" id="puz-solution">Solution</button>
              <button class="btn btn-outline btn-sm" id="puz-undo">Undo</button>
              <button class="btn btn-outline btn-sm" id="puz-retry">Retry</button>
              <button class="btn btn-outline btn-sm" id="puz-flip">Flip</button>
              <button class="btn btn-primary btn-sm" id="puz-next">Next Puzzle</button>
            </div>
          </div>

          <div class="card stack">
            <div class="row-between">
              <h3>${esc(activePuzzle.puzzleNumber)} — ${esc(activePuzzle.theme)}</h3>
              <button class="btn btn-outline btn-sm" id="puz-rev">${activePuzzle.savedForRevision ? '★ Saved Revision' : '☆ Save Revision'}</button>
            </div>

            <div class="card-sub">
              <div class="section-sub"><strong>Chapter:</strong> ${esc(activePuzzle.chapter)}</div>
              <div class="section-sub"><strong>Recognition Confidence:</strong> ${activePuzzle.confidence}%</div>
              <div class="section-sub"><strong>Move History:</strong> <span class="mono" style="color:var(--ivory);">${puzzleSession.playedSan.length ? esc(puzzleSession.playedSan.join(' ')) : 'Awaiting move...'}</span></div>
            </div>

            ${
              puzzleSession.feedback
                ? `<div class="card-sub" style="border-color:${solvedDone ? 'var(--emerald)' : puzzleSession.status === 'WRONG' ? 'var(--crimson)' : 'var(--amber)'};">${esc(puzzleSession.feedback)}</div>`
                : ''
            }

            ${
              solvedDone || puzzleSession.showSolution
                ? `<div class="card-sub" style="border-color:rgba(163,230,53,0.45);">
                    <strong style="color:var(--lime);font-size:0.78rem;">BOOK EXPLANATION &amp; LINE</strong>
                    <p class="mono" style="margin-top:4px;color:var(--sky);">Solution: ${esc(activePuzzle.solutionMoves.join(' '))}</p>
                    <p style="margin-top:6px;">${esc(activePuzzle.bookExplanation)}</p>
                  </div>`
                : `<div class="card-sub section-sub">Play the best forcing continuation on the board to unlock the original book explanation.</div>`
            }

            <button class="btn btn-outline" id="puz-to-engine">Analyze Position in Engine</button>
          </div>
        </div>`
          : ''
      }
    </div>
  `;

  if (activePuzzle) {
    renderInteractiveBoard(container.querySelector('#arena-board-mount'), {
      board,
      flipped: activePuzzle.sideToMove === 'b' ? !profileFlipped : profileFlipped,
      boardTheme: data.profile.boardTheme,
      pieceStyle: data.profile.pieceStyle,
      showCoordinates: data.profile.showCoordinates,
      lastMove: puzzleSession.lastMove,
      hintSquare: puzzleSession.hintSquare,
      interactive: !solvedDone,
      onMove: (move) => actions.submitPuzzleMove(move),
    });
  }

  container.querySelectorAll('[data-puz]').forEach((el) =>
    el.addEventListener('click', () => actions.openPuzzle(el.dataset.puz))
  );
  container.querySelector('#puz-hint')?.addEventListener('click', () => actions.hintPuzzle());
  container.querySelector('#puz-solution')?.addEventListener('click', () => actions.revealPuzzleSolution());
  container.querySelector('#puz-undo')?.addEventListener('click', () => actions.undoPuzzleMove());
  container.querySelector('#puz-retry')?.addEventListener('click', () => actions.openPuzzle(activePuzzle?.id));
  container.querySelector('#puz-flip')?.addEventListener('click', () => actions.toggleFlip());
  container.querySelector('#puz-next')?.addEventListener('click', () => actions.nextPuzzle());
  container.querySelector('#puz-rev')?.addEventListener('click', () => actions.togglePuzzleRevision(activePuzzle?.id));
  container.querySelector('#puz-to-engine')?.addEventListener('click', () =>
    actions.openEngineWithFen(puzzleSession.currentFen || activePuzzle?.fen)
  );
}

const STUDY_SCOPES = [
  ['ALL', 'All Puzzles'],
  ['REVISION', 'Saved Revision'],
  ['BOOK', 'By Book'],
  ['OPENING', 'Openings'],
  ['MIDDLEGAME', 'Middlegame'],
  ['ENDGAME', 'Endgames'],
  ['MISTAKES', 'My Mistakes'],
  ['TIMED', 'Timed Drill'],
];

export function renderSmartStudy(container, state, actions) {
  const { data, studyScope } = state;
  const filtered = data.puzzles.filter((z) => {
    if (studyScope === 'REVISION') return z.savedForRevision;
    if (studyScope === 'MISTAKES') return z.incorrectCount > 0;
    if (studyScope === 'ENDGAME') return z.theme.toLowerCase().includes('king') || z.bookTitle.toLowerCase().includes('ending');
    if (studyScope === 'MIDDLEGAME') return z.theme.toLowerCase().includes('back rank') || z.theme.toLowerCase().includes('fork');
    return true;
  });

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Smart Study Mode</h2>
          <p class="section-sub">Curated tactical &amp; strategic sessions tailored to your books and mistakes.</p>
        </div>
        <span class="pill">${filtered.length} Matching Exercises</span>
      </div>

      <div class="chips">
        ${STUDY_SCOPES.map(([k, lbl]) => `<button class="chip ${studyScope === k ? 'active' : ''}" data-scope="${k}">${lbl}</button>`).join('')}
      </div>

      <div class="card highlight row-between">
        <div>
          <h3>Start ${STUDY_SCOPES.find(([k]) => k === studyScope)?.[1] || 'Study'} Session</h3>
          <p class="section-sub">${filtered.length ? `First up: ${esc(filtered[0].puzzleNumber)} — ${esc(filtered[0].theme)}` : 'No puzzles match this filter yet.'}</p>
        </div>
        <button class="btn btn-primary" id="ss-launch" ${filtered.length ? '' : 'disabled'}>Launch Session</button>
      </div>

      <div class="stack">
        ${filtered
          .map(
            (z) => `
            <div class="card row-between">
              <div>
                <div class="row">
                  <span class="pill">${esc(z.difficulty)}</span>
                  ${z.incorrectCount > 0 ? `<span class="pill crimson">${z.incorrectCount} misses</span>` : ''}
                  ${z.savedForRevision ? '<span class="pill amber">Revision</span>' : ''}
                </div>
                <h3 style="margin-top:6px;">${esc(z.puzzleNumber)} — ${esc(z.theme)}</h3>
                <p class="section-sub">${esc(z.bookTitle)} • ${esc(z.chapter)} (p.${z.pageNumber})</p>
              </div>
              <button class="btn btn-outline btn-sm ss-play" data-id="${esc(z.id)}">Solve</button>
            </div>`
          )
          .join('')}
      </div>
    </div>
  `;

  container.querySelectorAll('[data-scope]').forEach((el) =>
    el.addEventListener('click', () => actions.setStudyScope(el.dataset.scope))
  );
  container.querySelector('#ss-launch')?.addEventListener('click', () => {
    if (filtered[0]) actions.openPuzzle(filtered[0].id, studyScope === 'TIMED');
  });
  container.querySelectorAll('.ss-play').forEach((el) =>
    el.addEventListener('click', () => actions.openPuzzle(el.dataset.id, studyScope === 'TIMED'))
  );
}

export function renderEngineAnalysis(container, state, actions) {
  const { data, engineState, profileFlipped } = state;
  const board = parseFen(engineState.fen) || parseFen(STARTING_FEN);
  const analysis = analyzePosition(board, 2);
  const clamped = Math.max(-1000, Math.min(1000, analysis.evalCp));
  const whitePct = Math.round(((clamped + 1000) / 2000) * 100);

  container.innerHTML = `
    <div class="stack">
      <div class="section-header">
        <div>
          <h2>Chess Engine Analysis</h2>
          <p class="section-sub">On-device alpha-beta evaluation, top 3 candidate lines, opening detection &amp; PGN export.</p>
        </div>
        <span class="pill mono">${esc(analysis.evalLabel)}</span>
      </div>

      <div class="grid-2">
        <div class="card stack">
          <div class="row-between">
            <span class="pill sky">${esc(analysis.openingName)}</span>
            <span class="pill">${board.turn === 'w' ? 'White to move' : 'Black to move'}</span>
          </div>
          <div class="eval-bar" title="Position Evaluation ${esc(analysis.evalLabel)}">
            <div class="eval-white" style="width:${whitePct}%"></div>
          </div>
          <div id="eng-board-mount"></div>
          <div class="row">
            <button class="btn btn-outline btn-sm" id="eng-undo">Undo</button>
            <button class="btn btn-outline btn-sm" id="eng-reset">Start Pos</button>
            <button class="btn btn-outline btn-sm" id="eng-flip">Flip</button>
            <button class="btn btn-primary btn-sm" id="eng-copy-pgn">Copy PGN</button>
          </div>
        </div>

        <div class="card stack">
          <div class="row-between">
            <h3>Best Move: <span class="mono" style="color:var(--lime);">${esc(analysis.bestMoveSan)}</span></h3>
            <span class="pill emerald">${esc(analysis.moveQualityHint)}</span>
          </div>
          <p class="section-sub">${esc(analysis.suggestedImprovement)}</p>

          <div class="stack">
            ${analysis.candidates
              .map(
                (c, i) => `
                <div class="card-sub row-between">
                  <div>
                    <strong class="mono">#${i + 1} ${esc(c.san)}</strong>
                    <div class="section-sub mono">Line: ${esc(c.pvSan.join(' '))}</div>
                  </div>
                  <button class="btn btn-outline btn-sm eng-play-cand" data-san="${esc(c.san)}">Play</button>
                </div>`
              )
              .join('')}
          </div>

          <div class="stack">
            <label class="stat-label">Evaluation Graph</label>
            <canvas id="eng-eval-chart" class="chart-canvas" style="height:120px;"></canvas>
          </div>

          <div class="stack">
            <label class="stat-label">Load FEN or PGN</label>
            <input id="eng-fen-input" class="input mono" value="${esc(engineState.fen)}" />
            <div class="row">
              <button class="btn btn-outline btn-sm" id="eng-load-fen">Load FEN</button>
              <button class="btn btn-outline btn-sm" id="eng-paste-pgn">Import PGN Text</button>
            </div>
          </div>
        </div>
      </div>
    </div>
  `;

  renderInteractiveBoard(container.querySelector('#eng-board-mount'), {
    board,
    flipped: profileFlipped,
    boardTheme: data.profile.boardTheme,
    pieceStyle: data.profile.pieceStyle,
    showCoordinates: data.profile.showCoordinates,
    lastMove: engineState.lastMove,
    interactive: true,
    onMove: (move) => actions.enginePlayMove(move),
  });

  drawLineChart(
    container.querySelector('#eng-eval-chart'),
    engineState.evalHistory.length ? engineState.evalHistory : [0],
    '#38BDF8'
  );

  container.querySelectorAll('.eng-play-cand').forEach((el) =>
    el.addEventListener('click', () => {
      const m = parseSanOrUci(board, el.dataset.san);
      if (m) actions.enginePlayMove(m);
    })
  );
  container.querySelector('#eng-undo')?.addEventListener('click', () => actions.engineUndo());
  container.querySelector('#eng-reset')?.addEventListener('click', () => actions.openEngineWithFen(STARTING_FEN));
  container.querySelector('#eng-flip')?.addEventListener('click', () => actions.toggleFlip());
  container.querySelector('#eng-copy-pgn')?.addEventListener('click', () => {
    const pgn = exportPgn(engineState.movesSan, engineState.startFen);
    navigator.clipboard?.writeText(pgn).catch(() => {});
    actions.toast('PGN copied to clipboard!');
  });
  container.querySelector('#eng-load-fen')?.addEventListener('click', () => {
    const raw = container.querySelector('#eng-fen-input')?.value || '';
    const v = validateFen(raw);
    if (!v.valid) actions.toast(v.reason);
    else actions.openEngineWithFen(raw);
  });
  container.querySelector('#eng-paste-pgn')?.addEventListener('click', () => {
    const raw = window.prompt('Paste PGN moves (e.g. 1. e4 c5 2. Nf3 d6):', '1. e4 e5 2. Nf3 Nc6 3. Bb5');
    if (!raw) return;
    const res = parsePgnMoves(raw);
    if (!res || res.moves.length === 0) actions.toast('Could not parse legal PGN moves.');
    else actions.loadEnginePgn(res);
  });
}
