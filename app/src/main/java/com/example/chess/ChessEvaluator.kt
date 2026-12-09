package com.example.chess

import kotlin.math.max
import kotlin.math.min

data class CandidateLine(
    val move: ChessMove,
    val san: String,
    val scoreCp: Int, // Positive = White advantage, Negative = Black advantage
    val mateIn: Int? = null,
    val pvSan: List<String>,
)

data class EngineAnalysisResult(
    val evalCp: Int,
    val evalLabel: String,
    val bestMoveSan: String,
    val bestMoveUci: String,
    val candidates: List<CandidateLine>,
    val openingName: String,
    val moveQualityHint: String,
    val suggestedImprovement: String,
)

object ChessEvaluator {

    private val pawnTable = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        5, 10, 10, -20, -20, 10, 10, 5,
        5, -5, -10, 0, 0, -10, -5, 5,
        0, 0, 0, 20, 20, 0, 0, 0,
        5, 5, 10, 25, 25, 10, 5, 5,
        10, 10, 20, 30, 30, 20, 10, 10,
        50, 50, 50, 50, 50, 50, 50, 50,
        0, 0, 0, 0, 0, 0, 0, 0,
    )

    private val knightTable = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 5, 5, 0, -20, -40,
        -30, 5, 10, 15, 15, 10, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30,
        -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 10, 15, 15, 10, 0, -30,
        -40, -20, 0, 0, 0, 0, -20, -40,
        -50, -40, -30, -30, -30, -30, -40, -50,
    )

    private val bishopTable = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 5, 0, 0, 0, 0, 5, -10,
        -10, 10, 10, 10, 10, 10, 10, -10,
        -10, 0, 10, 10, 10, 10, 0, -10,
        -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 5, 10, 10, 5, 0, -10,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -20, -10, -10, -10, -10, -10, -10, -20,
    )

    private val kingMidTable = intArrayOf(
        20, 30, 10, 0, 0, 10, 30, 20,
        20, 20, 0, 0, 0, 0, 20, 20,
        -10, -20, -20, -20, -20, -20, -20, -10,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
    )

    fun evaluateStaticCp(board: ChessBoard): Int {
        var score = 0
        for (rank in 0..7) {
            for (file in 0..7) {
                val p = board.get(file, rank) ?: continue
                val tableIndex = if (p.color == PieceColor.WHITE) rank * 8 + file else (7 - rank) * 8 + file
                val positional = when (p.type) {
                    PieceType.PAWN -> pawnTable[tableIndex]
                    PieceType.KNIGHT -> knightTable[tableIndex]
                    PieceType.BISHOP -> bishopTable[tableIndex]
                    PieceType.ROOK -> if (rank == 6 || rank == 1) 15 else 0
                    PieceType.QUEEN -> 0
                    PieceType.KING -> kingMidTable[tableIndex]
                }
                val total = p.type.materialValue + positional
                score += if (p.color == PieceColor.WHITE) total else -total
            }
        }
        return score
    }

    private fun orderMoves(board: ChessBoard, moves: List<ChessMove>): List<ChessMove> =
        moves.sortedByDescending { move ->
            val captured = board.get(move.to)?.type?.materialValue ?: 0
            val promo = move.promotion?.materialValue ?: 0
            val centerBonus = if (move.to.file in 2..5 && move.to.rank in 2..5) 20 else 0
            captured * 10 + promo + centerBonus
        }

    private fun alphaBeta(
        board: ChessBoard,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
    ): Int {
        val moves = ChessEngine.legalMoves(board)
        if (moves.isEmpty()) {
            return if (ChessEngine.isInCheck(board)) {
                if (board.sideToMove == PieceColor.WHITE) -19000 - depth * 10 else 19000 + depth * 10
            } else 0
        }
        if (depth <= 0) return evaluateStaticCp(board)

        var alpha = alphaInit
        var beta = betaInit
        val ordered = orderMoves(board, moves).take(22)

        return if (board.sideToMove == PieceColor.WHITE) {
            var best = -100_000
            for (move in ordered) {
                val next = ChessEngine.applyMoveUnchecked(board, move)
                val v = alphaBeta(next, depth - 1, alpha, beta)
                best = max(best, v)
                alpha = max(alpha, best)
                if (beta <= alpha) break
            }
            best
        } else {
            var best = 100_000
            for (move in ordered) {
                val next = ChessEngine.applyMoveUnchecked(board, move)
                val v = alphaBeta(next, depth - 1, alpha, beta)
                best = min(best, v)
                beta = min(beta, best)
                if (beta <= alpha) break
            }
            best
        }
    }

    fun analyzePosition(board: ChessBoard, depth: Int = 2): EngineAnalysisResult {
        val legal = orderMoves(board, ChessEngine.legalMoves(board))
        if (legal.isEmpty()) {
            val checkmate = ChessEngine.isInCheck(board)
            val cp = if (checkmate) (if (board.sideToMove == PieceColor.WHITE) -20000 else 20000) else 0
            val label = if (checkmate) "Mate" else "0.0"
            return EngineAnalysisResult(
                evalCp = cp,
                evalLabel = label,
                bestMoveSan = "-",
                bestMoveUci = "-",
                candidates = emptyList(),
                openingName = identifyOpening(board),
                moveQualityHint = if (checkmate) "Checkmate on board" else "Stalemate",
                suggestedImprovement = "Game reached a terminal position.",
            )
        }

        val scored = legal.take(18).map { move ->
            val next = ChessEngine.applyMoveUnchecked(board, move)
            val score = alphaBeta(next, depth - 1, -100_000, 100_000)
            val san = ChessEngine.moveToSan(board, move)
            val pv = buildPv(board, move, maxPlies = 4)
            val mateIn = if (kotlin.math.abs(score) > 18000) 1 else null
            CandidateLine(move = move, san = san, scoreCp = score, mateIn = mateIn, pvSan = pv)
        }.sortedBy { line ->
            if (board.sideToMove == PieceColor.WHITE) -line.scoreCp else line.scoreCp
        }

        val top3 = scored.take(3)
        val best = top3.first()
        val label = formatEval(best.scoreCp, best.mateIn)
        val spread = if (top3.size >= 2) kotlin.math.abs(best.scoreCp - top3[1].scoreCp) else 0
        val qualityHint = when {
            best.mateIn != null -> "Forced Mate Threat"
            spread >= 180 -> "Critical Winning Move"
            spread >= 70 -> "Clear Best Continuation"
            else -> "Balanced / Multiple Sound Plans"
        }

        val improvement = buildSuggestion(board, best)

        return EngineAnalysisResult(
            evalCp = best.scoreCp,
            evalLabel = label,
            bestMoveSan = best.san,
            bestMoveUci = best.move.toUci(),
            candidates = top3,
            openingName = identifyOpening(board),
            moveQualityHint = qualityHint,
            suggestedImprovement = improvement,
        )
    }

    private fun buildPv(start: ChessBoard, firstMove: ChessMove, maxPlies: Int): List<String> {
        val pv = mutableListOf<String>()
        var current = start
        var move: ChessMove? = firstMove
        repeat(maxPlies) {
            val m = move ?: return pv
            pv.add(ChessEngine.moveToSan(current, m))
            current = ChessEngine.applyMoveUnchecked(current, m)
            val nextLegal = orderMoves(current, ChessEngine.legalMoves(current))
            if (nextLegal.isEmpty()) return pv
            move = nextLegal.maxByOrNull { cand ->
                val after = ChessEngine.applyMoveUnchecked(current, cand)
                val staticVal = evaluateStaticCp(after)
                if (current.sideToMove == PieceColor.WHITE) staticVal else -staticVal
            }
        }
        return pv
    }

    fun formatEval(cp: Int, mateIn: Int? = null): String {
        if (mateIn != null) return if (cp >= 0) "+M$mateIn" else "-M$mateIn"
        val pawns = cp / 100.0
        val prefix = if (cp > 0) "+" else ""
        return "$prefix${"%.2f".format(pawns)}"
    }

    fun classifyMoveDelta(deltaCpLoss: Int): Pair<String, Long> = when {
        deltaCpLoss <= 10 -> "Best" to 0xFFA3E635
        deltaCpLoss <= 35 -> "Good" to 0xFF22C55E
        deltaCpLoss <= 90 -> "Inaccuracy" to 0xFF38BDF8
        deltaCpLoss <= 200 -> "Mistake" to 0xFFF59E0B
        else -> "Blunder" to 0xFFEF4444
    }

    fun identifyOpening(board: ChessBoard): String {
        val fenPrefix = board.toFen().substringBefore(" ")
        return when {
            fenPrefix == "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR" -> "Starting Position (ECO A00)"
            fenPrefix.startsWith("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP") -> "King's Pawn Opening (ECO B00)"
            fenPrefix.contains("2n5/1B2p3/4P3") || fenPrefix.contains("1B2p3/4P3") -> "Ruy Lopez (ECO C60)"
            fenPrefix.contains("2b1p3/2B1P3") -> "Italian Game: Giuoco Piano (ECO C50)"
            fenPrefix.contains("2pp4/4P3") || fenPrefix.contains("pp1ppppp/2n5") -> "Sicilian Defense (ECO B20)"
            fenPrefix.contains("3p4/2PP4") -> "Queen's Gambit (ECO D06)"
            board.pieces.count { it != null } <= 10 -> "Endgame Study Phase"
            else -> "Middlegame Tactical / Positional Structure"
        }
    }

    private fun buildSuggestion(board: ChessBoard, best: CandidateLine): String {
        val targetPiece = board.get(best.move.to)
        val moved = board.get(best.move.from)
        return when {
            best.mateIn != null -> "Immediate mating net detected starting with ${best.san}."
            targetPiece != null -> "Capture with ${best.san} wins material or removes a key defender."
            moved?.type == PieceType.ROOK && best.move.to.file in 3..4 -> "Centralize the rook via ${best.san} to seize open file control."
            moved?.type == PieceType.KING -> "Activate or safeguard the king with ${best.san}."
            else -> "Engine favors ${best.san} (${formatEval(best.scoreCp)}) for superior piece coordination."
        }
    }
}
