package com.robertoferrando.avisoparada

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Busca versiones nuevas en GitHub (Releases), las descarga y abre el instalador. */
object Actualizador {

    private const val API = "https://api.github.com/repos/POP1PO/aviso-parada/releases/latest"

    data class Version(val numero: Int, val nombre: String, val urlApk: String)

    private val principal = Handler(Looper.getMainLooper())

    fun versionInstalada(a: Activity): Long =
        try {
            val info = a.packageManager.getPackageInfo(a.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
            else info.versionCode.toLong()
        } catch (e: Exception) { 0L }

    /** Llama a alTerminar(versión nueva) o alTerminar(null) si no hay nada nuevo o no hay internet. */
    fun buscar(a: Activity, alTerminar: (Version?) -> Unit) {
        thread {
            val nueva = try {
                val con = URL(API).openConnection() as HttpURLConnection
                con.connectTimeout = 10_000
                con.readTimeout = 10_000
                con.setRequestProperty("Accept", "application/vnd.github+json")
                val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                con.disconnect()
                val tag = json.getString("tag_name")                 // p. ej. "v1.0.3"
                val numero = tag.substringAfterLast('.').toInt()       // = número de compilación
                val assets = json.getJSONArray("assets")
                var url: String? = null
                for (i in 0 until assets.length()) {
                    val as1 = assets.getJSONObject(i)
                    if (as1.getString("name").endsWith(".apk")) url = as1.getString("browser_download_url")
                }
                if (url != null && numero > versionInstalada(a)) Version(numero, tag, url) else null
            } catch (e: Exception) { null }
            principal.post { alTerminar(nueva) }
        }
    }

    /** Descarga el APK y abre el instalador de Android. */
    fun instalar(a: Activity, v: Version) {
        // La primera vez hay que permitir que esta app instale actualizaciones
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            a.aviso("Permite «Instalar apps desconocidas» para Aviso Parada y vuelve a pulsar Actualizar")
            try {
                a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${a.packageName}")))
            } catch (e: Exception) { }
            return
        }
        a.avisoCorto("Descargando ${v.nombre}…")
        thread {
            val archivo = try {
                val carpeta = File(a.cacheDir, "apk").apply { mkdirs() }
                carpeta.listFiles()?.forEach { it.delete() }   // borra descargas viejas
                val destino = File(carpeta, "AvisoParada.apk")
                val con = URL(v.urlApk).openConnection() as HttpURLConnection
                con.instanceFollowRedirects = true
                con.connectTimeout = 15_000
                con.readTimeout = 30_000
                con.inputStream.use { entrada -> destino.outputStream().use { entrada.copyTo(it) } }
                con.disconnect()
                destino
            } catch (e: Exception) { null }

            principal.post {
                if (archivo == null || archivo.length() < 100_000) {
                    a.aviso("No se pudo descargar la actualización. Prueba con wifi.")
                    return@post
                }
                val uri = FileProvider.getUriForFile(a, "${a.packageName}.archivos", archivo)
                try {
                    a.startActivity(Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    a.aviso("No se pudo abrir el instalador")
                }
            }
        }
    }
}
