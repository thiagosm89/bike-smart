package com.appbike.painel.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper

data class RideTrack(val uri: String, val title: String)

class PlaylistPlayer(
    private val context: Context,
    private val onChange: (index: Int, playing: Boolean) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private var focusRequest: AudioFocusRequest? = null
    private var player: MediaPlayer? = null
    private var tracks: List<RideTrack> = emptyList()
    private var index = 0
    private var playing = false
    private var startRequested = false
    private var errorStreak = 0

    fun updateTracks(tracks: List<RideTrack>) {
        val previous = this.tracks.getOrNull(index)?.uri
        this.tracks = tracks
        val kept = tracks.indexOfFirst { it.uri == previous }
        index = if (kept >= 0) kept else 0
        if (tracks.isEmpty()) {
            releasePlayer()
            playing = false
            emit()
            return
        }
        if (playing && kept < 0) startCurrent() else emit()
    }

    fun play() {
        if (tracks.isEmpty()) return
        startRequested = true
        val current = player
        if (current != null && !playing) {
            try {
                requestFocus()
                current.start()
                playing = true
                emit()
                return
            } catch (_: Exception) {
                releasePlayer()
            }
        }
        if (player == null || !playing) startCurrent()
    }

    fun pause() {
        startRequested = false
        playing = false
        try {
            if (player?.isPlaying == true) player?.pause()
        } catch (_: Exception) {
        }
        emit()
    }

    fun next() {
        if (tracks.isEmpty()) return
        index = (index + 1) % tracks.size
        if (playing) startCurrent() else emit()
    }

    fun previous() {
        if (tracks.isEmpty()) return
        index = if (index == 0) tracks.lastIndex else index - 1
        if (playing) startCurrent() else emit()
    }

    fun release() {
        startRequested = false
        playing = false
        releasePlayer()
        abandonFocus()
    }

    private fun startCurrent() {
        val track = tracks.getOrNull(index) ?: return
        releasePlayer()
        requestFocus()
        val created = MediaPlayer()
        player = created
        try {
            created.setAudioAttributes(attributes)
            created.setDataSource(context, Uri.parse(track.uri))
            created.setOnPreparedListener { ready ->
                if (player !== ready || !startRequested) return@setOnPreparedListener
                errorStreak = 0
                ready.start()
                playing = true
                emit()
            }
            created.setOnCompletionListener { finished ->
                if (player !== finished) return@setOnCompletionListener
                errorStreak = 0
                index = (index + 1) % tracks.size
                startCurrent()
            }
            created.setOnErrorListener { failed, _, _ ->
                if (player !== failed) return@setOnErrorListener true
                errorStreak += 1
                if (errorStreak > tracks.size) {
                    playing = false
                    emit()
                } else {
                    index = (index + 1) % tracks.size
                    startCurrent()
                }
                true
            }
            created.prepareAsync()
        } catch (_: Exception) {
            errorStreak += 1
            releasePlayer()
            if (errorStreak <= tracks.size && tracks.size > 1) {
                index = (index + 1) % tracks.size
                startCurrent()
            } else {
                playing = false
                emit()
            }
        }
    }

    private fun releasePlayer() {
        val current = player
        player = null
        try {
            current?.reset()
        } catch (_: Exception) {
        }
        try {
            current?.release()
        } catch (_: Exception) {
        }
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT < 26) return
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    pause()
                }
            }
            .build()
            .also { focusRequest = it }
        audioManager.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT < 26) return
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
    }

    private fun emit() {
        val at = index
        val isPlaying = playing
        main.post { onChange(at, isPlaying) }
    }
}
