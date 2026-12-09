package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ChessLab 2.0 Core Palette
val ObsidianBg = Color(0xFF111318)
val CardSurface = Color(0xFF1B2029)
val CardSurfaceHigh = Color(0xFF232A36)
val SurfaceBorder = Color(0xFF2C3545)

val ElectricLime = Color(0xFFA3E635)
val ElectricLimeDark = Color(0xFF65A30D)
val LimeContainer = Color(0xFF22330B)
val OnLime = Color(0xFF0E1702)

val IvoryText = Color(0xFFF8FAFC)
val SlateMuted = Color(0xFF94A3B8)
val SlateDim = Color(0xFF64748B)

val SkyInfo = Color(0xFF38BDF8)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonError = Color(0xFFEF4444)
val EmeraldSuccess = Color(0xFF22C55E)

// Chessboard Theme Palettes
data class BoardColors(
    val lightSquare: Color,
    val darkSquare: Color,
    val selectedSquare: Color,
    val lastMoveHighlight: Color,
    val checkHighlight: Color,
    val coordLabelLight: Color,
    val coordLabelDark: Color,
)

val ObsidianBoardColors = BoardColors(
    lightSquare = Color(0xFF333B4A),
    darkSquare = Color(0xFF1F242E),
    selectedSquare = Color(0x66A3E635),
    lastMoveHighlight = Color(0x44A3E635),
    checkHighlight = Color(0x99EF4444),
    coordLabelLight = Color(0xFF94A3B8),
    coordLabelDark = Color(0xFFCBD5E1),
)

val WalnutBoardColors = BoardColors(
    lightSquare = Color(0xFFD6BE9E),
    darkSquare = Color(0xFF8A6243),
    selectedSquare = Color(0x77A3E635),
    lastMoveHighlight = Color(0x55FACC15),
    checkHighlight = Color(0xAAEF4444),
    coordLabelLight = Color(0xFF5C3E27),
    coordLabelDark = Color(0xFFF3E6D3),
)

val EmeraldBoardColors = BoardColors(
    lightSquare = Color(0xFFD9E4D6),
    darkSquare = Color(0xFF4B7355),
    selectedSquare = Color(0x77A3E635),
    lastMoveHighlight = Color(0x55A3E635),
    checkHighlight = Color(0xAAEF4444),
    coordLabelLight = Color(0xFF2F4B36),
    coordLabelDark = Color(0xFFEBF4E8),
)

val SlateBoardColors = BoardColors(
    lightSquare = Color(0xFFCBD5E1),
    darkSquare = Color(0xFF475569),
    selectedSquare = Color(0x77A3E635),
    lastMoveHighlight = Color(0x5538BDF8),
    checkHighlight = Color(0xAAEF4444),
    coordLabelLight = Color(0xFF334155),
    coordLabelDark = Color(0xFFF1F5F9),
)
