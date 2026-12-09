package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessBoard
import com.example.chess.ChessEngine
import com.example.chess.ChessPiece
import com.example.chess.FenValidationResult
import com.example.chess.PieceColor
import com.example.chess.PieceStyle
import com.example.chess.PieceType
import com.example.data.ChessDiagram
import com.example.viewmodel.ChessLabSnapshot
import com.example.data.DiagramClassification
import com.example.ui.components.ChessCard
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StauntonPieceView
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

@Composable
fun DiagramRecognitionScreen(
    snapshot: ChessLabSnapshot,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    isWideLayout: Boolean,
    onSaveVerifiedDiagram: (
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
    ) -> Unit,
    onSendToEngine: (ChessDiagram) -> Unit,
) {
    val diagrams = snapshot.diagrams
    var selectedDiagram by remember(diagrams) {
        mutableStateOf(diagrams.firstOrNull { !it.verified } ?: diagrams.firstOrNull())
    }

    var fenInput by remember { mutableStateOf(selectedDiagram?.fen ?: ChessBoard.STARTING_FEN) }
    var classification by remember { mutableStateOf(selectedDiagram?.classification ?: "POSITION") }
    var sideToMove by remember { mutableStateOf(selectedDiagram?.sideToMove ?: "w") }
    var notesInput by remember { mutableStateOf(selectedDiagram?.notes ?: "") }
    var editModeEnabled by remember { mutableStateOf(false) }
    var brushPiece by remember { mutableStateOf<ChessPiece?>(ChessPiece(PieceColor.WHITE, PieceType.KNIGHT)) }

    LaunchedEffect(selectedDiagram?.id) {
        selectedDiagram?.let { d ->
            fenInput = d.fen
            classification = d.classification
            sideToMove = d.sideToMove
            notesInput = d.notes
            editModeEnabled = !d.verified || d.confidence < 85L
        }
    }

    val fenValidation = remember(fenInput) { ChessEngine.validateFen(fenInput) }
    val reconstructedBoard = (fenValidation as? FenValidationResult.Valid)?.board ?: ChessBoard.starting()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("diagram_recognition_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Chess Diagram Recognition",
                subtitle = "Inspect OCR confidence, compare with book source, correct pieces & classify",
            )
        }

        // Diagram selector strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(diagrams, key = { it.id }) { diag ->
                    val isSel = selectedDiagram?.id == diag.id
                    Surface(
                        onClick = { selectedDiagram = diag },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) LimeContainer else CardSurfaceHigh,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSel -> ElectricLime
                                !diag.verified -> AmberWarning.copy(alpha = 0.7f)
                                else -> SurfaceBorder
                            }
                        ),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                diag.diagramLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSel) ElectricLime else IvoryText,
                            )
                            ConfidenceBadge(diag.confidence.toInt(), diag.verified)
                        }
                    }
                }
            }
        }

        val current = selectedDiagram
        if (current == null) {
            item {
                ChessCard {
                    Text("No recognized diagrams yet. Upload a PDF or run OCR in the Reader.", color = SlateMuted)
                }
            }
            return@LazyColumn
        }

        // Low confidence warning banner
        if (current.confidence < 85L || !current.verified) {
            item {
                Surface(
                    color = AmberWarning.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Manual Verification Required (${current.confidence}% OCR Confidence)",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberWarning,
                            )
                            Text(
                                "ChessLab never silently accepts uncertain positions. Review the comparison below, correct any piece if needed, and verify.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryText,
                            )
                        }
                    }
                }
            }
        }

        // Side-by-Side Visual Comparison & Interactive Reconstructed Board
        item {
            ChessCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(current.diagramLabel, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text("${current.bookTitle} • ${current.chapter} • p. ${current.pageNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    OutlinedButton(onClick = { editModeEnabled = !editModeEnabled }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricLime)
                        Spacer(Modifier.width(4.dp))
                        Text(if (editModeEnabled) "Done Editing" else "Correct Board", color = ElectricLime)
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (isWideLayout) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BookSourcePreviewBox(current, Modifier.weight(1f))
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            TagPill("Reconstructed Interactive Position", color = ElectricLime)
                            Spacer(Modifier.height(8.dp))
                            InteractiveChessboard(
                                board = reconstructedBoard,
                                boardTheme = boardTheme,
                                pieceStyle = pieceStyle,
                                showCoordinates = showCoordinates,
                                interactive = !editModeEnabled,
                                onSquareTapOverride = if (editModeEnabled) { sq ->
                                    val updated = reconstructedBoard.withPiece(sq, brushPiece)
                                    fenInput = updated.toFen()
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "diagram_reconstructed_board",
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BookSourcePreviewBox(current, Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Compare, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                            Text("Reconstructed Interactive Board", style = MaterialTheme.typography.titleSmall, color = ElectricLime)
                        }
                        InteractiveChessboard(
                            board = reconstructedBoard,
                            boardTheme = boardTheme,
                            pieceStyle = pieceStyle,
                            showCoordinates = showCoordinates,
                            interactive = !editModeEnabled,
                            onSquareTapOverride = if (editModeEnabled) { sq ->
                                val updated = reconstructedBoard.withPiece(sq, brushPiece)
                                fenInput = updated.toFen()
                            } else null,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "diagram_reconstructed_board",
                        )
                    }
                }

                // Manual Piece Palette when editing
                if (editModeEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Text("Tap a piece below, then tap any square to place or erase:", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Spacer(Modifier.height(8.dp))
                    val palette = listOf<ChessPiece?>(null) +
                        PieceType.entries.map { ChessPiece(PieceColor.WHITE, it) } +
                        PieceType.entries.map { ChessPiece(PieceColor.BLACK, it) }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(palette) { itemPiece ->
                            val selected = brushPiece == itemPiece
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) LimeContainer else CardSurfaceHigh)
                                    .border(1.dp, if (selected) ElectricLime else SurfaceBorder, RoundedCornerShape(8.dp))
                                    .clickable { brushPiece = itemPiece }
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (itemPiece == null) {
                                    Text("Erase", style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                                } else {
                                    StauntonPieceView(piece = itemPiece, style = pieceStyle)
                                }
                            }
                        }
                    }
                }
            }
        }

        // FEN Validation, Turn, & Classification
        item {
            ChessCard {
                Text("Position Metadata & Classification", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = fenInput,
                    onValueChange = { fenInput = it },
                    label = { Text("FEN String") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("diagram_fen_input"),
                )
                Spacer(Modifier.height(6.dp))
                when (fenValidation) {
                    is FenValidationResult.Valid -> Text("✓ Valid legal chess FEN", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                    is FenValidationResult.Invalid -> Text("✕ ${fenValidation.reason}", style = MaterialTheme.typography.labelSmall, color = CrimsonError)
                }

                Spacer(Modifier.height(10.dp))
                Text("Side to Move", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("w" to "White to Move", "b" to "Black to Move").forEach { (code, title) ->
                        FilterChip(
                            selected = sideToMove == code,
                            onClick = {
                                sideToMove = code
                                val updated = reconstructedBoard.copy(
                                    sideToMove = if (code == "b") PieceColor.BLACK else PieceColor.WHITE
                                )
                                fenInput = updated.toFen()
                            },
                            label = { Text(title) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Diagram Classification (Not every diagram is a puzzle)", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DiagramClassification.entries) { cls ->
                        FilterChip(
                            selected = classification == cls.name,
                            onClick = { classification = cls.name },
                            label = { Text(cls.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Verification Notes") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onSaveVerifiedDiagram(
                                current.id,
                                current.bookId,
                                current.bookTitle,
                                current.chapter,
                                current.pageNumber,
                                current.diagramLabel,
                                fenInput,
                                classification,
                                current.openingName,
                                notesInput,
                                current.extractedText,
                            )
                        },
                        enabled = fenValidation is FenValidationResult.Valid,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                        modifier = Modifier.weight(1f).testTag("verify_save_diagram_button"),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Save to Library", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { onSendToEngine(current.copy(fen = fenInput)) }) {
                        Text("Engine", color = SkyInfo)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookSourcePreviewBox(
    diagram: ChessDiagram,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = CardSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SurfaceBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TagPill("Original Book Source • p. ${diagram.pageNumber}", color = SkyInfo)
                ConfidenceBadge(diagram.confidence.toInt(), diagram.verified)
            }
            Text(diagram.extractedText, style = MaterialTheme.typography.bodySmall, color = IvoryText)
            Text(
                text = "Print Diagram FEN Scan:\n${diagram.fen}",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
            )
        }
    }
}
