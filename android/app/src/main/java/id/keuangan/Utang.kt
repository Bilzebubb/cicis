package id.keuangan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Ringkasan di Beranda; ketuk untuk membuka daftar utang & piutang. */
@Composable
fun KartuUtang(txs: List<Tx>, onBuka: () -> Unit) {
    val sisa = saldoUtang(txs)
    val piutang = sisa.values.filter { it > 0 }.sum()
    val utang = -sisa.values.filter { it < 0 }.sum()
    Kartu(Modifier.padding(top = 12.dp), onClick = onBuka) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Handshake, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            if (piutang == 0L && utang == 0L) {
                Column(Modifier.weight(1f)) {
                    Text("Utang & piutang", fontWeight = FontWeight.SemiBold)
                    Text("Catat pinjaman ke/dari orang lain", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Angka("Piutang (ditagih)", piutang, Hijau, Modifier.weight(1f))
                Angka("Utang (dibayar)", utang, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarUtang(txs: List<Tx>, dompetPilihan: List<String>, onTambah: (Tx) -> Unit, onKembali: () -> Unit) {
    BackHandler(onBack = onKembali)
    val sisa = saldoUtang(txs)
    val terakhir = txs.filter { it.pihak != null }.groupBy { it.pihak!! }.mapValues { (_, v) -> v.maxOf { it.tanggal } }
    val belum = sisa.filter { it.value != 0L }.entries.sortedByDescending { Math.abs(it.value) }
    val lunas = sisa.filter { it.value == 0L }.keys.sorted()
    var dialog by remember { mutableStateOf<Pair<String, Long>?>(null) } // (pihak, sisa); ("", 0) = catat baru

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text("Utang & piutang") },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { dialog = "" to 0L }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Catat") })
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            item {
                Text(
                    "Pinjaman mengubah saldo dompet, tapi tidak dihitung sebagai pemasukan/pengeluaran. " +
                        "Ketuk nama untuk mencatat pelunasan atau pinjaman baru. Riwayatnya bisa dicari di tab Transaksi.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            if (sisa.isEmpty()) item { Kosong(Icons.Filled.Handshake, "Belum ada utang atau piutang") }
            items(belum) { (p, n) ->
                ListItem(
                    leadingContent = { Avatar(p) },
                    headlineContent = { Text(p, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text((if (n > 0) "Berutang ke kamu" else "Kamu berutang") + " · terakhir ${namaHari(terakhir.getValue(p))}") },
                    trailingContent = { Text("Rp${rp(Math.abs(n))}", color = if (n > 0) Hijau else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = p to n },
                )
            }
            if (lunas.isNotEmpty()) item { Judul("Lunas") }
            items(lunas) { p ->
                ListItem(
                    leadingContent = { Avatar(p) },
                    headlineContent = { Text(p) },
                    trailingContent = { Text("Lunas", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = p to 0L },
                )
            }
        }
    }

    dialog?.let { (p, n) ->
        DialogUtang(p, n, sisa.keys.sorted(), dompetPilihan, onTutup = { dialog = null }) { onTambah(it); dialog = null }
    }
}

/** `sisa` > 0: dia berutang ke kita → usul "Terima pelunasan"; < 0 → "Bayar utang". */
@Composable
fun DialogUtang(pihakAwal: String, sisa: Long, saranPihak: List<String>, dompetPilihan: List<String>, onTutup: () -> Unit, onSimpan: (Tx) -> Unit) {
    var pihak by remember { mutableStateOf(pihakAwal) }
    var aksi by remember { mutableStateOf(if (sisa > 0) AksiUtang.TerimaPelunasan else if (sisa < 0) AksiUtang.BayarUtang else AksiUtang.Meminjamkan) }
    var jumlah by remember { mutableStateOf(if (sisa != 0L) rp(Math.abs(sisa)) else "") }
    var dompet by remember { mutableStateOf(dompetPilihan.first()) }
    var catatan by remember { mutableStateOf("") }
    var tanggal by remember { mutableStateOf(LocalDate.now().toString()) }
    val n = parseJumlah(jumlah)

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (pihakAwal.isEmpty()) "Catat utang / piutang" else pihakAwal) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pihakAwal.isEmpty()) {
                    OutlinedTextField(pihak, { pihak = it }, label = { Text("Nama orang / pihak") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val usul = saranPihak.filter { it != pihak && it.contains(pihak.trim(), true) }
                    if (usul.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usul) { SuggestionChip({ pihak = it }, { Text(it) }) }
                    }
                }
                AksiUtang.entries.chunked(2).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        baris.forEach { a -> FilterChip(aksi == a, { aksi = a }, { Text(a.label) }, Modifier.weight(1f)) }
                    }
                }
                Text(
                    when (aksi) {
                        AksiUtang.Meminjamkan -> "Uang keluar dari dompet, ${pihak.ifBlank { "dia" }} berutang ke kamu."
                        AksiUtang.TerimaPelunasan -> "${pihak.ifBlank { "Dia" }} mengembalikan uang, masuk ke dompet."
                        AksiUtang.Meminjam -> "Kamu menerima pinjaman, masuk ke dompet."
                        AksiUtang.BayarUtang -> "Kamu membayar utang, keluar dari dompet."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Jumlah") }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(if (aksi.masuk) "Masuk ke" else "Dari", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dompetPilihan) { d ->
                        FilterChip(d == dompet, { dompet = d }, { Text(d) }, leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(warnaDompet(d))) })
                    }
                }
                OutlinedTextField(catatan, { catatan = it }, label = { Text("Catatan (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PilihTanggal(tanggal) { tanggal = it }
            }
        },
        confirmButton = {
            TextButton(
                { onSimpan(buatUtang(tanggal, aksi, n!!, bersih(pihak), dompet, bersih(catatan))) },
                enabled = n != null && pihak.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onTutup) { Text("Batal") } },
    )
}
