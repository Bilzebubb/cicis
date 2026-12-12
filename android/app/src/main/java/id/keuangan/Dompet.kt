package id.keuangan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Dompet & rekening: daftar dompet aktif (dengan saldo awal) + katalog ringkas berupa chip untuk mengaktifkan dompet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LayarDompet(s: Setelan, onKembali: () -> Unit) {
    BackHandler(onBack = onKembali)
    var dialogSaldo by remember { mutableStateOf<String?>(null) }
    val px = Modifier.padding(horizontal = 20.dp)

    Scaffold(
        topBar = {
            TopAppBar(
                colors = warnaBarPeron(),
                title = { Text(t("Dompet & rekening", "Wallets & accounts")) },
                navigationIcon = { IconButton(onKembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Kembali", "Back")) } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Column(px) {
                    Judul(t("Dompet aktif", "Active wallets"))
                    Text(
                        t(
                            "Ketuk untuk mengisi saldo awal: uang yang sudah ada saat mulai memakai aplikasi, tidak dihitung sebagai pemasukan.",
                            "Tap to set an opening balance: money you already had when you started using the app. It doesn't count as income.",
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            // dompetTampil: dompet aktif + dompet nonaktif yang masih punya saldo awal
            items(dompetTampil(s.dompetAktif, s.saldoAwal)) { d ->
                Kartu(onClick = { dialogSaldo = d }) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Avatar(d, warnaDompet(d))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(namaDompet(d), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (d in s.dompetAktif) jenisDompet(d).label else t("Nonaktif · masih punya saldo awal", "Off · still has an opening balance"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            s.saldoAwal[d]?.let { "Rp${rp(it)}" } ?: t("Atur saldo awal", "Set opening balance"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (s.saldoAwal[d] != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            item {
                Column(px) {
                    Judul(t("Pilih dompet", "Choose wallets"))
                    Text(
                        t("Hanya dompet yang aktif muncul saat mencatat transaksi. Minimal satu dompet tetap aktif.", "Only active wallets appear when you record a transaction. At least one stays on."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SEMUA_DOMPET.groupBy { it.second }.forEach { (jenis, list) ->
                item {
                    Column(px.padding(top = 12.dp)) {
                        Text(jenis.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            list.forEach { (nama, _) ->
                                val aktif = nama in s.dompetAktif
                                val terakhir = aktif && s.dompetAktif.size == 1
                                FilterChip(
                                    selected = aktif,
                                    onClick = { if (!terakhir) s.ubahDompet(if (aktif) s.dompetAktif - nama else s.dompetAktif + nama) },
                                    label = { Text(namaDompet(nama)) },
                                    leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(warnaDompet(nama))) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    dialogSaldo?.let { d ->
        DialogSaldoAwal(d, s.saldoAwal[d], onTutup = { dialogSaldo = null }) { n ->
            s.ubahSaldoAwal(if (n == null) s.saldoAwal - d else s.saldoAwal + (d to n))
            dialogSaldo = null
        }
    }
}
