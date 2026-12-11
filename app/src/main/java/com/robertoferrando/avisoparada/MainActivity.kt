package com.robertoferrando.avisoparada

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    private val prefs by lazy { Prefs(this) }
    private lateinit var txtEstado: TextView
    private lateinit var btnIda: Button
    private lateinit var btnVuelta: Button
    private lateinit var btnParar: Button
    private lateinit var btnActualizar: Button
    private lateinit var esquema: EsquemaLinea
    private lateinit var scroll: ScrollView
    private var ultimaFilaVista: View? = null
    private var nuevaVersion: Actualizador.Version? = null
    private var yaBuscado = false

    companion object {
        /** Evita el bucle de permisos: solo se piden una vez cada vez que se abre la app. */
        private var permisosPedidos = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Errores.instalar(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        // Cabecera: título + botón de configuración (protegido con PIN)
        val cabecera = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cabecera.addView(texto("🚌  Aviso Parada", 28f, negrita = true, color = AZUL),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cabecera.addView(boton("⚙", GRIS, 26f) { Pin.pedir(this) {
            startActivity(Intent(this, SettingsActivity::class.java))
        } }.apply { setPadding(dp(18), dp(10), dp(18), dp(10)) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(64)))
        col.poner(cabecera, 16)

        txtEstado = texto("", 20f).apply {
            background = fondoRedondeado(0xFFFFFFFF.toInt())
            setPadding(dp(18), dp(18), dp(18), dp(18))
            gravity = Gravity.CENTER
        }
        col.poner(txtEstado, 12)

        esquema = EsquemaLinea(this).apply { visibility = View.GONE }
        col.poner(esquema, 16)

        btnIda = boton("🏃  Voy a entrenar\n(me bajo en Castellón)", VERDE, 24f) { empezar(Ruta.A_CASTELLON) }
        btnVuelta = boton("🏠  Vuelvo a casa\n(me bajo en Almassora)", AZUL, 24f) { empezar(Ruta.A_CASA) }
        btnParar = boton("⏹  Parar viaje", GRIS, 20f) {
            confirmar("¿Seguro que quieres parar el viaje?") {
                TripService.enviar(this, TripService.ACCION_PARAR)
            }
        }
        col.poner(btnIda, 16)
        col.poner(btnVuelta, 16)
        col.poner(btnParar, 16)

        col.poner(boton("🆘  AYUDA", ROJO, 26f) {
            val quien = prefs.contactos.firstOrNull() ?: "nadie (no hay teléfonos)"
            confirmar("¿Pedir ayuda?\n\nSe enviará tu ubicación por SMS y se llamará a $quien.", "Sí, pedir ayuda") {
                pedirAyuda()
            }
        }, 32)


        btnActualizar = boton("⬇  Actualizar app", NARANJA, 18f) {
            nuevaVersion?.let { Actualizador.instalar(this, it) }
        }.apply { visibility = View.GONE }
        col.poner(btnActualizar, 16)

        col.poner(texto("Roberto Ferrando", 11f, color = 0xFF9E9E9E.toInt()).apply {
            gravity = Gravity.CENTER
        }, 0)

        scroll = ScrollView(this).apply {
            setBackgroundColor(FONDO)
            addView(col)
        }
        setContentView(scroll)
        Errores.mostrarSiHay(this)
    }

    override fun onResume() {
        super.onResume()
        if (!permisosPedidos) {
            permisosPedidos = true
            pedirPermisos()
        }
        TripService.oyente = { e -> runOnUiThread { actualizar(e) } }
        actualizar(TripService.estado)
        // Busca versión nueva una vez por apertura, nunca durante un viaje
        if (!yaBuscado && TripService.estado == null) {
            yaBuscado = true
            Actualizador.buscar(this) { v ->
                nuevaVersion = v
                if (v != null) {
                    btnActualizar.text = "⬇  Actualizar app (${v.nombre})"
                    btnActualizar.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onPause() {
        TripService.oyente = null
        super.onPause()
    }

    private fun actualizar(e: EstadoViaje?) {
        if (e == null) {
            val faltan = Ruta.values().filter { prefs.parada(it) == null }
            txtEstado.text = if (faltan.isEmpty()) "Elige tu viaje 👇"
            else "Falta configurar la parada de: ${faltan.joinToString { it.destino }}"
            btnIda.visibility = View.VISIBLE
            btnVuelta.visibility = View.VISIBLE
            btnParar.visibility = View.GONE
            esquema.visibility = View.GONE
            ultimaFilaVista = null
        } else {
            txtEstado.text = "${e.ruta.titulo}\n\n${e.texto}"
            if (e.destino >= 0 && e.pos >= 0) {
                esquema.preparar(e.ruta, e.inicio, e.destino)
                esquema.visibility = View.VISIBLE
                val fila = esquema.actualizar(e.pos)
                // Desplaza la pantalla para que se vea por dónde va
                if (fila != null && fila !== ultimaFilaVista) {
                    ultimaFilaVista = fila
                    scroll.post {
                        val y = esquema.top + fila.top - scroll.height / 3
                        scroll.smoothScrollTo(0, y.coerceAtLeast(0))
                    }
                }
            } else esquema.visibility = View.GONE
            btnIda.visibility = View.GONE
            btnVuelta.visibility = View.GONE
            btnParar.visibility = View.VISIBLE
        }
    }

    private fun empezar(r: Ruta) {
        if (!Ubicacion.tienePermiso(this)) {
            AlertDialog.Builder(this)
                .setMessage("Falta el permiso de UBICACIÓN.\n\nPulsa «Abrir ajustes» → Permisos → Ubicación → «Permitir solo mientras se usa la app» y activa «Ubicación precisa».")
                .setPositiveButton("Abrir ajustes") { _, _ ->
                    try {
                        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")))
                    } catch (e: Exception) { }
                }
                .setNegativeButton("Cerrar", null)
                .show()
            return
        }
        if (prefs.parada(r) == null) {
            aviso("Falta configurar la parada de ${r.destino}. Pídeselo a un adulto."); return
        }
        if (TripService.estado != null) {
            aviso("Ya hay un viaje en marcha"); return
        }
        TripService.iniciar(this, r)
        txtEstado.text = "${r.titulo}\n\nBuscando GPS…"
        btnIda.visibility = View.GONE
        btnVuelta.visibility = View.GONE
        btnParar.visibility = View.VISIBLE
    }

    private fun pedirAyuda() {
        avisoCorto("Pidiendo ayuda… buscando tu ubicación")
        Ubicacion.obtener(this) { loc ->
            val enlace = loc?.let { Sms.enlace(it.latitude, it.longitude) } ?: "(no disponible)"
            val n = Sms.enviar(this, "[Aviso Parada] ${prefs.sujeto()} pide AYUDA. Ubicación: $enlace")
            aviso(if (n > 0) "Aviso enviado a $n teléfono(s)" else Sms.explicarFallo())
            llamar()
        }
    }

    private fun llamar() {
        val numero = prefs.contactos.firstOrNull() ?: return
        val puedeLlamar = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val accion = if (puedeLlamar) Intent.ACTION_CALL else Intent.ACTION_DIAL
        try {
            startActivity(Intent(accion, Uri.parse("tel:$numero")))
        } catch (e: Exception) {
            aviso("No se pudo llamar")
        }
    }

    private fun pedirPermisos() {
        val lista = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= 33) lista.add(Manifest.permission.POST_NOTIFICATIONS)
        val faltan = lista.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (faltan.isNotEmpty()) requestPermissions(faltan.toTypedArray(), 1)
    }
}
