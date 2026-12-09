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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.BoardThemeStyle
import com.example.chess.ChessEngine
import com.example.chess.FenValidationResult
import com.example.chess.PieceStyle
import com.example.viewmodel.ChessLabSnapshot
import com.example.ui.components.ChessCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.RatingProgressionChart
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

@Composable
fun ProgressScreen(
    snapshot: ChessLabSnapshot,
    isWideLayout: Boolean,
) {
    val profile = snapshot.profile
    val puzzles = snapshot.puzzles
    val books = snapshot.books

    val attempted = (profile?.puzzlesAttempted ?: puzzles.size.toLong()).coerceAtLeast(1L)
    val solved = profile?.puzzlesSolved ?: puzzles.count { it.solved }.toLong()
    val firstTry = profile?.firstTrySolves ?: puzzles.count { it.solvedFirstTry }.toLong()
    val accuracyPct = ((solved.toFloat() / attempted.toFloat()) * 100f).toInt().coerceIn(0, 100)
    val firstTryPct = ((firstTry.toFloat() / attempted.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val themeStats = remember(puzzles) {
        puzzles.groupBy { it.theme }.map { (theme, list) ->
            val ok = list.count { it.solved }
            Triple(theme, ok, list.size)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("progress_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "My Chess Progress",
                subtitle = "Accuracy, theme mastery, book completion & rating trajectory",
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatTile("Puzzle Accuracy", "$accuracyPct%", Icons.Filled.CheckCircle, ElectricLime, Modifier.weight(1f))
                MetricStatTile("First-Try Rate", "$firstTryPct%", Icons.Filled.Speed, SkyInfo, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatTile("Attempted", "$attempted", Icons.Filled.TrendingUp, EmeraldSuccess, Modifier.weight(1f))
                MetricStatTile("Avg Solve Time", "${profile?.avgSolveTimeSec ?: 24}s", Icons.Filled.Timer, AmberWarning, Modifier.weight(1f))
                MetricStatTile("Streak", "${profile?.streakDays ?: 1}d", Icons.Filled.LocalFireDepartment, AmberWarning, Modifier.weight(1f))
            }
        }

        item {
            ChessCard {
                SectionHeader("Monthly Rating Progression", "Current estimated training rating: ${profile?.rating ?: 1480}")
                Spacer(Modifier.height(10.dp))
                RatingProgressionChart(points = profile?.ratingHistory ?: listOf(1380L, 1410L, 1435L, 1455L, 1480L))
            }
        }

        item {
            ChessCard {
                SectionHeader("Tactical Theme Performance", "Accuracy and completion across book motifs")
                Spacer(Modifier.height(10.dp))
                themeStats.forEach { (theme, ok, total) ->
                    val ratio = ok.toFloat() / total.coerceAtLeast(1).toFloat()
                    Column(modifier = Modifier.padding(vertical = 5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(theme, style = MaterialTheme.typography.titleSmall, color = IvoryText)
                            Text("$ok / $total solved", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = if (ratio >= 0.6f) ElectricLime else AmberWarning,
                            trackColor = CardSurfaceHigh,
                        )
                    }
                }
            }
        }

        item {
            ChessCard {
                SectionHeader("Book Completion & Study Consistency")
                Spacer(Modifier.height(10.dp))
                books.forEach { b ->
                    val pct = (b.currentPage.toFloat() / b.pageCount.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    Column(modifier = Modifier.padding(vertical = 5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(b.title, style = MaterialTheme.typography.titleSmall, color = IvoryText, modifier = Modifier.weight(1f))
                            Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = SkyInfo)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = SkyInfo,
                            trackColor = CardSurfaceHigh,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    snapshot: ChessLabSnapshot,
    userEmail: String,
    onSaveSettings: (
        boardTheme: BoardThemeStyle,
        pieceStyle: PieceStyle,
        showCoordinates: Boolean,
        soundEnabled: Boolean,
        timerEnabled: Boolean,
        dailyGoal: Long,
        displayName: String,
    ) -> Unit,
    onImportFenToEngine: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val profile = snapshot.profile
    val clipboard = LocalClipboardManager.current

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Chess Scholar") }
    var boardTheme by remember(profile?.boardTheme) {
        mutableStateOf(BoardThemeStyle.entries.firstOrNull { it.name == profile?.boardTheme } ?: BoardThemeStyle.OBSIDIAN)
    }
    var pieceStyle by remember(profile?.pieceStyle) {
        mutableStateOf(PieceStyle.entries.firstOrNull { it.name == profile?.pieceStyle } ?: PieceStyle.STAUNTON)
    }
    var showCoords by remember(profile?.showCoordinates) { mutableStateOf(profile?.showCoordinates ?: true) }
    var soundOn by remember(profile?.soundEnabled) { mutableStateOf(profile?.soundEnabled ?: true) }
    var timerOn by remember(profile?.timerEnabled) { mutableStateOf(profile?.timerEnabled ?: false) }
    var dailyGoal by remember(profile?.dailyGoal) { mutableFloatStateOf((profile?.dailyGoal ?: 10L).toFloat()) }
    var fenImport by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Academy Settings & Tools",
                subtitle = "Board appearance, study preferences, FEN/PGN tools & account",
            )
        }

        item {
            ChessCard {
                Text("Board & Piece Appearance", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(8.dp))
                Text("Board Theme", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BoardThemeStyle.entries) { theme ->
                        FilterChip(
                            selected = boardTheme == theme,
                            onClick = { boardTheme = theme },
                            label = { Text(theme.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Piece Set", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PieceStyle.entries) { style ->
                        FilterChip(
                            selected = pieceStyle == style,
                            onClick = { pieceStyle = style },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LimeContainer, selectedLabelColor = ElectricLime),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow("Show Board Coordinates (a-h, 1-8)", showCoords) { showCoords = it }
                ToggleRow("Move & Solve Sound Feedback", soundOn) { soundOn = it }
                ToggleRow("Auto-Start Puzzle Timer", timerOn) { timerOn = it }
            }
        }

        item {
            ChessCard {
                Text("Study Profile & Daily Goal", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Daily Puzzle Target: ${dailyGoal.toInt()} puzzles/day", style = MaterialTheme.typography.labelMedium, color = ElectricLime)
                Slider(
                    value = dailyGoal,
                    onValueChange = { dailyGoal = it },
                    valueRange = 5f..50f,
                )
                Button(
                    onClick = {
                        onSaveSettings(boardTheme, pieceStyle, showCoords, soundOn, timerOn, dailyGoal.toLong(), displayName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    modifier = Modifier.fillMaxWidth().testTag("save_settings_button"),
                ) {
                    Text("Save Preferences", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            ChessCard {
                Text("FEN & PGN Import / Export", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = fenImport,
                    onValueChange = { fenImport = it },
                    label = { Text("Paste FEN to inspect in Engine") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onImportFenToEngine(fenImport) },
                        enabled = ChessEngine.validateFen(fenImport) is FenValidationResult.Valid,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Open FEN")
                    }
                    OutlinedButton(
                        onClick = {
                            val exportBundle = snapshot.puzzles.joinToString("\n\n") { p ->
                                ChessEngine.exportPgn(p.solutionMoves, p.fen, event = p.bookTitle, white = p.puzzleNumber, black = p.theme)
                            }
                            clipboard.setText(AnnotatedString(exportBundle))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export PGNs")
                    }
                }
            }
        }

        item {
            ChessCard {
                Text("Account & Library Sync", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Spacer(Modifier.height(4.dp))
                Text("Signed in as $userEmail", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                Text("${snapshot.books.size} books • ${snapshot.diagrams.size} diagrams • ${snapshot.puzzles.size} puzzles synced", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = CrimsonError)
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out", color = CrimsonError)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = IvoryText, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
