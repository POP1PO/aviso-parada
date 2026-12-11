package com.robertoferrando.avisoparada

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/** Mapa para elegir la parada: se mueve el mapa hasta que la cruz quede encima. */
class MapPickerActivity : Activity() {

    companion object {
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_TITULO = "titulo"
    }

    private lateinit var mapa: MapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = packageName
        Configuration.getInstance().osmdroidBasePath = java.io.File(filesDir, "osmdroid")
        Configuration.getInstance().osmdroidTileCache = java.io.File(cacheDir, "teselas")

        // Por defecto, centro de Castellón
        val lat = intent.getDoubleExtra(EXTRA_LAT, 39.9864)
        val lon = intent.getDoubleExtra(EXTRA_LON, -0.0513)

        mapa = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
            controller.setCenter(GeoPoint(lat, lon))
        }

        val raiz = FrameLayout(this)
        raiz.addView(mapa, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Cruz en el centro exacto del mapa
        raiz.addView(texto("✛", 44f, negrita = true, color = Color.RED).apply {
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        // Arriba: instrucciones + pegar coordenadas
        val arriba = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xEEFFFFFF.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        arriba.poner(texto(
            intent.getStringExtra(EXTRA_TITULO) ?: "Elegir parada", 18f, negrita = true), 4)
        arriba.poner(texto("Mueve el mapa hasta que la cruz roja quede justo sobre la parada.", 14f), 6)
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val campo = EditText(this).apply {
            hint = "o pega coordenadas: 39.98, -0.05"
            inputType = InputType.TYPE_CLASS_TEXT
            textSize = 14f
        }
        fila.addView(campo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        fila.addView(boton("Ir", AZUL, 14f) {
            val nums = Regex("-?\\d+(?:[.,]\\d+)?").findAll(campo.text.toString())
                .map { it.value.replace(',', '.').toDouble() }.toList()
            if (nums.size >= 2 && nums[0] in -90.0..90.0 && nums[1] in -180.0..180.0) {
                mapa.controller.setCenter(GeoPoint(nums[0], nums[1]))
                mapa.controller.setZoom(18.0)
            } else aviso("No entiendo esas coordenadas")
        })
        arriba.poner(fila, 0)
        raiz.addView(arriba, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        // Abajo: botones
        val abajo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(12), dp(12), dp(16))
        }
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        }
        abajo.addView(boton("📍 Mi posición", GRIS, 16f) {
            avisoCorto("Buscando tu posición…")
            Ubicacion.obtener(this) { loc ->
                if (loc != null) {
                    mapa.controller.setCenter(GeoPoint(loc.latitude, loc.longitude))
                    mapa.controller.setZoom(18.0)
                } else aviso("No se encontró la posición")
            }
        }, lp)
        abajo.addView(boton("✔ Usar este punto", VERDE, 16f) {
            val c = mapa.mapCenter
            setResult(RESULT_OK, Intent()
                .putExtra(EXTRA_LAT, c.latitude)
                .putExtra(EXTRA_LON, c.longitude))
            finish()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        raiz.addView(abajo, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        setContentView(raiz)
    }

    override fun onResume() {
        super.onResume()
        mapa.onResume()
    }

    override fun onPause() {
        mapa.onPause()
        super.onPause()
    }
}
