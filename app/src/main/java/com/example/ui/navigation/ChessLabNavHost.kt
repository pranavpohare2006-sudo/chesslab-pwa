package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.chess.BoardThemeStyle
import com.example.chess.PieceStyle
import com.example.viewmodel.ChessLabSnapshot
import com.example.ui.components.ChessCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TagPill
import com.example.ui.screens.AiAnalyzerScreen
import com.example.ui.screens.CommandCenterScreen
import com.example.ui.screens.DiagramRecognitionScreen
import com.example.ui.screens.EngineAnalysisScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.PositionExplorerScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.PuzzleArenaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartStudyScreen
import com.example.ui.screens.SpacedRepetitionScreen
import com.example.ui.theme.AmberWarning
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
import com.example.viewmodel.ChessLabViewModel
import com.example.viewmodel.DataState

object ChessRoutes {
    const val COMMAND_CENTER = "command_center"
    const val LIBRARY = "library"
    const val AI_ANALYZER = "ai_analyzer"
    const val DIAGRAM_RECOGNITION = "diagram_recognition"
    const val PUZZLE_ARENA = "puzzle_arena"
    const val SMART_STUDY = "smart_study"
    const val ENGINE_ANALYSIS = "engine_analysis"
    const val SPACED_REPETITION = "spaced_repetition"
    const val PROGRESS = "progress"
    const val POSITION_EXPLORER = "position_explorer"
    const val PDF_READER = "pdf_reader"
    const val SETTINGS = "settings"
    const val ACADEMY_HUB = "academy_hub"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChessLabNavHost(
    viewModel: ChessLabViewModel,
    userEmail: String,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val snapshotState by viewModel.snapshotState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val arenaState by viewModel.arenaState.collectAsStateWithLifecycle()
    val smartStudy by viewModel.smartStudy.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val aiBookAnswer by viewModel.aiBookAnswer.collectAsStateWithLifecycle()
    val selectedBookId by viewModel.selectedBookId.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ChessRoutes.COMMAND_CENTER

    val primaryRoutes = setOf(
        ChessRoutes.COMMAND_CENTER,
        ChessRoutes.LIBRARY,
        ChessRoutes.PUZZLE_ARENA,
        ChessRoutes.PDF_READER,
        ChessRoutes.ACADEMY_HUB,
    )

    val snapshot = (snapshotState as? DataState.Success)?.data
    val unverifiedCount = snapshot?.diagrams?.count { !it.verified } ?: 0
    val nowMs = remember(snapshot?.puzzles) { System.currentTimeMillis() }
    val dueSrsCount = snapshot?.puzzles?.count { it.savedForRevision || it.incorrectCount > 0L || it.nextReviewEpochMs <= nowMs } ?: 0

    val bottomItems = listOf(
        NavDestinationItem(ChessRoutes.COMMAND_CENTER, "Home", Icons.Filled.Dashboard, "nav_home"),
        NavDestinationItem(ChessRoutes.LIBRARY, "Library", Icons.Filled.LocalLibrary, "nav_library"),
        NavDestinationItem(ChessRoutes.PUZZLE_ARENA, "Puzzles", Icons.Filled.Extension, "nav_puzzles"),
        NavDestinationItem(ChessRoutes.PDF_READER, "Reader", Icons.AutoMirrored.Filled.MenuBook, "nav_reader"),
        NavDestinationItem(
            ChessRoutes.ACADEMY_HUB,
            "Tools",
            Icons.Filled.GridView,
            "nav_academy_hub",
            badgeCount = unverifiedCount,
        ),
    )

    val railItems = bottomItems + listOf(
        NavDestinationItem(ChessRoutes.AI_ANALYZER, "AI Book", Icons.Filled.AutoAwesome, "rail_ai_analyzer"),
        NavDestinationItem(ChessRoutes.DIAGRAM_RECOGNITION, "OCR Verify", Icons.Filled.CameraAlt, "rail_diagram_ocr", unverifiedCount),
        NavDestinationItem(ChessRoutes.SMART_STUDY, "Smart Study", Icons.Filled.School, "rail_smart_study"),
        NavDestinationItem(ChessRoutes.ENGINE_ANALYSIS, "Engine", Icons.Filled.Memory, "rail_engine"),
        NavDestinationItem(ChessRoutes.SPACED_REPETITION, "SRS Queue", Icons.Filled.Refresh, "rail_srs", dueSrsCount),
        NavDestinationItem(ChessRoutes.POSITION_EXPLORER, "Explorer", Icons.Filled.Explore, "rail_explorer"),
        NavDestinationItem(ChessRoutes.PROGRESS, "Progress", Icons.Filled.Analytics, "rail_progress"),
        NavDestinationItem(ChessRoutes.SETTINGS, "Settings", Icons.Filled.Settings, "rail_settings"),
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        val isWideLayout = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (currentRoute !in primaryRoutes) {
                    TopAppBar(
                        title = {
                            Text(
                                text = routeTitle(currentRoute),
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("top_bar_back_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = ElectricLime,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = CardSurface,
                            titleContentColor = IvoryText,
                        ),
                    )
                }
            },
            bottomBar = {
                if (!isWideLayout) {
                    NavigationBar(
                        containerColor = CardSurface,
                        contentColor = IvoryText,
                    ) {
                        bottomItems.forEach { item ->
                            val selected = currentRoute == item.route ||
                                (item.route == ChessRoutes.ACADEMY_HUB && currentRoute !in primaryRoutes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    if (item.badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = AmberWarning, contentColor = ObsidianBg) {
                                                    Text("${item.badgeCount}")
                                                }
                                            },
                                        ) {
                                            Icon(item.icon, contentDescription = item.label)
                                        }
                                    } else {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricLime,
                                    selectedTextColor = ElectricLime,
                                    indicatorColor = LimeContainer,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWideLayout) {
                    NavigationRail(
                        containerColor = CardSurface,
                        contentColor = IvoryText,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        railItems.filter { it.route != ChessRoutes.ACADEMY_HUB }.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    if (item.badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = AmberWarning, contentColor = ObsidianBg) {
                                                    Text("${item.badgeCount}")
                                                }
                                            },
                                        ) {
                                            Icon(item.icon, contentDescription = item.label)
                                        }
                                    } else {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricLime,
                                    selectedTextColor = ElectricLime,
                                    indicatorColor = LimeContainer,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = snapshotState) {
                        is DataState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(color = ElectricLime)
                                Spacer(Modifier.height(12.dp))
                                Text("Syncing your personal ChessLab academy...", color = SlateMuted)
                            }
                        }

                        is DataState.Error -> {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ChessCard {
                                    Text("Unable to Load ChessLab", style = MaterialTheme.typography.titleMedium, color = CrimsonError)
                                    Spacer(Modifier.height(6.dp))
                                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(onClick = onSignOut) {
                                        Text("Sign Out & Re-authenticate", color = ElectricLime)
                                    }
                                }
                            }
                        }

                        is DataState.Success -> {
                            val snap = state.data
                            val boardTheme = BoardThemeStyle.entries.firstOrNull {
                                it.name == snap.profile?.boardTheme
                            } ?: BoardThemeStyle.OBSIDIAN
                            val pieceStyle = PieceStyle.entries.firstOrNull {
                                it.name == snap.profile?.pieceStyle
                            } ?: PieceStyle.STAUNTON
                            val showCoordinates = snap.profile?.showCoordinates ?: true

                            ChessLabNavGraph(
                                navController = navController,
                                snapshot = snap,
                                isWideLayout = isWideLayout,
                                boardTheme = boardTheme,
                                pieceStyle = pieceStyle,
                                showCoordinates = showCoordinates,
                                viewModel = viewModel,
                                userEmail = userEmail,
                                unverifiedCount = unverifiedCount,
                                dueSrsCount = dueSrsCount,
                                onSignOut = onSignOut,
                                onImportPdf = { uri, title, author, category, ocr ->
                                    viewModel.uploadPdfBook(context, uri, title, author, category, ocr)
                                },
                                arenaState = arenaState,
                                smartStudy = smartStudy,
                                analysisState = analysisState,
                                readerState = readerState,
                                aiBookAnswer = aiBookAnswer,
                                selectedBookId = selectedBookId,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChessLabNavGraph(
    navController: NavHostController,
    snapshot: ChessLabSnapshot,
    isWideLayout: Boolean,
    boardTheme: BoardThemeStyle,
    pieceStyle: PieceStyle,
    showCoordinates: Boolean,
    viewModel: ChessLabViewModel,
    userEmail: String,
    unverifiedCount: Int,
    dueSrsCount: Int,
    onSignOut: () -> Unit,
    onImportPdf: (android.net.Uri, String, String, String, Boolean) -> Unit,
    arenaState: com.example.viewmodel.ArenaState,
    smartStudy: com.example.viewmodel.SmartStudySession,
    analysisState: com.example.viewmodel.AnalysisBoardState,
    readerState: com.example.viewmodel.PdfReaderState,
    aiBookAnswer: com.example.viewmodel.AiTaskState<com.example.ai.AiBookAnswer>,
    selectedBookId: String?,
) {
    NavHost(
        navController = navController,
        startDestination = ChessRoutes.COMMAND_CENTER,
    ) {
        composable(ChessRoutes.COMMAND_CENTER) {
            CommandCenterScreen(
                snapshot = snapshot,
                isWideLayout = isWideLayout,
                onContinueReading = { book ->
                    viewModel.openBookInReader(book)
                    navController.navigate(ChessRoutes.PDF_READER)
                },
                onContinueSolving = { puzzle ->
                    viewModel.loadPuzzle(puzzle)
                    navController.navigate(ChessRoutes.PUZZLE_ARENA)
                },
                onOpenLibrary = { navController.navigate(ChessRoutes.LIBRARY) },
                onOpenSmartStudy = { navController.navigate(ChessRoutes.SMART_STUDY) },
                onOpenRevisionQueue = { navController.navigate(ChessRoutes.SPACED_REPETITION) },
                onOpenDiagramVerification = { navController.navigate(ChessRoutes.DIAGRAM_RECOGNITION) },
            )
        }

        composable(ChessRoutes.LIBRARY) {
            LibraryScreen(
                snapshot = snapshot,
                onUploadPdf = onImportPdf,
                onOpenReader = { book ->
                    viewModel.openBookInReader(book)
                    navController.navigate(ChessRoutes.PDF_READER)
                },
                onOpenAiAnalyzer = { book ->
                    viewModel.selectBook(book.id)
                    navController.navigate(ChessRoutes.AI_ANALYZER)
                },
                onToggleBookmark = { book -> viewModel.toggleBookBookmark(book) },
                onDeleteBook = { id -> viewModel.deleteBook(id) },
            )
        }

        composable(ChessRoutes.AI_ANALYZER) {
            AiAnalyzerScreen(
                snapshot = snapshot,
                selectedBookId = selectedBookId,
                aiAnswerState = aiBookAnswer,
                onSelectBook = { id -> viewModel.selectBook(id) },
                onAskQuestion = { question, book ->
                    viewModel.askAiAboutBook(
                        question = question,
                        book = book,
                        diagrams = snapshot.diagrams.filter { it.bookId == book.id },
                        puzzles = snapshot.puzzles.filter { it.bookId == book.id },
                    )
                },
                onOpenPositionInEngine = { fen, ref, note ->
                    viewModel.openInEngineAnalysis(fen, ref, note)
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
            )
        }

        composable(ChessRoutes.DIAGRAM_RECOGNITION) {
            DiagramRecognitionScreen(
                snapshot = snapshot,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                isWideLayout = isWideLayout,
                onSaveVerifiedDiagram = { diagId, bookId, bookTitle, chapter, page, label, fen, cls, opening, notes, extracted ->
                    viewModel.verifyAndSaveDiagram(
                        diagramId = diagId,
                        bookId = bookId,
                        bookTitle = bookTitle,
                        chapter = chapter,
                        pageNumber = page,
                        label = label,
                        fen = fen,
                        classification = cls,
                        openingName = opening,
                        notes = notes,
                        extractedText = extracted,
                    )
                },
                onSendToEngine = { diag ->
                    viewModel.openInEngineAnalysis(
                        fen = diag.fen,
                        bookRef = "${diag.bookTitle} • ${diag.chapter} (p.${diag.pageNumber})",
                        authorNote = diag.extractedText,
                    )
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
            )
        }

        composable(ChessRoutes.PUZZLE_ARENA) {
            PuzzleArenaScreen(
                snapshot = snapshot,
                arenaState = arenaState,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                isWideLayout = isWideLayout,
                onSelectPuzzle = { viewModel.loadPuzzle(it) },
                onMakeMove = { viewModel.submitPuzzleMove(it) },
                onHint = { viewModel.requestPuzzleHint() },
                onRevealSolution = { viewModel.revealPuzzleSolution() },
                onUndo = { viewModel.undoPuzzleMove() },
                onRestart = { viewModel.restartPuzzle() },
                onFlipBoard = { viewModel.flipArenaBoard() },
                onToggleTimer = { viewModel.toggleArenaTimer() },
                onToggleRevision = { viewModel.toggleSaveForRevision(it) },
                onOpenEngineAnalysis = { puzzle ->
                    viewModel.openInEngineAnalysis(
                        fen = puzzle.fen,
                        bookRef = "${puzzle.bookTitle} • ${puzzle.puzzleNumber} (p.${puzzle.pageNumber})",
                        authorNote = "${puzzle.bookExplanation}\nBook solution: ${puzzle.solutionMoves.joinToString(" ")}",
                    )
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
            )
        }

        composable(ChessRoutes.SMART_STUDY) {
            SmartStudyScreen(
                snapshot = snapshot,
                session = smartStudy,
                arenaState = arenaState,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                onStartSession = { title, summary, book, queue ->
                    viewModel.startSmartStudySession(title, summary, book, queue)
                },
                onAdvanceSession = { delta -> viewModel.advanceSmartStudy(delta) },
                onMakeMove = { move -> viewModel.submitPuzzleMove(move) },
            )
        }

        composable(ChessRoutes.ENGINE_ANALYSIS) {
            EngineAnalysisScreen(
                analysisState = analysisState,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                isWideLayout = isWideLayout,
                onMakeMove = { viewModel.makeAnalysisMove(it) },
                onUndoMove = { viewModel.undoAnalysisMove() },
                onLoadFen = { fen -> viewModel.openInEngineAnalysis(fen) },
                onRequestAiCoach = { viewModel.requestAiCoachForAnalysis() },
            )
        }

        composable(ChessRoutes.SPACED_REPETITION) {
            SpacedRepetitionScreen(
                snapshot = snapshot,
                onSolveNow = { puzzle ->
                    viewModel.loadPuzzle(puzzle)
                    navController.navigate(ChessRoutes.PUZZLE_ARENA)
                },
                onScheduleInterval = { puzzle, days ->
                    viewModel.scheduleSrsInterval(puzzle, days)
                },
            )
        }

        composable(ChessRoutes.PROGRESS) {
            ProgressScreen(
                snapshot = snapshot,
                isWideLayout = isWideLayout,
            )
        }

        composable(ChessRoutes.POSITION_EXPLORER) {
            PositionExplorerScreen(
                snapshot = snapshot,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                onOpenInEngine = { fen, ref, note ->
                    viewModel.openInEngineAnalysis(fen, ref, note)
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
            )
        }

        composable(ChessRoutes.PDF_READER) {
            PdfReaderScreen(
                snapshot = snapshot,
                selectedBookId = selectedBookId,
                readerState = readerState,
                boardTheme = boardTheme,
                pieceStyle = pieceStyle,
                showCoordinates = showCoordinates,
                isWideLayout = isWideLayout,
                onOpenBook = { book -> viewModel.openBookInReader(book) },
                onNavigatePage = { book, page -> viewModel.navigateReaderPage(book, page) },
                onSetBoardPosition = { fen, label -> viewModel.setReaderBoardPosition(fen, label) },
                onMakeBoardMove = { move -> viewModel.makeReaderBoardMove(move) },
                onZoomChange = { zoom -> viewModel.setReaderZoom(zoom) },
                onScanPageAi = { book -> viewModel.scanCurrentPdfPageWithAi(book) },
                onSaveBookmark = { book, page, highlight, note, fen ->
                    viewModel.addReaderBookmark(book, page, highlight, note, fen)
                },
                onOpenInEngine = { fen, ref, note ->
                    viewModel.openInEngineAnalysis(fen, ref, note)
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
            )
        }

        composable(ChessRoutes.SETTINGS) {
            SettingsScreen(
                snapshot = snapshot,
                userEmail = userEmail,
                onSaveSettings = { theme, piece, coords, sound, timer, goal, name ->
                    viewModel.updateUserSettings(theme, piece, coords, sound, timer, goal, name)
                },
                onImportFenToEngine = { fen ->
                    viewModel.openInEngineAnalysis(fen, "Imported FEN", "")
                    navController.navigate(ChessRoutes.ENGINE_ANALYSIS)
                },
                onSignOut = onSignOut,
            )
        }

        composable(ChessRoutes.ACADEMY_HUB) {
            AcademyToolsHubScreen(
                unverifiedDiagrams = unverifiedCount,
                dueRevisionCount = dueSrsCount,
                totalPositions = snapshot.diagrams.size + snapshot.puzzles.size,
                onNavigate = { route -> navController.navigate(route) },
            )
        }
    }
}

private data class HubToolEntry(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeText: String? = null,
    val testTag: String,
)

@Composable
private fun AcademyToolsHubScreen(
    unverifiedDiagrams: Int,
    dueRevisionCount: Int,
    totalPositions: Int,
    onNavigate: (String) -> Unit,
) {
    val tools = listOf(
        HubToolEntry(
            route = ChessRoutes.AI_ANALYZER,
            title = "AI Book Analyzer",
            subtitle = "9-domain study taxonomy & grounded chapter/page Q&A",
            icon = Icons.Filled.AutoAwesome,
            accent = SkyInfo,
            testTag = "hub_ai_analyzer",
        ),
        HubToolEntry(
            route = ChessRoutes.DIAGRAM_RECOGNITION,
            title = "Chess Diagram Recognition",
            subtitle = "Visual OCR comparison, manual board correction & FEN validation",
            icon = Icons.Filled.CameraAlt,
            accent = if (unverifiedDiagrams > 0) AmberWarning else ElectricLime,
            badgeText = if (unverifiedDiagrams > 0) "$unverifiedDiagrams to verify" else "All verified",
            testTag = "hub_diagram_recognition",
        ),
        HubToolEntry(
            route = ChessRoutes.SMART_STUDY,
            title = "Smart Study Mode",
            subtitle = "Targeted sessions by book, chapter, mistakes, or motifs",
            icon = Icons.Filled.School,
            accent = ElectricLime,
            testTag = "hub_smart_study",
        ),
        HubToolEntry(
            route = ChessRoutes.ENGINE_ANALYSIS,
            title = "Chess Engine Analysis",
            subtitle = "Eval bar, candidate lines, principal variations & AI coach",
            icon = Icons.Filled.Memory,
            accent = SkyInfo,
            testTag = "hub_engine_analysis",
        ),
        HubToolEntry(
            route = ChessRoutes.SPACED_REPETITION,
            title = "Spaced Repetition",
            subtitle = "1d / 3d / 7d / 30d review queue & weakness analytics",
            icon = Icons.Filled.Refresh,
            accent = AmberWarning,
            badgeText = "$dueRevisionCount due",
            testTag = "hub_spaced_repetition",
        ),
        HubToolEntry(
            route = ChessRoutes.POSITION_EXPLORER,
            title = "Position Explorer",
            subtitle = "Search uploaded books by FEN, PGN, opening, or piece balance",
            icon = Icons.Filled.Explore,
            accent = ElectricLime,
            badgeText = "$totalPositions positions",
            testTag = "hub_position_explorer",
        ),
        HubToolEntry(
            route = ChessRoutes.PROGRESS,
            title = "My Chess Progress",
            subtitle = "Accuracy, first-try rate, theme mastery & rating progression",
            icon = Icons.Filled.Analytics,
            accent = SkyInfo,
            testTag = "hub_progress",
        ),
        HubToolEntry(
            route = ChessRoutes.SETTINGS,
            title = "Academy Settings & Tools",
            subtitle = "Board themes, Staunton piece sets, FEN/PGN tools & sync",
            icon = Icons.Filled.Settings,
            accent = SlateMuted,
            testTag = "hub_settings",
        ),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("academy_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "ChessLab Intelligence Modules",
                subtitle = "Every study engine, verification workbench, and analytics dashboard",
            )
        }

        items(tools, key = { it.route }) { tool ->
            ChessCard(
                onClick = { onNavigate(tool.route) },
                modifier = Modifier.fillMaxWidth().testTag(tool.testTag),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tool.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(tool.icon, contentDescription = tool.title, tint = tool.accent, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tool.title, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                            if (tool.badgeText != null) {
                                TagPill(tool.badgeText, color = tool.accent)
                            }
                        }
                        Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
            }
        }
    }
}

private fun routeTitle(route: String): String = when (route) {
    ChessRoutes.AI_ANALYZER -> "AI Book Analyzer"
    ChessRoutes.DIAGRAM_RECOGNITION -> "Diagram Verification"
    ChessRoutes.SMART_STUDY -> "Smart Study Mode"
    ChessRoutes.ENGINE_ANALYSIS -> "Engine Analysis"
    ChessRoutes.SPACED_REPETITION -> "Spaced Repetition"
    ChessRoutes.POSITION_EXPLORER -> "Position Explorer"
    ChessRoutes.PROGRESS -> "My Chess Progress"
    ChessRoutes.SETTINGS -> "Settings & Tools"
    else -> "ChessLab 2.0"
}
