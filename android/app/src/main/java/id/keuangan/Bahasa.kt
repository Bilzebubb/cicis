package id.keuangan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Bahasa tampilan. Berupa state Compose: mengganti bahasa langsung menggambar ulang layar, tanpa restart. */
object Bahasa {
    var inggris by mutableStateOf(false)

    /** "" = ikuti HP (Indonesia kalau HP berbahasa Indonesia, selain itu Inggris), "id", atau "en". */
    fun atur(pilihan: String) {
        inggris = when (pilihan) {
            "en" -> true
            "id" -> false
            else -> Locale.getDefault().language !in setOf("in", "id") // Android lama memakai kode "in"
        }
    }

    val lokal: Locale get() = if (inggris) Locale.ENGLISH else ID
}

/** Teks dua bahasa: t("Simpan", "Save"). Data yang disimpan (kategori, kolom TSV) tidak diterjemahkan. */
fun t(id: String, en: String) = if (Bahasa.inggris) en else id

/** Label sistem yang tersimpan sebagai kategori (utang, penyesuaian, transfer) diterjemahkan saat tampil saja. */
fun namaKategori(k: String) = if (!Bahasa.inggris) k else when (k) {
    KATEGORI_PENYESUAIAN -> "Balance adjustment"
    KATEGORI_TRANSFER -> "Transfer"
    else -> AksiUtang.entries.firstOrNull { it.label == k }?.tampil ?: k
}

/** "Tunai" tersimpan sebagai nama dompet; tampil "Cash" dalam bahasa Inggris. */
fun namaDompet(d: String) = if (d == TUNAI) t(TUNAI, "Cash") else d
