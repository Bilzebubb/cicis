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
fun KartuTarget(tg: Target, txs: List<Tx>, saldoAwal: Map<String, Long>, ringkas: Boolean = false, onClick: () -> Unit) {
    val hari = LocalDate.now()
    val ada = terkumpul(tg, txs, saldoAwal)
    val sisa = (tg.jumlah - ada).coerceAtLeast(0)
    val rasio = ada.toFloat() / tg.jumlah
    val perBulan = setoranPerBulan(tg, txs, saldoAwal, hari)
    val tenggat = tg.tenggat?.let(LocalDate::parse)

    val (info, baik) = when {
        sisa == 0L -> t("Tercapai", "Reached") to true
        tenggat != null && tenggat.isBefore(hari) -> namaBulan(YearMonth.from(tenggat)).let { b ->
            t("Tenggat $b terlewat, kurang Rp${rp(sisa)}", "Missed the $b deadline, Rp${rp(sisa)} short")
        } to false
        tenggat != null -> perluPerBulan(sisa, tenggat, hari).let { perlu ->
            val b = namaBulan(YearMonth.from(tenggat))
            t("Perlu Rp${rp(perlu)}/bulan sampai $b · rata-rata kamu Rp${rp(perBulan)}", "Needs Rp${rp(perlu)}/month until $b · your average Rp${rp(perBulan)}") to (perBulan >= perlu)
        }
        else -> perkiraanTercapai(sisa, perBulan, hari)?.let {
            t("Setoran rata-rata Rp${rp(perBulan)}/bulan → tercapai ±${namaBulan(it)}", "Average Rp${rp(perBulan)}/month → reached around ${namaBulan(it)}") to true
        } ?: (t("Belum ada setoran 3 bulan terakhir", "Nothing saved in the last 3 months") to false)
    }

    Kartu(onClick = onClick) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flag, null, tint = if (sisa == 0L) Hijau else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tg.nama, fontWeight = FontWeight.SemiBold)
                    Text(t("Rp${rp(ada)} dari Rp${rp(tg.jumlah)}", "Rp${rp(ada)} of Rp${rp(tg.jumlah)}"), style = MaterialTheme.typography.bodySmall)
                }
                Text("${(rasio * 100).toInt().coerceAtMost(100)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Garis(rasio, if (baik) Hijau else Kuning, Modifier.fillMaxWidth())
            if (!ringkas) {
                Text(info, style = MaterialTheme.typography.bodySmall, color = if (baik) MaterialTheme.colorScheme.onSurfaceVariant else Merah, modifier = Modifier.padding(top = 8.dp))
                Text(
                    if (tg.jenis == SumberTarget.Dompet) t("Sumber: saldo ${tg.sumber}", "Source: ${namaDompet(tg.sumber)} balance") else t("Sumber: kategori ${tg.sumber}", "Source: category ${tg.sumber}"),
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
        title = { Text(if (awal == null) t("Target baru", "New goal") else t("Edit target", "Edit goal")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    nama, { nama = it }, label = { Text(t("Nama target", "Goal name")) }, placeholder = { Text(t("mis. Dana Darurat, DP Rumah", "e.g. Emergency fund, House down payment")) }, singleLine = true,
                    isError = dobel, supportingText = { if (dobel) Text(t("Nama sudah dipakai", "Name already in use")) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    jumlah, { jumlah = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(t("Jumlah target", "Target amount")) }, prefix = { Text("Rp ") }, singleLine = true,
                    isError = jumlah.isNotEmpty() && n == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(t("Progres dihitung dari", "Track progress from"), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(SumberTarget.Kategori to t("Kategori", "Category"), SumberTarget.Dompet to t("Saldo dompet", "Wallet balance")).forEachIndexed { i, (j, label) ->
                        SegmentedButton(jenis == j, {
                            jenis = j
                            sumber = (if (j == SumberTarget.Dompet) dompet else kategoriTabungan).firstOrNull() ?: ""
                        }, SegmentedButtonDefaults.itemShape(i, 2), colors = warnaSegmen(), icon = {}) { Text(label) }
                    }
                }
                Text(
                    if (jenis == SumberTarget.Dompet) t("Cocok kalau tabungan ini punya rekening sendiri; progres = saldonya.", "Good when this saving has its own account; progress = its balance.")
                    else t("Catat setoran sebagai pengeluaran dengan kategori ini; progres = totalnya.", "Record deposits as expenses in this category; progress = their total."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pilihan) { p -> FilterChip(p == sumber, { sumber = p }, { Text(if (jenis == SumberTarget.Dompet) namaDompet(p) else p) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Tenggat", "Deadline"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Switch(tenggat != null, { tenggat = if (it) LocalDate.now().plusYears(1).toString() else null })
                }
                tenggat?.let { tg -> PilihTanggal(tg) { tenggat = it } }
            }
        },
        confirmButton = {
            TextButton(
                { onSimpan(Target(namaBersih, n!!, sumber, jenis, tenggat)) },
                enabled = n != null && namaBersih.isNotEmpty() && !dobel && sumber in pilihan,
            ) { Text(t("Simpan", "Save")) }
        },
        dismissButton = {
            Row {
                if (onHapus != null) TextButton({ if (yakinHapus) onHapus() else yakinHapus = true }) {
                    Text(if (yakinHapus) t("Yakin hapus?", "Really delete?") else t("Hapus", "Delete"), color = Merah)
                }
                TextButton(onTutup) { Text(t("Batal", "Cancel")) }
            }
        },
    )
}
