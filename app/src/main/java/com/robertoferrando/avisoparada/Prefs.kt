package com.robertoferrando.avisoparada

import android.content.Context

/** Los dos viajes posibles. */
enum class Ruta(val clave: String, val titulo: String, val destino: String) {
    A_CASTELLON("cas", "Voy a entrenar", "Castellón"),
    A_CASA("casa", "Vuelvo a casa", "Almassora")
}

data class Parada(val lat: Double, val lon: Double, val nombre: String)

/** Configuración guardada en el móvil. */
class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("aviso_parada", Context.MODE_PRIVATE)

    fun parada(r: Ruta): Parada? {
        val lat = p.getString("${r.clave}_lat", null)?.toDoubleOrNull() ?: return null
        val lon = p.getString("${r.clave}_lon", null)?.toDoubleOrNull() ?: return null
        val nombre = p.getString("${r.clave}_nombre", null)?.takeIf { it.isNotBlank() } ?: r.destino
        return Parada(lat, lon, nombre)
    }

    fun guardarParada(r: Ruta, lat: Double, lon: Double) {
        p.edit()
            .putString("${r.clave}_lat", lat.toString())
            .putString("${r.clave}_lon", lon.toString())
            .apply()
    }

    fun nombreParada(r: Ruta): String = p.getString("${r.clave}_nombre", "") ?: ""
    fun guardarNombreParada(r: Ruta, nombre: String) {
        p.edit().putString("${r.clave}_nombre", nombre.trim()).apply()
    }

    /** Teléfonos que reciben los SMS. El primero es al que llama el botón AYUDA. */
    var contactos: List<String>
        get() = (p.getString("contactos", "") ?: "")
            .split("\n", ",", ";")
            .map { it.replace(" ", "").trim() }
            .filter { it.isNotEmpty() }
        set(v) = p.edit().putString("contactos", v.joinToString("\n")).apply()

    var nombreChico: String
        get() = p.getString("nombre_chico", "") ?: ""
        set(v) = p.edit().putString("nombre_chico", v.trim()).apply()

    /** Primer aviso ("prepárate"), en metros. */
    var aviso1: Int
        get() = p.getInt("aviso1", 1000)
        set(v) = p.edit().putInt("aviso1", v).apply()

    /** Segundo aviso ("pulsa el botón"), en metros. */
    var aviso2: Int
        get() = p.getInt("aviso2", 300)
        set(v) = p.edit().putInt("aviso2", v).apply()

    /** Primer aviso: cuántas paradas antes de la suya (paradas de la lista). */
    var avisoParadas: Int
        get() = p.getInt("aviso_paradas", 2)
        set(v) = p.edit().putInt("aviso_paradas", v).apply()

    var smsInicio: Boolean
        get() = p.getBoolean("sms_inicio", true)
        set(v) = p.edit().putBoolean("sms_inicio", v).apply()

    var smsLlegada: Boolean
        get() = p.getBoolean("sms_llegada", true)
        set(v) = p.edit().putBoolean("sms_llegada", v).apply()

    /** Cómo se le nombra en los SMS. */
    fun sujeto(): String = nombreChico.ifBlank { "El chaval" }
}
