package com.robertoferrando.avisoparada

import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Configuración (solo para adultos: se entra manteniendo pulsado). */
class SettingsActivity : Activity() {

    private val prefs by lazy { Prefs(this) }
    private lateinit var campoNombre: EditText
    private lateinit var campoContactos: EditText
    private lateinit var campoAvisoParadas: EditText
    private lateinit var campoAviso1: EditText
    private lateinit var campoAviso2: EditText
    private lateinit var chkInicio: CheckBox
    private lateinit var chkLlegada: CheckBox
    private val camposParada = mutableMapOf<Ruta, EditText>()
    private val textosParada = mutableMapOf<Ruta, TextView>()
    private var jugadorPrueba: AlertPlayer? = null
    private lateinit var txtPermisos: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(28))
        }

        col.poner(texto("⚙  Configuración", 26f, negrita = true, color = AZUL), 16)

        // --- Avisos por SMS ---
        col.poner(titulo("Avisos por SMS"), 6)
        col.poner(texto("Nombre del chaval (aparece en los SMS):", 14f), 2)
        campoNombre = EditText(this).apply {
            setText(prefs.nombreChico)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        col.poner(campoNombre, 10)
        col.poner(texto("Teléfonos que reciben los avisos (uno por línea o separados por comas). El primero es al que llama el botón AYUDA:", 14f), 2)
        campoContactos = EditText(this).apply {
            setText(prefs.contactos.joinToString("\n"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP
            isSingleLine = false
        }
        col.poner(campoContactos, 8)
        chkInicio = CheckBox(this).apply { text = "Enviar SMS al empezar el viaje"; isChecked = prefs.smsInicio }
        chkLlegada = CheckBox(this).apply { text = "Enviar SMS al llegar a la parada"; isChecked = prefs.smsLlegada }
        col.poner(chkInicio, 0)
        col.poner(chkLlegada, 6)
        col.poner(texto("(Si se pasa de parada o pulsa AYUDA, el SMS se envía siempre.)", 12f, color = GRIS), 18)

        // --- Paradas ---
        for (r in Ruta.values()) {
            col.poner(titulo("Parada donde se baja: ${r.titulo} (${r.destino})"), 6)
            val info = texto("", 14f, color = GRIS)
            textosParada[r] = info
            col.poner(info, 6)
            col.poner(texto("Nombre de la parada (lo dice la voz):", 14f), 2)
            val campo = EditText(this).apply {
                setText(prefs.nombreParada(r))
                hint = r.destino
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            camposParada[r] = campo
            col.poner(campo, 8)
            col.poner(boton("📋  Elegir de la lista de paradas (línea L3)", VERDE) { elegirDeLista(r) }, 8)
            col.poner(boton("🗺  Elegir en el mapa", AZUL) { abrirMapa(r) }, 8)
            col.poner(boton("📍  Guardar mi posición actual (estando en la parada)", GRIS, 15f) {
                guardarPosicionActual(r)
            }, 20)
        }
        refrescarParadas()

        // --- Distancias ---
        col.poner(titulo("Avisos"), 6)
        col.poner(texto("1º aviso «Prepárate»: cuántas paradas antes de la suya:", 14f), 2)
        campoAvisoParadas = numero(prefs.avisoParadas)
        col.poner(campoAvisoParadas, 4)
        col.poner(texto("El 2º aviso «Pulsa el botón» suena al salir de la parada anterior a la suya.", 13f, color = GRIS), 14)
        col.poner(texto("Solo si la parada se marcó con el mapa o con «mi posición» (fuera de la lista), se avisa por metros:", 13f, color = GRIS), 6)
        col.poner(texto("1º aviso «Prepárate» (metros antes de la parada):", 14f), 2)
        campoAviso1 = numero(prefs.aviso1)
        col.poner(campoAviso1, 8)
        col.poner(texto("2º aviso «Pulsa el botón» (metros antes de la parada):", 14f), 2)
        campoAviso2 = numero(prefs.aviso2)
        col.poner(campoAviso2, 20)

        // --- Pruebas y permisos ---
        col.poner(titulo("Pruebas y permisos"), 8)
        txtPermisos = texto("", 15f).apply {
            background = fondoRedondeado(0xFFFFFFFF.toInt(), 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        col.poner(txtPermisos, 8)
        col.poner(boton("🔊  Probar aviso (sonido + vibración + voz)", NARANJA, 15f) {
            val p = jugadorPrueba ?: AlertPlayer(this).also { jugadorPrueba = it }
            p.avisar("Esto es una prueba. Pulsa el botón de parada.", true)
        }, 8)
        col.poner(boton("✉  Enviar SMS de prueba", NARANJA, 15f) {
            guardar()
            val n = Sms.enviar(this, "[Aviso Parada] SMS de prueba. Si te llega, funciona.")
            aviso(if (n > 0) "Enviado a $n teléfono(s)" else "No se envió: revisa teléfonos y permiso de SMS")
        }, 8)
        if (Build.VERSION.SDK_INT >= 34) {
            col.poner(boton("📱  Permitir avisos a pantalla completa", GRIS, 15f) {
                val nm = getSystemService(NotificationManager::class.java)
                if (nm.canUseFullScreenIntent()) aviso("Ya está permitido ✔")
                else abrirAjuste(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:$packageName")))
            }, 8)
        }
        col.poner(boton("🔋  Quitar ahorro de batería para esta app", GRIS, 15f) {
            val pm = getSystemService(PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) aviso("Ya está quitado ✔")
            else abrirAjuste(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")))
        }, 8)
        col.poner(boton("⚙  Ajustes de la app (permisos, batería…)", GRIS, 15f) {
            abrirAjuste(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")))
        }, 20)

        col.poner(boton("⬇  Buscar actualizaciones", AZUL, 15f) {
            avisoCorto("Buscando…")
            Actualizador.buscar(this) { v ->
                if (v == null) aviso("Ya tienes la última versión (o no hay internet)")
                else confirmar("Hay una versión nueva: ${v.nombre}.\n¿Descargar e instalar?", "Actualizar") {
                    Actualizador.instalar(this, v)
                }
            }
        }, 8)
        col.poner(boton("🔒  Cambiar PIN de la configuración", GRIS, 15f) {
            Pin.crear(this, "Cambiar PIN")
        }, 20)

        col.poner(boton("💾  Guardar y volver", VERDE, 20f) {
            guardar(); avisoCorto("Guardado ✔"); finish()
        }, 20)

        col.poner(texto("Aviso Parada · Roberto Ferrando", 11f, color = 0xFF9E9E9E.toInt()).apply {
            gravity = Gravity.CENTER
        }, 0)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(FONDO)
            addView(col)
        })
    }

    override fun onResume() {
        super.onResume()
        refrescarPermisos()
    }

    private fun refrescarPermisos() {
        fun ok(p: String) = androidx.core.content.ContextCompat.checkSelfPermission(this, p) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val lineas = mutableListOf(
            (if (ok(android.Manifest.permission.ACCESS_FINE_LOCATION)) "✔" else "❌") + " Ubicación precisa",
            (if (ok(android.Manifest.permission.SEND_SMS)) "✔" else "❌") + " SMS",
            (if (ok(android.Manifest.permission.CALL_PHONE)) "✔" else "❌") + " Llamadas"
        )
        if (Build.VERSION.SDK_INT >= 33)
            lineas += (if (ok(android.Manifest.permission.POST_NOTIFICATIONS)) "✔" else "❌") + " Notificaciones"
        var txt = "Permisos:\n" + lineas.joinToString("\n")
        if (!ok(android.Manifest.permission.SEND_SMS))
            txt += "\n\nSi el permiso de SMS no se puede activar: Ajustes de la app → menú ⋮ (arriba a la derecha) → «Permitir ajustes restringidos». Después activa SMS en Permisos."
        txtPermisos.text = txt
    }

    override fun onPause() {
        guardar()
        super.onPause()
    }

    override fun onDestroy() {
        jugadorPrueba?.liberar()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val r = Ruta.values().getOrNull(requestCode - 100) ?: return
        if (resultCode == RESULT_OK && data != null) {
            prefs.guardarParada(
                r,
                data.getDoubleExtra(MapPickerActivity.EXTRA_LAT, 0.0),
                data.getDoubleExtra(MapPickerActivity.EXTRA_LON, 0.0)
            )
            refrescarParadas()
            aviso("Parada de ${r.destino} guardada ✔")
        }
    }

    private fun abrirMapa(r: Ruta) {
        val i = Intent(this, MapPickerActivity::class.java)
            .putExtra(MapPickerActivity.EXTRA_TITULO, "Parada: ${r.titulo} (${r.destino})")
        val p = prefs.parada(r)
        if (p != null) {
            i.putExtra(MapPickerActivity.EXTRA_LAT, p.lat).putExtra(MapPickerActivity.EXTRA_LON, p.lon)
        } else if (r == Ruta.A_CASA) {
            // Centro aproximado de Almassora, solo para abrir el mapa cerca
            i.putExtra(MapPickerActivity.EXTRA_LAT, 39.9470).putExtra(MapPickerActivity.EXTRA_LON, -0.0600)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(i, 100 + r.ordinal)
    }

    private fun elegirDeLista(r: Ruta) {
        val lista = Paradas.de(r)
        val nombres = lista.mapIndexed { i, p -> "${i + 1}. ${p.nombre}" }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("¿Dónde se baja? (${r.titulo})")
            .setItems(nombres) { _, i ->
                val p = lista[i]
                prefs.guardarParada(r, p.lat, p.lon)
                prefs.guardarNombreParada(r, p.nombre)
                camposParada[r]?.setText(p.nombre)
                refrescarParadas()
                aviso("Parada guardada ✔\n${p.nombre}")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun guardarPosicionActual(r: Ruta) {
        avisoCorto("Buscando tu posición… espera unos segundos")
        Ubicacion.obtener(this) { loc ->
            if (loc == null) {
                aviso("No se encontró la posición. Sal al exterior y prueba otra vez.")
            } else {
                prefs.guardarParada(r, loc.latitude, loc.longitude)
                refrescarParadas()
                aviso("Parada de ${r.destino} guardada ✔ (precisión ±${loc.accuracy.toInt()} m)")
            }
        }
    }

    private fun refrescarParadas() {
        for (r in Ruta.values()) {
            val p = prefs.parada(r)
            textosParada[r]?.text = if (p == null) "❌ Sin configurar"
            else String.format(Locale.US, "✔ Guardada: %.5f, %.5f", p.lat, p.lon)
        }
    }

    private fun guardar() {
        prefs.nombreChico = campoNombre.text.toString()
        prefs.contactos = campoContactos.text.toString().split("\n")
        prefs.smsInicio = chkInicio.isChecked
        prefs.smsLlegada = chkLlegada.isChecked
        val a1 = campoAviso1.text.toString().toIntOrNull()?.coerceIn(200, 5000) ?: 1000
        val a2 = campoAviso2.text.toString().toIntOrNull()?.coerceIn(100, 2000) ?: 300
        prefs.aviso1 = maxOf(a1, a2 + 100)
        prefs.avisoParadas = campoAvisoParadas.text.toString().toIntOrNull()?.coerceIn(2, 6) ?: 2
        prefs.aviso2 = a2
        camposParada.forEach { (r, campo) -> prefs.guardarNombreParada(r, campo.text.toString()) }
    }

    private fun titulo(t: String): TextView =
        texto(t, 18f, negrita = true, color = 0xFF263238.toInt()).apply {
            setPadding(0, dp(8), 0, 0)
        }

    private fun numero(valor: Int): EditText = EditText(this).apply {
        setText(valor.toString())
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    private fun abrirAjuste(i: Intent) {
        try { startActivity(i) } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } catch (e2: Exception) { aviso("No se pudo abrir el ajuste") }
        }
    }
}
