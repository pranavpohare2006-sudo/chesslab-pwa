package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessMove
import com.example.chess.PieceStyle
import com.example.data.ChessBook
import com.example.viewmodel.ChessLabSnapshot
import com.example.ui.components.ChessCard
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.InteractiveChessboard
import com.example.ui.components.ProvenanceChip
import com.example.ui.components.ProvenanceType
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceBorder
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.PdfReaderState

@Composable
fun PdfReaderScreen(
    snapshot: ChessLabSnapshot,
    selectedBookId: String?,
    readerState: PdfReaderState,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    isWideLayout: Boolean,
    onOpenBook: (ChessBook) -> Unit,
    onNavigatePage: (ChessBook, Int) -> Unit,
    onSetBoardPosition: (String, String) -> Unit,
    onMakeBoardMove: (ChessMove) -> Unit,
    onZoomChange: (Float) -> Unit,
    onScanPageAi: (ChessBook) -> Unit,
    onSaveBookmark: (ChessBook, Int, String, String, String) -> Unit,
    onOpenInEngine: (String, String, String) -> Unit,
) {
    val activeBook = snapshot.books.firstOrNull { it.id == (readerState.bookId.ifBlank { selectedBookId }) }
        ?: snapshot.books.firstOrNull()

    LaunchedEffect(activeBook?.id) {
        if (activeBook != null && readerState.bookId != activeBook.id) {
            onOpenBook(activeBook)
        }
    }

    var showBookmarkDialog by remember { mutableStateOf(false) }
    var highlightInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var mobilePane by remember { mutableStateOf("SPLIT") } // SPLIT, PDF, NOTES

    if (activeBook == null) {
        Box(modifier = Modifier.fillMaxSize().background(ObsidianBg).padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Upload a PDF book in the Library to open the Split-Screen Reader.", color = SlateMuted)
        }
        return
    }

    val bookDiagrams = snapshot.diagrams.filter { it.bookId == activeBook.id }
    val pageDiagrams = bookDiagrams.filter { it.pageNumber.toInt() == readerState.pageNumber }
    val chapters = activeBook.parsedChapters()
    val bookBookmarks = snapshot.bookmarks.filter { it.bookId == activeBook.id }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("pdf_reader_screen"),
    ) {
        // Top Reader Toolbar
        Surface(
            color = CardSurface,
            border = BorderStroke(1.dp, SurfaceBorder),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeBook.title, style = MaterialTheme.typography.titleMedium, color = IvoryText, maxLines = 1)
                        Text("Page ${readerState.pageNumber} of ${activeBook.pageCount}", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onNavigatePage(activeBook, readerState.pageNumber - 1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page", tint = IvoryText)
                        }
                        IconButton(onClick = { onNavigatePage(activeBook, readerState.pageNumber + 1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page", tint = IvoryText)
                        }
                        IconButton(onClick = { onZoomChange(readerState.zoomScale - 0.2f) }) {
                            Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = SlateMuted)
                        }
                        IconButton(onClick = { onZoomChange(readerState.zoomScale + 0.2f) }) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = IvoryText)
                        }
                        IconButton(onClick = { showBookmarkDialog = true }) {
                            Icon(Icons.Filled.AddComment, contentDescription = "Add highlight & bookmark", tint = ElectricLime)
                        }
                    }
                }

                // Chapter Quick Jump Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(chapters) { ch ->
                        FilterChip(
                            selected = readerState.pageNumber in ch.startPage..ch.endPage,
                            onClick = { onNavigatePage(activeBook, ch.startPage) },
                            label = { Text("${ch.title} (p.${ch.startPage})") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }

                if (!isWideLayout) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SPLIT" to "Split View", "PDF" to "PDF Page", "NOTES" to "Board & Notes").forEach { (k, label) ->
                            FilterChip(
                                selected = mobilePane == k,
                                onClick = { mobilePane = k },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        // Split Screen Content
        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PdfPagePane(
                    book = activeBook,
                    readerState = readerState,
                    pageDiagrams = pageDiagrams,
                    allDiagrams = bookDiagrams,
                    onClickDiagram = { d -> onSetBoardPosition(d.fen, d.diagramLabel) },
                    onScanAi = { onScanPageAi(activeBook) },
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
                ExtractedNotesAndBoardPane(
                    book = activeBook,
                    readerState = readerState,
                    bookDiagrams = bookDiagrams,
                    bookmarks = bookBookmarks,
                    boardTheme = boardTheme,
                    pieceStyle = pieceStyle,
                    showCoordinates = showCoordinates,
                    onClickDiagram = { d -> onSetBoardPosition(d.fen, d.diagramLabel) },
                    onMakeMove = onMakeBoardMove,
                    onOpenInEngine = {
                        onOpenInEngine(readerState.activeBoard.toFen(), "${activeBook.title} p.${readerState.pageNumber}", readerState.activeDiagramLabel)
                    },
                    modifier = Modifier.weight(1f).fillMaxSize(),
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mobilePane == "SPLIT" || mobilePane == "PDF") {
                    PdfPagePane(
                        book = activeBook,
                        readerState = readerState,
                        pageDiagrams = pageDiagrams,
                        allDiagrams = bookDiagrams,
                        onClickDiagram = { d -> onSetBoardPosition(d.fen, d.diagramLabel) },
                        onScanAi = { onScanPageAi(activeBook) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
                if (mobilePane == "SPLIT" || mobilePane == "NOTES") {
                    ExtractedNotesAndBoardPane(
                        book = activeBook,
                        readerState = readerState,
                        bookDiagrams = bookDiagrams,
                        bookmarks = bookBookmarks,
                        boardTheme = boardTheme,
                        pieceStyle = pieceStyle,
                        showCoordinates = showCoordinates,
                        onClickDiagram = { d -> onSetBoardPosition(d.fen, d.diagramLabel) },
                        onMakeMove = onMakeBoardMove,
                        onOpenInEngine = {
                            onOpenInEngine(readerState.activeBoard.toFen(), "${activeBook.title} p.${readerState.pageNumber}", readerState.activeDiagramLabel)
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            containerColor = CardSurface,
            title = { Text("Highlight & Bookmark (p. ${readerState.pageNumber})", color = IvoryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = highlightInput,
                        onValueChange = { highlightInput = it },
                        label = { Text("Highlighted Book Passage") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Personal Study Note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBookmark(
                            activeBook,
                            readerState.pageNumber,
                            highlightInput,
                            noteInput,
                            readerState.activeBoard.toFen(),
                        )
                        highlightInput = ""
                        noteInput = ""
                        showBookmarkDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                ) {
                    Text("Save Bookmark")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PdfPagePane(
    book: ChessBook,
    readerState: PdfReaderState,
    pageDiagrams: List<com.example.data.ChessDiagram>,
    allDiagrams: List<com.example.data.ChessDiagram>,
    onClickDiagram: (com.example.data.ChessDiagram) -> Unit,
    onScanAi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChessCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TagPill("Original PDF Page ${readerState.pageNumber}", color = SkyInfo)
            if (readerState.renderedBitmap != null) {
                Button(
                    onClick = onScanAi,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI OCR Scan", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF151820))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                readerState.isRendering -> {
                    CircularProgressIndicator(color = ElectricLime)
                }
                readerState.renderedBitmap != null -> {
                    Image(
                        bitmap = readerState.renderedBitmap.asImageBitmap(),
                        contentDescription = "PDF Page ${readerState.pageNumber}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = readerState.zoomScale,
                                scaleY = readerState.zoomScale,
                            ),
                    )
                }
                else -> {
                    // Curated library book page view with clickable recognized diagrams
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item {
                            Text(
                                "${book.title} — Page ${readerState.pageNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                            )
                            Text(
                                book.aiOverview,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                            )
                        }
                        val displayDiags = pageDiagrams.ifEmpty { allDiagrams }
                        items(displayDiags) { d ->
                            Surface(
                                onClick = { onClickDiagram(d) },
                                color = CardSurfaceHigh,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ElectricLime.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(d.diagramLabel, style = MaterialTheme.typography.titleSmall, color = ElectricLime)
                                        ConfidenceBadge(d.confidence.toInt(), d.verified)
                                    }
                                    Text(d.extractedText, style = MaterialTheme.typography.bodySmall, color = IvoryText)
                                    Text("Tap to load onto interactive board →", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedNotesAndBoardPane(
    book: ChessBook,
    readerState: PdfReaderState,
    bookDiagrams: List<com.example.data.ChessDiagram>,
    bookmarks: List<com.example.data.ReaderBookmark>,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    onClickDiagram: (com.example.data.ChessDiagram) -> Unit,
    onMakeMove: (ChessMove) -> Unit,
    onOpenInEngine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ChessCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(readerState.activeDiagramLabel, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                    OutlinedButton(
                        onClick = onOpenInEngine,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElectricLime)
                        Spacer(Modifier.width(4.dp))
                        Text("Analyze", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                    }
                }
                Spacer(Modifier.height(8.dp))
                InteractiveChessboard(
                    board = readerState.activeBoard,
                    boardTheme = boardTheme,
                    pieceStyle = pieceStyle,
                    showCoordinates = showCoordinates,
                    onMove = onMakeMove,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reader_interactive_board",
                )
            }
        }

        if (readerState.ocrResult !is AiTaskState.Idle) {
            item {
                ChessCard(highlightBorder = true) {
                    ProvenanceChip(ProvenanceType.AI_GENERATED)
                    Spacer(Modifier.height(6.dp))
                    when (val ocr = readerState.ocrResult) {
                        is AiTaskState.Loading -> Text("Scanning PDF page with Gemini Vision OCR...", color = ElectricLime)
                        is AiTaskState.Error -> Text(ocr.message, color = CrimsonError)
                        is AiTaskState.Success -> {
                            Text(ocr.data.chapterTitle, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                            Text(ocr.data.extractedText, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            ocr.data.diagrams.forEach { d ->
                                TextButton(onClick = { onSetBoardPositionSafe(d.fen, d.label, onClickDiagram, book) }) {
                                    Text("Load ${d.label} (${d.confidence}%)", color = ElectricLime)
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        if (bookDiagrams.isNotEmpty()) {
            item {
                ChessCard {
                    SectionHeader("Recognized Diagrams (${bookDiagrams.size})")
                    Spacer(Modifier.height(6.dp))
                    bookDiagrams.forEach { d ->
                        Surface(
                            onClick = { onClickDiagram(d) },
                            color = CardSurfaceHigh,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.diagramLabel, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                    Text("${d.chapter} • p. ${d.pageNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                TagPill("Load", color = ElectricLime)
                            }
                        }
                    }
                }
            }
        }

        if (bookmarks.isNotEmpty()) {
            item {
                ChessCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                        Text("Bookmarks & Highlights", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                    }
                    Spacer(Modifier.height(6.dp))
                    bookmarks.forEach { bm ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("p. ${bm.pageNumber} • ${bm.chapter}", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                            if (bm.highlightText.isNotBlank()) {
                                Text("\"${bm.highlightText}\"", style = MaterialTheme.typography.bodySmall, color = IvoryText)
                            }
                            if (bm.userNote.isNotBlank()) {
                                Text(bm.userNote, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun onSetBoardPositionSafe(
    fen: String,
    label: String,
    onClickDiagram: (com.example.data.ChessDiagram) -> Unit,
    book: ChessBook,
) {
    onClickDiagram(
        com.example.data.ChessDiagram(
            bookId = book.id,
            bookTitle = book.title,
            diagramLabel = label,
            fen = fen,
        )
    )
}
