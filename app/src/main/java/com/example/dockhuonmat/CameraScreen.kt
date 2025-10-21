package com.example.dockhuonmat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

@Composable
fun CameraScreen(
    analyzer: EmotionAnalyzer,
    musicManager: EmotionMusicManager,
    viewModel: EmotionViewModel = viewModel(factory = EmotionViewModelFactory(analyzer))
) {
    val prediction by viewModel.prediction.collectAsState()
    val status by viewModel.status.collectAsState()
    val currentSong by musicManager.currentSong.collectAsState()
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isCaptured by remember { mutableStateOf(false) }
    var songProgress by remember { mutableStateOf(0f) } // Tiến độ bài hát (0f -> 1f)
    val coroutineScope = rememberCoroutineScope()

    // Cập nhật tiến độ bài hát theo thời gian thực
    LaunchedEffect(currentSong, musicManager.isPlaying()) {
        while (musicManager.isPlaying()) {
            val duration = musicManager.getDuration()
            val position = musicManager.getCurrentPosition()
            if (duration > 0) {
                songProgress = position.toFloat() / duration
            }
            delay(100) // Cập nhật mỗi 100ms
        }
    }

    // Phát nhạc khi có dự đoán mới
    LaunchedEffect(prediction) {
        prediction?.label?.let { emotion ->
            val detectedEmotion = when (emotion) {
                "happy" -> emotion
                "sad" -> emotion
                "angry" -> emotion
                else -> "default"
            }
            if (musicManager.playByEmotion(detectedEmotion)) {
                viewModel.updateStatus("Hoàn tất - Đang phát nhạc cho cảm xúc: $emotion")
            } else {
                viewModel.updateStatus("Hoàn tất - Không tìm thấy nhạc cho cảm xúc: $emotion")
            }
        } ?: viewModel.updateStatus("Hoàn tất - Không có nhãn cảm xúc")
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 32.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Camera → Phân tích cảm xúc",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (!isCaptured) {
                CameraView(
                    onImageCaptured = { bitmap ->
                        capturedBitmap = bitmap
                        if (bitmap != null) {
                            isCaptured = true
                            viewModel.analyzeImage(bitmap)
                        } else {
                            viewModel.updateStatus("Không chuyển được ảnh")
                        }
                    },
                    onError = { error -> viewModel.updateStatus(error) }
                )
            } else {
                capturedBitmap?.let { bm ->
                    Image(
                        bitmap = bm.asImageBitmap(),
                        contentDescription = "Ảnh vừa chụp",
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.Gray, RoundedCornerShape(12.dp))
                    )
                }

                prediction?.let { res ->
                    Divider()
                    Text("Dự đoán:", fontWeight = FontWeight.SemiBold)
                    Text(
                        res.label?.let { name -> "$name (p=%.4f)".format(res.prob) }
                            ?: "Class ${res.index} (p=%.4f) — (thiếu labels.txt)".format(res.prob)
                    )
//                    Text("Vector xác suất:")
//                    Text(res.probs.joinToString(prefix = "[", postfix = "]") { "%.4f".format(it) })
                }

                Text("Trạng thái: $status")

                // Hiển thị tên bài hát
                currentSong?.let { song ->
                    Text(
                        "Đang phát: $song",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Thanh tiến độ bài hát
                if (musicManager.isPlaying()) {
                    Slider(
                        value = songProgress,
                        onValueChange = { newValue ->
                            songProgress = newValue
                            val duration = musicManager.getDuration()
                            if (duration > 0) {
                                musicManager.seekTo((newValue * duration).toInt())
                            }
                        },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    )
                    Text(
                        "Tiến độ: ${formatTime(musicManager.getCurrentPosition())} / ${
                            formatTime(musicManager.getDuration())
                        }",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Nút dừng nhạc
                if (musicManager.isPlaying()) {
                    Button(onClick = { musicManager.stopMusic() }) {
                        Text("Dừng nhạc")
                    }
                }

                Button(onClick = {
                    musicManager.stopMusic() // Dừng nhạc trước khi chụp lại
                    capturedBitmap = null
                    isCaptured = false
                    viewModel.reset()
                }) {
                    Text("Chụp lại")
                }
            }
        }
    }
}

/** Định dạng thời gian từ milliseconds sang mm:ss */
private fun formatTime(ms: Int): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    val remainingSeconds = seconds % 60
    return String.format("%02d:%02d", minutes, remainingSeconds)
}