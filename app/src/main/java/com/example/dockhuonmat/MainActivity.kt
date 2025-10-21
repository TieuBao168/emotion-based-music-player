package com.example.dockhuonmat  // ← đổi đúng package của app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.tensorflow.lite.DataType
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var analyzer: EmotionAnalyzer       // NEW
    private val cameraExecutor = Executors.newSingleThreadExecutor()

    private lateinit var emotionMusicManager: EmotionMusicManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // runner = TFLiteRunner(... )                    // (cũ) bỏ dùng
        analyzer = EmotionAnalyzer(
            context = this,
            modelPath = "models/model.tflite",
            labelsPath = "models/labels.txt",
            width = 224,
            height = 224,
            dtype = DataType.FLOAT32,
            isRGB = true
        )

        emotionMusicManager = EmotionMusicManager(this)
        emotionMusicManager.loadMusicFromAssets()

        setContent {
            MaterialTheme {
                CameraScreen(analyzer, emotionMusicManager)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::analyzer.isInitialized) analyzer.close()    // NEW
        cameraExecutor.shutdown()
        emotionMusicManager.stopMusic()
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
    }
}