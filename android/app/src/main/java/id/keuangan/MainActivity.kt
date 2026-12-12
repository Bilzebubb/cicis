package id.keuangan

import android.os.Bundle
import android.os.SystemClock
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : FragmentActivity() { // FragmentActivity: dibutuhkan BiometricPrompt
    private lateinit var fileTx: File
    private lateinit var fileAnggaran: File
    private lateinit var fileSaldoAwal: File
    private var saldoAwal by mutableStateOf(emptyMap<String, Long>())
    private lateinit var fileKategori: File
    private lateinit var fileBerulang: File
    private lateinit var fileTarget: File
    private var target by mutableStateOf(emptyList<Target>())
    private var berulang by mutableStateOf(emptyList<Berulang>())
    private var pengingat by mutableStateOf(false)
    private var notifBerulang by mutableStateOf(true)
    private var jamPengingat by mutableIntStateOf(20 * 60)
    private var backupFolder by mutableStateOf<String?>(null)
    private var backupTerakhir by mutableStateOf<String?>(null)
    private var bukaForm by mutableStateOf<Int?>(null) // catat cepat dari shortcut/widget/notifikasi
    private var kategori by mutableStateOf(KATEGORI_DEFAULT)
    private var txs by mutableStateOf(emptyList<Tx>())
    private var anggaran by mutableStateOf(emptyMap<String, Long>())
    private lateinit var prefs: Prefs
    private var dompetAktif by mutableStateOf(setOf(TUNAI))
    private var pinAktif by mutableStateOf(false)
    private var bahasa by mutableStateOf("")
    private var biometrik by mutableStateOf(false)
    private var terkunci by mutableStateOf(false)
    private var keluarPada = 0L // kapan aplikasi terakhir ke background

    private val ekspor = registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
        uri ?: return@registerForActivityResult
        val c = Cadangan(txs, anggaran, saldoAwal, dompetAktif, kategori, berulang, target)
        runCatching { contentResolver.openOutputStream(uri)!!.use { it.write(keCadangan(c).toByteArray()) } }
            .onSuccess { pesan(t("Backup berhasil: ${txs.size} transaksi, ${anggaran.size} anggaran, ${saldoAwal.size} saldo awal, ${kategori.size} kategori",
                "Backup saved: ${txs.size} transactions, ${anggaran.size} budgets, ${saldoAwal.size} opening balances, ${kategori.size} categories")) }
            .onFailure { pesan(t("Ekspor gagal: ", "Export failed: ") + it.message) }
    }

    private val impor = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        runCatching { contentResolver.openInputStream(uri)!!.use { parseCadangan(it.readBytes().decodeToString(), t("File impor", "Imported file")) } }
            .onSuccess { baru ->
                val g = gabungCadangan(Cadangan(txs, anggaran, saldoAwal, dompetAktif, kategori, berulang, target), baru)
                pesan(t("Impor selesai: ${g.txs.size - txs.size} transaksi baru, ${baru.anggaran.size} anggaran, ${baru.saldoAwal.size} saldo awal",
                    "Import done: ${g.txs.size - txs.size} new transactions, ${baru.anggaran.size} budgets, ${baru.saldoAwal.size} opening balances"))
                ubahKategori(g.kategori) // sebelum ubahTx, supaya kelompok dari file yang dipakai
                ubahTx(g.txs)
                ubahAnggaran(g.anggaran)
                ubahSaldoAwal(g.saldoAwal)
                dompetAktif = g.dompet.ifEmpty { setOf(TUNAI) }.also { prefs.dompetAktif = it }
                ubahBerulang(g.berulang)
                ubahTarget(g.target)
                jalankanBerulang()
            }
            .onFailure { pesan(t("Impor gagal: ", "Import failed: ") + it.message) } // file rusak ditolak utuh, data lama tidak berubah
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        prefs = Prefs(this)
        fileTx = File(filesDir, "keuangan.tsv")
        // pengguna lama (sebelum ada pilihan bahasa) tetap berbahasa Indonesia walau HP-nya berbahasa Inggris
        if (!prefs.bahasaDiatur && fileTx.exists()) prefs.bahasa = "id"
        Bahasa.atur(prefs.bahasa)
        Tampilan.tema = prefs.tema
        fileAnggaran = File(filesDir, "anggaran.tsv")
        txs = muatAman(fileTx, ::muat)
        anggaran = muatPeta(fileAnggaran)
        fileSaldoAwal = File(filesDir, "saldo_awal.tsv")
        saldoAwal = muatPeta(fileSaldoAwal)
        fileKategori = File(filesDir, "kategori.tsv")
        // pengguna baru mendapat kategori awal dalam bahasanya, langsung disimpan supaya tidak berganti saat bahasa diubah
        val baru = !fileKategori.exists()
        kategori = lengkapiKategori(muatKategori(fileKategori, if (txs.isEmpty()) kategoriBawaan() else KATEGORI_DEFAULT), txs)
        if (baru) ubahKategori(kategori)
        fileBerulang = File(filesDir, "berulang.tsv")
        fileTarget = File(filesDir, "target.tsv")
        target = muatAman(fileTarget, ::muatTarget)
        berulang = muatAman(fileBerulang, ::muatBerulang)
        dompetAktif = prefs.dompetAktif
        pengingat = prefs.pengingat
        notifBerulang = prefs.notifBerulang
        jamPengingat = prefs.jamPengingat
        backupFolder = prefs.backupUri
        backupTerakhir = prefs.backupTerakhir
        if (savedInstanceState == null) bukaForm = jenisDariAksi(intent?.action)
        jadwalkanPengingat(this)
        pinAktif = prefs.pinAktif
        bahasa = prefs.bahasa
        biometrik = prefs.biometrik
        amankanLayar()
        if (prefs.cekVersi != LocalDate.now().toEpochDay()) cekPembaruan(manual = false)
        setContent {
            Tema {
                if (terkunci) {
                    LayarKunci(prefs.panjangPin, biometrik && bisaBiometrik(), ::cobaPin, ::mintaBiometrik)
                } else {
                    val setelan = Setelan(
                        dompetAktif, { dompetAktif = it; prefs.dompetAktif = it },
                        pinAktif, { prefs.aturPin(it); pinAktif = prefs.pinAktif; biometrik = prefs.biometrik; amankanLayar() },
                        biometrik, bisaBiometrik(), { biometrik = it; prefs.biometrik = it },
                        saldoAwal, ::ubahSaldoAwal,
                        kategori, ::ubahKategori,
                        gantiKategori = { lama, baru ->
                            val (k, t, a) = gantiKategori(lama, baru, kategori, txs, anggaran)
                            ubahKategori(k); ubahTx(t); ubahAnggaran(a)
                        },
                        pemakaian = { k -> txs.count { !it.netral && it.masuk == k.masuk && it.kategori == k.nama } },
                        pengingat = pengingat, ubahPengingat = { pengingat = it; prefs.pengingat = it; jadwalkanPengingat(this) },
                        notifBerulang = notifBerulang, ubahNotifBerulang = { notifBerulang = it; prefs.notifBerulang = it; jadwalkanPengingat(this) },
                        jamPengingat = jamPengingat, ubahJam = { jamPengingat = it; prefs.jamPengingat = it; jadwalkanPengingat(this) },
                        berulang = berulang,
                        target = target, ubahTarget = ::ubahTarget,
                        backupFolder = backupFolder, backupTerakhir = backupTerakhir,
                        aturFolderBackup = ::aturFolderBackup, backupSekarang = ::backupSekarang,
                        versi = versiApp, cekPembaruan = { cekPembaruan(manual = true) }, bukaTautan = ::bukaTautan,
                        bahasa = bahasa, ubahBahasa = { bahasa = it; prefs.bahasa = it; Bahasa.atur(it) },
                        ubahTema = { prefs.tema = it; Tampilan.tema = it },
                        ubahJadwal = { lama, baru ->
                            ubahBerulang(berulang.map { if (it == lama) baru else it }.filterNotNull())
                            jalankanBerulang() // tanggal baru bisa saja hari ini / sudah lewat
                        },
                    )
                    App(
                        txs, anggaran, setelan, ::ubahTx, ::ubahAnggaran, ::tambahBerulang,
                        bukaForm = bukaForm, selesaiBuka = { bukaForm = null },
                        ekspor = { ekspor.launch("keuangan-backup-${LocalDate.now()}.tsv") },
                        impor = { impor.launch(arrayOf("text/*", "application/octet-stream")) },
                        snackbar = snackbar,
                    )
                }
            }
        }
    }

    /** File rusak tidak ditimpa: diganti nama jadi `.rusak-<waktu>`, lalu aplikasi mulai dengan daftar kosong. */
    private fun <T> muatAman(f: File, muat: (File) -> List<T>): List<T> = try { muat(f) } catch (e: Exception) {
        f.renameTo(File(filesDir, "${f.name}.rusak-${System.currentTimeMillis()}"))
        pesan("${e.message}. " + t("File lama dicadangkan.", "The old file was kept as a backup.")); emptyList()
    }

    override fun onStart() {
        super.onStart()
        // kunci lagi kalau sudah >30 detik di background (atau baru dibuka); jeda pendek supaya pemilih file ekspor/impor tidak mengunci
        if (pinAktif && System.currentTimeMillis() - keluarPada > 30_000) terkunci = true
        jalankanBerulang() // aplikasi bisa dibiarkan terbuka melewati tengah malam
    }

    /** Catat transaksi berulang yang sudah jatuh tempo. */
    private fun jalankanBerulang() {
        val (l, baru) = terbitkan(berulang, LocalDate.now())
        if (baru.isEmpty()) return
        // transaksi dulu, baru hitungannya: kalau gagal di tengah, risikonya dobel (terlihat), bukan hilang
        ubahTx(txs + baru)
        if (txs.size >= baru.size && txs.takeLast(baru.size) == baru) ubahBerulang(l)
        pesan(t("${baru.size} transaksi berulang dicatat", "${baru.size} recurring transactions recorded"))
    }

    private fun tambahBerulang(b: Berulang, ekstra: List<Tx>) {
        if (ekstra.isNotEmpty()) ubahTx(txs + ekstra)
        ubahBerulang(berulang + b)
        jalankanBerulang()
    }

    private fun ubahTarget(baru: List<Target>) {
        runCatching { simpanTarget(fileTarget, baru) }.onSuccess { target = baru }.onFailure(::gagalSimpan)
    }

    private fun ubahBerulang(baru: List<Berulang>) {
        runCatching { simpanBerulang(fileBerulang, baru) }.onSuccess { berulang = baru }.onFailure(::gagalSimpan)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        jenisDariAksi(intent.action)?.let { bukaForm = it }
    }

    private fun aturFolderBackup(uri: Uri?) {
        val izin = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        backupFolder?.let { lama -> runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(lama), izin) } }
        uri?.let { contentResolver.takePersistableUriPermission(it, izin) } // izin folder bertahan setelah HP restart
        prefs.backupUri = uri?.toString()
        backupFolder = prefs.backupUri
        jadwalkanPengingat(this)
        if (uri != null) backupSekarang()
    }

    private fun backupSekarang() {
        val folder = backupFolder ?: return
        runCatching { backupKeFolder(this, Uri.parse(folder), Cadangan(txs, anggaran, saldoAwal, dompetAktif, kategori, berulang, target)) }
            .onSuccess {
                prefs.backupTerakhir = java.time.LocalDateTime.now().withNano(0).toString()
                backupTerakhir = prefs.backupTerakhir
                pesan(t("Backup tersimpan: ", "Backup saved: ") + it)
            }
            .onFailure { pesan(t("Backup gagal: ", "Backup failed: ") + it.message) }
    }

    override fun onStop() {
        super.onStop()
        if (!terkunci) keluarPada = System.currentTimeMillis()
    }

    /** Saat PIN aktif: isi layar disembunyikan di daftar aplikasi terbaru dan tidak bisa di-screenshot. */
    private fun amankanLayar() {
        if (pinAktif) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun cobaPin(pin: String): String? {
        val nyala = SystemClock.elapsedRealtime()
        // jam dinding ATAU waktu-sejak-nyala; yang kedua hanya berlaku kalau HP belum restart sejak jeda dipasang
        val sisaNyala = prefs.kunciSampaiNyala.let { if (it - nyala <= 3_600_000L) it - nyala else 0L }
        val tunggu = maxOf(prefs.kunciSampai - System.currentTimeMillis(), sisaNyala)
        if (tunggu > 0) return t("Terlalu banyak percobaan. Tunggu ${tunggu / 1000 + 1} detik.", "Too many attempts. Wait ${tunggu / 1000 + 1} seconds.")
        if (prefs.cekPin(pin)) { prefs.gagal = 0; terkunci = false; return null }
        val gagal = prefs.gagal + 1
        prefs.gagal = gagal
        if (gagal % 5 == 0) {
            // jeda makin lama: 30 dtk, 60 dtk, 120 dtk, ... maks 1 jam
            val jeda = minOf(30_000L shl (gagal / 5 - 1).coerceAtMost(7), 3_600_000L)
            prefs.kunciSampai = System.currentTimeMillis() + jeda
            prefs.kunciSampaiNyala = SystemClock.elapsedRealtime() + jeda
            return t("Terlalu banyak percobaan. Coba lagi nanti.", "Too many attempts. Try again later.")
        }
        return t("PIN salah. Sisa ${5 - gagal % 5} percobaan.", "Wrong PIN. ${5 - gagal % 5} attempts left.")
    }

    private fun bisaBiometrik() =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    private fun mintaBiometrik() {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                prefs.gagal = 0
                terkunci = false
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(t("Buka Cicis", "Unlock Cicis"))
                .setNegativeButtonText(t("Pakai PIN", "Use PIN"))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build(),
        )
    }

    private fun ubahTx(baru: List<Tx>) {
        runCatching { simpan(fileTx, baru) }.onSuccess { txs = baru }.onFailure(::gagalSimpan)
        // kategori yang diketik baru di form otomatis masuk daftar
        lengkapiKategori(kategori, baru).let { if (it.size != kategori.size) ubahKategori(it) }
    }

    private fun ubahKategori(baru: List<Kategori>) {
        runCatching { simpanKategori(fileKategori, baru) }.onSuccess { kategori = baru }.onFailure(::gagalSimpan)
    }

    private fun ubahAnggaran(baru: Map<String, Long>) {
        runCatching { simpanPeta(fileAnggaran, baru) }.onSuccess { anggaran = baru }.onFailure(::gagalSimpan)
    }

    private fun ubahSaldoAwal(baru: Map<String, Long>) {
        runCatching { simpanPeta(fileSaldoAwal, baru) }.onSuccess { saldoAwal = baru }.onFailure(::gagalSimpan)
    }

    private fun gagalSimpan(e: Throwable) = pesan(t("Gagal menyimpan: ", "Could not save: ") + e.message)

    // pesan lewat snackbar Scaffold (bukan Toast); antre sampai Scaffold tampil, mis. setelah layar kunci dibuka
    private val snackbar = SnackbarHostState()

    private val versiApp by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" }

    private fun bukaTautan(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { pesan(t("Tidak ada browser untuk membuka tautan", "No browser available to open the link")) }
    }

    /** Otomatis: sehari sekali saat dibuka, diam kalau gagal atau sudah terbaru. Manual: selalu beri kabar. */
    private fun cekPembaruan(manual: Boolean) {
        lifecycleScope.launch {
            val v = withContext(Dispatchers.IO) { versiTerbaru() }
            if (v != null) prefs.cekVersi = LocalDate.now().toEpochDay()
            when {
                v != null && lebihBaru(v, versiApp) -> {
                    val r = snackbar.showSnackbar(t("Cicis $v tersedia", "Cicis $v is available"), t("Unduh", "Download"), withDismissAction = true, duration = SnackbarDuration.Indefinite)
                    if (r == SnackbarResult.ActionPerformed) bukaTautan("$UNDUH_APK?v=$v") // alamat unik per versi: salinan lama di cache browser tidak terpakai
                }
                manual -> pesan(if (v == null) t("Gagal memeriksa pembaruan. Coba lagi nanti.", "Could not check for updates. Try again later.")
                    else t("Cicis sudah versi terbaru ($versiApp)", "Cicis is up to date ($versiApp)"))
            }
        }
    }
    private fun pesan(s: String) { lifecycleScope.launch { snackbar.showSnackbar(s, withDismissAction = true, duration = SnackbarDuration.Long) } }
}

// Dunia visual: signage Commuter Line. Biru tua peron + putih rambu, merah hanya untuk aksi utama.
private val TemaTerang = lightColorScheme(
    primary = Color(0xFF14213D), onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E7F0), onPrimaryContainer = Color(0xFF14213D),
    secondary = Color(0xFF5A6378), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E8EE), onSecondaryContainer = Color(0xFF14213D),
    tertiary = Color(0xFFD7263D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE3E6), onTertiaryContainer = Color(0xFF7A0F1F),
    background = Color(0xFFF5F6F8), onBackground = Color(0xFF14213D),
    surface = Color(0xFFF5F6F8), onSurface = Color(0xFF14213D),
    surfaceVariant = Color(0xFFE7E9EE), onSurfaceVariant = Color(0xFF5A6378),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFAFBFC), surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEEF0F3),
    outline = Color(0xFF8A90A0), outlineVariant = Color(0xFFE4E7EC),
    error = Color(0xFFB91C1C), onError = Color.White,
)
private val TemaGelap = darkColorScheme(
    primary = Color(0xFFB4C6F6), onPrimary = Color(0xFF0E1A33),
    primaryContainer = Color(0xFF22325A), onPrimaryContainer = Color(0xFFE3E7F0),
    secondary = Color(0xFF9AA3B5), onSecondary = Color(0xFF14213D),
    secondaryContainer = Color(0xFF2A3349), onSecondaryContainer = Color(0xFFE6E8EE),
    tertiary = Color(0xFFD7263D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFF4A1620), onTertiaryContainer = Color(0xFFFFD9DE),
    background = Color(0xFF15171C), onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF15171C), onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF2A2E36), onSurfaceVariant = Color(0xFFA9AFBB),
    surfaceContainerLowest = Color(0xFF101216), surfaceContainerLow = Color(0xFF1D2026),
    surfaceContainer = Color(0xFF22252C), surfaceContainerHigh = Color(0xFF282C34), surfaceContainerHighest = Color(0xFF30343D),
    outline = Color(0xFF6B7180), outlineVariant = Color(0xFF2C3039),
    error = Color(0xFFF87171), onError = Color(0xFF450A0A),
)

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal), Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold),
)
/** Huruf papan nama: angka besar dan judul. */
val BarlowRapat = FontFamily(Font(R.font.barlow_semicondensed_semibold, FontWeight.SemiBold), Font(R.font.barlow_semicondensed_bold, FontWeight.Bold))

// Angka tabular: digit selebar sama, jadi nominal rupiah rata dan tidak "loncat" saat berubah.
private val Huruf = Typography().run {
    fun TextStyle.b() = copy(fontFamily = Barlow, fontFeatureSettings = "tnum")
    fun TextStyle.r() = copy(fontFamily = BarlowRapat, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    Typography(
        displayLarge.r(), displayMedium.r(), displaySmall.r(),
        headlineLarge.r(), headlineMedium.r(), headlineSmall.r(),
        titleLarge.r().copy(fontWeight = FontWeight.SemiBold), titleMedium.b().copy(fontWeight = FontWeight.SemiBold), titleSmall.b(),
        bodyLarge.b(), bodyMedium.b(), bodySmall.b(),
        labelLarge.b(), labelMedium.b(), labelSmall.b(),
    )
}

private val Bentuk = Shapes(
    small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(10.dp), large = RoundedCornerShape(14.dp),
)

@Composable
fun Tema(content: @Composable () -> Unit) {
    val gelap = temaGelap()
    // ikon status bar & navigasi mengikuti tema aplikasi, bukan mode gelap HP
    val view = LocalView.current
    (view.context as? android.app.Activity)?.window?.let { w ->
        SideEffect { WindowCompat.getInsetsController(w, view).run { isAppearanceLightStatusBars = !gelap; isAppearanceLightNavigationBars = !gelap } }
    }
    MaterialTheme(colorScheme = if (gelap) TemaGelap else TemaTerang, typography = Huruf, shapes = Bentuk, content = content)
}

enum class Tab(private val id: String, private val en: String, val ikon: ImageVector) {
    Beranda("Beranda", "Home", Icons.Filled.Home),
    Transaksi("Transaksi", "Transactions", Icons.AutoMirrored.Filled.List),
    Statistik("Statistik", "Stats", Icons.Filled.PieChart),
    Anggaran("Anggaran", "Budget", Icons.Filled.Savings);
    val label get() = t(id, en)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    txs: List<Tx>,
    anggaran: Map<String, Long>,
    setelan: Setelan,
    ubahTx: (List<Tx>) -> Unit,
    ubahAnggaran: (Map<String, Long>) -> Unit,
    tambahBerulang: (Berulang, List<Tx>) -> Unit,
    bukaForm: Int?,
    selesaiBuka: () -> Unit,
    ekspor: () -> Unit,
    impor: () -> Unit,
    snackbar: SnackbarHostState,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    var bulanStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val bulan = YearMonth.parse(bulanStr)
    var edit by rememberSaveable { mutableStateOf<Int?>(null) } // -1 = transaksi baru, selain itu indeks di txs
    var menu by remember { mutableStateOf(false) }
    var pengaturan by rememberSaveable { mutableStateOf(false) }
    var jadwal by remember { mutableStateOf<Berulang?>(null) } // jadwal yang diketuk di kartu Akan datang
    var utang by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val txsKini by rememberUpdatedState(txs)
    var jenisBaru by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(bukaForm) {
        bukaForm?.let { pengaturan = false; utang = false; jenisBaru = it; edit = -1; selesaiBuka() }
    }
    val dompetAktifUrut = dompetTampil(setelan.dompetAktif, emptyMap())
    if (utang) {
        LayarUtang(txs, dompetAktifUrut, onTambah = { ubahTx(txs + it) }) { utang = false }
        return
    }

    if (pengaturan) {
        // Pengaturan punya Scaffold sendiri; tanpa host ini pesan (backup, cek pembaruan) tertahan sampai kembali
        Box(Modifier.fillMaxSize()) {
            LayarPengaturan(setelan) { pengaturan = false }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ bulanStr = bulan.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, t("Bulan sebelumnya", "Previous month")) }
                        Text(namaBulan(bulan).uppercase(), letterSpacing = 0.5.sp, modifier = Modifier.weight(1f, fill = false))
                        IconButton({ bulanStr = bulan.plusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, t("Bulan berikutnya", "Next month")) }
                    }
                },
                actions = {
                    if (bulan != YearMonth.now()) IconButton({ bulanStr = YearMonth.now().toString() }) { Icon(Icons.Filled.Today, t("Bulan ini", "This month")) }
                    IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(t("Backup / ekspor", "Back up / export")) }, { menu = false; ekspor() }, leadingIcon = { Icon(Icons.Filled.Upload, null) })
                        DropdownMenuItem({ Text(t("Pulihkan / impor", "Restore / import")) }, { menu = false; impor() }, leadingIcon = { Icon(Icons.Filled.Download, null) })
                        HorizontalDivider()
                        DropdownMenuItem({ Text(t("Pengaturan", "Settings")) }, { menu = false; pengaturan = true }, leadingIcon = { Icon(Icons.Filled.Settings, null) })
                    }
                },
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    // penanda tab aktif = garis merah di bawah label (seperti penanda jalur), bukan pil M3
                    val warnaTab = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSurface, selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Tab.entries.forEach { t ->
                        NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(t.ikon, null) }, label = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t.label, fontWeight = if (tab == t) FontWeight.SemiBold else FontWeight.Medium)
                                Box(Modifier.padding(top = 4.dp).size(24.dp, 3.dp).background(if (tab == t) MaterialTheme.colorScheme.tertiary else Color.Transparent, RoundedCornerShape(2.dp)))
                            }
                        }, colors = warnaTab, alwaysShowLabel = true)
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (tab == Tab.Beranda || tab == Tab.Transaksi) {
                ExtendedFloatingActionButton(onClick = { jenisBaru = 0; edit = -1 }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(t("CATAT", "ADD"), fontFamily = BarlowRapat, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }, containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)
            }
        },
    ) { pad ->
        val bulanIni = diBulan(txs, bulan)
        Box(Modifier.padding(pad)) {
            when (tab) {
                Tab.Beranda -> Beranda(txs, bulan, anggaran, setelan.dompetAktif, setelan.saldoAwal, setelan.berulang, onBuka = { edit = it }, onBukaJadwal = { jadwal = it },
                    onSesuaikan = { ubahTx(txs + it) }, onBukaUtang = { utang = true },
                    target = setelan.target, onLihatTarget = { tab = Tab.Anggaran }, lihatSemua = { tab = Tab.Transaksi })
                Tab.Transaksi -> DaftarTransaksi(txs, bulan, onBuka = { edit = it })
                Tab.Statistik -> Statistik(txs, bulanIni, bulan, setelan.kategori)
                Tab.Anggaran -> LayarAnggaran(bulanIni, anggaran, saranKategori(setelan.kategori, txs, false), ubahAnggaran, txs, setelan)
            }
        }
    }

    jadwal?.let { FormJadwal(it, setelan) { jadwal = null } }

    edit?.let { i ->
        val awal = txs.getOrNull(i)
        val aktif = dompetTampil(setelan.dompetAktif, emptyMap())
        FormTransaksi(
            awal = awal,
            // dompet lama tetap bisa dipilih saat edit walau sudah dinonaktifkan
            dompetPilihan = if (awal == null || awal.dompet in aktif) aktif else aktif + awal.dompet,
            dompetBaru = txs.lastOrNull()?.dompet?.takeIf { it in aktif } ?: aktif.first(),
            tanggalBaru = if (bulan == YearMonth.now()) LocalDate.now() else bulan.atDay(1),
            saran = { masuk -> saranKategori(setelan.kategori, txs, masuk) },
            tambahKategori = { setelan.ubahKategori(setelan.kategori + it) },
            onTutup = { edit = null },
            // edit hanya mengganti 1 baris; biaya admin hanya ada di transfer baru
            onSimpan = { baru, ulang, kali ->
                when {
                    awal == null && ulang != null -> tambahBerulang(Berulang(ulang, baru.first(), kali = kali), baru.drop(1))
                    awal == null -> ubahTx(txs + baru)
                    // utang tetap utang saat diedit (form tidak menampilkan kolom pihak)
                    else -> ubahTx(txs.toMutableList().also { it[i] = baru.first().let { b -> if (awal.pihak != null && !b.transfer) b.copy(pihak = awal.pihak) else b } })
                }
                edit = null
            },
            onHapus = awal?.let { tx ->
                {
                    ubahTx(txs.filterIndexed { j, _ -> j != i })
                    edit = null
                    scope.launch {
                        val r = snackbar.showSnackbar(t("Transaksi dihapus: ", "Transaction deleted: ") + "${namaKategori(tx.kategori)} Rp${rp(tx.jumlah)}", t("Urungkan", "Undo"), duration = SnackbarDuration.Long)
                        // txsKini, bukan txs: lambda ini dibuat sebelum penghapusan
                        if (r == SnackbarResult.ActionPerformed) ubahTx(txsKini.toMutableList().apply { add(minOf(i, size), tx) })
                    }
                }
            },
            jenisBaru = jenisBaru,
        )
    }
}
