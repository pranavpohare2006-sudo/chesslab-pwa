package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.chess.ChessPiece
import com.example.chess.PieceColor
import com.example.chess.PieceStyle
import com.example.chess.PieceType

@Composable
fun StauntonPieceView(
    piece: ChessPiece,
    style: PieceStyle = PieceStyle.STAUNTON,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawStauntonPiece(piece = piece, style = style, topLeft = Offset.Zero, squareSize = size.minDimension)
    }
}

fun DrawScope.drawStauntonPiece(
    piece: ChessPiece,
    style: PieceStyle,
    topLeft: Offset,
    squareSize: Float,
) {
    val isWhite = piece.color == PieceColor.WHITE
    val fill = when {
        isWhite && style == PieceStyle.CLASSIC -> Color(0xFFFFFBEB)
        isWhite -> Color(0xFFF8FAFC)
        style == PieceStyle.NEO -> Color(0xFF0F172A)
        else -> Color(0xFF1A1F29)
    }
    val stroke = if (isWhite) Color(0xFF111318) else Color(0xFFCBD5E1)
    val accent = if (isWhite) Color(0xFF64748B) else Color(0xFF94A3B8)
    val strokeWidth = (squareSize * 0.045f).coerceAtLeast(1.4f)

    fun px(xNorm: Float): Float = topLeft.x + xNorm * squareSize
    fun py(yNorm: Float): Float = topLeft.y + yNorm * squareSize

    when (piece.type) {
        PieceType.PAWN -> {
            // Base
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.24f), py(0.75f)),
                size = Size(squareSize * 0.52f, squareSize * 0.13f),
                cornerRadius = CornerRadius(squareSize * 0.05f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.24f), py(0.75f)),
                size = Size(squareSize * 0.52f, squareSize * 0.13f),
                cornerRadius = CornerRadius(squareSize * 0.05f),
                style = Stroke(strokeWidth),
            )
            // Body stem
            val body = Path().apply {
                moveTo(px(0.32f), py(0.75f))
                quadraticTo(px(0.42f), py(0.55f), px(0.41f), py(0.42f))
                lineTo(px(0.59f), py(0.42f))
                quadraticTo(px(0.58f), py(0.55f), px(0.68f), py(0.75f))
                close()
            }
            drawPath(body, fill, style = Fill)
            drawPath(body, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            // Collar
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.35f), py(0.38f)),
                size = Size(squareSize * 0.30f, squareSize * 0.06f),
                cornerRadius = CornerRadius(squareSize * 0.03f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.35f), py(0.38f)),
                size = Size(squareSize * 0.30f, squareSize * 0.06f),
                cornerRadius = CornerRadius(squareSize * 0.03f),
                style = Stroke(strokeWidth),
            )
            // Head orb
            drawCircle(fill, radius = squareSize * 0.13f, center = Offset(px(0.50f), py(0.26f)))
            drawCircle(stroke, radius = squareSize * 0.13f, center = Offset(px(0.50f), py(0.26f)), style = Stroke(strokeWidth))
        }

        PieceType.ROOK -> {
            // Base
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.20f), py(0.76f)),
                size = Size(squareSize * 0.60f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.20f), py(0.76f)),
                size = Size(squareSize * 0.60f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
                style = Stroke(strokeWidth),
            )
            val tower = Path().apply {
                moveTo(px(0.27f), py(0.76f))
                lineTo(px(0.32f), py(0.34f))
                lineTo(px(0.24f), py(0.28f))
                lineTo(px(0.24f), py(0.14f))
                lineTo(px(0.34f), py(0.14f))
                lineTo(px(0.34f), py(0.21f))
                lineTo(px(0.44f), py(0.21f))
                lineTo(px(0.44f), py(0.14f))
                lineTo(px(0.56f), py(0.14f))
                lineTo(px(0.56f), py(0.21f))
                lineTo(px(0.66f), py(0.21f))
                lineTo(px(0.66f), py(0.14f))
                lineTo(px(0.76f), py(0.14f))
                lineTo(px(0.76f), py(0.28f))
                lineTo(px(0.68f), py(0.34f))
                lineTo(px(0.73f), py(0.76f))
                close()
            }
            drawPath(tower, fill, style = Fill)
            drawPath(tower, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            drawLine(accent, Offset(px(0.32f), py(0.34f)), Offset(px(0.68f), py(0.34f)), strokeWidth * 0.8f)
        }

        PieceType.KNIGHT -> {
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.20f), py(0.76f)),
                size = Size(squareSize * 0.60f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.20f), py(0.76f)),
                size = Size(squareSize * 0.60f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
                style = Stroke(strokeWidth),
            )
            val horse = Path().apply {
                moveTo(px(0.28f), py(0.76f))
                quadraticTo(px(0.25f), py(0.46f), px(0.40f), py(0.22f))
                lineTo(px(0.45f), py(0.12f)) // ear
                lineTo(px(0.53f), py(0.20f))
                lineTo(px(0.62f), py(0.14f)) // second ear
                lineTo(px(0.65f), py(0.25f))
                lineTo(px(0.80f), py(0.40f)) // muzzle
                lineTo(px(0.73f), py(0.49f))
                lineTo(px(0.55f), py(0.44f)) // jaw
                quadraticTo(px(0.63f), py(0.56f), px(0.70f), py(0.76f))
                close()
            }
            drawPath(horse, fill, style = Fill)
            drawPath(horse, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            drawCircle(stroke, radius = squareSize * 0.025f, center = Offset(px(0.59f), py(0.30f)))
        }

        PieceType.BISHOP -> {
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.21f), py(0.76f)),
                size = Size(squareSize * 0.58f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.21f), py(0.76f)),
                size = Size(squareSize * 0.58f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
                style = Stroke(strokeWidth),
            )
            val mitre = Path().apply {
                moveTo(px(0.31f), py(0.76f))
                quadraticTo(px(0.35f), py(0.58f), px(0.38f), py(0.50f))
                quadraticTo(px(0.29f), py(0.34f), px(0.50f), py(0.18f))
                quadraticTo(px(0.71f), py(0.34f), px(0.62f), py(0.50f))
                quadraticTo(px(0.65f), py(0.58f), px(0.69f), py(0.76f))
                close()
            }
            drawPath(mitre, fill, style = Fill)
            drawPath(mitre, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            // Finial ball
            drawCircle(fill, radius = squareSize * 0.055f, center = Offset(px(0.50f), py(0.13f)))
            drawCircle(stroke, radius = squareSize * 0.055f, center = Offset(px(0.50f), py(0.13f)), style = Stroke(strokeWidth))
            // Mitre diagonal slit
            drawLine(accent, Offset(px(0.44f), py(0.31f)), Offset(px(0.56f), py(0.41f)), strokeWidth * 1.1f, cap = StrokeCap.Round)
        }

        PieceType.QUEEN -> {
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.18f), py(0.76f)),
                size = Size(squareSize * 0.64f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.18f), py(0.76f)),
                size = Size(squareSize * 0.64f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
                style = Stroke(strokeWidth),
            )
            val crown = Path().apply {
                moveTo(px(0.27f), py(0.76f))
                lineTo(px(0.16f), py(0.28f))
                lineTo(px(0.35f), py(0.48f))
                lineTo(px(0.36f), py(0.21f))
                lineTo(px(0.50f), py(0.45f))
                lineTo(px(0.50f), py(0.18f))
                lineTo(px(0.50f), py(0.45f))
                lineTo(px(0.64f), py(0.21f))
                lineTo(px(0.65f), py(0.48f))
                lineTo(px(0.84f), py(0.28f))
                lineTo(px(0.73f), py(0.76f))
                close()
            }
            drawPath(crown, fill, style = Fill)
            drawPath(crown, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            // Coronet orbs
            listOf(
                Offset(px(0.16f), py(0.25f)),
                Offset(px(0.36f), py(0.18f)),
                Offset(px(0.50f), py(0.15f)),
                Offset(px(0.64f), py(0.18f)),
                Offset(px(0.84f), py(0.25f)),
            ).forEach { pt ->
                drawCircle(fill, radius = squareSize * 0.042f, center = pt)
                drawCircle(stroke, radius = squareSize * 0.042f, center = pt, style = Stroke(strokeWidth * 0.85f))
            }
        }

        PieceType.KING -> {
            drawRoundRect(
                color = fill,
                topLeft = Offset(px(0.18f), py(0.76f)),
                size = Size(squareSize * 0.64f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(px(0.18f), py(0.76f)),
                size = Size(squareSize * 0.64f, squareSize * 0.12f),
                cornerRadius = CornerRadius(squareSize * 0.04f),
                style = Stroke(strokeWidth),
            )
            // Cross finial
            drawLine(stroke, Offset(px(0.50f), py(0.10f)), Offset(px(0.50f), py(0.28f)), strokeWidth * 1.4f, cap = StrokeCap.Round)
            drawLine(stroke, Offset(px(0.41f), py(0.17f)), Offset(px(0.59f), py(0.17f)), strokeWidth * 1.4f, cap = StrokeCap.Round)

            val crown = Path().apply {
                moveTo(px(0.28f), py(0.76f))
                lineTo(px(0.19f), py(0.42f))
                quadraticTo(px(0.34f), py(0.25f), px(0.50f), py(0.34f))
                quadraticTo(px(0.66f), py(0.25f), px(0.81f), py(0.42f))
                lineTo(px(0.72f), py(0.76f))
                close()
            }
            drawPath(crown, fill, style = Fill)
            drawPath(crown, stroke, style = Stroke(strokeWidth, join = StrokeJoin.Round))
            drawLine(accent, Offset(px(0.27f), py(0.66f)), Offset(px(0.73f), py(0.66f)), strokeWidth * 0.9f)
        }
    }
}
