package com.example.chess

import kotlin.math.abs

data class ChessBoard(
    val pieces: List<ChessPiece?>, // 64 squares: index = rank * 8 + file (rank 0 = rank 1, file 0 = a)
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castling: CastlingRights = CastlingRights(),
    val enPassant: Square? = null,
    val halfMoveClock: Int = 0,
    val fullMoveNumber: Int = 1,
) {
    fun get(square: Square): ChessPiece? = if (square.isValid()) pieces[square.rank * 8 + square.file] else null
    fun get(file: Int, rank: Int): ChessPiece? = if (file in 0..7 && rank in 0..7) pieces[rank * 8 + file] else null

    fun withPiece(square: Square, piece: ChessPiece?): ChessBoard {
        val mutable = pieces.toMutableList()
        mutable[square.rank * 8 + square.file] = piece
        return copy(pieces = mutable)
    }

    fun toFen(): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = get(file, rank)
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(p.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(' ').append(sideToMove.fenChar())
        sb.append(' ').append(castling.toFen())
        sb.append(' ').append(enPassant?.toAlgebraic() ?: "-")
        sb.append(' ').append(halfMoveClock)
        sb.append(' ').append(fullMoveNumber)
        return sb.toString()
    }

    fun pieceSignature(): String {
        val counts = mutableMapOf<Char, Int>()
        pieces.filterNotNull().forEach {
            val c = it.toFenChar()
            counts[c] = (counts[c] ?: 0) + 1
        }
        return counts.entries.sortedBy { it.key }.joinToString("") { "${it.key}${it.value}" }
    }

    companion object {
        const val STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun starting(): ChessBoard = ChessEngine.parseFen(STARTING_FEN)!!

        fun empty(): ChessBoard = ChessBoard(
            pieces = List(64) { null },
            sideToMove = PieceColor.WHITE,
            castling = CastlingRights(false, false, false, false),
        )
    }
}

sealed class FenValidationResult {
    data class Valid(val board: ChessBoard) : FenValidationResult()
    data class Invalid(val reason: String) : FenValidationResult()
}

object ChessEngine {

    fun validateFen(fen: String): FenValidationResult {
        val trimmed = fen.trim()
        if (trimmed.isEmpty()) return FenValidationResult.Invalid("FEN string is empty.")
        val parts = trimmed.split(Regex("\\s+"))
        if (parts.isEmpty()) return FenValidationResult.Invalid("Missing board placement.")

        val ranks = parts[0].split('/')
        if (ranks.size != 8) return FenValidationResult.Invalid("FEN must contain 8 ranks separated by '/'.")

        val squares = MutableList<ChessPiece?>(64) { null }
        var whiteKings = 0
        var blackKings = 0

        for (rIdx in 0..7) {
            val rank = 7 - rIdx
            var file = 0
            for (ch in ranks[rIdx]) {
                if (ch.isDigit()) {
                    val skip = ch.digitToInt()
                    if (skip < 1 || skip > 8) return FenValidationResult.Invalid("Invalid empty square digit '$ch'.")
                    file += skip
                } else {
                    val piece = ChessPiece.fromFenChar(ch)
                        ?: return FenValidationResult.Invalid("Unknown piece symbol '$ch'.")
                    if (file > 7) return FenValidationResult.Invalid("Rank ${rank + 1} exceeds 8 squares.")
                    if (piece.type == PieceType.PAWN && (rank == 0 || rank == 7)) {
                        return FenValidationResult.Invalid("Pawns cannot exist on rank 1 or rank 8.")
                    }
                    if (piece.type == PieceType.KING) {
                        if (piece.color == PieceColor.WHITE) whiteKings++ else blackKings++
                    }
                    squares[rank * 8 + file] = piece
                    file++
                }
            }
            if (file != 8) return FenValidationResult.Invalid("Rank ${rank + 1} has $file squares instead of 8.")
        }

        if (whiteKings != 1) return FenValidationResult.Invalid("Board must have exactly 1 White King (found $whiteKings).")
        if (blackKings != 1) return FenValidationResult.Invalid("Board must have exactly 1 Black King (found $blackKings).")

        val side = when (parts.getOrNull(1) ?: "w") {
            "w" -> PieceColor.WHITE
            "b" -> PieceColor.BLACK
            else -> return FenValidationResult.Invalid("Side to move must be 'w' or 'b'.")
        }

        val castling = CastlingRights.fromFen(parts.getOrNull(2) ?: "-")
        val epToken = parts.getOrNull(3) ?: "-"
        val epSquare = if (epToken == "-") null else {
            Square.fromAlgebraic(epToken) ?: return FenValidationResult.Invalid("Invalid en passant square '$epToken'.")
        }
        val halfMove = parts.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val fullMove = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        val board = ChessBoard(squares, side, castling, epSquare, halfMove, fullMove)

        // Opponent king cannot already be in check on the side-to-move's turn
        val opponentKing = findKing(board, side.opposite())
        if (opponentKing != null && isSquareAttacked(board, opponentKing, side)) {
            return FenValidationResult.Invalid("${side.opposite().name.lowercase().replaceFirstChar { it.uppercase() }} King cannot already be in check.")
        }

        return FenValidationResult.Valid(board)
    }

    fun parseFen(fen: String): ChessBoard? = when (val res = validateFen(fen)) {
        is FenValidationResult.Valid -> res.board
        is FenValidationResult.Invalid -> null
    }

    fun findKing(board: ChessBoard, color: PieceColor): Square? {
        for (rank in 0..7) {
            for (file in 0..7) {
                val p = board.get(file, rank)
                if (p != null && p.color == color && p.type == PieceType.KING) {
                    return Square(file, rank)
                }
            }
        }
        return null
    }

    fun isSquareAttacked(board: ChessBoard, target: Square, byColor: PieceColor): Boolean {
        // Pawn attacks
        val pawnRank = target.rank + if (byColor == PieceColor.WHITE) -1 else 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = target.file + df
                if (pf in 0..7) {
                    val p = board.get(pf, pawnRank)
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        val knightOffsets = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1),
        )
        for (off in knightOffsets) {
            val nf = target.file + off[0]
            val nr = target.rank + off[1]
            val p = board.get(nf, nr)
            if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
        }

        // King attacks
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val p = board.get(target.file + df, target.rank + dr)
                if (p != null && p.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // Rook / Queen orthogonal rays
        val orthoDirs = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        for (dir in orthoDirs) {
            var f = target.file + dir[0]
            var r = target.rank + dir[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.get(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) return true
                    break
                }
                f += dir[0]
                r += dir[1]
            }
        }

        // Bishop / Queen diagonal rays
        val diagDirs = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        for (dir in diagDirs) {
            var f = target.file + dir[0]
            var r = target.rank + dir[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.get(f, r)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) return true
                    break
                }
                f += dir[0]
                r += dir[1]
            }
        }

        return false
    }

    fun isInCheck(board: ChessBoard, color: PieceColor = board.sideToMove): Boolean {
        val kingSq = findKing(board, color) ?: return false
        return isSquareAttacked(board, kingSq, color.opposite())
    }

    fun legalMoves(board: ChessBoard): List<ChessMove> {
        val result = mutableListOf<ChessMove>()
        val color = board.sideToMove
        for (rank in 0..7) {
            for (file in 0..7) {
                val piece = board.get(file, rank) ?: continue
                if (piece.color != color) continue
                val from = Square(file, rank)
                val pseudo = pseudoMovesFrom(board, from, piece)
                for (move in pseudo) {
                    val next = applyMoveUnchecked(board, move)
                    if (!isInCheck(next, color)) {
                        result.add(move)
                    }
                }
            }
        }
        return result
    }

    fun legalMovesFrom(board: ChessBoard, from: Square): List<ChessMove> {
        val piece = board.get(from) ?: return emptyList()
        if (piece.color != board.sideToMove) return emptyList()
        return pseudoMovesFrom(board, from, piece).filter { move ->
            val next = applyMoveUnchecked(board, move)
            !isInCheck(next, piece.color)
        }
    }

    private fun pseudoMovesFrom(board: ChessBoard, from: Square, piece: ChessPiece): List<ChessMove> {
        val moves = mutableListOf<ChessMove>()
        val color = piece.color
        when (piece.type) {
            PieceType.PAWN -> {
                val dir = if (color == PieceColor.WHITE) 1 else -1
                val startRank = if (color == PieceColor.WHITE) 1 else 6
                val promoRank = if (color == PieceColor.WHITE) 7 else 0
                val oneStep = Square(from.file, from.rank + dir)
                if (oneStep.isValid() && board.get(oneStep) == null) {
                    if (oneStep.rank == promoRank) {
                        for (promo in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                            moves.add(ChessMove(from, oneStep, promo))
                        }
                    } else {
                        moves.add(ChessMove(from, oneStep))
                        if (from.rank == startRank) {
                            val twoStep = Square(from.file, from.rank + 2 * dir)
                            if (board.get(twoStep) == null) {
                                moves.add(ChessMove(from, twoStep))
                            }
                        }
                    }
                }
                for (df in intArrayOf(-1, 1)) {
                    val capSq = Square(from.file + df, from.rank + dir)
                    if (!capSq.isValid()) continue
                    val targetPiece = board.get(capSq)
                    if (targetPiece != null && targetPiece.color != color) {
                        if (capSq.rank == promoRank) {
                            for (promo in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                                moves.add(ChessMove(from, capSq, promo))
                            }
                        } else {
                            moves.add(ChessMove(from, capSq))
                        }
                    } else if (board.enPassant == capSq) {
                        moves.add(ChessMove(from, capSq))
                    }
                }
            }

            PieceType.KNIGHT -> {
                val offsets = arrayOf(
                    intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
                    intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1),
                )
                for (off in offsets) {
                    val to = Square(from.file + off[0], from.rank + off[1])
                    if (!to.isValid()) continue
                    val target = board.get(to)
                    if (target == null || target.color != color) {
                        moves.add(ChessMove(from, to))
                    }
                }
            }

            PieceType.BISHOP -> addSlidingMoves(board, from, color, arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)), moves)
            PieceType.ROOK -> addSlidingMoves(board, from, color, arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1)), moves)
            PieceType.QUEEN -> addSlidingMoves(
                board, from, color,
                arrayOf(
                    intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1),
                    intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
                ),
                moves,
            )

            PieceType.KING -> {
                for (df in -1..1) {
                    for (dr in -1..1) {
                        if (df == 0 && dr == 0) continue
                        val to = Square(from.file + df, from.rank + dr)
                        if (!to.isValid()) continue
                        val target = board.get(to)
                        if (target == null || target.color != color) {
                            moves.add(ChessMove(from, to))
                        }
                    }
                }
                // Castling
                val homeRank = if (color == PieceColor.WHITE) 0 else 7
                if (from.file == 4 && from.rank == homeRank && !isInCheck(board, color)) {
                    val enemy = color.opposite()
                    val canKingSide = if (color == PieceColor.WHITE) board.castling.whiteKingSide else board.castling.blackKingSide
                    if (canKingSide &&
                        board.get(5, homeRank) == null &&
                        board.get(6, homeRank) == null &&
                        board.get(7, homeRank)?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                        !isSquareAttacked(board, Square(5, homeRank), enemy) &&
                        !isSquareAttacked(board, Square(6, homeRank), enemy)
                    ) {
                        moves.add(ChessMove(from, Square(6, homeRank)))
                    }
                    val canQueenSide = if (color == PieceColor.WHITE) board.castling.whiteQueenSide else board.castling.blackQueenSide
                    if (canQueenSide &&
                        board.get(3, homeRank) == null &&
                        board.get(2, homeRank) == null &&
                        board.get(1, homeRank) == null &&
                        board.get(0, homeRank)?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                        !isSquareAttacked(board, Square(3, homeRank), enemy) &&
                        !isSquareAttacked(board, Square(2, homeRank), enemy)
                    ) {
                        moves.add(ChessMove(from, Square(2, homeRank)))
                    }
                }
            }
        }
        return moves
    }

    private fun addSlidingMoves(
        board: ChessBoard,
        from: Square,
        color: PieceColor,
        dirs: Array<IntArray>,
        out: MutableList<ChessMove>,
    ) {
        for (dir in dirs) {
            var f = from.file + dir[0]
            var r = from.rank + dir[1]
            while (f in 0..7 && r in 0..7) {
                val to = Square(f, r)
                val target = board.get(to)
                if (target == null) {
                    out.add(ChessMove(from, to))
                } else {
                    if (target.color != color) out.add(ChessMove(from, to))
                    break
                }
                f += dir[0]
                r += dir[1]
            }
        }
    }

    fun applyMove(board: ChessBoard, move: ChessMove): ChessBoard? {
        val legal = legalMoves(board)
        val matched = legal.firstOrNull {
            it.from == move.from && it.to == move.to && (it.promotion == move.promotion || (it.promotion != null && move.promotion == null && it.promotion == PieceType.QUEEN))
        } ?: return null
        return applyMoveUnchecked(board, matched)
    }

    fun applyMoveUnchecked(board: ChessBoard, move: ChessMove): ChessBoard {
        val piece = board.get(move.from) ?: return board
        val target = board.get(move.to)
        val mutable = board.pieces.toMutableList()

        // Clear source
        mutable[move.from.rank * 8 + move.from.file] = null

        // En passant capture
        if (piece.type == PieceType.PAWN && move.to == board.enPassant && target == null) {
            val capturedRank = if (piece.color == PieceColor.WHITE) move.to.rank - 1 else move.to.rank + 1
            mutable[capturedRank * 8 + move.to.file] = null
        }

        // Castling rook shift
        if (piece.type == PieceType.KING && abs(move.to.file - move.from.file) == 2) {
            val rank = move.from.rank
            if (move.to.file == 6) {
                mutable[rank * 8 + 5] = mutable[rank * 8 + 7]
                mutable[rank * 8 + 7] = null
            } else if (move.to.file == 2) {
                mutable[rank * 8 + 3] = mutable[rank * 8 + 0]
                mutable[rank * 8 + 0] = null
            }
        }

        // Place moved/promoted piece
        val finalPiece = if (move.promotion != null) ChessPiece(piece.color, move.promotion) else piece
        mutable[move.to.rank * 8 + move.to.file] = finalPiece

        // Update castling rights
        var c = board.castling
        if (piece.type == PieceType.KING) {
            c = if (piece.color == PieceColor.WHITE) c.copy(whiteKingSide = false, whiteQueenSide = false)
            else c.copy(blackKingSide = false, blackQueenSide = false)
        }
        if (move.from == Square(0, 0) || move.to == Square(0, 0)) c = c.copy(whiteQueenSide = false)
        if (move.from == Square(7, 0) || move.to == Square(7, 0)) c = c.copy(whiteKingSide = false)
        if (move.from == Square(0, 7) || move.to == Square(0, 7)) c = c.copy(blackQueenSide = false)
        if (move.from == Square(7, 7) || move.to == Square(7, 7)) c = c.copy(blackKingSide = false)

        // New en passant target
        val newEp = if (piece.type == PieceType.PAWN && abs(move.to.rank - move.from.rank) == 2) {
            Square(move.from.file, (move.from.rank + move.to.rank) / 2)
        } else null

        val newHalfMove = if (piece.type == PieceType.PAWN || target != null) 0 else board.halfMoveClock + 1
        val newFullMove = if (board.sideToMove == PieceColor.BLACK) board.fullMoveNumber + 1 else board.fullMoveNumber

        return ChessBoard(
            pieces = mutable,
            sideToMove = board.sideToMove.opposite(),
            castling = c,
            enPassant = newEp,
            halfMoveClock = newHalfMove,
            fullMoveNumber = newFullMove,
        )
    }

    fun gameStatus(board: ChessBoard): GameStatus {
        val moves = legalMoves(board)
        val inCheck = isInCheck(board)
        if (moves.isEmpty()) {
            return if (inCheck) GameStatus.CHECKMATE else GameStatus.STALEMATE
        }
        if (hasInsufficientMaterial(board)) return GameStatus.INSUFFICIENT_MATERIAL
        return if (inCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS
    }

    private fun hasInsufficientMaterial(board: ChessBoard): Boolean {
        val nonKings = board.pieces.filterNotNull().filter { it.type != PieceType.KING }
        if (nonKings.isEmpty()) return true
        if (nonKings.size == 1 && (nonKings[0].type == PieceType.KNIGHT || nonKings[0].type == PieceType.BISHOP)) {
            return true
        }
        return false
    }

    fun moveToSan(board: ChessBoard, move: ChessMove): String {
        val piece = board.get(move.from) ?: return move.toUci()
        val isCapture = board.get(move.to) != null || (piece.type == PieceType.PAWN && move.to == board.enPassant)

        val base = when {
            piece.type == PieceType.KING && move.to.file - move.from.file == 2 -> "O-O"
            piece.type == PieceType.KING && move.from.file - move.to.file == 2 -> "O-O-O"
            piece.type == PieceType.PAWN -> {
                val prefix = if (isCapture) "${'a' + move.from.file}x" else ""
                val promo = if (move.promotion != null) "=${move.promotion.sanLetter}" else ""
                "$prefix${move.to.toAlgebraic()}$promo"
            }
            else -> {
                val peers = legalMoves(board).filter {
                    it.to == move.to && it.from != move.from && board.get(it.from) == piece
                }
                val disambig = when {
                    peers.isEmpty() -> ""
                    peers.none { it.from.file == move.from.file } -> "${'a' + move.from.file}"
                    peers.none { it.from.rank == move.from.rank } -> "${'1' + move.from.rank}"
                    else -> move.from.toAlgebraic()
                }
                val cap = if (isCapture) "x" else ""
                "${piece.type.sanLetter}$disambig$cap${move.to.toAlgebraic()}"
            }
        }

        val after = applyMoveUnchecked(board, move)
        val suffix = when (gameStatus(after)) {
            GameStatus.CHECKMATE -> "#"
            GameStatus.CHECK -> "+"
            else -> ""
        }
        return base + suffix
    }

    fun parseSanOrUci(board: ChessBoard, notation: String): ChessMove? {
        val clean = notation.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .trimEnd('+', '#', '!', '?')
        if (clean.isEmpty()) return null

        val legal = legalMoves(board)

        // Check exact UCI match first
        val uciMatch = legal.firstOrNull { it.toUci().equals(clean, ignoreCase = true) }
        if (uciMatch != null) return uciMatch

        // Check generated SAN match (ignoring + / # suffix)
        return legal.firstOrNull { move ->
            val san = moveToSan(board, move).trimEnd('+', '#')
            san.equals(clean, ignoreCase = false) || san.equals(clean, ignoreCase = true)
        }
    }

    fun parsePgnMoves(pgnText: String, startFen: String = ChessBoard.STARTING_FEN): Pair<ChessBoard, List<Pair<ChessMove, String>>>? {
        var board = parseFen(startFen) ?: return null
        val cleaned = pgnText
            .replace(Regex("\\[[^\\]]*\\]"), " ")
            .replace(Regex("\\{[^}]*\\}"), " ")
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\d+\\.+"), " ")
        val tokens = cleaned.trim().split(Regex("\\s+")).filter {
            it.isNotBlank() && it !in listOf("1-0", "0-1", "1/2-1/2", "*")
        }
        val moves = mutableListOf<Pair<ChessMove, String>>()
        for (token in tokens) {
            val move = parseSanOrUci(board, token) ?: break
            val san = moveToSan(board, move)
            moves.add(move to san)
            board = applyMoveUnchecked(board, move)
        }
        return board to moves
    }

    fun exportPgn(
        movesSan: List<String>,
        startFen: String = ChessBoard.STARTING_FEN,
        event: String = "ChessLab 2.0 Study",
        white: String = "Book Study",
        black: String = "Analysis",
    ): String {
        val sb = StringBuilder()
        sb.appendLine("[Event \"$event\"]")
        sb.appendLine("[White \"$white\"]")
        sb.appendLine("[Black \"$black\"]")
        if (startFen != ChessBoard.STARTING_FEN) {
            sb.appendLine("[FEN \"$startFen\"]")
            sb.appendLine("[SetUp \"1\"]")
        }
        sb.appendLine()
        val isWhiteStart = (startFen.split(" ").getOrNull(1) ?: "w") == "w"
        var moveNum = startFen.split(" ").getOrNull(5)?.toIntOrNull() ?: 1
        var whiteTurn = isWhiteStart
        movesSan.forEachIndexed { idx, san ->
            if (whiteTurn) {
                sb.append("$moveNum. $san ")
            } else {
                if (idx == 0) sb.append("$moveNum... $san ") else sb.append("$san ")
                moveNum++
            }
            whiteTurn = !whiteTurn
        }
        sb.append("*")
        return sb.toString().trim()
    }
}
