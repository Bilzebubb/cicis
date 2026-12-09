package id.keuangan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

val Hijau = Color(0xFF2E9E5B)
val Merah = Color(0xFFE5484D)
val Kuning = Color(0xFFF0A020)

private val Palet = listOf(
    0xFF4E79A7, 0xFFF28E2B, 0xFFE15759, 0xFF76B7B2, 0xFF59A14F,
    0xFFEDC948, 0xFFB07AA1, 0xFFFF9DA7, 0xFF9C755F, 0xFFBAB0AC,
).map { Color(it) }

fun warnaKe(i: Int) = Palet[i % Palet.size]

/** Warna tetap per nama kategori, supaya konsisten di semua layar. */
fun warnaKategori(k: String) = Palet[Math.floorMod(k.lowercase().hashCode(), Palet.size)]

@Composable
fun Donat(nilai: List<Long>, warna: List<Color>, modifier: Modifier = Modifier) {
    val total = nilai.sum().toFloat().coerceAtLeast(1f)
    Canvas(modifier) {
        val tebal = size.minDimension * 0.16f
        val d = size.minDimension - tebal
        val kiriAtas = Offset((size.width - d) / 2, (size.height - d) / 2)
        val celah = if (nilai.size > 1) 1.5f else 0f
        var mulai = -90f
        nilai.forEachIndexed { i, v ->
            val sudut = v / total * 360f
            drawArc(warna[i], mulai + celah / 2, (sudut - celah).coerceAtLeast(0.5f), false, kiriAtas, Size(d, d), style = Stroke(tebal))
            mulai += sudut
        }
    }
}

private val fmtBulanPendek = DateTimeFormatter.ofPattern("MMM", ID)

@Composable
fun GrafikBatang(data: List<Triple<YearMonth, Long, Long>>, modifier: Modifier = Modifier) {
    val maks = data.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1)
    val garis = MaterialTheme.colorScheme.outlineVariant
    Column(modifier) {
        if (data.any { it.second + it.third > 0 }) Text("maks Rp${rpSingkat(maks)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                drawRoundRect(Hijau, Offset(x - lebar - 1f, size.height - hm), Size(lebar, hm), r)
                drawRoundRect(Merah, Offset(x + 1f, size.height - hk), Size(lebar, hk), r)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            data.forEach {
                Text(it.first.format(fmtBulanPendek), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
