package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceBorder

@Composable
fun BookCoverThumbnail(
    coverKey: String,
    category: String,
    modifier: Modifier = Modifier,
) {
    val drawableId = when (coverKey.lowercase()) {
        "endgame" -> R.drawable.img_cover_endgame
        "strategy", "opening" -> R.drawable.img_cover_strategy
        else -> R.drawable.img_cover_tactics
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurfaceHigh),
    ) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = "$category book cover",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.85f)))
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Text(
                text = category,
                style = MaterialTheme.typography.labelSmall,
                color = ElectricLime,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun WeeklyLearningGraph(
    values: List<Long>,
    modifier: Modifier = Modifier,
) {
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val normalized = (0 until 7).map { idx -> values.getOrNull(idx)?.toFloat() ?: 0f }
    val maxVal = (normalized.maxOrNull() ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
        ) {
            val count = 7
            val slotW = size.width / count
            val barW = slotW * 0.44f
            normalized.forEachIndexed { idx, v ->
                val ratio = (v / maxVal).coerceIn(0.08f, 1f)
                val barH = (size.height - 16f) * ratio
                val x = idx * slotW + (slotW - barW) / 2f
                val y = size.height - barH

                drawRoundRect(
                    color = SurfaceBorder.copy(alpha = 0.35f),
                    topLeft = Offset(x, 8f),
                    size = Size(barW, size.height - 8f),
                    cornerRadius = CornerRadius(10f, 10f),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(ElectricLime, ElectricLime.copy(alpha = 0.55f))
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(10f, 10f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            days.forEachIndexed { idx, day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${normalized[idx].toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryText,
                    )
                    Text(
                        text = day,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )
                }
            }
        }
    }
}

@Composable
fun RatingProgressionChart(
    points: List<Long>,
    modifier: Modifier = Modifier,
) {
    val data = if (points.size >= 2) points else listOf(1400L, 1440L, 1480L)
    val minR = (data.minOrNull() ?: 1200L) - 40f
    val maxR = ((data.maxOrNull() ?: 1600L) + 40f).coerceAtLeast(minR + 50f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp),
    ) {
        val padX = 18f
        val padY = 18f
        val w = size.width - padX * 2
        val h = size.height - padY * 2

        val coords = data.mapIndexed { idx, value ->
            val x = padX + (idx.toFloat() / (data.size - 1).coerceAtLeast(1)) * w
            val norm = (value - minR) / (maxR - minR)
            val y = padY + (1f - norm) * h
            Offset(x, y)
        }

        // Subtle gridlines
        for (i in 0..2) {
            val gy = padY + (h / 2f) * i
            drawLine(SurfaceBorder, Offset(padX, gy), Offset(size.width - padX, gy), strokeWidth = 1f)
        }

        val linePath = Path().apply {
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, size.height - padY)
            lineTo(coords.first().x, size.height - padY)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(ElectricLime.copy(alpha = 0.28f), Color.Transparent)),
        )
        drawPath(
            path = linePath,
            color = ElectricLime,
            style = Stroke(width = 5f, cap = StrokeCap.Round),
        )
        coords.forEach { pt ->
            drawCircle(ObsidianBg, radius = 9f, center = pt)
            drawCircle(ElectricLime, radius = 6f, center = pt)
        }
    }
}

@Composable
fun EngineEvalBar(
    evalCp: Int,
    evalLabel: String,
    modifier: Modifier = Modifier,
) {
    // Clamped -800..+800 cp -> white proportion 0.05..0.95
    val whiteRatio = ((evalCp.coerceIn(-800, 800) + 800f) / 1600f).coerceIn(0.06f, 0.94f)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF1F242E)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(whiteRatio)
                    .background(IvoryText),
            )
            Text(
                text = evalLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (whiteRatio > 0.5f) ObsidianBg else IvoryText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
fun EngineEvalGraph(
    evalHistoryCp: List<Int>,
    modifier: Modifier = Modifier,
) {
    val data = if (evalHistoryCp.isEmpty()) listOf(0) else evalHistoryCp
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(90.dp),
    ) {
        val midY = size.height / 2f
        drawLine(SurfaceBorder, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)

        val stepX = if (data.size <= 1) size.width else size.width / (data.size - 1)
        val path = Path().apply {
            data.forEachIndexed { idx, cp ->
                val x = idx * stepX
                val clamped = cp.coerceIn(-600, 600) / 600f
                val y = midY - clamped * (midY - 8f)
                if (idx == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(path, SkyInfo, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}
