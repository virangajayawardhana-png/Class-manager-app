package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamGrading
import com.example.ui.state.ExamStats
import com.example.ui.state.RankedExamRow
import com.example.ui.state.StudentProgressPoint
import com.example.ui.theme.ClassManagerTheme
import java.util.Locale

@Composable
fun ClassTrendLineChart(
    statsList: List<ExamStats>,
    passPercent: Double,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = sem.cardBorder
    val passColor = sem.warning
    val pointCenterColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (statsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Add exams and enter marks to see class trends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem(color = lineColor, label = "Class Avg %")
            ChartLegendItem(color = passColor, label = "Pass Line (${String.format(Locale.US, "%.0f%%", passPercent)})", dashed = true)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            val leftPad = 14.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 16.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val bottomY = topPad + chartH

            // Gridlines at 0, 25, 50, 75, 100
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = bottomY - frac * chartH
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Pass threshold dashed line
            val passY = bottomY - (passPercent.coerceIn(0.0, 100.0).toFloat() / 100f) * chartH
            drawLine(
                color = passColor.copy(alpha = 0.85f),
                start = Offset(leftPad, passY),
                end = Offset(size.width - rightPad, passY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            val coords = statsList.mapIndexed { idx, st ->
                val x = if (statsList.size == 1) leftPad + chartW / 2f
                else leftPad + (idx.toFloat() / (statsList.size - 1)) * chartW
                val y = bottomY - (st.averagePercent.coerceIn(0.0, 100.0).toFloat() / 100f) * chartH
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, bottomY)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, bottomY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.26f), lineColor.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = bottomY
                    )
                )

                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    coords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 6.dp.toPx(), center = pt)
                drawCircle(color = pointCenterColor, radius = 3.dp.toPx(), center = pt)
            }
        }

        // X-axis exam labels + % badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            statsList.forEach { st ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.0f%%", st.averagePercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = st.exam.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StudentVsClassChart(
    points: List<StudentProgressPoint>,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    val studentColor = sem.success
    val classColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = sem.cardBorder
    val dotBg = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No exams recorded yet for this class.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem(color = studentColor, label = "Student Score")
            ChartLegendItem(color = classColor, label = "Class Average", dashed = true)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            val leftPad = 14.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 16.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val bottomY = topPad + chartH

            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = bottomY - frac * chartH
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            fun xFor(idx: Int): Float =
                if (points.size == 1) leftPad + chartW / 2f
                else leftPad + (idx.toFloat() / (points.size - 1)) * chartW

            fun yFor(pct: Double): Float =
                bottomY - (pct.coerceIn(0.0, 100.0).toFloat() / 100f) * chartH

            val classCoords = points.mapIndexed { i, p -> Offset(xFor(i), yFor(p.classAveragePercent)) }
            if (classCoords.size >= 2) {
                val p = Path().apply {
                    moveTo(classCoords.first().x, classCoords.first().y)
                    classCoords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = p,
                    color = classColor.copy(alpha = 0.75f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        cap = StrokeCap.Round
                    )
                )
            }
            classCoords.forEach { pt ->
                drawCircle(color = classColor.copy(alpha = 0.85f), radius = 3.5.dp.toPx(), center = pt)
            }

            val stuCoords = points.mapIndexedNotNull { i, p ->
                p.studentPercent?.let { Offset(xFor(i), yFor(it)) }
            }
            if (stuCoords.size >= 2) {
                val fill = Path().apply {
                    moveTo(stuCoords.first().x, bottomY)
                    stuCoords.forEach { lineTo(it.x, it.y) }
                    lineTo(stuCoords.last().x, bottomY)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(studentColor.copy(alpha = 0.22f), studentColor.copy(alpha = 0.01f)),
                        startY = topPad,
                        endY = bottomY
                    )
                )
                val line = Path().apply {
                    moveTo(stuCoords.first().x, stuCoords.first().y)
                    stuCoords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = line,
                    color = studentColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            stuCoords.forEach { pt ->
                drawCircle(color = studentColor, radius = 6.dp.toPx(), center = pt)
                drawCircle(color = dotBg, radius = 3.dp.toPx(), center = pt)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    val label = when {
                        pt.absent -> "AB"
                        pt.studentPercent != null -> String.format(Locale.US, "%.0f%%", pt.studentPercent)
                        else -> "—"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (pt.absent) sem.danger else sem.success,
                        maxLines = 1
                    )
                    Text(
                        text = pt.exam.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ExamScoreBarChart(
    rows: List<RankedExamRow>,
    maxMarks: Double,
    modifier: Modifier = Modifier
) {
    val sem = ClassManagerTheme.semantic
    if (rows.isEmpty()) {
        Text(
            "No students in this class yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            val (barColor, bgColor, fgColor) = gradeColors(row.grade)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sem.subtleSurface,
                border = BorderStroke(1.dp, sem.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = row.rank?.let { "#$it" } ?: "—",
                            backgroundColor = if (row.rank != null && row.rank <= 3) sem.infoContainer else MaterialTheme.colorScheme.surface,
                            contentColor = if (row.rank != null && row.rank <= 3) sem.onInfoContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = row.student.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val scoreText = when {
                            row.mark == null -> "Pending"
                            row.mark.absent -> "AB"
                            else -> "${ExamGrading.formatScore(row.mark.marks)}/${ExamGrading.formatScore(maxMarks)} (${String.format(Locale.US, "%.0f%%", row.percent)})"
                        }
                        Text(
                            text = scoreText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = row.grade,
                            backgroundColor = bgColor,
                            contentColor = fgColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(sem.cardBorder.copy(alpha = 0.6f))
                    ) {
                        val frac = if (row.mark == null || row.mark.absent) 0f
                        else (row.percent.coerceIn(0.0, 100.0) / 100.0).toFloat()
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (dashed) {
            Canvas(modifier = Modifier.width(16.dp).height(4.dp)) {
                drawLine(
                    color = color,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Spacer(Modifier.width(0.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun gradeColors(grade: String): Triple<Color, Color, Color> {
    val sem = ClassManagerTheme.semantic
    return when (grade) {
        "A" -> Triple(sem.success, sem.successContainer, sem.onSuccessContainer)
        "B" -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        "C" -> Triple(sem.info, sem.infoContainer, sem.onInfoContainer)
        "S" -> Triple(sem.warning, sem.warningContainer, sem.onWarningContainer)
        "W", "AB" -> Triple(sem.danger, sem.dangerContainer, sem.onDangerContainer)
        else -> Triple(MaterialTheme.colorScheme.onSurfaceVariant, sem.subtleSurface, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
