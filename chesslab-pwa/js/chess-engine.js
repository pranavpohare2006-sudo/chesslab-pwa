export const STARTING_FEN = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';

const PIECE_VALUES = { P: 100, N: 320, B: 330, R: 500, Q: 900, K: 20000 };
const PIECE_NAMES = { K: 'King', Q: 'Queen', R: 'Rook', B: 'Bishop', N: 'Knight', P: 'Pawn' };

export function sqToAlg(r, f) {
  return 'abcdefgh'[f] + String(8 - r);
}

export function algToSq(alg) {
  if (!alg || alg.length < 2) return null;
  const f = 'abcdefgh'.indexOf(alg[0].toLowerCase());
  const rank = parseInt(alg[1], 10);
  if (f < 0 || Number.isNaN(rank) || rank < 1 || rank > 8) return null;
  return { r: 8 - rank, f };
}

export function cloneBoard(b) {
  return {
    grid: b.grid.map((row) => row.slice()),
    turn: b.turn,
    castling: b.castling,
    ep: b.ep ? { ...b.ep } : null,
    halfmove: b.halfmove,
    fullmove: b.fullmove,
  };
}

export function parseFen(fen) {
  try {
    const parts = String(fen || '').trim().split(/\s+/);
    if (parts.length < 4) return null;
    const rows = parts[0].split('/');
    if (rows.length !== 8) return null;
    const grid = Array.from({ length: 8 }, () => Array(8).fill(null));
    for (let r = 0; r < 8; r++) {
      let f = 0;
      for (const ch of rows[r]) {
        if (ch >= '1' && ch <= '8') {
          f += parseInt(ch, 10);
        } else if ('pnbrqkPNBRQK'.includes(ch)) {
          if (f >= 8) return null;
          grid[r][f] = {
            c: ch === ch.toUpperCase() ? 'w' : 'b',
            t: ch.toUpperCase(),
          };
          f++;
        } else {
          return null;
        }
      }
      if (f !== 8) return null;
    }
    const turn = parts[1] === 'b' ? 'b' : parts[1] === 'w' ? 'w' : null;
    if (!turn) return null;
    const castling = parts[2] || '-';
    const ep = parts[3] === '-' ? null : algToSq(parts[3]);
    const halfmove = parseInt(parts[4] || '0', 10) || 0;
    const fullmove = Math.max(1, parseInt(parts[5] || '1', 10) || 1);
    return { grid, turn, castling, ep, halfmove, fullmove };
  } catch {
    return null;
  }
}

export function validateFen(fen) {
  const board = parseFen(fen);
  if (!board) return { valid: false, reason: 'Invalid FEN syntax (must have 8 ranks and valid pieces).' };
  let wk = 0;
  let bk = 0;
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const p = board.grid[r][f];
      if (!p) continue;
      if (p.t === 'K') {
        if (p.c === 'w') wk++;
        else bk++;
      }
      if (p.t === 'P' && (r === 0 || r === 7)) {
        return { valid: false, reason: 'Pawns cannot be on the 1st or 8th rank.' };
      }
    }
  }
  if (wk !== 1 || bk !== 1) {
    return { valid: false, reason: `Board must have 1 White King and 1 Black King (found W:${wk}, B:${bk}).` };
  }
  const opp = board.turn === 'w' ? 'b' : 'w';
  if (isKingInCheck(board, opp)) {
    return { valid: false, reason: 'Side not to move cannot already be in check.' };
  }
  return { valid: true, board };
}

export function toFen(b) {
  const rows = [];
  for (let r = 0; r < 8; r++) {
    let empty = 0;
    let line = '';
    for (let f = 0; f < 8; f++) {
      const p = b.grid[r][f];
      if (!p) {
        empty++;
      } else {
        if (empty > 0) {
          line += String(empty);
          empty = 0;
        }
        line += p.c === 'w' ? p.t : p.t.toLowerCase();
      }
    }
    if (empty > 0) line += String(empty);
    rows.push(line);
  }
  const epStr = b.ep ? sqToAlg(b.ep.r, b.ep.f) : '-';
  return `${rows.join('/')} ${b.turn} ${b.castling || '-'} ${epStr} ${b.halfmove} ${b.fullmove}`;
}

export function pieceSignature(b) {
  const counts = { wQ: 0, wR: 0, wB: 0, wN: 0, wP: 0, bQ: 0, bR: 0, bB: 0, bN: 0, bP: 0 };
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const p = b.grid[r][f];
      if (p && p.t !== 'K') counts[p.c + p.t]++;
    }
  }
  const fmt = (c) =>
    ['Q', 'R', 'B', 'N', 'P']
      .map((t) => (counts[c + t] > 0 ? `${counts[c + t]}${t}` : ''))
      .filter(Boolean)
      .join('') || 'K';
  return `${fmt('w')}v${fmt('b')}`;
}

export function isSquareAttacked(b, targetR, targetF, byColor) {
  const pawnDir = byColor === 'w' ? 1 : -1;
  const pr = targetR + pawnDir;
  if (pr >= 0 && pr < 8) {
    for (const df of [-1, 1]) {
      const pf = targetF + df;
      if (pf >= 0 && pf < 8) {
        const p = b.grid[pr][pf];
        if (p && p.c === byColor && p.t === 'P') return true;
      }
    }
  }
  const knightSteps = [[-2, -1], [-2, 1], [-1, -2], [-1, 2], [1, -2], [1, 2], [2, -1], [2, 1]];
  for (const [dr, df] of knightSteps) {
    const r = targetR + dr;
    const f = targetF + df;
    if (r >= 0 && r < 8 && f >= 0 && f < 8) {
      const p = b.grid[r][f];
      if (p && p.c === byColor && p.t === 'N') return true;
    }
  }
  for (let dr = -1; dr <= 1; dr++) {
    for (let df = -1; df <= 1; df++) {
      if (dr === 0 && df === 0) continue;
      const r = targetR + dr;
      const f = targetF + df;
      if (r >= 0 && r < 8 && f >= 0 && f < 8) {
        const p = b.grid[r][f];
        if (p && p.c === byColor && p.t === 'K') return true;
      }
    }
  }
  const ortho = [[-1, 0], [1, 0], [0, -1], [0, 1]];
  for (const [dr, df] of ortho) {
    let r = targetR + dr;
    let f = targetF + df;
    while (r >= 0 && r < 8 && f >= 0 && f < 8) {
      const p = b.grid[r][f];
      if (p) {
        if (p.c === byColor && (p.t === 'R' || p.t === 'Q')) return true;
        break;
      }
      r += dr;
      f += df;
    }
  }
  const diag = [[-1, -1], [-1, 1], [1, -1], [1, 1]];
  for (const [dr, df] of diag) {
    let r = targetR + dr;
    let f = targetF + df;
    while (r >= 0 && r < 8 && f >= 0 && f < 8) {
      const p = b.grid[r][f];
      if (p) {
        if (p.c === byColor && (p.t === 'B' || p.t === 'Q')) return true;
        break;
      }
      r += dr;
      f += df;
    }
  }
  return false;
}

export function findKing(b, color) {
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const p = b.grid[r][f];
      if (p && p.c === color && p.t === 'K') return { r, f };
    }
  }
  return null;
}

export function isKingInCheck(b, color = b.turn) {
  const k = findKing(b, color);
  if (!k) return false;
  return isSquareAttacked(b, k.r, k.f, color === 'w' ? 'b' : 'w');
}

function generatePseudoMoves(b) {
  const moves = [];
  const us = b.turn;
  const them = us === 'w' ? 'b' : 'w';
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const p = b.grid[r][f];
      if (!p || p.c !== us) continue;
      if (p.t === 'P') {
        const dir = us === 'w' ? -1 : 1;
        const startRank = us === 'w' ? 6 : 1;
        const promoRank = us === 'w' ? 0 : 7;
        const r1 = r + dir;
        if (r1 >= 0 && r1 < 8 && !b.grid[r1][f]) {
          if (r1 === promoRank) {
            for (const pr of ['Q', 'R', 'B', 'N']) {
              moves.push({ from: { r, f }, to: { r: r1, f }, promo: pr });
            }
          } else {
            moves.push({ from: { r, f }, to: { r: r1, f } });
            const r2 = r + dir * 2;
            if (r === startRank && !b.grid[r2][f]) {
              moves.push({ from: { r, f }, to: { r: r2, f } });
            }
          }
        }
        for (const df of [-1, 1]) {
          const cf = f + df;
          if (cf < 0 || cf >= 8 || r1 < 0 || r1 >= 8) continue;
          const target = b.grid[r1][cf];
          if (target && target.c === them) {
            if (r1 === promoRank) {
              for (const pr of ['Q', 'R', 'B', 'N']) {
                moves.push({ from: { r, f }, to: { r: r1, f: cf }, promo: pr });
              }
            } else {
              moves.push({ from: { r, f }, to: { r: r1, f: cf } });
            }
          } else if (b.ep && b.ep.r === r1 && b.ep.f === cf) {
            moves.push({ from: { r, f }, to: { r: r1, f: cf }, ep: true });
          }
        }
      } else if (p.t === 'N') {
        for (const [dr, df] of [[-2, -1], [-2, 1], [-1, -2], [-1, 2], [1, -2], [1, 2], [2, -1], [2, 1]]) {
          const nr = r + dr;
          const nf = f + df;
          if (nr >= 0 && nr < 8 && nf >= 0 && nf < 8) {
            const t = b.grid[nr][nf];
            if (!t || t.c === them) moves.push({ from: { r, f }, to: { r: nr, f: nf } });
          }
        }
      } else if (p.t === 'B' || p.t === 'R' || p.t === 'Q') {
        const dirs = [];
        if (p.t !== 'R') dirs.push([-1, -1], [-1, 1], [1, -1], [1, 1]);
        if (p.t !== 'B') dirs.push([-1, 0], [1, 0], [0, -1], [0, 1]);
        for (const [dr, df] of dirs) {
          let nr = r + dr;
          let nf = f + df;
          while (nr >= 0 && nr < 8 && nf >= 0 && nf < 8) {
            const t = b.grid[nr][nf];
            if (!t) {
              moves.push({ from: { r, f }, to: { r: nr, f: nf } });
            } else {
              if (t.c === them) moves.push({ from: { r, f }, to: { r: nr, f: nf } });
              break;
            }
            nr += dr;
            nf += df;
          }
        }
      } else if (p.t === 'K') {
        for (let dr = -1; dr <= 1; dr++) {
          for (let df = -1; df <= 1; df++) {
            if (dr === 0 && df === 0) continue;
            const nr = r + dr;
            const nf = f + df;
            if (nr >= 0 && nr < 8 && nf >= 0 && nf < 8) {
              const t = b.grid[nr][nf];
              if (!t || t.c === them) moves.push({ from: { r, f }, to: { r: nr, f: nf } });
            }
          }
        }
        const homeRank = us === 'w' ? 7 : 0;
        if (r === homeRank && f === 4 && !isKingInCheck(b, us)) {
          const ks = us === 'w' ? 'K' : 'k';
          const qs = us === 'w' ? 'Q' : 'q';
          if (
            b.castling.includes(ks) &&
            !b.grid[homeRank][5] &&
            !b.grid[homeRank][6] &&
            b.grid[homeRank][7]?.t === 'R' &&
            b.grid[homeRank][7]?.c === us &&
            !isSquareAttacked(b, homeRank, 5, them) &&
            !isSquareAttacked(b, homeRank, 6, them)
          ) {
            moves.push({ from: { r, f }, to: { r: homeRank, f: 6 }, castle: 'K' });
          }
          if (
            b.castling.includes(qs) &&
            !b.grid[homeRank][3] &&
            !b.grid[homeRank][2] &&
            !b.grid[homeRank][1] &&
            b.grid[homeRank][0]?.t === 'R' &&
            b.grid[homeRank][0]?.c === us &&
            !isSquareAttacked(b, homeRank, 3, them) &&
            !isSquareAttacked(b, homeRank, 2, them)
          ) {
            moves.push({ from: { r, f }, to: { r: homeRank, f: 2 }, castle: 'Q' });
          }
        }
      }
    }
  }
  return moves;
}

export function applyMoveUnchecked(b, move) {
  const next = cloneBoard(b);
  const us = b.turn;
  const piece = next.grid[move.from.r][move.from.f];
  const captured = next.grid[move.to.r][move.to.f];
  next.grid[move.from.r][move.from.f] = null;

  if (move.ep) {
    const capR = us === 'w' ? move.to.r + 1 : move.to.r - 1;
    next.grid[capR][move.to.f] = null;
  }

  if (move.castle === 'K') {
    next.grid[move.to.r][5] = next.grid[move.to.r][7];
    next.grid[move.to.r][7] = null;
  } else if (move.castle === 'Q') {
    next.grid[move.to.r][3] = next.grid[move.to.r][0];
    next.grid[move.to.r][0] = null;
  }

  next.grid[move.to.r][move.to.f] = move.promo ? { c: us, t: move.promo } : piece;

  let castling = next.castling === '-' ? '' : next.castling;
  if (piece.t === 'K') {
    castling = castling.replace(us === 'w' ? /[KQ]/g : /[kq]/g, '');
  }
  if (piece.t === 'R') {
    if (us === 'w' && move.from.r === 7 && move.from.f === 7) castling = castling.replace('K', '');
    if (us === 'w' && move.from.r === 7 && move.from.f === 0) castling = castling.replace('Q', '');
    if (us === 'b' && move.from.r === 0 && move.from.f === 7) castling = castling.replace('k', '');
    if (us === 'b' && move.from.r === 0 && move.from.f === 0) castling = castling.replace('q', '');
  }
  if (move.to.r === 7 && move.to.f === 7) castling = castling.replace('K', '');
  if (move.to.r === 7 && move.to.f === 0) castling = castling.replace('Q', '');
  if (move.to.r === 0 && move.to.f === 7) castling = castling.replace('k', '');
  if (move.to.r === 0 && move.to.f === 0) castling = castling.replace('q', '');
  next.castling = castling || '-';

  if (piece.t === 'P' && Math.abs(move.to.r - move.from.r) === 2) {
    next.ep = { r: (move.to.r + move.from.r) / 2, f: move.from.f };
  } else {
    next.ep = null;
  }

  next.halfmove = piece.t === 'P' || captured || move.ep ? 0 : b.halfmove + 1;
  next.turn = us === 'w' ? 'b' : 'w';
  if (us === 'b') next.fullmove = b.fullmove + 1;
  return next;
}

export function legalMoves(b) {
  const us = b.turn;
  return generatePseudoMoves(b).filter((m) => {
    const after = applyMoveUnchecked(b, m);
    return !isKingInCheck(after, us);
  });
}

export function legalMovesFrom(b, from) {
  return legalMoves(b).filter((m) => m.from.r === from.r && m.from.f === from.f);
}

export function applyMove(b, move) {
  const match = legalMoves(b).find(
    (m) =>
      m.from.r === move.from.r &&
      m.from.f === move.from.f &&
      m.to.r === move.to.r &&
      m.to.f === move.to.f &&
      (m.promo || null) === (move.promo || null)
  );
  return match ? applyMoveUnchecked(b, match) : null;
}

export function gameStatus(b) {
  const moves = legalMoves(b);
  if (moves.length === 0) {
    return isKingInCheck(b, b.turn) ? 'CHECKMATE' : 'STALEMATE';
  }
  return isKingInCheck(b, b.turn) ? 'CHECK' : 'ONGOING';
}

export function moveToSan(b, move) {
  const piece = b.grid[move.from.r][move.from.f];
  if (!piece) return `${sqToAlg(move.from.r, move.from.f)}${sqToAlg(move.to.r, move.to.f)}`;
  const target = b.grid[move.to.r][move.to.f];
  const isCapture = Boolean(target) || Boolean(move.ep);

  let base;
  if (move.castle === 'K') {
    base = 'O-O';
  } else if (move.castle === 'Q') {
    base = 'O-O-O';
  } else if (piece.t === 'P') {
    const cap = isCapture ? `${'abcdefgh'[move.from.f]}x` : '';
    const promo = move.promo ? `=${move.promo}` : '';
    base = `${cap}${sqToAlg(move.to.r, move.to.f)}${promo}`;
  } else {
    const others = legalMoves(b).filter(
      (m) =>
        m.to.r === move.to.r &&
        m.to.f === move.to.f &&
        (m.from.r !== move.from.r || m.from.f !== move.from.f) &&
        b.grid[m.from.r][m.from.f]?.t === piece.t
    );
    let disambig = '';
    if (others.length > 0) {
      const sameFile = others.some((o) => o.from.f === move.from.f);
      const sameRank = others.some((o) => o.from.r === move.from.r);
      if (!sameFile) disambig = 'abcdefgh'[move.from.f];
      else if (!sameRank) disambig = String(8 - move.from.r);
      else disambig = sqToAlg(move.from.r, move.from.f);
    }
    base = `${piece.t}${disambig}${isCapture ? 'x' : ''}${sqToAlg(move.to.r, move.to.f)}`;
  }

  const after = applyMoveUnchecked(b, move);
  const st = gameStatus(after);
  if (st === 'CHECKMATE') return `${base}#`;
  if (st === 'CHECK') return `${base}+`;
  return base;
}

export function parseSanOrUci(b, token) {
  const clean = String(token || '').trim().replace(/[+#!?]+/g, '');
  if (!clean) return null;
  const moves = legalMoves(b);

  if (clean === 'O-O' || clean === '0-0') {
    return moves.find((m) => m.castle === 'K') || null;
  }
  if (clean === 'O-O-O' || clean === '0-0-0') {
    return moves.find((m) => m.castle === 'Q') || null;
  }

  if (/^[a-h][1-8][a-h][1-8][qrbn]?$/i.test(clean)) {
    const f = algToSq(clean.slice(0, 2));
    const t = algToSq(clean.slice(2, 4));
    const pr = clean.length === 5 ? clean[4].toUpperCase() : null;
    const hit = moves.find(
      (m) => m.from.r === f.r && m.from.f === f.f && m.to.r === t.r && m.to.f === t.f && (!pr || m.promo === pr)
    );
    if (hit) return hit;
  }

  for (const m of moves) {
    const san = moveToSan(b, m).replace(/[+#!?]+/g, '');
    if (san === clean) return m;
  }
  return null;
}

export function parsePgnMoves(pgn, startFen = STARTING_FEN) {
  let b = parseFen(startFen);
  if (!b) return null;
  const stripped = String(pgn || '')
    .replace(/\[[^\]]*\]/g, ' ')
    .replace(/\{[^}]*\}/g, ' ');
  const tokens = stripped
    .split(/\s+/)
    .map((t) => t.trim())
    .filter((t) => t && !/^\d+\.+$/.test(t) && !['1-0', '0-1', '1/2-1/2', '*'].includes(t));
  const played = [];
  for (const tok of tokens) {
    const m = parseSanOrUci(b, tok);
    if (!m) break;
    played.push(moveToSan(b, m));
    b = applyMoveUnchecked(b, m);
  }
  return { board: b, moves: played };
}

export function exportPgn(movesSan, startFen = STARTING_FEN, meta = {}) {
  const headers = [
    `[Event "${meta.event || 'ChessLab 2.0 Study'}"]`,
    `[Site "ChessLab 2.0"]`,
    `[White "${meta.white || 'Scholar'}"]`,
    `[Black "${meta.black || 'Book Line'}"]`,
  ];
  if (startFen && startFen !== STARTING_FEN) {
    headers.push(`[SetUp "1"]`);
    headers.push(`[FEN "${startFen}"]`);
  }
  const pairs = [];
  for (let i = 0; i < movesSan.length; i += 2) {
    const n = Math.floor(i / 2) + 1;
    pairs.push(movesSan[i + 1] ? `${n}. ${movesSan[i]} ${movesSan[i + 1]}` : `${n}. ${movesSan[i]}`);
  }
  return `${headers.join('\n')}\n\n${pairs.join(' ')} *`;
}

// Local Alpha-Beta Tactical Evaluator
export function evaluateStaticCp(b) {
  let score = 0;
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const p = b.grid[r][f];
      if (!p) continue;
      let val = PIECE_VALUES[p.t] || 0;
      const centerBonus = (3.5 - Math.abs(3.5 - r)) * 6 + (3.5 - Math.abs(3.5 - f)) * 6;
      if (p.t !== 'K') val += Math.round(centerBonus);
      if (p.t === 'P') {
        val += (p.c === 'w' ? 6 - r : r - 1) * 10;
      }
      score += p.c === 'w' ? val : -val;
    }
  }
  return score;
}

function alphabeta(b, depth, alpha, beta, maximizing) {
  const moves = legalMoves(b);
  if (moves.length === 0) {
    if (isKingInCheck(b, b.turn)) {
      return maximizing ? -18000 - depth * 50 : 18000 + depth * 50;
    }
    return 0;
  }
  if (depth === 0) return evaluateStaticCp(b);

  // Order captures first for speed
  moves.sort((a, c) => (b.grid[c.to.r][c.to.f] ? 1 : 0) - (b.grid[a.to.r][a.to.f] ? 1 : 0));

  if (maximizing) {
    let best = -999999;
    for (const m of moves) {
      const next = applyMoveUnchecked(b, m);
      const val = alphabeta(next, depth - 1, alpha, beta, false);
      if (val > best) best = val;
      if (best > alpha) alpha = best;
      if (beta <= alpha) break;
    }
    return best;
  } else {
    let best = 999999;
    for (const m of moves) {
      const next = applyMoveUnchecked(b, m);
      const val = alphabeta(next, depth - 1, alpha, beta, true);
      if (val < best) best = val;
      if (best < beta) beta = best;
      if (beta <= alpha) break;
    }
    return best;
  }
}

export function identifyOpening(b) {
  const fenPart = toFen(b).split(' ')[0];
  if (fenPart === STARTING_FEN.split(' ')[0]) return 'Starting Position (Standard Chess)';
  const e4 = b.grid[4][4]?.t === 'P' && b.grid[4][4]?.c === 'w';
  const d4 = b.grid[4][3]?.t === 'P' && b.grid[4][3]?.c === 'w';
  const c5 = b.grid[3][2]?.t === 'P' && b.grid[3][2]?.c === 'b';
  const e5 = b.grid[3][4]?.t === 'P' && b.grid[3][4]?.c === 'b';
  const e6 = b.grid[2][4]?.t === 'P' && b.grid[2][4]?.c === 'b';
  if (e4 && c5) return 'Sicilian Defense (B20-B99)';
  if (e4 && e5) return 'Open Game / King\'s Pawn (C20-C99)';
  if (e4 && e6) return 'French Defense (C00-C19)';
  if (d4) return 'Queen\'s Pawn / Closed Game (D00-E99)';
  let pieceCount = 0;
  for (let r = 0; r < 8; r++) for (let f = 0; f < 8; f++) if (b.grid[r][f]) pieceCount++;
  if (pieceCount <= 10) return 'Endgame Study Position';
  return 'Middlegame Tactical Position';
}

export function formatEval(cp) {
  if (Math.abs(cp) >= 15000) {
    return cp > 0 ? '#+' : '#-';
  }
  const pawns = (cp / 100).toFixed(2);
  return cp >= 0 ? `+${pawns}` : pawns;
}

export function analyzePosition(b, depth = 2) {
  const moves = legalMoves(b);
  if (moves.length === 0) {
    const check = isKingInCheck(b, b.turn);
    return {
      evalCp: check ? (b.turn === 'w' ? -18000 : 18000) : 0,
      evalLabel: check ? (b.turn === 'w' ? '0-1' : '1-0') : '0.00',
      bestMoveSan: '-',
      openingName: identifyOpening(b),
      moveQualityHint: check ? 'Checkmate' : 'Stalemate',
      suggestedImprovement: check ? 'Game decided by checkmate.' : 'Position is drawn by stalemate.',
      candidates: [],
    };
  }

  const maxRoot = b.turn === 'w';
  const scored = moves.map((m) => {
    const after = applyMoveUnchecked(b, m);
    const cp = alphabeta(after, Math.max(0, depth - 1), -999999, 999999, !maxRoot);
    const san = moveToSan(b, m);

    // Build short 3-ply principal variation
    const pv = [san];
    let cur = after;
    for (let i = 0; i < 2; i++) {
      const replies = legalMoves(cur);
      if (replies.length === 0) break;
      const curMax = cur.turn === 'w';
      let bestReply = replies[0];
      let bestVal = curMax ? -999999 : 999999;
      for (const r of replies.slice(0, 14)) {
        const val = evaluateStaticCp(applyMoveUnchecked(cur, r));
        if ((curMax && val > bestVal) || (!curMax && val < bestVal)) {
          bestVal = val;
          bestReply = r;
        }
      }
      pv.push(moveToSan(cur, bestReply));
      cur = applyMoveUnchecked(cur, bestReply);
    }

    return { move: m, san, scoreCp: cp, pvSan: pv };
  });

  scored.sort((a, c) => (maxRoot ? c.scoreCp - a.scoreCp : a.scoreCp - c.scoreCp));
  const top3 = scored.slice(0, 3);
  const best = top3[0];
  const spread = top3.length > 1 ? Math.abs(best.scoreCp - top3[1].scoreCp) : 0;
  const quality = spread >= 180 ? 'Only Move / Critical' : spread >= 60 ? 'Clear Best' : 'Balanced Options';
  const movingPiece = b.grid[best.move.from.r][best.move.from.f];

  return {
    evalCp: best.scoreCp,
    evalLabel: formatEval(best.scoreCp),
    bestMoveSan: best.san,
    openingName: identifyOpening(b),
    moveQualityHint: quality,
    suggestedImprovement: `Consider ${best.san} (${PIECE_NAMES[movingPiece?.t || 'P']} to ${sqToAlg(best.move.to.r, best.move.to.f)}) to maximize piece activity and tactical pressure.`,
    candidates: top3,
  };
}
