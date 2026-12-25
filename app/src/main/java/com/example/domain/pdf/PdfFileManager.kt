package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintJob
import android.print.PrintJobInfo
import android.print.PrintManager
import com.example.data.local.TicketEntity
import com.example.data.local.TicketStatus
import java.io.FileOutputStream

/**
 * Pure, testable policy helpers governing print/reprint eligibility and PrintJob recording.
 */
object PrintPolicy {

    /**
     * Records a print only when write finished successfully AND the PrintJob is neither cancelled nor failed.
     */
    fun shouldRecordPrint(
        writeCompleted: Boolean,
        writeCancelled: Boolean,
        writeFailed: Boolean,
        jobCancelled: Boolean,
        jobFailed: Boolean,
        jobState: Int? = null,
    ): Boolean {
        if (!writeCompleted || writeCancelled || writeFailed) return false
        if (jobCancelled || jobFailed) return false
        if (jobState == PrintJobInfo.STATE_CANCELED || jobState == PrintJobInfo.STATE_FAILED) {
            return false
        }
        return true
    }

    /**
     * Main Print button MUST exclude sold (VENDU) and cancelled (ANNULE) tickets.
     */
    fun selectTicketsForMainPrint(tickets: List<TicketEntity>): List<TicketEntity> {
        return tickets.filter { it.status != TicketStatus.VENDU && it.status != TicketStatus.ANNULE }
    }

    /**
     * Any print after the first successful print is a reprint.
     */
    fun isReprintForLot(printCount: Int): Boolean = printCount > 0

    /**
     * Marks DUPLICATA on main Print button reprints ONLY when the DUPLICATA option is enabled.
     */
    fun shouldMarkMainPrintDuplicata(printCount: Int, duplicataOptionEnabled: Boolean): Boolean =
        isReprintForLot(printCount) && duplicataOptionEnabled

    /**
     * Reprint excludes SOLD and CANCELLED tickets by default unless explicitly opted in.
     */
    fun filterReprintTickets(
        rawTickets: List<TicketEntity>,
        includeSold: Boolean = false,
        includeCancelled: Boolean = false,
    ): List<TicketEntity> {
        return rawTickets.filter { ticket ->
            when (ticket.status) {
                TicketStatus.VENDU -> includeSold
                TicketStatus.ANNULE -> includeCancelled
                TicketStatus.DISPONIBLE, TicketStatus.IMPRIME -> true
            }
        }
    }
}

object PdfFileManager {

    /**
     * Verifies if the PDF URI still points to a readable, non-empty file on the device.
     */
    fun exists(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length != 0L
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens a ParcelFileDescriptor for PdfRenderer preview. Caller must close it.
     */
    fun openReadDescriptor(context: Context, uriString: String): ParcelFileDescriptor? {
        return try {
            context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Launches Android Share Sheet for the generated PDF.
     */
    fun sharePdf(context: Context, uri: Uri, title: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            val chooser = Intent.createChooser(intent, "Partager le PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Sends the PDF directly to Android's native PrintManager in A4 portrait.
     * Invokes [onFinished] with `true` ONLY if writing succeeded and the PrintJob
     * is neither cancelled nor failed.
     */
    fun printPdf(
        context: Context,
        uri: Uri,
        jobName: String,
        fileName: String,
        onFinished: ((printed: Boolean) -> Unit)? = null,
    ): Boolean {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
            .build()

        var printJobRef: PrintJob? = null
        var writeCompleted = false
        var writeCancelled = false
        var writeFailed = false
        var resultDelivered = false

        fun deliverResult() {
            if (resultDelivered) return
            resultDelivered = true
            val job = printJobRef
            val jobState = runCatching { job?.info?.state }.getOrNull()
            val ok = PrintPolicy.shouldRecordPrint(
                writeCompleted = writeCompleted,
                writeCancelled = writeCancelled,
                writeFailed = writeFailed,
                jobCancelled = runCatching { job?.isCancelled == true }.getOrDefault(false),
                jobFailed = runCatching { job?.isFailed == true }.getOrDefault(false),
                jobState = jobState,
            )
            onFinished?.invoke(ok)
        }

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    writeCancelled = true
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                if (cancellationSignal?.isCanceled == true) {
                                    writeCancelled = true
                                    callback.onWriteCancelled()
                                    return
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                            }
                            output.flush()
                        }
                    } ?: run {
                        writeFailed = true
                        callback.onWriteFailed("Impossible de lire le fichier PDF.")
                        return
                    }
                    writeCompleted = true
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    writeFailed = true
                    callback.onWriteFailed(e.localizedMessage ?: "Erreur lors de l'impression.")
                }
            }

            override fun onFinish() {
                deliverResult()
            }
        }

        return try {
            printJobRef = printManager.print(jobName, adapter, attributes)
            if (printJobRef == null) {
                onFinished?.invoke(false)
                false
            } else {
                true
            }
        } catch (_: Exception) {
            onFinished?.invoke(false)
            false
        }
    }
}
