package id.keuangan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

private val fmtTanggal = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", ID)

@Composable
fun ItemBerulang(b: Berulang, onClick: (() -> Unit)?) {
    val t = b.contoh
    ListItem(
        leadingContent = { Avatar(b.nama) },
        headlineContent = { Text(b.nama) },
        supportingContent = {
            Column {
                Text("${b.frek.label} · ${b.berikutnya.format(fmtTanggal).replaceFirstChar { it.uppercase() }}" + if (t.transfer) "" else " · ${t.dompet}")
                if (b.kali > 0) Text("Cicilan ke-${b.terbit + 1} dari ${b.kali} · sisa Rp${rp(b.sisa)}", color = MaterialTheme.colorScheme.primary)
            }
        },
        trailingContent = {
            val warna = if (t.transfer) MaterialTheme.colorScheme.onSurfaceVariant else if (t.masuk) Hijau else Merah
            Text((if (t.transfer) "" else if (t.masuk) "+" else "−") + "Rp${rp(t.jumlah)}", color = warna, fontWeight = FontWeight.SemiBold)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarBerulang(s: Setelan, onKembali: () -> Unit) {
    BackHandler(onBack = onKembali)
    val list = s.berulang
    var pilih by remember { mutableStateOf<Berulang?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text("Transaksi berulang") },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Text(
                    "Dicatat otomatis saat aplikasi dibuka pada atau setelah tanggal jatuh tempo. " +
                        "Ketuk jadwal untuk mengedit atau menghentikannya. Buat jadwal baru dari form transaksi dengan memilih Ulangi.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            if (list.isEmpty()) item { Kosong(Icons.Filled.Repeat, "Belum ada transaksi berulang") }
            items(list.sortedBy { it.berikutnya }) { b -> ItemBerulang(b) { pilih = b } }
        }
    }

    pilih?.let { FormJadwal(it, s) { pilih = null } }
}

/** Form edit jadwal berulang; dipakai di daftar jadwal (Pengaturan) dan kartu Akan datang (Beranda). */
@Composable
fun FormJadwal(b: Berulang, s: Setelan, onTutup: () -> Unit) {
    val aktif = dompetTampil(s.dompetAktif, emptyMap())
    // dompet lama di jadwal tetap bisa dipilih walau sudah dinonaktifkan
    val pilihan = aktif + listOfNotNull(b.contoh.dompet, b.contoh.ke).filter { it !in aktif }
    FormTransaksi(
        awal = b.contoh.copy(tanggal = b.berikutnya.toString()),
        dompetPilihan = pilihan,
        dompetBaru = b.contoh.dompet,
        tanggalBaru = b.berikutnya,
        saran = { masuk -> saranKategori(s.kategori, emptyList(), masuk) },
        tambahKategori = { s.ubahKategori(s.kategori + it) },
        onTutup = onTutup,
        onSimpan = { baru, frek, kali -> s.ubahJadwal(b, ubahJadwal(b, baru.first(), frek ?: b.frek, kali)); onTutup() },
        onHapus = { s.ubahJadwal(b, null); onTutup() },
        jadwal = b.frek,
        sisaKali = if (b.kali > 0) b.kali - b.terbit else 0,
    )
}
