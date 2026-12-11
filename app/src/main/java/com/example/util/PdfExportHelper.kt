package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.Deposit
import com.example.data.model.MealEntry
import com.example.data.model.MessMember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfExportResult(
    val fileName: String,
    val uri: Uri
)

object PdfExportHelper {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    suspend fun exportMessLedgerPdf(
        context: Context,
        messName: String,
        totalMeals: Double,
        totalExpenses: Double,
        mealRate: Double,
        totalDeposits: Double,
        openingFund: Double,
        fundBalance: Double,
        members: List<MessMember>,
        meals: List<MealEntry>,
        deposits: List<Deposit>,
        isBengali: Boolean,
        periodLabel: String? = null,
        carryForwards: Map<String, Double> = emptyMap()
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val timestampStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(8, 145, 178)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 10.5f
            }
            val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 9.5f
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                style = Paint.Style.FILL
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val rowAltBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            fun finishAndStartNewPage() {
                drawFooter(canvas, messName, pageNumber, subTitlePaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN_TOP
            }

            // Document Header
            val reportTitle = if (isBengali) "মেস আর্থিক বিবরণী (লেজার)" else "Mess Financial Ledger Report"
            val periodSegment = periodLabel?.takeIf { it.isNotBlank() }?.let { "  |  $it" }.orEmpty()
            canvas.drawText(messName.ifBlank { "SB-MessMate" }, MARGIN_X, y + 16f, titlePaint)
            y += 22f
            canvas.drawText("$reportTitle$periodSegment  |  $timestampStr", MARGIN_X, y + 10f, subTitlePaint)
            y += 20f
            canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y, borderPaint)
            y += 14f

            // Summary Card
            val summaryHeight = 114f
            val summaryRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + summaryHeight)
            canvas.drawRoundRect(summaryRect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(summaryRect, 8f, 8f, borderPaint)

            val col1X = MARGIN_X + 14f
            val col2X = MARGIN_X + CONTENT_WIDTH / 2f + 10f
            var sy = y + 20f
            canvas.drawText(if (isBengali) "সারসংক্ষেপ" else "MESS SUMMARY", col1X, sy, sectionPaint)
            sy += 20f

            canvas.drawText(if (isBengali) "মোট মিল:" else "Total Meals:", col1X, sy, labelPaint)
            canvas.drawText(formatQty(totalMeals), col1X + 115f, sy, valueBoldPaint)
            canvas.drawText(if (isBengali) "মোট বাজার:" else "Total Expenses:", col2X, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, totalExpenses)}", col2X + 115f, sy, valueBoldPaint)
            sy += 18f

            canvas.drawText(if (isBengali) "মিল রেট:" else "Meal Rate:", col1X, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, mealRate)}", col1X + 115f, sy, valueBoldPaint)
            canvas.drawText(if (isBengali) "মোট জমা:" else "Total Deposits:", col2X, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, totalDeposits)}", col2X + 115f, sy, valueBoldPaint)
            sy += 18f

            canvas.drawText(if (isBengali) "শুরুর তহবিল:" else "Opening Fund:", col1X, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, openingFund)}", col1X + 115f, sy, valueBoldPaint)
            canvas.drawText(if (isBengali) "বর্তমান তহবিল:" else "Fund Balance:", col2X, sy, labelPaint)
            val fundPaint = Paint(valueBoldPaint).apply {
                color = if (fundBalance >= 0) Color.rgb(5, 150, 105) else Color.rgb(225, 29, 72)
            }
            canvas.drawText("BDT ${"%.2f".format(Locale.US, fundBalance)}", col2X + 115f, sy, fundPaint)

            y += summaryHeight + 20f

            // Members Breakdown Table Header
            canvas.drawText(
                if (isBengali) "সদস্যদের হিসাব তালিকা" else "MEMBER BALANCES",
                MARGIN_X,
                y,
                sectionPaint
            )
            y += 10f

            val cName = MARGIN_X + 8f
            val cMeals = MARGIN_X + 190f
            val cCost = MARGIN_X + 250f
            val cDep = MARGIN_X + 340f
            val cNet = MARGIN_X + 432f

            fun drawTableHeader() {
                val hRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 24f)
                canvas.drawRect(hRect, headerBgPaint)
                val ty = y + 16f
                canvas.drawText(if (isBengali) "সদস্য" else "Member", cName, ty, thPaint)
                canvas.drawText(if (isBengali) "মিল" else "Meals", cMeals, ty, thPaint)
                canvas.drawText(if (isBengali) "খরচ" else "Cost", cCost, ty, thPaint)
                canvas.drawText(if (isBengali) "জমা" else "Deposit", cDep, ty, thPaint)
                canvas.drawText(if (isBengali) "অবস্থা" else "Balance", cNet, ty, thPaint)
                y += 24f
            }

            drawTableHeader()

            val activityUids = (
                meals.filter { it.totalMeals > 0.0 && it.memberUid.isNotBlank() }.map { it.memberUid } +
                    deposits.filter { !it.deleted && it.memberUid.isNotBlank() }.map { it.memberUid } +
                    carryForwards.filterValues { it != 0.0 }.keys
                ).toSet()
            val knownMembers = members.filter { it.status == "ACTIVE" || it.uid in activityUids }
            val knownUids = knownMembers.map { it.uid }.toSet()
            val syntheticMembers = (activityUids - knownUids).map { uid ->
                val fallbackName = meals.lastOrNull { it.memberUid == uid && it.memberName.isNotBlank() }?.memberName
                    ?: deposits.lastOrNull { it.memberUid == uid && it.memberName.isNotBlank() }?.memberName
                    ?: "Former Member"
                MessMember(uid = uid, name = fallbackName, status = "LEFT")
            }
            val reportMembers = (knownMembers + syntheticMembers).sortedWith(
                compareBy { if (it.status == "ACTIVE") 0 else 1 }
            )
            if (reportMembers.isEmpty()) {
                val rRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 26f)
                canvas.drawRect(rRect, borderPaint)
                canvas.drawText(
                    if (isBengali) "এই সময়ের কোনো সদস্যের তথ্য নেই।" else "No member records for this period.",
                    cName,
                    y + 17f,
                    tdPaint
                )
                y += 26f
            } else {
                reportMembers.forEachIndexed { index, m ->
                    if (y + 26f > PAGE_HEIGHT - MARGIN_BOTTOM) {
                        finishAndStartNewPage()
                        drawTableHeader()
                    }
                    val mMeals = meals.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
                    val mDeposits = deposits.filter { !it.deleted && it.memberUid == m.uid }.sumOf { it.amount }
                    val mCarry = carryForwards[m.uid] ?: 0.0
                    val mCost = mMeals * mealRate
                    val net = mCarry + mDeposits - mCost

                    val rowRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 24f)
                    if (index % 2 == 1) {
                        canvas.drawRect(rowRect, rowAltBgPaint)
                    }
                    canvas.drawRect(rowRect, borderPaint)

                    val ry = y + 16f
                    val statusTag = if (m.status != "ACTIVE") {
                        if (isBengali) " (প্রস্থান)" else " (Left)"
                    } else ""
                    val displayName = "${index + 1}. ${m.name}$statusTag".take(28)
                    canvas.drawText(displayName, cName, ry, tdPaint)
                    canvas.drawText(formatQty(mMeals), cMeals, ry, tdPaint)
                    canvas.drawText("%.2f".format(Locale.US, mCost), cCost, ry, tdPaint)
                    canvas.drawText("%.2f".format(Locale.US, mDeposits), cDep, ry, tdPaint)
                    val netLabel = if (net >= 0) {
                        "+${"%.2f".format(Locale.US, net)} (${if (isBengali) "অগ্রিম" else "Adv"})"
                    } else {
                        "-${"%.2f".format(Locale.US, -net)} (${if (isBengali) "বকেয়া" else "Due"})"
                    }
                    val netPaint = Paint(tdPaint).apply {
                        color = if (net >= 0) Color.rgb(5, 150, 105) else Color.rgb(225, 29, 72)
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText(netLabel, cNet, ry, netPaint)
                    y += 24f
                }
            }

            drawFooter(canvas, messName, pageNumber, subTitlePaint)
            doc.finishPage(page)

            val fileName = "MessLedger_${sanitizeFilePart(messName)}_${System.currentTimeMillis()}.pdf"
            savePdfDocument(context, doc, fileName)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    suspend fun exportPersonalLedgerPdf(
        context: Context,
        messName: String,
        memberName: String,
        memberMeals: Double,
        mealRate: Double,
        mealCost: Double,
        memberDeposits: Double,
        netBalance: Double,
        deposits: List<Deposit>,
        isBengali: Boolean,
        periodLabel: String? = null,
        carryForward: Double = 0.0
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val timestampStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(5, 150, 105)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 11f
            }
            val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 10f
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                style = Paint.Style.FILL
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            fun finishAndStartNewPage() {
                drawFooter(canvas, messName, pageNumber, subTitlePaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN_TOP
            }

            canvas.drawText(messName.ifBlank { "SB-MessMate" }, MARGIN_X, y + 16f, titlePaint)
            y += 22f
            val periodSegment = periodLabel?.takeIf { it.isNotBlank() }?.let { "  |  $it" }.orEmpty()
            val subText = if (isBengali) {
                "ব্যক্তিগত হিসাব বিবরণী$periodSegment  •  ${memberName.ifBlank { "সদস্য" }}  •  $timestampStr"
            } else {
                "Personal Financial Statement$periodSegment  |  ${memberName.ifBlank { "Member" }}  |  $timestampStr"
            }
            canvas.drawText(subText, MARGIN_X, y + 10f, subTitlePaint)
            y += 20f
            canvas.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y, borderPaint)
            y += 14f

            // Personal Summary Card
            val hasCarry = carryForward != 0.0
            val cardHeight = if (hasCarry) 168f else 148f
            val cardRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + cardHeight)
            canvas.drawRoundRect(cardRect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

            var sy = y + 22f
            val lx = MARGIN_X + 16f
            val rx = MARGIN_X + CONTENT_WIDTH - 140f
            canvas.drawText(if (isBengali) "ব্যক্তিগত সারসংক্ষেপ" else "PERSONAL SUMMARY", lx, sy, sectionPaint)
            sy += 24f

            canvas.drawText(if (isBengali) "আমার মোট মিল:" else "My Total Meals:", lx, sy, labelPaint)
            canvas.drawText(formatQty(memberMeals), rx, sy, valueBoldPaint)
            sy += 20f

            canvas.drawText(if (isBengali) "মিল রেট:" else "Current Meal Rate:", lx, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, mealRate)}", rx, sy, valueBoldPaint)
            sy += 20f

            canvas.drawText(if (isBengali) "আমার মিল খরচ:" else "My Meal Cost:", lx, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, mealCost)}", rx, sy, valueBoldPaint)
            sy += 20f

            canvas.drawText(if (isBengali) "আমার মোট জমা:" else "My Total Deposits:", lx, sy, labelPaint)
            canvas.drawText("BDT ${"%.2f".format(Locale.US, memberDeposits)}", rx, sy, valueBoldPaint)
            sy += 20f

            if (hasCarry) {
                val sign = if (carryForward >= 0) "+" else "-"
                canvas.drawText(if (isBengali) "পূর্বের ব্যালেন্স:" else "Carried Forward:", lx, sy, labelPaint)
                canvas.drawText("${sign}BDT ${"%.2f".format(Locale.US, kotlin.math.abs(carryForward))}", rx, sy, valueBoldPaint)
                sy += 20f
            }
            sy += 2f

            canvas.drawLine(lx, sy - 8f, MARGIN_X + CONTENT_WIDTH - 16f, sy - 8f, borderPaint)
            val statusTitle = if (netBalance >= 0) {
                if (isBengali) "অগ্রিম জমা:" else "Advance Balance:"
            } else {
                if (isBengali) "বকেয়া পরিমাণ:" else "Due Amount:"
            }
            val netPaint = Paint(valueBoldPaint).apply {
                color = if (netBalance >= 0) Color.rgb(5, 150, 105) else Color.rgb(225, 29, 72)
                textSize = 12f
            }
            canvas.drawText(statusTitle, lx, sy + 6f, netPaint)
            val amtVal = if (netBalance >= 0) netBalance else -netBalance
            canvas.drawText("BDT ${"%.2f".format(Locale.US, amtVal)}", rx, sy + 6f, netPaint)

            y += cardHeight + 22f

            // Personal Deposits Table
            canvas.drawText(
                if (isBengali) "ব্যক্তিগত জমার তালিকা" else "DEPOSIT HISTORY",
                MARGIN_X,
                y,
                sectionPaint
            )
            y += 10f

            val cDate = MARGIN_X + 8f
            val cDesc = MARGIN_X + 100f
            val cRef = MARGIN_X + 320f
            val cAmt = MARGIN_X + 435f

            fun drawDepositHeader() {
                val hRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 24f)
                canvas.drawRect(hRect, headerBgPaint)
                val ty = y + 16f
                canvas.drawText(if (isBengali) "তারিখ" else "Date", cDate, ty, thPaint)
                canvas.drawText(if (isBengali) "বিবরণ" else "Description", cDesc, ty, thPaint)
                canvas.drawText(if (isBengali) "রেফারেন্স" else "Ref", cRef, ty, thPaint)
                canvas.drawText(if (isBengali) "পরিমাণ" else "Amount", cAmt, ty, thPaint)
                y += 24f
            }

            drawDepositHeader()
            val sortedDeposits = deposits.filter { !it.deleted }.sortedByDescending { it.date }
            if (sortedDeposits.isEmpty()) {
                val rRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 26f)
                canvas.drawRect(rRect, borderPaint)
                canvas.drawText(
                    if (isBengali) "কোনো জমা রেকর্ড নেই" else "No deposits recorded.",
                    cDate,
                    y + 17f,
                    tdPaint
                )
                y += 26f
            } else {
                sortedDeposits.forEach { dep ->
                    if (y + 26f > PAGE_HEIGHT - MARGIN_BOTTOM) {
                        finishAndStartNewPage()
                        drawDepositHeader()
                    }
                    val rowRect = RectF(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 24f)
                    canvas.drawRect(rowRect, borderPaint)
                    val ry = y + 16f
                    canvas.drawText(dep.date, cDate, ry, tdPaint)
                    canvas.drawText(dep.description.ifBlank { "-" }.take(32), cDesc, ry, tdPaint)
                    canvas.drawText((dep.reference ?: "-").take(16), cRef, ry, tdPaint)
                    val amtPaint = Paint(tdPaint).apply {
                        color = Color.rgb(5, 150, 105)
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText("+${"%.2f".format(Locale.US, dep.amount)}", cAmt, ry, amtPaint)
                    y += 24f
                }
            }

            drawFooter(canvas, messName, pageNumber, subTitlePaint)
            doc.finishPage(page)

            val fileName = "PersonalLedger_${sanitizeFilePart(memberName)}_${System.currentTimeMillis()}.pdf"
            savePdfDocument(context, doc, fileName)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    private fun drawFooter(canvas: Canvas, messName: String, pageNumber: Int, paint: Paint) {
        canvas.drawText(
            "${messName.ifBlank { "SB-MessMate" }}  |  Page $pageNumber",
            MARGIN_X,
            PAGE_HEIGHT - 18f,
            paint
        )
    }

    private fun savePdfDocument(
        context: Context,
        document: PdfDocument,
        fileName: String
    ): Result<PdfExportResult> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SB-MessMate")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    val wrote = resolver.openOutputStream(uri)?.use { out ->
                        document.writeTo(out)
                        out.flush()
                        true
                    } ?: false
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    if (wrote) {
                        return Result.success(PdfExportResult(fileName, uri))
                    }
                }
            } catch (_: Exception) {
                // Fall back to app-external Downloads folder
            }
        }

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, fileName)
        outFile.outputStream().use { out ->
            document.writeTo(out)
            out.flush()
        }
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            Uri.fromFile(outFile)
        }
        return Result.success(PdfExportResult(fileName, uri))
    }

    fun openPdfUri(context: Context, uri: Uri): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeFilePart(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .ifBlank { "Report" }
            .take(24)
    }

    private fun formatQty(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(Locale.US, value)
    }
}
