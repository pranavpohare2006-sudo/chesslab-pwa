package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChessLabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing ChessLab data.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.GET, path, userId)
                }
        )
    }

    fun observeBooks(userId: String): Flow<List<ChessBook>> = flow {
        val path = "users/$userId/books"
        emitAll(
            db.collection("users").document(userId).collection("books")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChessBook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.LIST, path, userId)
                }
        )
    }

    fun observeDiagrams(userId: String): Flow<List<ChessDiagram>> = flow {
        val path = "users/$userId/diagrams"
        emitAll(
            db.collection("users").document(userId).collection("diagrams")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChessDiagram::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.verified }
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.LIST, path, userId)
                }
        )
    }

    fun observePuzzles(userId: String): Flow<List<ChessPuzzle>> = flow {
        val path = "users/$userId/puzzles"
        emitAll(
            db.collection("users").document(userId).collection("puzzles")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChessPuzzle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.pageNumber }
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.LIST, path, userId)
                }
        )
    }

    fun observeBookmarks(userId: String): Flow<List<ReaderBookmark>> = flow {
        val path = "users/$userId/bookmarks"
        emitAll(
            db.collection("users").document(userId).collection("bookmarks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReaderBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndThrow(error, OperationType.LIST, path, userId)
                }
        )
    }

    private fun unwrapAndThrow(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureInitializedForUser(userId: String, displayName: String): Result<Unit> {
        val userRef = db.collection("users").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }

            val profileSnap = userRef.get().await()
            if (!profileSnap.exists()) {
                val starterProfile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Chess Scholar" },
                    rating = 1480L,
                    streakDays = 5L,
                    puzzlesAttempted = 14L,
                    puzzlesSolved = 11L,
                    firstTrySolves = 9L,
                    avgSolveTimeSec = 26L,
                )
                userRef.set(starterProfile.toCreateMap()).await()
            }

            val booksSnap = userRef.collection("books").limit(1).get().await()
            if (booksSnap.isEmpty) {
                val batch = db.batch()
                StarterContent.starterBooks(uid).forEach { (id, book) ->
                    batch.set(userRef.collection("books").document(id), book.toCreateMap())
                }
                StarterContent.starterDiagrams(uid).forEach { (id, diag) ->
                    batch.set(userRef.collection("diagrams").document(id), diag.toCreateMap())
                }
                StarterContent.starterPuzzles(uid).forEach { (id, puz) ->
                    batch.set(userRef.collection("puzzles").document(id), puz.toCreateMap())
                }
                StarterContent.starterBookmarks(uid).forEach { (id, bm) ->
                    batch.set(userRef.collection("bookmarks").document(id), bm.toCreateMap())
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun createBook(bookId: String, book: ChessBook): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/books/$bookId"
        return try {
            val uid = requireUserId()
            val cleanId = sanitizeId(bookId)
            val ref = db.collection("users").document(uid).collection("books").document(cleanId)
            path = ref.path
            ref.set(book.copy(userId = uid).toCreateMap()).await()
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBookProcessing(
        bookId: String,
        stage: ProcessingStage,
        chaptersSummary: List<String>? = null,
        aiOverview: String? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/books/$bookId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("books").document(bookId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "processingStage" to stage.name,
                "processingProgress" to stage.progressPercent.toLong(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (chaptersSummary != null) updates["chaptersSummary"] = chaptersSummary.take(40)
            if (aiOverview != null) updates["aiOverview"] = aiOverview.take(4000)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBookReadingState(bookId: String, currentPage: Long, bookmarked: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/books/$bookId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("books").document(bookId)
            path = ref.path
            ref.update(
                mapOf(
                    "currentPage" to currentPage.coerceIn(1L, 5000L),
                    "bookmarked" to bookmarked,
                    "lastReadAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBook(bookId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/books/$bookId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("books").document(bookId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDiagram(diagramId: String?, diagram: ChessDiagram): Result<String> {
        val docId = sanitizeId(diagramId ?: "diag_${System.currentTimeMillis()}")
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagrams/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("diagrams").document(docId)
            path = ref.path
            if (diagramId == null) {
                ref.set(diagram.copy(userId = uid).toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "chapter" to diagram.chapter.take(200),
                        "diagramLabel" to diagram.diagramLabel.take(80),
                        "fen" to diagram.fen.take(160),
                        "sideToMove" to if (diagram.sideToMove == "b") "b" else "w",
                        "classification" to diagram.classification,
                        "confidence" to diagram.confidence.coerceIn(0L, 100L),
                        "verified" to diagram.verified,
                        "openingName" to diagram.openingName.take(140),
                        "extractedText" to diagram.extractedText.take(4000),
                        "notes" to diagram.notes.take(4000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createPuzzle(puzzleId: String, puzzle: ChessPuzzle): Result<String> {
        val docId = sanitizeId(puzzleId)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/puzzles/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("puzzles").document(docId)
            path = ref.path
            ref.set(puzzle.copy(userId = uid).toCreateMap()).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePuzzleResult(
        puzzle: ChessPuzzle,
        solvedNow: Boolean,
        firstTry: Boolean,
        savedForRevision: Boolean,
        srsIntervalDays: Long,
        nextReviewEpochMs: Long,
        profile: UserProfile?,
        solveDurationSec: Long,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/puzzles/${puzzle.id}"
        return try {
            val uid = requireUserId()
            val puzzleRef = db.collection("users").document(uid).collection("puzzles").document(puzzle.id)
            path = puzzleRef.path
            val batch = db.batch()
            batch.update(
                puzzleRef,
                mapOf(
                    "solved" to (puzzle.solved || solvedNow),
                    "solvedFirstTry" to (puzzle.solvedFirstTry || firstTry),
                    "incorrectCount" to if (solvedNow) puzzle.incorrectCount else puzzle.incorrectCount + 1L,
                    "savedForRevision" to savedForRevision,
                    "srsIntervalDays" to srsIntervalDays.coerceIn(0L, 365L),
                    "nextReviewEpochMs" to nextReviewEpochMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (profile != null) {
                val userRef = db.collection("users").document(uid)
                val newAttempted = profile.puzzlesAttempted + 1L
                val newSolved = if (solvedNow) profile.puzzlesSolved + 1L else profile.puzzlesSolved
                val newFirstTry = if (solvedNow && firstTry) profile.firstTrySolves + 1L else profile.firstTrySolves
                val newRating = (profile.rating + if (solvedNow) (if (firstTry) 12L else 6L) else -8L).coerceIn(400L, 3200L)
                val weekly = profile.weeklySolved.toMutableList()
                while (weekly.size < 7) weekly.add(0L)
                if (solvedNow) weekly[weekly.lastIndex] = weekly.last() + 1L
                val history = profile.ratingHistory.toMutableList()
                if (history.isEmpty()) history.add(newRating) else history[history.lastIndex] = newRating
                val avgTime = ((profile.avgSolveTimeSec * profile.puzzlesAttempted + solveDurationSec) / newAttempted.coerceAtLeast(1L)).coerceIn(3L, 600L)

                batch.update(
                    userRef,
                    mapOf(
                        "rating" to newRating,
                        "puzzlesAttempted" to newAttempted,
                        "puzzlesSolved" to newSolved,
                        "firstTrySolves" to newFirstTry,
                        "avgSolveTimeSec" to avgTime,
                        "weeklySolved" to weekly.take(7),
                        "ratingHistory" to history.take(12),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePuzzleRevision(puzzleId: String, savedForRevision: Boolean, intervalDays: Long, nextReviewEpochMs: Long): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/puzzles/$puzzleId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("puzzles").document(puzzleId)
            path = ref.path
            ref.update(
                mapOf(
                    "savedForRevision" to savedForRevision,
                    "srsIntervalDays" to intervalDays.coerceIn(0L, 365L),
                    "nextReviewEpochMs" to nextReviewEpochMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBookmark(bookmark: ReaderBookmark): Result<Unit> {
        val docId = sanitizeId("bm_${System.currentTimeMillis()}")
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = ref.path
            ref.set(bookmark.copy(userId = uid).toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        boardTheme: String,
        pieceStyle: String,
        showCoordinates: Boolean,
        soundEnabled: Boolean,
        timerEnabled: Boolean,
        dailyGoal: Long,
        displayName: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "boardTheme" to boardTheme,
                    "pieceStyle" to pieceStyle,
                    "showCoordinates" to showCoordinates,
                    "soundEnabled" to soundEnabled,
                    "timerEnabled" to timerEnabled,
                    "dailyGoal" to dailyGoal.coerceIn(1L, 200L),
                    "displayName" to displayName.take(80).ifBlank { "Chess Scholar" },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "id_${System.currentTimeMillis()}" }
    }
}
