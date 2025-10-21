package com.example.dockhuonmat

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import java.io.IOException
import kotlin.math.exp

/**
 * Analyzes emotions from a given bitmap using a TensorFlow Lite model.
 * @param context Application context for accessing assets.
 * @param modelPath Path to the TFLite model file in assets (default: "models/model.tflite").
 * @param labelsPath Path to the labels file in assets (default: "models/labels.txt").
 * @param width Input width for the model (default: 224).
 * @param height Input height for the model (default: 224).
 * @param dtype Data type for model input (default: FLOAT32).
 * @param isRGB Whether the input is RGB (true) or BGR (false) (default: true).
 */
class EmotionAnalyzer(
    private val context: Context,
    private val modelPath: String = "models/model.tflite",
    private val labelsPath: String = "models/labels.txt",
    private var width: Int = 224,
    private var height: Int = 224,
    private var dtype: DataType = DataType.FLOAT32,
    private var isRGB: Boolean = true
) {
    private val runner by lazy {
        TFLiteRunner(
            context = context,
            modelAssetName = modelPath,
            numThreads = 4,
            useNNAPI = true,
            useGPU = false
        )
    }

    private val labels: List<String>? by lazy {
        try {
            context.assets.open(labelsPath).bufferedReader().useLines { it.toList() }
        } catch (e: Throwable) {
            Log.e("EmotionAnalyzer", "Error loading labels from $labelsPath", e)
            null
        }
    }

    init {
        try {
            context.assets.open(modelPath).use { }
        } catch (e: IOException) {
            throw IllegalStateException("Model file not found at $modelPath", e)
        }
    }

    /**
     * Predicts the emotion from a given bitmap.
     * @param bitmap Input bitmap to analyze.
     * @return EmotionResult containing the predicted index, label, probability, and probability vector.
     * @throws IllegalArgumentException if the bitmap is invalid.
     */
    fun predict(bitmap: Bitmap): EmotionResult {
        requireNotNull(bitmap) { "Bitmap cannot be null" }
        require(!bitmap.isRecycled) { "Bitmap is recycled" }
        require(bitmap.width > 0 && bitmap.height > 0) { "Invalid bitmap dimensions" }

        Log.d("EmotionAnalyzer", "Starting prediction for bitmap: ${bitmap.width}x${bitmap.height}")
        val startTime = System.nanoTime()

        val preprocessedBitmap = preprocessBitmap(bitmap)
        val rawOutput = runner.runOnBitmap(
            bitmap = preprocessedBitmap,
            inputWidth = width,
            inputHeight = height,
            inputType = dtype,
            isRGB = isRGB
        )
        require(rawOutput.isNotEmpty()) { "Model output is empty" }

        val probs = softmax(rawOutput)
        val index = argMax(probs)
        val label = labels?.getOrNull(index)

        Log.d("EmotionAnalyzer", "Inference took ${(System.nanoTime() - startTime) / 1_000_000} ms")
        Log.d("EmotionAnalyzer", "Prediction: index=$index, label=$label, prob=${probs[index]}")

        return EmotionResult(
            index = index,
            label = label,
            prob = probs[index],
            probs = probs
        )
    }

    /**
     * Closes the TensorFlow Lite runner and releases resources.
     */
    fun close() {
        try {
            runner.close()
        } catch (e: Exception) {
            Log.e("EmotionAnalyzer", "Error closing TFLiteRunner", e)
        }
    }

    /**
     * Updates the input configuration for the model.
     */
    fun updateConfig(
        width: Int = this.width,
        height: Int = this.height,
        dtype: DataType = this.dtype,
        isRGB: Boolean = this.isRGB
    ) {
        this.width = width
        this.height = height
        this.dtype = dtype
        this.isRGB = isRGB
    }

    private fun preprocessBitmap(bitmap: Bitmap): Bitmap {
        val resized = Bitmap.createScaledBitmap(bitmap, width, height, true)
        // Thêm logic chuẩn hóa nếu cần
        return resized
    }

    private fun argMax(arr: FloatArray): Int = arr.indices.maxByOrNull { arr[it] } ?: 0

    private fun softmax(x: FloatArray): FloatArray {
        val max = x.maxOrNull() ?: 0f
        val expVals = x.map { exp((it - max).toDouble()).toFloat() }.toFloatArray()
        val sum = expVals.sum()
        return expVals.map { it / sum }.toFloatArray()
    }

    private fun clear() {

    }
}

data class EmotionResult(
    val index: Int,
    val label: String?,
    val prob: Float,
    val probs: FloatArray
)