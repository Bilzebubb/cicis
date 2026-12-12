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
                    Text(t("Utang & piutang", "Debts & loans"), fontWeight = FontWeight.SemiBold)
                    Text(t("Catat pinjaman ke/dari orang lain", "Track money lent to or borrowed from others"), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Angka(t("Piutang (ditagih)", "Owed to you"), piutang, Hijau, Modifier.weight(1f))
                Angka(t("Utang (dibayar)", "You owe"), utang, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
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
                title = { Text(t("Utang & piutang", "Debts & loans")) },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Kembali", "Back")) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { dialog = "" to 0L }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(t("Catat", "Add")) })
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            item {
                Text(
                    t(
                        "Pinjaman mengubah saldo dompet, tapi tidak dihitung sebagai pemasukan/pengeluaran. " +
                            "Ketuk nama untuk mencatat pelunasan atau pinjaman baru. Riwayatnya bisa dicari di tab Transaksi.",
                        "Loans change wallet balances but don't count as income or expenses. " +
                            "Tap a name to record a repayment or a new loan. Search the Transactions tab for the history.",
                    ),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            if (sisa.isEmpty()) item { Kosong(Icons.Filled.Handshake, t("Belum ada utang atau piutang", "No debts or loans yet")) }
            items(belum) { (p, n) ->
                ListItem(
                    leadingContent = { Avatar(p) },
                    headlineContent = { Text(p, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text((if (n > 0) t("Berutang ke kamu", "Owes you") else t("Kamu berutang", "You owe")) + t(" · terakhir ", " · last ") + namaHari(terakhir.getValue(p))) },
                    trailingContent = { Text("Rp${rp(Math.abs(n))}", color = if (n > 0) Hijau else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = p to n },
                )
            }
            if (lunas.isNotEmpty()) item { Judul(t("Lunas", "Settled")) }
            items(lunas) { p ->
                ListItem(
                    leadingContent = { Avatar(p) },
                    headlineContent = { Text(p) },
                    trailingContent = { Text(t("Lunas", "Settled"), color = MaterialTheme.colorScheme.onSurfaceVariant) },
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
        title = { Text(if (pihakAwal.isEmpty()) t("Catat utang / piutang", "Record a debt or loan") else pihakAwal) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pihakAwal.isEmpty()) {
                    OutlinedTextField(pihak, { pihak = it }, label = { Text(t("Nama orang / pihak", "Person or party")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val usul = saranPihak.filter { it != pihak && it.contains(pihak.trim(), true) }
                    if (usul.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usul) { SuggestionChip({ pihak = it }, { Text(it) }) }
                    }
                }
                AksiUtang.entries.chunked(2).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        baris.forEach { a -> FilterChip(aksi == a, { aksi = a }, { Text(a.tampil) }, Modifier.weight(1f)) }
                    }
                }
                Text(
                    when (aksi) {
                        AksiUtang.Meminjamkan -> t("Uang keluar dari dompet, ${pihak.ifBlank { "dia" }} berutang ke kamu.", "Money leaves your wallet; ${pihak.ifBlank { "they" }} owe you.")
                        AksiUtang.TerimaPelunasan -> t("${pihak.ifBlank { "Dia" }} mengembalikan uang, masuk ke dompet.", "${pihak.ifBlank { "They" }} paid you back; money goes into your wallet.")
                        AksiUtang.Meminjam -> t("Kamu menerima pinjaman, masuk ke dompet.", "You borrowed money; it goes into your wallet.")
                        AksiUtang.BayarUtang -> t("Kamu membayar utang, keluar dari dompet.", "You repaid a debt; money leaves your wallet.")
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(t("Jumlah", "Amount")) }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(if (aksi.masuk) t("Masuk ke", "Into") else t("Dari", "From"), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dompetPilihan) { d ->
                        FilterChip(d == dompet, { dompet = d }, { Text(namaDompet(d)) }, leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(warnaDompet(d))) })
                    }
                }
                OutlinedTextField(catatan, { catatan = it }, label = { Text(t("Catatan (opsional)", "Note (optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PilihTanggal(tanggal) { tanggal = it }
            }
        },
        confirmButton = {
            TextButton(
                { onSimpan(buatUtang(tanggal, aksi, n!!, bersih(pihak), dompet, bersih(catatan))) },
                enabled = n != null && pihak.isNotBlank(),
            ) { Text(t("Simpan", "Save")) }
        },
        dismissButton = { TextButton(onTutup) { Text(t("Batal", "Cancel")) } },
    )
}
