package com.vnotebooth.nativeapp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.ceil

object ThermalPrinter {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<BluetoothDevice> {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = mgr?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return adapter.bondedDevices?.toList().orEmpty()
    }

    @SuppressLint("MissingPermission")
    suspend fun printBitmap(
        device: BluetoothDevice,
        source: Bitmap,
        useDither: Boolean,
        threshold: Int,
        contrast: Int,
        onProgress: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Menghubungkan ke ${device.name ?: "Printer"}...")
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            socket.use { sock ->
                val out = sock.outputStream

                // ESC @ (Init)
                out.write(byteArrayOf(0x1B, 0x40))
                out.flush()
                delay(120)

                val targetW = 384
                val ratio = targetW.toFloat() / source.width.toFloat()
                val targetH = (source.height * ratio).toInt().coerceAtMost(1150)
                val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)

                val widthBytes = ceil(targetW / 8.0).toInt()
                val raster = buildEscPosRaster(scaled, targetW, targetH, widthBytes, useDither, threshold, contrast)

                // GS v 0 m xL xH yL yH
                val header = byteArrayOf(
                    0x1D, 0x76, 0x30, 0x00,
                    (widthBytes and 0xFF).toByte(),
                    ((widthBytes shr 8) and 0xFF).toByte(),
                    (targetH and 0xFF).toByte(),
                    ((targetH shr 8) and 0xFF).toByte()
                )
                out.write(header)
                out.flush()
                delay(80)

                val chunkSize = 256
                var offset = 0
                while (offset < raster.size) {
                    val end = (offset + chunkSize).coerceAtMost(raster.size)
                    out.write(raster, offset, end - offset)
                    out.flush()
                    offset = end
                    val pct = (offset * 100) / raster.size
                    onProgress("Mencetak... $pct%")
                    delay(12)
                }

                // Feed 3 lines & partial cut
                out.write(byteArrayOf(0x1B, 0x64, 0x03))
                out.write(byteArrayOf(0x1D, 0x56, 0x01))
                out.flush()
                delay(150)
            }
        }
    }

    private fun buildEscPosRaster(
        bitmap: Bitmap,
        width: Int,
        height: Int,
        widthBytes: Int,
        useDither: Boolean,
        threshold: Int,
        contrast: Int
    ): ByteArray {
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val gray = FloatArray(width * height)
        val factor = (259f * (contrast + 255f)) / (255f * (259f - contrast))
        for (i in pixels.indices) {
            val c = pixels[i]
            val lum = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
            gray[i] = (factor * (lum - 128f) + 128f).coerceIn(0f, 255f)
        }

        if (useDither) {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val idx = y * width + x
                    val oldPx = gray[idx]
                    val newPx = if (oldPx < 128f) 0f else 255f
                    val err = oldPx - newPx
                    gray[idx] = newPx
                    if (x + 1 < width) gray[idx + 1] += err * 7f / 16f
                    if (y + 1 < height) {
                        if (x - 1 >= 0) gray[idx + width - 1] += err * 3f / 16f
                        gray[idx + width] += err * 5f / 16f
                        if (x + 1 < width) gray[idx + width + 1] += err * 1f / 16f
                    }
                }
            }
        }

        val out = ByteArray(widthBytes * height)
        val cut = if (useDither) 128f else threshold.toFloat()
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (gray[y * width + x] < cut) {
                    val byteIdx = y * widthBytes + (x / 8)
                    val bitMask = 1 shl (7 - (x % 8))
                    out[byteIdx] = (out[byteIdx].toInt() or bitMask).toByte()
                }
            }
        }
        return out
    }
}
