package com.robertoferrando.avisoparada

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

// Pequeñas ayudas para construir la interfaz sin archivos XML

val VERDE = 0xFF2E7D32.toInt()
val AZUL = 0xFF1565C0.toInt()
val ROJO = 0xFFC62828.toInt()
val GRIS = 0xFF546E7A.toInt()
val NARANJA = 0xFFE65100.toInt()
val FONDO = 0xFFF4F6FA.toInt()

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.fondoRedondeado(color: Int, radioDp: Int = 20): GradientDrawable =
    GradientDrawable().apply {
        cornerRadius = dp(radioDp).toFloat()
        setColor(color)
    }

fun Context.boton(texto: String, color: Int, tam: Float = 18f, alPulsar: () -> Unit): Button =
    Button(this).apply {
        text = texto
        textSize = tam
        isAllCaps = false
        setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        background = fondoRedondeado(color, 16)
        val v = if (tam >= 22f) 26 else 12
        setPadding(dp(16), dp(v), dp(16), dp(v))
        setOnClickListener { alPulsar() }
    }

fun Context.texto(t: String, tam: Float = 16f, negrita: Boolean = false, color: Int = 0xFF263238.toInt()): TextView =
    TextView(this).apply {
        text = t
        textSize = tam
        setTextColor(color)
        if (negrita) setTypeface(typeface, Typeface.BOLD)
    }

fun LinearLayout.poner(v: View, margenAbajoDp: Int = 12) {
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
    lp.bottomMargin = context.dp(margenAbajoDp)
    addView(v, lp)
}

/** Mensaje bien visible (ventana con botón OK). Si no se puede mostrar, usa un toast. */
fun Context.aviso(msg: String) {
    val act = this as? android.app.Activity
    if (act != null && !act.isFinishing && !act.isDestroyed) {
        try {
            AlertDialog.Builder(act).setMessage(msg).setPositiveButton("OK", null).show()
                .findViewById<TextView>(android.R.id.message)?.textSize = 20f
            return
        } catch (e: Exception) { }
    }
    avisoCorto(msg)
}

/** Mensaje corto de progreso ("Buscando…"). */
fun Context.avisoCorto(msg: String) {
    try { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() } catch (e: Exception) { }
}

fun Context.confirmar(pregunta: String, siTexto: String = "Sí", alAceptar: () -> Unit) {
    AlertDialog.Builder(this)
        .setMessage(pregunta)
        .setPositiveButton(siTexto) { _, _ -> alAceptar() }
        .setNegativeButton("No", null)
        .show()
}
