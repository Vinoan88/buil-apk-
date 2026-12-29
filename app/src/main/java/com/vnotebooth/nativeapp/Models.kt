package com.vnotebooth.nativeapp

import android.content.Context
import android.graphics.ColorMatrix
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class AppScreen {
    HOME,
    LAYOUT,
    FRAME_CREATOR,
    CAPTURE,
    REVIEW,
    EDITOR,
    RESULT,
    GALLERY,
    SETTINGS
}

enum class StripRatio(val id: String, val label: String, val width: Int, val height: Int) {
    RATIO_2X6("2x6", "2x6 Strip", 1200, 3600),
    RATIO_4X6("4x6", "4x6 Quad", 2400, 3600)
}

data class FrameTemplate(
    val id: String,
    val name: String,
    val ratio: StripRatio,
    val slotCount: Int,
    val frameColorHex: String = "#211A14",
    val accentColorHex: String = "#D29A2E",
    val footerText: String = "VNOTEBOOTH",
    val overlayPngPath: String? = null,
    val isCustom: Boolean = false
)

object DefaultFrames {
    val builtIns = listOf(
        FrameTemplate(
            id = "classic-2x6",
            name = "Classic Strip 2x6",
            ratio = StripRatio.RATIO_2X6,
            slotCount = 4,
            frameColorHex = "#211A14",
            accentColorHex = "#D29A2E",
            footerText = "VNOTEBOOTH",
            isCustom = false
        ),
        FrameTemplate(
            id = "modern-4x6",
            name = "Modern Quad 4x6",
            ratio = StripRatio.RATIO_4X6,
            slotCount = 4,
            frameColorHex = "#211A14",
            accentColorHex = "#D29A2E",
            footerText = "VNOTEBOOTH",
            isCustom = false
        )
    )
}

enum class PhotoFilter(val id: String, val label: String) {
    ORIGINAL("original", "Original"),
    BRIGHT("bright", "Cerah"),
    WARM("warm", "Warm"),
    COOL("cool", "Cool"),
    VINTAGE("vintage", "Vintage"),
    BW("bw", "B&W");

    fun toColorMatrix(): ColorMatrix {
        return when (this) {
            ORIGINAL -> ColorMatrix()
            BRIGHT -> ColorMatrix(
                floatArrayOf(
                    1.15f, 0f, 0f, 0f, 18f,
                    0f, 1.15f, 0f, 0f, 18f,
                    0f, 0f, 1.15f, 0f, 18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            WARM -> ColorMatrix(
                floatArrayOf(
                    1.18f, 0.06f, 0f, 0f, 10f,
                    0.02f, 1.05f, 0f, 0f, 4f,
                    0f, 0f, 0.85f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            COOL -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0f, 0f, 0f, -4f,
                    0f, 1.02f, 0.04f, 0f, 2f,
                    0f, 0.05f, 1.16f, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            VINTAGE -> {
                val sepia = ColorMatrix().apply { setSaturation(0.55f) }
                val warm = ColorMatrix(
                    floatArrayOf(
                        1.12f, 0.08f, 0f, 0f, 8f,
                        0.02f, 1.0f, 0f, 0f, 4f,
                        0f, 0f, 0.82f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sepia.postConcat(warm)
                sepia
            }
            BW -> ColorMatrix().apply { setSaturation(0f) }
        }
    }
}

data class SlotTransform(
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val filter: PhotoFilter = PhotoFilter.ORIGINAL
)

data class BoothConfig(
    val countdownSeconds: Int = 3,
    val flashEnabled: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val autoUploadCloud: Boolean = true,
    val autoShowQr: Boolean = true,
    val autoHomeEnabled: Boolean = false,
    val autoHomeSeconds: Int = 20,
    val adminPinEnabled: Boolean = false,
    val adminPin: String = "1234",
    val thermalDither: Boolean = true,
    val thermalThreshold: Int = 145,
    val thermalContrast: Int = 20,
    val totalPhotosTaken: Int = 0,
    val totalPrints: Int = 0,
    val totalSessions: Int = 0,
    val cloudinaryCloudName: String = "ddvxvztsy",
    val cloudinaryPreset: String = "Vnoteadmin"
)

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("vnotebooth_prefs", Context.MODE_PRIVATE)
    private val framesFile = File(context.filesDir, "custom_frames.json")

    fun load(): BoothConfig = BoothConfig(
        countdownSeconds = prefs.getInt("countdown", 3),
        flashEnabled = prefs.getBoolean("flash", true),
        mirrorFrontCamera = prefs.getBoolean("mirror", true),
        autoUploadCloud = prefs.getBoolean("auto_upload", true),
        autoShowQr = prefs.getBoolean("auto_qr", true),
        autoHomeEnabled = prefs.getBoolean("auto_home_enabled", false),
        autoHomeSeconds = prefs.getInt("auto_home_seconds", 20),
        adminPinEnabled = prefs.getBoolean("admin_pin_enabled", false),
        adminPin = prefs.getString("admin_pin", "1234") ?: "1234",
        thermalDither = prefs.getBoolean("thermal_dither", true),
        thermalThreshold = prefs.getInt("thermal_threshold", 145),
        thermalContrast = prefs.getInt("thermal_contrast", 20),
        totalPhotosTaken = prefs.getInt("total_photos_taken", 0),
        totalPrints = prefs.getInt("total_prints", 0),
        totalSessions = prefs.getInt("total_sessions", 0),
        cloudinaryCloudName = prefs.getString("cloud_name", "ddvxvztsy") ?: "ddvxvztsy",
        cloudinaryPreset = prefs.getString("cloud_preset", "Vnoteadmin") ?: "Vnoteadmin"
    )

    fun save(config: BoothConfig) {
        prefs.edit()
            .putInt("countdown", config.countdownSeconds)
            .putBoolean("flash", config.flashEnabled)
            .putBoolean("mirror", config.mirrorFrontCamera)
            .putBoolean("auto_upload", config.autoUploadCloud)
            .putBoolean("auto_qr", config.autoShowQr)
            .putBoolean("auto_home_enabled", config.autoHomeEnabled)
            .putInt("auto_home_seconds", config.autoHomeSeconds)
            .putBoolean("admin_pin_enabled", config.adminPinEnabled)
            .putString("admin_pin", config.adminPin.trim().ifEmpty { "1234" })
            .putBoolean("thermal_dither", config.thermalDither)
            .putInt("thermal_threshold", config.thermalThreshold)
            .putInt("thermal_contrast", config.thermalContrast)
            .putInt("total_photos_taken", config.totalPhotosTaken)
            .putInt("total_prints", config.totalPrints)
            .putInt("total_sessions", config.totalSessions)
            .putString("cloud_name", config.cloudinaryCloudName.trim())
            .putString("cloud_preset", config.cloudinaryPreset.trim())
            .apply()
    }

    fun loadCustomFrames(): List<FrameTemplate> {
        if (!framesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(framesFile.readText())
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val ratio = if (obj.optString("ratio") == "4x6") StripRatio.RATIO_4X6 else StripRatio.RATIO_2X6
                FrameTemplate(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    ratio = ratio,
                    slotCount = obj.optInt("slotCount", 4).coerceIn(2, 4),
                    frameColorHex = obj.optString("frameColorHex", "#211A14"),
                    accentColorHex = obj.optString("accentColorHex", "#D29A2E"),
                    footerText = obj.optString("footerText", "VNOTEBOOTH"),
                    overlayPngPath = obj.optString("overlayPngPath").takeIf { it.isNotBlank() },
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomFrames(frames: List<FrameTemplate>) {
        val arr = JSONArray()
        frames.filter { it.isCustom }.forEach { f ->
            val obj = JSONObject()
                .put("id", f.id)
                .put("name", f.name)
                .put("ratio", f.ratio.id)
                .put("slotCount", f.slotCount)
                .put("frameColorHex", f.frameColorHex)
                .put("accentColorHex", f.accentColorHex)
                .put("footerText", f.footerText)
                .put("overlayPngPath", f.overlayPngPath ?: "")
            arr.put(obj)
        }
        framesFile.writeText(arr.toString())
    }
}
