package com.example.missions

import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.atan2

enum class CameraWorkoutType(
    val title: String,
    val unitLabel: String,
    val initialFeedback: String
) {
    PUSHUP(
        title = "Push-up Trainer",
        unitLabel = "Push-ups",
        initialFeedback = "Place phone on floor/stand so shoulders & elbows are visible"
    ),
    SAPATA(
        title = "Sapata Trainer",
        unitLabel = "Sapatas",
        initialFeedback = "Step back so full body is visible from standing to sprawl"
    ),
    RUNNING(
        title = "Running Tracker",
        unitLabel = "Strides",
        initialFeedback = "Step back so hips and knees are visible and run in place"
    ),
    SQUAT(
        title = "Squat Trainer",
        unitLabel = "Squats",
        initialFeedback = "Step back so hips and knees are visible"
    )
}

enum class SquatPhase {
    STANDING,
    SQUATTING
}

data class SquatTrackingState(
    val completedSquats: Int = 0,
    val currentKneeAngle: Int = 180,
    val phase: SquatPhase = SquatPhase.STANDING,
    val bodyVisible: Boolean = false,
    val feedback: String = "Step back so hips and knees are visible"
)

data class WorkoutTrackingState(
    val completedReps: Int = 0,
    val metricBadge: String = "--",
    val phaseLabel: String = "READY",
    val bodyVisible: Boolean = false,
    val feedback: String = ""
)

interface CameraWorkoutAnalyzer {
    fun processPose(pose: Pose): WorkoutTrackingState
}

internal fun calculateJointAngle(
    first: PoseLandmark,
    mid: PoseLandmark,
    last: PoseLandmark
): Double {
    val result = Math.toDegrees(
        atan2(
            (last.position.y - mid.position.y).toDouble(),
            (last.position.x - mid.position.x).toDouble()
        ) - atan2(
            (first.position.y - mid.position.y).toDouble(),
            (first.position.x - mid.position.x).toDouble()
        )
    )
    var absAngle = abs(result)
    if (absAngle > 180.0) absAngle = 360.0 - absAngle
    return absAngle
}

class SquatRepetitionCounter : CameraWorkoutAnalyzer {
    private var phase = SquatPhase.STANDING
    private var count = 0

    override fun processPose(pose: Pose): WorkoutTrackingState {
        val st = processSquatPose(pose)
        return WorkoutTrackingState(
            completedReps = st.completedSquats,
            metricBadge = "${st.currentKneeAngle}°",
            phaseLabel = st.phase.name,
            bodyVisible = st.bodyVisible,
            feedback = st.feedback
        )
    }

    fun processSquatPose(pose: Pose): SquatTrackingState {
        val leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val leftKnee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        val leftAnkle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)

        val rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val rightKnee = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
        val rightAnkle = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)

        val leftConfidence = minOf(
            leftHip?.inFrameLikelihood ?: 0f,
            leftKnee?.inFrameLikelihood ?: 0f,
            leftAnkle?.inFrameLikelihood ?: 0f
        )
        val rightConfidence = minOf(
            rightHip?.inFrameLikelihood ?: 0f,
            rightKnee?.inFrameLikelihood ?: 0f,
            rightAnkle?.inFrameLikelihood ?: 0f
        )

        val angle: Double? = when {
            leftConfidence >= rightConfidence && leftConfidence > 0.5f &&
                leftHip != null && leftKnee != null && leftAnkle != null ->
                calculateJointAngle(leftHip, leftKnee, leftAnkle)

            rightConfidence > 0.5f &&
                rightHip != null && rightKnee != null && rightAnkle != null ->
                calculateJointAngle(rightHip, rightKnee, rightAnkle)

            else -> null
        }

        return processKneeAngle(angle)
    }

    fun processKneeAngle(angle: Double?): SquatTrackingState {
        if (angle == null) {
            return SquatTrackingState(
                completedSquats = count,
                currentKneeAngle = 180,
                phase = phase,
                bodyVisible = false,
                feedback = "Position full legs inside the camera frame"
            )
        }

        val intAngle = angle.toInt()
        when (phase) {
            SquatPhase.STANDING -> {
                if (intAngle <= 108) {
                    phase = SquatPhase.SQUATTING
                }
            }
            SquatPhase.SQUATTING -> {
                if (intAngle >= 152) {
                    phase = SquatPhase.STANDING
                    count++
                }
            }
        }

        val feedback = when {
            phase == SquatPhase.SQUATTING -> "Great depth! Stand back up"
            intAngle in 109..145 -> "Go a bit lower for a full squat"
            else -> "Squat down until knees bend past 108°"
        }

        return SquatTrackingState(
            completedSquats = count,
            currentKneeAngle = intAngle,
            phase = phase,
            bodyVisible = true,
            feedback = feedback
        )
    }
}

class PushupRepetitionCounter : CameraWorkoutAnalyzer {
    private enum class Phase { UP, DOWN }

    private var phase = Phase.UP
    private var count = 0

    override fun processPose(pose: Pose): WorkoutTrackingState {
        val leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val leftElbow = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW)
        val leftWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)

        val rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val rightElbow = pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW)
        val rightWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)

        val leftConf = minOf(
            leftShoulder?.inFrameLikelihood ?: 0f,
            leftElbow?.inFrameLikelihood ?: 0f,
            leftWrist?.inFrameLikelihood ?: 0f
        )
        val rightConf = minOf(
            rightShoulder?.inFrameLikelihood ?: 0f,
            rightElbow?.inFrameLikelihood ?: 0f,
            rightWrist?.inFrameLikelihood ?: 0f
        )

        val leftAngle = if (leftConf > 0.45f && leftShoulder != null && leftElbow != null && leftWrist != null) {
            calculateJointAngle(leftShoulder, leftElbow, leftWrist)
        } else null

        val rightAngle = if (rightConf > 0.45f && rightShoulder != null && rightElbow != null && rightWrist != null) {
            calculateJointAngle(rightShoulder, rightElbow, rightWrist)
        } else null

        val avgAngle = when {
            leftAngle != null && rightAngle != null -> (leftAngle + rightAngle) / 2.0
            leftAngle != null -> leftAngle
            rightAngle != null -> rightAngle
            else -> null
        }

        return processElbowAngle(avgAngle)
    }

    fun processElbowAngle(elbowAngle: Double?): WorkoutTrackingState {
        if (elbowAngle == null) {
            return WorkoutTrackingState(
                completedReps = count,
                metricBadge = "--°",
                phaseLabel = phase.name,
                bodyVisible = false,
                feedback = "Keep shoulders, elbows, and wrists in camera view"
            )
        }

        val intAngle = elbowAngle.toInt()
        when (phase) {
            Phase.UP -> {
                if (intAngle <= 105) {
                    phase = Phase.DOWN
                }
            }
            Phase.DOWN -> {
                if (intAngle >= 148) {
                    phase = Phase.UP
                    count++
                }
            }
        }

        val feedback = when {
            phase == Phase.DOWN -> "Chest low! Push back up to lock elbows"
            intAngle in 106..135 -> "Lower chest closer to the floor (<= 105°)"
            else -> "Start push-up: bend elbows past 105° then press up"
        }

        return WorkoutTrackingState(
            completedReps = count,
            metricBadge = "${intAngle}°",
            phaseLabel = phase.name,
            bodyVisible = true,
            feedback = feedback
        )
    }
}

class SapataRepetitionCounter : CameraWorkoutAnalyzer {
    private enum class Phase { STANDING, SPRAWL_DOWN }

    private var phase = Phase.STANDING
    private var count = 0
    private var baselineTorsoSpan = 0f

    override fun processPose(pose: Pose): WorkoutTrackingState {
        val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val lh = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val rh = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val lk = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        val rk = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
        val la = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
        val ra = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)
        val le = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW)
        val lw = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        val re = pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW)
        val rw = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)

        val shoulder = ls?.takeIf { it.inFrameLikelihood > 0.45f } ?: rs?.takeIf { it.inFrameLikelihood > 0.45f }
        val hip = lh?.takeIf { it.inFrameLikelihood > 0.45f } ?: rh?.takeIf { it.inFrameLikelihood > 0.45f }

        if (shoulder == null || hip == null) {
            return processMetrics(
                torsoVerticalSpan = null,
                kneeAngle = null,
                elbowAngle = null,
                wristsBelowShoulders = false,
                visible = false
            )
        }

        val torsoSpan = hip.position.y - shoulder.position.y
        val kneeAngle = when {
            lh != null && lk != null && la != null &&
                minOf(lh.inFrameLikelihood, lk.inFrameLikelihood, la.inFrameLikelihood) > 0.45f ->
                calculateJointAngle(lh, lk, la)
            rh != null && rk != null && ra != null &&
                minOf(rh.inFrameLikelihood, rk.inFrameLikelihood, ra.inFrameLikelihood) > 0.45f ->
                calculateJointAngle(rh, rk, ra)
            else -> null
        }
        val elbowAngle = when {
            ls != null && le != null && lw != null &&
                minOf(ls.inFrameLikelihood, le.inFrameLikelihood, lw.inFrameLikelihood) > 0.45f ->
                calculateJointAngle(ls, le, lw)
            rs != null && re != null && rw != null &&
                minOf(rs.inFrameLikelihood, re.inFrameLikelihood, rw.inFrameLikelihood) > 0.45f ->
                calculateJointAngle(rs, re, rw)
            else -> null
        }

        val wrist = lw?.takeIf { it.inFrameLikelihood > 0.4f } ?: rw?.takeIf { it.inFrameLikelihood > 0.4f }
        val wristsLow = wrist != null && wrist.position.y >= shoulder.position.y

        return processMetrics(
            torsoVerticalSpan = torsoSpan,
            kneeAngle = kneeAngle,
            elbowAngle = elbowAngle,
            wristsBelowShoulders = wristsLow,
            visible = true
        )
    }

    fun processMetrics(
        torsoVerticalSpan: Float?,
        kneeAngle: Double?,
        elbowAngle: Double?,
        wristsBelowShoulders: Boolean,
        visible: Boolean
    ): WorkoutTrackingState {
        if (!visible || torsoVerticalSpan == null) {
            return WorkoutTrackingState(
                completedReps = count,
                metricBadge = "BODY",
                phaseLabel = phase.name,
                bodyVisible = false,
                feedback = "Frame your full body (standing to floor sprawl)"
            )
        }

        val uprightKnee = (kneeAngle ?: 170.0) >= 138.0
        if (torsoVerticalSpan > 40f && uprightKnee) {
            baselineTorsoSpan = if (baselineTorsoSpan == 0f) {
                torsoVerticalSpan
            } else {
                maxOf(baselineTorsoSpan * 0.9f + torsoVerticalSpan * 0.1f, torsoVerticalSpan)
            }
        }

        val refSpan = baselineTorsoSpan.coerceAtLeast(60f)
        val sprawledTorso = abs(torsoVerticalSpan) <= refSpan * 0.56f
        val deepSprawlPushup = wristsBelowShoulders && (
            (elbowAngle != null && elbowAngle <= 118.0) ||
                (kneeAngle != null && kneeAngle <= 105.0)
            )
        val returnedUpright = torsoVerticalSpan >= refSpan * 0.72f && uprightKnee

        when (phase) {
            Phase.STANDING -> {
                if (sprawledTorso || deepSprawlPushup) {
                    phase = Phase.SPRAWL_DOWN
                }
            }
            Phase.SPRAWL_DOWN -> {
                if (returnedUpright) {
                    phase = Phase.STANDING
                    count++
                }
            }
        }

        val feedback = when (phase) {
            Phase.SPRAWL_DOWN -> "Good sprawl! Explode back up to standing"
            Phase.STANDING -> "Drop to plank/push-up sprawl, then stand up fast"
        }

        return WorkoutTrackingState(
            completedReps = count,
            metricBadge = if (phase == Phase.SPRAWL_DOWN) "DOWN" else "UP",
            phaseLabel = phase.name,
            bodyVisible = true,
            feedback = feedback
        )
    }
}

class RunningPoseCounter : CameraWorkoutAnalyzer {
    private enum class DriveLeg { NONE, LEFT, RIGHT }

    private var lastLeg = DriveLeg.NONE
    private var strideCount = 0
    private var lastTransitionMs = 0L
    private var upperPhaseUp = false
    private var baselineSpan = 0f
    private var prevBounceY: Float? = null

    override fun processPose(pose: Pose): WorkoutTrackingState {
        val lh = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val lk = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        val la = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
        val rh = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val rk = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
        val ra = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)

        val now = System.currentTimeMillis()
        if (lh != null && lk != null && rh != null && rk != null &&
            minOf(lh.inFrameLikelihood, lk.inFrameLikelihood) > 0.35f &&
            minOf(rh.inFrameLikelihood, rk.inFrameLikelihood) > 0.35f
        ) {
            val leftAngle = if (la != null && la.inFrameLikelihood > 0.35f) {
                calculateJointAngle(lh, lk, la)
            } else null
            val rightAngle = if (ra != null && ra.inFrameLikelihood > 0.35f) {
                calculateJointAngle(rh, rk, ra)
            } else null

            val hipToKneeRef = ((lk.position.y - lh.position.y) + (rk.position.y - rh.position.y)) / 2f

            return processStrides(
                leftKneeAngle = leftAngle,
                rightKneeAngle = rightAngle,
                leftKneeY = lk.position.y,
                rightKneeY = rk.position.y,
                hipToKneeRef = hipToKneeRef,
                timestampMs = now,
                visible = true
            )
        }

        // Fallback when phone is propped higher (shoulders + hips / wrists visible while jogging in place)
        val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val lw = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        val rw = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)

        val upperShoulder = ls?.takeIf { it.inFrameLikelihood > 0.4f } ?: rs?.takeIf { it.inFrameLikelihood > 0.4f }
        val upperHip = lh?.takeIf { it.inFrameLikelihood > 0.35f } ?: rh?.takeIf { it.inFrameLikelihood > 0.35f }

        if (upperShoulder != null && upperHip != null) {
            val span = abs(upperHip.position.y - upperShoulder.position.y).coerceAtLeast(40f)
            if (baselineSpan == 0f) baselineSpan = span else baselineSpan = baselineSpan * 0.9f + span * 0.1f

            val bounceY = (upperShoulder.position.y + upperHip.position.y) / 2f
            val armDiff = if (lw != null && rw != null &&
                minOf(lw.inFrameLikelihood, rw.inFrameLikelihood) > 0.35f
            ) {
                lw.position.y - rw.position.y
            } else null

            return processUpperBodyRun(
                torsoY = bounceY,
                armDiffY = armDiff,
                torsoScale = baselineSpan,
                timestampMs = now
            )
        }

        return processStrides(
            leftKneeAngle = null,
            rightKneeAngle = null,
            leftKneeY = null,
            rightKneeY = null,
            hipToKneeRef = null,
            timestampMs = now,
            visible = false
        )
    }

    fun processUpperBodyRun(
        torsoY: Float,
        armDiffY: Float?,
        torsoScale: Float,
        timestampMs: Long
    ): WorkoutTrackingState {
        val lastY = prevBounceY
        prevBounceY = torsoY
        val deltaY = if (lastY != null) torsoY - lastY else 0f
        val bounceThreshold = (torsoScale * 0.045f).coerceAtLeast(6f)
        val armThreshold = (torsoScale * 0.12f).coerceAtLeast(14f)
        val cooldownOk = (timestampMs - lastTransitionMs) >= 160L || lastTransitionMs == 0L

        if (cooldownOk) {
            val armSwungLeft = armDiffY != null && armDiffY < -armThreshold && lastLeg != DriveLeg.LEFT
            val armSwungRight = armDiffY != null && armDiffY > armThreshold && lastLeg != DriveLeg.RIGHT
            val bouncedUp = !upperPhaseUp && deltaY < -bounceThreshold
            val bouncedDown = upperPhaseUp && deltaY > bounceThreshold

            when {
                armSwungLeft -> {
                    strideCount++
                    lastLeg = DriveLeg.LEFT
                    lastTransitionMs = timestampMs
                }
                armSwungRight -> {
                    strideCount++
                    lastLeg = DriveLeg.RIGHT
                    lastTransitionMs = timestampMs
                }
                bouncedUp -> {
                    upperPhaseUp = true
                    strideCount++
                    lastLeg = if (lastLeg == DriveLeg.LEFT) DriveLeg.RIGHT else DriveLeg.LEFT
                    lastTransitionMs = timestampMs
                }
                bouncedDown -> {
                    upperPhaseUp = false
                    strideCount++
                    lastLeg = if (lastLeg == DriveLeg.LEFT) DriveLeg.RIGHT else DriveLeg.LEFT
                    lastTransitionMs = timestampMs
                }
            }
        }

        return WorkoutTrackingState(
            completedReps = strideCount,
            metricBadge = if (lastLeg == DriveLeg.NONE) "RUN" else lastLeg.name,
            phaseLabel = lastLeg.name,
            bodyVisible = true,
            feedback = "Jog in place! Pump knees and arms steadily"
        )
    }

    fun processStrides(
        leftKneeAngle: Double?,
        rightKneeAngle: Double?,
        leftKneeY: Float?,
        rightKneeY: Float?,
        hipToKneeRef: Float?,
        timestampMs: Long,
        visible: Boolean
    ): WorkoutTrackingState {
        if (!visible || leftKneeY == null || rightKneeY == null) {
            return WorkoutTrackingState(
                completedReps = strideCount,
                metricBadge = "RUN",
                phaseLabel = lastLeg.name,
                bodyVisible = false,
                feedback = "Step back so your body & knees are visible, then run in place"
            )
        }

        val liftDiff = abs(leftKneeY - rightKneeY)
        val liftThreshold = ((hipToKneeRef ?: 120f).coerceAtLeast(45f)) * 0.14f

        val leftDriving = (leftKneeY < rightKneeY - liftThreshold && (leftKneeAngle == null || leftKneeAngle <= 150.0)) ||
            (leftKneeAngle != null && leftKneeAngle <= 125.0 && (rightKneeAngle == null || rightKneeAngle >= 132.0))
        val rightDriving = (rightKneeY < leftKneeY - liftThreshold && (rightKneeAngle == null || rightKneeAngle <= 150.0)) ||
            (rightKneeAngle != null && rightKneeAngle <= 125.0 && (leftKneeAngle == null || leftKneeAngle >= 132.0))

        val cooldownOk = (timestampMs - lastTransitionMs) >= 160L || lastTransitionMs == 0L
        if (cooldownOk) {
            when {
                leftDriving && lastLeg != DriveLeg.LEFT && liftDiff >= 6f -> {
                    if (lastLeg == DriveLeg.RIGHT || lastLeg == DriveLeg.NONE) {
                        strideCount++
                    }
                    lastLeg = DriveLeg.LEFT
                    lastTransitionMs = timestampMs
                }
                rightDriving && lastLeg != DriveLeg.RIGHT && liftDiff >= 6f -> {
                    if (lastLeg == DriveLeg.LEFT || lastLeg == DriveLeg.NONE) {
                        strideCount++
                    }
                    lastLeg = DriveLeg.RIGHT
                    lastTransitionMs = timestampMs
                }
            }
        }

        val feedback = when (lastLeg) {
            DriveLeg.LEFT -> "Left stride! Keep running in place"
            DriveLeg.RIGHT -> "Right stride! Keep running fast"
            DriveLeg.NONE -> "Start running in place with high knees"
        }

        return WorkoutTrackingState(
            completedReps = strideCount,
            metricBadge = if (lastLeg == DriveLeg.NONE) "RUN" else lastLeg.name,
            phaseLabel = lastLeg.name,
            bodyVisible = true,
            feedback = feedback
        )
    }
}
