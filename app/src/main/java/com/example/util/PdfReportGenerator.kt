package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.DateUtils
import com.example.data.ExamGrading
import com.example.data.local.ExamEntity
import com.example.ui.state.ClassManagerUiState
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 pt @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)

    private val TEAL_DARK = Color.parseColor("#0F766E")
    private val TEAL = Color.parseColor("#0D9488")
    private val EMERALD = Color.parseColor("#059669")
    private val CYAN = Color.parseColor("#0E7490")
    private val AMBER = Color.parseColor("#D97706")
    private val ROSE = Color.parseColor("#E11D48")
    private val SLATE_900 = Color.parseColor("#0F172A")
    private val SLATE_700 = Color.parseColor("#334155")
    private val SLATE_500 = Color.parseColor("#64748B")
    private val SLATE_200 = Color.parseColor("#E2E8F0")
    private val SLATE_100 = Color.parseColor("#F1F5F9")
    private val SLATE_50 = Color.parseColor("#F8FAFC")

    fun writePdfToCacheAndGetUri(context: Context, fileName: String, bytes: ByteArray): Uri {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) reportsDir.mkdirs()
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outFile = File(reportsDir, if (safeName.endsWith(".pdf")) safeName else "$safeName.pdf")
        outFile.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun generateSingleExamPdf(state: ClassManagerUiState, exam: ExamEntity): ByteArray {
        val doc = PdfDocument()
        val stats = state.examStats(exam)
        val rankedRows = state.rankedRowsForExam(exam)
        val className = state.className(exam.classId)
        val institute = state.settings.instituteName.ifBlank { "Science Tuition Academy" }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = drawHeaderBanner(
            canvas = canvas,
            institute = institute,
            title = exam.title,
            subtitle = "$className • ${exam.subject.ifBlank { "Science" }} • Date: ${exam.date} • Max: ${ExamGrading.formatScore(exam.maxMarks)} • Pass: ${ExamGrading.formatScore(exam.passMarks)}"
        )

        // KPI Row
        val kpis = listOf(
            KpiSpec("STUDENTS", "${stats.presentCount}/${stats.totalStudents}", "${stats.absentCount} absent", SLATE_900),
            KpiSpec("CLASS AVG", String.format(Locale.US, "%.1f%%", stats.averagePercent), "Across graded", TEAL),
            KpiSpec("PASS RATE", "${stats.passRate}%", "${stats.passCount} passed", EMERALD),
            KpiSpec(
                "HIGH / LOW",
                "${String.format(Locale.US, "%.0f", stats.highestPercent)}% / ${String.format(Locale.US, "%.0f", stats.lowestPercent)}%",
                stats.topStudentName.take(18),
                CYAN
            )
        )
        y = drawKpiRow(canvas, y, kpis)

        // Grade distribution strip
        y = drawGradeDistribution(canvas, y, stats.gradeCounts)

        // Embedded bar chart
        val passPct = ExamGrading.percent(exam.passMarks, exam.maxMarks)
        val chartBars = rankedRows.filter { it.mark != null && !it.mark.absent }.take(12).map {
            BarDatum(it.student.name.split(" ").firstOrNull() ?: it.student.name, it.percent, it.grade)
        }
        if (chartBars.isNotEmpty()) {
            y = drawScoreBarChart(canvas, y, "Student Scores (%)", chartBars, passPct)
        }

        // Table Header
        y = drawSectionLabel(canvas, y, "Ranked Student Marks (${rankedRows.size})")
        y = drawSingleExamTableHeader(canvas, y)

        val rowHeight = 24f
        val footerReserve = 42f

        rankedRows.forEachIndexed { idx, row ->
            if (y + rowHeight > PAGE_HEIGHT - footerReserve) {
                drawFooter(canvas, pageNumber, institute, "Generated ${DateUtils.todayIso()}")
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawMiniContinuationHeader(canvas, exam.title, className)
                y = drawSingleExamTableHeader(canvas, y)
            }
            val bgPaint = Paint().apply {
                color = if (idx % 2 == 0) Color.WHITE else SLATE_50
                style = Paint.Style.FILL
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, bgPaint)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_900
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val boldPaint = Paint(textPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val baseline = y + 16f
            canvas.drawText(row.rank?.let { "#$it" } ?: "—", MARGIN + 8f, baseline, boldPaint)
            canvas.drawText(truncate(row.student.name, 26), MARGIN + 48f, baseline, textPaint)

            val markStr = when {
                row.mark == null -> "—"
                row.mark.absent -> "AB"
                else -> "${ExamGrading.formatScore(row.mark.marks)} / ${ExamGrading.formatScore(exam.maxMarks)}"
            }
            canvas.drawText(markStr, MARGIN + 215f, baseline, boldPaint)

            val pctStr = when {
                row.mark == null || row.mark.absent -> "—"
                else -> String.format(Locale.US, "%.1f%%", row.percent)
            }
            canvas.drawText(pctStr, MARGIN + 298f, baseline, textPaint)

            // Grade pill
            val pillColor = gradeColor(row.grade)
            val pillRect = RectF(MARGIN + 350f, y + 5f, MARGIN + 382f, y + 19f)
            canvas.drawRoundRect(pillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor })
            val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(row.grade, pillRect.centerX(), y + 15f, pillText)

            val statusText = when {
                row.mark == null -> "Pending"
                row.mark.absent -> "Absent"
                row.mark.note.isNotBlank() -> truncate(row.mark.note, 22)
                row.passed -> "Pass"
                else -> "Needs Focus"
            }
            textPaint.color = when {
                row.mark == null -> SLATE_500
                row.mark.absent || !row.passed -> ROSE
                else -> SLATE_700
            }
            canvas.drawText(statusText, MARGIN + 398f, baseline, textPaint)

            canvas.drawLine(
                MARGIN,
                y + rowHeight,
                PAGE_WIDTH - MARGIN,
                y + rowHeight,
                Paint().apply { color = SLATE_200; strokeWidth = 0.7f }
            )
            y += rowHeight
        }

        drawFooter(canvas, pageNumber, institute, "Generated ${DateUtils.todayIso()}")
        doc.finishPage(page)

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }

    fun generateClassProgressPdf(state: ClassManagerUiState): ByteArray {
        val doc = PdfDocument()
        val classId = state.activeClassId
        val className = state.className(classId)
        val institute = state.settings.instituteName.ifBlank { "Science Tuition Academy" }
        val exams = state.examsInClass(classId)
        val students = state.studentsInClass(classId)

        val examStatsList = exams.map { state.examStats(it) }
        val overallAvg = examStatsList.filter { it.presentCount > 0 }.map { it.averagePercent }.let {
            if (it.isNotEmpty()) it.average() else 0.0
        }

        // Compute per-student averages across exams
        data class MatrixSummary(
            val name: String,
            val scores: List<String>,
            val avg: Double?,
            val delta: Double?
        )

        val summaries = students.map { stu ->
            val pts = exams.map { ex ->
                val mk = state.markFor(ex.id, stu.id)
                when {
                    mk == null -> null to "—"
                    mk.absent -> null to "AB"
                    else -> {
                        val p = ExamGrading.percent(mk.marks, ex.maxMarks)
                        p to String.format(Locale.US, "%.0f%%", p)
                    }
                }
            }
            val numeric = pts.mapNotNull { it.first }
            val avg = if (numeric.isNotEmpty()) numeric.average() else null
            val delta = if (numeric.size >= 2) numeric.last() - numeric.first() else null
            MatrixSummary(stu.name, pts.map { it.second }, avg, delta)
        }.sortedByDescending { it.avg ?: -1.0 }

        val bestStudent = summaries.firstOrNull { it.avg != null }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = drawHeaderBanner(
            canvas = canvas,
            institute = institute,
            title = "Full Class Progress Report",
            subtitle = "$className • ${exams.size} Exam(s) • ${students.size} Student(s) • Generated ${DateUtils.todayIso()}"
        )

        val kpis = listOf(
            KpiSpec("EXAMS", exams.size.toString(), "Tracked assessments", SLATE_900),
            KpiSpec("STUDENTS", students.size.toString(), "Active in class", CYAN),
            KpiSpec("OVERALL AVG", String.format(Locale.US, "%.1f%%", overallAvg), "Class mean score", TEAL),
            KpiSpec(
                "TOP PERFORMER",
                bestStudent?.let { String.format(Locale.US, "%.1f%%", it.avg) } ?: "—",
                bestStudent?.name?.take(18) ?: "No marks",
                EMERALD
            )
        )
        y = drawKpiRow(canvas, y, kpis)

        // Trend Line Chart
        if (examStatsList.isNotEmpty()) {
            val points = examStatsList.map { st ->
                TrendDatum(truncate(st.exam.title, 11), st.averagePercent)
            }
            y = drawTrendLineChart(canvas, y, "Class Average Trend Across Exams (%)", points)
        }

        // Matrix Table (show up to 6 most recent exams so columns fit cleanly on A4 portrait)
        val shownExams = exams.takeLast(6)
        val offset = (exams.size - shownExams.size).coerceAtLeast(0)
        y = drawSectionLabel(
            canvas,
            y,
            if (offset > 0) "Student Progress Matrix (Latest ${shownExams.size} of ${exams.size} Exams)"
            else "Student Progress Matrix"
        )

        val nameColW = 148f
        val avgColW = 58f
        val trendColW = 52f
        val gradeColW = 42f
        val remainingW = CONTENT_WIDTH - nameColW - avgColW - trendColW - gradeColW
        val examColW = if (shownExams.isNotEmpty()) remainingW / shownExams.size else remainingW

        fun drawMatrixHeader(startY: Float): Float {
            val h = 28f
            canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + h, Paint().apply { color = SLATE_100 })
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_700
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("STUDENT", MARGIN + 6f, startY + 17f, hp)
            var cx = MARGIN + nameColW
            shownExams.forEach { ex ->
                hp.textAlign = Paint.Align.CENTER
                canvas.drawText(truncate(ex.title, 9), cx + examColW / 2f, startY + 13f, hp)
                hp.textSize = 7f
                hp.color = SLATE_500
                canvas.drawText(ex.date.takeLast(5), cx + examColW / 2f, startY + 23f, hp)
                hp.textSize = 8f
                hp.color = SLATE_700
                cx += examColW
            }
            hp.textAlign = Paint.Align.CENTER
            canvas.drawText("AVG", cx + avgColW / 2f, startY + 17f, hp)
            cx += avgColW
            canvas.drawText("TREND", cx + trendColW / 2f, startY + 17f, hp)
            cx += trendColW
            canvas.drawText("GRD", cx + gradeColW / 2f, startY + 17f, hp)
            return startY + h
        }

        y = drawMatrixHeader(y)
        val rowH = 24f
        val footerReserve = 42f

        summaries.forEachIndexed { idx, row ->
            if (y + rowH > PAGE_HEIGHT - footerReserve) {
                drawFooter(canvas, pageNumber, institute, "Generated ${DateUtils.todayIso()}")
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawMiniContinuationHeader(canvas, "Full Class Progress Report", className)
                y = drawMatrixHeader(y)
            }
            canvas.drawRect(
                MARGIN,
                y,
                PAGE_WIDTH - MARGIN,
                y + rowH,
                Paint().apply { color = if (idx % 2 == 0) Color.WHITE else SLATE_50 }
            )
            val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_900
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(truncate(row.name, 22), MARGIN + 6f, y + 15.5f, np)

            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_700
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            var cx = MARGIN + nameColW
            val displayedScores = row.scores.drop(offset)
            displayedScores.forEach { score ->
                cp.color = if (score == "AB") ROSE else SLATE_700
                canvas.drawText(score, cx + examColW / 2f, y + 15.5f, cp)
                cx += examColW
            }

            cp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            cp.color = SLATE_900
            canvas.drawText(
                row.avg?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                cx + avgColW / 2f,
                y + 15.5f,
                cp
            )
            cx += avgColW

            val deltaText = row.delta?.let { d ->
                val sign = if (d >= 0) "+" else ""
                "$sign${String.format(Locale.US, "%.0f", d)}%"
            } ?: "—"
            cp.color = when {
                row.delta == null -> SLATE_500
                row.delta >= 0 -> EMERALD
                else -> ROSE
            }
            canvas.drawText(deltaText, cx + trendColW / 2f, y + 15.5f, cp)
            cx += trendColW

            val grd = row.avg?.let { ExamGrading.gradeFor(it, absent = false) } ?: "—"
            val pill = RectF(cx + 8f, y + 5f, cx + gradeColW - 8f, y + 19f)
            canvas.drawRoundRect(pill, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gradeColor(grd) })
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(grd, pill.centerX(), y + 15f, gp)

            canvas.drawLine(MARGIN, y + rowH, PAGE_WIDTH - MARGIN, y + rowH, Paint().apply { color = SLATE_200; strokeWidth = 0.7f })
            y += rowH
        }

        drawFooter(canvas, pageNumber, institute, "Generated ${DateUtils.todayIso()}")
        doc.finishPage(page)

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }

    private data class KpiSpec(val label: String, val value: String, val sub: String, val accent: Int)
    private data class BarDatum(val label: String, val percent: Double, val grade: String)
    private data class TrendDatum(val label: String, val percent: Double)

    private fun drawHeaderBanner(canvas: Canvas, institute: String, title: String, subtitle: String): Float {
        val rect = RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 88f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(TEAL_DARK, EMERALD, CYAN),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 14f, 14f, paint)

        val instPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(institute.uppercase(Locale.US), rect.left + 20f, rect.top + 26f, instPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(truncate(title, 44), rect.left + 20f, rect.top + 52f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 9.5f
        }
        canvas.drawText(truncate(subtitle, 84), rect.left + 20f, rect.top + 72f, subPaint)

        return rect.bottom + 14f
    }

    private fun drawMiniContinuationHeader(canvas: Canvas, title: String, className: String): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_700
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("$title — $className (cont.)", MARGIN, MARGIN + 12f, p)
        canvas.drawLine(MARGIN, MARGIN + 18f, PAGE_WIDTH - MARGIN, MARGIN + 18f, Paint().apply { color = SLATE_200; strokeWidth = 1f })
        return MARGIN + 28f
    }

    private fun drawKpiRow(canvas: Canvas, startY: Float, kpis: List<KpiSpec>): Float {
        val gap = 8f
        val cardW = (CONTENT_WIDTH - gap * (kpis.size - 1)) / kpis.size
        val cardH = 58f
        kpis.forEachIndexed { i, k ->
            val left = MARGIN + i * (cardW + gap)
            val rect = RectF(left, startY, left + cardW, startY + cardH)
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE_50 })
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_200
                style = Paint.Style.STROKE
                strokeWidth = 1f
            })
            val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_500
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = k.accent
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_500
                textSize = 8f
            }
            canvas.drawText(k.label, left + 10f, startY + 16f, labelP)
            canvas.drawText(truncate(k.value, 14), left + 10f, startY + 36f, valP)
            canvas.drawText(truncate(k.sub, 20), left + 10f, startY + 49f, subP)
        }
        return startY + cardH + 14f
    }

    private fun drawGradeDistribution(canvas: Canvas, startY: Float, counts: Map<String, Int>): Float {
        val grades = listOf("A", "B", "C", "S", "W", "AB")
        val gap = 6f
        val pillW = (CONTENT_WIDTH - gap * (grades.size - 1)) / grades.size
        val pillH = 26f
        grades.forEachIndexed { idx, g ->
            val left = MARGIN + idx * (pillW + gap)
            val rect = RectF(left, startY, left + pillW, startY + pillH)
            val color = gradeColor(g)
            canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(26, Color.red(color), Color.green(color), Color.blue(color))
            })
            canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(100, Color.red(color), Color.green(color), Color.blue(color))
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("$g: ${counts[g] ?: 0}", rect.centerX(), startY + 16.5f, p)
        }
        return startY + pillH + 14f
    }

    private fun drawScoreBarChart(
        canvas: Canvas,
        startY: Float,
        title: String,
        bars: List<BarDatum>,
        passPct: Double
    ): Float {
        val boxH = 148f
        val rect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + boxH)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_200
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_700
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, rect.left + 12f, rect.top + 18f, titleP)

        val chartLeft = rect.left + 32f
        val chartRight = rect.right - 16f
        val chartTop = rect.top + 30f
        val chartBottom = rect.bottom - 24f
        val chartH = chartBottom - chartTop
        val chartW = chartRight - chartLeft

        val gridP = Paint().apply { color = SLATE_100; strokeWidth = 0.8f }
        val axisLabelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_500
            textSize = 7.5f
            textAlign = Paint.Align.RIGHT
        }
        listOf(0, 50, 100).forEach { pct ->
            val gy = chartBottom - (pct / 100f) * chartH
            canvas.drawLine(chartLeft, gy, chartRight, gy, gridP)
            canvas.drawText("$pct", chartLeft - 4f, gy + 2.5f, axisLabelP)
        }

        // Pass mark dashed line
        val passY = chartBottom - (passPct.coerceIn(0.0, 100.0).toFloat() / 100f) * chartH
        val dashP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AMBER
            strokeWidth = 1.1f
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        canvas.drawLine(chartLeft, passY, chartRight, passY, dashP)

        val slotW = chartW / bars.size
        val barW = (slotW * 0.62f).coerceAtMost(32f)
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_700
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_900
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        bars.forEachIndexed { idx, b ->
            val cx = chartLeft + idx * slotW + slotW / 2f
            val bh = ((b.percent.coerceIn(0.0, 100.0) / 100.0) * chartH).toFloat()
            val barRect = RectF(cx - barW / 2f, chartBottom - bh, cx + barW / 2f, chartBottom)
            canvas.drawRoundRect(barRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gradeColor(b.grade) })
            canvas.drawText("${String.format(Locale.US, "%.0f", b.percent)}", cx, (chartBottom - bh - 3f).coerceAtLeast(chartTop + 6f), valP)
            canvas.drawText(truncate(b.label, 8), cx, chartBottom + 11f, lblP)
        }

        return rect.bottom + 14f
    }

    private fun drawTrendLineChart(canvas: Canvas, startY: Float, title: String, points: List<TrendDatum>): Float {
        val boxH = 158f
        val rect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + boxH)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_200
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })
        canvas.drawText(
            title,
            rect.left + 12f,
            rect.top + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_700
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )

        val chartLeft = rect.left + 32f
        val chartRight = rect.right - 20f
        val chartTop = rect.top + 32f
        val chartBottom = rect.bottom - 26f
        val chartH = chartBottom - chartTop
        val chartW = chartRight - chartLeft

        val gridP = Paint().apply { color = SLATE_100; strokeWidth = 0.8f }
        val axisP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE_500; textSize = 7.5f; textAlign = Paint.Align.RIGHT }
        listOf(0, 25, 50, 75, 100).forEach { pct ->
            val gy = chartBottom - (pct / 100f) * chartH
            canvas.drawLine(chartLeft, gy, chartRight, gy, gridP)
            canvas.drawText("$pct", chartLeft - 4f, gy + 2.5f, axisP)
        }

        val coords = points.mapIndexed { idx, p ->
            val x = if (points.size == 1) chartLeft + chartW / 2f
            else chartLeft + (idx.toFloat() / (points.size - 1)) * chartW
            val py = chartBottom - (p.percent.coerceIn(0.0, 100.0).toFloat() / 100f) * chartH
            x to py
        }

        if (coords.size >= 2) {
            val fillPath = Path().apply {
                moveTo(coords.first().first, chartBottom)
                coords.forEach { (x, y) -> lineTo(x, y) }
                lineTo(coords.last().first, chartBottom)
                close()
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, chartTop, 0f, chartBottom,
                    Color.argb(65, 13, 148, 136),
                    Color.argb(8, 13, 148, 136),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(fillPath, fillPaint)

            val linePath = Path().apply {
                moveTo(coords.first().first, coords.first().second)
                coords.drop(1).forEach { (x, y) -> lineTo(x, y) }
            }
            canvas.drawPath(
                linePath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEAL
                    strokeWidth = 2.4f
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
            )
        }

        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE_700; textSize = 7.5f; textAlign = Paint.Align.CENTER }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEAL_DARK
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        coords.forEachIndexed { idx, (cx, cy) ->
            canvas.drawCircle(cx, cy, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawCircle(cx, cy, 2.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL })
            canvas.drawText(String.format(Locale.US, "%.1f%%", points[idx].percent), cx, (cy - 7f).coerceAtLeast(chartTop + 6f), valP)
            canvas.drawText(points[idx].label, cx, chartBottom + 12f, lblP)
        }

        return rect.bottom + 14f
    }

    private fun drawSectionLabel(canvas: Canvas, startY: Float, text: String): Float {
        canvas.drawText(
            text,
            MARGIN,
            startY + 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE_900
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        return startY + 18f
    }

    private fun drawSingleExamTableHeader(canvas: Canvas, startY: Float): Float {
        val h = 24f
        canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + h, Paint().apply { color = SLATE_100 })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_700
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val base = startY + 15f
        canvas.drawText("RANK", MARGIN + 8f, base, p)
        canvas.drawText("STUDENT", MARGIN + 48f, base, p)
        canvas.drawText("MARKS", MARGIN + 215f, base, p)
        canvas.drawText("%", MARGIN + 298f, base, p)
        canvas.drawText("GRADE", MARGIN + 350f, base, p)
        canvas.drawText("STATUS / NOTE", MARGIN + 398f, base, p)
        return startY + h
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, institute: String, rightNote: String) {
        val fy = PAGE_HEIGHT - 20f
        canvas.drawLine(MARGIN, fy - 12f, PAGE_WIDTH - MARGIN, fy - 12f, Paint().apply { color = SLATE_200; strokeWidth = 0.8f })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE_500
            textSize = 8f
        }
        canvas.drawText("$institute • Class Manager", MARGIN, fy, p)
        p.textAlign = Paint.Align.RIGHT
        canvas.drawText("$rightNote • Page $pageNumber", PAGE_WIDTH - MARGIN, fy, p)
    }

    private fun gradeColor(grade: String): Int = when (grade) {
        "A" -> EMERALD
        "B" -> TEAL
        "C" -> CYAN
        "S" -> AMBER
        "W", "AB" -> ROSE
        else -> SLATE_500
    }

    private fun truncate(raw: String, maxLen: Int): String =
        if (raw.length <= maxLen) raw else raw.take(maxLen - 1) + "…"
}
