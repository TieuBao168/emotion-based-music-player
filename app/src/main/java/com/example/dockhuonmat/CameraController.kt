package com.example.dockhuonmat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

class CameraController(
    private val activity: ComponentActivity
) {
    private var imageCapture: ImageCapture? = null
    private var preview: Preview? = null

    fun setupCamera(previewView: PreviewView, onReady: () -> Unit, onError: (String) -> Unit) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(activity)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val ic = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = ic

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    activity,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    ic
                )
                onReady()
            } catch (e: Exception) {
                onError(e.message ?: "Unknown error")
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    fun capture(onBitmap: (Bitmap?) -> Unit, onError: (String) -> Unit) {
        val ic = imageCapture ?: return onError("ImageCapture chưa khởi tạo")
        ic.takePicture(
            ContextCompat.getMainExecutor(activity),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bmp = imageProxyToBitmap(image)
                    image.close()
                    onBitmap(bmp)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception.message ?: "Capture error")
                }
            }
        )
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
        return try {
            val plane = image.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val matrix = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        } catch (e: Exception) {
            Log.e("CameraController", "imageProxyToBitmap error", e)
            null
        }
    }
}