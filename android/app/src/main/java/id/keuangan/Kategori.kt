package id.keuangan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarKategori(s: Setelan, onKembali: () -> Unit) {
    BackHandler(onBack = onKembali)
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 pengeluaran, 1 pemasukan
    var dialog by remember { mutableStateOf<Kategori?>(null) }
    var tambah by remember { mutableStateOf(false) }
    val masuk = tab == 1
    val kurang = KATEGORI_DEFAULT.filter { d -> s.kategori.none { it.nama == d.nama && it.masuk == d.masuk } }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text("Kelola kategori") },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                actions = {
                    if (kurang.isNotEmpty()) IconButton({ s.ubahKategori(s.kategori + kurang) }) {
                        Icon(Icons.Filled.Restore, "Tambahkan kembali kategori default")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { tambah = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Kategori") })
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Pengeluaran") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Pemasukan") })
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                if (!masuk) item {
                    Text(
                        "Dikelompokkan dengan aturan 50/30/20: maksimal 50% pemasukan untuk kebutuhan, 30% keinginan, " +
                            "dan minimal 20% ditabung atau diinvestasikan. Ketuk kategori untuk mengubah nama atau kelompoknya.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                s.kategori.filter { it.masuk == masuk }.groupBy { it.kelompok }.toSortedMap().forEach { (k, list) ->
                    if (!masuk) item {
                        Text(
                            "${k.label} · ${if (k == Kelompok.Tabungan) "min" else "maks"} ${k.target}%",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(list, key = { "${it.kelompok}/${it.nama}" }) { kat ->
                        ListItem(
                            leadingContent = { Avatar(kat.nama) },
                            headlineContent = { Text(kat.nama) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { dialog = kat },
                        )
                    }
                }
            }
        }
    }

    if (tambah) {
        DialogKategori(null, masuk, s.kategori, onTutup = { tambah = false }, onHapus = null) {
            s.ubahKategori(s.kategori + it); tambah = false
        }
    }
    dialog?.let { lama ->
        DialogKategori(
            lama, lama.masuk, s.kategori, onTutup = { dialog = null },
            onHapus = { s.ubahKategori(s.kategori - lama); dialog = null },
            dipakai = s.pemakaian(lama),
        ) { s.gantiKategori(lama, it); dialog = null }
    }
}

@Composable
fun DialogKategori(
    awal: Kategori?,
    masuk: Boolean,
    semua: List<Kategori>,
    onTutup: () -> Unit,
    onHapus: (() -> Unit)?,
    dipakai: Int = 0,
    onSimpan: (Kategori) -> Unit,
) {
    var nama by rememberSaveable { mutableStateOf(awal?.nama ?: "") }
    var kelompok by rememberSaveable { mutableStateOf(awal?.kelompok ?: if (masuk) Kelompok.Pemasukan else Kelompok.Kebutuhan) }
    var yakinHapus by remember { mutableStateOf(false) }
    val bersihNama = bersih(nama)
    val dobel = semua.any { it != awal && it.masuk == masuk && it.nama.equals(bersihNama, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (awal == null) "Kategori baru" else "Edit kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    nama, { nama = it }, label = { Text("Nama") }, singleLine = true,
                    isError = dobel, supportingText = {
                        when {
                            dobel -> Text("Nama sudah dipakai")
                            awal != null && bersihNama != awal.nama -> Text("Transaksi & anggaran lama ikut diganti namanya")
                        }
                    },
                )
                // kategori yang masih dipakai tidak bisa dihapus (akan muncul lagi dari transaksi lama)
                if (onHapus != null && dipakai > 0) {
                    Text("Dipakai $dipakai transaksi, jadi tidak bisa dihapus. Ubah namanya kalau perlu.", style = MaterialTheme.typography.bodySmall)
                }
                if (!masuk) {
                    Text("Kelompok", style = MaterialTheme.typography.labelLarge)
                    listOf(Kelompok.Kebutuhan, Kelompok.Keinginan, Kelompok.Tabungan).forEach { k ->
                        FilterChip(kelompok == k, { kelompok = k }, { Text("${k.label} (${k.target}%)") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ onSimpan(Kategori(bersihNama, kelompok)) }, enabled = bersihNama.isNotEmpty() && !dobel) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (onHapus != null && dipakai == 0) {
                    TextButton({ if (yakinHapus) onHapus() else yakinHapus = true }) {
                        Text(if (yakinHapus) "Yakin hapus?" else "Hapus", color = Merah)
                    }
                }
                TextButton(onTutup) { Text("Batal") }
            }
        },
    )
}
