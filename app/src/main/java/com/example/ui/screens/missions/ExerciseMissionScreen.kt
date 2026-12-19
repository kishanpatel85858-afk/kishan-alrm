package com.example.ui.screens.missions

import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.missions.CameraWorkoutAnalyzer
import com.example.missions.CameraWorkoutType
import com.example.missions.PushupRepetitionCounter
import com.example.missions.RunningPoseCounter
import com.example.missions.SapataRepetitionCounter
import com.example.missions.SquatRepetitionCounter
import com.example.missions.WorkoutTrackingState
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors

private data class PoseSkeletonOverlayData(
    val imageWidth: Int,
    val imageHeight: Int,
    val isMirrored: Boolean,
    val points: List<Pair<Int, Offset>>,
    val bones: List<Pair<Offset, Offset>>
)

@OptIn(ExperimentalGetImage::class)
@Composable
fun ExerciseMissionScreen(
    workoutType: CameraWorkoutType = CameraWorkoutType.SQUAT,
    targetReps: Int,
    onMissionCompleted: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalExtendedColors.current

    var tracking by remember(workoutType) {
        mutableStateOf(WorkoutTrackingState(feedback = workoutType.initialFeedback))
    }
    var skeletonOverlay by remember { mutableStateOf<PoseSkeletonOverlayData?>(null) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var completed by remember { mutableStateOf(false) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val poseCounter: CameraWorkoutAnalyzer = remember(workoutType) {
        when (workoutType) {
            CameraWorkoutType.PUSHUP -> PushupRepetitionCounter()
            CameraWorkoutType.SAPATA -> SapataRepetitionCounter()
            CameraWorkoutType.RUNNING -> RunningPoseCounter()
            CameraWorkoutType.SQUAT -> SquatRepetitionCounter()
        }
    }
    val poseDetector = remember {
        PoseDetection.getClient(
            PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                .build()
        )
    }

    LaunchedEffect(tracking.completedReps) {
        if (tracking.completedReps >= targetReps && !completed) {
            completed = true
            try {
                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                    boundCamera?.cameraControl?.enableTorch(false)
                }
            } catch (_: Exception) {
            }
            onMissionCompleted()
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            try {
                cam.cameraControl.enableTorch(torchEnabled)
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                    boundCamera?.cameraControl?.enableTorch(false)
                }
            } catch (_: Exception) {
            }
            analyzerExecutor.shutdown()
            poseDetector.close()
        }
    }

    fun bindCamera(previewView: PreviewView, front: Boolean) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { ia ->
                    ia.setAnalyzer(analyzerExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null && !completed) {
                            val rotation = imageProxy.imageInfo.rotationDegrees
                            val rotatedW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
                            val rotatedH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
                            val input = InputImage.fromMediaImage(mediaImage, rotation)
                            poseDetector.process(input)
                                .addOnSuccessListener { pose ->
                                    tracking = poseCounter.processPose(pose)
                                    skeletonOverlay = extractSkeletonOverlay(
                                        pose = pose,
                                        width = rotatedW,
                                        height = rotatedH,
                                        isMirrored = front
                                    )
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }
                }

            try {
                provider.unbindAll()
                val selector = if (front && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    analysis
                )
                boundCamera = camera
                val flashAvailable = camera.cameraInfo.hasFlashUnit()
                hasFlashUnit = flashAvailable
                if (flashAvailable) {
                    camera.cameraControl.enableTorch(torchEnabled)
                } else if (torchEnabled) {
                    torchEnabled = false
                }
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(context))
    }

    LaunchedEffect(useFrontCamera, previewViewRef) {
        val pv = previewViewRef ?: return@LaunchedEffect
        bindCamera(pv, useFrontCamera)
    }

    CosmicBackground {
        CameraPermissionGate(
            rationale = "Camera permission is required for ML Kit Pose Detection to verify your ${workoutType.unitLabel.lowercase()}."
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { pv ->
                            previewViewRef = pv
                            bindCamera(pv, useFrontCamera)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Live ML Kit Pose Skeleton Overlay
                val overlay = skeletonOverlay
                if (overlay != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val imgW = overlay.imageWidth.coerceAtLeast(1).toFloat()
                        val imgH = overlay.imageHeight.coerceAtLeast(1).toFloat()
                        val scale = maxOf(size.width / imgW, size.height / imgH)
                        val offsetX = (size.width - imgW * scale) / 2f
                        val offsetY = (size.height - imgH * scale) / 2f

                        fun mapPt(pt: Offset): Offset {
                            val rawX = if (overlay.isMirrored) imgW - pt.x else pt.x
                            return Offset(rawX * scale + offsetX, pt.y * scale + offsetY)
                        }

                        overlay.bones.forEach { (start, end) ->
                            drawLine(
                                color = ext.accentSecondary.copy(alpha = 0.85f),
                                start = mapPt(start),
                                end = mapPt(end),
                                strokeWidth = 6f
                            )
                        }
                        overlay.points.forEach { (_, pt) ->
                            drawCircle(
                                color = ext.accentPrimary,
                                radius = 9f,
                                center = mapPt(pt)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4f,
                                center = mapPt(pt)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "${workoutType.title} (ML Kit)",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillChip(
                            label = tracking.metricBadge,
                            containerColor = if (tracking.bodyVisible) ext.success.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.65f),
                            contentColor = Color.White
                        )
                        IconButton(
                            onClick = {
                                if (useFrontCamera && !hasFlashUnit) {
                                    // Most phones only have LED flash on the back camera: switch & light up automatically
                                    torchEnabled = true
                                    useFrontCamera = false
                                } else {
                                    torchEnabled = !torchEnabled
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (torchEnabled) ext.warning.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.6f),
                                contentColor = if (torchEnabled) Color.Black else Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_flash_btn")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = if (torchEnabled) "Turn flashlight off" else "Turn flashlight on"
                            )
                        }
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.6f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("flip_camera_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "Switch front or back camera"
                            )
                        }
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(20.dp)
                        .testTag("exercise_mission_card"),
                    highlightBorder = true
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${tracking.completedReps} / $targetReps ${workoutType.unitLabel}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            PillChip(
                                label = tracking.phaseLabel,
                                containerColor = ext.accentPrimary.copy(alpha = 0.2f),
                                contentColor = ext.accentPrimary
                            )
                        }
                        LinearProgressIndicator(
                            progress = {
                                (tracking.completedReps.toFloat() / targetReps.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = ext.accentSecondary
                        )
                        Text(
                            text = tracking.feedback,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private val SKELETON_PAIRS = listOf(
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
    PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
    PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
    PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
    PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
    PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE
)

private fun extractSkeletonOverlay(
    pose: Pose,
    width: Int,
    height: Int,
    isMirrored: Boolean
): PoseSkeletonOverlayData? {
    val visible = pose.allPoseLandmarks.filter { it.inFrameLikelihood > 0.45f }
    if (visible.isEmpty()) return null
    val byType = visible.associateBy { it.landmarkType }
    val bones = SKELETON_PAIRS.mapNotNull { (a, b) ->
        val la = byType[a]
        val lb = byType[b]
        if (la != null && lb != null) {
            Offset(la.position.x, la.position.y) to Offset(lb.position.x, lb.position.y)
        } else null
    }
    val pts = visible.map { it.landmarkType to Offset(it.position.x, it.position.y) }
    return PoseSkeletonOverlayData(
        imageWidth = width,
        imageHeight = height,
        isMirrored = isMirrored,
        points = pts,
        bones = bones
    )
}
