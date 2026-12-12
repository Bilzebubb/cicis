package id.keuangan

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.RemoteViews
import java.io.File
import java.time.LocalDate

/** Baca semua data dari file & pengaturan (dipakai tugas harian, yang tidak memegang state aplikasi). */
fun muatCadangan(ctx: Context): Cadangan {
    val d = ctx.filesDir
    val txs = muat(File(d, "keuangan.tsv")) // rusak = lempar: jangan buat backup dari data rusak
    return Cadangan(
        txs,
        muatPeta(File(d, "anggaran.tsv")),
        muatPeta(File(d, "saldo_awal.tsv")),
        Prefs(ctx).dompetAktif,
        lengkapiKategori(muatKategori(File(d, "kategori.tsv")), txs),
        muatBerulang(File(d, "berulang.tsv")),
        muatTarget(File(d, "target.tsv")),
    )
}

/**
 * Tulis backup hari ini ke folder pilihan pengguna (Storage Access Framework, jadi tetap ada walau
 * aplikasi di-uninstall). File hari yang sama ditimpa; backup otomatis lama dihapus, sisakan 7.
 */
fun backupKeFolder(ctx: Context, folder: Uri, c: Cadangan): String {
    val cr = ctx.contentResolver
    val idFolder = DocumentsContract.getTreeDocumentId(folder)
    val ada = mutableMapOf<String, Uri>()
    cr.query(
        DocumentsContract.buildChildDocumentsUriUsingTree(folder, idFolder),
        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null,
    )?.use { k -> while (k.moveToNext()) ada[k.getString(1)] = DocumentsContract.buildDocumentUriUsingTree(folder, k.getString(0)) }

    val nama = namaBackupOtomatis(LocalDate.now())
    val uri = ada[nama]
        ?: DocumentsContract.createDocument(cr, DocumentsContract.buildDocumentUriUsingTree(folder, idFolder), "text/tab-separated-values", nama)
        ?: error(t("Tidak bisa membuat file di folder backup", "Can't create a file in the backup folder"))
    cr.openOutputStream(uri, "wt")!!.use { it.write(keCadangan(c).toByteArray()) }
    backupUsang(ada.keys.toList() + nama).forEach { n -> ada[n]?.let { DocumentsContract.deleteDocument(cr, it) } }
    return nama
}

// ---------- Catat cepat: aksi intent dari shortcut, widget & notifikasi ----------

const val AKSI_KELUAR = "id.keuangan.CATAT_KELUAR"
const val AKSI_MASUK = "id.keuangan.CATAT_MASUK"
const val AKSI_TRANSFER = "id.keuangan.TRANSFER"

/** Jenis form (0 keluar, 1 masuk, 2 transfer) dari aksi intent, atau null kalau bukan catat cepat. */
fun jenisDariAksi(aksi: String?) = when (aksi) {
    AKSI_KELUAR -> 0
    AKSI_MASUK -> 1
    AKSI_TRANSFER -> 2
    else -> null
}

fun intentCatat(ctx: Context, aksi: String, kode: Int): PendingIntent = PendingIntent.getActivity(
    ctx, kode,
    Intent(ctx, MainActivity::class.java).setAction(aksi).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** Widget layar utama: tombol langsung ke form. Sengaja tanpa saldo, supaya tidak terlihat orang lain. */
class WidgetCatat : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(ctx.packageName, R.layout.widget_catat)
        v.setOnClickPendingIntent(R.id.tombol_keluar, intentCatat(ctx, AKSI_KELUAR, 10))
        v.setOnClickPendingIntent(R.id.tombol_masuk, intentCatat(ctx, AKSI_MASUK, 11))
        v.setOnClickPendingIntent(R.id.tombol_transfer, intentCatat(ctx, AKSI_TRANSFER, 12))
        mgr.updateAppWidget(ids, v)
    }
}
