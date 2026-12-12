package id.keuangan

import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class KeuanganTest {
    private val a = Tx("2026-12-09", true, 100, "gaji", "")
    private val b = Tx("2026-12-10", false, 30, "makan", "nasi\tpadang")
    private val c = Tx("2026-11-02", false, 50, "transport", "")

    @Test
    fun format() {
        assertEquals(25000L, parseJumlah("25.000"))
        assertNull(parseJumlah("-5"))
        assertNull(parseJumlah("abc"))
        assertEquals("1.500.000", rp(1500000))
        assertEquals("-999", rp(-999))
        assertEquals("1,5jt", rpSingkat(1_500_000))
        assertEquals("10jt", rpSingkat(10_000_000))
        assertEquals("250rb", rpSingkat(250_000))
    }

    @Test
    fun hitung() {
        assertEquals(100L to 30L, total(listOf(a, b)))
        assertEquals(listOf("transport" to 50L, "makan" to 30L), perKategori(listOf(a, b, c)))
        val bonus = Tx("2026-12-10", true, 300, "bonus", "")
        val pinjam = Tx("2026-12-10", true, 999, "Meminjam", "", pihak = "Budi") // netral: bukan pemasukan
        assertEquals(listOf("bonus" to 300L, a.kategori to a.jumlah), perKategori(listOf(a, b, bonus, pinjam), masuk = true))
        assertEquals(listOf(b), diBulan(listOf(b, c), YearMonth.of(2026, 12)))
        val t = tren(listOf(a, b, c), YearMonth.of(2026, 12), 3)
        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)), t.map { it.first })
        assertEquals(Triple(YearMonth.of(2026, 11), 0L, 50L), t[1])
        assertEquals(listOf(a, b, c, c), gabung(listOf(a, b), listOf(b, c, c))) // kembar sah di file ikut masuk
        assertEquals(listOf(a, c, c), gabung(listOf(a, c, c), listOf(a, c, c))) // impor ulang tidak dobel
        assertEquals(listOf(c, c), gabung(listOf(c), listOf(c, c))) // kurangnya saja yang ditambah
    }

    @Test
    fun dompetDanPin() {
        val g = Tx("2026-12-09", true, 200, "gaji", "", "GoPay")
        val s = saldoPerDompet(listOf(a, b, g)) // a, b tanpa dompet = Tunai
        assertEquals(mapOf(TUNAI to 70L, "GoPay" to 200L), s)
        // BCA nonaktif tanpa saldo disembunyikan; GoPay nonaktif tapi ada saldo tetap tampil
        assertEquals(listOf(TUNAI, "GoPay", "SeaBank"), dompetTampil(setOf(TUNAI, "SeaBank"), s))
        assertEquals(listOf(g), parseTsv(keTsv(listOf(g)), "x"))
        assertEquals(JenisDompet.Lainnya, jenisDompet("Dompet Aneh"))

        val salt = ByteArray(16) { it.toByte() }
        val h = hashPin("1234", salt)
        assertEquals(true, pinCocok("1234", salt, h))
        assertEquals(false, pinCocok("1235", salt, h))
        assertEquals(false, pinValid("12a4"))
        assertEquals(true, pinValid("123456"))
    }

    @Test
    fun transferDanSaldoAwal() {
        val gaji = Tx("2026-12-01", true, 1000, "gaji", "", "BCA")
        val tf = buatTransfer("2026-12-02", 300, "BCA", "GoPay", "top up")
        val biaya = Tx("2026-12-02", false, 2500, KATEGORI_BIAYA, "", "BCA")
        val txs = listOf(gaji, tf, biaya)
        // transfer tidak dihitung pemasukan/pengeluaran, biaya admin dihitung
        assertEquals(1000L to 2500L, total(txs))
        assertEquals(listOf(KATEGORI_BIAYA to 2500L), perKategori(txs))
        assertEquals(emptyList<String>(), kategoriSering(listOf(tf), false))
        // saldo awal + transaksi + transfer
        assertEquals(mapOf("BCA" to 10_000L + 1000 - 300 - 2500, "GoPay" to 300L, TUNAI to 50L), saldoPerDompet(txs, mapOf("BCA" to 10_000L, TUNAI to 50L)))
        // simpan-baca bolak-balik; transfer tanpa tujuan ditolak
        assertEquals(txs, parseTsv(keTsv(txs), "x"))
        assertThrows(IllegalArgumentException::class.java) { parseTsv("2026-12-02\ttransfer\t300\tTransfer\t\tBCA", "x") }
    }

    @Test
    fun kategoriDanBackup() {
        // default: tiap nama unik per jenis, biaya admin ada
        assertEquals(KATEGORI_DEFAULT.size, KATEGORI_DEFAULT.map { it.masuk to it.nama }.toSet().size)
        assertEquals(Kelompok.Kebutuhan, KATEGORI_DEFAULT.first { it.nama == KATEGORI_BIAYA }.kelompok)

        val list = listOf(Kategori("Makan di Luar", Kelompok.Keinginan), Kategori("Gaji", Kelompok.Pemasukan))
        val m = Tx("2026-12-01", false, 40, "Makan di Luar", "")
        val x = Tx("2026-12-01", false, 10, "makan", "")
        val lengkap = lengkapiKategori(list, listOf(a, m, x))
        assertEquals(list + Kategori("gaji", Kelompok.Pemasukan) + Kategori("makan", Kelompok.Keinginan), lengkap)
        assertEquals(listOf("Makan di Luar"), saranKategori(list, listOf(m), false))
        assertEquals(mapOf(Kelompok.Keinginan to 50L), perKelompok(listOf(m, x), list))

        // ganti nama ikut ke transaksi & anggaran
        val (l2, t2, a2) = gantiKategori(list[0], Kategori("Jajan", Kelompok.Keinginan), list, listOf(m, x), mapOf("Makan di Luar" to 100L))
        assertEquals("Jajan", l2[0].nama)
        assertEquals(listOf("Jajan", "makan"), t2.map { it.kategori })
        assertEquals(mapOf("Jajan" to 100L), a2)

        val cad = Cadangan(
            listOf(a, buatTransfer("2026-12-02", 5, TUNAI, "GoPay", "")),
            mapOf("Jajan" to 100L), mapOf("GoPay" to 7L), setOf(TUNAI, "GoPay"), l2,
        )
        assertEquals(cad, parseCadangan(keCadangan(cad), "x"))
        // file TSV lama tetap bisa diimpor sebagai backup
        assertEquals(Cadangan(listOf(a)), parseCadangan(keTsv(listOf(a)), "x"))
        val e = assertThrows(IllegalArgumentException::class.java) { parseCadangan("# x\n@anggaran\tJajan\t-1\n", "f") }
        assertEquals("f baris 2 rusak", e.message)
        val g = gabungCadangan(cad, Cadangan(listOf(a), mapOf("Jajan" to 200L), kategori = listOf(Kategori("Jajan", Kelompok.Kebutuhan))))
        assertEquals(cad.txs, g.txs)
        assertEquals(200L, g.anggaran["Jajan"])
        assertEquals(l2, g.kategori) // kategori bernama sama tidak dobel
    }

    @Test
    fun berulang() {
        val sewa = Berulang(Frekuensi.Bulanan, Tx("2026-01-31", false, 1000, "Tempat Tinggal", "", "BCA"))
        // tanggal 31 dipotong ke akhir bulan, tapi tidak bergeser permanen
        assertEquals(listOf("2026-01-31", "2026-02-28", "2026-03-31"), (0..2).map { sewa.tanggalKe(it).toString() })

        val (l, baru) = terbitkan(listOf(sewa), LocalDate.parse("2026-03-30"))
        assertEquals(listOf("2026-01-31", "2026-02-28"), baru.map { it.tanggal })
        assertEquals(2, l[0].terbit)
        assertEquals(LocalDate.parse("2026-03-31"), l[0].berikutnya)
        // dijalankan lagi di hari yang sama: tidak ada yang dobel
        assertEquals(emptyList<Tx>(), terbitkan(l, LocalDate.parse("2026-03-30")).second)
        // mulai di masa depan: belum dicatat
        val nanti = Berulang(Frekuensi.Mingguan, Tx("2026-04-01", true, 5, "Gaji", ""))
        assertEquals(emptyList<Tx>(), terbitkan(listOf(nanti), LocalDate.parse("2026-03-30")).second)
        assertEquals(listOf(l[0], nanti), akanDatang(listOf(l[0], nanti), LocalDate.parse("2026-03-25")))

        // edit isi saja: jadwal & patokan tgl 31 tetap; ganti tanggal/frekuensi: mulai ulang
        val besar = ubahJadwal(l[0], l[0].contoh.copy(tanggal = "2026-03-31", jumlah = 2000), Frekuensi.Bulanan)
        assertEquals(Berulang(Frekuensi.Bulanan, l[0].contoh.copy(jumlah = 2000), 2), besar)
        assertEquals(LocalDate.parse("2026-04-30"), besar.tanggalKe(3))
        val geser = ubahJadwal(l[0], l[0].contoh.copy(tanggal = "2026-04-05"), Frekuensi.Mingguan)
        assertEquals(Berulang(Frekuensi.Mingguan, l[0].contoh.copy(tanggal = "2026-04-05"), 0), geser)

        val tf = Berulang(Frekuensi.Harian, buatTransfer("2026-03-01", 10, "BCA", "GoPay", ""), 3)
        assertEquals(listOf(l[0], tf), parseBerulang(keBerulang(listOf(l[0], tf)), "x"))
        val cad = Cadangan(emptyList(), berulang = listOf(l[0], tf))
        assertEquals(cad, parseCadangan(keCadangan(cad), "x"))
        assertEquals(listOf(l[0], tf), gabungCadangan(cad, cad).berulang)
    }

    @Test
    fun cicilanPerkiraanBanding() {
        val hp = Berulang(Frekuensi.Bulanan, Tx("2026-01-05", false, 500, "Cicilan & Utang", "HP", "BCA"), kali = 3)
        // 4 bulan lewat, tapi cicilan cuma 3x lalu jadwalnya dibuang
        val (l, baru) = terbitkan(listOf(hp), LocalDate.parse("2026-04-30"))
        assertEquals(listOf("2026-01-05", "2026-02-05", "2026-03-05"), baru.map { it.tanggal })
        assertEquals(emptyList<Berulang>(), l)
        val satu = terbitkan(listOf(hp), LocalDate.parse("2026-01-10")).first.single()
        assertEquals(1000L, satu.sisa)
        assertEquals(listOf(satu), parseBerulang(keBerulang(listOf(satu)), "x"))
        assertThrows(IllegalArgumentException::class.java) { parseBerulang("Bulanan\t1/0\t" + keTsv(listOf(hp.contoh)), "x") }
        // edit isi: sisa 1 lagi dari kejadian berikutnya; ganti tanggal: mulai ulang dengan 2x
        assertEquals(2, ubahJadwal(satu, satu.contoh.copy(tanggal = "2026-02-05"), Frekuensi.Bulanan, 1).kali)
        assertEquals(Berulang(Frekuensi.Bulanan, satu.contoh.copy(tanggal = "2026-02-20"), 0, 2),
            ubahJadwal(satu, satu.contoh.copy(tanggal = "2026-02-20"), Frekuensi.Bulanan, 2))

        // perkiraan: gaji 25 (+1000) dan 2x mingguan -100 setelah tgl 10; transfer & kejadian hari ini tidak dihitung
        val hari = LocalDate.parse("2026-12-10")
        val jadwal = listOf(
            Berulang(Frekuensi.Bulanan, Tx("2026-11-25", true, 1000, "Gaji", "")),
            Berulang(Frekuensi.Mingguan, Tx("2026-12-10", false, 100, "Makan", ""), terbit = 1),
            Berulang(Frekuensi.Mingguan, buatTransfer("2026-12-11", 50, "BCA", "GoPay", "")),
            Berulang(Frekuensi.Harian, Tx("2026-12-11", false, 7, "Kopi", ""), kali = 2),
        )
        assertEquals(1000L - 300 - 14, jadwalSisaBulan(jadwal, hari))

        // banding: bulan berjalan hanya dibanding tgl 1..10 bulan lalu
        val txs = listOf(
            Tx("2026-11-03", false, 100, "makan", ""), Tx("2026-11-20", false, 900, "makan", ""),
            Tx("2026-11-04", false, 40, "parkir", ""), Tx("2026-12-02", false, 150, "makan", ""), Tx("2026-12-05", false, 30, "kopi", ""),
        )
        assertEquals(
            listOf(Triple("makan", 150L, 100L), Triple("parkir", 0L, 40L), Triple("kopi", 30L, 0L)),
            bandingBulanLalu(txs, YearMonth.of(2026, 12), hari),
        )
        assertEquals(1000L, bandingBulanLalu(txs, YearMonth.of(2026, 12), LocalDate.parse("2027-01-15")).first { it.first == "makan" }.third)
        assertEquals(50L, persenUbah(150, 100))
        assertNull(persenUbah(30, 0))
    }

    @Test
    fun penyesuaianUtangBackup() {
        val hari = LocalDate.parse("2026-12-09")
        val gaji = Tx("2026-12-01", true, 1000, "gaji", "", "GoPay")
        // saldo GoPay di aplikasi 1000, sebenarnya 1250 -> penyesuaian masuk 250, bukan pemasukan
        val sesuai = penyesuaian("GoPay", 1000, 1250, hari)!!
        assertEquals(Tx("2026-12-09", true, 250, KATEGORI_PENYESUAIAN, "Disesuaikan ke Rp1.250", "GoPay"), sesuai)
        assertNull(penyesuaian("GoPay", 1000, 1000, hari))
        assertEquals(false, penyesuaian("GoPay", 1000, 0, hari)!!.masuk)
        assertEquals(0L, parseSaldo("0"))

        val pinjamkan = buatUtang("2026-12-02", AksiUtang.Meminjamkan, 200, "Budi", "GoPay", "")
        val cicil = buatUtang("2026-12-05", AksiUtang.TerimaPelunasan, 50, "Budi", "GoPay", "")
        val pinjam = buatUtang("2026-12-03", AksiUtang.Meminjam, 1000, "Kantor", "BCA", "")
        val txs = listOf(gaji, sesuai, pinjamkan, cicil, pinjam)
        // statistik tidak berubah oleh utang & penyesuaian
        assertEquals(1000L to 0L, total(txs))
        assertEquals(emptyList<Pair<String, Long>>(), perKategori(txs))
        assertEquals(listOf(Kategori("gaji", Kelompok.Pemasukan)), lengkapiKategori(emptyList(), txs))
        // tapi saldo dompet berubah
        assertEquals(mapOf("GoPay" to 1000L + 250 - 200 + 50, "BCA" to 1000L), saldoPerDompet(txs))
        assertEquals(mapOf("Budi" to 150L, "Kantor" to -1000L), saldoUtang(txs))
        // simpan-baca bolak-balik (kolom pihak) + transfer tetap benar
        val semua = txs + buatTransfer("2026-12-06", 5, "BCA", "GoPay", "")
        assertEquals(semua, parseTsv(keTsv(semua), "x"))

        val nama = (1..9).map { namaBackupOtomatis(LocalDate.of(2026, 12, it)) } + "keuangan-backup-2026-12-01.tsv"
        assertEquals(listOf(namaBackupOtomatis(LocalDate.of(2026, 12, 1)), namaBackupOtomatis(LocalDate.of(2026, 12, 2))), backupUsang(nama))
    }

    @Test
    fun targetTabungan() {
        val hari = LocalDate.parse("2026-12-09")
        val setor = { tgl: String, n: Long -> Tx(tgl, false, n, "Dana Darurat", "", "BCA") }
        val txs = listOf(setor("2026-08-01", 1_000_000), setor("2026-10-01", 600_000), setor("2026-11-15", 300_000))
        val tk = Target("Darurat", 10_000_000, "Dana Darurat", SumberTarget.Kategori, "2027-05-31")
        assertEquals(1_900_000L, terkumpul(tk, txs, emptyMap()))
        // 90 hari terakhir (sejak 10 Sep): 900rb / 3 bulan
        assertEquals(300_000L, setoranPerBulan(tk, txs, emptyMap(), hari))
        // sisa 8,1jt, Des 2026..Mei 2027 = 6 bulan -> 1,35jt/bulan
        assertEquals(1_350_000L, perluPerBulan(8_100_000, LocalDate.parse("2027-05-31"), hari))
        assertEquals(YearMonth.of(2029, 3), perkiraanTercapai(8_100_000, 300_000, hari))
        assertNull(perkiraanTercapai(8_100_000, 0, hari))

        // sumber dompet: saldo awal + masuk; tidak pernah negatif
        val td = Target("Laptop", 5_000_000, "SeaBank", SumberTarget.Dompet)
        assertEquals(2_500_000L, terkumpul(td, listOf(Tx("2026-12-01", true, 500_000, "Gaji", "", "SeaBank")), mapOf("SeaBank" to 2_000_000L)))
        assertEquals(0L, terkumpul(td, listOf(Tx("2026-12-01", false, 1, "x", "", "SeaBank")), emptyMap()))

        assertEquals(listOf(tk, td), parseTarget(keTarget(listOf(tk, td)), "x"))
        val cad = Cadangan(emptyList(), target = listOf(tk, td))
        assertEquals(cad, parseCadangan(keCadangan(cad), "x"))
        assertEquals(listOf(td, tk.copy(jumlah = 1)), gabungCadangan(cad, Cadangan(emptyList(), target = listOf(tk.copy(jumlah = 1)))).target)
    }

    @Test
    fun fileDanImpor() {
        val f = File.createTempFile("keuangan", ".tsv")
        simpan(f, listOf(a, b))
        assertEquals(listOf(a, b.copy(catatan = "nasi padang")), muat(f))
        // file dari CLI (CRLF, catatan kosong tanpa kolom) harus terbaca
        assertEquals(listOf(a.copy(catatan = "")), parseTsv("2026-12-09\tmasuk\t100\tgaji\r\n", "x"))
        assertThrows(IllegalArgumentException::class.java) { parseTsv("2026-13-40\tmasuk\t100\tgaji", "x") }
        assertThrows(IllegalArgumentException::class.java) { parseTsv("2026-12-09\tkeluar\t-5\tmakan", "x") }

        val g = File.createTempFile("anggaran", ".tsv")
        simpanPeta(g, mapOf("makan" to 500_000L))
        assertEquals(mapOf("makan" to 500_000L), muatPeta(g))
        f.delete(); g.delete()
    }

    @Test
    fun rupiahNegatif() {
        assertEquals("−Rp590.000", rupiah(-590_000))
        assertEquals("Rp1.250.000", rupiah(1_250_000))
        assertEquals("Rp0", rupiah(0))
    }

    @Test
    fun cariKategori() {
        val saran = listOf("Belanja Dapur", "Makan di Luar", "Langganan Digital", "Transportasi")
        assertEquals(saran, cariKategori(saran, " "))
        assertEquals(listOf("Langganan Digital", "Belanja Dapur"), cariKategori(saran, "lan"))
        assertEquals(listOf("Makan di Luar"), cariKategori(saran, "MAKAN"))
        assertEquals(emptyList<String>(), cariKategori(saran, "makan di luar")) // sudah persis, tidak perlu chip
        assertEquals("Makan di Luar", kategoriAda(saran, " makan di luar "))
        assertNull(kategoriAda(saran, "Kopi"))
    }

    @Test
    fun versi() {
        assertTrue(lebihBaru("v0.10.0", "0.9.1"))
        assertTrue(lebihBaru("0.2", "0.1.9"))
        assertFalse(lebihBaru("0.1.0", "0.1.0"))
        assertFalse(lebihBaru("0.1.0", "0.2.0"))
        assertFalse(lebihBaru("0.3.0-beta", "0.2.0"))
    }

    @Test
    fun bahasaInggris() {
        Bahasa.atur("en")
        try {
            assertEquals("Save", t("Simpan", "Save"))
            assertEquals("1.5M", rpSingkat(1_500_000))
            assertEquals("250k", rpSingkat(250_000))
            assertEquals("Cash", namaDompet(TUNAI))
            assertEquals("Borrowed", namaKategori(AksiUtang.Meminjam.label))
            assertEquals("Makan", namaKategori("Makan")) // kategori pengguna tidak diterjemahkan
            assertEquals("Meminjam", buatUtang("2026-12-01", AksiUtang.Meminjam, 5, "A", TUNAI, "").kategori) // yang disimpan tetap kunci Indonesia
            assertEquals(KATEGORI_DEFAULT_EN, kategoriBawaan())
            assertEquals(KATEGORI_DEFAULT_EN.size, KATEGORI_DEFAULT_EN.map { it.masuk to it.nama }.toSet().size)
            assertEquals(KATEGORI_BIAYA_EN, kategoriBiaya(KATEGORI_DEFAULT_EN.map { it.nama }))
            assertEquals(KATEGORI_BIAYA, kategoriBiaya(KATEGORI_DEFAULT.map { it.nama }))
        } finally {
            Bahasa.atur("id")
        }
        assertEquals("Tunai", namaDompet(TUNAI))
    }
}
