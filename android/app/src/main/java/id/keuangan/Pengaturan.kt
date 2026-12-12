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

    /** "" = ikuti bahasa HP, "id", atau "en". */
    var bahasa: String
        get() = p.getString("bahasa", "") ?: ""
        set(v) = p.edit().putString("bahasa", v).apply()
    val bahasaDiatur get() = p.contains("bahasa")

    /** "" = ikuti HP, "terang", atau "gelap". */
    var tema: String
        get() = p.getString("tema", "") ?: ""
        set(v) = p.edit().putString("tema", v).apply()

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
    val bahasa: String,
    val ubahBahasa: (String) -> Unit,
    val ubahTema: (String) -> Unit,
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
    var dialogBahasa by remember { mutableStateOf(false) }
    var dialogTema by remember { mutableStateOf(false) }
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
                title = { Text(t("Pengaturan", "Settings")) },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Kembali", "Back")) } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Bagian(t("Tampilan", "Appearance"))
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Language, null) },
                    headlineContent = { Text(t("Bahasa aplikasi", "App language")) },
                    supportingContent = { Text(namaBahasa(s.bahasa)) },
                    modifier = Modifier.clickable { dialogBahasa = true },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Contrast, null) },
                    headlineContent = { Text(t("Tema", "Theme")) },
                    supportingContent = { Text(namaTema(Tampilan.tema)) },
                    modifier = Modifier.clickable { dialogTema = true },
                )
            }
            item { Bagian(t("Keamanan", "Security")) }
            item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Lock, null) },
                    headlineContent = { Text(t("Kunci dengan PIN", "Lock with PIN")) },
                    supportingContent = { Text(if (s.pinAktif) t("Aktif", "On") else t("Minta PIN setiap membuka aplikasi", "Ask for a PIN every time the app opens")) },
                    trailingContent = { Switch(s.pinAktif, { if (it) dialogPin = true else s.aturPin(null) }) },
                )
            }
            if (s.pinAktif) item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Password, null) },
                    headlineContent = { Text(t("Ubah PIN", "Change PIN")) },
                    modifier = Modifier.clickable { dialogPin = true },
                )
            }
            item {
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Fingerprint, null) },
                    headlineContent = { Text(t("Sidik jari / wajah", "Fingerprint / face")) },
                    supportingContent = {
                        Text(
                            when {
                                !s.bisaBiometrik -> t("Tidak tersedia atau belum didaftarkan di HP ini", "Not available or not set up on this phone")
                                !s.pinAktif -> t("Aktifkan PIN dulu", "Turn on the PIN first")
                                else -> t("Buka aplikasi tanpa mengetik PIN", "Unlock without typing the PIN")
                            },
                        )
                    },
                    trailingContent = { Switch(s.biometrik, s.ubahBiometrik, enabled = s.pinAktif && s.bisaBiometrik) },
                )
            }
            item {
                Text(
                    t("Lupa PIN berarti data tidak bisa dibuka. Rutin backup dari menu ⋮.", "A forgotten PIN means your data can't be opened. Back up regularly from the ⋮ menu."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            item {
                Bagian(t("Backup otomatis", "Auto backup"))
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Backup, null) },
                    headlineContent = { Text(t("Folder backup", "Backup folder")) },
                    supportingContent = {
                        Text(
                            s.backupFolder?.let { Uri.decode(it).substringAfterLast(':').ifEmpty { t("Penyimpanan internal", "Internal storage") } }
                                ?: t("Belum diatur. Pilih folder (mis. Documents) untuk backup harian otomatis.", "Not set. Pick a folder (e.g. Documents) for a daily automatic backup."),
                        )
                    },
                    modifier = Modifier.clickable { pilihFolder.launch(null) },
                )
                if (s.backupFolder != null) {
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.CloudDone, null) },
                        headlineContent = { Text(t("Backup sekarang", "Back up now")) },
                        supportingContent = {
                            val kapan = s.backupTerakhir?.replace('T', ' ') ?: t("belum pernah", "never")
                            Text(t("Terakhir: $kapan · menyimpan 7 backup terakhir", "Last: $kapan · keeps the 7 newest backups"))
                        },
                        modifier = Modifier.clickable { s.backupSekarang() },
                    )
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.CloudOff, null) },
                        headlineContent = { Text(t("Matikan backup otomatis", "Turn off auto backup")) },
                        supportingContent = { Text(t("File backup yang sudah ada tidak dihapus", "Existing backup files are not deleted")) },
                        modifier = Modifier.clickable { s.aturFolderBackup(null) },
                    )
                }
                Text(
                    t("File backup tidak terenkripsi. Simpan di folder yang hanya kamu akses.", "Backup files are not encrypted. Keep them in a folder only you can access."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                Bagian(t("Pengingat", "Reminders"))
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Notifications, null) },
                    headlineContent = { Text(t("Pengingat harian", "Daily reminder")) },
                    supportingContent = { Text(t("Hanya muncul kalau hari itu belum ada transaksi", "Only shows if nothing was recorded that day")) },
                    trailingContent = { Switch(s.pengingat, { s.ubahPengingat(it); if (it) mintaIzin() }) },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Schedule, null) },
                    headlineContent = { Text(t("Jam pengingat", "Reminder time")) },
                    trailingContent = { Text("%02d.%02d".format(s.jamPengingat / 60, s.jamPengingat % 60), color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { dialogJam = true },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.EventRepeat, null) },
                    headlineContent = { Text(t("Notifikasi transaksi berulang", "Recurring transaction alerts")) },
                    supportingContent = { Text(t("Beri tahu saat ada yang jatuh tempo", "Notify me when one is due")) },
                    trailingContent = { Switch(s.notifBerulang, { s.ubahNotifBerulang(it); if (it) mintaIzin() }) },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Repeat, null) },
                    headlineContent = { Text(t("Transaksi berulang", "Recurring transactions")) },
                    supportingContent = {
                        Text(
                            if (s.berulang.isEmpty()) t("Belum ada. Buat dari form transaksi (Ulangi).", "None yet. Create one from the transaction form (Repeat).")
                            else t("${s.berulang.size} jadwal aktif", "${s.berulang.size} active schedules"),
                        )
                    },
                    modifier = Modifier.clickable { lihatBerulang = true },
                )
                if ((s.pengingat || s.notifBerulang) && !adaIzin) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            t("Izin notifikasi belum diberikan.", "Notification permission not granted."), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                        TextButton({ mintaIzin() }) { Text(t("Izinkan notifikasi", "Allow notifications")) }
                    }
                }
            }
            item {
                Bagian(t("Kategori", "Categories"))
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Category, null) },
                    headlineContent = { Text(t("Kelola kategori", "Manage categories")) },
                    supportingContent = {
                        val k = s.kategori.count { !it.masuk }; val m = s.kategori.count { it.masuk }
                        Text(t("$k pengeluaran · $m pemasukan", "$k expense · $m income"))
                    },
                    modifier = Modifier.clickable { kelolaKategori = true },
                )
            }
            item {
                Bagian(t("Dompet & rekening", "Wallets & accounts"))
                val aktif = SEMUA_DOMPET.count { it.first in s.dompetAktif }
                ListItem(
                    leadingContent = { Icon(Icons.Filled.AccountBalanceWallet, null) },
                    headlineContent = { Text(t("Kelola dompet & rekening", "Manage wallets & accounts")) },
                    supportingContent = {
                        val awal = rp(s.saldoAwal.values.sum())
                        Text(t("$aktif aktif · saldo awal Rp$awal", "$aktif active · opening balance Rp$awal"))
                    },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { kelolaDompet = true },
                )
            }
            item {
                Bagian(t("Tentang", "About"))
                ListItem(
                    leadingContent = { Icon(Icons.Filled.SystemUpdate, null) },
                    headlineContent = { Text(t("Periksa pembaruan", "Check for updates")) },
                    supportingContent = { Text(t("Versi ${s.versi} · dicek otomatis sehari sekali", "Version ${s.versi} · checked automatically once a day")) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { s.cekPembaruan() },
                )
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Favorite, null) },
                    headlineContent = { Text(t("Dukung Cicis", "Support Cicis")) },
                    supportingContent = { Text(t("Gratis dan tanpa iklan. Traktir lewat Saweria (QRIS, GoPay, OVO, DANA).", "Free, with no ads. Buy me a coffee on Saweria (QRIS, GoPay, OVO, DANA).")) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { s.bukaTautan(SAWERIA) },
                )
            }
        }
    }

    if (dialogBahasa) DialogPilihan(t("Bahasa aplikasi", "App language"), listOf("", "id", "en"), s.bahasa, ::namaBahasa, { dialogBahasa = false }, s.ubahBahasa)
    if (dialogTema) DialogPilihan(t("Tema", "Theme"), listOf("", "terang", "gelap"), Tampilan.tema, ::namaTema, { dialogTema = false }, s.ubahTema)
    if (dialogJam) DialogJam(s.jamPengingat, onTutup = { dialogJam = false }) { s.ubahJam(it); dialogJam = false }
    if (dialogPin) DialogPin(onTutup = { dialogPin = false }) { s.aturPin(it); dialogPin = false }
}

@Composable
private fun DialogPilihan(judul: String, pilihan: List<String>, dipilih: String, nama: (String) -> String, onTutup: () -> Unit, onPilih: (String) -> Unit) =
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(judul) },
        text = {
            Column {
                pilihan.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPilih(p); onTutup() }.padding(vertical = 12.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        RadioButton(dipilih == p, null)
                        Text(nama(p), Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onTutup) { Text(t("Tutup", "Close")) } },
    )

private fun namaTema(k: String) = when (k) { "terang" -> t("Terang", "Light"); "gelap" -> t("Gelap", "Dark"); else -> t("Ikuti HP", "Use phone setting") }

/** Nama bahasa ditulis dalam bahasanya sendiri, supaya tetap terbaca setelah salah pilih. */
private fun namaBahasa(b: String) = when (b) { "id" -> "Bahasa Indonesia"; "en" -> "English"; else -> t("Ikuti bahasa HP", "Use phone language") }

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
        title = { Text(t("Jam pengingat", "Reminder time")) },
        text = { TimeInput(st) },
        confirmButton = { TextButton({ onSimpan(st.hour * 60 + st.minute) }) { Text(t("Simpan", "Save")) } },
        dismissButton = { TextButton(onTutup) { Text(t("Batal", "Cancel")) } },
    )
}

/** onSimpan(null) = hapus saldo awal. */
@Composable
fun DialogSaldoAwal(dompet: String, awal: Long?, onTutup: () -> Unit, onSimpan: (Long?) -> Unit) {
    var jumlah by remember { mutableStateOf(awal?.let(::rp) ?: "") }
    val n = parseJumlah(jumlah)
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(t("Saldo awal ", "Opening balance: ") + namaDompet(dompet)) },
        text = {
            OutlinedTextField(
                jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(t("Jumlah", "Amount")) }, prefix = { Text("Rp ") }, singleLine = true,
                isError = jumlah.isNotEmpty() && n == null,
                supportingText = { Text(t("Kosongkan untuk menghapus", "Leave empty to remove")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton({ onSimpan(n) }, enabled = jumlah.isBlank() || n != null) { Text(t("Simpan", "Save")) } },
        dismissButton = { TextButton(onTutup) { Text(t("Batal", "Cancel")) } },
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
        title = { Text(t("Atur PIN", "Set PIN")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    pin, { pin = angka(it) }, label = { Text(t("PIN baru (4–6 angka)", "New PIN (4–6 digits)")) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                OutlinedTextField(
                    ulang, { ulang = angka(it) }, label = { Text(t("Ulangi PIN", "Repeat PIN")) }, singleLine = true,
                    isError = !cocok, supportingText = { if (!cocok) Text(t("PIN tidak sama", "PINs don't match")) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(pin) }, enabled = pinValid(pin) && pin == ulang) { Text(t("Simpan", "Save")) } },
        dismissButton = { TextButton(onTutup) { Text(t("Batal", "Cancel")) } },
    )
}
