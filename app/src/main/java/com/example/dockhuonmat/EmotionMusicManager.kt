package com.example.dockhuonmat

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
class EmotionMusicManager(private val context: Context) {

    private val emotionMap = mutableMapOf<String, List<String>>()
    private var mediaPlayer: MediaPlayer? = null
    private val _currentSong = MutableStateFlow<String?>(null)
    val currentSong: StateFlow<String?> = _currentSong.asStateFlow()
    private var currentEmotion: String? = null

    /**
     * Loads music files from assets/music folder, organized by emotion subfolders.
     * @return True if at least one emotion folder is loaded, false otherwise.
     */
    fun loadMusicFromAssets(): Boolean {
        try {
            val emotionFolders = context.assets.list("music") ?: emptyArray()
            if (emotionFolders.isEmpty()) {
                Log.e("EmotionMusic", "No emotion folders found in assets/music")
                return false
            }

            for (folder in emotionFolders) {
                val songs = context.assets.list("music/$folder")?.toList() ?: emptyList()
                if (songs.isNotEmpty()) {
                    emotionMap[folder] = songs
                    Log.d("EmotionMusic", "Loaded ${songs.size} songs for emotion '$folder'")
                } else {
                    Log.w("EmotionMusic", "No songs found in music/$folder")
                }
            }
            return emotionMap.isNotEmpty()
        } catch (e: IOException) {
            Log.e("EmotionMusic", "Error loading music from assets", e)
            return false
        }
    }

    /**
     * Plays a random song for the given emotion.
     * @param emotion The emotion to play music for.
     * @return True if a song is played, false if no songs are available or an error occurs.
     */
    fun playRandomSong(emotion: String): Boolean {
        try {
            val songList = emotionMap[emotion]
            if (songList.isNullOrEmpty()) {
                Log.e("EmotionMusic", "No songs found for emotion: $emotion")
                return false
            }

            val randomSong = songList.random()
            val fileDescriptor = context.assets.openFd("music/$emotion/$randomSong")

            stopMusic()

            mediaPlayer = MediaPlayer().apply {
                setDataSource(fileDescriptor.fileDescriptor, fileDescriptor.startOffset, fileDescriptor.length)
                prepare()
                start()
                setOnCompletionListener {
                    Log.d("EmotionMusic", "Song $randomSong completed")
                    stopMusic()
                }
            }

            currentEmotion = emotion
            _currentSong.value = randomSong
            Log.d("EmotionMusic", "Playing: $randomSong for emotion: $emotion")
            return true
        } catch (e: IOException) {
            Log.e("EmotionMusic", "Error playing song for emotion: $emotion", e)
            _currentSong.value = null
            return false
        }
    }

    /**
     * Plays a random song for the given emotion if it exists in the emotion map.
     * @param emotion The emotion to play music for.
     * @return True if a song is played, false otherwise.
     */
    fun playByEmotion(emotion: String): Boolean {
        if (!emotionMap.containsKey(emotion)) {
            Log.e("EmotionMusic", "Emotion '$emotion' not found in emotion map")
            return false
        }
        return playRandomSong(emotion)
    }

    /**
     * Stops and releases the current MediaPlayer.
     */
    fun stopMusic() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        _currentSong.value = null
        currentEmotion = null
    }

    /**
     * Checks if music is currently playing.
     */
    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    /**
     * Gets the current emotion being played.
     */
    fun getCurrentEmotion(): String? = currentEmotion

    /**
     * Gets the duration of the current song in milliseconds.
     */
    fun getDuration(): Int = mediaPlayer?.duration ?: 0

    /**
     * Gets the current position of the song in milliseconds.
     */
    fun getCurrentPosition(): Int = mediaPlayer?.currentPosition ?: 0

    /**
     * Seeks to a specific position in the current song.
     * @param positionMs Position to seek to in milliseconds.
     */
    fun seekTo(positionMs: Int) {
        mediaPlayer?.takeIf { it.isPlaying }?.seekTo(positionMs)
    }

    /**
     * Releases resources when the manager is no longer needed.
     */
    fun release() {
        stopMusic()
        emotionMap.clear()
    }
}