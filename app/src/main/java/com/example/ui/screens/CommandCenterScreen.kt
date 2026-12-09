package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChessBook
import com.example.viewmodel.ChessLabSnapshot
import com.example.data.ChessPuzzle
import com.example.ui.components.BookCoverThumbnail
import com.example.ui.components.ChessCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.components.WeeklyLearningGraph
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted

@Composable
fun CommandCenterScreen(
    snapshot: ChessLabSnapshot,
    isWideLayout: Boolean,
    onContinueReading: (ChessBook) -> Unit,
    onContinueSolving: (ChessPuzzle) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSmartStudy: () -> Unit,
    onOpenRevisionQueue: () -> Unit,
    onOpenDiagramVerification: () -> Unit,
) {
    val profile = snapshot.profile
    val books = snapshot.books
    val puzzles = snapshot.puzzles
    val unverifiedDiagrams = snapshot.diagrams.count { !it.verified }
    val solvedCount = puzzles.count { it.solved }
    val attempted = (profile?.puzzlesAttempted ?: puzzles.size.toLong()).coerceAtLeast(1L)
    val accuracy = (((profile?.puzzlesSolved ?: solvedCount.toLong()).toFloat() / attempted.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val continueBook = books.firstOrNull()
    val nextPuzzle = puzzles.firstOrNull { !it.solved } ?: puzzles.firstOrNull()
    val dueRevision = puzzles.filter { it.savedForRevision || it.incorrectCount > 0L }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("command_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Welcome Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_academy_hero),
                    contentDescription = "ChessLab Academy Header",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.94f), ObsidianBg.copy(alpha = 0.52f))
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TagPill(
                            text = "PERSONAL CHESS ACADEMY",
                            color = ElectricLime,
                        )
                        Text(
                            text = "Welcome back, ${profile?.displayName ?: "Scholar"}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = IvoryText,
                        )
                        Text(
                            text = "Every Chess Book. Every Position. Ready to train.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (nextPuzzle != null) onContinueSolving(nextPuzzle) else onOpenSmartStudy() },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("hero_train_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Continue Solving", style = MaterialTheme.typography.labelLarge)
                            }
                            if (unverifiedDiagrams > 0) {
                                OutlinedButton(
                                    onClick = onOpenDiagramVerification,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("$unverifiedDiagrams OCR to Verify", color = AmberWarning, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Core Telemetry Grid
        item {
            val tiles = listOf(
                Triple("Training Rating", "${profile?.rating ?: 1480}", Icons.Filled.TrendingUp to ElectricLime),
                Triple("Uploaded Books", "${books.size}", Icons.AutoMirrored.Filled.MenuBook to SkyInfo),
                Triple("Extracted Puzzles", "${puzzles.size}", Icons.Filled.Extension to ElectricLime),
                Triple("Solved / Accuracy", "$solvedCount • $accuracy%", Icons.Filled.CheckCircle to EmeraldSuccess),
                Triple("Study Streak", "${profile?.streakDays ?: 1} Days", Icons.Filled.LocalFireDepartment to AmberWarning),
            )
            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    tiles.forEach { (label, valStr, iconPair) ->
                        MetricStatTile(
                            label = label,
                            value = valStr,
                            icon = iconPair.first,
                            accent = iconPair.second,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatTile("Training Rating", "${profile?.rating ?: 1480}", Icons.Filled.TrendingUp, ElectricLime, Modifier.weight(1f))
                        MetricStatTile("Study Streak", "${profile?.streakDays ?: 1} Days", Icons.Filled.LocalFireDepartment, AmberWarning, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatTile("Books", "${books.size}", Icons.AutoMirrored.Filled.MenuBook, SkyInfo, Modifier.weight(1f))
                        MetricStatTile("Puzzles", "${puzzles.size}", Icons.Filled.Extension, ElectricLime, Modifier.weight(1f))
                        MetricStatTile("Accuracy", "$accuracy%", Icons.Filled.CheckCircle, EmeraldSuccess, Modifier.weight(1f))
                    }
                }
            }
        }

        // Continue Reading & Continue Solving
        item {
            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ContinueReadingCard(
                        book = continueBook,
                        onContinueReading = onContinueReading,
                        onOpenLibrary = onOpenLibrary,
                        modifier = Modifier.weight(1f),
                    )
                    ContinueSolvingCard(
                        puzzle = nextPuzzle,
                        onContinueSolving = onContinueSolving,
                        onOpenSmartStudy = onOpenSmartStudy,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ContinueReadingCard(continueBook, onContinueReading, onOpenLibrary)
                    ContinueSolvingCard(nextPuzzle, onContinueSolving, onOpenSmartStudy)
                }
            }
        }

        // Recently Studied Chapters
        item {
            SectionHeader(
                title = "Recently Studied Chapters",
                subtitle = "Jump directly back into your active book sections",
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(books) { book ->
                    val firstChapter = book.parsedChapters().firstOrNull()
                    ChessCard(
                        onClick = { onContinueReading(book) },
                        modifier = Modifier.width(260.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BookCoverThumbnail(
                                coverKey = book.coverKey,
                                category = book.category,
                                modifier = Modifier.size(56.dp, 74.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = firstChapter?.title ?: "Page ${book.currentPage}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Page ${book.currentPage} of ${book.pageCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricLime,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weekly Learning Graph & Suggested Revision
        item {
            if (isWideLayout) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    WeeklyGraphCard(profile?.weeklySolved ?: listOf(3, 5, 4, 7, 6, 8, 2), Modifier.weight(1f))
                    SuggestedRevisionCard(dueRevision, onContinueSolving, onOpenRevisionQueue, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WeeklyGraphCard(profile?.weeklySolved ?: listOf(3, 5, 4, 7, 6, 8, 2))
                    SuggestedRevisionCard(dueRevision, onContinueSolving, onOpenRevisionQueue)
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: ChessBook?,
    onContinueReading: (ChessBook) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChessCard(
        modifier = modifier.testTag("continue_reading_card"),
        onClick = { if (book != null) onContinueReading(book) else onOpenLibrary() },
    ) {
        SectionHeader(
            title = "Continue Reading",
            subtitle = book?.author ?: "Upload a PDF to begin",
        )
        Spacer(Modifier.height(10.dp))
        if (book != null) {
            val pct = (book.currentPage.toFloat() / book.pageCount.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BookCoverThumbnail(
                    coverKey = book.coverKey,
                    category = book.category,
                    modifier = Modifier.size(58.dp, 78.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(book.title, style = MaterialTheme.typography.titleMedium, color = IvoryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ElectricLime,
                        trackColor = CardSurfaceHigh,
                    )
                    Text(
                        "Page ${book.currentPage} / ${book.pageCount} (${(pct * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                    )
                }
            }
        } else {
            Text("No books in your library yet. Tap to upload your first PDF.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        }
    }
}

@Composable
private fun ContinueSolvingCard(
    puzzle: ChessPuzzle?,
    onContinueSolving: (ChessPuzzle) -> Unit,
    onOpenSmartStudy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChessCard(
        modifier = modifier.testTag("continue_solving_card"),
        highlightBorder = puzzle != null,
        onClick = { if (puzzle != null) onContinueSolving(puzzle) else onOpenSmartStudy() },
    ) {
        SectionHeader(
            title = "Continue Solving",
            subtitle = if (puzzle != null) "${puzzle.bookTitle} • p. ${puzzle.pageNumber}" else "Smart Study Mode",
            trailing = {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ElectricLime)
            },
        )
        Spacer(Modifier.height(10.dp))
        if (puzzle != null) {
            Text(
                "${puzzle.puzzleNumber} — ${puzzle.theme}",
                style = MaterialTheme.typography.titleMedium,
                color = IvoryText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                puzzle.bookExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TagPill(puzzle.difficulty, color = SkyInfo)
                TagPill("${puzzle.solutionMoves.size}-ply line", color = ElectricLime)
            }
        } else {
            Text("All extracted puzzles solved! Start a Smart Study review session.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        }
    }
}

@Composable
private fun WeeklyGraphCard(
    weeklySolved: List<Long>,
    modifier: Modifier = Modifier,
) {
    ChessCard(modifier = modifier) {
        SectionHeader(
            title = "Weekly Learning Graph",
            subtitle = "Puzzles solved across the last 7 days",
        )
        Spacer(Modifier.height(12.dp))
        WeeklyLearningGraph(values = weeklySolved)
    }
}

@Composable
private fun SuggestedRevisionCard(
    duePuzzles: List<ChessPuzzle>,
    onSolve: (ChessPuzzle) -> Unit,
    onOpenRevisionQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChessCard(modifier = modifier) {
        SectionHeader(
            title = "Suggested Revision",
            subtitle = "${duePuzzles.size} positions due in spaced repetition",
            trailing = {
                OutlinedButton(
                    onClick = onOpenRevisionQueue,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElectricLime)
                    Spacer(Modifier.width(4.dp))
                    Text("Queue", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        if (duePuzzles.isEmpty()) {
            Text("Your revision queue is clear. Keep solving new book chapters!", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                duePuzzles.take(3).forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardSurfaceHigh)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.puzzleNumber} • ${p.theme}", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                            Text("${p.bookTitle} (p. ${p.pageNumber})", style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onSolve(p) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text("Review", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
