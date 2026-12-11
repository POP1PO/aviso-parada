package com.robertoferrando.avisoparada

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Si la app se cierra por un error, lo guarda y lo enseña al abrirla otra vez. */
object Errores {
    private var instalado = false

    private fun archivo(ctx: Context) = File(ctx.filesDir, "ultimo_error.txt")

    fun instalar(ctx: Context) {
        if (instalado) return
        instalado = true
        val app = ctx.applicationContext
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            try {
                val info = app.packageManager.getPackageInfo(app.packageName, 0)
                archivo(app).writeText(
                    "Aviso Parada ${info.versionName} · Android ${Build.VERSION.RELEASE} · " +
                        "${Build.MANUFACTURER} ${Build.MODEL}\n\n" + e.stackTraceToString().take(6000)
                )
            } catch (x: Exception) { }
            anterior?.uncaughtException(hilo, e)
        }
    }

    fun mostrarSiHay(a: Activity) {
        val f = archivo(a)
        if (!f.exists()) return
        val texto = try { f.readText() } catch (e: Exception) { "" }
        f.delete()
        if (texto.isBlank()) return
        val tv = TextView(a).apply {
            text = texto
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(a.dp(16), a.dp(8), a.dp(16), a.dp(8))
        }
        AlertDialog.Builder(a)
            .setTitle("La app se cerró por un error")
            .setView(ScrollView(a).apply { addView(tv) })
            .setPositiveButton("Copiar") { _, _ ->
                a.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("error", texto))
                a.avisoCorto("Copiado. Pégalo en el chat con Claude.")
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }
}
