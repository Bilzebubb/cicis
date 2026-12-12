package id.keuangan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** `cek` mengembalikan pesan galat, atau null kalau PIN benar. */
@Composable
fun LayarKunci(panjang: Int, pakaiBiometrik: Boolean, cek: (String) -> String?, mintaBiometrik: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (pakaiBiometrik) mintaBiometrik() }

    val ketik = { d: String ->
        if (pin.length < panjang) {
            pin += d
            if (pin.length == panjang) { pesan = cek(pin); pin = "" }
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.Lock, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text(t("Masukkan PIN", "Enter PIN"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(panjang) { i ->
                    Box(
                        Modifier.size(14.dp).clip(CircleShape)
                            .background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
            Text(
                pesan ?: "", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.height(48.dp).padding(top = 16.dp),
            )
            Spacer(Modifier.height(16.dp))
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("bio", "0", "hapus")).forEach { baris ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    baris.forEach { k ->
                        Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                            when (k) {
                                "bio" -> if (pakaiBiometrik) IconButton(mintaBiometrik, Modifier.size(72.dp)) {
                                    Icon(Icons.Filled.Fingerprint, t("Sidik jari", "Fingerprint"), Modifier.size(32.dp))
                                }
                                "hapus" -> IconButton({ pin = pin.dropLast(1) }, Modifier.size(72.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.Backspace, t("Hapus", "Delete"))
                                }
                                else -> FilledTonalButton({ ketik(k) }, Modifier.size(72.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                                    Text(k, fontSize = 26.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
