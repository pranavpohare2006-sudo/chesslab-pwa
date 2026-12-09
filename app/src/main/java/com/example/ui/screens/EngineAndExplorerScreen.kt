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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessBoard
import com.example.chess.ChessEngine
import com.example.chess.ChessEvaluator
import com.example.chess.ChessMove
import com.example.chess.PieceStyle
import com.example.viewmodel.ChessLabSnapshot
import com.example.ui.components.ChessCard
import com.example.ui.components.EngineEvalBar
import com.example.ui.components.EngineEvalGraph
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.ProvenanceChip
import com.example.ui.components.ProvenanceType
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.AnalysisBoardState

@Composable
fun EngineAnalysisScreen(
    analysisState: AnalysisBoardState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    isWideLayout: Boolean,
    onMakeMove: (ChessMove) -> Unit,
    onUndoMove: () -> Unit,
    onLoadFen: (String) -> Unit,
    onRequestAiCoach: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var fenPasteInput by remember(analysisState.board) { mutableStateOf(analysisState.board.toFen()) }

    LaunchedEffect(Unit) {
        if (analysisState.result == null) {
            onLoadFen(analysisState.board.toFen())
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("engine_analysis_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Chess Engine Analysis",
                subtitle = "Stockfish-ready local tactical evaluator • Separated from book author commentary",
            )
        }

        item {
            if (isWideLayout) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                    EngineBoardColumn(analysisState, boardTheme, pieceStyle, showCoordinates, onMakeMove, onUndoMove, Modifier.weight(1f))
                    EngineDetailsColumn(analysisState, fenPasteInput, { fenPasteInput = it }, onLoadFen, onMakeMove, onRequestAiCoach, { clipboard.setText(AnnotatedString(it)) }, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EngineBoardColumn(analysisState, boardTheme, pieceStyle, showCoordinates, onMakeMove, onUndoMove)
                    EngineDetailsColumn(analysisState, fenPasteInput, { fenPasteInput = it }, onLoadFen, onMakeMove, onRequestAiCoach, { clipboard.setText(AnnotatedString(it)) })
                }
            }
        }
    }
}

@Composable
private fun EngineBoardColumn(
    analysisState: AnalysisBoardState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    onMakeMove: (ChessMove) -> Unit,
    onUndoMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = analysisState.result
    ChessCard(modifier = modifier) {
        if (result != null) {
            EngineEvalBar(evalCp = result.evalCp, evalLabel = result.evalLabel)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(result.openingName, style = MaterialTheme.typography.titleSmall, color = SkyInfo)
                TagPill(result.moveQualityHint, color = ElectricLime)
            }
        }
        Spacer(Modifier.height(10.dp))
        InteractiveChessboard(
            board = analysisState.board,
            boardTheme = boardTheme,
            pieceStyle = pieceStyle,
            showCoordinates = showCoordinates,
            lastMove = analysisState.lastMove,
            onMove = onMakeMove,
            modifier = Modifier.fillMaxWidth(),
            testTag = "engine_analysis_board",
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onUndoMove, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Undo Move")
            }
            OutlinedButton(
                onClick = { onMakeMove(analysisState.result?.candidates?.firstOrNull()?.move ?: return@OutlinedButton) },
                enabled = analysisState.result?.candidates?.isNotEmpty() == true,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricLime)
                Spacer(Modifier.width(4.dp))
                Text("Play Best", color = ElectricLime)
            }
        }
    }
}

@Composable
private fun EngineDetailsColumn(
    analysisState: AnalysisBoardState,
    fenInput: String,
    onFenInputChange: (String) -> Unit,
    onLoadFen: (String) -> Unit,
    onPlayCandidate: (ChessMove) -> Unit,
    onRequestAiCoach: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = analysisState.result
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChessCard {
            ProvenanceChip(ProvenanceType.ENGINE_ANALYSIS)
            Spacer(Modifier.height(8.dp))
            if (analysisState.isAnalyzing) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricLime, strokeWidth = 2.dp)
                    Text("Calculating candidate lines...", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                }
            } else if (result != null) {
                Text("Best Move: ${result.bestMoveSan} (${result.evalLabel})", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                Text(result.suggestedImprovement, style = MaterialTheme.typography.bodySmall, color = IvoryText)
                Spacer(Modifier.height(10.dp))
                Text("Candidate Moves & Principal Variation", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Spacer(Modifier.height(6.dp))
                result.candidates.forEachIndexed { idx, line ->
                    Surface(
                        onClick = { onPlayCandidate(line.move) },
                        color = CardSurfaceHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${line.san}", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                Text("PV: ${line.pvSan.joinToString(" ")}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            TagPill(ChessEvaluator.formatEval(line.scoreCp, line.mateIn), color = ElectricLime)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Evaluation Graph", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                EngineEvalGraph(evalHistoryCp = analysisState.evalGraphCp)
            }
        }

        if (analysisState.authorSolutionNote.isNotBlank() || analysisState.linkedBookRef.isNotBlank()) {
            ChessCard {
                ProvenanceChip(ProvenanceType.BOOK_EXTRACTED)
                Spacer(Modifier.height(6.dp))
                Text(analysisState.linkedBookRef, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                Text(analysisState.authorSolutionNote, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
        }

        ChessCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProvenanceChip(ProvenanceType.AI_GENERATED)
                Button(
                    onClick = onRequestAiCoach,
                    colors = ButtonDefaults.buttonColors(containerColor = SkyInfo, contentColor = ObsidianBg),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Explain Position", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            when (val coach = analysisState.aiCoachNote) {
                is AiTaskState.Idle -> Text("Tap Explain Position for Gemini strategic coaching on this FEN.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                is AiTaskState.Loading -> Text("Generating explanation...", style = MaterialTheme.typography.bodySmall, color = ElectricLime)
                is AiTaskState.Error -> Text(coach.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                is AiTaskState.Success -> Text(coach.data, style = MaterialTheme.typography.bodySmall, color = IvoryText)
            }
        }

        ChessCard {
            Text("FEN & PGN Tools", style = MaterialTheme.typography.titleSmall, color = IvoryText)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = fenInput,
                onValueChange = onFenInputChange,
                label = { Text("FEN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onLoadFen(fenInput) }, modifier = Modifier.weight(1f)) {
                    Text("Load FEN", color = ElectricLime)
                }
                OutlinedButton(onClick = { onCopyText(ChessEngine.exportPgn(analysisState.historySan)) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy PGN")
                }
            }
        }
    }
}

@Composable
fun PositionExplorerScreen(
    snapshot: ChessLabSnapshot,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    onOpenInEngine: (String, String, String) -> Unit,
) {
    var searchMode by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    var filterBoard by remember { mutableStateOf(ChessBoard.starting()) }
    var showSetupBoard by remember { mutableStateOf(false) }

    val allPositions = remember(snapshot.diagrams, snapshot.puzzles) {
        val fromDiagrams = snapshot.diagrams.map { d ->
            ExplorerEntry(
                title = d.diagramLabel,
                bookRef = "${d.bookTitle} • ${d.chapter} • p.${d.pageNumber}",
                fen = d.fen,
                openingName = d.openingName,
                notes = d.extractedText,
                type = d.classification,
            )
        }
        val fromPuzzles = snapshot.puzzles.map { p ->
            ExplorerEntry(
                title = "${p.puzzleNumber} (${p.theme})",
                bookRef = "${p.bookTitle} • ${p.chapter} • p.${p.pageNumber}",
                fen = p.fen,
                openingName = p.theme,
                notes = p.bookExplanation,
                type = "PUZZLE",
            )
        }
        fromDiagrams + fromPuzzles
    }

    val matching = remember(allPositions, searchMode, query, filterBoard, showSetupBoard) {
        val q = query.trim().lowercase()
        val pgnFinalFen = if (searchMode == "PGN" && q.isNotEmpty()) {
            ChessEngine.parsePgnMoves(query)?.first?.toFen()?.substringBefore(" ")
        } else null
        val boardSignature = if (showSetupBoard) filterBoard.pieceSignature() else null

        allPositions.filter { item ->
            val matchesQuery = when {
                showSetupBoard && boardSignature != null -> {
                    ChessEngine.parseFen(item.fen)?.pieceSignature() == boardSignature ||
                        item.fen.substringBefore(" ") == filterBoard.toFen().substringBefore(" ")
                }
                q.isEmpty() -> true
                pgnFinalFen != null -> item.fen.substringBefore(" ") == pgnFinalFen
                searchMode == "FEN" -> item.fen.lowercase().contains(q)
                searchMode == "OPENING" -> item.openingName.lowercase().contains(q)
                searchMode == "BOOK" -> item.bookRef.lowercase().contains(q)
                searchMode == "PIECES" -> {
                    val sig = ChessEngine.parseFen(item.fen)?.pieceSignature()?.lowercase().orEmpty()
                    sig.contains(q)
                }
                else -> item.title.lowercase().contains(q) ||
                    item.bookRef.lowercase().contains(q) ||
                    item.openingName.lowercase().contains(q) ||
                    item.fen.lowercase().contains(q)
            }
            matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("position_explorer_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Position & Opening Explorer",
                subtitle = "Search uploaded books by FEN, PGN, board position, opening, or piece structure",
            )
        }

        item {
            ChessCard {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val modes = listOf("ALL" to "All", "FEN" to "FEN", "PGN" to "PGN", "OPENING" to "Opening", "PIECES" to "Piece Balance", "BOOK" to "Book Ref")
                    items(modes) { (k, label) ->
                        FilterChip(
                            selected = searchMode == k && !showSetupBoard,
                            onClick = { searchMode = k; showSetupBoard = false },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                    item {
                        FilterChip(
                            selected = showSetupBoard,
                            onClick = { showSetupBoard = !showSetupBoard },
                            label = { Text("Interactive Board") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (showSetupBoard) {
                    Text("Make moves on the board to match positions across your books:", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Spacer(Modifier.height(8.dp))
                    InteractiveChessboard(
                        board = filterBoard,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        showCoordinates = showCoordinates,
                        onMove = { m -> ChessEngine.applyMove(filterBoard, m)?.let { filterBoard = it } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { filterBoard = ChessBoard.starting() }) {
                        Text("Reset Board")
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text("Paste FEN, PGN (1. e4 e5), opening name, or book title...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("explorer_search_input"),
                    )
                }
            }
        }

        items(matching) { entry ->
            ChessCard(onClick = { onOpenInEngine(entry.fen, entry.bookRef, entry.notes) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text(entry.bookRef, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    TagPill(entry.type, color = ElectricLime)
                }
                Spacer(Modifier.height(6.dp))
                Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = IvoryText)
                Spacer(Modifier.height(6.dp))
                Text(entry.fen, style = MaterialTheme.typography.labelSmall, color = SkyInfo)
            }
        }
    }
}

private data class ExplorerEntry(
    val title: String,
    val bookRef: String,
    val fen: String,
    val openingName: String,
    val notes: String,
    val type: String,
)
