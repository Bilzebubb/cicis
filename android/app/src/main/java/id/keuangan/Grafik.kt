package id.keuangan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Pilihan tema: "" = ikuti HP, "terang", atau "gelap". State Compose, jadi ganti tema langsung menggambar ulang. */
object Tampilan { var tema by mutableStateOf("") }

@Composable @ReadOnlyComposable
fun temaGelap() = when (Tampilan.tema) { "gelap" -> true; "terang" -> false; else -> isSystemInDarkTheme() }

// Warna semantik: versi gelap untuk tema terang, versi terang untuk tema gelap (kontras teks >= 4.5:1).
val Hijau: Color @Composable @ReadOnlyComposable get() = if (temaGelap()) Color(0xFF34D399) else Color(0xFF047857)
val Merah: Color @Composable @ReadOnlyComposable get() = if (temaGelap()) Color(0xFFF87171) else Color(0xFFB91C1C)
val Kuning: Color @Composable @ReadOnlyComposable get() = if (temaGelap()) Color(0xFFFBBF24) else Color(0xFFB45309)

// Palet jalur ala peta Commuter Line: dipakai untuk dompet, kategori, dan seri grafik.
private val Palet = listOf(
    0xFF1B6FD8, 0xFFE0599B, 0xFF1E9E5A, 0xFFF28C28, 0xFF7B4FC9,
    0xFF0E9AA7, 0xFF8A5A2B, 0xFFC9A100, 0xFFB5179E, 0xFF5A6378,
).map { Color(it) }

// Dompet populer diberi warna jalur yang mirip warna mereknya; lainnya dari hash nama.
private val WarnaDompet = mapOf(
    TUNAI to 0xFF8A5A2B, "GoPay" to 0xFF0E9AA7, "OVO" to 0xFF7B4FC9, "DANA" to 0xFF1B6FD8, "ShopeePay" to 0xFFF28C28,
    "LinkAja" to 0xFFB5179E, "BCA" to 0xFF1B6FD8, "BRI" to 0xFF1B6FD8, "BNI" to 0xFFF28C28, "Mandiri" to 0xFFC9A100,
    "BSI" to 0xFF0E9AA7, "SeaBank" to 0xFFF28C28, "Bank Jago" to 0xFFC9A100, "Jenius" to 0xFF0E9AA7, "blu by BCA" to 0xFF1B6FD8,
).mapValues { Color(it.value) }

fun warnaDompet(d: String) = WarnaDompet[d] ?: warnaKategori(d)

/** Biru tua papan peron: top bar dan band saldo. */
val Peron: Color @Composable @ReadOnlyComposable get() = if (temaGelap()) Color(0xFF3B5BA9) else Color(0xFF14213D)
val PadaPeron = Color.White

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun warnaBarPeron() = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow, titleContentColor = MaterialTheme.colorScheme.onSurface,
    navigationIconContentColor = MaterialTheme.colorScheme.onSurface, actionIconContentColor = MaterialTheme.colorScheme.onSurface,
)

/** Segmen terpilih: isi biru tua, tanpa ikon centang bawaan. */
@Composable
fun warnaSegmen() = SegmentedButtonDefaults.colors(
    activeContainerColor = Peron, activeContentColor = PadaPeron, activeBorderColor = Peron,
)


/** Warna tetap per nama kategori, supaya konsisten di semua layar. */
fun warnaKategori(k: String) = Palet[Math.floorMod(k.lowercase().hashCode(), Palet.size)]

private val fmtBulanPendek get() = DateTimeFormatter.ofPattern("MMM", Bahasa.lokal)

@Composable
fun GrafikBatang(data: List<Triple<YearMonth, Long, Long>>, modifier: Modifier = Modifier) {
    val maks = data.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1)
    val garis = MaterialTheme.colorScheme.outlineVariant
    val hijau = Hijau
    val tinta = MaterialTheme.colorScheme.onSurface // pengeluaran bertinta netral, bukan merah
    Column(modifier) {
        if (data.any { it.second + it.third > 0 }) Text(t("maks Rp", "max Rp") + rpSingkat(maks), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            for (j in 0..3) { // garis bantu 0%, 33%, 66%, 100%
                val y = size.height * j / 3
                drawLine(garis, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            val slot = size.width / data.size
            val lebar = slot * 0.28f
            val r = CornerRadius(3.dp.toPx())
            data.forEachIndexed { i, (_, m, k) ->
                val x = i * slot + slot / 2
                val hm = size.height * m / maks
                val hk = size.height * k / maks
                drawRoundRect(hijau, Offset(x - lebar - 1f, size.height - hm), Size(lebar, hm), r)
                drawRoundRect(tinta, Offset(x + 1f, size.height - hk), Size(lebar, hk), r)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            data.forEach {
                Text(it.first.format(fmtBulanPendek), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
