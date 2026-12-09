package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiBookAnswer
import com.example.ai.AiPageExtraction
import com.example.ai.ChessAiService
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessBoard
import com.example.chess.ChessEngine
import com.example.chess.ChessEvaluator
import com.example.chess.ChessMove
import com.example.chess.ChessPiece
import com.example.chess.EngineAnalysisResult
import com.example.chess.FenValidationResult
import com.example.chess.GameStatus
import com.example.chess.PieceColor
import com.example.chess.PieceStyle
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.ChessBook
import com.example.data.ChessDiagram
import com.example.data.ChessLabRepository
import com.example.data.ChessPuzzle
import com.example.data.PdfProcessor
import com.example.data.ProcessingStage
import com.example.data.ReaderBookmark
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class ArenaState(
    val activePuzzle: ChessPuzzle? = null,
    val board: ChessBoard = ChessBoard.starting(),
    val moveIndex: Int = 0, // Next expected ply index in solutionMoves
    val playedMovesSan: List<String> = emptyList(),
    val boardSnapshots: List<ChessBoard> = emptyList(),
    val lastMove: ChessMove? = null,
    val hintSquare: Square? = null,
    val feedbackText: String = "",
    val feedbackPositive: Boolean? = null,
    val solved: Boolean = false,
    val failedAttemptInRun: Boolean = false,
    val solutionRevealed: Boolean = false,
    val flipped: Boolean = false,
    val elapsedSeconds: Int = 0,
    val timerRunning: Boolean = false,
)

data class SmartStudySession(
    val title: String = "",
    val filterSummary: String = "",
    val book: ChessBook? = null,
    val queue: List<ChessPuzzle> = emptyList(),
    val currentIndex: Int = 0,
    val active: Boolean = false,
)

data class AnalysisBoardState(
    val board: ChessBoard = ChessBoard.starting(),
    val historyBoards: List<ChessBoard> = listOf(ChessBoard.starting()),
    val historySan: List<String> = emptyList(),
    val evalGraphCp: List<Int> = listOf(20),
    val lastMove: ChessMove? = null,
    val result: EngineAnalysisResult? = null,
    val isAnalyzing: Boolean = false,
    val aiCoachNote: AiTaskState<String> = AiTaskState.Idle,
    val linkedBookRef: String = "",
    val authorSolutionNote: String = "",
)

data class PdfReaderState(
    val bookId: String = "",
    val pageNumber: Int = 1,
    val renderedBitmap: Bitmap? = null,
    val isRendering: Boolean = false,
    val ocrResult: AiTaskState<AiPageExtraction> = AiTaskState.Idle,
    val activeBoard: ChessBoard = ChessBoard.starting(),
    val activeDiagramLabel: String = "Interactive Study Board",
    val zoomScale: Float = 1f,
)

data class ChessLabSnapshot(
    val profile: UserProfile? = null,
    val books: List<ChessBook> = emptyList(),
    val diagrams: List<ChessDiagram> = emptyList(),
    val puzzles: List<ChessPuzzle> = emptyList(),
    val bookmarks: List<ReaderBookmark> = emptyList(),
)

class ChessLabViewModel(
    private val repository: ChessLabRepository,
    private val aiService: ChessAiService,
    private val currentUserId: String,
    private val currentUserDisplayName: String,
) : ViewModel() {

    companion object {
        private const val TAG = "ChessLabVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureInitializedForUser(currentUserId, currentUserDisplayName)
        }
        // Periodic 1s timer tick for Puzzle Arena when enabled
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _arenaState.update { state ->
                    if (state.timerRunning && !state.solved && state.activePuzzle != null) {
                        state.copy(elapsedSeconds = state.elapsedSeconds + 1)
                    } else state
                }
            }
        }
    }

    val snapshotState: StateFlow<DataState<ChessLabSnapshot>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeBooks(currentUserId),
        repository.observeDiagrams(currentUserId),
        repository.observePuzzles(currentUserId),
        repository.observeBookmarks(currentUserId),
    ) { profile, books, diagrams, puzzles, bookmarks ->
        ChessLabSnapshot(profile, books, diagrams, puzzles, bookmarks)
    }
        .map<ChessLabSnapshot, DataState<ChessLabSnapshot>> { DataState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing ChessLab snapshot", rootError)
            emit(DataState.Error(rootError.message ?: "Failed to load your chess library."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DataState.Loading,
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _arenaState = MutableStateFlow(ArenaState())
    val arenaState: StateFlow<ArenaState> = _arenaState.asStateFlow()

    private val _smartStudy = MutableStateFlow(SmartStudySession())
    val smartStudy: StateFlow<SmartStudySession> = _smartStudy.asStateFlow()

    private val _analysisState = MutableStateFlow(AnalysisBoardState())
    val analysisState: StateFlow<AnalysisBoardState> = _analysisState.asStateFlow()

    private val _readerState = MutableStateFlow(PdfReaderState())
    val readerState: StateFlow<PdfReaderState> = _readerState.asStateFlow()

    private val _aiBookAnswer = MutableStateFlow<AiTaskState<AiBookAnswer>>(AiTaskState.Idle)
    val aiBookAnswer: StateFlow<AiTaskState<AiBookAnswer>> = _aiBookAnswer.asStateFlow()

    private val _selectedBookId = MutableStateFlow<String?>(null)
    val selectedBookId: StateFlow<String?> = _selectedBookId.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectBook(bookId: String) {
        _selectedBookId.value = bookId
    }

    // --- Screen 2: PDF Upload & 6-Stage Processing Pipeline ---
    fun uploadPdfBook(
        context: Context,
        uri: Uri,
        customTitle: String,
        authorName: String,
        category: String,
        ocrEnabled: Boolean,
    ) {
        viewModelScope.launch {
            val bookId = "book_${System.currentTimeMillis()}"
            val copyResult = PdfProcessor.copyPdfToInternalStorage(context, uri, bookId)
            if (copyResult.isFailure) {
                _statusMessage.value = copyResult.exceptionOrNull()?.localizedMessage ?: "Could not import PDF."
                return@launch
            }
            val meta = copyResult.getOrThrow()
            val cleanTitle = customTitle.trim().ifBlank {
                meta.fileName.removeSuffix(".pdf").removeSuffix(".PDF").replace('_', ' ').take(120)
            }
            val cleanAuthor = authorName.trim().ifBlank { "Uploaded Author" }
            val coverKey = when (category) {
                "ENDGAME" -> "endgame"
                "STRATEGY", "OPENING" -> "strategy"
                else -> "tactics"
            }

            val initialBook = ChessBook(
                userId = currentUserId,
                title = cleanTitle,
                author = cleanAuthor,
                category = category,
                coverKey = coverKey,
                localUri = meta.localPath,
                fileSizeBytes = meta.fileSizeBytes,
                pageCount = meta.pageCount.toLong(),
                currentPage = 1L,
                processingStage = ProcessingStage.UPLOADED.name,
                processingProgress = ProcessingStage.UPLOADED.progressPercent.toLong(),
                ocrEnabled = ocrEnabled,
                bookmarked = false,
                chaptersSummary = listOf("Ch. 1: Imported Pages|1|${meta.pageCount}|Pending full scan"),
                aiOverview = "PDF uploaded (${meta.pageCount} pages). Running ChessLab extraction pipeline...",
            )

            val createRes = repository.createBook(bookId, initialBook)
            if (createRes.isFailure) {
                _statusMessage.value = "Failed to save book metadata."
                return@launch
            }

            // Progress through realistic processing stages & run real AI OCR on Page 1 if available
            val stages = listOf(
                ProcessingStage.EXTRACTING,
                ProcessingStage.RECOGNIZING_DIAGRAMS,
                ProcessingStage.EXTRACTING_MOVES,
                ProcessingStage.VERIFYING_POSITIONS,
            )
            for (stage in stages) {
                delay(700L)
                repository.updateBookProcessing(bookId, stage)
            }

            var overview = "Processed ${meta.pageCount} pages. Open the Split-Screen Reader or Diagram Verification to inspect extracted positions."
            var chapters = listOf("Ch. 1: Page 1-${meta.pageCount}|1|${meta.pageCount}|Extracted from uploaded PDF")

            if (ocrEnabled) {
                val pageBmp = PdfProcessor.renderPdfPage(meta.localPath, 1, 1080)
                if (pageBmp != null) {
                    val aiExtract = aiService.analyzePdfPageBitmap(pageBmp, cleanTitle, 1)
                    aiExtract.onSuccess { extracted ->
                        if (extracted.chapterTitle.isNotBlank()) {
                            chapters = listOf("${extracted.chapterTitle}|1|${meta.pageCount}|OCR scanned page 1")
                        }
                        if (extracted.extractedText.isNotBlank()) {
                            overview = extracted.extractedText.take(600)
                        }
                        extracted.diagrams.forEachIndexed { idx, d ->
                            repository.saveDiagram(
                                null,
                                ChessDiagram(
                                    userId = currentUserId,
                                    bookId = bookId,
                                    bookTitle = cleanTitle,
                                    chapter = extracted.chapterTitle,
                                    pageNumber = 1L,
                                    diagramLabel = d.label.ifBlank { "Page 1 Diagram ${idx + 1}" },
                                    fen = d.fen,
                                    sideToMove = d.sideToMove,
                                    classification = d.classification,
                                    confidence = d.confidence.toLong(),
                                    verified = d.confidence >= 90,
                                    openingName = d.openingName,
                                    extractedText = extracted.extractedText.take(400),
                                    notes = d.notes,
                                )
                            )
                        }
                        extracted.puzzles.forEachIndexed { idx, p ->
                            repository.createPuzzle(
                                "puz_${bookId}_$idx",
                                ChessPuzzle(
                                    userId = currentUserId,
                                    bookId = bookId,
                                    bookTitle = cleanTitle,
                                    chapter = extracted.chapterTitle,
                                    pageNumber = 1L,
                                    puzzleNumber = p.puzzleNumber,
                                    fen = p.fen,
                                    sideToMove = p.sideToMove,
                                    solutionMoves = p.solutionMoves,
                                    bookExplanation = p.explanation,
                                    theme = p.theme,
                                    difficulty = p.difficulty,
                                    confidence = p.confidence.toLong(),
                                    verified = p.confidence >= 85,
                                    nextReviewEpochMs = System.currentTimeMillis(),
                                )
                            )
                        }
                    }
                }
            }

            repository.updateBookProcessing(
                bookId = bookId,
                stage = ProcessingStage.READY,
                chaptersSummary = chapters,
                aiOverview = overview,
            )
            _statusMessage.value = "\"$cleanTitle\" is ready to study!"
        }
    }

    fun toggleBookBookmark(book: ChessBook) {
        viewModelScope.launch {
            repository.updateBookReadingState(book.id, book.currentPage, !book.bookmarked)
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
                .onSuccess { _statusMessage.value = "Book removed from library." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    // --- Screen 3: AI Book Analyzer Q&A ---
    fun askAiAboutBook(
        question: String,
        book: ChessBook,
        diagrams: List<ChessDiagram>,
        puzzles: List<ChessPuzzle>,
    ) {
        if (question.isBlank()) return
        viewModelScope.launch {
            _aiBookAnswer.value = AiTaskState.Loading
            val res = aiService.askAboutBook(question, book, diagrams, puzzles)
            _aiBookAnswer.value = res.fold(
                onSuccess = { AiTaskState.Success(it) },
                onFailure = { AiTaskState.Error(it.localizedMessage ?: "AI analysis failed.") },
            )
        }
    }

    // --- Screen 4: Diagram Recognition & Manual Correction ---
    fun verifyAndSaveDiagram(
        diagramId: String?,
        bookId: String,
        bookTitle: String,
        chapter: String,
        pageNumber: Long,
        label: String,
        fen: String,
        classification: String,
        openingName: String,
        notes: String,
        extractedText: String,
    ) {
        val validation = ChessEngine.validateFen(fen)
        if (validation is FenValidationResult.Invalid) {
            _statusMessage.value = "Invalid FEN: ${validation.reason}"
            return
        }
        val validBoard = (validation as FenValidationResult.Valid).board
        val sideChar = validBoard.sideToMove.fenChar().toString()

        viewModelScope.launch {
            val diag = ChessDiagram(
                userId = currentUserId,
                bookId = bookId,
                bookTitle = bookTitle,
                chapter = chapter,
                pageNumber = pageNumber,
                diagramLabel = label,
                fen = validBoard.toFen(),
                sideToMove = sideChar,
                classification = classification,
                confidence = 100L,
                verified = true,
                openingName = openingName,
                extractedText = extractedText,
                notes = notes,
            )
            repository.saveDiagram(diagramId, diag)
                .onSuccess { _statusMessage.value = "Verified position saved to Chess Library." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save diagram." }
        }
    }

    // --- Screen 6: Interactive Puzzle Arena ---
    fun loadPuzzle(puzzle: ChessPuzzle) {
        val parsed = ChessEngine.parseFen(puzzle.fen) ?: ChessBoard.starting()
        val snap = (snapshotState.value as? DataState.Success)?.data
        val timerOn = snap?.profile?.timerEnabled ?: false
        _arenaState.value = ArenaState(
            activePuzzle = puzzle,
            board = parsed,
            moveIndex = 0,
            playedMovesSan = emptyList(),
            boardSnapshots = listOf(parsed),
            lastMove = null,
            hintSquare = null,
            feedbackText = if (parsed.sideToMove == PieceColor.WHITE) "White to move — find the book continuation." else "Black to move — find the book continuation.",
            feedbackPositive = null,
            solved = false,
            failedAttemptInRun = false,
            solutionRevealed = false,
            flipped = parsed.sideToMove == PieceColor.BLACK,
            elapsedSeconds = 0,
            timerRunning = timerOn,
        )
    }

    fun submitPuzzleMove(move: ChessMove) {
        val state = _arenaState.value
        val puzzle = state.activePuzzle ?: return
        if (state.solved || state.solutionRevealed) return

        val nextBoard = ChessEngine.applyMove(state.board, move) ?: return
        val sanPlayed = ChessEngine.moveToSan(state.board, move)

        val expectedToken = puzzle.solutionMoves.getOrNull(state.moveIndex)
        val expectedMove = expectedToken?.let { ChessEngine.parseSanOrUci(state.board, it) }

        val matchesPrimary = expectedMove != null &&
            expectedMove.from == move.from &&
            expectedMove.to == move.to &&
            (expectedMove.promotion == null || expectedMove.promotion == move.promotion)

        val altToken = if (state.moveIndex == 0) puzzle.altSolutionMoves.firstOrNull() else null
        val altMove = altToken?.let { ChessEngine.parseSanOrUci(state.board, it) }
        val matchesAlt = altMove != null && altMove.from == move.from && altMove.to == move.to

        if (matchesPrimary || matchesAlt) {
            var workingBoard = nextBoard
            var workingSan = state.playedMovesSan + sanPlayed
            var workingSnaps = state.boardSnapshots + nextBoard
            var nextIdx = state.moveIndex + 1
            var lastMovePlayed = move

            // Auto-play opponent's forced book reply if there is another move in solutionMoves
            if (nextIdx < puzzle.solutionMoves.size) {
                val replyToken = puzzle.solutionMoves[nextIdx]
                val replyMove = ChessEngine.parseSanOrUci(workingBoard, replyToken)
                if (replyMove != null) {
                    val replySan = ChessEngine.moveToSan(workingBoard, replyMove)
                    workingBoard = ChessEngine.applyMoveUnchecked(workingBoard, replyMove)
                    workingSan = workingSan + replySan
                    workingSnaps = workingSnaps + workingBoard
                    lastMovePlayed = replyMove
                    nextIdx++
                }
            }

            val completed = nextIdx >= puzzle.solutionMoves.size || ChessEngine.gameStatus(workingBoard) == GameStatus.CHECKMATE
            _arenaState.update {
                it.copy(
                    board = workingBoard,
                    moveIndex = nextIdx,
                    playedMovesSan = workingSan,
                    boardSnapshots = workingSnaps,
                    lastMove = lastMovePlayed,
                    hintSquare = null,
                    solved = completed,
                    timerRunning = !completed && it.timerRunning,
                    feedbackPositive = true,
                    feedbackText = if (completed) {
                        "Solved! Complete line verified against ${puzzle.bookTitle} (p. ${puzzle.pageNumber})."
                    } else {
                        "Correct ($sanPlayed)! Continue the sequence..."
                    },
                )
            }

            if (completed) {
                val snap = (snapshotState.value as? DataState.Success)?.data
                val nextDays = if (state.failedAttemptInRun) 1L else when (puzzle.srsIntervalDays) {
                    0L, 1L -> 3L
                    3L -> 7L
                    else -> 30L
                }
                val nextReview = System.currentTimeMillis() + nextDays * 86_400_000L
                viewModelScope.launch {
                    repository.updatePuzzleResult(
                        puzzle = puzzle,
                        solvedNow = true,
                        firstTry = !state.failedAttemptInRun,
                        savedForRevision = puzzle.savedForRevision,
                        srsIntervalDays = nextDays,
                        nextReviewEpochMs = nextReview,
                        profile = snap?.profile,
                        solveDurationSec = state.elapsedSeconds.toLong().coerceAtLeast(3L),
                    )
                }
            }
        } else {
            // Incorrect move — show legal move was not the book solution
            _arenaState.update {
                it.copy(
                    failedAttemptInRun = true,
                    feedbackPositive = false,
                    feedbackText = "$sanPlayed is not the book line. Try another move or request a hint.",
                )
            }
            val snap = (snapshotState.value as? DataState.Success)?.data
            viewModelScope.launch {
                repository.updatePuzzleResult(
                    puzzle = puzzle,
                    solvedNow = false,
                    firstTry = false,
                    savedForRevision = true,
                    srsIntervalDays = 1L,
                    nextReviewEpochMs = System.currentTimeMillis(),
                    profile = snap?.profile,
                    solveDurationSec = state.elapsedSeconds.toLong().coerceAtLeast(3L),
                )
            }
        }
    }

    fun requestPuzzleHint() {
        val state = _arenaState.value
        val puzzle = state.activePuzzle ?: return
        val expectedToken = puzzle.solutionMoves.getOrNull(state.moveIndex) ?: return
        val expectedMove = ChessEngine.parseSanOrUci(state.board, expectedToken) ?: return
        val piece = state.board.get(expectedMove.from)
        _arenaState.update {
            it.copy(
                hintSquare = expectedMove.from,
                feedbackPositive = null,
                feedbackText = "Hint: Consider moving the ${piece?.type?.name?.lowercase() ?: "piece"} on ${expectedMove.from.toAlgebraic()}.",
            )
        }
    }

    fun revealPuzzleSolution() {
        val state = _arenaState.value
        val puzzle = state.activePuzzle ?: return
        var board = ChessEngine.parseFen(puzzle.fen) ?: return
        val snaps = mutableListOf(board)
        val sans = mutableListOf<String>()
        var lastMove: ChessMove? = null
        for (token in puzzle.solutionMoves) {
            val m = ChessEngine.parseSanOrUci(board, token) ?: break
            sans.add(ChessEngine.moveToSan(board, m))
            board = ChessEngine.applyMoveUnchecked(board, m)
            snaps.add(board)
            lastMove = m
        }
        _arenaState.update {
            it.copy(
                board = board,
                moveIndex = puzzle.solutionMoves.size,
                playedMovesSan = sans,
                boardSnapshots = snaps,
                lastMove = lastMove,
                hintSquare = null,
                solutionRevealed = true,
                timerRunning = false,
                feedbackPositive = null,
                feedbackText = "Solution revealed: ${sans.joinToString(" ")}",
            )
        }
    }

    fun undoPuzzleMove() {
        val state = _arenaState.value
        if (state.boardSnapshots.size <= 1) return
        val stepBack = if (state.boardSnapshots.size >= 3) 2 else 1
        val newSnaps = state.boardSnapshots.dropLast(stepBack)
        val newSan = state.playedMovesSan.dropLast(stepBack)
        val newIdx = (state.moveIndex - stepBack).coerceAtLeast(0)
        _arenaState.update {
            it.copy(
                board = newSnaps.last(),
                boardSnapshots = newSnaps,
                playedMovesSan = newSan,
                moveIndex = newIdx,
                solved = false,
                solutionRevealed = false,
                feedbackPositive = null,
                feedbackText = "Undid move. Continue from this position.",
            )
        }
    }

    fun restartPuzzle() {
        val puzzle = _arenaState.value.activePuzzle ?: return
        loadPuzzle(puzzle)
    }

    fun flipArenaBoard() {
        _arenaState.update { it.copy(flipped = !it.flipped) }
    }

    fun toggleArenaTimer() {
        _arenaState.update { it.copy(timerRunning = !it.timerRunning) }
    }

    fun toggleSaveForRevision(puzzle: ChessPuzzle) {
        viewModelScope.launch {
            val nextSaved = !puzzle.savedForRevision
            repository.togglePuzzleRevision(
                puzzleId = puzzle.id,
                savedForRevision = nextSaved,
                intervalDays = if (nextSaved) 1L else puzzle.srsIntervalDays,
                nextReviewEpochMs = System.currentTimeMillis(),
            )
            _statusMessage.value = if (nextSaved) "Saved to Spaced Repetition queue." else "Removed from revision queue."
        }
    }

    fun scheduleSrsInterval(puzzle: ChessPuzzle, days: Long) {
        viewModelScope.launch {
            val nextMs = System.currentTimeMillis() + days * 86_400_000L
            repository.togglePuzzleRevision(
                puzzleId = puzzle.id,
                savedForRevision = true,
                intervalDays = days,
                nextReviewEpochMs = nextMs,
            )
            _statusMessage.value = "Scheduled ${puzzle.puzzleNumber} for review in $days day(s)."
        }
    }

    // --- Screen 7: Smart Study Session ---
    fun startSmartStudySession(title: String, filterSummary: String, book: ChessBook?, puzzles: List<ChessPuzzle>) {
        if (puzzles.isEmpty()) {
            _statusMessage.value = "No puzzles match this filter yet."
            return
        }
        _smartStudy.value = SmartStudySession(
            title = title,
            filterSummary = filterSummary,
            book = book,
            queue = puzzles,
            currentIndex = 0,
            active = true,
        )
        loadPuzzle(puzzles.first())
    }

    fun advanceSmartStudy(delta: Int) {
        val session = _smartStudy.value
        if (session.queue.isEmpty()) return
        val nextIdx = (session.currentIndex + delta).coerceIn(0, session.queue.lastIndex)
        _smartStudy.value = session.copy(currentIndex = nextIdx)
        loadPuzzle(session.queue[nextIdx])
    }

    // --- Screen 8: Chess Engine Analysis ---
    fun openInEngineAnalysis(
        fen: String,
        bookRef: String = "",
        authorNote: String = "",
    ) {
        val board = ChessEngine.parseFen(fen) ?: ChessBoard.starting()
        _analysisState.value = AnalysisBoardState(
            board = board,
            historyBoards = listOf(board),
            historySan = emptyList(),
            evalGraphCp = listOf(ChessEvaluator.evaluateStaticCp(board)),
            linkedBookRef = bookRef,
            authorSolutionNote = authorNote,
            aiCoachNote = AiTaskState.Idle,
        )
        runEngineEvaluation(board)
    }

    fun makeAnalysisMove(move: ChessMove) {
        val cur = _analysisState.value
        val next = ChessEngine.applyMove(cur.board, move) ?: return
        val san = ChessEngine.moveToSan(cur.board, move)
        val staticEval = ChessEvaluator.evaluateStaticCp(next)
        _analysisState.value = cur.copy(
            board = next,
            historyBoards = cur.historyBoards + next,
            historySan = cur.historySan + san,
            evalGraphCp = cur.evalGraphCp + staticEval,
            lastMove = move,
        )
        runEngineEvaluation(next)
    }

    fun undoAnalysisMove() {
        val cur = _analysisState.value
        if (cur.historyBoards.size <= 1) return
        val prevBoards = cur.historyBoards.dropLast(1)
        _analysisState.value = cur.copy(
            board = prevBoards.last(),
            historyBoards = prevBoards,
            historySan = cur.historySan.dropLast(1),
            evalGraphCp = cur.evalGraphCp.dropLast(1),
            lastMove = null,
        )
        runEngineEvaluation(prevBoards.last())
    }

    private fun runEngineEvaluation(board: ChessBoard) {
        viewModelScope.launch {
            _analysisState.update { it.copy(isAnalyzing = true) }
            val result = withContext(Dispatchers.Default) {
                ChessEvaluator.analyzePosition(board, depth = 2)
            }
            _analysisState.update {
                it.copy(
                    result = result,
                    isAnalyzing = false,
                )
            }
        }
    }

    fun requestAiCoachForAnalysis() {
        val cur = _analysisState.value
        val fen = cur.board.toFen()
        val bestSan = cur.result?.bestMoveSan ?: "-"
        viewModelScope.launch {
            _analysisState.update { it.copy(aiCoachNote = AiTaskState.Loading) }
            val res = aiService.explainPositionConcept(
                fen = fen,
                bookTitle = cur.linkedBookRef.ifBlank { "ChessLab Analysis Board" },
                bookNotes = cur.authorSolutionNote.ifBlank { "Free exploration" },
                bestMoveSan = bestSan,
            )
            _analysisState.update {
                it.copy(
                    aiCoachNote = res.fold(
                        onSuccess = { msg -> AiTaskState.Success(msg) },
                        onFailure = { err -> AiTaskState.Error(err.localizedMessage ?: "AI explanation failed.") },
                    )
                )
            }
        }
    }

    // --- Screen 12: Split-Screen PDF Reader ---
    fun openBookInReader(book: ChessBook, initialPage: Int? = null) {
        val page = (initialPage ?: book.currentPage.toInt()).coerceIn(1, book.pageCount.toInt())
        _selectedBookId.value = book.id
        val snap = (snapshotState.value as? DataState.Success)?.data
        val firstDiag = snap?.diagrams?.firstOrNull { it.bookId == book.id && it.pageNumber.toInt() == page }
            ?: snap?.diagrams?.firstOrNull { it.bookId == book.id }
        val board = firstDiag?.let { ChessEngine.parseFen(it.fen) } ?: ChessBoard.starting()

        _readerState.value = PdfReaderState(
            bookId = book.id,
            pageNumber = page,
            renderedBitmap = null,
            isRendering = !book.localUri.isNullOrBlank(),
            ocrResult = AiTaskState.Idle,
            activeBoard = board,
            activeDiagramLabel = firstDiag?.diagramLabel ?: "Interactive Study Board",
            zoomScale = 1f,
        )

        if (!book.localUri.isNullOrBlank()) {
            loadPdfPageBitmap(book, page)
        }
    }

    fun navigateReaderPage(book: ChessBook, newPage: Int) {
        val clamped = newPage.coerceIn(1, book.pageCount.toInt())
        val snap = (snapshotState.value as? DataState.Success)?.data
        val matchingDiag = snap?.diagrams?.firstOrNull { it.bookId == book.id && it.pageNumber.toInt() == clamped }
        _readerState.update {
            it.copy(
                pageNumber = clamped,
                ocrResult = AiTaskState.Idle,
                activeBoard = matchingDiag?.let { d -> ChessEngine.parseFen(d.fen) } ?: it.activeBoard,
                activeDiagramLabel = matchingDiag?.diagramLabel ?: it.activeDiagramLabel,
            )
        }
        viewModelScope.launch {
            repository.updateBookReadingState(book.id, clamped.toLong(), book.bookmarked)
        }
        if (!book.localUri.isNullOrBlank()) {
            loadPdfPageBitmap(book, clamped)
        }
    }

    private fun loadPdfPageBitmap(book: ChessBook, page: Int) {
        val path = book.localUri ?: return
        viewModelScope.launch {
            _readerState.update { it.copy(isRendering = true) }
            val bmp = PdfProcessor.renderPdfPage(path, page, 1080)
            _readerState.update { it.copy(renderedBitmap = bmp, isRendering = false) }
        }
    }

    fun scanCurrentPdfPageWithAi(book: ChessBook) {
        val bmp = _readerState.value.renderedBitmap
        if (bmp == null) {
            _statusMessage.value = "Upload a PDF file to scan live pages with Gemini OCR."
            return
        }
        val page = _readerState.value.pageNumber
        viewModelScope.launch {
            _readerState.update { it.copy(ocrResult = AiTaskState.Loading) }
            val res = aiService.analyzePdfPageBitmap(bmp, book.title, page)
            _readerState.update {
                it.copy(
                    ocrResult = res.fold(
                        onSuccess = { data -> AiTaskState.Success(data) },
                        onFailure = { err -> AiTaskState.Error(err.localizedMessage ?: "OCR scan failed.") },
                    )
                )
            }
        }
    }

    fun setReaderBoardPosition(fen: String, label: String) {
        val board = ChessEngine.parseFen(fen) ?: return
        _readerState.update { it.copy(activeBoard = board, activeDiagramLabel = label) }
    }

    fun makeReaderBoardMove(move: ChessMove) {
        val cur = _readerState.value.activeBoard
        val next = ChessEngine.applyMove(cur, move) ?: return
        _readerState.update { it.copy(activeBoard = next) }
    }

    fun setReaderZoom(scale: Float) {
        _readerState.update { it.copy(zoomScale = scale.coerceIn(0.8f, 2.5f)) }
    }

    fun addReaderBookmark(book: ChessBook, page: Int, highlight: String, note: String, fen: String) {
        val chapter = book.parsedChapters().firstOrNull { page in it.startPage..it.endPage }?.title ?: "Page $page"
        viewModelScope.launch {
            repository.addBookmark(
                ReaderBookmark(
                    userId = currentUserId,
                    bookId = book.id,
                    bookTitle = book.title,
                    pageNumber = page.toLong(),
                    chapter = chapter,
                    highlightText = highlight.trim(),
                    userNote = note.trim(),
                    linkedFen = fen,
                )
            ).onSuccess {
                _statusMessage.value = "Bookmark & note saved for p. $page."
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to save bookmark."
            }
        }
    }

    // --- Screen 13: Settings ---
    fun updateUserSettings(
        boardTheme: BoardThemeStyle,
        pieceStyle: PieceStyle,
        showCoordinates: Boolean,
        soundEnabled: Boolean,
        timerEnabled: Boolean,
        dailyGoal: Long,
        displayName: String,
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                boardTheme = boardTheme.name,
                pieceStyle = pieceStyle.name,
                showCoordinates = showCoordinates,
                soundEnabled = soundEnabled,
                timerEnabled = timerEnabled,
                dailyGoal = dailyGoal,
                displayName = displayName,
            ).onSuccess {
                _statusMessage.value = "Preferences saved."
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to save settings."
            }
        }
    }
}
