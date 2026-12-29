package com.vnotebooth.nativeapp

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val VintageBg = Color(0xFFEFE3C6)
private val VintageSurface = Color(0xFFF8F0DC)
private val VintageInk = Color(0xFF211A14)
private val VintageGold = Color(0xFFD29A2E)
private val VintageRust = Color(0xFFB85C38)
private val VintageMuted = Color(0xFF665846)

private fun parseColorSafe(hex: String, fallback: Color = VintageInk): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveMode()
        setContent {
            VnoteboothNativeApp()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    private fun applyImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

@Composable
fun BrutalButton(
    text: String,
    bgColor: Color,
    modifier: Modifier = Modifier,
    textColor: Color = VintageInk,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .background(VintageInk)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (enabled) bgColor else Color(0xFFD5C9AE))
                .border(3.dp, VintageInk)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text.uppercase(),
                color = if (enabled) textColor else VintageMuted,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BrutalCard(
    modifier: Modifier = Modifier,
    bgColor: Color = VintageSurface,
    shadowOffset: Dp = 5.dp,
    borderWidth: Dp = 3.dp,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = shadowOffset, y = shadowOffset)
                .background(VintageInk)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .border(borderWidth, VintageInk)
                .padding(14.dp)
        ) {
            content()
        }
    }
}

@Composable
fun VnoteboothNativeApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configStore = remember { ConfigStore(context) }

    var config by remember { mutableStateOf(configStore.load()) }
    var customFrames by remember { mutableStateOf(configStore.loadCustomFrames()) }
    val allFrames = remember(customFrames) { DefaultFrames.builtIns + customFrames }

    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var selectedFrame by remember { mutableStateOf(allFrames.first()) }

    val capturedPhotos = remember { mutableStateListOf<Bitmap>() }
    val slotTransforms = remember { mutableStateListOf<SlotTransform>() }
    var retakeSlotIndex by remember { mutableStateOf<Int?>(null) }

    var finalStripBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var cloudUrl by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            Toast.makeText(context, "Izin kamera wajib untuk memotret", Toast.LENGTH_SHORT).show()
        }
    }

    fun updateConfig(updated: BoothConfig) {
        config = updated
        configStore.save(updated)
    }

    fun saveCustomFrame(frame: FrameTemplate) {
        val next = customFrames + frame
        customFrames = next
        configStore.saveCustomFrames(next)
        selectedFrame = frame
    }

    fun deleteCustomFrame(frame: FrameTemplate) {
        frame.overlayPngPath?.let { path ->
            runCatching { File(path).delete() }
        }
        val next = customFrames.filter { it.id != frame.id }
        customFrames = next
        configStore.saveCustomFrames(next)
        if (selectedFrame.id == frame.id) {
            selectedFrame = DefaultFrames.builtIns.first()
        }
    }

    fun startFreshCapture() {
        capturedPhotos.clear()
        slotTransforms.clear()
        retakeSlotIndex = null
        finalStripBitmap = null
        savedUri = null
        cloudUrl = null
        qrBitmap = null
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        screen = AppScreen.CAPTURE
    }

    fun enterEditor() {
        while (slotTransforms.size < capturedPhotos.size) {
            slotTransforms.add(SlotTransform())
        }
        screen = AppScreen.EDITOR
    }

    fun generateFinalStrip() {
        val strip = ImageUtils.renderStrip(
            frame = selectedFrame,
            photos = capturedPhotos.toList(),
            transforms = slotTransforms.toList(),
            previewScale = 1f
        )
        finalStripBitmap = strip
        savedUri = null
        cloudUrl = null
        qrBitmap = null
        screen = AppScreen.RESULT

        scope.launch {
            val uri = ImageUtils.saveToGallery(context, strip)
            savedUri = uri
            if (uri != null) {
                Toast.makeText(context, "Tersimpan di Pictures/Vnotebooth", Toast.LENGTH_SHORT).show()
            }
            if (config.autoUploadCloud && config.cloudinaryCloudName.isNotBlank() && config.cloudinaryPreset.isNotBlank()) {
                isUploading = true
                val res = ImageUtils.uploadToCloudinary(strip, config.cloudinaryCloudName, config.cloudinaryPreset)
                isUploading = false
                res.onSuccess { url ->
                    cloudUrl = url
                    if (config.autoShowQr) {
                        qrBitmap = ImageUtils.generateQrBitmap(url, 512)
                    }
                    Toast.makeText(context, "Upload cloud sukses!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Upload gagal: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = VintageSurface,
            shape = RectangleShape,
            title = {
                Text("PIN ADMIN", fontWeight = FontWeight.Black, color = VintageInk, fontFamily = FontFamily.Serif)
            },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it },
                    label = { Text("Masukkan PIN Pengaturan") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                BrutalButton(
                    text = "Masuk",
                    bgColor = VintageGold,
                    modifier = Modifier.width(120.dp),
                    onClick = {
                        if (pinInput == config.adminPin) {
                            showPinDialog = false
                            pinInput = ""
                            screen = AppScreen.SETTINGS
                        } else {
                            pinInput = ""
                            Toast.makeText(context, "PIN salah!", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            },
            dismissButton = {
                BrutalButton(
                    text = "Batal",
                    bgColor = VintageSurface,
                    modifier = Modifier.width(110.dp),
                    onClick = {
                        showPinDialog = false
                        pinInput = ""
                    }
                )
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VintageBg)
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        when (screen) {
            AppScreen.HOME -> HomeScreen(
                onStart = { screen = AppScreen.LAYOUT },
                onCreateFrame = { screen = AppScreen.FRAME_CREATOR },
                onGallery = { screen = AppScreen.GALLERY },
                onSettings = {
                    if (config.adminPinEnabled && config.adminPin.isNotEmpty()) {
                        pinInput = ""
                        showPinDialog = true
                    } else {
                        screen = AppScreen.SETTINGS
                    }
                }
            )

            AppScreen.LAYOUT -> LayoutSelectScreen(
                frames = allFrames,
                selectedFrame = selectedFrame,
                onSelect = { selectedFrame = it },
                onDelete = { deleteCustomFrame(it) },
                onBack = { screen = AppScreen.HOME },
                onNext = { startFreshCapture() }
            )

            AppScreen.FRAME_CREATOR -> FrameCreatorScreen(
                onSave = { frame ->
                    saveCustomFrame(frame)
                    Toast.makeText(context, "Frame kustom disimpan!", Toast.LENGTH_SHORT).show()
                    screen = AppScreen.LAYOUT
                },
                onBack = { screen = AppScreen.HOME }
            )

            AppScreen.CAPTURE -> CaptureScreen(
                hasPermission = hasCameraPermission,
                onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                frame = selectedFrame,
                config = config,
                photos = capturedPhotos,
                retakeSlot = retakeSlotIndex,
                onPhotoTaken = { bmp, slot ->
                    if (retakeSlotIndex != null) {
                        if (slot in capturedPhotos.indices) capturedPhotos[slot] = bmp
                        retakeSlotIndex = null
                        screen = AppScreen.REVIEW
                    } else {
                        capturedPhotos.add(bmp)
                        slotTransforms.add(SlotTransform())
                        updateConfig(config.copy(totalPhotosTaken = config.totalPhotosTaken + 1))
                    }
                },
                onSessionComplete = { screen = AppScreen.REVIEW },
                onBack = {
                    retakeSlotIndex = null
                    screen = if (capturedPhotos.size >= selectedFrame.slotCount) AppScreen.REVIEW else AppScreen.LAYOUT
                }
            )

            AppScreen.REVIEW -> ReviewScreen(
                photos = capturedPhotos,
                onRetake = { idx ->
                    retakeSlotIndex = idx
                    screen = AppScreen.CAPTURE
                },
                onBack = { screen = AppScreen.LAYOUT },
                onNextToEditor = { enterEditor() }
            )

            AppScreen.EDITOR -> EditorScreen(
                frame = selectedFrame,
                photos = capturedPhotos,
                transforms = slotTransforms,
                onTransformChange = { idx, tr ->
                    if (idx in slotTransforms.indices) slotTransforms[idx] = tr
                },
                onApplyFilterAll = { filter ->
                    for (i in slotTransforms.indices) {
                        slotTransforms[i] = slotTransforms[i].copy(filter = filter)
                    }
                },
                onBack = { screen = AppScreen.REVIEW },
                onGenerate = { generateFinalStrip() }
            )

            AppScreen.RESULT -> ResultScreen(
                stripBitmap = finalStripBitmap,
                savedUri = savedUri,
                cloudUrl = cloudUrl,
                qrBitmap = qrBitmap,
                isUploading = isUploading,
                config = config,
                onPrintSuccess = {
                    updateConfig(config.copy(totalPrints = config.totalPrints + 1))
                },
                onSaveAgain = {
                    finalStripBitmap?.let { bmp ->
                        scope.launch {
                            val uri = ImageUtils.saveToGallery(context, bmp)
                            savedUri = uri
                            Toast.makeText(
                                context,
                                if (uri != null) "Disimpan ke Galeri HP!" else "Gagal menyimpan",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onShare = {
                    val uri = savedUri
                    if (uri != null) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Bagikan Foto"))
                    } else {
                        Toast.makeText(context, "Foto belum tersimpan", Toast.LENGTH_SHORT).show()
                    }
                },
                onCopyUrl = {
                    cloudUrl?.let { url ->
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Vnotebooth", url))
                        Toast.makeText(context, "Link disalin!", Toast.LENGTH_SHORT).show()
                    }
                },
                onDone = {
                    updateConfig(config.copy(totalSessions = config.totalSessions + 1))
                    screen = AppScreen.HOME
                }
            )

            AppScreen.GALLERY -> GalleryScreen(onBack = { screen = AppScreen.HOME })

            AppScreen.SETTINGS -> SettingsScreen(
                config = config,
                onSave = { updated ->
                    updateConfig(updated)
                    Toast.makeText(context, "Pengaturan disimpan!", Toast.LENGTH_SHORT).show()
                },
                onResetStats = {
                    updateConfig(config.copy(totalPhotosTaken = 0, totalPrints = 0, totalSessions = 0))
                    Toast.makeText(context, "Statistik direset!", Toast.LENGTH_SHORT).show()
                },
                onBack = { screen = AppScreen.HOME }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    onStart: () -> Unit,
    onCreateFrame: () -> Unit,
    onGallery: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "VNOTEBOOTH",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 38.sp,
            color = VintageInk,
            letterSpacing = 2.sp
        )
        Text(
            text = "NATIVE ANDROID v1.2",
            color = VintageRust,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 3.sp
        )
        Spacer(modifier = Modifier.height(34.dp))
        Column(
            modifier = Modifier.fillMaxWidth(0.86f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BrutalButton(text = "Mulai Foto", bgColor = VintageGold, onClick = onStart)
            BrutalButton(text = "Buat Frame Kustom", bgColor = VintageSurface, onClick = onCreateFrame)
            BrutalButton(text = "Galeri HP", bgColor = VintageSurface, onClick = onGallery)
            BrutalButton(text = "Pengaturan", bgColor = VintageSurface, onClick = onSettings)
        }
    }
}

@Composable
private fun LayoutSelectScreen(
    frames: List<FrameTemplate>,
    selectedFrame: FrameTemplate,
    onSelect: (FrameTemplate) -> Unit,
    onDelete: (FrameTemplate) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "PILIH STRIP LAYOUT",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(frames, key = { it.id }) { frame ->
                val isSelected = frame.id == selectedFrame.id
                val bgCol = parseColorSafe(frame.frameColorHex, VintageInk)
                val accentCol = parseColorSafe(frame.accentColorHex, VintageGold)

                BrutalCard(
                    modifier = Modifier.clickable { onSelect(frame) },
                    bgColor = if (isSelected) Color(0xFFFFF6DC) else VintageSurface,
                    borderWidth = if (isSelected) 4.dp else 3.dp,
                    shadowOffset = 4.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .background(bgCol)
                                .border(2.dp, accentCol)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (frame.ratio == StripRatio.RATIO_2X6) {
                                Column(
                                    modifier = Modifier.width(54.dp).fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    repeat(frame.slotCount) {
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(VintageBg))
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val rows = if (frame.slotCount <= 2) frame.slotCount else 2
                                    val cols = if (frame.slotCount <= 2) 1 else 2
                                    repeat(rows) {
                                        Row(
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            repeat(cols) {
                                                Box(modifier = Modifier.weight(1f).fillMaxSize().background(VintageBg))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = frame.name,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = if (isSelected) VintageRust else VintageInk,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = "${frame.ratio.label} • ${frame.slotCount} Foto",
                            fontSize = 10.sp,
                            color = VintageMuted,
                            textAlign = TextAlign.Center
                        )
                        if (frame.isCustom) {
                            BrutalButton(
                                text = "Hapus",
                                bgColor = VintageRust,
                                textColor = VintageSurface,
                                onClick = { onDelete(frame) }
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Kembali", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onBack)
            BrutalButton(text = "Lanjut", bgColor = VintageGold, modifier = Modifier.weight(1f), onClick = onNext)
        }
    }
}

@Composable
private fun FrameCreatorScreen(
    onSave: (FrameTemplate) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("Frame Event") }
    var ratio by remember { mutableStateOf(StripRatio.RATIO_2X6) }
    var slotCount by remember { mutableIntStateOf(4) }
    var footerText by remember { mutableStateOf("VNOTEBOOTH") }
    var selectedBgHex by remember { mutableStateOf("#211A14") }
    var overlayUri by remember { mutableStateOf<Uri?>(null) }

    val colorChoices = listOf("#211A14", "#F8F0DC", "#B85C38", "#5C6F4F", "#1D3557", "#D29A2E")

    val pngPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        overlayUri = uri
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "BUAT FRAME KUSTOM",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Frame") },
                    singleLine = true,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = footerText,
                    onValueChange = { footerText = it },
                    label = { Text("Teks Bawah (Footer)") },
                    singleLine = true,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Rasio Cetak", fontWeight = FontWeight.Black, color = VintageInk)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StripRatio.entries.forEach { r ->
                        val active = ratio == r
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (active) VintageGold else VintageBg)
                                .border(3.dp, VintageInk)
                                .clickable { ratio = r }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(r.label, fontWeight = FontWeight.Black, color = VintageInk, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Jumlah Foto", fontWeight = FontWeight.Black, color = VintageInk)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { cnt ->
                        val active = slotCount == cnt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (active) VintageGold else VintageBg)
                                .border(3.dp, VintageInk)
                                .clickable { slotCount = cnt }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$cnt Foto", fontWeight = FontWeight.Black, color = VintageInk, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Warna Dasar Frame", fontWeight = FontWeight.Black, color = VintageInk)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorChoices.forEach { hex ->
                        val active = selectedBgHex == hex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .background(parseColorSafe(hex))
                                .border(if (active) 4.dp else 2.dp, if (active) VintageGold else VintageInk)
                                .clickable { selectedBgHex = hex }
                        )
                    }
                }
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bingkai PNG Transparan (Opsional)", fontWeight = FontWeight.Black, color = VintageInk)
                Text(
                    text = if (overlayUri != null) "PNG dipilih ✓" else "Belum ada PNG dipilih",
                    fontSize = 12.sp,
                    color = VintageMuted
                )
                BrutalButton(
                    text = if (overlayUri != null) "Ganti PNG" else "Pilih File PNG",
                    bgColor = VintageBg,
                    onClick = { pngPicker.launch("image/png") }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Batal", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onBack)
            BrutalButton(
                text = "Simpan Frame",
                bgColor = VintageGold,
                modifier = Modifier.weight(1.3f),
                onClick = {
                    val frameId = "custom-${System.currentTimeMillis()}"
                    val savedPath = overlayUri?.let { ImageUtils.copyUriToInternalPng(context, it, frameId) }
                    onSave(
                        FrameTemplate(
                            id = frameId,
                            name = name.trim().ifEmpty { "Custom Frame" },
                            ratio = ratio,
                            slotCount = slotCount,
                            frameColorHex = selectedBgHex,
                            accentColorHex = "#D29A2E",
                            footerText = footerText.trim(),
                            overlayPngPath = savedPath,
                            isCustom = true
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun CaptureScreen(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    frame: FrameTemplate,
    config: BoothConfig,
    photos: List<Bitmap>,
    retakeSlot: Int?,
    onPhotoTaken: (Bitmap, Int) -> Unit,
    onSessionComplete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var useFrontCamera by remember { mutableStateOf(true) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var showFlash by remember { mutableStateOf(false) }
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }

    DisposableEffect(Unit) {
        onDispose { toneGen.release() }
    }

    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Izin kamera diperlukan untuk memotret.", color = VintageInk, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))
            BrutalButton(text = "Izinkan Kamera", bgColor = VintageGold, onClick = onRequestPermission)
            Spacer(modifier = Modifier.height(12.dp))
            BrutalButton(text = "Kembali", bgColor = VintageSurface, onClick = onBack)
        }
        return
    }

    fun takeOneShot(slotIndex: Int, onDone: () -> Unit) {
        val capture = imageCapture ?: return
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bmp = ImageUtils.imageProxyToBitmap(
                        image = image,
                        mirrorHorizontal = useFrontCamera && config.mirrorFrontCamera
                    )
                    image.close()
                    if (config.flashEnabled) showFlash = true
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
                    onPhotoTaken(bmp, slotIndex)
                    scope.launch {
                        delay(250)
                        showFlash = false
                        onDone()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(context, "Gagal memotret: ${exception.message}", Toast.LENGTH_SHORT).show()
                    isRunning = false
                }
            }
        )
    }

    fun startSequence() {
        if (isRunning) return
        isRunning = true
        scope.launch {
            if (retakeSlot != null) {
                for (s in config.countdownSeconds downTo 1) {
                    countdown = s
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
                    delay(1000)
                }
                countdown = 0
                takeOneShot(retakeSlot) { isRunning = false }
            } else {
                for (idx in photos.size until frame.slotCount) {
                    for (s in config.countdownSeconds downTo 1) {
                        countdown = s
                        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
                        delay(1000)
                    }
                    countdown = 0
                    var finished = false
                    takeOneShot(idx) { finished = true }
                    while (!finished) delay(80)
                    if (idx < frame.slotCount - 1) delay(700)
                }
                isRunning = false
                onSessionComplete()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(4.dp, VintageInk)
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } },
                update = { previewView ->
                    val providerFuture = ProcessCameraProvider.getInstance(context)
                    providerFuture.addListener({
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        try {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                            imageCapture = capture
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(context))
                }
            )

            if (countdown > 0) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                    Text(countdown.toString(), fontSize = 96.sp, fontWeight = FontWeight.Black, color = VintageGold)
                }
            }
            if (showFlash) {
                Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.85f)))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(frame.slotCount) { idx ->
                val bmp = photos.getOrNull(idx)
                val highlight = (retakeSlot == idx) || (retakeSlot == null && idx == photos.size)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .border(if (highlight) 3.dp else 2.dp, if (highlight) VintageRust else VintageInk)
                        .background(Color(0xFFD9C8A7)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "Foto ${idx + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text("${idx + 1}", fontWeight = FontWeight.Black, color = VintageInk)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrutalButton(text = "Kembali", bgColor = VintageSurface, modifier = Modifier.weight(1f), enabled = !isRunning, onClick = onBack)
            BrutalButton(text = "Balik", bgColor = VintageSurface, modifier = Modifier.weight(0.9f), enabled = !isRunning, onClick = { useFrontCamera = !useFrontCamera })
            BrutalButton(text = if (isRunning) "Jalan..." else if (retakeSlot != null) "Retake" else "Mulai", bgColor = VintageGold, modifier = Modifier.weight(1.3f), enabled = !isRunning, onClick = { startSequence() })
        }
    }
}

@Composable
private fun ReviewScreen(
    photos: List<Bitmap>,
    onRetake: (Int) -> Unit,
    onBack: () -> Unit,
    onNextToEditor: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "REVIEW & RETAKE",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(photos.size) { idx ->
                Box(
                    modifier = Modifier
                        .aspectRatio(4f / 3f)
                        .border(3.dp, VintageInk)
                        .clickable { onRetake(idx) }
                ) {
                    Image(bitmap = photos[idx].asImageBitmap(), contentDescription = "Foto ${idx + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(modifier = Modifier.align(Alignment.BottomEnd).background(VintageInk).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text("RETAKE #${idx + 1}", color = VintageGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Kembali", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onBack)
            BrutalButton(text = "Edit Strip", bgColor = VintageGold, modifier = Modifier.weight(1.3f), onClick = onNextToEditor)
        }
    }
}

@Composable
private fun EditorScreen(
    frame: FrameTemplate,
    photos: List<Bitmap>,
    transforms: List<SlotTransform>,
    onTransformChange: (Int, SlotTransform) -> Unit,
    onApplyFilterAll: (PhotoFilter) -> Unit,
    onBack: () -> Unit,
    onGenerate: () -> Unit
) {
    var activeSlot by remember { mutableIntStateOf(0) }
    val currentTransform = transforms.getOrElse(activeSlot) { SlotTransform() }
    val previewBitmap = remember(frame, photos.size, transforms.toList()) {
        ImageUtils.renderStrip(frame, photos, transforms, previewScale = 0.25f)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "EDITOR STRIP",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            color = VintageInk,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFD9C8A7))
                .border(3.dp, VintageInk)
                .pointerInput(activeSlot) {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        val cur = transforms.getOrElse(activeSlot) { SlotTransform() }
                        val nextScale = (cur.scale * zoom).coerceIn(0.6f, 4.0f)
                        val nextRot = (cur.rotation + rotation) % 360f
                        val nextX = (cur.offsetX + pan.x / size.width.toFloat() * 1.8f).coerceIn(-0.9f, 0.9f)
                        val nextY = (cur.offsetY + pan.y / size.height.toFloat() * 1.8f).coerceIn(-0.9f, 0.9f)
                        onTransformChange(activeSlot, cur.copy(scale = nextScale, rotation = nextRot, offsetX = nextX, offsetY = nextY))
                    }
                }
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(bitmap = previewBitmap.asImageBitmap(), contentDescription = "Preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(photos.size) { idx ->
                val selected = idx == activeSlot
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (selected) VintageGold else VintageSurface)
                        .border(3.dp, if (selected) VintageRust else VintageInk)
                        .clickable { activeSlot = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("SLOT ${idx + 1}", fontWeight = FontWeight.Black, fontSize = 11.sp, color = VintageInk)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrutalButton(text = "Zoom +", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = {
                val cur = transforms.getOrElse(activeSlot) { SlotTransform() }
                onTransformChange(activeSlot, cur.copy(scale = (cur.scale + 0.15f).coerceAtMost(4f)))
            })
            BrutalButton(text = "Zoom -", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = {
                val cur = transforms.getOrElse(activeSlot) { SlotTransform() }
                onTransformChange(activeSlot, cur.copy(scale = (cur.scale - 0.15f).coerceAtLeast(0.6f)))
            })
            BrutalButton(text = "180°", bgColor = VintageSurface, modifier = Modifier.weight(0.9f), onClick = {
                val cur = transforms.getOrElse(activeSlot) { SlotTransform() }
                onTransformChange(activeSlot, cur.copy(rotation = (cur.rotation + 180f) % 360f))
            })
            BrutalButton(text = "Reset", bgColor = VintageSurface, modifier = Modifier.weight(0.9f), onClick = {
                onTransformChange(activeSlot, SlotTransform(filter = currentTransform.filter))
            })
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhotoFilter.entries.forEach { filter ->
                val active = filter == currentTransform.filter
                Box(
                    modifier = Modifier
                        .background(if (active) VintageGold else VintageSurface)
                        .border(3.dp, if (active) VintageRust else VintageInk)
                        .clickable {
                            val cur = transforms.getOrElse(activeSlot) { SlotTransform() }
                            onTransformChange(activeSlot, cur.copy(filter = filter))
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(filter.label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black, color = VintageInk)
                }
            }
            Box(
                modifier = Modifier
                    .background(VintageInk)
                    .border(3.dp, VintageGold)
                    .clickable { onApplyFilterAll(currentTransform.filter) }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text("PAKAI SEMUA", fontSize = 11.sp, fontWeight = FontWeight.Black, color = VintageGold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Kembali", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onBack)
            BrutalButton(text = "Render Hasil", bgColor = VintageGold, modifier = Modifier.weight(1.4f), onClick = onGenerate)
        }
    }
}

@Composable
private fun ResultScreen(
    stripBitmap: Bitmap?,
    savedUri: Uri?,
    cloudUrl: String?,
    qrBitmap: Bitmap?,
    isUploading: Boolean,
    config: BoothConfig,
    onPrintSuccess: () -> Unit,
    onSaveAgain: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoRemaining by remember { mutableIntStateOf(config.autoHomeSeconds) }

    var showPrinterDialog by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var printStatus by remember { mutableStateOf<String?>(null) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants.values.all { it }
        if (ok) {
            pairedDevices = ThermalPrinter.getPairedDevices(context)
            showPrinterDialog = true
        } else {
            Toast.makeText(context, "Izin Bluetooth ditolak", Toast.LENGTH_SHORT).show()
        }
    }

    fun openPrinterPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needConnect = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            if (needConnect) {
                btPermissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                return
            }
        }
        pairedDevices = ThermalPrinter.getPairedDevices(context)
        showPrinterDialog = true
    }

    LaunchedEffect(config.autoHomeEnabled, config.autoHomeSeconds, showPrinterDialog, printStatus) {
        if (config.autoHomeEnabled && !showPrinterDialog && printStatus == null) {
            autoRemaining = config.autoHomeSeconds
            while (autoRemaining > 0) {
                delay(1000)
                autoRemaining--
            }
            onDone()
        }
    }

    if (showPrinterDialog) {
        AlertDialog(
            onDismissRequest = { if (printStatus == null) showPrinterDialog = false },
            containerColor = VintageSurface,
            shape = RectangleShape,
            title = {
                Text("PRINTER THERMAL BT", fontWeight = FontWeight.Black, color = VintageInk, fontFamily = FontFamily.Serif)
            },
            text = {
                if (printStatus != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VintageRust, strokeWidth = 3.dp)
                        Text(printStatus ?: "", color = VintageInk, fontWeight = FontWeight.Bold)
                    }
                } else if (pairedDevices.isEmpty()) {
                    Text(
                        "Belum ada printer Bluetooth yang di-pair. Nyalakan Bluetooth & pair printer thermal di Pengaturan HP terlebih dahulu.",
                        color = VintageMuted,
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairedDevices.forEach { dev ->
                            val label = try { dev.name ?: dev.address } catch (_: SecurityException) { dev.address }
                            BrutalButton(
                                text = label,
                                bgColor = VintageBg,
                                onClick = {
                                    val bmp = stripBitmap ?: return@BrutalButton
                                    scope.launch {
                                        val res = ThermalPrinter.printBitmap(
                                            device = dev,
                                            source = bmp,
                                            useDither = config.thermalDither,
                                            threshold = config.thermalThreshold,
                                            contrast = config.thermalContrast,
                                            onProgress = { msg -> printStatus = msg }
                                        )
                                        printStatus = null
                                        showPrinterDialog = false
                                        res.onSuccess {
                                            onPrintSuccess()
                                            Toast.makeText(context, "Cetak thermal berhasil!", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, "Gagal cetak: ${err.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (printStatus == null) {
                    BrutalButton(text = "Tutup", bgColor = VintageGold, modifier = Modifier.width(120.dp), onClick = { showPrinterDialog = false })
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "HASIL PHOTOBOOTH",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk
        )

        if (stripBitmap != null) {
            Image(
                bitmap = stripBitmap.asImageBitmap(),
                contentDescription = "Hasil Strip",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .border(4.dp, VintageInk)
                    .background(VintageInk)
            )
        }

        if (isUploading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VintageRust, strokeWidth = 3.dp)
                Text("Mengunggah ke Cloudinary...", color = VintageInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        } else if (qrBitmap != null && cloudUrl != null) {
            BrutalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "QR", modifier = Modifier.size(88.dp).border(2.dp, VintageInk))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Text("AMBIL DIGITAL", fontWeight = FontWeight.Black, fontSize = 13.sp, color = VintageInk)
                        Text("Scan QR untuk unduh ke HP tamu.", fontSize = 11.sp, color = VintageMuted)
                        BrutalButton(text = "Salin Link", bgColor = VintageGold, onClick = onCopyUrl)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrutalButton(text = if (savedUri != null) "Simpan Ulang" else "Simpan HP", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onSaveAgain)
            BrutalButton(text = "Bagikan", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onShare)
        }

        BrutalButton(text = "Cetak Thermal Bluetooth", bgColor = VintageRust, textColor = VintageSurface, onClick = { openPrinterPicker() })
        BrutalButton(text = if (config.autoHomeEnabled) "Selesai (${autoRemaining}s)" else "Selesai & Kembali", bgColor = VintageGold, onClick = onDone)
    }
}

@Composable
private fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    fun refresh() {
        scope.launch { uris = ImageUtils.loadSavedGalleryUris(context) }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "GALERI VNOTEBOOTH",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        if (uris.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Belum ada foto tersimpan di Pictures/Vnotebooth.", color = VintageMuted, textAlign = TextAlign.Center)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uris, key = { it.toString() }) { uri ->
                    var thumb by remember(uri) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(uri) { thumb = ImageUtils.loadThumbnail(context, uri, 360) }
                    BrutalCard(shadowOffset = 3.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .background(Color(0xFFD9C8A7))
                                    .border(2.dp, VintageInk)
                                    .clickable {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, "image/jpeg")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(bitmap = thumb!!.asImageBitmap(), contentDescription = "Thumb", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VintageRust, strokeWidth = 2.dp)
                                }
                            }
                            BrutalButton(text = "Hapus", bgColor = VintageRust, textColor = VintageSurface, onClick = {
                                scope.launch {
                                    ImageUtils.deleteFromGallery(context, uri)
                                    refresh()
                                }
                            })
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Refresh", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = { refresh() })
            BrutalButton(text = "Kembali", bgColor = VintageGold, modifier = Modifier.weight(1f), onClick = onBack)
        }
    }
}

@Composable
private fun SettingsScreen(
    config: BoothConfig,
    onSave: (BoothConfig) -> Unit,
    onResetStats: () -> Unit,
    onBack: () -> Unit
) {
    var countdown by remember { mutableIntStateOf(config.countdownSeconds) }
    var flash by remember { mutableStateOf(config.flashEnabled) }
    var mirror by remember { mutableStateOf(config.mirrorFrontCamera) }
    var autoUpload by remember { mutableStateOf(config.autoUploadCloud) }
    var autoQr by remember { mutableStateOf(config.autoShowQr) }
    var autoHome by remember { mutableStateOf(config.autoHomeEnabled) }
    var autoHomeSec by remember { mutableIntStateOf(config.autoHomeSeconds) }
    var pinEnabled by remember { mutableStateOf(config.adminPinEnabled) }
    var pinValue by remember { mutableStateOf(config.adminPin) }
    var thermalDither by remember { mutableStateOf(config.thermalDither) }
    var thermalThreshold by remember { mutableIntStateOf(config.thermalThreshold) }
    var thermalContrast by remember { mutableIntStateOf(config.thermalContrast) }
    var cloudName by remember { mutableStateOf(config.cloudinaryCloudName) }
    var cloudPreset by remember { mutableStateOf(config.cloudinaryPreset) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "PENGATURAN",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            color = VintageInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Statistik Pemakaian", fontWeight = FontWeight.Black, color = VintageInk)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${config.totalPhotosTaken}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = VintageRust)
                        Text("Foto", fontSize = 11.sp, color = VintageMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${config.totalPrints}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = VintageRust)
                        Text("Cetak", fontSize = 11.sp, color = VintageMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${config.totalSessions}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = VintageRust)
                        Text("Sesi", fontSize = 11.sp, color = VintageMuted)
                    }
                }
                BrutalButton(text = "Reset Statistik", bgColor = VintageBg, onClick = onResetStats)
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Countdown Foto", fontWeight = FontWeight.Black, color = VintageInk)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { sec ->
                        val active = countdown == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (active) VintageGold else VintageBg)
                                .border(3.dp, VintageInk)
                                .clickable { countdown = sec }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${sec}s", fontWeight = FontWeight.Black, color = VintageInk)
                        }
                    }
                }
            }
        }

        SettingToggleRow("Efek Flash Layar", flash) { flash = it }
        SettingToggleRow("Mirror Kamera Depan", mirror) { mirror = it }
        SettingToggleRow("Auto Upload Cloudinary", autoUpload) { autoUpload = it }
        SettingToggleRow("Tampilkan QR Otomatis", autoQr) { autoQr = it }
        SettingToggleRow("Auto Kembali ke Home", autoHome) { autoHome = it }

        if (autoHome) {
            BrutalCard(shadowOffset = 4.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Waktu Tunggu Result", fontWeight = FontWeight.Bold, color = VintageInk, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 15, 20, 30, 60).forEach { sec ->
                            val active = autoHomeSec == sec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (active) VintageGold else VintageBg)
                                    .border(2.dp, VintageInk)
                                    .clickable { autoHomeSec = sec }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${sec}s", fontWeight = FontWeight.Black, fontSize = 11.sp, color = VintageInk)
                            }
                        }
                    }
                }
            }
        }

        // Thermal printer settings
        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Printer Thermal Bluetooth", fontWeight = FontWeight.Black, color = VintageInk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mode Dithering (Halftone)", fontSize = 13.sp, color = VintageInk, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = thermalDither,
                        onCheckedChange = { thermalDither = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = VintageSurface, checkedTrackColor = VintageRust)
                    )
                }
                if (!thermalDither) {
                    Text("Threshold: $thermalThreshold", fontSize = 12.sp, color = VintageMuted)
                    Slider(value = thermalThreshold.toFloat(), onValueChange = { thermalThreshold = it.toInt() }, valueRange = 60f..220f)
                }
                Text("Kontras Cetak: $thermalContrast", fontSize = 12.sp, color = VintageMuted)
                Slider(value = thermalContrast.toFloat(), onValueChange = { thermalContrast = it.toInt() }, valueRange = -40f..80f)
            }
        }

        SettingToggleRow("Kunci Pengaturan dgn PIN", pinEnabled) { pinEnabled = it }
        if (pinEnabled) {
            BrutalCard(shadowOffset = 4.dp) {
                OutlinedTextField(
                    value = pinValue,
                    onValueChange = { pinValue = it.filter { ch -> !ch.isWhitespace() }.take(8) },
                    label = { Text("PIN Admin (maks 8 karakter)") },
                    singleLine = true,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        BrutalCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cloudinary", fontWeight = FontWeight.Black, color = VintageInk)
                OutlinedTextField(value = cloudName, onValueChange = { cloudName = it }, label = { Text("Cloud Name") }, singleLine = true, shape = RectangleShape, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cloudPreset, onValueChange = { cloudPreset = it }, label = { Text("Upload Preset") }, singleLine = true, shape = RectangleShape, modifier = Modifier.fillMaxWidth())
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrutalButton(text = "Kembali", bgColor = VintageSurface, modifier = Modifier.weight(1f), onClick = onBack)
            BrutalButton(
                text = "Simpan",
                bgColor = VintageGold,
                modifier = Modifier.weight(1f),
                onClick = {
                    onSave(
                        config.copy(
                            countdownSeconds = countdown,
                            flashEnabled = flash,
                            mirrorFrontCamera = mirror,
                            autoUploadCloud = autoUpload,
                            autoShowQr = autoQr,
                            autoHomeEnabled = autoHome,
                            autoHomeSeconds = autoHomeSec,
                            adminPinEnabled = pinEnabled,
                            adminPin = pinValue.ifEmpty { "1234" },
                            thermalDither = thermalDither,
                            thermalThreshold = thermalThreshold,
                            thermalContrast = thermalContrast,
                            cloudinaryCloudName = cloudName,
                            cloudinaryPreset = cloudPreset
                        )
                    )
                    onBack()
                }
            )
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    BrutalCard(shadowOffset = 4.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontWeight = FontWeight.Bold, color = VintageInk, fontSize = 14.sp)
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VintageSurface,
                    checkedTrackColor = VintageRust,
                    uncheckedThumbColor = VintageInk,
                    uncheckedTrackColor = VintageBg
                )
            )
        }
    }
}
