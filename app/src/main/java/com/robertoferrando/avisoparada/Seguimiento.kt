package com.robertoferrando.avisoparada

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Sigue al autobús por el recorrido de la línea, parada a parada y siempre hacia delante.
 *
 * La posición se guarda como un número "pos": la parte entera es la última parada pasada
 * y la parte decimal lo recorrido del tramo hasta la siguiente (ej. 7.4 = pasada la parada 7,
 * al 40 % del camino hacia la 8). Solo se miran los tramos siguientes al actual, así que una
 * parada que está cerca en línea recta pero lejos en el recorrido (línea circular) no confunde.
 */
class Seguimiento(val paradas: List<Parada>, val destino: Int) {

    /** Posición en el recorrido (-1 = aún no localizado). */
    var pos: Double = -1.0
        private set

    /** Parada donde ha subido (la más cercana al empezar). */
    var inicio: Int = 0
        private set

    val ultimo: Int get() = paradas.size - 1

    /** Paradas que faltan hasta la suya (0 = ha llegado). */
    val faltan: Double get() = if (pos < 0) Double.MAX_VALUE else destino - pos

    private val lat0 = paradas.map { it.lat }.average()
    private val lon0 = paradas.map { it.lon }.average()
    private val kx = 111_320.0 * cos(Math.toRadians(lat0))
    private val ky = 110_540.0

    private fun x(lon: Double) = (lon - lon0) * kx
    private fun y(lat: Double) = (lat - lat0) * ky

    /** Proyecta el punto sobre el tramo k→k+1. Devuelve (distancia en metros, fracción 0..1). */
    private fun proyectar(k: Int, lat: Double, lon: Double): Pair<Double, Double> {
        val a = paradas[k]; val b = paradas[k + 1]
        val ax = x(a.lon); val ay = y(a.lat)
        val bx = x(b.lon); val by = y(b.lat)
        val px = x(lon); val py = y(lat)
        val dx = bx - ax; val dy = by - ay
        val l2 = dx * dx + dy * dy
        var t = if (l2 > 0) ((px - ax) * dx + (py - ay) * dy) / l2 else 0.0
        t = t.coerceIn(0.0, 1.0)
        val cx = ax + t * dx; val cy = ay + t * dy
        val d = sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
        return Pair(d, t)
    }

    /**
     * Actualiza con una posición GPS. Devuelve false si el punto está fuera del recorrido
     * (por ejemplo, aún no ha subido o el GPS falla mucho).
     */
    fun actualizar(lat: Double, lon: Double): Boolean {
        if (paradas.size < 2) return false

        if (pos < 0) {
            // Primera vez: busca el tramo más cercano entre el principio y su parada
            val hasta = (destino).coerceIn(1, ultimo)
            var mejor = -1; var mejorD = Double.MAX_VALUE; var mejorT = 0.0
            for (k in 0 until hasta) {
                val (d, t) = proyectar(k, lat, lon)
                if (d < mejorD) { mejorD = d; mejor = k; mejorT = t }
            }
            if (mejor < 0 || mejorD > 300) return false
            pos = mejor + mejorT
            inicio = if (mejorT < 0.5) mejor else mejor + 1
            if (inicio > destino) inicio = destino
            return true
        }

        // Después: solo los próximos tramos (máx. 4 por delante), nunca hacia atrás
        val desde = floor(pos).toInt().coerceIn(0, ultimo - 1)
        val hasta = (desde + 4).coerceAtMost(ultimo - 1)
        var mejorD = Double.MAX_VALUE; var nuevo = pos
        for (k in desde..hasta) {
            val (d, t) = proyectar(k, lat, lon)
            if (d < mejorD) { mejorD = d; nuevo = k + t }
        }
        if (mejorD > 200) return false
        if (nuevo > pos) pos = nuevo
        return true
    }

    companion object {
        /** Busca en la lista la parada guardada (a menos de 40 m). Devuelve su índice o -1. */
        fun indiceDe(paradas: List<Parada>, lat: Double, lon: Double): Int {
            val r = FloatArray(1)
            var mejor = -1; var mejorD = Float.MAX_VALUE
            paradas.forEachIndexed { i, p ->
                android.location.Location.distanceBetween(lat, lon, p.lat, p.lon, r)
                // Si la parada está repetida (inicio y final), nos quedamos con la última
                if (r[0] < 40f && r[0] <= mejorD) { mejorD = r[0]; mejor = i }
            }
            return mejor
        }
    }
}
