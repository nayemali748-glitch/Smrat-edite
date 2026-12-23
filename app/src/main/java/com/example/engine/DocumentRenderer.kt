package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.FontProfile
import com.example.data.LocalFontCatalog
import com.example.data.TextAlignmentMode
import com.example.data.TextRegion
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Pixel-accurate document reconstruction engine.
 *
 * Preserves 100% of untouched document pixels and reconstructs ONLY edited regions
 * using Android's HarfBuzz-backed StaticLayout so Bengali conjuncts (যুক্তাক্ষর),
 * কার, ফলা, মাত্রা, and Devanagari shirorekha render intact.
 */
object DocumentRenderer {

    fun renderDocument(
        context: Context,
        originalBitmap: Bitmap,
        regions: List<TextRegion>,
        customFonts: List<FontProfile>,
        includeUnaccepted: Boolean = true
    ): Bitmap {
        val output = originalBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val w = output.width.toFloat()
        val h = output.height.toFloat()

        regions.forEach { region ->
            val shouldRender = if (includeUnaccepted) {
                region.isModified || region.hasPendingEdit()
            } else {
                region.isAccepted && region.hasPendingEdit()
            }
            if (shouldRender && region.currentText.isNotBlank()) {
                drawReconstructedRegion(context, canvas, w, h, region, customFonts)
            }
        }
        return output
    }

    fun drawReconstructedRegion(
        context: Context,
        canvas: Canvas,
        docWidth: Float,
        docHeight: Float,
        region: TextRegion,
        customFonts: List<FontProfile>
    ) {
        val left = (region.normLeft * docWidth).coerceIn(0f, docWidth - 4f)
        val top = (region.normTop * docHeight).coerceIn(0f, docHeight - 4f)
        val right = (region.normRight * docWidth).coerceIn(left + 4f, docWidth)
        val bottom = (region.normBottom * docHeight).coerceIn(top + 4f, docHeight)
        val boxW = right - left
        val boxH = bottom - top

        // 1. Erase ONLY the selected original text bounds with sampled local paper color
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = region.editedBgColorInt
            style = Paint.Style.FILL
        }
        val expand = 2f
        val rect = RectF(
            max(0f, left - expand),
            max(0f, top - expand),
            min(docWidth, right + expand),
            min(docHeight, bottom + expand)
        )
        canvas.drawRect(rect, bgPaint)

        // Optional subtle paper-grain synthesis for scanned documents so edits blend naturally
        if (region.applyPaperGrain) {
            drawPaperGrain(canvas, rect, region.editedBgColorInt, region.id.hashCode())
        }

        // 2. Reconstruct replacement text with exact font, weight, spacing, baseline & HarfBuzz shaping
        val profile = LocalFontCatalog.resolveProfile(region.selectedFontId, customFonts)
        val typeface = LocalFontCatalog.getAndroidTypeface(context, profile, region.editedStyle)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            color = region.editedInkColorInt
            textSize = region.editedSizePx.coerceIn(10f, 180f)
            letterSpacing = region.editedLetterSpacingEm.coerceIn(-0.08f, 0.35f)
            textScaleX = region.editedScaleX.coerceIn(0.7f, 1.4f)
            isFakeBoldText = region.editedStyle.isBold && !typeface.isBold
            if (region.editedStyle.isItalic && !typeface.isItalic) {
                textSkewX = -0.2f
            }
        }

        val alignment = when (region.editedAlignment) {
            TextAlignmentMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignmentMode.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignmentMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val layoutWidth = max(16, (boxW * (1f - region.paddingRatio * 2f)).toInt())
        val staticLayout = StaticLayout.Builder
            .obtain(region.currentText, 0, region.currentText.length, textPaint, layoutWidth)
            .setAlignment(alignment)
            .setLineSpacing(0f, region.editedLineHeight.coerceIn(0.85f, 2.2f))
            .setIncludePad(false)
            .build()

        canvas.save()
        canvas.clipRect(rect)
        val padX = boxW * region.paddingRatio
        val verticalCenterOffset = (boxH - staticLayout.height) / 2f
        canvas.translate(left + padX, top + verticalCenterOffset + region.editedBaselineOffsetPx)
        staticLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawPaperGrain(canvas: Canvas, rect: RectF, baseColor: Int, seed: Int) {
        val rng = Random(seed)
        val r = Color.red(baseColor)
        val g = Color.green(baseColor)
        val b = Color.blue(baseColor)
        val grainPaint = Paint().apply { style = Paint.Style.FILL }
        val area = (rect.width() * rect.height()).toInt()
        val dots = (area / 55).coerceIn(25, 380)
        repeat(dots) {
            val delta = rng.nextInt(-14, 15)
            grainPaint.color = Color.argb(
                rng.nextInt(18, 46),
                (r + delta).coerceIn(0, 255),
                (g + delta).coerceIn(0, 255),
                (b + delta).coerceIn(0, 255)
            )
            val gx = rect.left + rng.nextFloat() * rect.width()
            val gy = rect.top + rng.nextFloat() * rect.height()
            canvas.drawRect(gx, gy, gx + 2f, gy + 2f, grainPaint)
        }
    }

    /**
     * Crops a zoomed region from both the original document and a freshly reconstructed copy
     * for side-by-side and draggable split-slider live comparison.
     */
    fun cropRegionPair(
        context: Context,
        originalBitmap: Bitmap,
        region: TextRegion,
        customFonts: List<FontProfile>,
        marginFraction: Float = 0.025f
    ): Pair<Bitmap, Bitmap> {
        val w = originalBitmap.width
        val h = originalBitmap.height
        val padX = (w * marginFraction).toInt()
        val padY = (h * marginFraction).toInt()
        val rect = Rect(
            ((region.normLeft * w).toInt() - padX).coerceIn(0, w - 2),
            ((region.normTop * h).toInt() - padY).coerceIn(0, h - 2),
            ((region.normRight * w).toInt() + padX).coerceIn(2, w),
            ((region.normBottom * h).toInt() + padY).coerceIn(2, h)
        )
        val cropW = max(16, rect.width())
        val cropH = max(16, rect.height())

        val originalCrop = Bitmap.createBitmap(originalBitmap, rect.left, rect.top, cropW, cropH)

        val editedFull = originalBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(editedFull)
        if (region.currentText.isNotBlank()) {
            drawReconstructedRegion(context, canvas, w.toFloat(), h.toFloat(), region, customFonts)
        }
        val editedCrop = Bitmap.createBitmap(editedFull, rect.left, rect.top, cropW, cropH)
        editedFull.recycle()

        return originalCrop to editedCrop
    }

    fun exportToGallery(context: Context, bitmap: Bitmap, fileNameBase: String): Result<String> {
        return try {
            val safeName = fileNameBase.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36)
            val displayName = "${safeName}_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SmartEdit")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Could not create MediaStore record."))
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                Result.success("Saved to Pictures/SmartEdit/$displayName")
            } else {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, displayName)
                FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                Result.success("Saved to ${file.name}")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildShareIntent(context: Context, bitmap: Bitmap, title: String): Intent? {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safe = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
            val outFile = File(dir, "${safe}_smart_edit.png")
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Smart Edit — $title")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            null
        }
    }
}
