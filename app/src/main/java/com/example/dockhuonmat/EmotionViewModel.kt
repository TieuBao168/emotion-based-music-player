package com.example.dockhuonmat

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EmotionViewModel(
    private val analyzer: EmotionAnalyzer
) : ViewModel() {
    private val _prediction = MutableStateFlow<EmotionResult?>(null)
    val prediction: StateFlow<EmotionResult?> = _prediction.asStateFlow()

    private val _status = MutableStateFlow("Sẵn sàng")
    val status: StateFlow<String> = _status.asStateFlow()

    fun analyzeImage(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                _status.value = "Đang phân tích…"
                val res = analyzer.predict(bitmap)
                _prediction.value = res
                _status.value = "Hoàn tất"
            } catch (e: Throwable) {
                _status.value = "Lỗi phân tích: ${e.message}"
            }
        }
    }

    fun reset() {
        _prediction.value = null
        _status.value = "Sẵn sàng"
    }

    fun updateStatus(status: String) {
        _status.value = status
    }
}

class EmotionViewModelFactory(private val analyzer: EmotionAnalyzer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EmotionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EmotionViewModel(analyzer) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}