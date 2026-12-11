package com.robertoferrando.avisoparada

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

enum class Fase { EN_CAMINO, CERCA, MUY_CERCA, LLEGADO, PASADO }

/**
 * Estado que ve la pantalla principal.
 * Si el viaje va por paradas de la línea: inicio, destino y pos (posición en el recorrido).
 */
data class EstadoViaje(
    val ruta: Ruta, val fase: Fase, val texto: String,
    val inicio: Int = -1, val destino: Int = -1, val pos: Double = -1.0
)

/**
 * Servicio que sigue el GPS durante el viaje, con la pantalla apagada y el móvil en el bolsillo.
 */
class TripService : Service(), LocationListener {

    companion object {
        const val ACCION_INICIAR = "iniciar"
        const val ACCION_PARAR = "parar"
        const val ACCION_ENTENDIDO = "entendido"
        const val EXTRA_RUTA = "ruta"

        private const val CANAL_VIAJE = "viaje"
        private const val CANAL_AVISO = "aviso_fuerte"
        private const val NOTIF_VIAJE = 1
        private const val NOTIF_AVISO = 2

        /** Radio en el que se considera que el autobús está en la parada. */
        private const val RADIO_LLEGADA = 70f
        /** Cuánto se tiene que alejar (en metros) para pensar que se ha pasado. */
        private const val MARGEN_PASADO = 250f
        /** Velocidad mínima (m/s, unos 14 km/h) para saber que sigue en el autobús. */
        private const val VELOCIDAD_BUS = 4f
        private const val REPETIR_CADA_MS = 20_000L
        private const val MAX_REPETICIONES = 8
        private const val FIN_TRAS_LLEGAR_MS = 2 * 60_000L
        private const val DURACION_MAXIMA_MS = 3 * 60 * 60_000L

        @Volatile
        var estado: EstadoViaje? = null
            private set

        /** La pantalla principal se apunta aquí para ver el estado. */
        var oyente: ((EstadoViaje?) -> Unit)? = null

        fun iniciar(ctx: Context, ruta: Ruta) {
            val i = Intent(ctx, TripService::class.java)
                .setAction(ACCION_INICIAR)
                .putExtra(EXTRA_RUTA, ruta.name)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun enviar(ctx: Context, accion: String) {
            try {
                ctx.startService(Intent(ctx, TripService::class.java).setAction(accion))
            } catch (e: Exception) { }
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var player: AlertPlayer
    private lateinit var lm: LocationManager
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null

    private var ruta: Ruta = Ruta.A_CASA
    private var parada: Parada? = null
    private var fase = Fase.EN_CAMINO
    private var distMinima = Float.MAX_VALUE
    private var ultimaLoc: Location? = null
    /** Seguimiento por paradas (null si la parada no es de la lista: entonces va por metros). */
    private var seg: Seguimiento? = null
    private var smsInicioPendiente = false
    private var viajeActivo = false

    private var textoAviso = ""
    private var avisoFuerte = false
    private var repeticiones = 0

    private val repetidor = object : Runnable {
        override fun run() {
            if (repeticiones < MAX_REPETICIONES) {
                repeticiones++
                player.avisar(textoAviso, avisoFuerte)
                handler.postDelayed(this, REPETIR_CADA_MS)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        player = AlertPlayer(this)
        lm = getSystemService(LocationManager::class.java)
        crearCanales()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACCION_INICIAR -> {
                // Android exige llamar a startForeground enseguida tras startForegroundService
                if (!ponerEnPrimerPlano("Preparando el viaje…")) return START_NOT_STICKY
                val r = intent.getStringExtra(EXTRA_RUTA)
                    ?.let { n -> Ruta.values().firstOrNull { it.name == n } }
                if (r == null) {
                    pararServicio(); return START_NOT_STICKY
                }
                val reenviado = (flags and START_FLAG_REDELIVERY) != 0
                iniciarViaje(r, reenviado)
            }
            ACCION_PARAR -> terminar("Viaje cancelado.")
            ACCION_ENTENDIDO -> entendido()
            else -> if (!viajeActivo) stopSelf()
        }
        // Si el sistema mata el servicio, lo vuelve a arrancar con el mismo viaje
        return START_REDELIVER_INTENT
    }

    @SuppressLint("MissingPermission")
    private fun iniciarViaje(r: Ruta, reenviado: Boolean) {
        val p = prefs.parada(r)
        if (p == null || !Ubicacion.tienePermiso(this)) {
            pararServicio(); return
        }
        ruta = r
        parada = p
        fase = Fase.EN_CAMINO
        distMinima = Float.MAX_VALUE
        ultimaLoc = null
        val lista = Paradas.de(r)
        val idx = Seguimiento.indiceDe(lista, p.lat, p.lon)
        seg = if (idx > 0) Seguimiento(lista, idx) else null
        viajeActivo = true
        smsInicioPendiente = prefs.smsInicio && !reenviado
        handler.removeCallbacksAndMessages(null)


        try {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AvisoParada:viaje")
                .apply { acquire(DURACION_MAXIMA_MS) }
        } catch (e: Exception) { }

        lm.removeUpdates(this)
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 0f, this, Looper.getMainLooper())
        } catch (e: Exception) { }
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 0f, this, Looper.getMainLooper())
        } catch (e: Exception) { }

        // Seguridad: nunca sigue más de 3 horas
        handler.postDelayed({ terminar("Viaje terminado.") }, DURACION_MAXIMA_MS)

        if (!reenviado) player.hablar("Viaje empezado. Te avisaré cuando estés cerca de ${p.nombre}.")
        publicar("Buscando GPS…")
    }

    /** Pone el servicio en primer plano. Devuelve false si Android no lo permite. */
    private fun ponerEnPrimerPlano(texto: String): Boolean =
        try {
            val n = notifViaje(texto)
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(NOTIF_VIAJE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else
                startForeground(NOTIF_VIAJE, n)
            true
        } catch (e: Exception) {
            viajeActivo = false
            pararServicio()
            false
        }

    private fun pararServicio() {
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (e: Exception) { }
        estado = null
        handler.post { oyente?.invoke(null) }
        stopSelf()
    }

    override fun onLocationChanged(loc: Location) {
        if (!viajeActivo) return
        val p = parada ?: return

        // Si tenemos GPS reciente, ignoramos la ubicación por antenas (menos precisa)
        val anterior = ultimaLoc
        if (loc.provider == LocationManager.NETWORK_PROVIDER && anterior != null &&
            anterior.provider == LocationManager.GPS_PROVIDER && loc.time - anterior.time < 15_000
        ) return
        ultimaLoc = loc

        val res = FloatArray(1)
        Location.distanceBetween(loc.latitude, loc.longitude, p.lat, p.lon, res)
        val d = res[0]
        if (d < distMinima) distMinima = d
        val enMarcha = loc.hasSpeed() && loc.speed > VELOCIDAD_BUS
        val enlace = Sms.enlace(loc.latitude, loc.longitude)

        if (smsInicioPendiente) {
            smsInicioPendiente = false
            Sms.enviar(this, "[Aviso Parada] ${prefs.sujeto()} ha empezado el viaje (${ruta.titulo}) hacia ${p.nombre}. Ubicación: $enlace")
        }

        val sg = seg
        if (sg != null) porParadas(sg, loc, d, enMarcha, enlace, p)
        else porMetros(loc, d, enMarcha, enlace, p)
    }

    /** Avisos contando paradas por el recorrido de la línea (no se confunde en líneas circulares). */
    private fun porParadas(sg: Seguimiento, loc: Location, d: Float, enMarcha: Boolean, enlace: String, p: Parada) {
        val enRuta = sg.actualizar(loc.latitude, loc.longitude)
        if (!enRuta && sg.pos < 0) {
            publicar("Buscando el autobús en el recorrido…")
            return
        }
        val faltan = sg.faltan
        val nAviso = prefs.avisoParadas

        // 1º aviso: quedan N paradas
        if (fase == Fase.EN_CAMINO && faltan <= nAviso && faltan > 1.0) {
            fase = Fase.CERCA
            val n = kotlin.math.ceil(faltan).toInt()
            avisar("Prepárate. Quedan $n paradas para ${p.nombre}. Guarda tus cosas.", fuerte = false, repetir = false)
        }

        // 2º aviso: ha salido de la penúltima parada -> pulsa el botón
        if ((fase == Fase.EN_CAMINO || fase == Fase.CERCA) && sg.pos >= sg.destino - 1 + 0.15) {
            fase = Fase.MUY_CERCA
            avisar("¡Atención! Pulsa el botón de parada del autobús. Te bajas en la próxima parada: ${p.nombre}.", fuerte = true, repetir = true)
        }

        // Llegada
        // (la distancia en línea recta solo cuenta si ya va por el último tramo: evita confusiones en la línea circular)
        if (fase.ordinal < Fase.LLEGADO.ordinal &&
            ((d <= RADIO_LLEGADA && faltan < 1.0) || sg.pos >= sg.destino - 0.03)) {
            llegar(enlace, p)
        }

        // Bajado cerca de la parada (el GPS no pasó justo por el punto)
        if (fase == Fase.MUY_CERCA && bajadoCerca(loc, d, enlace, p)) return

        // Se ha pasado: el autobús ya ha dejado atrás su parada EN EL RECORRIDO
        if (fase != Fase.PASADO && sg.destino < sg.ultimo && sg.pos >= sg.destino + 0.35 && enMarcha) {
            pasado(enlace, p)
        }

        publicar(textoParadas(sg, p), sg)
    }

    /** Avisos por distancia en línea recta (solo si la parada no es de la lista). */
    private fun porMetros(loc: Location, d: Float, enMarcha: Boolean, enlace: String, p: Parada) {
        if (fase == Fase.EN_CAMINO && d <= prefs.aviso1) {
            fase = Fase.CERCA
            avisar("Prepárate. Tu parada, ${p.nombre}, está cerca. Guarda tus cosas.", fuerte = false, repetir = false)
        }
        if ((fase == Fase.EN_CAMINO || fase == Fase.CERCA) && d <= prefs.aviso2) {
            fase = Fase.MUY_CERCA
            avisar("¡Atención! Pulsa el botón de parada del autobús. Te bajas en la próxima parada.", fuerte = true, repetir = true)
        }
        if (fase.ordinal < Fase.LLEGADO.ordinal && d <= RADIO_LLEGADA) llegar(enlace, p)
        if (fase == Fase.MUY_CERCA && bajadoCerca(loc, d, enlace, p)) return
        if (fase != Fase.PASADO && distMinima <= prefs.aviso2 && d > distMinima + MARGEN_PASADO && enMarcha) {
            pasado(enlace, p)
        }
        publicar(textoMetros(d))
    }

    private fun llegar(enlace: String, p: Parada) {
        fase = Fase.LLEGADO
        avisar("Ya estás en tu parada. ¡Bájate ahora!", fuerte = true, repetir = false)
        if (prefs.smsLlegada)
            Sms.enviar(this, "[Aviso Parada] ${prefs.sujeto()} ha llegado a la parada ${p.nombre}. Ubicación: $enlace")
        handler.postDelayed({
            if (fase == Fase.LLEGADO) terminar("Has llegado. ¡Muy bien!")
        }, FIN_TRAS_LLEGAR_MS)
    }

    /** Estuvo muy cerca de la parada y ahora se aleja andando despacio: ya se ha bajado. */
    private fun bajadoCerca(loc: Location, d: Float, enlace: String, p: Parada): Boolean {
        if (distMinima <= 150f && d > distMinima + 120f && loc.hasSpeed() && loc.speed < 2.5f) {
            fase = Fase.LLEGADO
            if (prefs.smsLlegada)
                Sms.enviar(this, "[Aviso Parada] ${prefs.sujeto()} se ha bajado cerca de la parada ${p.nombre}. Ubicación: $enlace")
            terminar("Has llegado. ¡Muy bien!")
            return true
        }
        return false
    }

    private fun pasado(enlace: String, p: Parada) {
        fase = Fase.PASADO
        avisar(
            "Te has pasado la parada. No pasa nada. Pulsa el botón de parada, bájate en la siguiente y pulsa el botón rojo de ayuda.",
            fuerte = true, repetir = true
        )
        handler.postDelayed({
            if (fase == Fase.PASADO) terminar("Viaje terminado.")
        }, 30 * 60_000L)
        Sms.enviar(this, "[Aviso Parada] ATENCIÓN: parece que ${prefs.sujeto()} se ha pasado la parada ${p.nombre}. Ubicación: $enlace")
    }

    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    private fun textoParadas(sg: Seguimiento, p: Parada): String {
        val n = kotlin.math.ceil(sg.faltan).toInt().coerceAtLeast(0)
        return when (fase) {
            Fase.EN_CAMINO -> "Quedan $n paradas para ${p.nombre}.\nPuedes guardar el móvil, yo te aviso."
            Fase.CERCA -> "¡Prepárate! Quedan $n paradas para ${p.nombre}."
            Fase.MUY_CERCA -> "¡Pulsa el botón de parada!\nTe bajas en la próxima: ${p.nombre}."
            Fase.LLEGADO -> "Estás en ${p.nombre}. ¡Bájate!"
            Fase.PASADO -> "Te has pasado la parada.\nBájate en la siguiente y pulsa AYUDA."
        }
    }

    private fun textoMetros(d: Float): String {
        val distancia = if (d >= 1000) String.format(Locale("es", "ES"), "%.1f km", d / 1000f)
        else "${d.toInt()} m"
        val nombre = parada?.nombre ?: ""
        return when (fase) {
            Fase.EN_CAMINO -> "Faltan $distancia para $nombre.\nPuedes guardar el móvil, yo te aviso."
            Fase.CERCA -> "¡Prepárate! Faltan $distancia para $nombre."
            Fase.MUY_CERCA -> "¡Pulsa el botón de parada!\nFaltan $distancia."
            Fase.LLEGADO -> "Estás en $nombre. ¡Bájate!"
            Fase.PASADO -> "Te has pasado la parada.\nBájate en la siguiente y pulsa AYUDA."
        }
    }

    private fun avisar(texto: String, fuerte: Boolean, repetir: Boolean) {
        handler.removeCallbacks(repetidor)
        textoAviso = texto
        avisoFuerte = fuerte
        repeticiones = 0
        player.avisar(texto, fuerte)
        if (repetir) handler.postDelayed(repetidor, REPETIR_CADA_MS)
        mostrarAvisoEnPantalla(texto)
    }

    private fun entendido() {
        if (!viajeActivo) {
            stopSelf(); return
        }
        handler.removeCallbacks(repetidor)
        player.callar()
        getSystemService(NotificationManager::class.java).cancel(NOTIF_AVISO)
    }

    private fun mostrarAvisoEnPantalla(texto: String) {
        val abrir = Intent(this, AlertActivity::class.java)
            .putExtra(AlertActivity.EXTRA_TEXTO, texto)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val piAbrir = PendingIntent.getActivity(
            this, 2, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val piOk = PendingIntent.getService(
            this, 3, Intent(this, TripService::class.java).setAction(ACCION_ENTENDIDO),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CANAL_AVISO)
            .setSmallIcon(R.drawable.ic_bus)
            .setContentTitle("¡Aviso de parada!")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(piAbrir, true)
            .setContentIntent(piAbrir)
            .addAction(0, "ENTENDIDO", piOk)
            .setAutoCancel(true)
            .build()
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_AVISO, n)
        } catch (e: Exception) { }
        // Intento extra de abrir la pantalla de aviso (Android puede bloquearlo; entonces vale la notificación)
        try { startActivity(abrir) } catch (e: Exception) { }
    }

    private fun publicar(texto: String, sg: Seguimiento? = seg) {
        val e = if (sg != null && sg.pos >= 0)
            EstadoViaje(ruta, fase, texto, sg.inicio, sg.destino, sg.pos)
        else EstadoViaje(ruta, fase, texto)
        estado = e
        handler.post { oyente?.invoke(e) }
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_VIAJE, notifViaje(texto))
        } catch (ex: Exception) { }
    }

    private fun notifViaje(texto: String): Notification {
        val piAbrir = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val piParar = PendingIntent.getService(
            this, 1, Intent(this, TripService::class.java).setAction(ACCION_PARAR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CANAL_VIAJE)
            .setSmallIcon(R.drawable.ic_bus)
            .setContentTitle("${ruta.titulo} → ${parada?.nombre ?: ruta.destino}")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(piAbrir)
            .addAction(0, "Parar viaje", piParar)
            .build()
    }

    private fun terminar(mensaje: String) {
        if (!viajeActivo) {
            stopSelf(); return
        }
        viajeActivo = false
        lm.removeUpdates(this)
        handler.removeCallbacksAndMessages(null)
        player.callar()
        player.hablar(mensaje)
        estado = null
        oyente?.invoke(null)
        getSystemService(NotificationManager::class.java).cancel(NOTIF_AVISO)
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        // Espera a que termine de hablar antes de cerrarse
        handler.postDelayed({ stopSelf() }, 5000)
    }

    override fun onDestroy() {
        try { lm.removeUpdates(this) } catch (e: Exception) { }
        handler.removeCallbacksAndMessages(null)
        player.liberar()
        try { wakeLock?.let { if (it.isHeld) it.release() } } catch (e: Exception) { }
        estado = null
        oyente?.invoke(null)
        super.onDestroy()
    }

    private fun crearCanales() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL_VIAJE, "Viaje en curso", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_AVISO, "Avisos de parada", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)      // el sonido lo pone la app (canal de alarma)
                enableVibration(false)    // la vibración la pone la app
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }
}
