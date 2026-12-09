package com.example.chess

enum class PieceColor {
    WHITE, BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
    fun fenChar(): Char = if (this == WHITE) 'w' else 'b'
}

enum class PieceType(val fenLetter: Char, val sanLetter: String, val materialValue: Int) {
    PAWN('p', "", 100),
    KNIGHT('n', "N", 320),
    BISHOP('b', "B", 330),
    ROOK('r', "R", 500),
    QUEEN('q', "Q", 900),
    KING('k', "K", 20000);

    companion object {
        fun fromFenChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> null
        }
    }
}

data class ChessPiece(
    val color: PieceColor,
    val type: PieceType,
) {
    fun toFenChar(): Char = if (color == PieceColor.WHITE) type.fenLetter.uppercaseChar() else type.fenLetter

    companion object {
        fun fromFenChar(c: Char): ChessPiece? {
            val type = PieceType.fromFenChar(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return ChessPiece(color, type)
        }
    }
}

data class Square(val file: Int, val rank: Int) {
    // file: 0..7 (a..h), rank: 0..7 (rank 1..8)
    fun isValid(): Boolean = file in 0..7 && rank in 0..7

    fun toAlgebraic(): String {
        val f = ('a' + file)
        val r = ('1' + rank)
        return "$f$r"
    }

    companion object {
        fun fromAlgebraic(str: String): Square? {
            if (str.length != 2) return null
            val f = str[0] - 'a'
            val r = str[1] - '1'
            val sq = Square(f, r)
            return if (sq.isValid()) sq else null
        }
    }
}

data class ChessMove(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null,
) {
    fun toUci(): String = from.toAlgebraic() + to.toAlgebraic() + (promotion?.fenLetter ?: "")
}

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true,
) {
    fun toFen(): String {
        val sb = StringBuilder()
        if (whiteKingSide) sb.append('K')
        if (whiteQueenSide) sb.append('Q')
        if (blackKingSide) sb.append('k')
        if (blackQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        fun fromFen(str: String): CastlingRights {
            if (str == "-") return CastlingRights(false, false, false, false)
            return CastlingRights(
                whiteKingSide = 'K' in str,
                whiteQueenSide = 'Q' in str,
                blackKingSide = 'k' in str,
                blackQueenSide = 'q' in str,
            )
        }
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE,
    INSUFFICIENT_MATERIAL,
}

enum class BoardThemeStyle(val label: String) {
    OBSIDIAN("Obsidian Slate"),
    WALNUT("Classic Walnut"),
    EMERALD("Tournament Emerald"),
    SLATE("Steel Blue"),
}

enum class PieceStyle(val label: String) {
    STAUNTON("Staunton Pro"),
    NEO("Modern Geometric"),
    CLASSIC("Book Print"),
}
