package com.robertoferrando.avisoparada

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale

object Sms {

    fun enlace(lat: Double, lon: Double): String =
        String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)

    /** Envía el texto a todos los contactos. Devuelve a cuántos se ha enviado. */
    fun enviar(ctx: Context, texto: String): Int {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) return 0

        val sm: SmsManager? = try {
            if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
            else SmsManager.getDefault()
        } catch (e: Exception) {
            null
        }
        if (sm == null) return 0

        var enviados = 0
        for (numero in Prefs(ctx).contactos) {
            try {
                val partes = sm.divideMessage(texto)
                sm.sendMultipartTextMessage(numero, null, partes, null, null)
                enviados++
            } catch (e: Exception) {
                Log.e("AvisoParada", "No se pudo enviar SMS a $numero", e)
            }
        }
        return enviados
    }
}
