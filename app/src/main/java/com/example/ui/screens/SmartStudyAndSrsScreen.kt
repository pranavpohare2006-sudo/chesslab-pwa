package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessMove
import com.example.chess.PieceStyle
import com.example.data.ChessBook
import com.example.viewmodel.ChessLabSnapshot
import com.example.data.ChessPuzzle
import com.example.ui.components.ChessCard
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.ProvenanceChip
import com.example.ui.components.ProvenanceType
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.viewmodel.ArenaState
import com.example.viewmodel.SmartStudySession

@Composable
fun SmartStudyScreen(
    snapshot: ChessLabSnapshot,
    session: SmartStudySession,
    arenaState: ArenaState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    onStartSession: (String, String, ChessBook?, List<ChessPuzzle>) -> Unit,
    onAdvanceSession: (Int) -> Unit,
    onMakeMove: (ChessMove) -> Unit,
) {
    var selectedMode by remember { mutableStateOf("UNSOLVED") }
    var selectedBookId by remember { mutableStateOf(snapshot.books.firstOrNull()?.id) }
    var selectedChapter by remember { mutableStateOf("ALL") }
    var selectedTheme by remember { mutableStateOf("ALL") }

    val selectedBook = snapshot.books.firstOrNull { it.id == selectedBookId }
    val allThemes = remember(snapshot.puzzles) { snapshot.puzzles.map { it.theme }.distinct() }
    val chapters = selectedBook?.parsedChapters()?.map { it.title } ?: emptyList()

    val matchedQueue = remember(snapshot.puzzles, selectedMode, selectedBookId, selectedChapter, selectedTheme) {
        val base = when (selectedMode) {
            "ENTIRE_BOOK" -> snapshot.puzzles.filter { it.bookId == selectedBookId }
            "CHAPTER" -> snapshot.puzzles.filter {
                it.bookId == selectedBookId && (selectedChapter == "ALL" || it.chapter == selectedChapter)
            }
            "UNSOLVED" -> snapshot.puzzles.filter { !it.solved }
            "INCORRECT" -> snapshot.puzzles.filter { it.incorrectCount > 0L }
            "DIFFICULT" -> snapshot.puzzles.filter { it.difficulty in listOf("ADVANCED", "MASTER") }
            "THEME" -> snapshot.puzzles.filter { selectedTheme == "ALL" || it.theme == selectedTheme }
            "COLLECTION" -> snapshot.puzzles.filter { it.savedForRevision }
            else -> snapshot.puzzles.shuffled()
        }
        base
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("smart_study_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Smart Study Mode",
                subtitle = "Build targeted reading + explanation + puzzle training sessions",
            )
        }

        // Study Filter Builder
        item {
            ChessCard {
                Text("Study Scope", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(8.dp))
                val modes = listOf(
                    "ENTIRE_BOOK" to "Entire Book",
                    "CHAPTER" to "Specific Chapter",
                    "UNSOLVED" to "Unsolved",
                    "INCORRECT" to "Incorrectly Solved",
                    "DIFFICULT" to "Difficult",
                    "RANDOM" to "Random Mix",
                    "THEME" to "Tactical Themes",
                    "COLLECTION" to "Saved Collection",
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(modes) { (key, label) ->
                        FilterChip(
                            selected = selectedMode == key,
                            onClick = { selectedMode = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }

                if (selectedMode == "ENTIRE_BOOK" || selectedMode == "CHAPTER") {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(snapshot.books) { book ->
                            FilterChip(
                                selected = selectedBookId == book.id,
                                onClick = {
                                    selectedBookId = book.id
                                    selectedChapter = "ALL"
                                },
                                label = { Text(book.title) },
                            )
                        }
                    }
                }
                if (selectedMode == "CHAPTER" && chapters.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ALL") + chapters) { ch ->
                            FilterChip(
                                selected = selectedChapter == ch,
                                onClick = { selectedChapter = ch },
                                label = { Text(ch) },
                            )
                        }
                    }
                }
                if (selectedMode == "THEME" && allThemes.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ALL") + allThemes) { t ->
                            FilterChip(
                                selected = selectedTheme == t,
                                onClick = { selectedTheme = t },
                                label = { Text(t) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${matchedQueue.size} exercises matched",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricLime,
                    )
                    Button(
                        onClick = {
                            val title = modes.firstOrNull { it.first == selectedMode }?.second ?: "Study Session"
                            onStartSession(title, "${matchedQueue.size} items", selectedBook, matchedQueue)
                        },
                        enabled = matchedQueue.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                        modifier = Modifier.testTag("start_study_session_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Study Session", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Active Session Player (Reading + Explanation + Interactive Puzzle)
        if (session.active && arenaState.activePuzzle != null) {
            val active = arenaState.activePuzzle
            item {
                ChessCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Active Session: ${session.title}", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                            Text("Exercise ${session.currentIndex + 1} of ${session.queue.size} • ${active.bookTitle}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onAdvanceSession(-1) },
                                enabled = session.currentIndex > 0,
                            ) { Text("Prev") }
                            Button(
                                onClick = { onAdvanceSession(1) },
                                enabled = session.currentIndex < session.queue.lastIndex,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                            ) { Text("Next") }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    ProvenanceChip(ProvenanceType.BOOK_EXTRACTED)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${active.chapter} (p. ${active.pageNumber}) — Concept: ${active.theme}",
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryText,
                    )
                    Text(
                        session.book?.aiOverview ?: active.bookExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )

                    Spacer(Modifier.height(12.dp))
                    InteractiveChessboard(
                        board = arenaState.board,
                        flipped = arenaState.flipped,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        showCoordinates = showCoordinates,
                        lastMove = arenaState.lastMove,
                        interactive = !arenaState.solved,
                        onMove = onMakeMove,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(arenaState.feedbackText, style = MaterialTheme.typography.bodySmall, color = ElectricLime)
                }
            }
        }
    }
}

@Composable
fun SpacedRepetitionScreen(
    snapshot: ChessLabSnapshot,
    onSolveNow: (ChessPuzzle) -> Unit,
    onScheduleInterval: (ChessPuzzle, Long) -> Unit,
) {
    val now = System.currentTimeMillis()
    val revisionQueue = snapshot.puzzles.filter { it.savedForRevision || it.incorrectCount > 0L || it.nextReviewEpochMs <= now }
    val themeWeaknesses = snapshot.puzzles
        .groupBy { it.theme }
        .map { (theme, list) ->
            val mistakes = list.sumOf { it.incorrectCount.toInt() }
            val unsolved = list.count { !it.solved }
            Triple(theme, mistakes, unsolved)
        }
        .sortedByDescending { it.second * 2 + it.third }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("spaced_repetition_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Spaced Repetition Engine",
                subtitle = "1d / 3d / 7d / 30d adaptive review scheduling & weakness tracking",
            )
        }

        // Recurring Tactical Weaknesses
        item {
            ChessCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning)
                    Text("Recurring Tactical Weaknesses", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                }
                Spacer(Modifier.height(10.dp))
                themeWeaknesses.take(4).forEach { (theme, mistakes, unsolved) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(theme, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (mistakes > 0) TagPill("$mistakes mistakes", color = CrimsonError)
                            TagPill("$unsolved pending", color = SkyInfo)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Daily Revision Queue (${revisionQueue.size})",
                subtitle = "Adjust review intervals after solving or self-grading",
            )
        }

        items(revisionQueue, key = { it.id }) { puzzle ->
            val isDue = puzzle.nextReviewEpochMs <= now
            ChessCard(highlightBorder = isDue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${puzzle.puzzleNumber} — ${puzzle.theme}", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text("${puzzle.bookTitle} • p. ${puzzle.pageNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagPill(if (isDue) "Due Today" else "Interval: ${puzzle.srsIntervalDays}d", color = if (isDue) AmberWarning else ElectricLime)
                            if (puzzle.incorrectCount > 0) TagPill("${puzzle.incorrectCount} misses", color = CrimsonError)
                        }
                    }
                    Button(
                        onClick = { onSolveNow(puzzle) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    ) {
                        Text("Solve")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1L, 3L, 7L, 30L).forEach { days ->
                        OutlinedButton(
                            onClick = { onScheduleInterval(puzzle, days) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            Text("${days}d", style = MaterialTheme.typography.labelSmall, color = if (puzzle.srsIntervalDays == days) ElectricLime else SlateMuted)
                        }
                    }
                }
            }
        }
    }
}
