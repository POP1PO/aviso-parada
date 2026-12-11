package com.robertoferrando.avisoparada

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.floor

private val AMARILLO = 0xFFFBC02D.toInt()
private val AZUL_LINEA = 0xFF1E88E5.toInt()
private val ROJO_BUS = 0xFFE53935.toInt()

/**
 * Esquema vertical de la línea (como los planos del metro), desde la parada donde sube
 * hasta la suya: amarillo = ya pasadas, rojo = dónde está el autobús, azul = las que faltan.
 */
class EsquemaLinea(ctx: Context) : LinearLayout(ctx) {

    private class Fila(val indice: Int, val punto: Punto, val texto: TextView, val vista: View)

    private val filas = mutableListOf<Fila>()
    private var clave = ""
    private var nombres: List<String> = emptyList()
    private var destino = -1

    init {
        orientation = VERTICAL
        background = context.fondoRedondeado(0xFFFFFFFF.toInt())
        setPadding(context.dp(8), context.dp(12), context.dp(12), context.dp(12))
    }

    /** Construye el esquema (solo si cambia el viaje). */
    fun preparar(ruta: Ruta, inicio: Int, destino: Int) {
        val nueva = "${ruta.name}-$inicio-$destino"
        if (nueva == clave) return
        clave = nueva
        this.destino = destino
        removeAllViews()
        filas.clear()
        val lista = Paradas.de(ruta)
        nombres = lista.map { it.nombre }
        for (i in inicio..destino) {
            val fila = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val punto = Punto(context).apply {
                primero = i == inicio
                ultimo = i == destino
                esDestino = i == destino
            }
            fila.addView(punto, LayoutParams(context.dp(48), context.dp(if (i == destino) 64 else 52)))
            val tv = context.texto(
                if (i == destino) "${lista[i].nombre}\n⬅ BAJAS AQUÍ" else lista[i].nombre,
                if (i == destino) 19f else 16f,
                negrita = i == destino
            )
            fila.addView(tv, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(fila, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            filas += Fila(i, punto, tv, fila)
        }
    }

    /** Pinta los colores según la posición del autobús. Devuelve la fila de la próxima parada. */
    fun actualizar(pos: Double): View? {
        val k = floor(pos).toInt()
        val t = pos - k
        var proxima: View? = null
        for (f in filas) {
            val i = f.indice
            val p = f.punto
            p.pasada = pos >= i + 0.02
            p.arribaPasado = pos >= i
            p.abajoPasado = pos >= i + 0.5
            // Autobús (punto rojo): en la mitad inferior de la fila k o en la superior de la k+1
            p.bus = when {
                t < 0.5 && i == k -> 0.5f + t.toFloat()
                t >= 0.5 && i == k + 1 -> 0.5f - (1 - t).toFloat()
                else -> -1f
            }
            p.invalidate()
            f.texto.setTextColor(if (p.pasada && i != destino) 0xFF9E9E9E.toInt() else 0xFF263238.toInt())
            if (!p.pasada && proxima == null) proxima = f.vista
        }
        return proxima ?: filas.lastOrNull()?.vista
    }

    /** El dibujo de cada parada: tramo de línea + círculo + autobús. */
    private class Punto(ctx: Context) : View(ctx) {
        var primero = false
        var ultimo = false
        var esDestino = false
        var pasada = false
        var arribaPasado = false
        var abajoPasado = false
        /** Posición vertical del autobús en esta fila (0..1), o -1 si no está aquí. */
        var bus = -1f

        private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        private val d = ctx.resources.displayMetrics.density

        override fun onDraw(c: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            pincel.strokeWidth = 8 * d
            pincel.style = Paint.Style.STROKE
            if (!primero) {
                pincel.color = if (arribaPasado) AMARILLO else AZUL_LINEA
                c.drawLine(cx, 0f, cx, cy, pincel)
            }
            if (!ultimo) {
                pincel.color = if (abajoPasado) AMARILLO else AZUL_LINEA
                c.drawLine(cx, cy, cx, height.toFloat(), pincel)
            }
            // Parada
            val r = (if (esDestino) 15 else 10) * d
            pincel.style = Paint.Style.FILL
            pincel.color = if (pasada) AMARILLO else AZUL_LINEA
            c.drawCircle(cx, cy, r, pincel)
            pincel.color = 0xFFFFFFFF.toInt()
            c.drawCircle(cx, cy, r * 0.45f, pincel)
            if (esDestino) {
                pincel.style = Paint.Style.STROKE
                pincel.strokeWidth = 3 * d
                pincel.color = ROJO_BUS
                c.drawCircle(cx, cy, r + 4 * d, pincel)
            }
            // Autobús
            if (bus >= 0f) {
                pincel.style = Paint.Style.FILL
                pincel.color = ROJO_BUS
                val by = bus * height
                c.drawCircle(cx, by, 13 * d, pincel)
                pincel.color = 0xFFFFFFFF.toInt()
                pincel.textSize = 14 * d
                pincel.textAlign = Paint.Align.CENTER
                pincel.typeface = Typeface.DEFAULT_BOLD
                c.drawText("🚌", cx, by + 5 * d, pincel)
            }
        }
    }
}
