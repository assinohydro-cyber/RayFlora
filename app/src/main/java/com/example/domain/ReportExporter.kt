package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.PotScheduleEntity
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val shortDateFmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    fun exportCsv(
        context: Context,
        pots: List<PotEntity>,
        treatments: List<TreatmentEntity>,
        schedules: List<PotScheduleEntity>,
        logs: List<TreatmentLogEntity>
    ): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "rayflora_report.csv")
        val treatmentMap = treatments.associateBy { it.id }
        val potMap = pots.associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("=== RAYFLORA INVENTORY ===")
        sb.appendLine("Pot Label,Lifecycle Stage,Species,Room,Outdoor,Visual Status,Next Treatment,Next Due Date")
        pots.forEach { pot ->
            val status = StatusCalculator.evaluatePot(pot, schedules.filter { it.potId == pot.id })
            val speciesName = pot.speciesId?.let { PlantCatalog.byId(it).commonName } ?: "-"
            val nextTreatment = status.nextDueSchedule?.let { treatmentMap[it.treatmentId]?.name } ?: "-"
            val nextDue = status.nextDueSchedule?.let { shortDateFmt.format(Date(it.nextDueAtMillis)) } ?: "-"
            sb.appendLine(
                listOf(
                    csvEscape(pot.label),
                    csvEscape(pot.stage.label),
                    csvEscape(speciesName),
                    csvEscape(pot.roomName),
                    pot.isOutdoor.toString(),
                    csvEscape(status.visualState.label),
                    csvEscape(nextTreatment),
                    csvEscape(nextDue)
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("=== TREATMENT APPLICATION LOGS ===")
        sb.appendLine("Date Applied,Pot Label,Treatment,Category,Dosage,Weather Delayed,Notes")
        logs.forEach { log ->
            val potLabel = potMap[log.potId]?.label ?: log.potId
            sb.appendLine(
                listOf(
                    csvEscape(dateFmt.format(Date(log.appliedAtMillis))),
                    csvEscape(potLabel),
                    csvEscape(log.treatmentName),
                    csvEscape(log.category),
                    csvEscape(log.dosageUsed),
                    log.wasWeatherDelayed.toString(),
                    csvEscape(log.notes)
                ).joinToString(",")
            )
        }

        file.writeText(sb.toString())
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportPdf(
        context: Context,
        pots: List<PotEntity>,
        treatments: List<TreatmentEntity>,
        schedules: List<PotScheduleEntity>,
        logs: List<TreatmentLogEntity>,
        locationLabel: String
    ): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "rayflora_report.pdf")
        val treatmentMap = treatments.associateBy { it.id }
        val potMap = pots.associateBy { it.id }

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 48f

        val titlePaint = Paint().apply {
            color = Color.rgb(27, 94, 63)
            textSize = 20f
            isFakeBoldText = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(27, 94, 63)
            textSize = 13f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(26, 34, 29)
            textSize = 10f
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(90, 102, 95)
            textSize = 9.5f
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 215, 205)
            strokeWidth = 1f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        canvas.drawText("RayFlora — Garden & Care Report", 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Generated: ${dateFmt.format(Date())}  |  Location: $locationLabel", 36f, y, mutedPaint)
        y += 14f
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 22f

        canvas.drawText("Pot Inventory & Status (${pots.size})", 36f, y, sectionPaint)
        y += 16f

        pots.forEach { pot ->
            ensureSpace(34f)
            val status = StatusCalculator.evaluatePot(pot, schedules.filter { it.potId == pot.id })
            val speciesName = pot.speciesId?.let { PlantCatalog.byId(it).commonName } ?: pot.stage.label
            val nextInfo = status.nextDueSchedule?.let {
                val tName = treatmentMap[it.treatmentId]?.name ?: "Treatment"
                "$tName (${shortDateFmt.format(Date(it.nextDueAtMillis))})"
            } ?: "No active schedule"
            canvas.drawText("• ${pot.label}  [$speciesName] — ${pot.roomName}", 36f, y, bodyPaint)
            y += 13f
            canvas.drawText("   State: ${status.visualState.label}  |  Next: $nextInfo", 36f, y, mutedPaint)
            y += 16f
        }

        y += 8f
        ensureSpace(36f)
        canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
        y += 20f
        canvas.drawText("Treatment History Logs (${logs.size})", 36f, y, sectionPaint)
        y += 16f

        if (logs.isEmpty()) {
            canvas.drawText("No treatments logged yet.", 36f, y, mutedPaint)
            y += 14f
        } else {
            logs.take(60).forEach { log ->
                ensureSpace(28f)
                val potLabel = potMap[log.potId]?.label ?: "Pot"
                canvas.drawText(
                    "• ${shortDateFmt.format(Date(log.appliedAtMillis))} — $potLabel: ${log.treatmentName} (${log.dosageUsed})",
                    36f, y, bodyPaint
                )
                y += 12f
                if (log.notes.isNotBlank()) {
                    canvas.drawText("   Notes: ${log.notes.take(80)}", 36f, y, mutedPaint)
                    y += 13f
                } else {
                    y += 3f
                }
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
