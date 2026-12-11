package com.robertoferrando.avisoparada

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale

object Sms {

    /** Último motivo de fallo, para enseñarlo en pantalla. */
    var ultimoError: String = ""
        private set

    fun enlace(lat: Double, lon: Double): String =
        String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)

    /** Texto para enseñar cuando no se envió ningún SMS. */
    fun explicarFallo(): String = "No se pudo enviar el SMS.\n\n$ultimoError"

    /**
     * Elige la SIM para enviar. En móviles con dos SIM y «Preguntar siempre»
     * no hay SIM por defecto, así que se usa la primera activa.
     */
    @SuppressLint("MissingPermission")
    private fun gestor(ctx: Context): SmsManager? {
        var id = SubscriptionManager.getDefaultSmsSubscriptionId()
        if (id == SubscriptionManager.INVALID_SUBSCRIPTION_ID &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            try {
                id = ctx.getSystemService(SubscriptionManager::class.java)
                    ?.activeSubscriptionInfoList?.firstOrNull()?.subscriptionId
                    ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID
            } catch (e: Exception) { }
        }
        return try {
            val base: SmsManager = if (Build.VERSION.SDK_INT >= 31)
                ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
            if (id != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                if (Build.VERSION.SDK_INT >= 31) base.createForSubscriptionId(id)
                else SmsManager.getSmsManagerForSubscriptionId(id)
            } else base
        } catch (e: Exception) {
            null
        }
    }

    /** Envía el texto a todos los contactos. Devuelve a cuántos se ha enviado. */
    fun enviar(ctx: Context, texto: String): Int {
        val contactos = Prefs(ctx).contactos
        if (contactos.isEmpty()) {
            ultimoError = "No hay teléfonos configurados. Añádelos en ⚙ Configuración."
            return 0
        }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ultimoError = "La app no tiene permiso de SMS. En ⚙ Configuración verás cómo activarlo."
            return 0
        }
        val sm = gestor(ctx)
        if (sm == null) {
            ultimoError = "El móvil no deja enviar SMS (¿tiene SIM?)."
            return 0
        }

        var enviados = 0
        var fallo = ""
        for (numero in contactos) {
            try {
                val partes = sm.divideMessage(texto)
                sm.sendMultipartTextMessage(numero, null, partes, null, null)
                enviados++
            } catch (e: Exception) {
                Log.e("AvisoParada", "No se pudo enviar SMS a $numero", e)
                fallo = e.javaClass.simpleName + ": " + (e.message ?: "")
            }
        }
        if (enviados == 0) {
            ultimoError = "Error del móvil al enviar ($fallo).\n\nSi tienes dos SIM: Ajustes → Tarjetas SIM y redes móviles → " +
                "elige una SIM para los SMS (no «Preguntar siempre»)."
        }
        return enviados
    }
}
