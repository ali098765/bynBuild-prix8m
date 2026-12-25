package com.nabdai.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.AudioManager

class AudioTrackPlayer {
    private val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(24000).setTransferMode(AudioTrack.MODE_STREAM).build()
    init { track.play() }
    fun play(bytes: ByteArray) { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.write(bytes, 0, bytes.size) }
    fun close() { try { track.stop() } catch (_: Exception) {}; track.release() }
}
