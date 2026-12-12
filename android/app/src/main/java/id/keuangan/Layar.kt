package id.keuangan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val ID: Locale = Locale.forLanguageTag("id-ID")
// dibuat ulang tiap kali: mengikuti bahasa yang sedang dipilih
private val fmtBulan get() = DateTimeFormatter.ofPattern("MMMM yyyy", Bahasa.lokal)
private val fmtHari get() = DateTimeFormatter.ofPattern(t("EEEE, d MMMM", "EEEE, MMMM d"), Bahasa.lokal)

fun namaBulan(ym: YearMonth) = ym.format(fmtBulan).replaceFirstChar { it.uppercase() }
fun namaHari(tgl: String) = LocalDate.parse(tgl).format(fmtHari).replaceFirstChar { it.uppercase() }

private val ruangBawah = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp) // tidak tertutup FAB

// ---------- Komponen bersama ----------

/** Bagian datar selebar layar (putih + garis tipis bawah), seperti bagian Jalur dompet; bukan kartu bertumpuk. */
@Composable
fun Kartu(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)
    Column(if (onClick != null) m.clickable(onClick = onClick) else m) {
        content()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Garis jalur: lintasan tipis, garis berwarna sepanjang porsi, titik stasiun di ujung. */
@Composable
fun Garis(porsi: Float, warna: Color, modifier: Modifier = Modifier) {
    val isi = MaterialTheme.colorScheme.surfaceContainerLow
    val sisa = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.height(18.dp)) {
        val y = size.height / 2
        val rad = 6.dp.toPx()
        drawLine(sisa, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        // porsi 0 tetap menggambar stasiun di awal, supaya tidak terbaca sebagai garis pemisah
        if (porsi >= 0f) {
            val ujung = rad + (size.width - 2 * rad) * porsi.coerceIn(0f, 1f)
            if (porsi > 0f) drawLine(warna, Offset(0f, y), Offset(ujung, y), 6.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(isi, rad, Offset(ujung, y))
            drawCircle(warna, rad - 1.5.dp.toPx(), Offset(ujung, y), style = Stroke(3.dp.toPx()))
        }
    }
}

/** Penanda baris: titik stasiun berwarna (kategori, dompet, atau orang), pengganti avatar huruf. */
@Composable
fun Avatar(nama: String, warna: Color = warnaKategori(nama)) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(18.dp)) { drawCircle(warna, size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx())) }
    }
}

/** Posisi nominal pada skala log tetap Rp5.000 (0) .. Rp10 juta (1); dipakai untuk besar titik stasiun. */
fun jariTitik(jumlah: Long): Float = (((Math.log10(jumlah.coerceAtLeast(1).toDouble()) - Math.log10(5000.0)) / Math.log10(2000.0)).coerceIn(0.0, 1.0)).toFloat()

/** Rel dompet: garis vertikal berwarna dompet + titik stasiun berukuran nominal; transfer = rel dua warna. */
@Composable
fun Rel(t: Tx, modifier: Modifier = Modifier) {
    val atas = warnaDompet(t.dompet)
    val bawah = t.ke?.let { warnaDompet(it) } ?: atas
    val isi = MaterialTheme.colorScheme.surface
    val tinta = MaterialTheme.colorScheme.onSurface
    val r = jariTitik(t.jumlah)
    Canvas(modifier.width(32.dp).fillMaxHeight()) {
        val x = size.width / 2
        val tebal = 6.dp.toPx()
        drawLine(atas, Offset(x, 0f), Offset(x, size.height / 2), tebal)
        drawLine(bawah, Offset(x, size.height / 2), Offset(x, size.height), tebal)
        val rad = (5 + 9 * r).dp.toPx()
        drawCircle(isi, rad, Offset(x, size.height / 2))
        drawCircle(if (t.transfer) tinta else atas, rad - 1.5.dp.toPx(), Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
    }
}

@Composable
fun ItemTransaksi(t: Tx, tampilTanggal: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 64.dp).clickable(onClick = onClick).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Rel(t)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Text(if (t.transfer) "${namaDompet(t.dompet)} → ${namaDompet(t.ke!!)}" else namaKategori(t.kategori), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dompet = if (t.transfer) "Transfer" else listOfNotNull(t.pihak, namaDompet(t.dompet)).joinToString(" · ")
            val info = listOfNotNull(if (tampilTanggal) namaHari(t.tanggal) else null, dompet, t.catatan.ifEmpty { null })
            if (info.isNotEmpty()) Text(info.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // pengeluaran bertinta netral, pemasukan hijau; utang/penyesuaian/transfer redup karena bukan pemasukan/pengeluaran
        val (teks, warna) = when {
            t.transfer -> "Rp${rp(t.jumlah)}" to MaterialTheme.colorScheme.onSurfaceVariant
            t.netral -> (if (t.masuk) "+" else "−") + "Rp${rp(t.jumlah)}" to MaterialTheme.colorScheme.onSurfaceVariant
            t.masuk -> "+Rp${rp(t.jumlah)}" to Hijau
            else -> "−Rp${rp(t.jumlah)}" to MaterialTheme.colorScheme.onSurface
        }
        Text(teks, style = MaterialTheme.typography.titleMedium, color = warna)
    }
}

@Composable
fun Kosong(ikon: androidx.compose.ui.graphics.vector.ImageVector, teks: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(ikon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(8.dp))
        Text(teks, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Judul di dalam kartu: gaya papan nama yang sama dengan Judul, tanpa jarak atas. */
@Composable
fun KepalaKartu(teks: String) = Text(
    teks.uppercase(), style = MaterialTheme.typography.titleSmall, fontFamily = BarlowRapat, fontWeight = FontWeight.Bold,
    letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun Judul(teks: String, aksi: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            teks.uppercase(), style = MaterialTheme.typography.titleSmall, fontFamily = BarlowRapat, fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
        )
        aksi?.invoke()
    }
}

@Composable
fun Angka(label: String, nilai: Long, warna: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(rupiah(nilai), style = MaterialTheme.typography.titleMedium, color = warna, fontWeight = FontWeight.SemiBold)
    }
}

/** Hijau < 80%, kuning 80–100%, merah lewat. */
@Composable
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

    val px = Modifier.padding(horizontal = 20.dp)
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            // band saldo menyatu dengan top bar putih
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp)) {
                Text(t("SALDO TOTAL", "TOTAL BALANCE"), style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(rupiah(saldo.values.sum()), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                val jadwalSisa = if (bulan == YearMonth.now()) jadwalSisaBulan(berulang, LocalDate.now()) else 0L
                if (jadwalSisa != 0L) Text(
                    (if (jadwalSisa > 0) "+" else "−").let { tanda ->
                        val akhir = rupiah(saldo.values.sum() + jadwalSisa); val ubah = "${tanda}Rp${rp(Math.abs(jadwalSisa))}"
                        t("Perkiraan akhir bulan $akhir ($ubah dari jadwal berulang)", "Month-end estimate $akhir ($ubah from recurring)")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (saldo.values.sum() + jadwalSisa < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row {
                    AngkaPeron(t("Masuk bulan ini", "In this month"), "+Rp${rp(masuk)}", Modifier.weight(1f))
                    AngkaPeron(t("Keluar bulan ini", "Out this month"), "−Rp${rp(keluar)}", Modifier.weight(1f))
                }
                val selisih = masuk - keluar
                Text(
                    if (masuk == 0L && keluar == 0L) t("Belum ada transaksi bulan ini", "No transactions this month yet")
                    else if (selisih >= 0) t("Hemat Rp${rp(selisih)}", "Saved Rp${rp(selisih)}") +
                        (if (masuk > 0) (selisih * 100 / masuk).let { p -> t(" ($p% dari pemasukan)", " ($p% of income)") } else "")
                    else t("Defisit Rp${rp(-selisih)} bulan ini", "Short by Rp${rp(-selisih)} this month"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)) {
                Judul(t("Jalur dompet", "Wallet lines"))
                JalurDompet(saldo, dompetAktif) { sesuaikan = it }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item { Box(px) { Judul(t("Transaksi terbaru", "Recent transactions")) { if (terbaru.isNotEmpty()) TextButton(lihatSemua) { Text(t("Lihat semua", "See all")) } } } }
        if (terbaru.isEmpty()) item { Kosong(Icons.AutoMirrored.Filled.ReceiptLong, t("Belum ada transaksi di ${namaBulan(bulan)}", "No transactions in ${namaBulan(bulan)}")) }
        items(terbaru) { (i, t) -> Box(px) { ItemTransaksi(t, true) { onBuka(i) } } }
        val segera = akanDatang(berulang, LocalDate.now())
        if (segera.isNotEmpty()) {
            item { Box(px) { Judul(t("Akan datang (7 hari)", "Coming up (7 days)")) } }
            items(segera.take(5)) { b -> Box(px) { ItemBerulang(b) { onBukaJadwal(b) } } }
        }
        if (peringatan.isNotEmpty()) {
            item { Box(px) { Judul(t("Peringatan anggaran", "Budget alerts")) } }
            items(peringatan) { (k, dipakai, batas) ->
                val rasio = dipakai.toFloat() / batas
                Kartu {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = warnaPakai(rasio))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (rasio > 1f) t("$k melebihi anggaran Rp${rp(dipakai - batas)}", "$k is Rp${rp(dipakai - batas)} over budget")
                            else (rasio * 100).toInt().let { p -> t("$k sudah $p% dari anggaran", "$k has used $p% of its budget") },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item { KartuUtang(txs, onBukaUtang) }
        if (target.isNotEmpty()) {
            item { Box(px) { Judul(t("Target tabungan", "Savings goals")) { TextButton(onLihatTarget) { Text(t("Kelola", "Manage")) } } } }
            items(target.take(3)) { t -> KartuTarget(t, txs, saldoAwal, ringkas = true, onClick = onLihatTarget) }
        }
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
fun AngkaPeron(label: String, nilai: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(nilai, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Satu jalur per dompet: panjang garis = porsi saldo terhadap dompet terbesar, titik stasiun di ujung. */
@Composable
fun JalurDompet(saldo: Map<String, Long>, aktif: Set<String>, onKetuk: (String) -> Unit) {
    var semua by rememberSaveable { mutableStateOf(false) }
    val daftar = dompetTampil(aktif, saldo)
    val kosong = daftar.count { (saldo[it] ?: 0L) == 0L }
    val maks = daftar.maxOfOrNull { Math.abs(saldo[it] ?: 0L) }?.coerceAtLeast(1) ?: 1
    // dompet bersaldo 0 disembunyikan supaya tidak penuh baris "Rp0"; tetap bisa dibuka untuk disesuaikan
    daftar.filter { semua || (saldo[it] ?: 0L) != 0L }.forEach { d ->
        val n = saldo[d] ?: 0L
        val porsi = (Math.abs(n).toFloat() / maks).let { if (n == 0L) 0f else it.coerceAtLeast(0.06f) }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onKetuk(d) }, verticalAlignment = Alignment.CenterVertically) {
            Text(namaDompet(d), Modifier.width(92.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Garis(porsi, warnaDompet(d), Modifier.weight(1f).padding(horizontal = 8.dp))
            Text(rupiah(n), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (n < 0) Merah else Color.Unspecified, maxLines = 1)
        }
    }
    if (kosong > 0) TextButton({ semua = !semua }, contentPadding = PaddingValues(0.dp)) {
        Text(if (semua) t("Sembunyikan dompet kosong", "Hide empty wallets") else t("Tampilkan $kosong dompet kosong", "Show $kosong empty wallets"))
        Icon(if (semua) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(18.dp))
    }
}

@Composable
fun DialogSesuaikan(dompet: String, sekarang: Long, onTutup: () -> Unit, onSimpan: (Long) -> Unit) {
    var teks by remember { mutableStateOf("") }
    val benar = parseSaldo(teks)
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(t("Sesuaikan saldo ", "Adjust balance: ") + namaDompet(dompet)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Saldo di aplikasi: ${rupiah(sekarang)}. Isi saldo sebenarnya (lihat di aplikasi $dompet).", "Balance in the app: ${rupiah(sekarang)}. Enter the real balance (check your ${namaDompet(dompet)} app)."), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    teks, { teks = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(t("Saldo sebenarnya", "Real balance")) }, prefix = { Text("Rp ") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    supportingText = {
                        benar?.let { b ->
                            val d = b - sekarang
                            val ubah = "${if (d > 0) "+" else "−"}Rp${rp(Math.abs(d))}"
                            Text(if (d == 0L) t("Sudah sesuai", "Already matches") else t("Dicatat penyesuaian $ubah, bukan pemasukan/pengeluaran", "Recorded as a $ubah adjustment, not income or expense"))
                        }
                    },
                )
            }
        },
        confirmButton = { TextButton({ onSimpan(benar!!) }, enabled = benar != null && benar != sekarang) { Text(t("Simpan", "Save")) } },
        dismissButton = { TextButton(onTutup) { Text(t("Batal", "Cancel")) } },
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
            (q.isEmpty() || t.kategori.contains(q, true) || namaKategori(t.kategori).contains(q, true) || namaDompet(t.dompet).contains(q, true) || t.catatan.contains(q, true) || t.dompet.contains(q, true) || t.ke?.contains(q, true) == true || t.pihak?.contains(q, true) == true || t.jumlah.toString().contains(q.replace(".", "")))
    }
    val perHari = hasil.groupBy { it.value.tanggal }.toSortedMap(reverseOrder())

    LazyColumn(contentPadding = ruangBawah) {
        item {
            OutlinedTextField(
                cari, { cari = it }, Modifier.fillMaxWidth(),
                placeholder = { Text(t("Cari transaksi", "Search transactions"), maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (cari.isNotEmpty()) IconButton({ cari = "" }) { Icon(Icons.Filled.Close, t("Hapus pencarian", "Clear search")) } },
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(t("Semua", "All"), t("Masuk", "In"), t("Keluar", "Out"), "Transfer").forEachIndexed { i, s ->
                    SegmentedButton(jenis == i, { jenis = i }, SegmentedButtonDefaults.itemShape(i, 4), colors = warnaSegmen(), icon = {}) { Text(s, maxLines = 1) }
                }
            }
            if (hasil.isNotEmpty()) {
                val (m, k) = total(hasil.map { it.value })
                Text(
                    t("${hasil.size} transaksi${if (semuaBulan) " di semua bulan" else ""}", "${hasil.size} transactions${if (semuaBulan) " in all months" else ""}") + " · +Rp${rp(m)} · −Rp${rp(k)}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        if (hasil.isEmpty()) item { Kosong(Icons.Filled.SearchOff, if (q.isEmpty()) t("Tidak ada transaksi", "No transactions") else t("Tidak ditemukan", "Nothing found")) }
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
    var lihatMasuk by rememberSaveable { mutableStateOf(false) }
    val per = perKategori(bulanIni, lihatMasuk)
    val jumlahPer = per.sumOf { it.second }
    val keluar = total(bulanIni).second
    // gabungkan kategori kecil supaya daftar jalur tetap ringkas
    val tampil = if (per.size <= 6) per else per.take(5) + (t("Lainnya", "Other") to per.drop(5).sumOf { it.second })
    val hariBerjalan = if (bulan == YearMonth.now()) LocalDate.now().dayOfMonth else bulan.lengthOfMonth()
    val terbesar = pengeluaran(bulanIni).maxByOrNull { it.jumlah }

    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Kartu(Modifier.padding(top = 12.dp)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    KepalaKartu(if (lihatMasuk) t("Pemasukan per kategori", "Income by category") else t("Pengeluaran per kategori", "Spending by category"))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
                        listOf(t("Pengeluaran", "Expenses"), t("Pemasukan", "Income")).forEachIndexed { i, s ->
                            SegmentedButton(lihatMasuk == (i == 1), { lihatMasuk = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2), colors = warnaSegmen(), icon = {}) { Text(s) }
                        }
                    }
                    if (per.isEmpty()) Kosong(Icons.Filled.PieChart, if (lihatMasuk) t("Belum ada pemasukan", "No income yet") else t("Belum ada pengeluaran", "No expenses yet"))
                    else {
                        Text("Rp${rp(jumlahPer)}", color = if (lihatMasuk) Hijau else Color.Unspecified, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                        val maks = tampil.maxOf { it.second }.coerceAtLeast(1)
                        // satu jalur per kategori: panjang garis = porsi terhadap kategori terbesar
                        tampil.forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(k, Modifier.width(112.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Garis(v.toFloat() / maks, warnaKategori(k), Modifier.weight(1f).padding(horizontal = 8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Rp${rp(v)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${v * 100 / jumlahPer}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Kartu(Modifier.padding(top = 12.dp)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    KepalaKartu(t("Ringkasan ", "Summary: ") + namaBulan(bulan))
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Angka(t("Rata-rata keluar/hari", "Average spent/day"), keluar / hariBerjalan, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        Column(Modifier.weight(1f)) {
                            Text(t("Jumlah transaksi", "Transactions"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${bulanIni.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    terbesar?.let { Text(t("Pengeluaran terbesar: ", "Largest expense: ") + "${it.kategori} Rp${rp(it.jumlah)} (${namaHari(it.tanggal)})", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        item { KartuBanding(bandingBulanLalu(txs, bulan, LocalDate.now()), bulan) }
        item { Kartu503020(perKelompok(bulanIni, kategori), total(bulanIni).first) }
        item {
            Kartu(Modifier.padding(top = 12.dp)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    KepalaKartu(t("Tren 6 bulan", "6-month trend"))
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Hijau)); Text(t(" Pemasukan   ", " Income   "), style = MaterialTheme.typography.labelMedium)
                        Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface)); Text(t(" Pengeluaran", " Expenses"), style = MaterialTheme.typography.labelMedium)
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
            when { p == null -> t("baru", "new"); p > 0 -> "▲ $p%"; p < 0 -> "▼ ${-p}%"; else -> t("tetap", "same") },
            color = if (a > b) Merah else if (a < b) Hijau else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
    Kartu(Modifier.padding(top = 12.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            KepalaKartu(t("Dibanding ", "Compared with ") + namaBulan(bulan.minusMonths(1)))
            if (berjalan) Text(LocalDate.now().dayOfMonth.let { d -> t("Periode yang sama: tanggal 1–$d", "Same period: days 1–$d") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (ini >= lalu) t("Pengeluaran naik Rp${rp(ini - lalu)}", "Spending up Rp${rp(ini - lalu)}") else t("Pengeluaran turun Rp${rp(lalu - ini)}", "Spending down Rp${rp(lalu - ini)}")),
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
    Kartu(Modifier.padding(top = 12.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            KepalaKartu(t("Aturan 50/30/20", "50/30/20 rule"))
            if (pemasukan == 0L) {
                Text(t("Catat pemasukan bulan ini untuk melihat perbandingannya.", "Record this month's income to see the comparison."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                return@Column
            }
            Text(
                t("Persentase dari pemasukan Rp${rp(pemasukan)}", "Share of Rp${rp(pemasukan)} income"), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp),
            )
            listOf(Kelompok.Kebutuhan, Kelompok.Keinginan, Kelompok.Tabungan).forEach { k ->
                val n = per[k] ?: 0L
                val persen = (n * 100 / pemasukan).toInt()
                // tabungan: makin tinggi makin baik; kebutuhan & keinginan: jangan lewat target
                val baik = if (k == Kelompok.Tabungan) persen >= k.target else persen <= k.target
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(k.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("$persen% / ${if (k == Kelompok.Tabungan) "min" else t("maks", "max")} ${k.target}%", style = MaterialTheme.typography.bodyMedium, color = if (baik) Hijau else Merah)
                }
                Garis(persen / 100f, if (baik) Hijau else Merah, Modifier.fillMaxWidth().padding(top = 4.dp))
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

    val px = Modifier.padding(horizontal = 20.dp)
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        if (anggaran.isNotEmpty()) item {
            Kartu(Modifier.padding(top = 12.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text(t("SISA ANGGARAN BULAN INI", "BUDGET LEFT THIS MONTH"), style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(rupiah(totalBatas - totalPakai), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val r = totalPakai.toFloat() / totalBatas
                    Garis(r, warnaPakai(r), Modifier.fillMaxWidth())
                    Text(t("Terpakai Rp${rp(totalPakai)} dari Rp${rp(totalBatas)}", "Used Rp${rp(totalPakai)} of Rp${rp(totalBatas)}"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item { Box(px) { Judul(t("Anggaran per kategori", "Budget by category")) { TextButton({ dialog = "" }) { Icon(Icons.Filled.Add, null); Text(t(" Tambah", " Add")) } } } }
        if (anggaran.isEmpty()) item { Kosong(Icons.Filled.Savings, t("Belum ada anggaran. Tambahkan batas bulanan per kategori.", "No budgets yet. Add a monthly limit per category.")) }
        items(anggaran.entries.sortedBy { it.key }) { (k, batas) ->
            val dipakai = pakai[k] ?: 0
            val r = dipakai.toFloat() / batas
            Kartu(onClick = { dialog = k }) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(k, fontWeight = FontWeight.SemiBold)
                            Text(t("Rp${rp(dipakai)} dari Rp${rp(batas)}", "Rp${rp(dipakai)} of Rp${rp(batas)}"), style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            if (dipakai > batas) t("Lebih Rp${rp(dipakai - batas)}", "Over Rp${rp(dipakai - batas)}") else t("Sisa Rp${rp(batas - dipakai)}", "Rp${rp(batas - dipakai)} left"),
                            color = warnaPakai(r), style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Garis(r, warnaPakai(r), Modifier.fillMaxWidth())
                }
            }
        }
        item {
          Column(px) {
            Judul(t("Target tabungan", "Savings goals")) { TextButton({ targetBaru = true }) { Icon(Icons.Filled.Add, null); Text(t(" Tambah", " Add")) } }
            if (s.target.isEmpty()) Text(
                t(
                    "Tetapkan tujuan seperti Dana Darurat (3–6× pengeluaran bulanan), DP rumah, atau liburan. Aplikasi menghitung setoran per bulan yang dibutuhkan.",
                    "Set a goal such as an emergency fund (3–6× monthly spending), a house down payment, or a trip. The app works out how much to save each month.",
                ),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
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
            saran = saran, sudahAda = anggaran.keys - k,
            tambahKategori = { s.ubahKategori(s.kategori + it) },
            onTutup = { dialog = null },
            onSimpan = { kat, n -> ubah(anggaran - k + (kat to n)); dialog = null },
            onHapus = if (k.isEmpty()) null else ({ ubah(anggaran - k); dialog = null }),
        )
    }
}
