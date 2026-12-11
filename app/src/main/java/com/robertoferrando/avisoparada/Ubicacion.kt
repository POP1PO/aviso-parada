package com.robertoferrando.avisoparada

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

object Ubicacion {

    fun tienePermiso(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Obtiene la posición actual. Si hay una reciente (menos de 1 minuto) la usa;
     * si no, enciende el GPS hasta 25 segundos. Devuelve null si no la consigue.
     */
    @SuppressLint("MissingPermission")
    fun obtener(ctx: Context, alObtener: (Location?) -> Unit) {
        if (!tienePermiso(ctx)) {
            alObtener(null); return
        }
        val lm = ctx.getSystemService(LocationManager::class.java)
        val ultima = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { prov ->
                try { lm.getLastKnownLocation(prov) } catch (e: Exception) { null }
            }
            .maxByOrNull { it.time }

        if (ultima != null && System.currentTimeMillis() - ultima.time < 60_000) {
            alObtener(ultima); return
        }

        val handler = Handler(Looper.getMainLooper())
        var hecho = false
        val oyente = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (hecho) return
                hecho = true
                lm.removeUpdates(this)
                handler.removeCallbacksAndMessages(null)
                alObtener(location)
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, oyente, Looper.getMainLooper())
        } catch (e: Exception) { }
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 0f, oyente, Looper.getMainLooper())
        } catch (e: Exception) { }

        handler.postDelayed({
            if (!hecho) {
                hecho = true
                lm.removeUpdates(oyente)
                alObtener(ultima)
            }
        }, 25_000)
    }
}
