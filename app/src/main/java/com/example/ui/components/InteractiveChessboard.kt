package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessBoard
import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.ChessPiece
import com.example.chess.PieceStyle
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.EmeraldBoardColors
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBoardColors
import com.example.ui.theme.SlateBoardColors
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.WalnutBoardColors

@Composable
fun InteractiveChessboard(
    board: ChessBoard,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    boardTheme: BoardThemeStyle = BoardThemeStyle.OBSIDIAN,
    pieceStyle: PieceStyle = PieceStyle.STAUNTON,
    showCoordinates: Boolean = true,
    lastMove: ChessMove? = null,
    hintSquare: Square? = null,
    interactive: Boolean = true,
    onMove: (ChessMove) -> Unit = {},
    onSquareTapOverride: ((Square) -> Unit)? = null,
    testTag: String = "chessboard",
) {
    val palette = when (boardTheme) {
        BoardThemeStyle.OBSIDIAN -> ObsidianBoardColors
        BoardThemeStyle.WALNUT -> WalnutBoardColors
        BoardThemeStyle.EMERALD -> EmeraldBoardColors
        BoardThemeStyle.SLATE -> SlateBoardColors
    }

    var selectedSquare by remember(board) { mutableStateOf<Square?>(null) }
    var legalTargets by remember(board) { mutableStateOf<List<ChessMove>>(emptyList()) }
    var draggingFrom by remember { mutableStateOf<Square?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var pendingPromotion by remember { mutableStateOf<Pair<Square, Square>?>(null) }
    var boardPixelSize by remember { mutableStateOf(IntSize.Zero) }

    val textMeasurer = rememberTextMeasurer()
    val kingInCheck = remember(board) {
        if (ChessEngine.isInCheck(board)) ChessEngine.findKing(board, board.sideToMove) else null
    }

    fun offsetToSquare(offset: Offset): Square? {
        if (boardPixelSize.width <= 0) return null
        val sqSize = boardPixelSize.width / 8f
        val col = (offset.x / sqSize).toInt().coerceIn(0, 7)
        val row = (offset.y / sqSize).toInt().coerceIn(0, 7)
        val file = if (flipped) 7 - col else col
        val rank = if (flipped) row else 7 - row
        return Square(file, rank)
    }

    fun tryExecuteMove(from: Square, to: Square) {
        val candidates = ChessEngine.legalMovesFrom(board, from).filter { it.to == to }
        if (candidates.isEmpty()) return
        if (candidates.any { it.promotion != null }) {
            pendingPromotion = from to to
        } else {
            onMove(candidates.first())
            selectedSquare = null
            legalTargets = emptyList()
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            .onSizeChanged { boardPixelSize = it }
            .testTag(testTag)
            .pointerInput(board, flipped, interactive, onSquareTapOverride) {
                if (!interactive && onSquareTapOverride == null) return@pointerInput
                detectTapGestures { tapOffset ->
                    val sq = offsetToSquare(tapOffset) ?: return@detectTapGestures
                    if (onSquareTapOverride != null) {
                        onSquareTapOverride(sq)
                        return@detectTapGestures
                    }
                    val currentSel = selectedSquare
                    if (currentSel != null && legalTargets.any { it.to == sq }) {
                        tryExecuteMove(currentSel, sq)
                    } else {
                        val piece = board.get(sq)
                        if (piece != null && piece.color == board.sideToMove) {
                            selectedSquare = sq
                            legalTargets = ChessEngine.legalMovesFrom(board, sq)
                        } else {
                            selectedSquare = null
                            legalTargets = emptyList()
                        }
                    }
                }
            }
            .pointerInput(board, flipped, interactive, onSquareTapOverride) {
                if (!interactive || onSquareTapOverride != null) return@pointerInput
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val sq = offsetToSquare(startOffset) ?: return@detectDragGestures
                        val piece = board.get(sq)
                        if (piece != null && piece.color == board.sideToMove) {
                            draggingFrom = sq
                            dragOffset = startOffset
                            selectedSquare = sq
                            legalTargets = ChessEngine.legalMovesFrom(board, sq)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (draggingFrom != null) {
                            dragOffset += dragAmount
                        }
                    },
                    onDragEnd = {
                        val from = draggingFrom
                        if (from != null) {
                            val to = offsetToSquare(dragOffset)
                            if (to != null && to != from) {
                                tryExecuteMove(from, to)
                            }
                        }
                        draggingFrom = null
                    },
                    onDragCancel = {
                        draggingFrom = null
                    },
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sqSize = size.width / 8f

            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (flipped) 7 - col else col
                    val rank = if (flipped) row else 7 - row
                    val sq = Square(file, rank)
                    val isLight = (file + rank) % 2 == 1
                    val topLeft = Offset(col * sqSize, row * sqSize)

                    drawRect(
                        color = if (isLight) palette.lightSquare else palette.darkSquare,
                        topLeft = topLeft,
                        size = Size(sqSize, sqSize),
                    )

                    if (lastMove != null && (lastMove.from == sq || lastMove.to == sq)) {
                        drawRect(palette.lastMoveHighlight, topLeft, Size(sqSize, sqSize))
                    }
                    if (selectedSquare == sq) {
                        drawRect(palette.selectedSquare, topLeft, Size(sqSize, sqSize))
                    }
                    if (kingInCheck == sq) {
                        drawRect(palette.checkHighlight, topLeft, Size(sqSize, sqSize))
                    }
                    if (hintSquare == sq) {
                        drawRect(
                            color = ElectricLime,
                            topLeft = topLeft + Offset(2f, 2f),
                            size = Size(sqSize - 4f, sqSize - 4f),
                            style = Stroke(width = (sqSize * 0.08f).coerceAtLeast(3f)),
                        )
                    }

                    // Coordinates
                    if (showCoordinates) {
                        val labelColor = if (isLight) palette.coordLabelLight else palette.coordLabelDark
                        if (col == 0) {
                            drawText(
                                textMeasurer = textMeasurer,
                                text = "${rank + 1}",
                                topLeft = topLeft + Offset(sqSize * 0.07f, sqSize * 0.05f),
                                style = TextStyle(color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                        if (row == 7) {
                            drawText(
                                textMeasurer = textMeasurer,
                                text = "${'a' + file}",
                                topLeft = topLeft + Offset(sqSize * 0.78f, sqSize * 0.70f),
                                style = TextStyle(color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    // Piece (skip if currently dragged)
                    val piece = board.get(sq)
                    if (piece != null && draggingFrom != sq) {
                        drawStauntonPiece(piece, pieceStyle, topLeft, sqSize)
                    }

                    // Legal move indicator
                    val isLegalDest = legalTargets.any { it.to == sq }
                    if (isLegalDest) {
                        val center = topLeft + Offset(sqSize / 2f, sqSize / 2f)
                        if (piece != null) {
                            drawCircle(
                                color = ElectricLime.copy(alpha = 0.85f),
                                radius = sqSize * 0.44f,
                                center = center,
                                style = Stroke(width = (sqSize * 0.09f).coerceAtLeast(3f)),
                            )
                        } else {
                            drawCircle(
                                color = ElectricLime.copy(alpha = 0.75f),
                                radius = sqSize * 0.16f,
                                center = center,
                            )
                        }
                    }
                }
            }

            // Floating dragged piece
            val dragSq = draggingFrom
            val draggedPiece = dragSq?.let { board.get(it) }
            if (draggedPiece != null) {
                val drawOrigin = Offset(dragOffset.x - sqSize / 2f, dragOffset.y - sqSize / 2f)
                drawStauntonPiece(draggedPiece, pieceStyle, drawOrigin, sqSize * 1.12f)
            }
        }
    }

    val promo = pendingPromotion
    if (promo != null) {
        Dialog(onDismissRequest = { pendingPromotion = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Promote Pawn",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { pType ->
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF232A36))
                                    .clickable {
                                        onMove(ChessMove(promo.first, promo.second, pType))
                                        pendingPromotion = null
                                        selectedSquare = null
                                        legalTargets = emptyList()
                                    }
                                    .padding(6.dp),
                            ) {
                                StauntonPieceView(
                                    piece = ChessPiece(board.sideToMove, pType),
                                    style = pieceStyle,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
