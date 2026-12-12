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
    // daftar awal yang dipakai pengguna ini (Indonesia atau Inggris), bukan bahasa yang sedang aktif
    val bawaan = if (s.kategori.count { it in KATEGORI_DEFAULT_EN } > s.kategori.count { it in KATEGORI_DEFAULT }) KATEGORI_DEFAULT_EN else KATEGORI_DEFAULT
    val kurang = bawaan.filter { d -> s.kategori.none { it.nama == d.nama && it.masuk == d.masuk } }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text(t("Kelola kategori", "Manage categories")) },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Kembali", "Back")) } },
                actions = {
                    if (kurang.isNotEmpty()) IconButton({ s.ubahKategori(s.kategori + kurang) }) {
                        Icon(Icons.Filled.Restore, t("Tambahkan kembali kategori default", "Restore default categories"))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { tambah = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(t("Kategori", "Category")) })
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(t("Pengeluaran", "Expenses")) })
                Tab(tab == 1, { tab = 1 }, text = { Text(t("Pemasukan", "Income")) })
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                if (!masuk) item {
                    Text(
                        t(
                            "Dikelompokkan dengan aturan 50/30/20: maksimal 50% pemasukan untuk kebutuhan, 30% keinginan, " +
                                "dan minimal 20% ditabung atau diinvestasikan. Ketuk kategori untuk mengubah nama atau kelompoknya.",
                            "Grouped by the 50/30/20 rule: at most 50% of income on needs, 30% on wants, " +
                                "and at least 20% saved or invested. Tap a category to rename it or change its group.",
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                s.kategori.filter { it.masuk == masuk }.groupBy { it.kelompok }.toSortedMap().forEach { (k, list) ->
                    if (!masuk) item {
                        Text(
                            "${k.label} · ${if (k == Kelompok.Tabungan) "min" else t("maks", "max")} ${k.target}%",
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
        title = { Text(if (awal == null) t("Kategori baru", "New category") else t("Edit kategori", "Edit category")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    nama, { nama = it }, label = { Text(t("Nama", "Name")) }, singleLine = true,
                    isError = dobel, supportingText = {
                        when {
                            dobel -> Text(t("Nama sudah dipakai", "Name already in use"))
                            awal != null && bersihNama != awal.nama -> Text(t("Transaksi & anggaran lama ikut diganti namanya", "Existing transactions and budgets are renamed too"))
                        }
                    },
                )
                // kategori yang masih dipakai tidak bisa dihapus (akan muncul lagi dari transaksi lama)
                if (onHapus != null && dipakai > 0) {
                    Text(t("Dipakai $dipakai transaksi, jadi tidak bisa dihapus. Ubah namanya kalau perlu.", "Used by $dipakai transactions, so it can't be deleted. Rename it if needed."), style = MaterialTheme.typography.bodySmall)
                }
                if (!masuk) {
                    Text(t("Kelompok", "Group"), style = MaterialTheme.typography.labelLarge)
                    listOf(Kelompok.Kebutuhan, Kelompok.Keinginan, Kelompok.Tabungan).forEach { k ->
                        FilterChip(kelompok == k, { kelompok = k }, { Text("${k.label} (${k.target}%)") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ onSimpan(Kategori(bersihNama, kelompok)) }, enabled = bersihNama.isNotEmpty() && !dobel) { Text(t("Simpan", "Save")) }
        },
        dismissButton = {
            Row {
                if (onHapus != null && dipakai == 0) {
                    TextButton({ if (yakinHapus) onHapus() else yakinHapus = true }) {
                        Text(if (yakinHapus) t("Yakin hapus?", "Really delete?") else t("Hapus", "Delete"), color = Merah)
                    }
                }
                TextButton(onTutup) { Text(t("Batal", "Cancel")) }
            }
        },
    )
}
