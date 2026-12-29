package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.EnquiryPhoto
import com.example.data.ExistingLoanStatus
import com.example.data.ValuationStatus
import com.example.data.VehicleEnquiry
import java.io.FileOutputStream

object ValuationPdfPrinter {

    private const val PAGE_WIDTH = 595 // A4 points (72 dpi)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun printValuationReport(
        context: Context,
        enquiry: VehicleEnquiry,
        photos: List<EnquiryPhoto>
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Seagull_Valuation_${enquiry.referenceCode}"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val pageCount = if (photos.isNotEmpty()) 2 else 1
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val document = PdfDocument()
                try {
                    drawSummaryPage(document, enquiry, photos.size)
                    if (photos.isNotEmpty()) {
                        drawPhotosPage(document, enquiry, photos)
                    }
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        document.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message ?: "Failed to generate PDF report.")
                } finally {
                    document.close()
                }
            }
        }

        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun drawSummaryPage(document: PdfDocument, enquiry: VehicleEnquiry, photoCount: Int) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val c = page.canvas

        val navy = Color.rgb(11, 31, 58)
        val gold = Color.rgb(181, 139, 28)
        val lightBg = Color.rgb(245, 247, 250)
        val cardBorder = Color.rgb(208, 215, 226)
        val ink = Color.rgb(16, 27, 45)
        val muted = Color.rgb(75, 91, 115)

        val bgPaint = Paint().apply { color = Color.WHITE }
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Executive Header Band
        val headerPaint = Paint().apply { color = navy }
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, headerPaint)
        val accentLine = Paint().apply { color = gold }
        c.drawRect(0f, 96f, PAGE_WIDTH.toFloat(), 101f, accentLine)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(216, 180, 77)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val rightMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }

        c.drawText("SEAGULL ENTERPRISE", MARGIN, 42f, titlePaint)
        c.drawText("PRIVATE FINANCE — VEHICLE VALUATION REPORT", MARGIN, 62f, subtitlePaint)
        c.drawText("Ref: ${enquiry.referenceCode}", PAGE_WIDTH - MARGIN, 42f, rightMetaPaint)
        c.drawText("Status: ${enquiry.status.replace('_', ' ')}", PAGE_WIDTH - MARGIN, 58f, rightMetaPaint)
        c.drawText("Date: ${enquiry.valuationDate.ifBlank { Formatters.currentValuationDate() }}", PAGE_WIDTH - MARGIN, 74f, rightMetaPaint)

        var y = 122f
        y = drawSectionBox(
            c, "1. APPLICANT & ENQUIRY DETAILS", y, navy, lightBg, cardBorder, ink, muted,
            listOf(
                "Applicant Name" to enquiry.customerName,
                "Phone" to enquiry.customerPhone,
                "Email / City" to listOfNotNull(enquiry.customerEmail, enquiry.customerCity).filter { it.isNotBlank() }.ifEmpty { listOf("—") }.joinToString(" • "),
                "Finance Type" to enquiry.financeType,
                "Vehicle Summary" to (enquiry.vehicleSummary?.ifBlank { "—" } ?: "—"),
                "Attached Photos" to "$photoCount photo(s)"
            )
        )

        y = drawSectionBox(
            c, "2. AI VEHICLE IDENTIFICATION & INPUTS", y + 12f, navy, lightBg, cardBorder, ink, muted,
            listOf(
                "Identified Brand / Model" to listOfNotNull(enquiry.aiBrand, enquiry.aiModel).filter { it.isNotBlank() }.ifEmpty { listOf("Not identified") }.joinToString(" "),
                "Variant" to (enquiry.aiVariant?.ifBlank { "Not identifiable" } ?: "Not identifiable"),
                "Manufacturing Year / KM" to "${enquiry.manufacturingYear?.toString() ?: "—"} / ${enquiry.kilometresDriven?.let { "${Formatters.formatNumber(it.toLong())} km" } ?: "—"}",
                "Approximate Condition" to (enquiry.aiCondition ?: enquiry.customerCondition ?: "Pending review"),
                "Visible Odometer Reading" to (enquiry.aiOdometerReading?.ifBlank { "—" } ?: "—"),
                "AI Confidence" to (enquiry.aiConfidence?.ifBlank { "—" } ?: "—")
            )
        )

        val hasNumericValue = enquiry.estimatedMarketValue != null &&
            enquiry.estimatedMarketValue > 0.0 &&
            enquiry.valuationStatus != ValuationStatus.MANUAL_REQUIRED.name

        val option1Text = if (hasNumericValue) {
            Formatters.formatInr(enquiry.estimatedMarketValue)
        } else {
            "Manual Valuation Required"
        }
        val option2Value = enquiry.potentialFinanceAmount50
            ?: enquiry.estimatedMarketValue?.let { Formatters.calculatePotentialFinance50(it) }
        val option2Text = if (hasNumericValue && option2Value != null && option2Value > 0.0) {
            Formatters.formatInr(option2Value)
        } else {
            "Manual Valuation Required"
        }
        val rangeText = if (enquiry.estimatedPriceMin != null && enquiry.estimatedPriceMax != null && enquiry.estimatedPriceMax > 0.0) {
            "${Formatters.formatInr(enquiry.estimatedPriceMin)} – ${Formatters.formatInr(enquiry.estimatedPriceMax)}"
        } else {
            "Pending manual verification"
        }

        // Two-Column Option 1 & Option 2 Highlight Cards
        y += 14f
        val gap = 12f
        val halfW = (PAGE_WIDTH - MARGIN * 2 - gap) / 2f
        drawOptionCard(
            c, RectF(MARGIN, y, MARGIN + halfW, y + 74f),
            "OPTION 1 — FULL MARKET VALUE", option1Text, "Estimated full vehicle valuation",
            navy, Color.WHITE, Color.rgb(216, 180, 77)
        )
        drawOptionCard(
            c, RectF(MARGIN + halfW + gap, y, PAGE_WIDTH - MARGIN, y + 74f),
            "OPTION 2 — 50% INDICATIVE FINANCE", option2Text, "Formula: Valuation × 50 / 100",
            Color.rgb(251, 243, 220), ink, gold
        )
        y += 88f

        y = drawSectionBox(
            c, "3. MARKET VALUATION DETAILS", y, navy, lightBg, cardBorder, ink, muted,
            listOf(
                "Valuation Date" to enquiry.valuationDate.ifBlank { Formatters.currentValuationDate() },
                "Estimated Price Range" to rangeText,
                "Valuation Confidence" to (enquiry.valuationConfidence?.ifBlank { "Manual Required" } ?: "Manual Required"),
                "Data Source" to (enquiry.valuationDataSource?.ifBlank { "Manual Valuation Required" } ?: "Manual Valuation Required")
            )
        )

        val loanText = when (enquiry.existingLoanStatus) {
            ExistingLoanStatus.YES.name -> "Yes — Active Existing Loan"
            ExistingLoanStatus.NO.name -> "No Existing Loan Declared"
            else -> "Not Specified"
        }
        y = drawSectionBox(
            c, "4. EXISTING VEHICLE LOAN DETAILS (SEPARATE LIABILITY)", y + 12f, navy, lightBg, cardBorder, ink, muted,
            listOf(
                "Existing Loan" to loanText,
                "Outstanding Amount" to (enquiry.existingLoanAmount?.takeIf { it > 0 }?.let { Formatters.formatInr(it) } ?: "—"),
                "Bank / Finance Company" to (enquiry.existingLenderName?.ifBlank { "—" } ?: "—"),
                "Assessment Note" to "Assessed separately from 50% indicative amount."
            )
        )

        y = drawSectionBox(
            c, "5. ADMIN REVIEW & REMARKS", y + 12f, navy, lightBg, cardBorder, ink, muted,
            listOf(
                "Review Status" to enquiry.status.replace('_', ' '),
                "Reviewed By" to (enquiry.reviewedByEmail?.ifBlank { "Pending Authorized Review" } ?: "Pending Authorized Review"),
                "Admin Remarks" to (enquiry.adminRemarks?.ifBlank { "No remarks recorded yet." } ?: "No remarks recorded yet.")
            )
        )

        // Legal Disclaimer Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 8.5f
        }
        val footerBg = Paint().apply { color = Color.rgb(254, 243, 199) }
        val footerBorder = Paint().apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val discRect = RectF(MARGIN, PAGE_HEIGHT - 74f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 28f)
        c.drawRoundRect(discRect, 6f, 6f, footerBg)
        c.drawRoundRect(discRect, 6f, 6f, footerBorder)
        drawWrappedText(
            c,
            "IMPORTANT DISCLAIMER: All valuation results are estimates, not guaranteed offers or approvals. The 50% indicative potential finance amount is not a guaranteed disbursement. Existing liabilities and final eligibility must be verified by Seagull Enterprise's authorized team.",
            discRect.left + 10f,
            discRect.top + 16f,
            discRect.width() - 20f,
            11f,
            footerPaint
        )

        document.finishPage(page)
    }

    private fun drawPhotosPage(document: PdfDocument, enquiry: VehicleEnquiry, photos: List<EnquiryPhoto>) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
        val page = document.startPage(pageInfo)
        val c = page.canvas
        val navy = Color.rgb(11, 31, 58)
        val gold = Color.rgb(181, 139, 28)
        val ink = Color.rgb(16, 27, 45)
        val muted = Color.rgb(75, 91, 115)

        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })
        c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 58f, Paint().apply { color = navy })
        c.drawRect(0f, 58f, PAGE_WIDTH.toFloat(), 62f, Paint().apply { color = gold })

        c.drawText(
            "INSPECTION PHOTOGRAPHS — ${enquiry.referenceCode}",
            MARGIN,
            36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )

        val cols = 2
        val gap = 16f
        val cellW = (PAGE_WIDTH - MARGIN * 2 - gap) / cols
        val cellH = 190f
        var startY = 86f

        photos.take(6).forEachIndexed { index, photo ->
            val col = index % cols
            val row = index / cols
            val left = MARGIN + col * (cellW + gap)
            val top = startY + row * (cellH + 28f)
            val rect = RectF(left, top, left + cellW, top + cellH)

            c.drawRoundRect(rect, 6f, 6f, Paint().apply { color = Color.rgb(245, 247, 250) })
            c.drawRoundRect(rect, 6f, 6f, Paint().apply {
                color = Color.rgb(208, 215, 226)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            })

            val bitmap: Bitmap? = ImageUtils.decodeBase64Bitmap(photo.thumbnailBase64)
            if (bitmap != null) {
                val dest = fitInside(bitmap.width, bitmap.height, rect.left + 6f, rect.top + 6f, rect.width() - 12f, rect.height() - 32f)
                c.drawBitmap(bitmap, null, dest, null)
            }

            c.drawText(
                photo.label,
                left + 10f,
                top + cellH - 12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            c.drawText(
                photo.slot,
                left + cellW - 10f,
                top + cellH - 12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = muted
                    textSize = 9f
                    textAlign = Paint.Align.RIGHT
                }
            )
        }

        document.finishPage(page)
    }

    private fun drawSectionBox(
        c: Canvas,
        title: String,
        top: Float,
        navy: Int,
        bg: Int,
        border: Int,
        ink: Int,
        muted: Int,
        rows: List<Pair<String, String>>
    ): Float {
        val headerH = 22f
        val rowH = 18.5f
        val totalH = headerH + rows.size * rowH + 10f
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + totalH)

        c.drawRoundRect(rect, 6f, 6f, Paint().apply { color = bg })
        c.drawRoundRect(rect, 6f, 6f, Paint().apply {
            color = border
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 9.4f
        }

        c.drawText(title, MARGIN + 12f, top + 15f, headerPaint)
        c.drawLine(MARGIN + 10f, top + headerH, PAGE_WIDTH - MARGIN - 10f, top + headerH, Paint().apply { color = border })

        var rowY = top + headerH + 15f
        rows.forEach { (k, v) ->
            c.drawText(k, MARGIN + 12f, rowY, keyPaint)
            val truncated = if (v.length > 68) v.take(65) + "…" else v
            c.drawText(truncated, MARGIN + 175f, rowY, valPaint)
            rowY += rowH
        }
        return top + totalH
    }

    private fun drawOptionCard(
        c: Canvas,
        rect: RectF,
        label: String,
        amount: String,
        note: String,
        bgColor: Int,
        textColor: Int,
        accentColor: Int
    ) {
        c.drawRoundRect(rect, 8f, 8f, Paint().apply { color = bgColor })
        c.drawRoundRect(rect, 8f, 8f, Paint().apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        })
        c.drawText(
            label,
            rect.left + 12f,
            rect.top + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        c.drawText(
            amount,
            rect.left + 12f,
            rect.top + 46f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = if (amount.length > 16) 13.5f else 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        c.drawText(
            note,
            rect.left + 12f,
            rect.top + 64f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                alpha = 190
                textSize = 8.3f
            }
        )
    }

    private fun drawWrappedText(
        c: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxWidth) {
                c.drawText(line, x, y, paint)
                line = word
                y += lineHeight
            } else {
                line = test
            }
        }
        if (line.isNotEmpty()) c.drawText(line, x, y, paint)
    }

    private fun fitInside(srcW: Int, srcH: Int, left: Float, top: Float, maxW: Float, maxH: Float): RectF {
        val scale = minOf(maxW / srcW.toFloat(), maxH / srcH.toFloat())
        val w = srcW * scale
        val h = srcH * scale
        val x = left + (maxW - w) / 2f
        val y = top + (maxH - h) / 2f
        return RectF(x, y, x + w, y + h)
    }
}
