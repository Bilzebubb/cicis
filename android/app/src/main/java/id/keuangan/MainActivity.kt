package id.keuangan

import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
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
    private var biometrik by mutableStateOf(false)
    private var terkunci by mutableStateOf(false)
    private var keluarPada = 0L // kapan aplikasi terakhir ke background

    private val ekspor = registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
        uri ?: return@registerForActivityResult
        val c = Cadangan(txs, anggaran, saldoAwal, dompetAktif, kategori, berulang, target)
        runCatching { contentResolver.openOutputStream(uri)!!.use { it.write(keCadangan(c).toByteArray()) } }
            .onSuccess { pesan("Backup berhasil: ${txs.size} transaksi, ${anggaran.size} anggaran, ${saldoAwal.size} saldo awal, ${kategori.size} kategori") }
            .onFailure { pesan("Ekspor gagal: ${it.message}") }
    }

    private val impor = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        runCatching { contentResolver.openInputStream(uri)!!.use { parseCadangan(it.readBytes().decodeToString(), "File impor") } }
            .onSuccess { baru ->
                val g = gabungCadangan(Cadangan(txs, anggaran, saldoAwal, dompetAktif, kategori, berulang, target), baru)
                pesan("Impor selesai: ${g.txs.size - txs.size} transaksi baru, ${baru.anggaran.size} anggaran, ${baru.saldoAwal.size} saldo awal")
                ubahKategori(g.kategori) // sebelum ubahTx, supaya kelompok dari file yang dipakai
                ubahTx(g.txs)
                ubahAnggaran(g.anggaran)
                ubahSaldoAwal(g.saldoAwal)
                dompetAktif = g.dompet.ifEmpty { setOf(TUNAI) }.also { prefs.dompetAktif = it }
                ubahBerulang(g.berulang)
                ubahTarget(g.target)
                jalankanBerulang()
            }
            .onFailure { pesan("Impor gagal: ${it.message}") } // file rusak ditolak utuh, data lama tidak berubah
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        fileTx = File(filesDir, "keuangan.tsv")
        fileAnggaran = File(filesDir, "anggaran.tsv")
        txs = try { muat(fileTx) } catch (e: Exception) {
            // jangan timpa data rusak: cadangkan dulu, lalu mulai kosong
            fileTx.renameTo(File(filesDir, "keuangan.tsv.rusak-${System.currentTimeMillis()}"))
            pesan("${e.message}. File lama dicadangkan."); emptyList()
        }
        anggaran = muatPeta(fileAnggaran)
        fileSaldoAwal = File(filesDir, "saldo_awal.tsv")
        saldoAwal = muatPeta(fileSaldoAwal)
        fileKategori = File(filesDir, "kategori.tsv")
        kategori = lengkapiKategori(muatKategori(fileKategori), txs)
        fileBerulang = File(filesDir, "berulang.tsv")
        fileTarget = File(filesDir, "target.tsv")
        target = try { muatTarget(fileTarget) } catch (e: Exception) {
            fileTarget.renameTo(File(filesDir, "target.tsv.rusak-${System.currentTimeMillis()}"))
            pesan("${e.message}. File lama dicadangkan."); emptyList()
        }
        berulang = try { muatBerulang(fileBerulang) } catch (e: Exception) {
            fileBerulang.renameTo(File(filesDir, "berulang.tsv.rusak-${System.currentTimeMillis()}"))
            pesan("${e.message}. File lama dicadangkan."); emptyList()
        }
        prefs = Prefs(this)
        dompetAktif = prefs.dompetAktif
        pengingat = prefs.pengingat
        notifBerulang = prefs.notifBerulang
        jamPengingat = prefs.jamPengingat
        backupFolder = prefs.backupUri
        backupTerakhir = prefs.backupTerakhir
        if (savedInstanceState == null) bukaForm = jenisDariAksi(intent?.action)
        jadwalkanPengingat(this)
        pinAktif = prefs.pinAktif
        biometrik = prefs.biometrik
        amankanLayar()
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
                    )
                }
            }
        }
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
        pesan("${baru.size} transaksi berulang dicatat")
    }

    private fun tambahBerulang(b: Berulang, ekstra: List<Tx>) {
        if (ekstra.isNotEmpty()) ubahTx(txs + ekstra)
        ubahBerulang(berulang + b)
        jalankanBerulang()
    }

    private fun ubahTarget(baru: List<Target>) {
        runCatching { simpanTarget(fileTarget, baru) }.onSuccess { target = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
    }

    private fun ubahBerulang(baru: List<Berulang>) {
        runCatching { simpanBerulang(fileBerulang, baru) }.onSuccess { berulang = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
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
                pesan("Backup tersimpan: $it")
            }
            .onFailure { pesan("Backup gagal: ${it.message}") }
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
        val tunggu = prefs.kunciSampai - System.currentTimeMillis()
        if (tunggu > 0) return "Terlalu banyak percobaan. Tunggu ${tunggu / 1000 + 1} detik."
        if (prefs.cekPin(pin)) { prefs.gagal = 0; terkunci = false; return null }
        val gagal = prefs.gagal + 1
        prefs.gagal = gagal
        if (gagal % 5 == 0) {
            // jeda makin lama: 30 dtk, 60 dtk, 120 dtk, ... maks 1 jam
            prefs.kunciSampai = System.currentTimeMillis() + minOf(30_000L shl (gagal / 5 - 1).coerceAtMost(7), 3_600_000L)
            return "Terlalu banyak percobaan. Coba lagi nanti."
        }
        return "PIN salah. Sisa ${5 - gagal % 5} percobaan."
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
                .setTitle("Buka Cicis")
                .setNegativeButtonText("Pakai PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build(),
        )
    }

    private fun ubahTx(baru: List<Tx>) {
        runCatching { simpan(fileTx, baru) }.onSuccess { txs = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
        // kategori yang diketik baru di form otomatis masuk daftar
        lengkapiKategori(kategori, baru).let { if (it.size != kategori.size) ubahKategori(it) }
    }

    private fun ubahKategori(baru: List<Kategori>) {
        runCatching { simpanKategori(fileKategori, baru) }.onSuccess { kategori = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
    }

    private fun ubahAnggaran(baru: Map<String, Long>) {
        runCatching { simpanPeta(fileAnggaran, baru) }.onSuccess { anggaran = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
    }

    private fun ubahSaldoAwal(baru: Map<String, Long>) {
        runCatching { simpanPeta(fileSaldoAwal, baru) }.onSuccess { saldoAwal = baru }.onFailure { pesan("Gagal menyimpan: ${it.message}") }
    }

    private fun pesan(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    val gelap = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val warna = when {
        Build.VERSION.SDK_INT >= 31 -> if (gelap) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        gelap -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = warna, content = content)
}

enum class Tab(val label: String, val ikon: ImageVector) {
    Beranda("Beranda", Icons.Filled.Home),
    Transaksi("Transaksi", Icons.AutoMirrored.Filled.List),
    Statistik("Statistik", Icons.Filled.PieChart),
    Anggaran("Anggaran", Icons.Filled.Savings),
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
) {
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    var bulanStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val bulan = YearMonth.parse(bulanStr)
    var edit by rememberSaveable { mutableStateOf<Int?>(null) } // -1 = transaksi baru, selain itu indeks di txs
    var menu by remember { mutableStateOf(false) }
    var pengaturan by rememberSaveable { mutableStateOf(false) }
    var jadwal by remember { mutableStateOf<Berulang?>(null) } // jadwal yang diketuk di kartu Akan datang
    var utang by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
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
        LayarPengaturan(setelan) { pengaturan = false }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ bulanStr = bulan.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya") }
                        Text(namaBulan(bulan), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                        IconButton({ bulanStr = bulan.plusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya") }
                    }
                },
                actions = {
                    if (bulan != YearMonth.now()) IconButton({ bulanStr = YearMonth.now().toString() }) { Icon(Icons.Filled.Today, "Bulan ini") }
                    IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Backup / ekspor") }, { menu = false; ekspor() }, leadingIcon = { Icon(Icons.Filled.Upload, null) })
                        DropdownMenuItem({ Text("Pulihkan / impor") }, { menu = false; impor() }, leadingIcon = { Icon(Icons.Filled.Download, null) })
                        HorizontalDivider()
                        DropdownMenuItem({ Text("Pengaturan") }, { menu = false; pengaturan = true }, leadingIcon = { Icon(Icons.Filled.Settings, null) })
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t -> NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(t.ikon, null) }, label = { Text(t.label) }) }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (tab == Tab.Beranda || tab == Tab.Transaksi) {
                ExtendedFloatingActionButton(onClick = { jenisBaru = 0; edit = -1 }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Transaksi") })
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
            onHapus = awal?.let { t ->
                {
                    ubahTx(txs.filterIndexed { j, _ -> j != i })
                    edit = null
                    scope.launch {
                        val r = snackbar.showSnackbar("Transaksi dihapus: ${t.kategori} Rp${rp(t.jumlah)}", "Urungkan", duration = SnackbarDuration.Long)
                        // txsKini, bukan txs: lambda ini dibuat sebelum penghapusan
                        if (r == SnackbarResult.ActionPerformed) ubahTx(txsKini.toMutableList().apply { add(minOf(i, size), t) })
                    }
                }
            },
            jenisBaru = jenisBaru,
        )
    }
}
