package id.keuangan

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

// Format baris: tanggal\tjenis\tjumlah\tkategori\tcatatan\tdompet\tke\tpihak
// jenis: masuk | keluar | transfer. Kolom dompet opsional (kosong = Tunai).
// Transfer: uang pindah dari `dompet` ke `ke`.
// Utang/piutang: transaksi biasa dengan `pihak` (nama orang); keluar = meminjamkan / bayar utang, masuk = meminjam / terima pelunasan.
// Transfer, utang/piutang & penyesuaian saldo = "netral": mengubah saldo dompet, tapi bukan pemasukan/pengeluaran.
data class Tx(
    val tanggal: String,
    val masuk: Boolean,
    val jumlah: Long,
    val kategori: String,
    val catatan: String,
    val dompet: String = TUNAI,
    val ke: String? = null,
    val pihak: String? = null,
) {
    val transfer get() = ke != null
    val netral get() = transfer || pihak != null || kategori == KATEGORI_PENYESUAIAN
}

const val KATEGORI_PENYESUAIAN = "Penyesuaian saldo"

const val KATEGORI_TRANSFER = "Transfer"
const val KATEGORI_BIAYA = "Biaya admin"

fun buatTransfer(tanggal: String, jumlah: Long, dari: String, ke: String, catatan: String) =
    Tx(tanggal, false, jumlah, KATEGORI_TRANSFER, catatan, dari, ke)

fun barisRusak(nama: String, baris: Int) = t("$nama baris $baris rusak", "$nama line $baris is invalid")

fun muat(f: File): List<Tx> = if (!f.exists()) emptyList() else parseTsv(f.readText(), f.name)

/** Validasi penuh: dipakai juga untuk file impor dari luar. */
fun parseTsv(teks: String, nama: String): List<Tx> =
    teks.lines().withIndex().filter { it.value.isNotBlank() }.map { (i, l) ->
        val c = l.trimEnd('\r').split('\t', limit = 8)
        val rusak = { barisRusak(nama, i + 1) }
        require(c.size >= 4 && c[1] in setOf("masuk", "keluar", "transfer")) { rusak() }
        val ke = c.getOrNull(6)?.ifBlank { null }
        require(c[1] != "transfer" || ke != null) { rusak() }
        require(runCatching { LocalDate.parse(c[0]) }.isSuccess) { rusak() }
        val n = c[2].toLongOrNull()?.takeIf { it > 0 } ?: throw IllegalArgumentException(rusak())
        Tx(c[0], c[1] == "masuk", n, c[3], c.getOrElse(4) { "" }, c.getOrNull(5)?.ifBlank { null } ?: TUNAI, if (c[1] == "transfer") ke else null, c.getOrNull(7)?.ifBlank { null })
    }

fun keTsv(txs: List<Tx>) = txs.joinToString("") {
    val jenis = if (it.transfer) "transfer" else if (it.masuk) "masuk" else "keluar"
    "${it.tanggal}\t$jenis\t${it.jumlah}\t${bersih(it.kategori)}\t${bersih(it.catatan)}\t${bersih(it.dompet)}" +
        (if (it.ke != null || it.pihak != null) "\t${bersih(it.ke ?: "")}" else "") +
        (it.pihak?.let { p -> "\t${bersih(p)}" } ?: "") + "\n"
}

fun simpan(f: File, txs: List<Tx>) = tulisAtomik(f, keTsv(txs))

/** Ganti file utuh, supaya data tidak setengah tertulis. */
fun tulisAtomik(f: File, isi: String) {
    val tmp = File(f.path + ".tmp")
    // sync sebelum rename: tanpa ini, HP mati mendadak bisa meninggalkan file 0 byte (terbaca sebagai "kosong", bukan rusak)
    FileOutputStream(tmp).use { it.write(isi.toByteArray()); it.fd.sync() }
    Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
}

/**
 * Impor: tambahkan yang belum ada. Dihitung per kemunculan, bukan per jenis: dua kopi kembar di hari yang sama
 * tetap dua, dan mengimpor file yang sama dua kali tidak membuat dobel.
 */
fun gabung(lama: List<Tx>, baru: List<Tx>): List<Tx> {
    val sisa = lama.groupingBy { it }.eachCount().toMutableMap()
    return lama + baru.filter { t -> (sisa[t] ?: 0).let { n -> if (n > 0) { sisa[t] = n - 1; false } else true } }
}

// Peta nama\tjumlah: dipakai untuk anggaran bulanan per kategori dan saldo awal per dompet
fun muatPeta(f: File): Map<String, Long> = if (!f.exists()) emptyMap() else
    f.readLines().mapNotNull { l ->
        val c = l.split('\t')
        c.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0 }?.let { c[0] to it }
    }.toMap()

fun simpanPeta(f: File, m: Map<String, Long>) =
    tulisAtomik(f, m.entries.joinToString("") { "${bersih(it.key)}\t${it.value}\n" })

/** Terima "25000", "25.000", "25_000". Null kalau tidak valid atau <= 0. */
fun parseJumlah(s: String): Long? = s.trim().replace(".", "").replace("_", "").toLongOrNull()?.takeIf { it > 0 }

fun bersih(s: String) = s.replace(Regex("[\t\r\n]"), " ").trim()

/** 1500000 -> "1.500.000" */
fun rp(n: Long): String = (if (n < 0) "-" else "") + Math.abs(n).toString().reversed().chunked(3).joinToString(".").reversed()

/** Untuk tampilan: -590000 -> "−Rp590.000" (tanda minus di depan Rp, bukan "Rp-590.000"). */
fun rupiah(n: Long): String = (if (n < 0) "−" else "") + "Rp" + rp(Math.abs(n))

/** 1500000 -> "1,5jt" (Inggris: "1.5M") untuk label grafik. */
fun rpSingkat(n: Long): String = when {
    n >= 1_000_000_000 -> String.format(Locale.ROOT, "%.1f", n / 1e9) + t("M", "B")
    n >= 1_000_000 -> String.format(Locale.ROOT, "%.1f", n / 1e6) + t("jt", "M")
    n >= 1_000 -> "${n / 1000}" + t("rb", "k")
    else -> n.toString()
}.replace(".0", "").let { if (Bahasa.inggris) it else it.replace('.', ',') }

/** (pemasukan, pengeluaran). Transaksi netral (transfer, utang, penyesuaian) diabaikan. */
fun total(txs: List<Tx>): Pair<Long, Long> =
    txs.filter { it.masuk && !it.netral }.sumOf { it.jumlah } to pengeluaran(txs).sumOf { it.jumlah }

fun pengeluaran(txs: List<Tx>) = txs.filter { !it.masuk && !it.netral }

/** Pengeluaran (atau pemasukan, `masuk` = true) per kategori, terbesar dulu. Transaksi netral diabaikan. */
fun perKategori(txs: List<Tx>, masuk: Boolean = false): List<Pair<String, Long>> =
    txs.filter { it.masuk == masuk && !it.netral }.groupBy { it.kategori }.map { (k, v) -> k to v.sumOf { it.jumlah } }.sortedByDescending { it.second }

fun diBulan(txs: List<Tx>, ym: YearMonth) = txs.filter { it.tanggal.startsWith(ym.toString()) }

/**
 * Pengeluaran per kategori: (kategori, bulan `ym`, bulan sebelumnya), selisih terbesar dulu.
 * Bulan berjalan dibandingkan dengan periode yang sama bulan lalu (tgl 1 s.d. tanggal hari ini), supaya adil.
 */
fun bandingBulanLalu(txs: List<Tx>, ym: YearMonth, hari: LocalDate): List<Triple<String, Long, Long>> {
    val lalu = ym.minusMonths(1)
    val batas = if (ym == YearMonth.from(hari)) hari.dayOfMonth else 31
    val ini = perKategori(diBulan(txs, ym)).toMap()
    val sebelum = perKategori(diBulan(txs, lalu).filter { it.tanggal.substring(8, 10).toInt() <= batas }).toMap()
    return (ini.keys + sebelum.keys).map { Triple(it, ini[it] ?: 0L, sebelum[it] ?: 0L) }
        .sortedByDescending { Math.abs(it.second - it.third) }
}

/** Persen perubahan, null kalau sebelumnya 0. */
fun persenUbah(ini: Long, lalu: Long): Long? = if (lalu == 0L) null else (ini - lalu) * 100 / lalu

/** (bulan, masuk, keluar) untuk n bulan sampai `akhir`, terlama dulu. */
fun tren(txs: List<Tx>, akhir: YearMonth, n: Int = 6): List<Triple<YearMonth, Long, Long>> =
    (n - 1 downTo 0).map { akhir.minusMonths(it.toLong()) }.map { ym -> total(diBulan(txs, ym)).let { (m, k) -> Triple(ym, m, k) } }

/** Kategori yang pernah dipakai, paling sering dulu (untuk saran di form). */
fun kategoriSering(txs: List<Tx>, masuk: Boolean): List<String> =
    txs.filter { it.masuk == masuk && !it.netral }.groupingBy { it.kategori }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

// ---------- Dompet ----------

const val TUNAI = "Tunai"

enum class JenisDompet(private val id: String, private val en: String) {
    Tunai("Tunai", "Cash"), EWallet("E-Wallet", "E-wallet"), Bank("M-Banking", "Mobile banking"), Lainnya("Lainnya", "Other");
    val label get() = t(id, en)
}

val SEMUA_DOMPET: List<Pair<String, JenisDompet>> =
    listOf(TUNAI to JenisDompet.Tunai) +
        listOf("GoPay", "OVO", "DANA", "ShopeePay", "LinkAja", "i.saku", "AstraPay", "Sakuku").map { it to JenisDompet.EWallet } +
        listOf(
            "BCA", "BRI", "BNI", "Mandiri", "BSI", "CIMB Niaga", "Permata", "Danamon", "BTN", "OCBC",
            "SeaBank", "Bank Jago", "blu by BCA", "Jenius", "Allo Bank", "Superbank", "Krom", "Neo Bank",
        ).map { it to JenisDompet.Bank }

fun jenisDompet(nama: String) = SEMUA_DOMPET.firstOrNull { it.first == nama }?.second ?: JenisDompet.Lainnya

fun saldoPerDompet(txs: List<Tx>, awal: Map<String, Long> = emptyMap()): Map<String, Long> {
    val s = awal.toMutableMap()
    for (t in txs) {
        s[t.dompet] = (s[t.dompet] ?: 0) + if (t.masuk && !t.transfer) t.jumlah else -t.jumlah
        t.ke?.let { s[it] = (s[it] ?: 0) + t.jumlah }
    }
    return s
}

/** Dompet yang ditampilkan: yang aktif, plus yang nonaktif tapi masih ada saldonya (uang tidak boleh "hilang"). Urut sesuai katalog. */
fun dompetTampil(aktif: Set<String>, saldo: Map<String, Long>): List<String> {
    val katalog = SEMUA_DOMPET.map { it.first }
    val lain = saldo.keys.filter { it !in katalog }.sorted()
    return (katalog + lain).filter { it in aktif || (saldo[it] ?: 0L) != 0L }
}

// ---------- PIN ----------

/** PBKDF2: PIN pendek mudah ditebak kalau hash-nya polos. */
fun hashPin(pin: String, salt: ByteArray): ByteArray =
    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded

fun pinCocok(pin: String, salt: ByteArray, hash: ByteArray) = MessageDigest.isEqual(hashPin(pin, salt), hash)

fun pinValid(pin: String) = pin.length in 4..6 && pin.all { it.isDigit() }

// ---------- Kategori ----------

/** Pengeluaran dikelompokkan dengan aturan 50/30/20; target = % dari pemasukan. */
enum class Kelompok(private val id: String, private val en: String, val target: Int) {
    Kebutuhan("Kebutuhan", "Needs", 50),
    Keinginan("Keinginan", "Wants", 30),
    Tabungan("Tabungan & Investasi", "Savings & Investing", 20),
    Pemasukan("Pemasukan", "Income", 0);
    val label get() = t(id, en)
}

data class Kategori(val nama: String, val kelompok: Kelompok) {
    val masuk get() = kelompok == Kelompok.Pemasukan
}

val KATEGORI_DEFAULT: List<Kategori> =
    listOf(
        "Belanja Dapur", "Tempat Tinggal", "Listrik & Air", "Internet & Pulsa", "Transportasi",
        "Kesehatan", "Pendidikan", "Asuransi", "Cicilan & Utang", "Pajak & Iuran", "Keluarga", KATEGORI_BIAYA,
    ).map { Kategori(it, Kelompok.Kebutuhan) } +
        listOf(
            "Makan di Luar", "Belanja & Fashion", "Hiburan", "Langganan Digital", "Hobi",
            "Liburan", "Perawatan Diri", "Hadiah & Kondangan", "Sedekah & Donasi", "Lainnya",
        ).map { Kategori(it, Kelompok.Keinginan) } +
        listOf("Dana Darurat", "Tabungan", "Investasi").map { Kategori(it, Kelompok.Tabungan) } +
        listOf(
            "Gaji", "Bonus & THR", "Usaha", "Freelance", "Hasil Investasi", "Penjualan", "Hadiah", "Pemasukan Lain",
        ).map { Kategori(it, Kelompok.Pemasukan) }

const val KATEGORI_BIAYA_EN = "Admin fee"

/** Kategori awal untuk pengguna baru berbahasa Inggris; disimpan apa adanya (nama kategori adalah data, bukan teks UI). */
val KATEGORI_DEFAULT_EN: List<Kategori> =
    listOf(
        "Groceries", "Housing", "Electricity & Water", "Internet & Phone", "Transportation",
        "Health", "Education", "Insurance", "Loans & Debt", "Taxes & Fees", "Family", KATEGORI_BIAYA_EN,
    ).map { Kategori(it, Kelompok.Kebutuhan) } +
        listOf(
            "Eating Out", "Shopping & Fashion", "Entertainment", "Subscriptions", "Hobbies",
            "Travel", "Personal Care", "Gifts & Events", "Charity", "Other",
        ).map { Kategori(it, Kelompok.Keinginan) } +
        listOf("Emergency Fund", "Savings", "Investing").map { Kategori(it, Kelompok.Tabungan) } +
        listOf(
            "Salary", "Bonus", "Business", "Freelance", "Investment Returns", "Sales", "Gifts", "Other Income",
        ).map { Kategori(it, Kelompok.Pemasukan) }

fun kategoriBawaan() = if (Bahasa.inggris) KATEGORI_DEFAULT_EN else KATEGORI_DEFAULT

/** Kategori biaya transfer: ikut daftar pengguna (Indonesia atau Inggris). */
fun kategoriBiaya(saranKeluar: List<String>) = if (KATEGORI_BIAYA_EN in saranKeluar && KATEGORI_BIAYA !in saranKeluar) KATEGORI_BIAYA_EN else KATEGORI_BIAYA

/** File kategori: kelompok\tnama. Belum ada file = kategori default. */
fun muatKategori(f: File, bawaan: List<Kategori> = KATEGORI_DEFAULT): List<Kategori> = if (!f.exists()) bawaan else
    f.readLines().mapNotNull { l ->
        val c = l.split('\t')
        val k = Kelompok.entries.firstOrNull { it.name == c[0] }
        if (k != null && c.size >= 2 && c[1].isNotBlank()) Kategori(c[1], k) else null
    }

fun simpanKategori(f: File, list: List<Kategori>) = tulisAtomik(f, list.joinToString("") { "${it.kelompok.name}\t${bersih(it.nama)}\n" })

/** Tambahkan kategori yang dipakai transaksi tapi belum ada di daftar (dari form, impor, atau data lama). */
fun lengkapiKategori(list: List<Kategori>, txs: List<Tx>): List<Kategori> {
    val ada = list.map { it.masuk to it.nama }.toHashSet()
    val baru = txs.filter { !it.netral && ada.add(it.masuk to it.kategori) }
        .map { Kategori(it.kategori, if (it.masuk) Kelompok.Pemasukan else Kelompok.Keinginan) }
    return list + baru
}

/** Saran kategori di form: yang sering dipakai dulu, lalu sisanya sesuai urutan daftar. */
fun saranKategori(list: List<Kategori>, txs: List<Tx>, masuk: Boolean): List<String> {
    val nama = list.filter { it.masuk == masuk }.map { it.nama }
    return (kategoriSering(txs, masuk).filter { it in nama } + nama).distinct()
}

/** Saran yang cocok dengan ketikan (huruf besar/kecil diabaikan), yang berawalan sama dulu. Kosong = semua. */
fun cariKategori(saran: List<String>, teks: String): List<String> {
    val t = teks.trim()
    if (t.isEmpty()) return saran
    return saran.filter { it.contains(t, ignoreCase = true) && !it.equals(t, ignoreCase = true) }.sortedBy { !it.startsWith(t, ignoreCase = true) }
}

/** Nama kategori yang sudah ada untuk ketikan ini ("makan di luar" -> "Makan di Luar"), null = kategori baru. */
fun kategoriAda(saran: List<String>, teks: String): String? = saran.firstOrNull { it.equals(teks.trim(), ignoreCase = true) }

/** Pengeluaran per kelompok 50/30/20. Kategori tak dikenal dianggap Keinginan. */
fun perKelompok(txs: List<Tx>, list: List<Kategori>): Map<Kelompok, Long> {
    val peta = list.filter { !it.masuk }.associate { it.nama to it.kelompok }
    return pengeluaran(txs).groupBy { peta[it.kategori] ?: Kelompok.Keinginan }.mapValues { (_, v) -> v.sumOf { it.jumlah } }
}

/** Ganti nama/kelompok kategori; nama baru ikut diterapkan ke transaksi & anggaran lama. */
fun gantiKategori(
    lama: Kategori, baru: Kategori, list: List<Kategori>, txs: List<Tx>, anggaran: Map<String, Long>,
): Triple<List<Kategori>, List<Tx>, Map<String, Long>> {
    val l = list.map { if (it == lama) baru else it }
    if (lama.nama == baru.nama && lama.masuk == baru.masuk) return Triple(l, txs, anggaran)
    val t = txs.map { if (!it.netral && it.masuk == lama.masuk && it.kategori == lama.nama) it.copy(kategori = baru.nama, masuk = baru.masuk) else it }
    val a = if (lama.masuk || lama.nama !in anggaran) anggaran
    else (anggaran - lama.nama).let { if (baru.masuk) it else it + (baru.nama to anggaran.getValue(lama.nama)) }
    return Triple(l, t, a)
}

// ---------- Backup ----------

/**
 * Isi backup lengkap. Formatnya TSV transaksi biasa ditambah baris berawalan '@'
 * (@anggaran, @saldo, @dompet, @kategori), jadi CLI tetap bisa membaca transaksinya.
 */
data class Cadangan(
    val txs: List<Tx>,
    val anggaran: Map<String, Long> = emptyMap(),
    val saldoAwal: Map<String, Long> = emptyMap(),
    val dompet: Set<String> = emptySet(),
    val kategori: List<Kategori> = emptyList(),
    val berulang: List<Berulang> = emptyList(),
    val target: List<Target> = emptyList(),
)

fun keCadangan(c: Cadangan): String = buildString {
    append("# Backup Keuangan\n")
    c.anggaran.forEach { (k, v) -> append("@anggaran\t${bersih(k)}\t$v\n") }
    c.saldoAwal.forEach { (k, v) -> append("@saldo\t${bersih(k)}\t$v\n") }
    c.dompet.forEach { append("@dompet\t${bersih(it)}\n") }
    c.kategori.forEach { append("@kategori\t${it.kelompok.name}\t${bersih(it.nama)}\n") }
    c.berulang.forEach { append("@berulang\t${keBerulang(listOf(it))}") }
    c.target.forEach { append("@target\t${keTarget(listOf(it))}") }
    append(keTsv(c.txs))
}

/** Validasi penuh seperti parseTsv; satu baris rusak = seluruh file ditolak. File TSV biasa / dari CLI juga diterima. */
fun parseCadangan(teks: String, nama: String): Cadangan {
    val anggaran = mutableMapOf<String, Long>()
    val saldo = mutableMapOf<String, Long>()
    val dompet = mutableSetOf<String>()
    val kategori = mutableListOf<Kategori>()
    val berulang = mutableListOf<Berulang>()
    val target = mutableListOf<Target>()
    val baris = teks.lines()
    baris.forEachIndexed { i, l ->
        if (!l.startsWith("@")) return@forEachIndexed
        val c = l.trimEnd('\r').split('\t')
        val rusak = { IllegalArgumentException(barisRusak(nama, i + 1)) }
        val positif = { s: String? -> s?.toLongOrNull()?.takeIf { it > 0 } ?: throw rusak() }
        if (c.size < 2 || c[1].isBlank()) throw rusak()
        when (c[0]) {
            "@anggaran" -> anggaran[c[1]] = positif(c.getOrNull(2))
            "@saldo" -> saldo[c[1]] = positif(c.getOrNull(2))
            "@dompet" -> dompet += c[1]
            "@kategori" -> kategori += Kategori(
                c.getOrNull(2)?.ifBlank { null } ?: throw rusak(),
                Kelompok.entries.firstOrNull { it.name == c[1] } ?: throw rusak(),
            )
            "@berulang" -> berulang += runCatching { parseBerulang(l.trimEnd('\r').substringAfter('\t'), nama).single() }.getOrElse { throw rusak() }
            "@target" -> target += runCatching { parseTarget(l.trimEnd('\r').substringAfter('\t'), nama).single() }.getOrElse { throw rusak() }
            else -> throw rusak()
        }
    }
    // baris '@' dan '#' dikosongkan (bukan dibuang) supaya nomor baris di pesan galat tetap benar
    val txs = parseTsv(baris.joinToString("\n") { if (it.startsWith("@") || it.startsWith("#")) "" else it }, nama)
    return Cadangan(txs, anggaran, saldo, dompet, kategori, berulang, target)
}

/** Impor = gabung: transaksi tanpa duplikat, nilai anggaran/saldo dari file menimpa, dompet & kategori ditambahkan. */
fun gabungCadangan(lama: Cadangan, baru: Cadangan) = Cadangan(
    gabung(lama.txs, baru.txs),
    lama.anggaran + baru.anggaran,
    lama.saldoAwal + baru.saldoAwal,
    lama.dompet + baru.dompet,
    lama.kategori + baru.kategori.filter { b -> lama.kategori.none { it.nama == b.nama && it.masuk == b.masuk } },
    // jadwal yang sama (frekuensi + contoh) tidak dobel; jadwal baru membawa hitungan terbit-nya, jadi kejadian lama tidak dicatat ulang
    lama.berulang + baru.berulang.filter { b -> lama.berulang.none { it.frek == b.frek && it.contoh == b.contoh } },
    // target bernama sama: versi dari file menggantikan yang lama
    lama.target.filter { l -> baru.target.none { it.nama == l.nama } } + baru.target,
)

// ---------- Transaksi berulang ----------

enum class Frekuensi(private val id: String, private val en: String) {
    Harian("Setiap hari", "Daily"), Mingguan("Setiap minggu", "Weekly"), Bulanan("Setiap bulan", "Monthly"), Tahunan("Setiap tahun", "Yearly");
    val label get() = t(id, en)
}

/** `contoh.tanggal` = tanggal mulai; `terbit` = berapa kejadian yang sudah dicatat; `kali` = jumlah kejadian (cicilan), 0 = tanpa batas. */
data class Berulang(val frek: Frekuensi, val contoh: Tx, val terbit: Int = 0, val kali: Int = 0) {
    private val mulai get() = LocalDate.parse(contoh.tanggal)

    /** Dihitung dari tanggal mulai, bukan dari kejadian sebelumnya: tgl 31 → 28 Feb → 31 Mar (tidak bergeser). */
    fun tanggalKe(n: Int): LocalDate = when (frek) {
        Frekuensi.Harian -> mulai.plusDays(n.toLong())
        Frekuensi.Mingguan -> mulai.plusWeeks(n.toLong())
        Frekuensi.Bulanan -> mulai.plusMonths(n.toLong())
        Frekuensi.Tahunan -> mulai.plusYears(n.toLong())
    }

    val berikutnya get() = tanggalKe(terbit)
    fun ada(n: Int) = kali == 0 || n < kali
    /** Sisa cicilan yang belum tercatat (0 kalau tanpa batas). */
    val sisa get() = if (kali == 0) 0L else (kali - terbit) * contoh.jumlah
    val nama get() = if (contoh.transfer) "Transfer ${namaDompet(contoh.dompet)} → ${namaDompet(contoh.ke!!)}" else namaKategori(contoh.kategori)
}

/** Catat semua kejadian yang jatuh tempo sampai `hari` (termasuk yang terlewat). Kembalikan daftar baru + transaksi baru. */
fun terbitkan(list: List<Berulang>, hari: LocalDate): Pair<List<Berulang>, List<Tx>> {
    val baru = mutableListOf<Tx>()
    val l = list.map { b ->
        var n = b.terbit
        while (b.ada(n) && !b.tanggalKe(n).isAfter(hari)) {
            baru += b.contoh.copy(tanggal = b.tanggalKe(n).toString())
            n++
        }
        b.copy(terbit = n)
    }.filter { it.ada(it.terbit) } // cicilan yang sudah lunas dibuang dari daftar jadwal
    return l to baru
}

/**
 * Edit jadwal; `contoh.tanggal` = tanggal kejadian berikutnya yang diinginkan. Transaksi yang sudah tercatat tidak diubah.
 * Frekuensi & tanggal tetap: hanya isinya yang diganti, jadwal (dan patokan tgl 31) dipertahankan.
 * Selain itu: jadwal dimulai ulang dari tanggal baru. `sisaKali` = kejadian tersisa mulai yang berikutnya, 0 = tanpa batas.
 */
fun ubahJadwal(lama: Berulang, contoh: Tx, frek: Frekuensi, sisaKali: Int = 0): Berulang =
    if (frek == lama.frek && contoh.tanggal == lama.berikutnya.toString())
        Berulang(frek, contoh.copy(tanggal = lama.contoh.tanggal), lama.terbit, if (sisaKali == 0) 0 else lama.terbit + sisaKali)
    else Berulang(frek, contoh, 0, sisaKali)

/** Kejadian berikutnya dalam `hari`..`hari + n` hari, terdekat dulu. */
fun akanDatang(list: List<Berulang>, hari: LocalDate, n: Long = 7): List<Berulang> =
    list.filter { !it.berikutnya.isAfter(hari.plusDays(n)) }.sortedBy { it.berikutnya }

/** Perubahan saldo total dari jadwal setelah `hari` sampai akhir bulannya (transfer tidak mengubah saldo total). */
fun jadwalSisaBulan(list: List<Berulang>, hari: LocalDate): Long {
    val akhir = YearMonth.from(hari).atEndOfMonth()
    return list.filter { !it.contoh.transfer }.sumOf { b ->
        generateSequence(b.terbit) { it + 1 }.takeWhile { b.ada(it) && !b.tanggalKe(it).isAfter(akhir) }
            .count { b.tanggalKe(it).isAfter(hari) } * (if (b.contoh.masuk) b.contoh.jumlah else -b.contoh.jumlah)
    }
}

fun keBerulang(list: List<Berulang>) = list.joinToString("") {
    "${it.frek.name}\t${it.terbit}${if (it.kali > 0) "/${it.kali}" else ""}\t${keTsv(listOf(it.contoh))}"
}

/** Format baris: frekuensi\tterbit[/kali]\t<baris transaksi>. */
fun parseBerulang(teks: String, nama: String): List<Berulang> =
    teks.lines().withIndex().filter { it.value.isNotBlank() }.map { (i, l) ->
        val c = l.split('\t', limit = 3)
        val f = Frekuensi.entries.firstOrNull { it.name == c[0] }
        val angka = c.getOrNull(1)?.split('/')
        val n = angka?.get(0)?.toIntOrNull()?.takeIf { it >= 0 }
        val kali = if (angka?.size == 2) angka[1].toIntOrNull()?.takeIf { it > 0 } else 0
        require(f != null && n != null && kali != null && (angka?.size ?: 0) <= 2 && c.size == 3) { barisRusak(nama, i + 1) }
        Berulang(f, parseTsv(c[2], "$nama baris ${i + 1}").single(), n, kali)
    }

fun muatBerulang(f: File) = if (!f.exists()) emptyList() else parseBerulang(f.readText(), f.name)
fun simpanBerulang(f: File, list: List<Berulang>) = tulisAtomik(f, keBerulang(list))

// ---------- Penyesuaian saldo ----------

/** Transaksi yang membuat saldo `dompet` menjadi `benar`; null kalau sudah sama. */
fun penyesuaian(dompet: String, sekarang: Long, benar: Long, tanggal: LocalDate): Tx? {
    val selisih = benar - sekarang
    if (selisih == 0L) return null
    return Tx(tanggal.toString(), selisih > 0, Math.abs(selisih), KATEGORI_PENYESUAIAN, t("Disesuaikan ke Rp${rp(benar)}", "Adjusted to Rp${rp(benar)}"), dompet)
}

/** Seperti parseJumlah tapi 0 boleh (saldo dompet bisa kosong). */
fun parseSaldo(s: String): Long? = s.trim().replace(".", "").replace("_", "").toLongOrNull()?.takeIf { it >= 0 }

// ---------- Utang & piutang ----------

/** Aksi utang: label (disimpan sebagai kategori, jangan diterjemahkan), teks tampilan Inggris, dan arah uang di dompet. */
enum class AksiUtang(val label: String, private val en: String, val masuk: Boolean) {
    Meminjamkan("Meminjamkan", "Lent", false),
    TerimaPelunasan("Dibayar balik", "Paid back to me", true),
    Meminjam("Meminjam", "Borrowed", true),
    BayarUtang("Bayar utang", "Repaid", false);
    val tampil get() = t(label, en)
}

fun buatUtang(tanggal: String, aksi: AksiUtang, jumlah: Long, pihak: String, dompet: String, catatan: String) =
    Tx(tanggal, aksi.masuk, jumlah, aksi.label, catatan, dompet, null, pihak)

/** Sisa per orang: positif = dia berutang ke kita (piutang), negatif = kita berutang ke dia. */
fun saldoUtang(txs: List<Tx>): Map<String, Long> =
    txs.filter { it.pihak != null }.groupBy { it.pihak!! }.mapValues { (_, v) -> v.sumOf { if (it.masuk) -it.jumlah else it.jumlah } }

// ---------- Backup otomatis ----------

const val AWALAN_BACKUP_OTOMATIS = "keuangan-otomatis-"
fun namaBackupOtomatis(tgl: LocalDate) = "$AWALAN_BACKUP_OTOMATIS$tgl.tsv"

/** File backup otomatis yang dihapus: sisakan `simpan` terbaru. Backup manual (nama lain) tidak disentuh. */
fun backupUsang(nama: List<String>, simpan: Int = 7): List<String> =
    nama.filter { it.startsWith(AWALAN_BACKUP_OTOMATIS) }.sorted().dropLast(simpan)

// ---------- Target tabungan ----------

enum class SumberTarget { Dompet, Kategori }

/** Progres diambil dari saldo `sumber` (dompet) atau total pengeluaran berkategori `sumber`. `tenggat` opsional (yyyy-MM-dd). */
data class Target(val nama: String, val jumlah: Long, val sumber: String, val jenis: SumberTarget, val tenggat: String? = null)

fun terkumpul(t: Target, txs: List<Tx>, saldoAwal: Map<String, Long>): Long = when (t.jenis) {
    SumberTarget.Dompet -> saldoPerDompet(txs, saldoAwal)[t.sumber] ?: 0L
    SumberTarget.Kategori -> pengeluaran(txs).filter { it.kategori == t.sumber }.sumOf { it.jumlah }
}.coerceAtLeast(0)

/** Rata-rata pertambahan per bulan selama 3 bulan (90 hari) terakhir. */
fun setoranPerBulan(t: Target, txs: List<Tx>, saldoAwal: Map<String, Long>, hari: LocalDate): Long {
    val batas = hari.minusDays(90).toString()
    val dulu = terkumpul(t, txs.filter { it.tanggal <= batas }, saldoAwal)
    return (terkumpul(t, txs, saldoAwal) - dulu) / 3
}

private fun bulanAntara(dari: LocalDate, ke: LocalDate) =
    java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(dari), YearMonth.from(ke))

/** Setoran per bulan yang dibutuhkan agar tercapai pada bulan tenggat (bulan ini ikut dihitung). */
fun perluPerBulan(sisa: Long, tenggat: LocalDate, hari: LocalDate): Long {
    val bulan = (bulanAntara(hari, tenggat) + 1).coerceAtLeast(1)
    return (sisa + bulan - 1) / bulan
}

/** Perkiraan bulan tercapai dengan setoran rata-rata sekarang; null kalau tidak ada setoran. */
fun perkiraanTercapai(sisa: Long, perBulan: Long, hari: LocalDate): YearMonth? =
    if (perBulan <= 0) null else YearMonth.from(hari).plusMonths((sisa + perBulan - 1) / perBulan)

/** File target: nama\tjumlah\tjenis\tsumber\ttenggat. */
fun keTarget(list: List<Target>) = list.joinToString("") { "${bersih(it.nama)}\t${it.jumlah}\t${it.jenis.name}\t${bersih(it.sumber)}\t${it.tenggat ?: ""}\n" }

fun parseTarget(teks: String, nama: String): List<Target> =
    teks.lines().withIndex().filter { it.value.isNotBlank() }.map { (i, l) ->
        val c = l.trimEnd('\r').split('\t')
        val jenis = SumberTarget.entries.firstOrNull { it.name == c.getOrNull(2) }
        val n = c.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0 }
        val tenggat = c.getOrNull(4)?.ifBlank { null }
        require(c.size >= 4 && c[0].isNotBlank() && c[3].isNotBlank() && jenis != null && n != null && (tenggat == null || runCatching { LocalDate.parse(tenggat) }.isSuccess)) {
            barisRusak(nama, i + 1)
        }
        Target(c[0], n, c[3], jenis, tenggat)
    }

fun muatTarget(f: File) = if (!f.exists()) emptyList() else parseTarget(f.readText(), f.name)
fun simpanTarget(f: File, list: List<Target>) = tulisAtomik(f, keTarget(list))

/** "0.10.0" lebih baru dari "v0.9.1"; versi yang bukan angka (mis. beta) dianggap tidak lebih baru. */
fun lebihBaru(kandidat: String, sekarang: String): Boolean {
    val a = kandidat.removePrefix("v").split(".").map { it.toIntOrNull() ?: return false }
    val b = sekarang.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
