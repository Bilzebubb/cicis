package id.keuangan

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormTransaksi(
    awal: Tx?,
    dompetPilihan: List<String>,
    dompetBaru: String,
    tanggalBaru: LocalDate,
    saran: (Boolean) -> List<String>,
    tambahKategori: (Kategori) -> Unit,
    onTutup: () -> Unit,
    onSimpan: (List<Tx>, Frekuensi?, Int) -> Unit, // 1 transaksi atau transfer + biaya admin; frekuensi != null = jadikan berulang (hanya transaksi pertama), Int = berapa kali (0 = terus)
    onHapus: (() -> Unit)?,
    jadwal: Frekuensi? = null, // != null: mengedit jadwal berulang (awal.tanggal = kejadian berikutnya)
    sisaKali: Int = 0, // jadwal cicilan: kejadian tersisa

    jenisBaru: Int = 0, // transaksi baru: 0 keluar, 1 masuk, 2 transfer (dari shortcut/widget)
) {
    // 0 pengeluaran, 1 pemasukan, 2 transfer
    var jenis by rememberSaveable { mutableIntStateOf(when {
        awal != null -> if (awal.transfer) 2 else if (awal.masuk) 1 else 0
        jenisBaru == 2 && dompetPilihan.size < 2 -> 0
        else -> jenisBaru
    }) }
    val masuk = jenis == 1
    val transfer = jenis == 2
    var ke by rememberSaveable { mutableStateOf(awal?.ke ?: dompetPilihan.firstOrNull { it != dompetBaru } ?: "") }
    var biaya by rememberSaveable { mutableStateOf("") }
    var ulang by rememberSaveable { mutableStateOf(jadwal) }
    var kali by rememberSaveable { mutableStateOf(if (sisaKali > 0) "$sisaKali" else "") }
    val nKali = kali.toIntOrNull()?.takeIf { it > 0 }
    var jumlah by rememberSaveable { mutableStateOf(awal?.jumlah?.let(::rp) ?: "") }
    var kategori by rememberSaveable { mutableStateOf(awal?.kategori ?: "") }
    var catatan by rememberSaveable { mutableStateOf(awal?.catatan ?: "") }
    var tanggal by rememberSaveable { mutableStateOf(awal?.tanggal ?: tanggalBaru.toString()) }
    var dompet by rememberSaveable { mutableStateOf(awal?.dompet ?: dompetBaru) }
    var yakinHapus by remember { mutableStateOf(false) }
    val n = parseJumlah(jumlah)
    val nBiaya = if (biaya.isBlank()) 0L else parseJumlah(biaya)
    val bisaTransfer = dompetPilihan.size >= 2
    val valid = n != null && (ulang == null || kali.isBlank() || nKali != null) && if (transfer) dompet != ke && ke in dompetPilihan && nBiaya != null else kategori.isNotBlank()

    val simpan = {
        onSimpan(
            if (!transfer) listOf(Tx(tanggal, masuk, n!!, kategoriAda(saran(masuk), kategori) ?: bersih(kategori), bersih(catatan), dompet))
            else listOfNotNull(
                buatTransfer(tanggal, n!!, dompet, ke, bersih(catatan)),
                nBiaya?.takeIf { it > 0 }?.let { Tx(tanggal, false, it, kategoriBiaya(saran(false)), t("Transfer ke $ke", "Transfer to ${namaDompet(ke)}"), dompet) },
            ),
            ulang, nKali ?: 0,
        )
    }
    // layar penuh dengan bar biru tua (pola dialog layar penuh M3), bukan AlertDialog tinggi
    Dialog(onTutup, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // jendela dialog digambar sampai tepi; ikon status bar mengikuti tema
        val gelap = isSystemInDarkTheme()
        val jendela = (LocalView.current.parent as? DialogWindowProvider)?.window
        val view = LocalView.current
        SideEffect { jendela?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !gelap } }
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = warnaBarPeron(),
                    navigationIcon = { IconButton(onTutup) { Icon(Icons.Filled.Close, t("Tutup", "Close")) } },
                    title = { Text(if (jadwal != null) t("Edit jadwal", "Edit schedule") else if (awal == null) t("Transaksi baru", "New transaction") else t("Edit transaksi", "Edit transaction")) },
                    actions = {
                        TextButton({ simpan() }, enabled = valid, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)) {
                            Text(t("SIMPAN", "SAVE"), fontFamily = BarlowRapat, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    },
                )
            },
        ) { pad ->
            val px = Modifier.padding(horizontal = 20.dp)
            val tepi = PaddingValues(horizontal = 20.dp) // baris chip menggeser sampai tepi, tidak terpotong padding
            Column(Modifier.padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(px.fillMaxWidth()) {
                    listOf(t("Keluar", "Expense"), t("Masuk", "Income"), "Transfer").forEachIndexed { i, s ->
                        // kategori pengeluaran tidak berlaku untuk pemasukan (dan sebaliknya); label sistem transaksi netral tetap
                        SegmentedButton(jenis == i, { if (i != jenis && awal?.netral != true) kategori = ""; jenis = i }, SegmentedButtonDefaults.itemShape(i, 3), enabled = i != 2 || bisaTransfer, colors = warnaSegmen(), icon = {}) { Text(s) }
                    }
                }
                if (!bisaTransfer) Text(t("Aktifkan minimal 2 dompet di Pengaturan untuk transfer.", "Turn on at least 2 wallets in Settings to transfer."), style = MaterialTheme.typography.bodySmall, modifier = px)
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(t("Jumlah", "Amount")) }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    supportingText = if (jumlah.isNotEmpty()) ({ Text(n?.let { "Rp${rp(it)}" } ?: t("Jumlah tidak valid", "Invalid amount")) }) else null,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = px.fillMaxWidth(),
                )
                // utang & penyesuaian saldo: kategorinya label sistem, bukan kategori pilihan; tetap terbawa saat disimpan
                if (!transfer && awal?.netral != true) PilihKategori(kategori, { kategori = it }, saran(masuk), masuk, px, tepi) { tambahKategori(it); kategori = it.nama }
                Label(if (transfer) t("Dari", "From") else if (masuk) t("Masuk ke", "Into") else t("Bayar dari", "Paid from"), px)
                PilihDompet(dompetPilihan, dompet, tepi) { dompet = it; if (it == ke) ke = dompetPilihan.firstOrNull { d -> d != it } ?: "" }
                if (transfer) {
                    Label(t("Ke", "To"), px)
                    PilihDompet(dompetPilihan.filter { it != dompet }, ke, tepi) { ke = it }
                    if (awal == null) OutlinedTextField(
                        biaya, { biaya = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(t("Biaya admin (opsional)", "Admin fee (optional)")) }, prefix = { Text("Rp ") }, singleLine = true,
                        isError = nBiaya == null,
                        supportingText = { Text(t("Dicatat sebagai pengeluaran dari $dompet", "Recorded as an expense from ${namaDompet(dompet)}")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = px.fillMaxWidth(),
                    )
                }
                OutlinedTextField(catatan, { catatan = it }, label = { Text(t("Catatan (opsional)", "Note (optional)")) }, singleLine = true, modifier = px.fillMaxWidth())
                Box(px) { PilihTanggal(tanggal) { tanggal = it } }
                if (awal == null || jadwal != null) {
                    Label(t("Ulangi", "Repeat"), px)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = tepi) {
                        if (jadwal == null) item { FilterChip(ulang == null, { ulang = null }, { Text(t("Tidak", "Never")) }) }
                        items(Frekuensi.entries) { fr -> FilterChip(ulang == fr, { ulang = fr }, { Text(if (Bahasa.inggris) fr.label else fr.name) }) }
                    }
                    if (ulang != null) OutlinedTextField(
                        kali, { kali = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(t("Berapa kali (opsional)", "How many times (optional)")) }, singleLine = true,
                        isError = kali.isNotBlank() && nKali == null,
                        supportingText = {
                            Text(
                                if (nKali != null && n != null) "$nKali× Rp${rp(n)} = Rp${rp(nKali * n)}".let { s -> t("Cicilan: $s, lalu berhenti", "Installments: $s, then stops") }
                                else t("Kosongkan untuk terus berulang", "Leave empty to repeat forever"),
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = px.fillMaxWidth(),
                    )
                    if (jadwal != null) Text(
                        t(
                            "Tanggal di atas = kejadian berikutnya. Perubahan berlaku mulai kejadian itu; transaksi yang sudah tercatat tidak berubah.",
                            "The date above is the next occurrence. Changes apply from then on; transactions already recorded stay as they are.",
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = px,
                    )
                    else if (ulang != null) Text(
                        t("${ulang!!.label} mulai tanggal di atas, dicatat otomatis.", "${ulang!!.label} from the date above, recorded automatically.") +
                            if (transfer && biaya.isNotBlank()) t(" Biaya admin hanya dicatat sekali.", " The admin fee is recorded only once.") else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = px,
                    )
                }
                if (onHapus != null) {
                    // transaksi bisa diurungkan (snackbar), jadi langsung hapus; jadwal berulang tetap dikonfirmasi
                    TextButton({ if (yakinHapus || jadwal == null) onHapus() else yakinHapus = true }, px) {
                        val kata = if (jadwal != null) t("Hentikan", "Stop") else t("Hapus", "Delete")
                        Text(if (yakinHapus) t("Yakin ${kata.lowercase()}?", "Really ${kata.lowercase()}?") else kata, color = Merah)
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(teks: String, modifier: Modifier) =
    Text(teks, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

/** Tombol tanggal (yyyy-MM-dd) yang membuka kalender; dipakai form transaksi & form utang. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihTanggal(tanggal: String, onUbah: (String) -> Unit) {
    var buka by remember { mutableStateOf(false) }
    OutlinedButton({ buka = true }, Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.CalendarMonth, null)
        Spacer(Modifier.width(8.dp))
        Text(namaHari(tanggal) + t(" ", ", ") + tanggal.take(4))
    }
    if (buka) {
        // DatePicker bekerja dalam milidetik UTC
        val st = rememberDatePickerState(LocalDate.parse(tanggal).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { buka = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let { onUbah(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    buka = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ buka = false }) { Text(t("Batal", "Cancel")) } },
        ) { DatePicker(st) }
    }
}

@Composable
private fun PilihDompet(pilihan: List<String>, dipilih: String, tepi: PaddingValues = PaddingValues(0.dp), onPilih: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = tepi) {
        items(pilihan) { d ->
            FilterChip(d == dipilih, { onPilih(d) }, { Text(namaDompet(d)) }, leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(warnaDompet(d))) })
        }
    }
}

/**
 * Kolom kategori + baris chip: semua kategori, tersaring sesuai ketikan.
 * Ketikan yang belum ada di daftar menawarkan "Buat" (pengeluaran: sekalian pilih kelompok 50/30/20).
 */
@Composable
fun PilihKategori(
    teks: String,
    onTeks: (String) -> Unit,
    saran: List<String>,
    masuk: Boolean,
    modifier: Modifier,
    tepi: PaddingValues,
    semua: List<String> = saran, // untuk cek "sudah ada"; chip boleh menyembunyikan sebagian (mis. yang sudah punya anggaran)
    onBuat: (Kategori) -> Unit,
) {
    val nama = bersih(teks).trim()
    val baru = nama.isNotEmpty() && kategoriAda(semua, nama) == null
    val cocok = cariKategori(saran, teks)
    val kelompok = if (masuk) listOf(Kelompok.Pemasukan) else listOf(Kelompok.Kebutuhan, Kelompok.Keinginan, Kelompok.Tabungan)
    OutlinedTextField(
        teks, onTeks, label = { Text(t("Kategori", "Category")) }, singleLine = true, modifier = modifier.fillMaxWidth(),
        supportingText = if (!baru) null else ({
            Text(
                if (masuk) t("\"$nama\" belum ada di daftar kategori.", "\"$nama\" isn't in your categories yet.")
                else t("\"$nama\" belum ada. Buat kategori baru dan pilih kelompoknya:", "\"$nama\" doesn't exist yet. Create it and pick its group:"),
            )
        }),
    )
    if (cocok.isNotEmpty() || baru) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = tepi) {
            items(cocok) { k -> SuggestionChip({ onTeks(k) }, { Text(k) }) }
            if (baru) items(kelompok) { k ->
                AssistChip(
                    { onBuat(Kategori(nama, k)) },
                    { Text(if (masuk) t("Buat \"$nama\"", "Create \"$nama\"") else t("Buat sebagai ${k.label}", "Create as ${k.label}")) },
                    leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) },
                )
            }
        }
    }
}

@Composable
fun DialogAnggaran(
    kategoriAwal: String,
    jumlahAwal: Long?,
    saran: List<String>,
    sudahAda: Set<String>, // sudah punya anggaran: tidak ditawarkan sebagai chip
    tambahKategori: (Kategori) -> Unit,
    onTutup: () -> Unit,
    onSimpan: (String, Long) -> Unit,
    onHapus: (() -> Unit)?,
) {
    var kategori by rememberSaveable { mutableStateOf(kategoriAwal) }
    var jumlah by rememberSaveable { mutableStateOf(jumlahAwal?.let(::rp) ?: "") }
    val n = parseJumlah(jumlah)

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (jumlahAwal == null) t("Anggaran baru", "New budget") else t("Edit anggaran", "Edit budget")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PilihKategori(kategori, { kategori = it }, saran.filter { it !in sudahAda }, masuk = false, Modifier, PaddingValues(), semua = saran) { tambahKategori(it); kategori = it.nama }
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(t("Batas per bulan", "Monthly limit")) }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(kategoriAda(saran, kategori) ?: bersih(kategori), n!!) }, enabled = n != null && kategori.isNotBlank()) { Text(t("Simpan", "Save")) } },
        dismissButton = {
            Row {
                if (onHapus != null) TextButton(onHapus) { Text(t("Hapus", "Delete"), color = Merah) }
                TextButton(onTutup) { Text(t("Batal", "Cancel")) }
            }
        },
    )
}
