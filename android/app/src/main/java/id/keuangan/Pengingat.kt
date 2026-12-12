package id.keuangan

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

private const val KERJA = "pengingat-harian"
private const val KANAL = "pengingat"

/**
 * Tugas harian (pengingat, notifikasi berulang, backup otomatis), jalan pada jam pengingat.
 * Hanya MEMBACA data aplikasi (backup ditulis ke folder di luar aplikasi), supaya tidak
 * bentrok dengan aplikasi yang sedang terbuka; transaksi berulang dicatat saat aplikasi dibuka.
 */
class PengingatWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val prefs = Prefs(ctx)
        Bahasa.atur(prefs.bahasa) // worker bisa jalan tanpa aplikasi pernah dibuka sejak HP menyala
        val hari = LocalDate.now()

        if (prefs.notifBerulang) {
            val jatuh = runCatching { muatBerulang(File(ctx.filesDir, "berulang.tsv")) }.getOrDefault(emptyList())
                .filter { !it.berikutnya.isAfter(hari) }
            if (jatuh.isNotEmpty()) {
                kirim(
                    ctx, 2, t("${jatuh.size} transaksi berulang jatuh tempo", "${jatuh.size} recurring transactions due"),
                    jatuh.joinToString("\n") { "${it.nama} · Rp${rp(it.contoh.jumlah)}" } + t("\nBuka aplikasi untuk mencatatnya.", "\nOpen the app to record them."),
                )
            }
        }
        prefs.backupUri?.let { folder ->
            if (prefs.backupTerakhir?.startsWith(hari.toString()) != true) {
                runCatching { backupKeFolder(ctx, android.net.Uri.parse(folder), muatCadangan(ctx)) }
                    .onSuccess { prefs.backupTerakhir = java.time.LocalDateTime.now().withNano(0).toString() }
                    .onFailure { kirim(ctx, 3, t("Backup otomatis gagal", "Auto backup failed"), "${it.message}. " + t("Buka Pengaturan untuk memilih ulang folder backup.", "Open Settings to pick the backup folder again.")) }
            }
        }
        if (prefs.pengingat) {
            val sudahCatat = runCatching { muat(File(ctx.filesDir, "keuangan.tsv")).any { it.tanggal == hari.toString() } }.getOrDefault(true)
            if (!sudahCatat) kirim(ctx, 1, t("Sudah catat keuangan hari ini?", "Recorded your spending today?"), t("Ketuk untuk langsung mencatat pengeluaran.", "Tap to record an expense right away."), intentCatat(ctx, AKSI_KELUAR, 20))
        }
        return Result.success()
    }
}

/** Pasang ulang jadwal harian sesuai pengaturan. Dipanggil saat aplikasi dibuka & pengaturan berubah (WorkManager bertahan saat HP restart). */
fun jadwalkanPengingat(ctx: Context) {
    val prefs = Prefs(ctx)
    val wm = WorkManager.getInstance(ctx)
    if (!prefs.pengingat && !prefs.notifBerulang && prefs.backupUri == null) {
        wm.cancelUniqueWork(KERJA)
        return
    }
    val sekarang = LocalDateTime.now()
    var target = LocalDate.now().atTime(LocalTime.ofSecondOfDay(prefs.jamPengingat * 60L))
    if (!target.isAfter(sekarang)) target = target.plusDays(1)
    val req = PeriodicWorkRequestBuilder<PengingatWorker>(1, TimeUnit.DAYS)
        .setInitialDelay(Duration.between(sekarang, target).toMinutes(), TimeUnit.MINUTES)
        .build()
    // CANCEL_AND_REENQUEUE: hitung ulang jeda ke jam target, supaya jadwal tidak bergeser lama-lama
    wm.enqueueUniquePeriodicWork(KERJA, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, req)
}

fun bolehNotif(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun kirim(ctx: Context, id: Int, judul: String, isi: String, aksi: PendingIntent? = null) {
    if (!bolehNotif(ctx)) return
    ctx.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(KANAL, t("Pengingat", "Reminders"), NotificationManager.IMPORTANCE_DEFAULT))
    val buka = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )
    val n = NotificationCompat.Builder(ctx, KANAL)
        .setSmallIcon(R.drawable.ic_notif)
        .setContentTitle(judul)
        .setContentText(isi.lineSequence().first())
        .setStyle(NotificationCompat.BigTextStyle().bigText(isi))
        .setContentIntent(aksi ?: buka)
        .setAutoCancel(true)
        .build()
    @Suppress("MissingPermission") // sudah dicek di bolehNotif
    NotificationManagerCompat.from(ctx).notify(id, n)
}
