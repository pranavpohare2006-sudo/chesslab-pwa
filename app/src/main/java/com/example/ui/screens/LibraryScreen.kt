package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChessBook
import com.example.viewmodel.ChessLabSnapshot
import com.example.data.ProcessingStage
import com.example.ui.components.BookCoverThumbnail
import com.example.ui.components.ChessCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.theme.CardSurface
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
fun LibraryScreen(
    snapshot: ChessLabSnapshot,
    onUploadPdf: (Uri, String, String, String, Boolean) -> Unit,
    onOpenReader: (ChessBook) -> Unit,
    onOpenAiAnalyzer: (ChessBook) -> Unit,
    onToggleBookmark: (ChessBook) -> Unit,
    onDeleteBook: (String) -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    var uploadTitle by remember { mutableStateOf("") }
    var uploadAuthor by remember { mutableStateOf("") }
    var uploadCategory by remember { mutableStateOf("TACTICS") }
    var uploadOcr by remember { mutableStateOf(true) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            uploadTitle = ""
            uploadAuthor = ""
            uploadCategory = "TACTICS"
            uploadOcr = true
        }
    }

    val filteredBooks = remember(snapshot.books, searchQuery, activeFilter) {
        snapshot.books.filter { book ->
            val matchesFilter = when (activeFilter) {
                "ALL" -> true
                "BOOKMARKED" -> book.bookmarked
                else -> book.category == activeFilter
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() || book.title.lowercase().contains(q) || book.author.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("library_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Digital Chess Library",
                subtitle = "${snapshot.books.size} books • PDF upload, OCR extraction & reading history",
                trailing = {
                    Button(
                        onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("upload_pdf_button"),
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload PDF", style = MaterialTheme.typography.labelLarge)
                    }
                },
            )
        }

        // Upload Drop Zone Card
        item {
            Surface(
                onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                shape = RoundedCornerShape(16.dp),
                color = LimeContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, ElectricLime.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("pdf_dropzone_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricLime.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = "Select chess book PDF", tint = ElectricLime)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Import Chess Book PDF", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text(
                            "Supports digital & scanned PDFs with Gemini Vision diagram OCR and move extraction.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                        )
                    }
                }
            }
        }

        // Search & Category Filters
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SlateMuted) },
                placeholder = { Text("Search by title or author...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("library_search_input"),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips = listOf("ALL", "TACTICS", "STRATEGY", "ENDGAME", "OPENING", "BOOKMARKED")
                items(chips) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.lowercase().replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LimeContainer,
                            selectedLabelColor = ElectricLime,
                        ),
                    )
                }
            }
        }

        if (filteredBooks.isEmpty()) {
            item {
                ChessCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(36.dp))
                        Text("No matching chess books", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text("Upload a PDF or clear your active search filters.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
            }
        } else {
            items(filteredBooks, key = { it.id }) { book ->
                val stage = ProcessingStage.fromRaw(book.processingStage)
                val sizeMb = "%.1f MB".format(book.fileSizeBytes / (1024f * 1024f))
                val bookPuzzlesCount = snapshot.puzzles.count { it.bookId == book.id }
                val bookDiagramsCount = snapshot.diagrams.count { it.bookId == book.id }

                ChessCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        BookCoverThumbnail(
                            coverKey = book.coverKey,
                            category = book.category,
                            modifier = Modifier.size(76.dp, 102.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        book.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IvoryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(book.author, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                Row {
                                    IconButton(onClick = { onToggleBookmark(book) }) {
                                        Icon(
                                            if (book.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = "Toggle book bookmark",
                                            tint = if (book.bookmarked) ElectricLime else SlateMuted,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteBook(book.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove book", tint = CrimsonError.copy(alpha = 0.8f))
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TagPill("${book.pageCount} pp • $sizeMb", color = SlateMuted)
                                TagPill("$bookDiagramsCount diagrams", color = SkyInfo)
                                TagPill("$bookPuzzlesCount puzzles", color = ElectricLime)
                            }

                            // 6-Stage Processing Indicator
                            if (stage != ProcessingStage.READY) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Pipeline: ${stage.label} (${book.processingProgress}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricLime,
                                )
                                LinearProgressIndicator(
                                    progress = { (book.processingProgress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = ElectricLime,
                                    trackColor = CardSurfaceHigh,
                                )
                            } else {
                                Text(
                                    "Ready to study • Page ${book.currentPage}/${book.pageCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onOpenReader(book) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Split Reader", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onOpenAiAnalyzer(book) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = SkyInfo)
                            Spacer(Modifier.width(6.dp))
                            Text("AI Analyzer", color = SkyInfo, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    val uriToImport = pendingUri
    if (uriToImport != null) {
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            containerColor = CardSurface,
            title = { Text("Configure PDF Import", color = IvoryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uploadTitle,
                        onValueChange = { uploadTitle = it },
                        label = { Text("Book Title (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = uploadAuthor,
                        onValueChange = { uploadAuthor = it },
                        label = { Text("Author") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("TACTICS", "STRATEGY", "ENDGAME", "OPENING")) { cat ->
                            FilterChip(
                                selected = uploadCategory == cat,
                                onClick = { uploadCategory = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scanned Page OCR & AI Diagrams", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                            Text("Use Gemini Vision to recognize diagrams on page 1", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Switch(checked = uploadOcr, onCheckedChange = { uploadOcr = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUploadPdf(uriToImport, uploadTitle, uploadAuthor, uploadCategory, uploadOcr)
                        pendingUri = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                ) {
                    Text("Start Pipeline", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) {
                    Text("Cancel", color = SlateMuted)
                }
            },
        )
    }
}
