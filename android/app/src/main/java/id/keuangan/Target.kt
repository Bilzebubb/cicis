package id.keuangan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

/** Kartu satu target: progres + saran setoran / perkiraan tercapai. */
@Composable
fun KartuTarget(t: Target, txs: List<Tx>, saldoAwal: Map<String, Long>, ringkas: Boolean = false, onClick: () -> Unit) {
    val hari = LocalDate.now()
    val ada = terkumpul(t, txs, saldoAwal)
    val sisa = (t.jumlah - ada).coerceAtLeast(0)
    val rasio = ada.toFloat() / t.jumlah
    val perBulan = setoranPerBulan(t, txs, saldoAwal, hari)
    val tenggat = t.tenggat?.let(LocalDate::parse)

    val (info, baik) = when {
        sisa == 0L -> "Tercapai" to true
        tenggat != null && tenggat.isBefore(hari) -> "Tenggat ${namaBulan(YearMonth.from(tenggat))} terlewat, kurang Rp${rp(sisa)}" to false
        tenggat != null -> perluPerBulan(sisa, tenggat, hari).let { perlu ->
            "Perlu Rp${rp(perlu)}/bulan sampai ${namaBulan(YearMonth.from(tenggat))} · rata-rata kamu Rp${rp(perBulan)}" to (perBulan >= perlu)
        }
        else -> perkiraanTercapai(sisa, perBulan, hari)?.let { "Setoran rata-rata Rp${rp(perBulan)}/bulan → tercapai ±${namaBulan(it)}" to true }
            ?: ("Belum ada setoran 3 bulan terakhir" to false)
    }

    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flag, null, tint = if (sisa == 0L) Hijau else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.nama, fontWeight = FontWeight.SemiBold)
                    Text("Rp${rp(ada)} dari Rp${rp(t.jumlah)}", style = MaterialTheme.typography.bodySmall)
                }
                Text("${(rasio * 100).toInt().coerceAtMost(100)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator({ rasio.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp), color = if (baik) Hijau else Kuning, drawStopIndicator = {})
            if (!ringkas) {
                Text(info, style = MaterialTheme.typography.bodySmall, color = if (baik) MaterialTheme.colorScheme.onSurfaceVariant else Merah, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Sumber: ${if (t.jenis == SumberTarget.Dompet) "saldo ${t.sumber}" else "kategori ${t.sumber}"}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun DialogTarget(
    awal: Target?,
    dompet: List<String>,
    kategoriTabungan: List<String>,
    namaLain: List<String>,
    onTutup: () -> Unit,
    onHapus: (() -> Unit)?,
    onSimpan: (Target) -> Unit,
) {
    var nama by remember { mutableStateOf(awal?.nama ?: "") }
    var jumlah by remember { mutableStateOf(awal?.jumlah?.let(::rp) ?: "") }
    var jenis by remember { mutableStateOf(awal?.jenis ?: SumberTarget.Kategori) }
    var sumber by remember { mutableStateOf(awal?.sumber ?: kategoriTabungan.firstOrNull() ?: "") }
    var tenggat by remember { mutableStateOf(awal?.tenggat) }
    var yakinHapus by remember { mutableStateOf(false) }
    val n = parseJumlah(jumlah)
    val namaBersih = bersih(nama)
    val dobel = namaBersih in namaLain
    val pilihan = if (jenis == SumberTarget.Dompet) dompet else kategoriTabungan

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (awal == null) "Target baru" else "Edit target") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    nama, { nama = it }, label = { Text("Nama target") }, placeholder = { Text("mis. Dana Darurat, DP Rumah") }, singleLine = true,
                    isError = dobel, supportingText = { if (dobel) Text("Nama sudah dipakai") }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Jumlah target") }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Progres dihitung dari", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(SumberTarget.Kategori to "Kategori", SumberTarget.Dompet to "Saldo dompet").forEachIndexed { i, (j, label) ->
                        SegmentedButton(jenis == j, {
                            jenis = j
                            sumber = (if (j == SumberTarget.Dompet) dompet else kategoriTabungan).firstOrNull() ?: ""
                        }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                    }
                }
                Text(
                    if (jenis == SumberTarget.Dompet) "Cocok kalau tabungan ini punya rekening sendiri; progres = saldonya."
                    else "Catat setoran sebagai pengeluaran dengan kategori ini; progres = totalnya.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pilihan) { p -> FilterChip(p == sumber, { sumber = p }, { Text(p) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tenggat", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Switch(tenggat != null, { tenggat = if (it) LocalDate.now().plusYears(1).toString() else null })
                }
                tenggat?.let { tg -> PilihTanggal(tg) { tenggat = it } }
            }
        },
        confirmButton = {
            TextButton(
                { onSimpan(Target(namaBersih, n!!, sumber, jenis, tenggat)) },
                enabled = n != null && namaBersih.isNotEmpty() && !dobel && sumber in pilihan,
            ) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (onHapus != null) TextButton({ if (yakinHapus) onHapus() else yakinHapus = true }) {
                    Text(if (yakinHapus) "Yakin hapus?" else "Hapus", color = Merah)
                }
                TextButton(onTutup) { Text("Batal") }
            }
        },
    )
}
