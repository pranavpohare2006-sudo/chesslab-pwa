package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Chess Scholar",
    val rating: Long = 1480L,
    val streakDays: Long = 1L,
    val puzzlesAttempted: Long = 0L,
    val puzzlesSolved: Long = 0L,
    val firstTrySolves: Long = 0L,
    val avgSolveTimeSec: Long = 24L,
    val weeklySolved: List<Long> = listOf(3L, 5L, 4L, 7L, 6L, 8L, 2L),
    val ratingHistory: List<Long> = listOf(1380L, 1410L, 1435L, 1455L, 1480L),
    val boardTheme: String = "OBSIDIAN",
    val pieceStyle: String = "STAUNTON",
    val showCoordinates: Boolean = true,
    val soundEnabled: Boolean = true,
    val timerEnabled: Boolean = false,
    val dailyGoal: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(80).ifBlank { "Chess Scholar" },
        "rating" to rating.coerceIn(100L, 3500L),
        "streakDays" to streakDays.coerceAtLeast(0L),
        "puzzlesAttempted" to puzzlesAttempted.coerceAtLeast(0L),
        "puzzlesSolved" to puzzlesSolved.coerceAtLeast(0L),
        "firstTrySolves" to firstTrySolves.coerceAtLeast(0L),
        "avgSolveTimeSec" to avgSolveTimeSec.coerceAtLeast(0L),
        "weeklySolved" to weeklySolved.take(7),
        "ratingHistory" to ratingHistory.take(12),
        "boardTheme" to boardTheme,
        "pieceStyle" to pieceStyle,
        "showCoordinates" to showCoordinates,
        "soundEnabled" to soundEnabled,
        "timerEnabled" to timerEnabled,
        "dailyGoal" to dailyGoal.coerceIn(1L, 200L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ChessBook(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val author: String = "",
    val category: String = "TACTICS",
    val coverKey: String = "tactics",
    val localUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val pageCount: Long = 1L,
    val currentPage: Long = 1L,
    val processingStage: String = "READY",
    val processingProgress: Long = 100L,
    val ocrEnabled: Boolean = true,
    val bookmarked: Boolean = false,
    val chaptersSummary: List<String> = emptyList(),
    val aiOverview: String = "",
    @ServerTimestamp val lastReadAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedChapters(): List<BookChapter> = chaptersSummary.mapNotNull { raw ->
        val parts = raw.split("|")
        if (parts.isEmpty()) null else BookChapter(
            title = parts[0],
            startPage = parts.getOrNull(1)?.toIntOrNull() ?: 1,
            endPage = parts.getOrNull(2)?.toIntOrNull() ?: 1,
            concept = parts.getOrNull(3) ?: "",
        )
    }

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "title" to title.take(200).ifBlank { "Untitled Chess Book" },
            "author" to author.take(160).ifBlank { "Unknown Author" },
            "category" to category,
            "coverKey" to coverKey.take(60),
            "localUri" to localUri?.take(1000),
            "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
            "pageCount" to pageCount.coerceIn(1L, 5000L),
            "currentPage" to currentPage.coerceIn(1L, 5000L),
            "processingStage" to processingStage,
            "processingProgress" to processingProgress.coerceIn(0L, 100L),
            "ocrEnabled" to ocrEnabled,
            "bookmarked" to bookmarked,
            "chaptersSummary" to chaptersSummary.take(40),
            "aiOverview" to aiOverview.take(4000),
            "lastReadAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

data class BookChapter(
    val title: String,
    val startPage: Int,
    val endPage: Int,
    val concept: String = "",
)

@Keep
@IgnoreExtraProperties
data class ChessDiagram(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val chapter: String = "",
    val pageNumber: Long = 1L,
    val diagramLabel: String = "",
    val fen: String = "",
    val sideToMove: String = "w",
    val classification: String = "EXAMPLE",
    val confidence: Long = 95L,
    val verified: Boolean = false,
    val openingName: String = "",
    val extractedText: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "bookTitle" to bookTitle.take(200).ifBlank { "Chess Book" },
        "chapter" to chapter.take(200),
        "pageNumber" to pageNumber.coerceIn(1L, 5000L),
        "diagramLabel" to diagramLabel.take(80).ifBlank { "Diagram" },
        "fen" to fen.take(160),
        "sideToMove" to if (sideToMove == "b") "b" else "w",
        "classification" to classification,
        "confidence" to confidence.coerceIn(0L, 100L),
        "verified" to verified,
        "openingName" to openingName.take(140),
        "extractedText" to extractedText.take(4000),
        "notes" to notes.take(4000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ChessPuzzle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val chapter: String = "",
    val pageNumber: Long = 1L,
    val puzzleNumber: String = "",
    val fen: String = "",
    val sideToMove: String = "w",
    val solutionMoves: List<String> = emptyList(),
    val altSolutionMoves: List<String> = emptyList(),
    val bookExplanation: String = "",
    val theme: String = "Tactics",
    val difficulty: String = "INTERMEDIATE",
    val confidence: Long = 95L,
    val verified: Boolean = true,
    val solved: Boolean = false,
    val solvedFirstTry: Boolean = false,
    val incorrectCount: Long = 0L,
    val savedForRevision: Boolean = false,
    val srsIntervalDays: Long = 1L,
    val nextReviewEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "bookTitle" to bookTitle.take(200).ifBlank { "Chess Book" },
        "chapter" to chapter.take(200),
        "pageNumber" to pageNumber.coerceIn(1L, 5000L),
        "puzzleNumber" to puzzleNumber.take(60).ifBlank { "Ex. 1" },
        "fen" to fen.take(160),
        "sideToMove" to if (sideToMove == "b") "b" else "w",
        "solutionMoves" to solutionMoves.take(24).ifEmpty { listOf("e4") },
        "altSolutionMoves" to altSolutionMoves.take(24),
        "bookExplanation" to bookExplanation.take(4000),
        "theme" to theme.take(100).ifBlank { "Tactics" },
        "difficulty" to difficulty,
        "confidence" to confidence.coerceIn(0L, 100L),
        "verified" to verified,
        "solved" to solved,
        "solvedFirstTry" to solvedFirstTry,
        "incorrectCount" to incorrectCount.coerceAtLeast(0L),
        "savedForRevision" to savedForRevision,
        "srsIntervalDays" to srsIntervalDays.coerceIn(0L, 365L),
        "nextReviewEpochMs" to nextReviewEpochMs.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ReaderBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val pageNumber: Long = 1L,
    val chapter: String = "",
    val highlightText: String = "",
    val userNote: String = "",
    val linkedFen: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "bookTitle" to bookTitle.take(200).ifBlank { "Chess Book" },
        "pageNumber" to pageNumber.coerceIn(1L, 5000L),
        "chapter" to chapter.take(200),
        "highlightText" to highlightText.take(2000),
        "userNote" to userNote.take(2000),
        "linkedFen" to linkedFen.take(160),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

enum class ProcessingStage(val label: String, val stepIndex: Int, val progressPercent: Int) {
    UPLOADED("Uploaded", 0, 15),
    EXTRACTING("Extracting text & chapters", 1, 35),
    RECOGNIZING_DIAGRAMS("Recognizing diagrams", 2, 55),
    EXTRACTING_MOVES("Extracting chess moves", 3, 75),
    VERIFYING_POSITIONS("Verifying positions", 4, 92),
    READY("Ready to study", 5, 100);

    companion object {
        fun fromRaw(raw: String): ProcessingStage =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class DiagramClassification(val label: String) {
    PUZZLE("Exercise / Puzzle"),
    EXAMPLE("Illustrative Example"),
    POSITION("Reference Position"),
    GAME_DIAGRAM("Annotated Game Diagram");

    companion object {
        fun fromRaw(raw: String): DiagramClassification =
            entries.firstOrNull { it.name == raw } ?: EXAMPLE
    }
}
