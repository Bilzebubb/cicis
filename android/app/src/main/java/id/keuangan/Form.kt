package id.keuangan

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
import androidx.compose.material.icons.filled.CalendarMonth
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
    val usul = saran(masuk).filter { it != kategori }.take(8)

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (jadwal != null) "Edit jadwal berulang" else if (awal == null) "Transaksi baru" else "Edit transaksi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Keluar", "Masuk", "Transfer").forEachIndexed { i, s ->
                        SegmentedButton(jenis == i, { jenis = i }, SegmentedButtonDefaults.itemShape(i, 3), enabled = i != 2 || bisaTransfer) { Text(s) }
                    }
                }
                if (!bisaTransfer) Text("Aktifkan minimal 2 dompet di Pengaturan untuk transfer.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Jumlah") }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    supportingText = { if (jumlah.isNotEmpty()) Text(n?.let { "Rp${rp(it)}" } ?: "Jumlah tidak valid") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!transfer) OutlinedTextField(kategori, { kategori = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!transfer && usul.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usul) { k -> SuggestionChip({ kategori = k }, { Text(k) }) }
                    }
                }
                Text(if (transfer) "Dari" else if (masuk) "Masuk ke" else "Bayar dari", style = MaterialTheme.typography.labelLarge)
                PilihDompet(dompetPilihan, dompet) { dompet = it; if (it == ke) ke = dompetPilihan.firstOrNull { d -> d != it } ?: "" }
                if (transfer) {
                    Text("Ke", style = MaterialTheme.typography.labelLarge)
                    PilihDompet(dompetPilihan.filter { it != dompet }, ke) { ke = it }
                    if (awal == null) OutlinedTextField(
                        biaya, { biaya = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Biaya admin (opsional)") }, prefix = { Text("Rp ") }, singleLine = true,
                        isError = nBiaya == null,
                        supportingText = { Text("Dicatat sebagai pengeluaran dari $dompet") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(catatan, { catatan = it }, label = { Text("Catatan (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PilihTanggal(tanggal) { tanggal = it }
                if (awal == null || jadwal != null) {
                    Text("Ulangi", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (jadwal == null) item { FilterChip(ulang == null, { ulang = null }, { Text("Tidak") }) }
                        items(Frekuensi.entries) { fr -> FilterChip(ulang == fr, { ulang = fr }, { Text(fr.name) }) }
                    }
                    if (ulang != null) OutlinedTextField(
                        kali, { kali = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Berapa kali (opsional)") }, singleLine = true,
                        isError = kali.isNotBlank() && nKali == null,
                        supportingText = {
                            Text(if (nKali != null && n != null) "Cicilan: $nKali× Rp${rp(n)} = Rp${rp(nKali * n)}, lalu berhenti" else "Kosongkan untuk terus berulang")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (jadwal != null) Text(
                        "Tanggal di atas = kejadian berikutnya. Perubahan berlaku mulai kejadian itu; transaksi yang sudah tercatat tidak berubah.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else if (ulang != null) Text(
                        "${ulang!!.label} mulai tanggal di atas, dicatat otomatis." + if (transfer && biaya.isNotBlank()) " Biaya admin hanya dicatat sekali." else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton({
                onSimpan(
                    if (!transfer) listOf(Tx(tanggal, masuk, n!!, bersih(kategori), bersih(catatan), dompet))
                    else listOfNotNull(
                        buatTransfer(tanggal, n!!, dompet, ke, bersih(catatan)),
                        nBiaya?.takeIf { it > 0 }?.let { Tx(tanggal, false, it, KATEGORI_BIAYA, "Transfer ke $ke", dompet) },
                    ),
                    ulang, nKali ?: 0,
                )
            }, enabled = valid) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (onHapus != null) {
                    // transaksi bisa diurungkan (snackbar), jadi langsung hapus; jadwal berulang tetap dikonfirmasi
                    TextButton({ if (yakinHapus || jadwal == null) onHapus() else yakinHapus = true }) {
                        val kata = if (jadwal != null) "Hentikan" else "Hapus"
                        Text(if (yakinHapus) "Yakin ${kata.lowercase()}?" else kata, color = Merah)
                    }
                }
                TextButton(onTutup) { Text("Batal") }
            }
        },
    )
}

/** Tombol tanggal (yyyy-MM-dd) yang membuka kalender; dipakai form transaksi & form utang. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihTanggal(tanggal: String, onUbah: (String) -> Unit) {
    var buka by remember { mutableStateOf(false) }
    OutlinedButton({ buka = true }, Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.CalendarMonth, null)
        Spacer(Modifier.width(8.dp))
        Text(namaHari(tanggal) + " " + tanggal.take(4))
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
            dismissButton = { TextButton({ buka = false }) { Text("Batal") } },
        ) { DatePicker(st) }
    }
}

@Composable
private fun PilihDompet(pilihan: List<String>, dipilih: String, onPilih: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(pilihan) { d ->
            FilterChip(d == dipilih, { onPilih(d) }, { Text(d) }, leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(warnaKategori(d))) })
        }
    }
}

@Composable
fun DialogAnggaran(
    kategoriAwal: String,
    jumlahAwal: Long?,
    saran: List<String>,
    onTutup: () -> Unit,
    onSimpan: (String, Long) -> Unit,
    onHapus: (() -> Unit)?,
) {
    var kategori by rememberSaveable { mutableStateOf(kategoriAwal) }
    var jumlah by rememberSaveable { mutableStateOf(jumlahAwal?.let(::rp) ?: "") }
    val n = parseJumlah(jumlah)

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (jumlahAwal == null) "Anggaran baru" else "Edit anggaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(kategori, { kategori = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val usul = saran.filter { it != kategori }.take(8)
                if (usul.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usul) { k -> SuggestionChip({ kategori = k }, { Text(k) }) }
                    }
                }
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Batas per bulan") }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(bersih(kategori), n!!) }, enabled = n != null && kategori.isNotBlank()) { Text("Simpan") } },
        dismissButton = {
            Row {
                if (onHapus != null) TextButton(onHapus) { Text("Hapus", color = Merah) }
                TextButton(onTutup) { Text("Batal") }
            }
        },
    )
}
