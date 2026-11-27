package com.compsavvy.expensedown.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** On-device text recognition (ML Kit) + ScreenshotParser. Works offline, nothing leaves the phone. */
object OcrEngine {

    suspend fun scan(ctx: Context, uri: Uri, now: Long = System.currentTimeMillis()): ParseResult =
        withContext(Dispatchers.Default) {
            val original = decode(ctx, uri) ?: return@withContext ParseResult(emptyList(), 0, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                // Small WhatsApp-compressed screenshots read much better when enlarged.
                val scaled = if (original.width < 1100) {
                    val f = (1200f / original.width).coerceIn(1f, 2.5f)
                    Bitmap.createScaledBitmap(original, (original.width * f).toInt(), (original.height * f).toInt(), true)
                } else original

                val first = recognise(recognizer, scaled, now)
                val needSecond = first.entries.isEmpty() || first.entries.any { it.amount == null }
                if (!needSecond) return@withContext first

                // Dark-mode UPI screens: retry on an inverted copy and keep whichever read more amounts.
                val second = recognise(recognizer, invert(scaled), now)
                fun score(r: ParseResult) = r.entries.count { it.amount != null } * 10 + r.entries.count { !it.uncertain }
                if (score(second) > score(first)) second else first
            } finally {
                recognizer.close()
            }
        }

    private suspend fun recognise(
        recognizer: com.google.mlkit.vision.text.TextRecognizer, bmp: Bitmap, now: Long
    ): ParseResult {
        val text = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
        val lines = text.textBlocks.flatMap { it.lines }.mapNotNull { l ->
            val b = l.boundingBox ?: return@mapNotNull null
            OcrLine(l.text, b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat())
        }
        return ScreenshotParser.parse(lines, bmp.width, bmp.height, now)
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 2600) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (e: Exception) {
        null
    }

    private fun invert(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint()
        paint.colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        Canvas(out).drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
