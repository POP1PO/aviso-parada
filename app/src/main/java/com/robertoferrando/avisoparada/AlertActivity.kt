package com.robertoferrando.avisoparada

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Pantalla grande de aviso que aparece aunque el móvil esté bloqueado. */
class AlertActivity : Activity() {

    companion object {
        const val EXTRA_TEXTO = "texto"
    }

    private lateinit var txt: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(NARANJA)
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        col.poner(texto("🚌", 72f).apply { gravity = Gravity.CENTER }, 16)
        txt = texto("", 30f, negrita = true, color = 0xFFFFFFFF.toInt()).apply {
            gravity = Gravity.CENTER
        }
        col.poner(txt, 40)
        col.poner(boton("✔  ENTENDIDO", VERDE, 28f) {
            TripService.enviar(this, TripService.ACCION_ENTENDIDO)
            finish()
        }, 0)
        setContentView(col)
        mostrar(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        mostrar(intent)
    }

    private fun mostrar(i: Intent?) {
        txt.text = i?.getStringExtra(EXTRA_TEXTO) ?: "¡Atención a tu parada!"
    }
}
