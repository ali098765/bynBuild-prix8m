package com.nabdai.app.audio

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.AudioPlaybackCaptureConfiguration
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import com.nabdai.app.data.SecurePrefs
import com.nabdai.app.overlay.SubtitleOverlayService
import java.util.concurrent.atomic.AtomicBoolean

class CaptureService : Service() {
    private var projection: MediaProjection? = null
    private var recorder: AudioRecord? = null
    private var live: GeminiLiveClient? = null
    private val running = AtomicBoolean(false)
    private var output: AudioTrackPlayer? = null
    private var intentVoice: String = "Sulafat"
    private var intentProfile: String = "أفلام Netflix"
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopCapture(); stopSelf(); return START_NOT_STICKY }
        startForeground(77, notification())
        val code = intent?.getIntExtra("resultCode", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("data", Intent::class.java) else @Suppress("DEPRECATION") intent?.getParcelableExtra("data")
        if (code != Activity.RESULT_OK || data == null) { stopSelf(); return START_NOT_STICKY }
        intentVoice = intent?.getStringExtra("voice") ?: "Sulafat"
        intentProfile = intent?.getStringExtra("profile") ?: "أفلام Netflix"
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(code, data)
            projection?.registerCallback(object : MediaProjection.Callback() { override fun onStop() { stopCapture(); stopSelf() } }, null)
            begin()
        } catch (e: Exception) { Log.e("NabdAI", "capture start failed", e); stopSelf() }
        return START_STICKY
    }

    private fun notification(): Notification {
        val channel = "nabd_capture"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel, "Nabd AI", NotificationManager.IMPORTANCE_LOW))
        val stop = Intent(this, CaptureService::class.java).setAction("STOP")
        val pi = PendingIntent.getService(this, 2, stop, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, channel).setContentTitle("نبض AI يعمل").setContentText("ترجمة صوت النظام قيد التشغيل").setSmallIcon(android.R.drawable.ic_media_play).addAction(Notification.Action.Builder(null, "إيقاف", pi).build()).build()
    }

    private fun begin() {
        val key = SecurePrefs(this).apiKey
        if (key.isBlank()) { stopSelf(); return }
        live = GeminiLiveClient(key, voice = intentVoice, profile = intentProfile, onText = { text ->
            val i = Intent(this, SubtitleOverlayService::class.java).putExtra("subtitle", text)
            startService(i)
            val broadcast = Intent("com.nabdai.NABD_TEXT").putExtra("text", text); sendBroadcast(broadcast)
        }, onPcm = { pcm -> output?.play(pcm) }, onState = { sendBroadcast(Intent("com.nabdai.NABD_STATE").putExtra("state", it)) })
        output = AudioTrackPlayer()
        live?.connect()
        val config = AudioPlaybackCaptureConfiguration.Builder(projection!!)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_GAME)
            .excludeUid(applicationInfo.uid).build()
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        recorder = AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(6400).setAudioPlaybackCaptureConfig(config).build()
        recorder?.startRecording(); running.set(true)
        Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val buffer = ByteArray(3200)
            while (running.get()) {
                val count = recorder?.read(buffer, 0, buffer.size) ?: -1
                if (count > 0) live?.sendPcm16k(buffer.copyOf(count)) else if (count < 0) break
            }
        }.start()
    }

    private fun stopCapture() {
        running.set(false)
        try { recorder?.stop() } catch (_: Exception) {}
        recorder?.release(); recorder = null; live?.close(); live = null; output?.close(); output = null
        projection?.stop(); projection = null
        stopService(Intent(this, SubtitleOverlayService::class.java))
    }
    override fun onDestroy() { stopCapture(); super.onDestroy() }
}
