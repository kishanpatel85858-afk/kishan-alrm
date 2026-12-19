package com.example.ui.screens.missions

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.rememberAsyncImagePainter
import com.example.missions.PhotoMatcher
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PhotoVerificationScreen(
    isSetupMode: Boolean,
    referencePhotoPath: String = "",
    referenceSignature: String = "",
    referenceLabels: List<String> = emptyList(),
    onReferenceCaptured: (path: String, signature: String, labels: List<String>) -> Unit,
    onMissionCompleted: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val ext = LocalExtendedColors.current

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var feedback by remember {
        mutableStateOf(
            if (isSetupMode) "Frame an object or room area (e.g. bathroom sink, coffee maker)"
            else "Take a matching photo of your saved spot to verify"
        )
    }
    var lastSimilarity by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                    boundCamera?.cameraControl?.enableTorch(false)
                }
            } catch (_: Exception) {
            }
        }
    }

    CosmicBackground {
        CameraPermissionGate(
            rationale = "Camera permission is required to capture and verify your target photo."
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        imageCapture = capture

                        val future = ProcessCameraProvider.getInstance(ctx)
                        future.addListener({
                            val provider = future.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            try {
                                provider.unbindAll()
                                val camera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                                boundCamera = camera
                                if (camera.cameraInfo.hasFlashUnit()) {
                                    camera.cameraControl.enableTorch(torchEnabled)
                                }
                            } catch (_: Exception) {
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("photo_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                    tint = ext.accentSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = if (isSetupMode) "Save Reference Photo" else "Verify Target Photo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                                    boundCamera?.cameraControl?.enableTorch(next)
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (torchEnabled) ext.warning.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.6f),
                                contentColor = if (torchEnabled) Color.Black else Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("photo_flash_btn")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = if (torchEnabled) "Turn flashlight off" else "Turn flashlight on"
                            )
                        }

                        // Reference Thumbnail during alarm
                        if (!isSetupMode && referencePhotoPath.isNotBlank() && File(referencePhotoPath).exists()) {
                            Image(
                                painter = rememberAsyncImagePainter(File(referencePhotoPath)),
                                contentDescription = "Reference target photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(20.dp),
                    highlightBorder = true
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (!isSetupMode && lastSimilarity > 0) {
                            LinearProgressIndicator(
                                progress = { lastSimilarity / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (lastSimilarity >= 62) ext.success else ext.accentSecondary
                            )
                        }
                        GradientButton(
                            text = when {
                                isProcessing -> "Analyzing Scene..."
                                isSetupMode -> "Capture Reference Photo"
                                else -> "Capture & Verify Match"
                            },
                            icon = Icons.Rounded.CameraAlt,
                            enabled = !isProcessing,
                            tag = "capture_photo_mission_btn",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val capture = imageCapture ?: return@GradientButton
                                isProcessing = true
                                capture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bmp = imageProxyToBitmap(image)
                                            image.close()
                                            if (bmp == null) {
                                                isProcessing = false
                                                feedback = "Failed to decode camera frame. Try again."
                                                return
                                            }
                                            scope.launch {
                                                val labels = PhotoMatcher.extractLabels(bmp)
                                                if (isSetupMode) {
                                                    val (path, sig) = withContext(Dispatchers.IO) {
                                                        val savedPath = PhotoMatcher.saveReferencePhoto(context, bmp)
                                                        val computedSig = PhotoMatcher.computeSignature(bmp)
                                                        savedPath to computedSig
                                                    }
                                                    bmp.recycle()
                                                    isProcessing = false
                                                    onReferenceCaptured(path, sig, labels)
                                                } else {
                                                    val result = withContext(Dispatchers.Default) {
                                                        PhotoMatcher.compareSignatures(
                                                            referenceSig = referenceSignature,
                                                            candidateBitmap = bmp,
                                                            referenceLabels = referenceLabels,
                                                            candidateLabels = labels
                                                        )
                                                    }
                                                    bmp.recycle()
                                                    lastSimilarity = result.similarityPercent
                                                    feedback = result.detail
                                                    isProcessing = false
                                                    if (result.passed) {
                                                        onMissionCompleted()
                                                    }
                                                }
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            isProcessing = false
                                            feedback = "Capture error: ${exception.localizedMessage ?: "Retry"}"
                                        }
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
