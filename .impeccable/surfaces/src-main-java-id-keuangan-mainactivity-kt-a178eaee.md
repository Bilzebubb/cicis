---
version: 1
slug: "src-main-java-id-keuangan-mainactivity-kt-a178eaee"
primary_target: "android/app/src/main/java/id/keuangan/MainActivity.kt"
related_targets: ["android/app/src/main/java/id/keuangan/Layar.kt"]
---

# Aplikasi Android Cicis (semua layar)

Scope: seluruh shell aplikasi Android (Beranda, Transaksi, Statistik, Anggaran, form, dialog). Mode: Operate.
Audience/job: satu pengguna di Indonesia, mencatat transaksi beberapa detik setelah membayar dan meninjau bulan. Semua layar sama penting. Tidak ada struktur yang wajib dipertahankan selain fungsi.

## Direction contract

THESIS: Setiap dompet adalah satu jalur berwarna, setiap transaksi stasiun di jalurnya. Menolak kartu-kartu Material abu dengan avatar huruf yang dikirim semua aplikasi keuangan.

OWN-WORLD: Signage Commuter Line Jabodetabek. Header biru tua (#14213D) seperti papan peron, latar putih rambu #F4F4F1 (gelap: #0E1320), merah aksi #D7263D hanya untuk aksi utama dan penanda tab aktif. Warna jalur KRL (merah, biru, hijau, cokelat, pink, oranye, ungu, toska) sebagai warna dompet dan seri data. Barlow / Barlow Semi Condensed, angka tabular. Pengeluaran ditulis tinta netral, pemasukan hijau; merah hanya untuk peringatan.

STORY: Pengguna membuka aplikasi, langsung membaca saldo total dan jalur tiap dompet, melihat transaksi terbaru di jalurnya, lalu menekan Catat.

FIRST VIEWPORT: Top bar biru tua (bulan + panah + menu) menyatu dengan band saldo: label kecil "Saldo total", angka Semi Condensed besar, Masuk/Keluar di bawahnya. Di bawahnya bagian putih "Jalur dompet": satu baris per dompet bersaldo, garis berwarna sepanjang porsi saldo dengan titik stasiun di ujung, nominal di kanan. Lalu daftar transaksi dengan rel vertikal berwarna dompet dan titik stasiun berukuran nominal (skala tetap); transfer = rel dua warna. FAB merah "Catat" kanan bawah, navigasi bawah 4 tab.

FORM: Peta Jalur KRL, kandidat 6 dari daftar urut. seed:3e0e8308a27e90ef. Signature move: rel dompet + titik stasiun berskala nominal di setiap baris transaksi.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
