package id.keuangan

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.SecureRandom
import java.util.Base64

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("pengaturan", Context.MODE_PRIVATE)

    var dompetAktif: Set<String>
        get() = p.getStringSet("dompet", null) ?: setOf(TUNAI)
        set(v) = p.edit().putStringSet("dompet", v).apply()

    val pinAktif get() = p.contains("pin")
    val panjangPin get() = p.getInt("panjang", 4)

    var biometrik: Boolean
        get() = p.getBoolean("bio", false)
        set(v) = p.edit().putBoolean("bio", v).apply()

    var pengingat: Boolean
        get() = p.getBoolean("pengingat", false)
        set(v) = p.edit().putBoolean("pengingat", v).apply()

    var notifBerulang: Boolean
        get() = p.getBoolean("notifBerulang", true)
        set(v) = p.edit().putBoolean("notifBerulang", v).apply()

    /** Hari terakhir (epoch day) aplikasi mengecek versi baru. */
    var cekVersi: Long
        get() = p.getLong("cekVersi", 0)
        set(v) = p.edit().putLong("cekVersi", v).apply()

    /** Menit sejak tengah malam. */
    var jamPengingat: Int
        get() = p.getInt("jam", 20 * 60)
        set(v) = p.edit().putInt("jam", v).apply()

    var backupUri: String?
        get() = p.getString("backupUri", null)
        set(v) = p.edit().putString("backupUri", v).apply()

    var backupTerakhir: String?
        get() = p.getString("backupTerakhir", null)
        set(v) = p.edit().putString("backupTerakhir", v).apply()

    var gagal: Int
        get() = p.getInt("gagal", 0)
        set(v) = p.edit().putInt("gagal", v).apply()

    var kunciSampai: Long
        get() = p.getLong("kunciSampai", 0)
        set(v) = p.edit().putLong("kunciSampai", v).apply()

    /** Batas jeda yang sama dalam waktu sejak HP menyala (elapsedRealtime): tidak ikut berubah kalau jam HP dimajukan. */
    var kunciSampaiNyala: Long
        get() = p.getLong("kunciSampaiNyala", 0)
        set(v) = p.edit().putLong("kunciSampaiNyala", v).apply()

    /** null = matikan PIN (sekaligus biometrik, karena biometrik butuh PIN sebagai cadangan). */
    fun aturPin(pin: String?) {
        if (pin == null) {
            p.edit().remove("pin").remove("salt").remove("panjang").putBoolean("bio", false).apply()
            return
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val b64 = Base64.getEncoder()
        p.edit().putString("salt", b64.encodeToString(salt)).putString("pin", b64.encodeToString(hashPin(pin, salt))).putInt("panjang", pin.length).apply()
    }

    fun cekPin(pin: String): Boolean {
        val d = Base64.getDecoder()
        val salt = p.getString("salt", null) ?: return false
        val hash = p.getString("pin", null) ?: return false
        return pinCocok(pin, d.decode(salt), d.decode(hash))
    }
}

/** Nilai + aksi pengaturan yang dibutuhkan UI. */
class Setelan(
    val dompetAktif: Set<String>,
    val ubahDompet: (Set<String>) -> Unit,
    val pinAktif: Boolean,
    val aturPin: (String?) -> Unit,
    val biometrik: Boolean,
    val bisaBiometrik: Boolean,
    val ubahBiometrik: (Boolean) -> Unit,
    val saldoAwal: Map<String, Long>,
    val ubahSaldoAwal: (Map<String, Long>) -> Unit,
    val kategori: List<Kategori>,
    val ubahKategori: (List<Kategori>) -> Unit,
    val gantiKategori: (Kategori, Kategori) -> Unit,
    val pemakaian: (Kategori) -> Int,
    val pengingat: Boolean,
    val ubahPengingat: (Boolean) -> Unit,
    val notifBerulang: Boolean,
    val ubahNotifBerulang: (Boolean) -> Unit,
    val jamPengingat: Int,
    val ubahJam: (Int) -> Unit,
    val berulang: List<Berulang>,
    val ubahJadwal: (Berulang, Berulang?) -> Unit, // null = hentikan
    val target: List<Target>,
    val ubahTarget: (List<Target>) -> Unit,
    val backupFolder: String?,
    val backupTerakhir: String?,
    val aturFolderBackup: (android.net.Uri?) -> Unit, // null = matikan
    val backupSekarang: () -> Unit,
    val versi: String,
    val cekPembaruan: () -> Unit,
    val bukaTautan: (String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarPengaturan(s: Setelan, onKembali: () -> Unit) {
    BackHandler(onBack = onKembali)
    var dialogPin by remember { mutableStateOf(false) }
    var kelolaDompet by rememberSaveable { mutableStateOf(false) }
    var kelolaKategori by rememberSaveable { mutableStateOf(false) }
    var lihatBerulang by rememberSaveable { mutableStateOf(false) }
    var dialogJam by remember { mutableStateOf(false) }
    // Android 13+: minta izin notifikasi saat pengingat dinyalakan; pengaturan tetap disimpan walau ditolak
    val ctx = LocalContext.current
    var adaIzin by remember { mutableStateOf(bolehNotif(ctx)) }
    val pilihFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(s.aturFolderBackup) }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { adaIzin = it }
    val mintaIzin = { if (!bolehNotif(ctx) && Build.VERSION.SDK_INT >= 33) izin.launch(Manifest.permission.POST_NOTIFICATIONS) }
    if (kelolaKategori) {
        LayarKategori(s) { kelolaKategori = false }
        return
    }
    if (kelolaDompet) {
        LayarDompet(s) { kelolaDompet = false }
        return
    }
    if (lihatBerulang) {
        LayarBerulang(s) { lihatBerulang = false }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text("Pengaturan") },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Bagian("Keamanan") }
            item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Lock, null) },
                    headlineContent = { Text("Kunci dengan PIN") },
                    supportingContent = { Text(if (s.pinAktif) "Aktif" else "Minta PIN setiap membuka aplikasi") },
                    trailingContent = { Switch(s.pinAktif, { if (it) dialogPin = true else s.aturPin(null) }) },
                )
            }
            if (s.pinAktif) item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Password, null) },
                    headlineContent = { Text("Ubah PIN") },
                    modifier = Modifier.clickable { dialogPin = true },
                )
            }
            item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Fingerprint, null) },
                    headlineContent = { Text("Sidik jari / wajah") },
                    supportingContent = {
                        Text(
                            when {
                                !s.bisaBiometrik -> "Tidak tersedia atau belum didaftarkan di HP ini"
                                !s.pinAktif -> "Aktifkan PIN dulu"
                                else -> "Buka aplikasi tanpa mengetik PIN"
                            },
                        )
                    },
                    trailingContent = { Switch(s.biometrik, s.ubahBiometrik, enabled = s.pinAktif && s.bisaBiometrik) },
                )
            }
            item {
                Text(
                    "Lupa PIN berarti data tidak bisa dibuka. Rutin backup dari menu ⋮.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            item {
                Bagian("Backup otomatis")
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Backup, null) },
                    headlineContent = { Text("Folder backup") },
                    supportingContent = {
                        Text(
                            s.backupFolder?.let { Uri.decode(it).substringAfterLast(':').ifEmpty { "Penyimpanan internal" } }
                                ?: "Belum diatur. Pilih folder (mis. Documents) untuk backup harian otomatis.",
                        )
                    },
                    modifier = Modifier.clickable { pilihFolder.launch(null) },
                )
                if (s.backupFolder != null) {
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.CloudDone, null) },
                        headlineContent = { Text("Backup sekarang") },
                        supportingContent = { Text("Terakhir: ${s.backupTerakhir?.replace('T', ' ') ?: "belum pernah"} · menyimpan 7 backup terakhir") },
                        modifier = Modifier.clickable { s.backupSekarang() },
                    )
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.CloudOff, null) },
                        headlineContent = { Text("Matikan backup otomatis") },
                        supportingContent = { Text("File backup yang sudah ada tidak dihapus") },
                        modifier = Modifier.clickable { s.aturFolderBackup(null) },
                    )
                }
                Text(
                    "File backup tidak terenkripsi. Simpan di folder yang hanya kamu akses.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                Bagian("Pengingat")
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Notifications, null) },
                    headlineContent = { Text("Pengingat harian") },
                    supportingContent = { Text("Hanya muncul kalau hari itu belum ada transaksi") },
                    trailingContent = { Switch(s.pengingat, { s.ubahPengingat(it); if (it) mintaIzin() }) },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Schedule, null) },
                    headlineContent = { Text("Jam pengingat") },
                    trailingContent = { Text("%02d.%02d".format(s.jamPengingat / 60, s.jamPengingat % 60), color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { dialogJam = true },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.EventRepeat, null) },
                    headlineContent = { Text("Notifikasi transaksi berulang") },
                    supportingContent = { Text("Beri tahu saat ada yang jatuh tempo") },
                    trailingContent = { Switch(s.notifBerulang, { s.ubahNotifBerulang(it); if (it) mintaIzin() }) },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Repeat, null) },
                    headlineContent = { Text("Transaksi berulang") },
                    supportingContent = { Text(if (s.berulang.isEmpty()) "Belum ada. Buat dari form transaksi (Ulangi)." else "${s.berulang.size} jadwal aktif") },
                    modifier = Modifier.clickable { lihatBerulang = true },
                )
                if ((s.pengingat || s.notifBerulang) && !adaIzin) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            "Izin notifikasi belum diberikan.", Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                        TextButton({ mintaIzin() }) { Text("Izinkan notifikasi") }
                    }
                }
            }
            item {
                Bagian("Kategori")
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Category, null) },
                    headlineContent = { Text("Kelola kategori") },
                    supportingContent = { Text("${s.kategori.count { !it.masuk }} pengeluaran · ${s.kategori.count { it.masuk }} pemasukan") },
                    modifier = Modifier.clickable { kelolaKategori = true },
                )
            }
            item {
                Bagian("Dompet & rekening")
                val aktif = SEMUA_DOMPET.count { it.first in s.dompetAktif }
                ListItem(
                    leadingContent = { Icon(Icons.Filled.AccountBalanceWallet, null) },
                    headlineContent = { Text("Kelola dompet & rekening") },
                    supportingContent = { Text("$aktif aktif · saldo awal Rp${rp(s.saldoAwal.values.sum())}") },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { kelolaDompet = true },
                )
            }
            item {
                Bagian("Tentang")
                ListItem(
                    leadingContent = { Icon(Icons.Filled.SystemUpdate, null) },
                    headlineContent = { Text("Periksa pembaruan") },
                    supportingContent = { Text("Versi ${s.versi} · dicek otomatis sehari sekali") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { s.cekPembaruan() },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Favorite, null) },
                    headlineContent = { Text("Dukung Cicis") },
                    supportingContent = { Text("Gratis dan tanpa iklan. Traktir lewat Saweria (QRIS, GoPay, OVO, DANA).") },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { s.bukaTautan(SAWERIA) },
                )
            }
        }
    }

    if (dialogJam) DialogJam(s.jamPengingat, onTutup = { dialogJam = false }) { s.ubahJam(it); dialogJam = false }
    if (dialogPin) DialogPin(onTutup = { dialogPin = false }) { s.aturPin(it); dialogPin = false }
}

@Composable
private fun Bagian(judul: String) = Text(
    judul.uppercase(), style = MaterialTheme.typography.titleSmall, fontFamily = BarlowRapat, fontWeight = FontWeight.Bold,
    letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogJam(menit: Int, onTutup: () -> Unit, onSimpan: (Int) -> Unit) {
    val st = rememberTimePickerState(menit / 60, menit % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Jam pengingat") },
        text = { TimeInput(st) },
        confirmButton = { TextButton({ onSimpan(st.hour * 60 + st.minute) }) { Text("Simpan") } },
        dismissButton = { TextButton(onTutup) { Text("Batal") } },
    )
}

/** onSimpan(null) = hapus saldo awal. */
@Composable
fun DialogSaldoAwal(dompet: String, awal: Long?, onTutup: () -> Unit, onSimpan: (Long?) -> Unit) {
    var jumlah by remember { mutableStateOf(awal?.let(::rp) ?: "") }
    val n = parseJumlah(jumlah)
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Saldo awal $dompet") },
        text = {
            OutlinedTextField(
                jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Jumlah") }, prefix = { Text("Rp ") }, singleLine = true,
                isError = jumlah.isNotEmpty() && n == null,
                supportingText = { Text("Kosongkan untuk menghapus") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton({ onSimpan(n) }, enabled = jumlah.isBlank() || n != null) { Text("Simpan") } },
        dismissButton = { TextButton(onTutup) { Text("Batal") } },
    )
}

@Composable
fun DialogPin(onTutup: () -> Unit, onSimpan: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var ulang by remember { mutableStateOf("") }
    val cocok = ulang.isEmpty() || ulang == pin
    val angka = { v: String -> v.filter { it.isDigit() }.take(6) }

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Atur PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    pin, { pin = angka(it) }, label = { Text("PIN baru (4–6 angka)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                OutlinedTextField(
                    ulang, { ulang = angka(it) }, label = { Text("Ulangi PIN") }, singleLine = true,
                    isError = !cocok, supportingText = { if (!cocok) Text("PIN tidak sama") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(pin) }, enabled = pinValid(pin) && pin == ulang) { Text("Simpan") } },
        dismissButton = { TextButton(onTutup) { Text("Batal") } },
    )
}
