package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.ScheduleSnapshot
import com.example.domain.ScheduleIntelligence
import java.io.File
import java.io.FileOutputStream

object ScheduleExportUtil {

    fun buildFormattedText(snapshot: ScheduleSnapshot): String {
        val sb = StringBuilder()
        sb.appendLine("📅 جدول المواعيد والورديات")
        sb.appendLine("إجمالي الورديات: ${snapshot.totalShiftCount} | إجمالي الساعات: ${ScheduleIntelligence.formatHoursArabic(snapshot.totalMinutes)}")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━")
        snapshot.days.forEach { day ->
            sb.appendLine()
            sb.appendLine("📌 يوم ${day.name}")
            snapshot.columns.forEach { col ->
                val shifts = snapshot.shifts
                    .filter { it.dayId == day.id && it.columnId == col.id }
                    .sortedBy { it.rowIndex }
                if (shifts.isNotEmpty()) {
                    sb.appendLine("▪ ${col.name}:")
                    shifts.forEach { shift ->
                        val timeRange = ScheduleIntelligence.formatRangeCompact(shift.startMinutes, shift.endMinutes)
                        val flag = when {
                            shift.hasConflict -> " ⚠️"
                            shift.isLongShift -> " ⏱"
                            else -> ""
                        }
                        sb.appendLine("   • ${shift.displayTitle} ($timeRange)$flag")
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    fun buildCsv(snapshot: ScheduleSnapshot): String {
        val sb = StringBuilder()
        // UTF-8 BOM for proper Arabic display in Excel
        sb.append('\uFEFF')
        sb.appendLine("اليوم,القسم,الموظف,ملاحظة,من,إلى,المدة (ساعة),مشرف,تعارض")
        snapshot.days.forEach { day ->
            snapshot.columns.forEach { col ->
                val shifts = snapshot.shifts
                    .filter { it.dayId == day.id && it.columnId == col.id }
                    .sortedBy { it.rowIndex }
                shifts.forEach { s ->
                    val hours = String.format(java.util.Locale.US, "%.1f", s.durationHours)
                    val conflict = if (s.hasConflict) "نعم" else "لا"
                    sb.appendLine(
                        listOf(
                            day.name,
                            col.name,
                            s.employeeName,
                            s.note,
                            ScheduleIntelligence.formatCompactTime(s.startMinutes),
                            ScheduleIntelligence.formatCompactTime(s.endMinutes),
                            hours,
                            s.supervisorName,
                            conflict
                        ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
                    )
                }
            }
        }
        return sb.toString()
    }

    fun sharePlainText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "جدول المواعيد")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة جدول المواعيد"))
    }

    fun shareCsv(context: Context, snapshot: ScheduleSnapshot): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "schedules").apply { mkdirs() }
            val file = File(dir, "schedule.csv")
            file.writeText(buildCsv(snapshot), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "تصدير ملف CSV"))
            true
        }.getOrDefault(false)
    }

    /**
     * Renders a crisp high-resolution PNG matching the exact classic green/gray/white
     * spreadsheet style of the user's attached image, ready for WhatsApp sharing.
     */
    fun shareScheduleImage(context: Context, snapshot: ScheduleSnapshot): Boolean {
        return runCatching {
            val bitmap = renderScheduleBitmap(context, snapshot)
            val dir = File(context.cacheDir, "schedules").apply { mkdirs() }
            val file = File(dir, "smart_schedule.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "مشاركة صورة الجدول"))
            true
        }.getOrDefault(false)
    }

    private fun renderScheduleBitmap(context: Context, snapshot: ScheduleSnapshot): Bitmap {
        val cols = snapshot.columns
        val days = snapshot.days
        val colCount = cols.size.coerceAtLeast(1)

        val dayColWidth = 220
        val dataColWidth = 480
        val headerBarHeight = 56
        val rowHeight = 64
        val topBannerHeight = 84
        val totalWidth = dayColWidth + (colCount * dataColWidth) + 2

        val dayRowCounts = days.map { day ->
            val maxShiftRow = snapshot.shifts
                .filter { it.dayId == day.id }
                .maxOfOrNull { it.rowIndex + 1 } ?: 0
            maxOf(day.minRows, maxShiftRow + 1).coerceAtLeast(5)
        }
        val totalHeight = topBannerHeight + dayRowCounts.sumOf { headerBarHeight + (it * rowHeight) } + 40

        val bitmap = Bitmap.createBitmap(totalWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val boldTypeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        val bodyTypeface = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic) ?: Typeface.DEFAULT

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#353A3D")
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Top summary banner
        fillPaint.color = Color.parseColor("#2B5D2C")
        canvas.drawRect(0f, 0f, totalWidth.toFloat(), topBannerHeight.toFloat(), fillPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(boldTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "جدول المواعيد الذكي  •  ${snapshot.totalShiftCount} وردية  •  ${ScheduleIntelligence.formatHoursArabic(snapshot.totalMinutes)}",
            totalWidth / 2f,
            topBannerHeight / 2f + 12f,
            titlePaint
        )

        var y = topBannerHeight.toFloat()

        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(boldTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val dayTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14181A")
            textSize = 30f
            typeface = Typeface.create(boldTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111810")
            textSize = 23f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }

        days.forEachIndexed { dayIndex, day ->
            val rows = dayRowCounts[dayIndex]
            val dayHeight = headerBarHeight + rows * rowHeight

            // Day gray sidebar on the RIGHT (authentic RTL!)
            val dayLeft = (totalWidth - dayColWidth - 1).toFloat()
            val dayRight = (totalWidth - 1).toFloat()
            fillPaint.color = Color.parseColor("#C6C9CB")
            canvas.drawRect(dayLeft, y, dayRight, y + dayHeight, fillPaint)
            canvas.drawRect(dayLeft, y, dayRight, y + dayHeight, borderPaint)
            canvas.drawText(day.name, (dayLeft + dayRight) / 2f, y + dayHeight / 2f + 10f, dayTextPaint)

            // Column headers (dark slate gray bar matching image)
            cols.forEachIndexed { colIndex, col ->
                val colRight = dayLeft - (colIndex * dataColWidth)
                val colLeft = colRight - dataColWidth

                fillPaint.color = Color.parseColor("#6B7073")
                canvas.drawRect(colLeft, y, colRight, y + headerBarHeight, fillPaint)
                canvas.drawRect(colLeft, y, colRight, y + headerBarHeight, borderPaint)
                canvas.drawText(col.name, (colLeft + colRight) / 2f, y + headerBarHeight / 2f + 8f, headerTextPaint)

                // Rows
                val shiftsInCell = snapshot.shifts
                    .filter { it.dayId == day.id && it.columnId == col.id }
                    .associateBy { it.rowIndex }

                for (r in 0 until rows) {
                    val cellTop = y + headerBarHeight + (r * rowHeight)
                    val cellBottom = cellTop + rowHeight
                    val shift = shiftsInCell[r]

                    fillPaint.color = when {
                        shift == null -> Color.WHITE
                        shift.hasConflict -> Color.parseColor("#FADAD9")
                        else -> Color.parseColor("#A8D08D")
                    }
                    canvas.drawRect(colLeft, cellTop, colRight, cellBottom, fillPaint)
                    canvas.drawRect(colLeft, cellTop, colRight, cellBottom, borderPaint)

                    if (shift != null) {
                        val range = "\u2066(${ScheduleIntelligence.formatRangeCompact(shift.startMinutes, shift.endMinutes)})\u2069"
                        val label = "${shift.displayTitle} $range"
                        val staticLayout = StaticLayout.Builder.obtain(
                            label,
                            0,
                            label.length,
                            cellTextPaint,
                            (dataColWidth - 24).coerceAtLeast(100)
                        )
                            .setAlignment(Layout.Alignment.ALIGN_CENTER)
                            .setTextDirection(android.text.TextDirectionHeuristics.RTL)
                            .setMaxLines(1)
                            .build()
                        val textY = cellTop + (rowHeight - staticLayout.height) / 2f
                        canvas.save()
                        canvas.translate(colLeft + 12f, textY)
                        staticLayout.draw(canvas)
                        canvas.restore()
                    }
                }
            }

            y += dayHeight
        }

        return bitmap
    }
}
