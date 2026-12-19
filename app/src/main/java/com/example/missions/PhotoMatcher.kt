package com.example.missions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PhotoVerificationResult(
    val similarityPercent: Int,
    val passed: Boolean,
    val detail: String
)

object PhotoMatcher {

    /**
     * Computes a compact perceptual signature:
     * 64-bit dHash (hex) + 24-bin normalized RGB color histogram.
     */
    fun computeSignature(bitmap: Bitmap): String {
        // 1. dHash (9x8 grayscale -> 64 comparison bits)
        val scaledDHash = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        var dHashBits = 0UL
        var bitIdx = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = luminance(scaledDHash.getPixel(x, y))
                val right = luminance(scaledDHash.getPixel(x + 1, y))
                if (left > right) {
                    dHashBits = dHashBits or (1UL shl bitIdx)
                }
                bitIdx++
            }
        }
        scaledDHash.recycle()

        // 2. 24-bin RGB histogram (8 bins per channel on 32x32 sample)
        val sample = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        val bins = IntArray(24)
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                val p = sample.getPixel(x, y)
                val rBin = (Color.red(p) * 8) / 256
                val gBin = (Color.green(p) * 8) / 256
                val bBin = (Color.blue(p) * 8) / 256
                bins[rBin.coerceIn(0, 7)]++
                bins[8 + gBin.coerceIn(0, 7)]++
                bins[16 + bBin.coerceIn(0, 7)]++
            }
        }
        sample.recycle()

        val histPart = bins.joinToString(",")
        return "${dHashBits.toString(16)}|$histPart"
    }

    suspend fun extractLabels(bitmap: Bitmap): List<String> {
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.55f)
                .build()
        )
        return try {
            val labels = labeler.process(InputImage.fromBitmap(bitmap, 0)).await()
            labels.take(5).map { it.text.lowercase() }
        } catch (_: Exception) {
            emptyList()
        } finally {
            labeler.close()
        }
    }

    fun saveReferencePhoto(context: Context, bitmap: Bitmap): String {
        val dir = File(context.filesDir, "mission_photos").apply { mkdirs() }
        val file = File(dir, "ref_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        return file.absolutePath
    }

    fun compareSignatures(
        referenceSig: String,
        candidateBitmap: Bitmap,
        referenceLabels: List<String>,
        candidateLabels: List<String>,
        passThresholdPercent: Int = 62
    ): PhotoVerificationResult {
        val candidateSig = computeSignature(candidateBitmap)
        val refParts = referenceSig.split("|")
        val candParts = candidateSig.split("|")
        if (refParts.size != 2 || candParts.size != 2) {
            return PhotoVerificationResult(0, false, "Reference signature invalid")
        }

        val refHash = refParts[0].toULongOrNull(16) ?: 0UL
        val candHash = candParts[0].toULongOrNull(16) ?: 0UL
        val hammingDistance = (refHash xor candHash).countOneBits()
        val structScore = ((64 - hammingDistance) / 64.0) * 100.0

        val refBins = refParts[1].split(",").mapNotNull { it.toDoubleOrNull() }
        val candBins = candParts[1].split(",").mapNotNull { it.toDoubleOrNull() }
        val colorScore = if (refBins.size == 24 && candBins.size == 24) {
            cosineSimilarity(refBins, candBins) * 100.0
        } else {
            0.0
        }

        val labelScore = if (referenceLabels.isNotEmpty() && candidateLabels.isNotEmpty()) {
            val overlap = referenceLabels.intersect(candidateLabels.toSet()).size
            (overlap.toDouble() / referenceLabels.size.coerceAtLeast(1)) * 100.0
        } else {
            colorScore
        }

        val combined = (structScore * 0.40 + colorScore * 0.40 + labelScore * 0.20)
            .roundToInt()
            .coerceIn(0, 100)

        val passed = combined >= passThresholdPercent
        val detail = if (passed) {
            "Scene verified ($combined% match)"
        } else {
            "Low match ($combined%). Align camera with your saved target."
        }
        return PhotoVerificationResult(combined, passed, detail)
    }

    private fun luminance(pixel: Int): Int {
        return (0.299 * Color.red(pixel) + 0.587 * Color.green(pixel) + 0.114 * Color.blue(pixel)).toInt()
    }

    private fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom > 0.0) (dot / denom).coerceIn(0.0, 1.0) else 0.0
    }
}
