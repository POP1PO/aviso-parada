package com.robertoferrando.avisoparada

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Hace sonar los avisos: vibración + alarma + voz.
 * Usa el canal de ALARMA, así suena aunque el móvil esté en silencio.
 */
class AlertPlayer(private val ctx: Context) : TextToSpeech.OnInitListener {

    private val atributos: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var ttsListo = false
    private var pendiente: String? = null
    private var tts: TextToSpeech? = TextToSpeech(ctx, this)

    private val vibrador: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= 31)
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else
            ctx.getSystemService(Vibrator::class.java)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("es", "ES")
            tts?.setAudioAttributes(atributos)
            ttsListo = true
            pendiente?.let { hablar(it) }
            pendiente = null
        }
    }

    /** Aviso completo. fuerte = vibración larga y alarma más larga. */
    fun avisar(texto: String, fuerte: Boolean) {
        handler.removeCallbacksAndMessages(null)
        subirVolumen()
        vibrar(fuerte)
        val msAlarma = if (fuerte) 2500L else 1200L
        sonar(msAlarma)
        handler.postDelayed({ hablar(texto) }, msAlarma + 200)
    }

    /** Solo voz, sin alarma (para mensajes tranquilos). */
    fun hablar(texto: String) {
        if (!ttsListo) {
            pendiente = texto; return
        }
        tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "aviso")
    }

    fun callar() {
        handler.removeCallbacksAndMessages(null)
        pararSonido()
        try { tts?.stop() } catch (e: Exception) { }
        try { vibrador?.cancel() } catch (e: Exception) { }
    }

    fun liberar() {
        callar()
        try { tts?.shutdown() } catch (e: Exception) { }
        tts = null
    }

    private fun vibrar(fuerte: Boolean) {
        val patron = if (fuerte)
            longArrayOf(0, 800, 300, 800, 300, 800, 300, 800)
        else
            longArrayOf(0, 500, 250, 500)
        try {
            @Suppress("DEPRECATION")
            vibrador?.vibrate(VibrationEffect.createWaveform(patron, -1), atributos)
        } catch (e: Exception) { }
    }

    private fun sonar(ms: Long) {
        pararSonido()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            player = MediaPlayer().apply {
                setAudioAttributes(atributos)
                setDataSource(ctx, uri)
                isLooping = true
                prepare()
                start()
            }
            handler.postDelayed({ pararSonido() }, ms)
        } catch (e: Exception) {
            pararSonido()
        }
    }

    private fun pararSonido() {
        try {
            player?.stop()
            player?.release()
        } catch (e: Exception) { }
        player = null
    }

    private fun subirVolumen() {
        try {
            val am = ctx.getSystemService(AudioManager::class.java)
            am.setStreamVolume(
                AudioManager.STREAM_ALARM,
                am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0
            )
        } catch (e: Exception) { }
    }
}
