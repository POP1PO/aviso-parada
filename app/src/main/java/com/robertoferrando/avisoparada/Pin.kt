package com.robertoferrando.avisoparada

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import java.security.MessageDigest
import java.security.SecureRandom

/** PIN de la configuración. Se guarda cifrado (hash con sal), nunca en claro. */
object Pin {
    private const val ARCHIVO = "aviso_parada_pin"

    private fun hash(sal: String, pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest((sal + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun existe(ctx: Context): Boolean =
        ctx.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).contains("hash")

    fun guardar(ctx: Context, pin: String) {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val sal = bytes.joinToString("") { "%02x".format(it) }
        ctx.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit()
            .putString("sal", sal).putString("hash", hash(sal, pin)).apply()
    }

    fun comprobar(ctx: Context, pin: String): Boolean {
        val p = ctx.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
        val sal = p.getString("sal", null) ?: return false
        return hash(sal, pin) == p.getString("hash", null)
    }

    private fun campo(a: Activity, pista: String) = EditText(a).apply {
        hint = pista
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        textSize = 26f
        gravity = Gravity.CENTER
    }

    /** Pide el PIN (o lo crea la primera vez) y, si es correcto, ejecuta alAcertar. */
    fun pedir(a: Activity, alAcertar: () -> Unit) {
        if (!existe(a)) crear(a, "Crea un PIN para la configuración", alAcertar)
        else {
            val c = campo(a, "PIN")
            AlertDialog.Builder(a)
                .setTitle("Introduce el PIN")
                .setView(caja(a, c))
                .setPositiveButton("Entrar") { _, _ ->
                    if (comprobar(a, c.text.toString())) alAcertar()
                    else a.aviso("PIN incorrecto")
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    /** Crea o cambia el PIN (de 4 a 8 cifras, escrito dos veces). */
    fun crear(a: Activity, titulo: String, alTerminar: () -> Unit = {}) {
        val c1 = campo(a, "PIN nuevo (4 a 8 cifras)")
        val c2 = campo(a, "Repite el PIN")
        AlertDialog.Builder(a)
            .setTitle(titulo)
            .setView(caja(a, c1, c2))
            .setPositiveButton("Guardar") { _, _ ->
                val p1 = c1.text.toString()
                when {
                    p1.length !in 4..8 -> a.aviso("El PIN debe tener de 4 a 8 cifras")
                    p1 != c2.text.toString() -> a.aviso("Los dos PIN no coinciden")
                    else -> {
                        guardar(a, p1); a.aviso("PIN guardado ✔"); alTerminar()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun caja(a: Activity, vararg campos: EditText) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(a.dp(24), a.dp(8), a.dp(24), 0)
        campos.forEach { poner(it, 8) }
    }
}
