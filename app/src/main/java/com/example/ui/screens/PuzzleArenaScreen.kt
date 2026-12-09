package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessMove
import com.example.chess.PieceColor
import com.example.chess.PieceStyle
import com.example.viewmodel.ChessLabSnapshot
import com.example.data.ChessPuzzle
import com.example.ui.components.ChessCard
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.ProvenanceChip
import com.example.ui.components.ProvenanceType
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceBorder
import com.example.viewmodel.ArenaState

@Composable
fun PuzzleArenaScreen(
    snapshot: ChessLabSnapshot,
    arenaState: ArenaState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    isWideLayout: Boolean,
    onSelectPuzzle: (ChessPuzzle) -> Unit,
    onMakeMove: (ChessMove) -> Unit,
    onHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleTimer: () -> Unit,
    onToggleRevision: (ChessPuzzle) -> Unit,
    onOpenEngineAnalysis: (ChessPuzzle) -> Unit,
) {
    val puzzles = snapshot.puzzles
    var selectedBookFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(puzzles) {
        if (arenaState.activePuzzle == null && puzzles.isNotEmpty()) {
            onSelectPuzzle(puzzles.firstOrNull { !it.solved } ?: puzzles.first())
        }
    }

    val filteredPuzzles = remember(puzzles, selectedBookFilter) {
        if (selectedBookFilter == "ALL") puzzles else puzzles.filter { it.bookId == selectedBookFilter }
    }

    val active = arenaState.activePuzzle

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("puzzle_arena_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Puzzle Extraction & Interactive Arena",
                subtitle = "Legal multi-move book exercises with hints, solutions, and confidence scores",
            )
        }

        // Extracted Puzzle Selector Strip (Screen 5 metadata)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedBookFilter == "ALL",
                        onClick = { selectedBookFilter = "ALL" },
                        label = { Text("All (${puzzles.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                    )
                }
                items(snapshot.books) { book ->
                    FilterChip(
                        selected = selectedBookFilter == book.id,
                        onClick = { selectedBookFilter = book.id },
                        label = { Text(book.title) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredPuzzles, key = { it.id }) { p ->
                    val isSelected = active?.id == p.id
                    Surface(
                        onClick = { onSelectPuzzle(p) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) LimeContainer else CardSurfaceHigh,
                        border = BorderStroke(1.dp, if (isSelected) ElectricLime else SurfaceBorder),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(p.puzzleNumber, style = MaterialTheme.typography.titleSmall, color = if (isSelected) ElectricLime else IvoryText)
                                if (p.solved) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Solved", tint = EmeraldSuccess, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(p.theme, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            Text("${p.bookTitle.take(18)} • p.${p.pageNumber}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }
                    }
                }
            }
        }

        if (active == null) {
            item {
                ChessCard { Text("Select or upload a book to extract puzzles.", color = SlateMuted) }
            }
            return@LazyColumn
        }

        // Main Interactive Arena Layout
        item {
            if (isWideLayout) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1.1f)) {
                        ArenaBoardCard(
                            active = active,
                            arenaState = arenaState,
                            boardTheme = boardTheme,
                            pieceStyle = pieceStyle,
                            showCoordinates = showCoordinates,
                            onMakeMove = onMakeMove,
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArenaControlsCard(
                            active = active,
                            arenaState = arenaState,
                            filteredPuzzles = filteredPuzzles,
                            onSelectPuzzle = onSelectPuzzle,
                            onHint = onHint,
                            onRevealSolution = onRevealSolution,
                            onUndo = onUndo,
                            onRestart = onRestart,
                            onFlipBoard = onFlipBoard,
                            onToggleTimer = onToggleTimer,
                            onToggleRevision = onToggleRevision,
                            onOpenEngineAnalysis = onOpenEngineAnalysis,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArenaBoardCard(
                        active = active,
                        arenaState = arenaState,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        showCoordinates = showCoordinates,
                        onMakeMove = onMakeMove,
                    )
                    ArenaControlsCard(
                        active = active,
                        arenaState = arenaState,
                        filteredPuzzles = filteredPuzzles,
                        onSelectPuzzle = onSelectPuzzle,
                        onHint = onHint,
                        onRevealSolution = onRevealSolution,
                        onUndo = onUndo,
                        onRestart = onRestart,
                        onFlipBoard = onFlipBoard,
                        onToggleTimer = onToggleTimer,
                        onToggleRevision = onToggleRevision,
                        onOpenEngineAnalysis = onOpenEngineAnalysis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArenaBoardCard(
    active: ChessPuzzle,
    arenaState: ArenaState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    onMakeMove: (ChessMove) -> Unit,
) {
    ChessCard(highlightBorder = arenaState.solved) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${active.puzzleNumber} • ${active.theme}", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Text("${active.bookTitle} • ${active.chapter} • p. ${active.pageNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ConfidenceBadge(active.confidence.toInt(), active.verified)
        }

        Spacer(Modifier.height(10.dp))

        InteractiveChessboard(
            board = arenaState.board,
            flipped = arenaState.flipped,
            boardTheme = boardTheme,
            pieceStyle = pieceStyle,
            showCoordinates = showCoordinates,
            lastMove = arenaState.lastMove,
            hintSquare = arenaState.hintSquare,
            interactive = !arenaState.solved && !arenaState.solutionRevealed,
            onMove = onMakeMove,
            modifier = Modifier.fillMaxWidth(),
            testTag = "puzzle_arena_board",
        )

        Spacer(Modifier.height(10.dp))

        val bannerColor = when (arenaState.feedbackPositive) {
            true -> EmeraldSuccess.copy(alpha = 0.16f)
            false -> CrimsonError.copy(alpha = 0.16f)
            null -> CardSurfaceHigh
        }
        val textColor = when (arenaState.feedbackPositive) {
            true -> EmeraldSuccess
            false -> CrimsonError
            null -> IvoryText
        }
        Surface(
            color = bannerColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = arenaState.feedbackText,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor,
                    modifier = Modifier.weight(1f),
                )
                TagPill(
                    text = if (arenaState.board.sideToMove == PieceColor.WHITE) "White Turn" else "Black Turn",
                    color = ElectricLime,
                )
            }
        }
    }
}

@Composable
private fun ArenaControlsCard(
    active: ChessPuzzle,
    arenaState: ArenaState,
    filteredPuzzles: List<ChessPuzzle>,
    onSelectPuzzle: (ChessPuzzle) -> Unit,
    onHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onFlipBoard: () -> Unit,
    onToggleTimer: () -> Unit,
    onToggleRevision: (ChessPuzzle) -> Unit,
    onOpenEngineAnalysis: (ChessPuzzle) -> Unit,
) {
    ChessCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TagPill(active.difficulty, color = SkyInfo)
                val mins = arenaState.elapsedSeconds / 60
                val secs = arenaState.elapsedSeconds % 60
                Surface(
                    onClick = onToggleTimer,
                    color = CardSurfaceHigh,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = "Toggle timer", tint = if (arenaState.timerRunning) ElectricLime else SlateMuted, modifier = Modifier.size(14.dp))
                        Text("%02d:%02d".format(mins, secs), style = MaterialTheme.typography.labelSmall, color = IvoryText)
                    }
                }
            }
            Row {
                IconButton(onClick = onFlipBoard) {
                    Icon(Icons.Filled.Flip, contentDescription = "Flip board", tint = IvoryText)
                }
                IconButton(onClick = { onToggleRevision(active) }) {
                    Icon(
                        if (active.savedForRevision) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Save for revision",
                        tint = if (active.savedForRevision) ElectricLime else SlateMuted,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Move History", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
        Spacer(Modifier.height(4.dp))
        Surface(
            color = CardSurfaceHigh,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (arenaState.playedMovesSan.isEmpty()) "Play the first move on the board..."
                else arenaState.playedMovesSan.chunked(2).mapIndexed { i, pair -> "${i + 1}. ${pair.joinToString(" ")}" }.joinToString("   "),
                style = MaterialTheme.typography.labelSmall,
                color = IvoryText,
                modifier = Modifier.padding(10.dp),
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onUndo, modifier = Modifier.weight(1f).testTag("arena_undo_button")) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Undo")
            }
            OutlinedButton(onClick = onRestart, modifier = Modifier.weight(1f).testTag("arena_restart_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Retry")
            }
            OutlinedButton(onClick = onHint, modifier = Modifier.weight(1f).testTag("arena_hint_button")) {
                Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberWarning)
                Spacer(Modifier.width(4.dp))
                Text("Hint", color = AmberWarning)
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onRevealSolution, modifier = Modifier.weight(1f).testTag("arena_solution_button")) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Solution")
            }
            val currentIdx = filteredPuzzles.indexOfFirst { it.id == active.id }
            val nextPuzzle = if (filteredPuzzles.isNotEmpty()) filteredPuzzles[(currentIdx + 1) % filteredPuzzles.size] else active
            Button(
                onClick = { onSelectPuzzle(nextPuzzle) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                modifier = Modifier.weight(1f).testTag("arena_next_button"),
            ) {
                Text("Next Puzzle", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }

        if (arenaState.solved || arenaState.solutionRevealed) {
            Spacer(Modifier.height(12.dp))
            ProvenanceChip(ProvenanceType.BOOK_EXTRACTED)
            Spacer(Modifier.height(6.dp))
            Text(active.bookExplanation, style = MaterialTheme.typography.bodySmall, color = IvoryText)
            if (active.altSolutionMoves.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Alternative line: ${active.altSolutionMoves.joinToString(" ")}", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { onOpenEngineAnalysis(active) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp), tint = SkyInfo)
                Spacer(Modifier.width(6.dp))
                Text("Compare With Engine Analysis", color = SkyInfo)
            }
        }
    }
}
