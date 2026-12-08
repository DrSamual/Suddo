package com.example.ui.scanner

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.util.Size as AndroidSize
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.TealBright
import com.example.ui.viewmodel.AppLanguage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private const val TAG = "CameraScannerView"

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScannerView(
    language: AppLanguage,
    isAuthenticityMode: Boolean = false,
    onBarcodeDetected: (String) -> Unit,
    onPhotoCaptured: (Bitmap) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = language == AppLanguage.BANGLA
    val cameraPermissionState = rememberPermissionState(permission = Manifest.permission.CAMERA)

    BackHandler { onClose() }

    if (cameraPermissionState.status.isGranted) {
        CameraScannerContent(
            language = language,
            isAuthenticityMode = isAuthenticityMode,
            onBarcodeDetected = onBarcodeDetected,
            onPhotoCaptured = onPhotoCaptured,
            onClose = onClose,
            modifier = modifier
        )
    } else {
        CameraPermissionRequest(
            isBn = isBn,
            onRequestPermission = { cameraPermissionState.launchPermissionRequest() },
            onClose = onClose,
            modifier = modifier
        )
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun CameraScannerContent(
    language: AppLanguage,
    isAuthenticityMode: Boolean,
    onBarcodeDetected: (String) -> Unit,
    onPhotoCaptured: (Bitmap) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val isBn = language == AppLanguage.BANGLA

    var isTorchOn by remember { mutableStateOf(false) }
    var isZoomedIn by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var hasDetected by remember { mutableStateOf(false) }

    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "laser")
    val laserY by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserY"
    )

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
                previewViewRef = previewView

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                val executor = ContextCompat.getMainExecutor(ctx)

                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                AndroidSize(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null && !hasDetected && !isAuthenticityMode) {
                            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            scanner.process(image)
                                .addOnSuccessListener { barcodes ->
                                    val barcode = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (!barcode.isNullOrBlank() && !hasDetected) {
                                        hasDetected = true
                                        onBarcodeDetected(barcode)
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }

                    try {
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageAnalysis
                        )
                        cameraControl = camera.cameraControl

                        // Tap-to-focus for tiny curved barcodes (like lip balm tubes)
                        previewView.setOnTouchListener { _, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                camera.cameraControl.startFocusAndMetering(action)
                            }
                            true
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Use case binding failed", e)
                    }
                }, executor)

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Corner-bracket Reticle + Glowing Laser Sweep
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(270.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val cornerLen = 36.dp.toPx()
                val w = size.width
                val h = size.height

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.2f),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                val bracketColor = TealBright
                drawLine(bracketColor, Offset(0f, cornerLen), Offset(0f, 0f), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(0f, 0f), Offset(cornerLen, 0f), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(w - cornerLen, 0f), Offset(w, 0f), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(w, 0f), Offset(w, cornerLen), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(0f, h - cornerLen), Offset(0f, h), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(0f, h), Offset(cornerLen, h), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(w - cornerLen, h), Offset(w, h), stroke, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(w, h), Offset(w, h - cornerLen), stroke, cap = StrokeCap.Round)

                val yPos = h * laserY
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, TealBright.copy(alpha = 0.35f), Color.Transparent),
                        startY = yPos - 24f,
                        endY = yPos + 24f
                    ),
                    topLeft = Offset(12f, yPos - 24f),
                    size = Size(w - 24f, 48f)
                )
                drawLine(
                    color = TealBright,
                    start = Offset(16f, yPos),
                    end = Offset(w - 16f, yPos),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Top Safe-Area Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilledIconButton(
                onClick = onClose,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("close_camera_scanner")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = if (isBn) "বন্ধ করুন" else "Close"
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = TealBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isAuthenticityMode && isBn -> "নকল-আসল যাচাই"
                            isAuthenticityMode -> "Authenticity Cam"
                            isBn -> "শুদ্ধ স্ক্যানার"
                            else -> "Shuddho Scanner"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledIconButton(
                    onClick = {
                        isZoomedIn = !isZoomedIn
                        cameraControl?.setZoomRatio(if (isZoomedIn) 2.0f else 1.0f)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isZoomedIn) TealBright else Color.Black.copy(alpha = 0.55f),
                        contentColor = if (isZoomedIn) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_zoom")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = if (isBn) "জুম ২x" else "2x Zoom"
                    )
                }

                FilledIconButton(
                    onClick = {
                        isTorchOn = !isTorchOn
                        cameraControl?.enableTorch(isTorchOn)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isTorchOn) TealBright else Color.Black.copy(alpha = 0.55f),
                        contentColor = if (isTorchOn) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_torch")
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (isBn) "ফ্ল্যাশলাইট" else "Torch"
                    )
                }
            }
        }

        // Bottom Controls: Instruction + Snap Photo with AI Vision button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Text(
                    text = when {
                        isAuthenticityMode && isBn -> "প্যাকেটের সিল, মেয়াদ ও বানান ফ্রেমে ধরে নিচে ক্লিক করুন"
                        isAuthenticityMode -> "Frame seal, logo spelling & expiry date, then capture below"
                        isBn -> "বারকোড ফ্রেমে ধরুন (ট্যাপ করে ফোকাস করুন) অথবা নিচে ছবি তুলুন"
                        else -> "Align barcode in frame (tap to focus) or capture label photo"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val frame = previewViewRef?.bitmap
                    if (frame != null && !hasDetected) {
                        hasDetected = true
                        onPhotoCaptured(frame)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealBright,
                    contentColor = EmeraldDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("capture_photo_ai_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isAuthenticityMode && isBn -> "ছবি তুলে আসল-নকল যাচাই করুন"
                        isAuthenticityMode -> "Capture Packaging to Verify Authenticity"
                        isBn -> "বারকোড কাজ না করলে ছবি তুলে AI দিয়ে চিনুন"
                        else -> "Capture Photo to Identify with AI"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionRequest(
    isBn: Boolean,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (isBn) "ক্যামেরা অনুমতির প্রয়োজন" else "Camera Access Needed",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isBn) "পণ্যের বারকোড স্ক্যান করতে বা ছবি তুলে AI দিয়ে যাচাই করতে ক্যামেরা অনুমতি দিন।" else "Grant camera access to scan barcodes or capture product photos for AI recognition.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_camera_permission_button")
            ) {
                Text(if (isBn) "অনুমতি দিন" else "Allow Camera")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("cancel_camera_permission_button")
            ) {
                Text(if (isBn) "ফিরে যান" else "Go Back")
            }
        }
    }
}
