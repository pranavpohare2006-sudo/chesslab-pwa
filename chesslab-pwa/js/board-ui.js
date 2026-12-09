import { algToSq, isKingInCheck, legalMovesFrom, sqToAlg } from './chess-engine.js';
import { BOARD_THEMES, pieceSvgMarkup } from './pieces-svg.js';

export function renderInteractiveBoard(container, opts) {
  const {
    board,
    flipped = false,
    boardTheme = 'OBSIDIAN',
    pieceStyle = 'STAUNTON',
    showCoordinates = true,
    lastMove = null,
    hintSquare = null,
    interactive = true,
    onMove = null,
    onSquareTapOverride = null,
  } = opts;

  const theme = BOARD_THEMES[boardTheme] || BOARD_THEMES.OBSIDIAN;
  let selectedSq = null;
  let legalTargets = [];
  let pendingPromo = null;

  container.innerHTML = '';
  const wrap = document.createElement('div');
  wrap.className = 'board-wrap';
  const grid = document.createElement('div');
  grid.className = 'board-grid';
  wrap.appendChild(grid);
  container.appendChild(wrap);

  function squareAtClientPoint(x, y) {
    const rect = grid.getBoundingClientRect();
    if (x < rect.left || x > rect.right || y < rect.top || y > rect.bottom) return null;
    const col = Math.floor(((x - rect.left) / rect.width) * 8);
    const row = Math.floor(((y - rect.top) / rect.height) * 8);
    const r = flipped ? 7 - row : row;
    const f = flipped ? 7 - col : col;
    if (r < 0 || r > 7 || f < 0 || f > 7) return null;
    return { r, f };
  }

  function tryCompleteMove(from, to) {
    const candidates = legalTargets.filter((m) => m.to.r === to.r && m.to.f === to.f);
    if (candidates.length === 0) return false;
    if (candidates.length > 1 && candidates.some((m) => m.promo)) {
      pendingPromo = { from, to, candidates };
      draw();
      return true;
    }
    selectedSq = null;
    legalTargets = [];
    onMove?.(candidates[0]);
    return true;
  }

  function draw() {
    grid.innerHTML = '';
    const checkTurn = isKingInCheck(board, board.turn);

    for (let row = 0; row < 8; row++) {
      for (let col = 0; col < 8; col++) {
        const r = flipped ? 7 - row : row;
        const f = flipped ? 7 - col : col;
        const isLight = (r + f) % 2 === 0;
        const sqEl = document.createElement('div');
        sqEl.className = 'sq';
        sqEl.style.background = isLight ? theme.light : theme.dark;

        const piece = board.grid[r][f];
        const isSelected = selectedSq && selectedSq.r === r && selectedSq.f === f;
        const isLast =
          lastMove &&
          ((lastMove.from.r === r && lastMove.from.f === f) || (lastMove.to.r === r && lastMove.to.f === f));
        const isHint = hintSquare && hintSquare.r === r && hintSquare.f === f;
        const isKingCheckSq = checkTurn && piece && piece.t === 'K' && piece.c === board.turn;

        if (isSelected) sqEl.classList.add('selected');
        else if (isLast) sqEl.classList.add('last-move');
        if (isHint) sqEl.classList.add('hint');
        if (isKingCheckSq) sqEl.classList.add('in-check');

        if (showCoordinates && row === 7) {
          const fl = document.createElement('span');
          fl.className = 'sq-coord-file';
          fl.style.color = isLight ? theme.dark : theme.light;
          fl.textContent = 'abcdefgh'[f];
          sqEl.appendChild(fl);
        }
        if (showCoordinates && col === 0) {
          const rk = document.createElement('span');
          rk.className = 'sq-coord-rank';
          rk.style.color = isLight ? theme.dark : theme.light;
          rk.textContent = String(8 - r);
          sqEl.appendChild(rk);
        }

        if (piece) {
          sqEl.insertAdjacentHTML('beforeend', pieceSvgMarkup(piece, pieceStyle));
        }

        const isLegalDest = legalTargets.some((m) => m.to.r === r && m.to.f === f);
        if (isLegalDest) {
          const dot = document.createElement('div');
          dot.className = piece ? 'legal-ring' : 'legal-dot';
          sqEl.appendChild(dot);
        }

        sqEl.addEventListener('pointerdown', (ev) => {
          if (onSquareTapOverride) {
            onSquareTapOverride({ r, f });
            return;
          }
          if (!interactive || !onMove) return;

          if (selectedSq && legalTargets.some((m) => m.to.r === r && m.to.f === f)) {
            tryCompleteMove(selectedSq, { r, f });
            return;
          }

          if (piece && piece.c === board.turn) {
            selectedSq = { r, f };
            legalTargets = legalMovesFrom(board, selectedSq);
            draw();

            // Support touch/mouse drag-and-drop cleanly
            const startX = ev.clientX;
            const startY = ev.clientY;
            let dragging = false;
            let ghost = null;

            const onMovePtr = (mv) => {
              const dist = Math.hypot(mv.clientX - startX, mv.clientY - startY);
              if (dist > 8 && !dragging) {
                dragging = true;
                ghost = document.createElement('div');
                ghost.className = 'drag-ghost';
                ghost.innerHTML = pieceSvgMarkup(piece, pieceStyle);
                document.body.appendChild(ghost);
              }
              if (ghost) {
                ghost.style.left = `${mv.clientX}px`;
                ghost.style.top = `${mv.clientY}px`;
              }
            };

            const onUpPtr = (up) => {
              window.removeEventListener('pointermove', onMovePtr);
              window.removeEventListener('pointerup', onUpPtr);
              if (ghost) {
                ghost.remove();
                ghost = null;
              }
              if (dragging) {
                const dropSq = squareAtClientPoint(up.clientX, up.clientY);
                if (dropSq && (dropSq.r !== selectedSq.r || dropSq.f !== selectedSq.f)) {
                  tryCompleteMove(selectedSq, dropSq);
                }
              }
            };

            window.addEventListener('pointermove', onMovePtr);
            window.addEventListener('pointerup', onUpPtr);
          } else {
            selectedSq = null;
            legalTargets = [];
            draw();
          }
        });

        grid.appendChild(sqEl);
      }
    }

    if (pendingPromo) {
      const modal = document.createElement('div');
      modal.className = 'modal-backdrop';
      modal.innerHTML = `
        <div class="modal-card">
          <h3>Choose Promotion Piece</h3>
          <p class="section-sub">Select piece to promote on ${sqToAlg(pendingPromo.to.r, pendingPromo.to.f)}</p>
          <div class="row" style="margin-top:14px; justify-content:space-around;"></div>
        </div>`;
      const rowEl = modal.querySelector('.row');
      ['Q', 'R', 'B', 'N'].forEach((pr) => {
        const btn = document.createElement('button');
        btn.className = 'btn btn-outline';
        btn.style.width = '64px';
        btn.style.height = '64px';
        btn.style.padding = '6px';
        btn.innerHTML = pieceSvgMarkup({ c: board.turn, t: pr }, pieceStyle);
        btn.onclick = () => {
          const hit = pendingPromo.candidates.find((c) => c.promo === pr) || pendingPromo.candidates[0];
          pendingPromo = null;
          selectedSq = null;
          legalTargets = [];
          modal.remove();
          onMove?.(hit);
        };
        rowEl.appendChild(btn);
      });
      modal.onclick = (e) => {
        if (e.target === modal) {
          pendingPromo = null;
          modal.remove();
        }
      };
      document.body.appendChild(modal);
    }
  }

  draw();
}

export function drawWeeklyChart(canvas, values) {
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  const w = canvas.width = canvas.clientWidth * 2 || 600;
  const h = canvas.height = 280;
  ctx.clearRect(0, 0, w, h);

  const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  const maxVal = Math.max(1, ...values);
  const padX = 28;
  const padB = 42;
  const barW = (w - padX * 2) / values.length;

  values.forEach((v, i) => {
    const bh = ((h - padB - 24) * v) / maxVal;
    const x = padX + i * barW + barW * 0.2;
    const y = h - padB - bh;
    const rw = barW * 0.6;

    ctx.fillStyle = v > 0 ? '#A3E635' : '#2C3444';
    ctx.beginPath();
    const ry = Math.min(y, h - padB - 6);
    const rh = Math.max(6, bh);
    if (typeof ctx.roundRect === 'function') {
      ctx.roundRect(x, ry, rw, rh, 8);
    } else {
      ctx.rect(x, ry, rw, rh);
    }
    ctx.fill();

    ctx.fillStyle = '#F4F6FA';
    ctx.font = 'bold 20px sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(String(v), x + rw / 2, Math.max(20, y - 8));

    ctx.fillStyle = '#9CA3AF';
    ctx.font = '18px sans-serif';
    ctx.fillText(days[i % 7], x + rw / 2, h - 14);
  });
}

export function drawLineChart(canvas, points, color = '#A3E635') {
  if (!canvas || !points.length) return;
  const ctx = canvas.getContext('2d');
  const w = canvas.width = canvas.clientWidth * 2 || 600;
  const h = canvas.height = 260;
  ctx.clearRect(0, 0, w, h);

  const minV = Math.min(...points) - 20;
  const maxV = Math.max(...points) + 20;
  const span = Math.max(1, maxV - minV);
  const pad = 28;

  ctx.strokeStyle = '#2C3444';
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(pad, h / 2);
  ctx.lineTo(w - pad, h / 2);
  ctx.stroke();

  ctx.strokeStyle = color;
  ctx.lineWidth = 5;
  ctx.beginPath();
  points.forEach((pt, idx) => {
    const x = pad + (idx / Math.max(1, points.length - 1)) * (w - pad * 2);
    const y = h - pad - ((pt - minV) / span) * (h - pad * 2);
    if (idx === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();

  points.forEach((pt, idx) => {
    const x = pad + (idx / Math.max(1, points.length - 1)) * (w - pad * 2);
    const y = h - pad - ((pt - minV) / span) * (h - pad * 2);
    ctx.fillStyle = color;
    ctx.beginPath();
    ctx.arc(x, y, 7, 0, Math.PI * 2);
    ctx.fill();
  });
}
