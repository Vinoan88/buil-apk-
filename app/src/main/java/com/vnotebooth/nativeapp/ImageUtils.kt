package com.vnotebooth.nativeapp

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.max

object ImageUtils {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun imageProxyToBitmap(image: ImageProxy, mirrorHorizontal: Boolean): Bitmap {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees.toFloat()
        val matrix = Matrix()
        if (rotation != 0f) matrix.postRotate(rotation)
        if (mirrorHorizontal) matrix.postScale(-1f, 1f)
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed != raw) raw.recycle()
        return transformed
    }

    fun copyUriToInternalPng(context: Context, uri: Uri, frameId: String): String? {
        return runCatching {
            val dir = File(context.filesDir, "custom_frames").apply { mkdirs() }
            val target = File(dir, "$frameId.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            target.absolutePath
        }.getOrNull()
    }

    fun renderStrip(
        frame: FrameTemplate,
        photos: List<Bitmap>,
        transforms: List<SlotTransform>,
        previewScale: Float = 1f
    ): Bitmap {
        val baseW = frame.ratio.width
        val baseH = frame.ratio.height
        val outW = (baseW * previewScale).toInt().coerceAtLeast(300)
        val outH = (baseH * previewScale).toInt().coerceAtLeast(450)
        val s = outW.toFloat() / baseW.toFloat()

        val canvasBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBmp)

        val bgColor = runCatching { Color.parseColor(frame.frameColorHex) }.getOrDefault(Color.parseColor("#211A14"))
        val accentColor = runCatching { Color.parseColor(frame.accentColorHex) }.getOrDefault(Color.parseColor("#D29A2E"))
        canvas.drawColor(bgColor)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = accentColor
            strokeWidth = (if (frame.ratio == StripRatio.RATIO_2X6) 10f else 14f) * s
        }
        canvas.drawRect(24f * s, 24f * s, outW - 24f * s, outH - 24f * s, borderPaint)

        val slotRects = computeSlotRects(frame.ratio, frame.slotCount, baseW, baseH, s)
        slotRects.forEachIndexed { idx, dst ->
            val bmp = photos.getOrNull(idx) ?: return@forEachIndexed
            val tr = transforms.getOrElse(idx) { SlotTransform() }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(tr.filter.toColorMatrix())
            }
            drawTransformedSlot(canvas, bmp, dst, tr, paint)
        }

        // Overlay Bingkai PNG Transparan jika ada
        frame.overlayPngPath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) {
                    val overlay = BitmapFactory.decodeFile(f.absolutePath)
                    if (overlay != null) {
                        canvas.drawBitmap(overlay, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                        overlay.recycle()
                    }
                }
            }
        }

        if (frame.footerText.isNotBlank()) {
            val isLightBg = Color.red(bgColor) * 0.299 + Color.green(bgColor) * 0.587 + Color.blue(bgColor) * 0.114 > 150
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLightBg) Color.parseColor("#211A14") else Color.parseColor("#EFE3C6")
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textSize = (if (frame.ratio == StripRatio.RATIO_2X6) 62f else 84f) * s
                letterSpacing = 0.08f
            }
            val footerY = (if (frame.ratio == StripRatio.RATIO_2X6) baseH - 135f else baseH - 220f) * s
            canvas.drawText(frame.footerText.uppercase(), outW / 2f, footerY, textPaint)
        }

        return canvasBmp
    }

    private fun computeSlotRects(
        ratio: StripRatio,
        slotCount: Int,
        baseW: Int,
        baseH: Int,
        s: Float
    ): List<RectF> {
        val count = slotCount.coerceIn(2, 4)
        return when (ratio) {
            StripRatio.RATIO_2X6 -> {
                val padX = 76f
                val slotW = (baseW - padX * 2f)
                val availH = baseH - 340f
                val gap = 64f
                val slotH = (availH - gap * (count - 1)) / count
                val startY = 84f
                List(count) { i ->
                    val top = startY + i * (slotH + gap)
                    RectF(padX * s, top * s, (padX + slotW) * s, (top + slotH) * s)
                }
            }
            StripRatio.RATIO_4X6 -> {
                if (count == 2) {
                    val padX = 110f
                    val slotW = baseW - padX * 2f
                    val slotH = 1400f
                    val gapY = 120f
                    val startY = 180f
                    List(2) { i ->
                        val top = startY + i * (slotH + gapY)
                        RectF(padX * s, top * s, (padX + slotW) * s, (top + slotH) * s)
                    }
                } else {
                    val padX = 110f
                    val gapX = 90f
                    val slotW = (baseW - padX * 2f - gapX) / 2f
                    val slotH = 1400f
                    val startY = 180f
                    val gapY = 120f
                    val all = listOf(
                        RectF(padX * s, startY * s, (padX + slotW) * s, (startY + slotH) * s),
                        RectF((padX + slotW + gapX) * s, startY * s, (padX + slotW * 2f + gapX) * s, (startY + slotH) * s),
                        RectF(padX * s, (startY + slotH + gapY) * s, (padX + slotW) * s, (startY + slotH * 2f + gapY) * s),
                        RectF((padX + slotW + gapX) * s, (startY + slotH + gapY) * s, (padX + slotW * 2f + gapX) * s, (startY + slotH * 2f + gapY) * s)
                    )
                    all.take(count)
                }
            }
        }
    }

    private fun drawTransformedSlot(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
        tr: SlotTransform,
        paint: Paint
    ) {
        canvas.save()
        canvas.clipRect(dst)

        val slotW = dst.width()
        val slotH = dst.height()
        val baseScale = max(slotW / src.width.toFloat(), slotH / src.height.toFloat())
        val finalScale = baseScale * tr.scale

        val matrix = Matrix()
        matrix.postTranslate(-src.width / 2f, -src.height / 2f)
        matrix.postScale(finalScale, finalScale)
        matrix.postRotate(tr.rotation)
        matrix.postTranslate(
            dst.centerX() + tr.offsetX * slotW,
            dst.centerY() + tr.offsetY * slotH
        )
        canvas.drawBitmap(src, matrix, paint)
        canvas.restore()
    }

    suspend fun saveToGallery(context: Context, bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
        val filename = "vnotebooth_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Vnotebooth")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }

    suspend fun loadSavedGalleryUris(context: Context): List<Uri> = withContext(Dispatchers.IO) {
        val list = mutableListOf<Uri>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME
        )
        val selection = "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("vnotebooth_%")
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                list.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id))
            }
        }
        list
    }

    suspend fun loadThumbnail(context: Context, uri: Uri, maxDim: Int = 420): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    suspend fun deleteFromGallery(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun uploadToCloudinary(
        bitmap: Bitmap,
        cloudName: String,
        uploadPreset: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            val bytes = out.toByteArray()

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", "photobooth")
                .addFormDataPart(
                    "file",
                    "vnotebooth_${System.currentTimeMillis()}.jpg",
                    bytes.toRequestBody("image/jpeg".toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
                .post(body)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw RuntimeException("Upload gagal (${resp.code})")
                }
                val json = JSONObject(text)
                json.getString("secure_url")
            }
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (bitMatrix[x, y]) Color.parseColor("#211A14") else Color.WHITE)
            }
        }
        return bmp
    }
}
