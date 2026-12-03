package de.solvex.plansync.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import de.solvex.plansync.R
import de.solvex.plansync.data.Shift
import de.solvex.plansync.domain.AdditionalShiftSummary
import de.solvex.plansync.domain.VacationSummary
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object PdfExporter {

    fun exportMonth(
        context: Context,
        userName: String,
        company: String,
        month: YearMonth,
        shifts: List<Shift>,
        targetHours: Double,
        workedHours: Double,
        totalPlannedHours: Double,
        vacationSummary: VacationSummary,
        additionalShiftSummary: AdditionalShiftSummary? = null,
        shiftHours: (Shift) -> Double = { it.calculateDurationHours(company) },
        companyLogo: String = "",
        primaryColor: Int = 0xFF2196F3.toInt()
    ) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint()
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 12f
        }
        val textPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 10f
        }
        val boldTextPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
        }

        val secondaryColor = 0xFFF5F5F5.toInt()

        // Header Background
        paint.color = primaryColor
        canvas.drawRect(0f, 0f, 595f, 90f, paint)

        // PlanSync Branding (Text links, Icon rechts)
        try {
            val options = BitmapFactory.Options().apply { inScaled = false }
            // Wir nutzen das quadratische Icon für die vergrößerte Darstellung
            val icon = BitmapFactory.decodeResource(context.resources, R.drawable.plansync_logo_neutral, options)
            val iconSize = 70f
            val iconX = 560f - iconSize
            val iconY = 10f
            
            val filterPaint = Paint().apply { 
                isFilterBitmap = true
                isAntiAlias = true 
            }
            canvas.drawBitmap(icon, null, RectF(iconX, iconY, 560f, iconY + iconSize), filterPaint)
            
            // Branding Text links vom Icon
            val brandingPaint = Paint().apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 22f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("PlanSync", iconX - 15f, iconY + 35f, brandingPaint)
            
            brandingPaint.apply {
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            canvas.drawText("Smart geplant. Echt synchron.", iconX - 15f, iconY + 52f, brandingPaint)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        paint.color = Color.WHITE
        titlePaint.color = Color.WHITE
        canvas.drawText("PlanSync - Arbeitszeitnachweis", 40f, 52f, titlePaint)
        
        paint.color = Color.BLACK
        textPaint.color = Color.BLACK
        var y = 135f

        // Einheitliche Schriftgrößen nach Vorgabe
        val nameFontSize = 16f
        val monthFontSize = 20f
        val companyFontSize = 16f
        
        val namePaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = nameFontSize 
        }
        val monthPaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = monthFontSize 
            textAlign = Paint.Align.CENTER
        }
        val companyTextPaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = companyFontSize 
        }
        
        // 1. Name (Links)
        canvas.drawText(userName, 40f, y, namePaint)
        
        // 2. Monat & Jahr (Zentriert)
        val monthText = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN))
        canvas.drawText(monthText, 595f / 2f, y, monthPaint)
        
        // Employer branding follows the optional profile selection for every company.
        val companyPaint = Paint(companyTextPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 10f }
        canvas.drawText(company.take(40), 555f, y, companyPaint)
        de.solvex.plansync.data.CompanyLogoImage.decode(companyLogo)?.let { logo ->
            val scale = minOf(60f / logo.width, 28f / logo.height)
            canvas.drawBitmap(logo, null, RectF(555f - logo.width * scale, y - 42f,
                555f, y - 42f + logo.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
            logo.recycle()
        }
        y += 55f

        // Table Header
        val colDate = 40f
        val colDay = 100f
        val colType = 150f
        val colStart = 250f
        val colEnd = 310f
        val colHours = 370f
        val colNote = 430f

        paint.color = primaryColor
        canvas.drawRect(35f, y - 15f, 560f, y + 5f, paint)
        headerPaint.color = Color.WHITE
        canvas.drawText("Datum", colDate, y, headerPaint)
        canvas.drawText("Tag", colDay, y, headerPaint)
        canvas.drawText("Schicht", colType, y, headerPaint)
        canvas.drawText("Beginn", colStart, y, headerPaint)
        canvas.drawText("Ende", colEnd, y, headerPaint)
        canvas.drawText("Std.", colHours, y, headerPaint)
        canvas.drawText("Notiz", colNote, y, headerPaint)

        y += 20f
        paint.color = Color.BLACK
        textPaint.color = Color.BLACK

        val daysInMonth = month.lengthOfMonth()
        val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.")
        val dayOfWeekFormatter = DateTimeFormatter.ofPattern("EE", Locale.GERMAN)
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        for (day in 1..daysInMonth) {
            val date = month.atDay(day)
            val shift = shifts.find { it.startTime.toLocalDate() == date }

            if (day % 2 == 0) {
                paint.color = secondaryColor
                canvas.drawRect(35f, y - 12f, 560f, y + 3f, paint)
                paint.color = Color.BLACK
            }

            canvas.drawText(date.format(dateFormatter), colDate, y, textPaint)
            canvas.drawText(date.format(dayOfWeekFormatter), colDay, y, textPaint)

            if (shift != null) {
                canvas.drawText(shift.displayLabel, colType, y, textPaint)
                if (shift.startTimeEpoch > 0 && shift.endTimeEpoch > 0 && !isAllDayType(shift)) {
                    canvas.drawText(shift.startTime.format(timeFormatter), colStart, y, textPaint)
                    canvas.drawText(shift.endTime.format(timeFormatter), colEnd, y, textPaint)
                }
                
                val hours = shiftHours(shift)
                if (hours > 0) {
                    canvas.drawText(String.format(Locale.GERMAN, "%.1f", hours), colHours, y, textPaint)
                }

                if (shift.note.isNotBlank()) {
                    val noteSnippet = if (shift.note.length > 20) shift.note.take(17) + "..." else shift.note
                    canvas.drawText(noteSnippet, colNote, y, textPaint)
                }
            }

            y += 15f
            if (y > 750f) break
        }

        y += 20f
        paint.color = primaryColor
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 25f

        canvas.drawText("Zusammenfassung", 40f, y, headerPaint)
        y += 20f
        paint.color = Color.BLACK
        canvas.drawText("Soll-Stunden: ${String.format(Locale.GERMAN, "%.1f", targetHours)}", 40f, y, textPaint)
        canvas.drawText("Geleistet (Ist): ${String.format(Locale.GERMAN, "%.1f", workedHours)}", 200f, y, textPaint)
        canvas.drawText("Gesamt geplant: ${String.format(Locale.GERMAN, "%.1f", totalPlannedHours)}", 360f, y, textPaint)
        
        y += 15f
        if (additionalShiftSummary != null && additionalShiftSummary.count > 0) {
            canvas.drawText("Zusatzschichten: ${additionalShiftSummary.count} (${String.format(Locale.GERMAN, "%.1f", additionalShiftSummary.hours)} Std.)", 40f, y, textPaint)
            y += 15f
        }

        canvas.drawText("Resturlaub ${vacationSummary.year}: ${vacationSummary.remaining.toInt()} Tage", 40f, y, textPaint)

        // Footer
        canvas.drawText("Generiert mit PlanSync", 40f, 820f, textPaint.apply { textSize = 8f; color = Color.GRAY })

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "PlanSync_${month.year}_${month.monthValue}.pdf")
        try {
            pdfDocument.writeTo(FileOutputStream(file))
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            pdfDocument.close()
        }

        sharePdf(context, file)
    }

    fun exportYear(
        context: Context,
        userName: String,
        company: String,
        year: Int,
        vacationSummary: VacationSummary,
        monthlySummaries: List<YearlyMonthlySummary>,
        companyLogo: String = "",
        primaryColor: Int = 0xFF2196F3.toInt()
    ) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint()
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 12f
        }
        val textPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 10f
        }
        val boldTextPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
        }

        val secondaryColor = 0xFFF5F5F5.toInt()

        // Header Background
        paint.color = primaryColor
        canvas.drawRect(0f, 0f, 595f, 80f, paint)

        // Logo
        try {
            val options = BitmapFactory.Options().apply { inScaled = false }
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.plansync_header_logo_neutral, options)
            val logoHeight = 70f
            val logoWidth = (logo.width.toFloat() / logo.height.toFloat() * logoHeight)
            val filterPaint = Paint().apply { 
                isFilterBitmap = true
                isAntiAlias = true 
            }
            canvas.drawBitmap(logo, null, RectF(565f - logoWidth, 5f, 565f, 5f + logoHeight), filterPaint)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        paint.color = Color.WHITE
        titlePaint.color = Color.WHITE
        canvas.drawText("PlanSync - Jahresauswertung $year", 40f, 45f, titlePaint)
        
        paint.color = Color.BLACK
        textPaint.color = Color.BLACK
        var y = 135f

        // Einheitliche Schriftgrößen nach Vorgabe
        val nameFontSize = 16f
        val yearFontSize = 20f
        val companyFontSize = 16f
        
        val namePaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = nameFontSize 
        }
        val yearPaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = yearFontSize 
            textAlign = Paint.Align.CENTER
        }
        val companyTextPaint = Paint().apply { 
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = companyFontSize 
        }

        canvas.drawText(userName, 40f, y, namePaint)
        
        // 2. Jahr (Zentriert)
        val yearText = year.toString()
        canvas.drawText(yearText, 595f / 2f, y, yearPaint)
        
        // Employer branding follows the optional profile selection for every company.
        val companyPaint = Paint(companyTextPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 10f }
        canvas.drawText(company.take(40), 555f, y, companyPaint)
        de.solvex.plansync.data.CompanyLogoImage.decode(companyLogo)?.let { logo ->
            val scale = minOf(60f / logo.width, 28f / logo.height)
            canvas.drawBitmap(logo, null, RectF(555f - logo.width * scale, y - 42f,
                555f, y - 42f + logo.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
            logo.recycle()
        }
        y += 55f

        // Table Header
        val colMonth = 40f
        val colTarget = 150f
        val colWorked = 250f
        val colPlanned = 350f
        val colOvertime = 450f

        paint.color = primaryColor
        canvas.drawRect(35f, y - 15f, 560f, y + 5f, paint)
        headerPaint.color = Color.WHITE
        canvas.drawText("Monat", colMonth, y, headerPaint)
        canvas.drawText("Soll (h)", colTarget, y, headerPaint)
        canvas.drawText("Ist (h)", colWorked, y, headerPaint)
        canvas.drawText("Geplant (h)", colPlanned, y, headerPaint)
        canvas.drawText("Differenz", colOvertime, y, headerPaint)

        y += 20f
        paint.color = Color.BLACK
        textPaint.color = Color.BLACK

        var totalTarget = 0.0
        var totalWorked = 0.0
        var totalPlanned = 0.0

        val monthFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN)

        monthlySummaries.forEachIndexed { index, summary ->
            if (index % 2 == 1) {
                paint.color = secondaryColor
                canvas.drawRect(35f, y - 12f, 560f, y + 3f, paint)
                paint.color = Color.BLACK
            }

            canvas.drawText(summary.month.format(monthFormatter), colMonth, y, textPaint)
            canvas.drawText(String.format(Locale.GERMAN, "%.1f", summary.targetHours), colTarget, y, textPaint)
            canvas.drawText(String.format(Locale.GERMAN, "%.1f", summary.workedHours), colWorked, y, textPaint)
            canvas.drawText(String.format(Locale.GERMAN, "%.1f", summary.totalPlannedHours), colPlanned, y, textPaint)
            
            val diff = summary.workedHours - summary.targetHours
            val diffText = String.format(Locale.GERMAN, "%+.1f", diff)
            if (diff < 0.0) {
                val redPaint = Paint(textPaint).apply { color = Color.RED }
                canvas.drawText(diffText, colOvertime, y, redPaint)
            } else {
                canvas.drawText(diffText, colOvertime, y, textPaint)
            }

            totalTarget += summary.targetHours
            totalWorked += summary.workedHours
            totalPlanned += summary.totalPlannedHours

            y += 20f
        }

        y += 5f
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 20f

        canvas.drawText("Gesamt", colMonth, y, boldTextPaint)
        canvas.drawText(String.format(Locale.GERMAN, "%.1f", totalTarget), colTarget, y, boldTextPaint)
        canvas.drawText(String.format(Locale.GERMAN, "%.1f", totalWorked), colWorked, y, boldTextPaint)
        canvas.drawText(String.format(Locale.GERMAN, "%.1f", totalPlanned), colPlanned, y, boldTextPaint)
        
        val totalDiff = totalWorked - totalTarget
        if (totalDiff < 0.0) {
            val redBoldPaint = Paint(boldTextPaint).apply { color = Color.RED }
            canvas.drawText(String.format(Locale.GERMAN, "%+.1f", totalDiff), colOvertime, y, redBoldPaint)
        } else {
            canvas.drawText(String.format(Locale.GERMAN, "%+.1f", totalDiff), colOvertime, y, boldTextPaint)
        }

        y += 40f
        canvas.drawText("Urlaubsübersicht $year", 40f, y, headerPaint)
        y += 20f
        canvas.drawText("Jahresurlaub: ${vacationSummary.annual.toInt()} Tage", 40f, y, textPaint)
        canvas.drawText("Übertrag: ${vacationSummary.carryover.toInt()} Tage", 200f, y, textPaint)
        canvas.drawText("Gesamt Anspruch: ${vacationSummary.totalAvailable.toInt()} Tage", 360f, y, textPaint)
        
        y += 15f
        canvas.drawText("Genommen/Geplant: ${vacationSummary.used.toInt()} Tage", 40f, y, textPaint)
        canvas.drawText("Resturlaub: ${vacationSummary.remaining.toInt()} Tage", 200f, y, textPaint)

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "PlanSync_Jahresauswertung_$year.pdf")
        try {
            pdfDocument.writeTo(FileOutputStream(file))
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            pdfDocument.close()
        }

        sharePdf(context, file)
    }

    private fun isAllDayType(shift: Shift): Boolean {
        val type = shift.type.name
        return type == "VACATION" || type == "SICK" || type == "FREE"
    }

    private fun sharePdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "PDF teilen"))
    }
}

data class YearlyMonthlySummary(
    val month: YearMonth,
    val targetHours: Double,
    val workedHours: Double,
    val totalPlannedHours: Double,
    val additionalHours: Double
)
