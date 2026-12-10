package id.keuangan

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val SITUS = "https://cicis.pages.dev"
const val UNDUH_APK = "$SITUS/download/android"
const val SAWERIA = "https://saweria.co/Bilzebub"

/** Versi rilis terbaru dari situs Cicis, atau null kalau gagal / belum ada rilis. Jangan panggil di main thread. */
fun versiTerbaru(): String? = try {
    val c = URL("$SITUS/api/latest").openConnection() as HttpURLConnection
    c.connectTimeout = 8_000; c.readTimeout = 8_000
    try {
        if (c.responseCode != 200) null
        else JSONObject(c.inputStream.bufferedReader().readText()).let { if (it.isNull("version")) null else it.getString("version") }
    } finally { c.disconnect() }
} catch (e: Exception) { null }
