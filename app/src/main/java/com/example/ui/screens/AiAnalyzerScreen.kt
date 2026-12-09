package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiBookAnswer
import com.example.data.ChessBook
import com.example.viewmodel.ChessLabSnapshot
import com.example.ui.components.ChessCard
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

@Composable
fun AiAnalyzerScreen(
    snapshot: ChessLabSnapshot,
    selectedBookId: String?,
    aiAnswerState: AiTaskState<AiBookAnswer>,
    onSelectBook: (String) -> Unit,
    onAskQuestion: (String, ChessBook) -> Unit,
    onOpenPositionInEngine: (String, String, String) -> Unit,
) {
    val activeBook = snapshot.books.firstOrNull { it.id == selectedBookId } ?: snapshot.books.firstOrNull()
    var activeKnowledgeTab by remember { mutableStateOf("Chapters") }
    var questionText by remember { mutableStateOf("") }

    val knowledgeTabs = listOf(
        "Chapters", "Principles", "Openings", "Middlegame",
        "Endgame", "Motifs", "Games", "Positions", "Exercises",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("ai_analyzer_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Advanced AI Book Analyzer",
                subtitle = "Grounded book intelligence separating extracted source text from AI explanations",
            )
        }

        if (activeBook == null) {
            item {
                ChessCard {
                    Text("Upload a chess book in your Library to analyze chapters and ask questions.", color = SlateMuted)
                }
            }
            return@LazyColumn
        }

        // Book Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snapshot.books) { book ->
                    FilterChip(
                        selected = book.id == activeBook.id,
                        onClick = { onSelectBook(book.id) },
                        label = { Text(book.title) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LimeContainer,
                            selectedLabelColor = ElectricLime,
                        ),
                    )
                }
            }
        }

        // Ask AI About This Book
        item {
            ChessCard(highlightBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SkyInfo)
                    Text("Ask About \"${activeBook.title}\"", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Answers strictly cite chapter & page references and never fabricate moves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = { Text("e.g. When does the author recommend sacrificing on h7?") },
                    modifier = Modifier.fillMaxWidth().testTag("ai_question_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButtonPromptChips(
                        onPick = {
                            questionText = it
                            onAskQuestion(it, activeBook)
                        }
                    )
                    Button(
                        onClick = { onAskQuestion(questionText, activeBook) },
                        enabled = questionText.isNotBlank() && aiAnswerState !is AiTaskState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                        modifier = Modifier.testTag("ai_ask_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ask AI")
                    }
                }

                when (aiAnswerState) {
                    is AiTaskState.Idle -> Unit
                    is AiTaskState.Loading -> {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricLime, strokeWidth = 2.dp)
                            Text("Analyzing book chapters & diagrams with Gemini...", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                    is AiTaskState.Error -> {
                        Spacer(Modifier.height(12.dp))
                        Text(aiAnswerState.message, color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                    }
                    is AiTaskState.Success -> {
                        val ans = aiAnswerState.data
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = CardSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SkyInfo.copy(alpha = 0.4f)),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TagPill("${ans.bookTitle} • ${ans.chapterRef} • ${ans.pageRef}", color = ElectricLime)
                                }
                                ProvenanceChip(ProvenanceType.BOOK_EXTRACTED)
                                Text(ans.extractedQuote, style = MaterialTheme.typography.bodyMedium, color = IvoryText)

                                ProvenanceChip(ProvenanceType.AI_GENERATED)
                                Text(ans.aiExplanation, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)

                                if (ans.citedFen.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenPositionInEngine(ans.citedFen, "${ans.bookTitle} (${ans.pageRef})", ans.extractedQuote) },
                                    ) {
                                        Text("Inspect Cited FEN in Engine", color = ElectricLime)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Structured Knowledge Taxonomy Tabs
        item {
            SectionHeader(
                title = "Extracted Book Knowledge",
                subtitle = "Organized automatically across 9 chess study domains",
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(knowledgeTabs) { tab ->
                    FilterChip(
                        selected = activeKnowledgeTab == tab,
                        onClick = { activeKnowledgeTab = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LimeContainer,
                            selectedLabelColor = ElectricLime,
                        ),
                    )
                }
            }
        }

        item {
            val bookDiagrams = snapshot.diagrams.filter { it.bookId == activeBook.id }
            val bookPuzzles = snapshot.puzzles.filter { it.bookId == activeBook.id }
            val chapters = activeBook.parsedChapters()

            ChessCard {
                ProvenanceChip(ProvenanceType.BOOK_EXTRACTED)
                Spacer(Modifier.height(10.dp))
                when (activeKnowledgeTab) {
                    "Chapters" -> {
                        chapters.forEach { ch ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.title, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                    if (ch.concept.isNotBlank()) {
                                        Text(ch.concept, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                }
                                TagPill("pp. ${ch.startPage}-${ch.endPage}", color = SkyInfo)
                            }
                        }
                    }
                    "Principles", "Middlegame", "Endgame", "Openings" -> {
                        Text(activeBook.aiOverview, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                        Spacer(Modifier.height(8.dp))
                        bookDiagrams.forEach { d ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${d.openingName} (p. ${d.pageNumber})", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                    Text(d.extractedText, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                OutlinedButton(onClick = { onOpenPositionInEngine(d.fen, "${d.bookTitle} p.${d.pageNumber}", d.extractedText) }) {
                                    Text("Board", color = ElectricLime)
                                }
                            }
                        }
                    }
                    "Motifs" -> {
                        val themes = bookPuzzles.map { it.theme }.distinct()
                        if (themes.isEmpty()) Text("No motifs extracted yet.", color = SlateMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(themes) { t -> TagPill(t, color = ElectricLime) }
                        }
                    }
                    "Games", "Positions" -> {
                        bookDiagrams.forEach { d ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text("${d.diagramLabel} • ${d.classification}", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                Text("${d.chapter} • Page ${d.pageNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                    "Exercises" -> {
                        bookPuzzles.forEach { p ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text("${p.puzzleNumber} — ${p.theme} (p. ${p.pageNumber})", style = MaterialTheme.typography.titleSmall, color = IvoryText)
                                Text("Line: ${p.solutionMoves.joinToString(" ")}", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                                Text(p.bookExplanation, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextButtonPromptChips(onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = { onPick("Summarize the key principles and tactics in this book.") },
            shape = RoundedCornerShape(8.dp),
            color = CardSurfaceHigh,
        ) {
            Text(
                "Key principles",
                style = MaterialTheme.typography.labelSmall,
                color = SkyInfo,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}
