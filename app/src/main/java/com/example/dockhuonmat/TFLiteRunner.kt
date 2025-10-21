package com.example.dockhuonmat  // EDIT ME: đổi thành package của app (nhìn ở AndroidManifest.xml)

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import org.tensorflow.lite.DataType
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class TFLiteRunner(
    context: Context,
    modelAssetName: String = "model.tflite", // EDIT ME nếu fen đổi tên file
    numThreads: Int = 4,
    useNNAPI: Boolean = true,
    useGPU: Boolean = false
) {
    private val interpreter: Interpreter

    init {
        val model = loadModelFile(context, modelAssetName)
        val options = Interpreter.Options().apply {
            setNumThreads(numThreads)
            setUseNNAPI(useNNAPI)
            if (useGPU) {
                try { addDelegate(org.tensorflow.lite.gpu.GpuDelegate()) } catch (_: Throwable) {}
            }
        }
        interpreter = Interpreter(model, options)

        // In ra LOG để fen xem shape & kiểu dữ liệu thật của model
        val inT  = interpreter.getInputTensor(0)
        val outT = interpreter.getOutputTensor(0)
        Log.i("TFLiteRunner", "INPUT shape=${inT.shape().contentToString()}, dtype=${inT.dataType()}")
        Log.i("TFLiteRunner", "OUTPUT shape=${outT.shape().contentToString()}, dtype=${outT.dataType()}")
    }

    fun close() = interpreter.close()

    private fun loadModelFile(context: Context, assetName: String): ByteBuffer {
        val afd = context.assets.openFd(assetName)
        FileInputStream(afd.fileDescriptor).use { input ->
            val ch: FileChannel = input.channel
            return ch.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
        }
    }

    /**
     * Chạy dự đoán từ Bitmap.
     * Fen CHỈ cần chỉnh 4 tham số ở chỗ gọi hàm:
     *  - inputWidth, inputHeight (theo LOG input shape)
     *  - inputType: DataType.FLOAT32 hoặc DataType.UINT8 (theo LOG)
     *  - isRGB: true nếu model cần 3 kênh, false nếu grayscale 1 kênh
     */
    fun runOnBitmap(
        bitmap: Bitmap,
        inputWidth: Int,           // EDIT ME (khi gọi) VD: 48 hoặc 224
        inputHeight: Int,          // EDIT ME (khi gọi) VD: 48 hoặc 224
        inputType: DataType,       // EDIT ME (khi gọi) FLOAT32 hoặc UINT8
        isRGB: Boolean             // EDIT ME (khi gọi) true=3 kênh, false=1 kênh
    ): FloatArray {
        // Resize ảnh về đúng kích thước model yêu cầu
        val imgProcessor = ImageProcessor.Builder()
            .add(ResizeOp(inputHeight, inputWidth, ResizeOp.ResizeMethod.BILINEAR))
            .build()

        // Dùng TensorImage để quản lý dtype
        val tensorImage = TensorImage(inputType)
        tensorImage.load(bitmap)
        val processed = imgProcessor.process(tensorImage)

        // Nếu FLOAT32 → chuẩn hoá về [0,1]; nếu UINT8 → giữ nguyên
        val inputBuffer: Any = if (inputType == DataType.FLOAT32) {
            toNormalizedFloatBuffer(processed, isRGB)
        } else {
            processed.buffer // UINT8
        }

        // Chuẩn bị output động theo model
        val outT = interpreter.getOutputTensor(0)
        val outShape = outT.shape()
        val outType  = outT.dataType()
        val output   = TensorBuffer.createFixedSize(outShape, outType)

        interpreter.run(inputBuffer, output.buffer.rewind())

        return when (outType) {
            DataType.FLOAT32 -> output.floatArray
            DataType.UINT8   -> output.buffer.array().map { (it.toInt() and 0xFF) / 255f }.toFloatArray()
            else             -> error("Unsupported OUTPUT type: $outType")
        }
    }

    private fun toNormalizedFloatBuffer(tensorImage: TensorImage, isRGB: Boolean): ByteBuffer {
        val bmp = tensorImage.bitmap
        val w = bmp.width
        val h = bmp.height
        val c = if (isRGB) 3 else 1
        val buf = ByteBuffer.allocateDirect(4 * w * h * c).order(ByteOrder.nativeOrder())
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var idx = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = pixels[idx++]
                val r = ((p shr 16) and 0xFF) / 255f
                val g = ((p shr 8) and 0xFF) / 255f
                val b = (p and 0xFF) / 255f
                if (isRGB) {
                    buf.putFloat(r); buf.putFloat(g); buf.putFloat(b)
                } else {
                    val gray = 0.299f*r + 0.587f*g + 0.114f*b
                    buf.putFloat(gray)
                }
            }
        }
        buf.rewind()
        return buf
    }
}
