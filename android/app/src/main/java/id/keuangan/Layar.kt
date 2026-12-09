package id.keuangan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val ID: Locale = Locale.forLanguageTag("id-ID")
private val fmtBulan = DateTimeFormatter.ofPattern("MMMM yyyy", ID)
private val fmtHari = DateTimeFormatter.ofPattern("EEEE, d MMMM", ID)

fun namaBulan(ym: YearMonth) = ym.format(fmtBulan).replaceFirstChar { it.uppercase() }
fun namaHari(tgl: String) = LocalDate.parse(tgl).format(fmtHari).replaceFirstChar { it.uppercase() }

private val ruangBawah = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp) // tidak tertutup FAB

// ---------- Komponen bersama ----------

@Composable
fun Avatar(kategori: String) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(warnaKategori(kategori).copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(kategori.take(1).uppercase(), color = warnaKategori(kategori), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ItemTransaksi(t: Tx, tampilTanggal: Boolean, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Avatar(t.kategori) },
        headlineContent = { Text(t.kategori, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val dompet = if (t.transfer) "${t.dompet} → ${t.ke}" else listOfNotNull(t.pihak, t.dompet).joinToString(" · ")
            val info = listOfNotNull(if (tampilTanggal) namaHari(t.tanggal) else null, dompet, t.catatan.ifEmpty { null })
            if (info.isNotEmpty()) Text(info.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = {
            when {
                t.transfer -> Text("Rp${rp(t.jumlah)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                // utang & penyesuaian: tanda tetap ada (saldo dompet berubah), warna netral karena bukan pemasukan/pengeluaran
                t.netral -> Text((if (t.masuk) "+" else "−") + "Rp${rp(t.jumlah)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                else -> Text((if (t.masuk) "+" else "−") + "Rp${rp(t.jumlah)}", color = if (t.masuk) Hijau else Merah, fontWeight = FontWeight.SemiBold)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
fun Kosong(ikon: androidx.compose.ui.graphics.vector.ImageVector, teks: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(ikon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(8.dp))
        Text(teks, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Judul(teks: String, aksi: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(teks, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        aksi?.invoke()
    }
}

@Composable
fun Angka(label: String, nilai: Long, warna: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Rp${rp(nilai)}", style = MaterialTheme.typography.titleMedium, color = warna, fontWeight = FontWeight.SemiBold)
    }
}

/** Hijau < 80%, kuning 80–100%, merah lewat. */
fun warnaPakai(rasio: Float) = when {
    rasio > 1f -> Merah
    rasio >= 0.8f -> Kuning
    else -> Hijau
}

// ---------- Beranda ----------

@Composable
fun Beranda(txs: List<Tx>, bulan: YearMonth, anggaran: Map<String, Long>, dompetAktif: Set<String>, saldoAwal: Map<String, Long>, berulang: List<Berulang>, onBuka: (Int) -> Unit, onBukaJadwal: (Berulang) -> Unit, lihatSemua: () -> Unit,
    onSesuaikan: (Tx) -> Unit, onBukaUtang: () -> Unit,
    target: List<Target>, onLihatTarget: () -> Unit,
) {
    var sesuaikan by remember { mutableStateOf<String?>(null) }
    val bulanIni = diBulan(txs, bulan)
    val saldo = saldoPerDompet(txs, saldoAwal)
    val (masuk, keluar) = total(bulanIni)
    val pakai = perKategori(bulanIni).toMap()
    val peringatan = anggaran.mapNotNull { (k, batas) -> (pakai[k] ?: 0).let { if (it >= batas * 0.8) Triple(k, it, batas) else null } }
    val terbaru = txs.withIndex().filter { it.value.tanggal.startsWith(bulan.toString()) }.sortedByDescending { it.value.tanggal }.take(5)

    LazyColumn(contentPadding = ruangBawah) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("Saldo total", style = MaterialTheme.typography.labelLarge)
                    Text("Rp${rp(saldo.values.sum())}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    val jadwalSisa = if (bulan == YearMonth.now()) jadwalSisaBulan(berulang, LocalDate.now()) else 0L
                    if (jadwalSisa != 0L) Text(
                        "Perkiraan akhir bulan Rp${rp(saldo.values.sum() + jadwalSisa)} (${if (jadwalSisa > 0) "+" else "−"}Rp${rp(Math.abs(jadwalSisa))} dari jadwal berulang)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (saldo.values.sum() + jadwalSisa < 0) Merah else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RincianDompet(saldo, dompetAktif) { sesuaikan = it }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("Bulan ini", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Angka("Pemasukan", masuk, Hijau, Modifier.weight(1f))
                        Angka("Pengeluaran", keluar, Merah, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    val selisih = masuk - keluar
                    Text(
                        if (masuk == 0L && keluar == 0L) "Belum ada transaksi bulan ini"
                        else if (selisih >= 0) "Hemat Rp${rp(selisih)} bulan ini" + (if (masuk > 0) " (${selisih * 100 / masuk}% dari pemasukan)" else "")
                        else "Defisit Rp${rp(-selisih)} bulan ini",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        item { KartuUtang(txs, onBukaUtang) }
        if (target.isNotEmpty()) {
            item { Judul("Target tabungan") { TextButton(onLihatTarget) { Text("Kelola") } } }
            items(target.take(3)) { t -> KartuTarget(t, txs, saldoAwal, ringkas = true, onClick = onLihatTarget) }
        }
        if (peringatan.isNotEmpty()) {
            item { Judul("Peringatan anggaran") }
            items(peringatan) { (k, dipakai, batas) ->
                val rasio = dipakai.toFloat() / batas
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = warnaPakai(rasio))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (rasio > 1f) "$k melebihi anggaran Rp${rp(dipakai - batas)}" else "$k sudah ${(rasio * 100).toInt()}% dari anggaran",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        val segera = akanDatang(berulang, LocalDate.now())
        if (segera.isNotEmpty()) {
            item { Judul("Akan datang (7 hari)") }
            items(segera.take(5)) { b -> ItemBerulang(b) { onBukaJadwal(b) } }
        }
        item { Judul("Transaksi terbaru") { if (terbaru.isNotEmpty()) TextButton(lihatSemua) { Text("Lihat semua") } } }
        if (terbaru.isEmpty()) item { Kosong(Icons.Filled.ReceiptLong, "Belum ada transaksi di ${namaBulan(bulan)}") }
        items(terbaru) { (i, t) -> ItemTransaksi(t, true) { onBuka(i) } }
    }

    sesuaikan?.let { d ->
        val sekarang = saldo[d] ?: 0L
        DialogSesuaikan(d, sekarang, onTutup = { sesuaikan = null }) { benar ->
            penyesuaian(d, sekarang, benar, LocalDate.now())?.let(onSesuaikan)
            sesuaikan = null
        }
    }
}

@Composable
fun RincianDompet(saldo: Map<String, Long>, aktif: Set<String>, onKetuk: (String) -> Unit) {
    dompetTampil(aktif, saldo).groupBy { jenisDompet(it) }.toSortedMap().forEach { (jenis, list) ->
        if (jenis == JenisDompet.Tunai) Spacer(Modifier.height(12.dp)) else Text(
            jenis.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
        )
        list.forEach { d ->
            val n = saldo[d] ?: 0L
            Row(Modifier.fillMaxWidth().clickable { onKetuk(d) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(warnaKategori(d)))
                Spacer(Modifier.width(10.dp))
                Text(d, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("Rp${rp(n)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = if (n < 0) Merah else Color.Unspecified)
            }
        }
    }
}

@Composable
fun DialogSesuaikan(dompet: String, sekarang: Long, onTutup: () -> Unit, onSimpan: (Long) -> Unit) {
    var teks by remember { mutableStateOf("") }
    val benar = parseSaldo(teks)
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Sesuaikan saldo $dompet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saldo di aplikasi: Rp${rp(sekarang)}. Isi saldo sebenarnya (lihat di aplikasi $dompet).", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    teks, { teks = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Saldo sebenarnya") }, prefix = { Text("Rp ") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    supportingText = {
                        benar?.let { b ->
                            val d = b - sekarang
                            Text(if (d == 0L) "Sudah sesuai" else "Dicatat penyesuaian ${if (d > 0) "+" else "−"}Rp${rp(Math.abs(d))}, bukan pemasukan/pengeluaran")
                        }
                    },
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(benar!!) }, enabled = benar != null && benar != sekarang) { Text("Simpan") } },
        dismissButton = { TextButton(onTutup) { Text("Batal") } },
    )
}

// ---------- Transaksi ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaftarTransaksi(txs: List<Tx>, bulan: YearMonth, onBuka: (Int) -> Unit) {
    var cari by remember { mutableStateOf("") }
    var jenis by remember { mutableIntStateOf(0) } // 0 semua, 1 masuk, 2 keluar, 3 transfer
    val q = cari.trim()
    val semuaBulan = q.isNotEmpty() // mencari = di semua bulan; tanpa kata kunci = bulan yang dipilih
    val hasil = txs.withIndex().filter { (_, t) ->
        (semuaBulan || t.tanggal.startsWith(bulan.toString())) &&
            (jenis == 0 || if (jenis == 3) t.transfer else !t.transfer && t.masuk == (jenis == 1)) &&
            (q.isEmpty() || t.kategori.contains(q, true) || t.catatan.contains(q, true) || t.dompet.contains(q, true) || t.ke?.contains(q, true) == true || t.pihak?.contains(q, true) == true || t.jumlah.toString().contains(q.replace(".", "")))
    }
    val perHari = hasil.groupBy { it.value.tanggal }.toSortedMap(reverseOrder())

    LazyColumn(contentPadding = ruangBawah) {
        item {
            OutlinedTextField(
                cari, { cari = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Cari kategori, catatan, dompet, jumlah") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (cari.isNotEmpty()) IconButton({ cari = "" }) { Icon(Icons.Filled.Close, "Hapus pencarian") } },
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Semua", "Masuk", "Keluar", "Transfer").forEachIndexed { i, s ->
                    SegmentedButton(jenis == i, { jenis = i }, SegmentedButtonDefaults.itemShape(i, 4)) { Text(s, maxLines = 1) }
                }
            }
            if (hasil.isNotEmpty()) {
                val (m, k) = total(hasil.map { it.value })
                Text(
                    "${hasil.size} transaksi${if (semuaBulan) " di semua bulan" else ""} · +Rp${rp(m)} · −Rp${rp(k)}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        if (hasil.isEmpty()) item { Kosong(Icons.Filled.SearchOff, if (q.isEmpty()) "Tidak ada transaksi" else "Tidak ditemukan") }
        perHari.forEach { (tgl, list) ->
            item(key = "h$tgl") {
                val (m, k) = total(list.map { it.value })
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)) {
                    Text(namaHari(tgl) + if (semuaBulan) " " + tgl.take(4) else "", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        (if (m - k >= 0) "+" else "−") + "Rp${rp(Math.abs(m - k))}",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            }
            items(list, key = { it.index }) { (i, t) -> ItemTransaksi(t, false) { onBuka(i) } }
        }
    }
}

// ---------- Statistik ----------

@Composable
fun Statistik(txs: List<Tx>, bulanIni: List<Tx>, bulan: YearMonth, kategori: List<Kategori>) {
    val per = perKategori(bulanIni)
    val keluar = per.sumOf { it.second }
    // gabungkan kategori kecil supaya donat tetap terbaca
    val tampil = if (per.size <= 6) per else per.take(5) + ("Lainnya" to per.drop(5).sumOf { it.second })
    val warna = tampil.mapIndexed { i, _ -> warnaKe(i) }
    val hariBerjalan = if (bulan == YearMonth.now()) LocalDate.now().dayOfMonth else bulan.lengthOfMonth()
    val terbesar = pengeluaran(bulanIni).maxByOrNull { it.jumlah }

    LazyColumn(contentPadding = ruangBawah) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Pengeluaran per kategori", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (per.isEmpty()) Kosong(Icons.Filled.PieChart, "Belum ada pengeluaran")
                    else {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            Donat(tampil.map { it.second }, warna, Modifier.size(180.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total", style = MaterialTheme.typography.labelMedium)
                                Text("Rp${rpSingkat(keluar)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        tampil.forEachIndexed { i, (k, v) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(warna[i]))
                                Spacer(Modifier.width(10.dp))
                                Text(k, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${v * 100 / keluar}%", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                                Text("Rp${rp(v)}", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Ringkasan ${namaBulan(bulan)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Angka("Rata-rata keluar/hari", keluar / hariBerjalan, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        Column(Modifier.weight(1f)) {
                            Text("Jumlah transaksi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${bulanIni.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    terbesar?.let { Text("Pengeluaran terbesar: ${it.kategori} Rp${rp(it.jumlah)} (${namaHari(it.tanggal)})", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        item { KartuBanding(bandingBulanLalu(txs, bulan, LocalDate.now()), bulan) }
        item { Kartu503020(perKelompok(bulanIni, kategori), total(bulanIni).first) }
        item {
            Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Tren 6 bulan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Hijau)); Text(" Pemasukan   ", style = MaterialTheme.typography.labelMedium)
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Merah)); Text(" Pengeluaran", style = MaterialTheme.typography.labelMedium)
                    }
                    GrafikBatang(tren(txs, bulan))
                }
            }
        }
    }
}

/** Pengeluaran dibanding bulan sebelumnya; disembunyikan kalau bulan lalu kosong. */
@Composable
fun KartuBanding(banding: List<Triple<String, Long, Long>>, bulan: YearMonth) {
    val ini = banding.sumOf { it.second }
    val lalu = banding.sumOf { it.third }
    if (lalu == 0L) return
    val berjalan = bulan == YearMonth.now()
    @Composable fun Ubah(a: Long, b: Long) {
        val p = persenUbah(a, b)
        Text(
            when { p == null -> "baru"; p > 0 -> "▲ $p%"; p < 0 -> "▼ ${-p}%"; else -> "tetap" },
            color = if (a > b) Merah else if (a < b) Hijau else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
    Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Dibanding ${namaBulan(bulan.minusMonths(1))}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (berjalan) Text("Periode yang sama: tanggal 1–${LocalDate.now().dayOfMonth}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (ini >= lalu) "Pengeluaran naik Rp${rp(ini - lalu)}" else "Pengeluaran turun Rp${rp(lalu - ini)}"),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                )
                Ubah(ini, lalu)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            banding.filter { it.second != it.third }.take(5).forEach { (k, a, b) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(k, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Rp${rpSingkat(b)} → Rp${rpSingkat(a)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) { Ubah(a, b) }
                }
            }
        }
    }
}

/** Perbandingan pengeluaran bulan ini dengan aturan 50/30/20 (persen dari pemasukan). */
@Composable
fun Kartu503020(per: Map<Kelompok, Long>, pemasukan: Long) {
    Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Aturan 50/30/20", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (pemasukan == 0L) {
                Text("Catat pemasukan bulan ini untuk melihat perbandingannya.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                return@Column
            }
            Text(
                "Persentase dari pemasukan Rp${rp(pemasukan)}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
            )
            listOf(Kelompok.Kebutuhan, Kelompok.Keinginan, Kelompok.Tabungan).forEach { k ->
                val n = per[k] ?: 0L
                val persen = (n * 100 / pemasukan).toInt()
                // tabungan: makin tinggi makin baik; kebutuhan & keinginan: jangan lewat target
                val baik = if (k == Kelompok.Tabungan) persen >= k.target else persen <= k.target
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(k.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("$persen% / ${if (k == Kelompok.Tabungan) "min" else "maks"} ${k.target}%", style = MaterialTheme.typography.bodyMedium, color = if (baik) Hijau else Merah)
                }
                LinearProgressIndicator(
                    { (persen / 100f).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(6.dp).padding(top = 4.dp),
                    color = if (baik) Hijau else Merah, drawStopIndicator = {},
                )
                Text("Rp${rp(n)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------- Anggaran ----------

@Composable
fun LayarAnggaran(bulanIni: List<Tx>, anggaran: Map<String, Long>, saran: List<String>, ubah: (Map<String, Long>) -> Unit, txs: List<Tx>, s: Setelan) {
    val pakai = perKategori(bulanIni).toMap()
    var dialog by remember { mutableStateOf<String?>(null) } // "" = anggaran baru
    var dialogTarget by remember { mutableStateOf<Target?>(null) }
    var targetBaru by remember { mutableStateOf(false) }
    val totalBatas = anggaran.values.sum()
    val totalPakai = anggaran.keys.sumOf { pakai[it] ?: 0 }

    LazyColumn(contentPadding = ruangBawah) {
        if (anggaran.isNotEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("Sisa anggaran bulan ini", style = MaterialTheme.typography.labelLarge)
                    Text("Rp${rp(totalBatas - totalPakai)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val r = totalPakai.toFloat() / totalBatas
                    LinearProgressIndicator({ r.coerceAtMost(1f) }, Modifier.fillMaxWidth().height(8.dp), color = warnaPakai(r), drawStopIndicator = {})
                    Text("Terpakai Rp${rp(totalPakai)} dari Rp${rp(totalBatas)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item { Judul("Anggaran per kategori") { TextButton({ dialog = "" }) { Icon(Icons.Filled.Add, null); Text(" Tambah") } } }
        if (anggaran.isEmpty()) item { Kosong(Icons.Filled.Savings, "Belum ada anggaran. Tambahkan batas bulanan per kategori.") }
        items(anggaran.entries.sortedBy { it.key }) { (k, batas) ->
            val dipakai = pakai[k] ?: 0
            val r = dipakai.toFloat() / batas
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { dialog = k }) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(k)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(k, fontWeight = FontWeight.SemiBold)
                            Text("Rp${rp(dipakai)} dari Rp${rp(batas)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            if (dipakai > batas) "Lebih Rp${rp(dipakai - batas)}" else "Sisa Rp${rp(batas - dipakai)}",
                            color = warnaPakai(r), style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator({ r.coerceAtMost(1f) }, Modifier.fillMaxWidth().height(6.dp), color = warnaPakai(r), drawStopIndicator = {})
                }
            }
        }
        item {
            Judul("Target tabungan") { TextButton({ targetBaru = true }) { Icon(Icons.Filled.Add, null); Text(" Tambah") } }
            if (s.target.isEmpty()) Text(
                "Tetapkan tujuan seperti Dana Darurat (3–6× pengeluaran bulanan), DP rumah, atau liburan. " +
                    "Aplikasi menghitung setoran per bulan yang dibutuhkan.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(s.target) { t -> KartuTarget(t, txs, s.saldoAwal) { dialogTarget = t } }
    }

    if (targetBaru || dialogTarget != null) {
        val lama = dialogTarget
        val tutup = { targetBaru = false; dialogTarget = null }
        DialogTarget(
            awal = lama,
            dompet = dompetTampil(s.dompetAktif, s.saldoAwal),
            kategoriTabungan = s.kategori.filter { it.kelompok == Kelompok.Tabungan }.map { it.nama },
            namaLain = s.target.filter { it != lama }.map { it.nama },
            onTutup = tutup,
            onHapus = lama?.let { { s.ubahTarget(s.target - it); tutup() } },
        ) { baru -> s.ubahTarget(if (lama == null) s.target + baru else s.target.map { if (it == lama) baru else it }); tutup() }
    }

    dialog?.let { k ->
        DialogAnggaran(
            kategoriAwal = k, jumlahAwal = anggaran[k],
            saran = saran.filter { it !in anggaran },
            onTutup = { dialog = null },
            onSimpan = { kat, n -> ubah(anggaran - k + (kat to n)); dialog = null },
            onHapus = if (k.isEmpty()) null else ({ ubah(anggaran - k); dialog = null }),
        )
    }
}
