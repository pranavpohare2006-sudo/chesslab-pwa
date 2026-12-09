package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.chess.ChessEngine
import com.example.chess.FenValidationResult
import com.example.data.ChessBook
import com.example.data.ChessDiagram
import com.example.data.ChessPuzzle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiBookAnswer(
    val extractedQuote: String,
    val aiExplanation: String,
    val bookTitle: String,
    val chapterRef: String,
    val pageRef: String,
    val citedFen: String,
)

data class AiPageExtraction(
    val extractedText: String,
    val chapterTitle: String,
    val diagrams: List<ExtractedDiagramCandidate>,
    val puzzles: List<ExtractedPuzzleCandidate>,
)

data class ExtractedDiagramCandidate(
    val label: String,
    val fen: String,
    val sideToMove: String,
    val classification: String,
    val confidence: Int,
    val openingName: String,
    val notes: String,
)

data class ExtractedPuzzleCandidate(
    val puzzleNumber: String,
    val fen: String,
    val sideToMove: String,
    val solutionMoves: List<String>,
    val explanation: String,
    val theme: String,
    val difficulty: String,
    val confidence: Int,
)

class ChessAiService {

    companion object {
        private const val TAG = "ChessAiService"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
        )
    }

    private val bookAnswerSchema = Schema.obj(
        properties = mapOf(
            "extractedQuote" to Schema.string(description = "Direct quote or summary strictly from the provided book excerpts, or 'No verbatim excerpt provided for this point' if absent."),
            "aiExplanation" to Schema.string(description = "AI-generated strategic and tactical explanation grounded in chess rules and the cited book context."),
            "bookTitle" to Schema.string(description = "Exact title of the referenced book."),
            "chapterRef" to Schema.string(description = "Exact chapter title from the provided metadata."),
            "pageRef" to Schema.string(description = "Exact page number or range from the provided metadata."),
            "citedFen" to Schema.string(description = "Exact FEN from the provided book diagrams if relevant, otherwise empty string."),
        )
    )

    private val pageExtractionSchema = Schema.obj(
        properties = mapOf(
            "chapterTitle" to Schema.string(description = "Detected chapter or section heading on this page."),
            "extractedText" to Schema.string(description = "OCR transcribed chess commentary and moves from this page."),
            "diagrams" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Diagram title or number, e.g. Diagram 12"),
                        "fen" to Schema.string(description = "Standard 6-field FEN of the recognized chessboard."),
                        "sideToMove" to Schema.enumeration(values = listOf("w", "b"), description = "Whose turn it is"),
                        "classification" to Schema.enumeration(values = listOf("PUZZLE", "EXAMPLE", "POSITION", "GAME_DIAGRAM")),
                        "confidence" to Schema.integer(description = "Recognition confidence 0 to 100"),
                        "openingName" to Schema.string(description = "Opening or endgame phase name"),
                        "notes" to Schema.string(description = "Notes on piece clarity or uncertainty"),
                    )
                )
            ),
            "puzzles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "puzzleNumber" to Schema.string(description = "Exercise number"),
                        "fen" to Schema.string(description = "Valid 6-field FEN"),
                        "sideToMove" to Schema.enumeration(values = listOf("w", "b")),
                        "solutionMoves" to Schema.array(items = Schema.string(), description = "SAN move sequence"),
                        "explanation" to Schema.string(description = "Original book solution notes"),
                        "theme" to Schema.string(description = "Tactical or strategic motif"),
                        "difficulty" to Schema.enumeration(values = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED", "MASTER")),
                        "confidence" to Schema.integer(description = "Extraction confidence 0 to 100"),
                    )
                )
            ),
        )
    )

    private fun answerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bookAnswerSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun extractionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = pageExtractionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryAnswerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = answerConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are ChessLab 2.0's Book Intelligence Engine. Answer ONLY using the provided book metadata, chapters, diagrams, and puzzles. " +
                        "Never fabricate chess moves, pages, or chapters not present in the context. Clearly separate verbatim/extracted book facts into 'extractedQuote' " +
                        "and your own coaching commentary into 'aiExplanation'."
                )
            }
        )
    }

    private val fallbackAnswerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = answerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are ChessLab 2.0's Book Intelligence Engine. Answer ONLY using the provided book metadata, chapters, diagrams, and puzzles. " +
                        "Never fabricate chess moves, pages, or chapters not present in the context."
                )
            }
        )
    }

    private val primaryExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = extractionConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = extractionConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askAboutBook(
        question: String,
        book: ChessBook,
        diagrams: List<ChessDiagram>,
        puzzles: List<ChessPuzzle>,
    ): Result<AiBookAnswer> {
        return try {
            val bookDiagrams = diagrams.filter { it.bookId == book.id }
            val bookPuzzles = puzzles.filter { it.bookId == book.id }

            val contextPrompt = buildString {
                appendLine("BOOK: ${book.title} by ${book.author} (${book.category}, ${book.pageCount} pages)")
                appendLine("OVERVIEW: ${book.aiOverview}")
                appendLine("CHAPTERS:")
                book.parsedChapters().forEach { ch ->
                    appendLine("- ${ch.title} (pp. ${ch.startPage}-${ch.endPage}): ${ch.concept}")
                }
                appendLine("EXTRACTED DIAGRAMS:")
                bookDiagrams.take(8).forEach { d ->
                    appendLine("- ${d.diagramLabel} | ${d.chapter} | Page ${d.pageNumber} | FEN: ${d.fen} | Notes: ${d.extractedText}")
                }
                appendLine("EXTRACTED PUZZLES:")
                bookPuzzles.take(8).forEach { p ->
                    appendLine("- ${p.puzzleNumber} (${p.theme}) | ${p.chapter} | Page ${p.pageNumber} | FEN: ${p.fen} | Solution: ${p.solutionMoves.joinToString(" ")} | Book explanation: ${p.bookExplanation}")
                }
                appendLine()
                appendLine("USER QUESTION: $question")
            }

            val jsonStr = runWithFallback(primaryAnswerModel, fallbackAnswerModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(contextPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            val obj = JSONObject(jsonStr)
            val citedFen = obj.optString("citedFen", "").trim()
            val validatedFen = if (citedFen.isNotEmpty() && ChessEngine.validateFen(citedFen) is FenValidationResult.Valid) {
                citedFen
            } else ""

            Result.success(
                AiBookAnswer(
                    extractedQuote = obj.optString("extractedQuote", "No verbatim excerpt matched."),
                    aiExplanation = obj.optString("aiExplanation", ""),
                    bookTitle = obj.optString("bookTitle", book.title),
                    chapterRef = obj.optString("chapterRef", book.parsedChapters().firstOrNull()?.title ?: "General"),
                    pageRef = obj.optString("pageRef", "p. ${book.currentPage}"),
                    citedFen = validatedFen,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "askAboutBook failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzePdfPageBitmap(
        bitmap: Bitmap,
        bookTitle: String,
        pageNumber: Int,
    ): Result<AiPageExtraction> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    "Perform chess book OCR and diagram recognition on page $pageNumber of '$bookTitle'. " +
                        "Extract readable chess commentary, chapter heading, any printed chessboard diagrams as valid 6-field FEN strings, " +
                        "and any tactical/endgame exercises with SAN moves. Report realistic confidence (0-100) for each diagram; " +
                        "if pieces or turn are ambiguous, set confidence below 80 and explain in notes. Never invent diagrams that aren't on the page."
                )
            }

            val jsonStr = runWithFallback(primaryExtractionModel, fallbackExtractionModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            val root = JSONObject(jsonStr)
            val diagramsList = mutableListOf<ExtractedDiagramCandidate>()
            val dArr = root.optJSONArray("diagrams")
            if (dArr != null) {
                for (i in 0 until dArr.length()) {
                    val item = dArr.getJSONObject(i)
                    val rawFen = item.optString("fen", "")
                    val valid = ChessEngine.validateFen(rawFen) is FenValidationResult.Valid
                    val rawConf = item.optInt("confidence", 75).coerceIn(0, 100)
                    diagramsList.add(
                        ExtractedDiagramCandidate(
                            label = item.optString("label", "Page $pageNumber Diagram ${i + 1}"),
                            fen = if (valid) rawFen else "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                            sideToMove = item.optString("sideToMove", "w"),
                            classification = item.optString("classification", "POSITION"),
                            confidence = if (valid) rawConf else minOf(rawConf, 55),
                            openingName = item.optString("openingName", "Recognized Page Position"),
                            notes = if (valid) item.optString("notes", "") else "FEN failed validation; manual board correction required.",
                        )
                    )
                }
            }

            val puzzlesList = mutableListOf<ExtractedPuzzleCandidate>()
            val pArr = root.optJSONArray("puzzles")
            if (pArr != null) {
                for (i in 0 until pArr.length()) {
                    val item = pArr.getJSONObject(i)
                    val rawFen = item.optString("fen", "")
                    if (ChessEngine.validateFen(rawFen) is FenValidationResult.Valid) {
                        val movesArr = item.optJSONArray("solutionMoves")
                        val moves = if (movesArr != null) {
                            (0 until movesArr.length()).mapNotNull { movesArr.optString(it).takeIf { s -> s.isNotBlank() } }
                        } else emptyList()
                        if (moves.isNotEmpty()) {
                            puzzlesList.add(
                                ExtractedPuzzleCandidate(
                                    puzzleNumber = item.optString("puzzleNumber", "P.$pageNumber.${i + 1}"),
                                    fen = rawFen,
                                    sideToMove = item.optString("sideToMove", "w"),
                                    solutionMoves = moves,
                                    explanation = item.optString("explanation", ""),
                                    theme = item.optString("theme", "Tactics"),
                                    difficulty = item.optString("difficulty", "INTERMEDIATE"),
                                    confidence = item.optInt("confidence", 85).coerceIn(0, 100),
                                )
                            )
                        }
                    }
                }
            }

            Result.success(
                AiPageExtraction(
                    extractedText = root.optString("extractedText", ""),
                    chapterTitle = root.optString("chapterTitle", "Page $pageNumber"),
                    diagrams = diagramsList,
                    puzzles = puzzlesList,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzePdfPageBitmap failed", e)
            Result.failure(e)
        }
    }

    suspend fun explainPositionConcept(
        fen: String,
        bookTitle: String,
        bookNotes: String,
        bestMoveSan: String,
    ): Result<String> {
        return try {
            val prompt = """
                Analyze this chess position from "$bookTitle" (FEN: $fen).
                Extracted book note: "$bookNotes"
                Local engine candidate move: $bestMoveSan
                Provide a concise 3-sentence strategic and tactical breakdown for a studying player. Label clearly as AI Strategic Insight.
            """.trimIndent()

            val text = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            Result.success(text.ifBlank { "No insight generated." })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "explainPositionConcept failed", e)
            Result.failure(e)
        }
    }
}
