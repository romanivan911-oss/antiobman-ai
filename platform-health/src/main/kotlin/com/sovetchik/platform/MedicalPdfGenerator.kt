package com.sovetchik.platform

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.sovetchik.core.store.HealthEntry
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MedicalPdfGenerator {

    fun shareReportPdf(
        context: Context,
        allEntries: List<HealthEntry>,
        days: Int,
        summary: HealthSummaryResult? = null
    ) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        val entries = allEntries.filter { it.timestampMs >= cutoff }.sortedByDescending { it.timestampMs }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint().apply { color = Color.BLACK; textSize = 17f; isFakeBoldText = true }
        val subPaint = Paint().apply { color = Color.DKGRAY; textSize = 10f }
        val headPaint = Paint().apply { color = Color.BLACK; textSize = 11.5f; isFakeBoldText = true }
        val rowPaint = Paint().apply { color = Color.BLACK; textSize = 10.5f }
        val warnPaint = Paint().apply { color = Color.rgb(183, 28, 28); textSize = 10.5f; isFakeBoldText = true }

        val df = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        var y = 42f

        c.drawText("Отчёт дневника самоконтроля АД и пульса ($days дн.)", 40f, y, titlePaint)
        y += 16f
        c.drawText("Сформировано: ${df.format(Date())} • Приложение «Оберег • Забота (Aegis Senior)»", 40f, y, subPaint)
        y += 14f
        c.drawText("Дисклеймер: данные собраны бытовыми приборами. Отчёт не является медицинским диагнозом.", 40f, y, subPaint)
        y += 22f

        if (summary != null && summary.bullets.isNotEmpty()) {
            c.drawText("Аналитическая сводка для врача${if (summary.usedGemma) " (ИИ Gemma 4)" else ""}:", 40f, y, headPaint)
            y += 15f
            if (summary.isRedFlag && summary.bannerText.isNotBlank()) {
                for (line in wrapText(summary.bannerText, 84)) {
                    c.drawText(line, 40f, y, warnPaint)
                    y += 14f
                }
            }
            for (b in summary.bullets) {
                for (line in wrapText(b, 86)) {
                    c.drawText(line, 40f, y, rowPaint)
                    y += 14f
                }
            }
            y += 10f
        }

        if (entries.isEmpty()) {
            c.drawText("За выбранные $days дн. записей не найдено.", 40f, y, rowPaint)
        } else {
            c.drawText("Дата и время", 40f, y, headPaint)
            c.drawText("АД (мм рт.ст.)", 175f, y, headPaint)
            c.drawText("Пульс", 280f, y, headPaint)
            c.drawText("Самочувствие / заметка", 345f, y, headPaint)
            y += 15f

            for (item in entries.take(28)) {
                val isHigh = item.sys >= 140 || item.dia >= 90 || item.pulse > 110 || item.pulse < 45
                val p = if (isHigh) warnPaint else rowPaint
                c.drawText(df.format(Date(item.timestampMs)), 40f, y, rowPaint)
                c.drawText("${item.sys} / ${item.dia}", 175f, y, p)
                c.drawText("${item.pulse} уд/м", 280f, y, p)
                c.drawText(item.note.ifBlank { "—" }.take(34), 345f, y, rowPaint)
                y += 16f
                val vitalsSub = buildList {
                    item.spo2?.let { add("SpO₂: ${String.format("%.1f", it)}%") }
                    item.hrvRmssd?.let { add("HRV: ${it.toInt()} мс (${item.stressLevel ?: ""})") }
                    item.steps?.let { add("Шаги: $it") }
                }
                if (vitalsSub.isNotEmpty()) {
                    c.drawText(vitalsSub.joinToString(" • "), 175f, y - 2f, rowPaint)
                    y += 14f
                }
                if (y > 805f) break
            }
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "Obereg_Health_${days}d.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Дневник давления и пульса за $days дней")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Отправить PDF-отчёт врачу").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun wrapText(text: String, maxChars: Int): List<String> {
        val words = text.split(" ")
        val res = mutableListOf<String>()
        var cur = StringBuilder()
        for (w in words) {
            if (cur.length + w.length + 1 > maxChars) {
                res.add(cur.toString())
                cur = StringBuilder(w)
            } else {
                if (cur.isNotEmpty()) cur.append(" ")
                cur.append(w)
            }
        }
        if (cur.isNotEmpty()) res.add(cur.toString())
        return res
    }
}
