# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

`keuangan` is a tiny personal-finance CLI in Rust (edition 2024), with **no external dependencies**. All code is in `src/main.rs`. Identifiers, messages and output are in Indonesian. Keep it that way. The Android app keeps Indonesian identifiers but its UI text is bilingual (see below). `README.md` is in English.

## Commands

```sh
cargo build
cargo run -- keluar 25.000 makan nasi padang   # add expense
cargo run -- masuk 5000000 gaji                 # add income
cargo run -- daftar | saldo | ringkasan         # list / balance / spending per category
cargo test                                      # all tests (one test fn: `cek`)
cargo test cek                                  # run a single test by name
cargo clippy
```

## Architecture

- **Storage:** `keuangan.tsv` in the *current working directory*, append-only, one transaction per line: `tanggal\tjenis\tjumlah\tkategori\tcatatan`. `jenis` is `masuk` or `keluar`. `jumlah` is a positive integer rupiah (no decimals); sign comes from `jenis`.
- **Write path:** `run()` builds a `Tx` and appends a line. Free text goes through `bersih()` to strip tab/newline, since those would corrupt the TSV.
- **Read path:** `muat()` parses the whole file. Any malformed line is a hard error that names the line number, not a silent skip. A missing file means an empty list.
- **Formatting:** `parse_jumlah` accepts `25000`, `25.000` and `25_000`. `rp()` formats with `.` thousand separators.
- **Dates:** `hari_ini()` computes the date with no crate, using Hinnant's `civil()` algorithm. It is **UTC, not WIB** (known shortcut, marked with a `shortcut:` comment).

If you change the TSV column layout, existing user data files break: `muat()` and the `writeln!` in `run()` must stay in sync.

## Android app (`android/`)

Kotlin + Jetpack Compose, single activity, no ViewModel/DB. Run from `android/`:

```sh
./gradlew testDebugUnitTest      # unit test (KeuanganTest)
./gradlew assembleDebug          # APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # install on the connected device (adb)
```

- `Keuangan.kt` is pure logic (TSV parse/write, totals, per-month/trend, budgets, import merge), unit-tested in `KeuanganTest`. Its format helpers mirror `src/main.rs`. The UI files hold no logic: `MainActivity.kt` (state, file I/O, SAF export/import, tabs), `Layar.kt` (the 4 screens), `Form.kt` (dialogs), `Grafik.kt` (Canvas charts, colors).
- Languages: every UI string is written in pairs in code as `t("Indonesia", "English")` (`Bahasa.kt`), not in `strings.xml`. `Bahasa.inggris` is Compose state, so switching language (Pengaturan → Bahasa, `Prefs.bahasa`: `""` follows the phone, `"id"`, `"en"`) redraws without a restart. Anything outside the UI that shows text calls `Bahasa.atur` first (the worker does). Stored data is never translated: category names, wallet names and TSV values stay as typed. System labels kept as data (`AksiUtang.label`, `Penyesuaian saldo`, `Tunai`) are translated only on display through `namaKategori`/`namaDompet`/`AksiUtang.tampil`. A new user gets `KATEGORI_DEFAULT_EN` (written to `kategori.tsv` on first start) if the app starts in English with no data. Only the launcher shortcuts and the widget use `res/values` (English) and `res/values-in` (Indonesian). The download site holds Indonesian in the HTML and English in `data-en` attributes, swapped by a small script.
- Theme: `Prefs.tema` (`""` follows the phone, `"terang"`, `"gelap"`) is mirrored in the Compose state `Tampilan.tema` (`Grafik.kt`). Use `temaGelap()`, never `isSystemInDarkTheme()` directly; `Tema` also sets the status/navigation bar icon colors to match.
- State lives in `MainActivity` (`txs`, `anggaran`). Every change goes through `ubahTx`/`ubahAnggaran`, which write to disk first and update state only on success. Transactions are identified by their **index in `txs`** (file order), not an id.
- Wallets: an optional 6th TSV column `dompet` (missing = `Tunai`). Transfers use `jenis` = `transfer` plus a 7th column `ke` (destination). `total`/`perKategori`/`pengeluaran` ignore transfers; only `saldoPerDompet` moves money between wallets. An optional transfer fee is saved as a separate `keluar` row with category `Biaya admin`. Opening balances are in `filesDir/saldo_awal.tsv`, counted in wallet balances but not as income. The catalog of e-wallets and banks is `SEMUA_DOMPET` in `Keuangan.kt`. Enabled wallets live in SharedPreferences (`Prefs` in `Pengaturan.kt`); a disabled wallet that still has a balance stays visible (`dompetTampil`). The CLI accepts `transfer` rows, and also treats debts (8th column `pihak`) and `Penyesuaian saldo` as neutral, like the app (shown as `~`, left out of its totals); it ignores the wallet and destination columns.
- App lock: the PIN is stored as a PBKDF2 hash with a salt in `Prefs`. It locks on start and after more than 30 s in the background (`onStart`/`onStop`). Every 5 wrong tries adds a growing wait, and biometric uses `BiometricPrompt` (that's why the activity is a `FragmentActivity`). While a PIN is set, `FLAG_SECURE` is on, so `adb screencap` returns a black screen.
- Categories: `filesDir/kategori.tsv` (`Kelompok\tnama`); if the file is missing, `KATEGORI_DEFAULT` is used. Expense categories belong to a 50/30/20 group (`Kelompok`: Kebutuhan, Keinginan, Tabungan). Unknown categories count as Keinginan. A category typed in the form is auto-added by `lengkapiKategori` in `ubahTx`. Because of that, a category still used by a transaction can't be deleted, or it would come back. Renaming goes through `gantiKategori`, which also renames it in transactions and budgets. The UI is in `Kategori.kt`.
- Recurring transactions: `filesDir/berulang.tsv` (`Frekuensi\tterbit[/kali]\t<tx line>`, where the tx date is the start date). `kali` > 0 makes it an installment: it stops after that many occurrences and `terbitkan` drops it once paid off. `jadwalSisaBulan` feeds the end-of-month balance forecast on Beranda. `terbitkan` adds every due occurrence, missed ones included. Dates are computed from the start date (`tanggalKe(n)`), so a schedule on the 31st doesn't drift. Edits go through `ubahJadwal` and only affect the next occurrence onward: the anchor is kept when frequency and date are unchanged, otherwise the schedule restarts. The edit UI reuses `FormTransaksi` with `jadwal != null`. They are recorded only in `MainActivity.jalankanBerulang` (`onStart`), and backups include them as `@berulang` lines.
- Notifications: `PengingatWorker` (WorkManager, `Pengingat.kt`) runs once a day at the reminder time and **only reads** data files, so it never races with the open app. `jadwalkanPengingat` re-enqueues it (`CANCEL_AND_REENQUEUE`) on app start and on settings changes. To force a run: `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler id.keuangan 0`.
- "Neutral" transactions (`Tx.netral`): transfers, debts (an 8th column `pihak`, with `AksiUtang` labels as the category) and balance adjustments (category `Penyesuaian saldo`). They change wallet balances but are left out of `total`, `perKategori`, `pengeluaran`, category suggestions and `lengkapiKategori`. Debt balance per person is `saldoUtang` (positive means they owe you). Editing a debt transaction keeps its `pihak` (handled in App `onSimpan`). UI: `Utang.kt`, and `DialogSesuaikan` in `Layar.kt`, which opens when you tap a wallet on the home screen.
- Auto backup (`Backup.kt`): a folder chosen with `OpenDocumentTree` (persistable permission, URI kept in `Prefs.backupUri`). The daily worker writes `keuangan-otomatis-YYYY-MM-DD.tsv` and keeps the 7 newest (`backupUsang`); manual exports are never deleted.
- Quick entry: intent actions `id.keuangan.CATAT_KELUAR/MASUK/TRANSFER` come from static shortcuts (`res/xml/shortcuts.xml`), the widget `WidgetCatat` (`res/layout/widget_catat.xml`) and the daily reminder notification. `jenisDariAksi` sets `bukaForm`, and App opens the form through a `LaunchedEffect`. Test with `adb shell am start -a id.keuangan.CATAT_MASUK -n id.keuangan/.MainActivity`.
- Savings goals: `filesDir/target.tsv` (`nama\tjumlah\tjenis\tsumber\ttenggat`). Progress (`terkumpul`) is either a wallet balance (`SumberTarget.Dompet`) or the total spent in a category (`SumberTarget.Kategori`). `setoranPerBulan` averages the last 90 days. `perluPerBulan` counts the current month toward the deadline. Backups include them as `@target` lines, and on import a goal from the file with the same name replaces the existing one. UI: `Target.kt`, the section at the bottom of `LayarAnggaran`, and up to 3 cards on the home screen.
- Deleting a transaction asks for no confirmation. Instead, the App `Scaffold` shows an "Urungkan" snackbar that puts the transaction back at its old index (using `rememberUpdatedState` so it doesn't restore a stale list). Stopping a recurring schedule still asks for confirmation. Searching the Transaksi tab with a query covers all months.
- Month comparison (`bandingBulanLalu`, Statistik): the current month is compared with days 1..today of the previous month, not the whole month.
- Budgets: `filesDir/anggaran.tsv` (`kategori\tjumlah`, read and written with `muatPeta`/`simpanPeta`), a monthly limit per expense category.
- Import uses `parseTsv` (validates date, type, amount > 0). It accepts CLI files and rejects the whole file on any bad line; duplicates are counted per occurrence (`gabung`): identical rows already present are skipped, but legit twins inside the file (two identical coffees on one day) are kept, and re-importing the same file adds nothing.
- Data: `filesDir/keuangan.tsv`, a superset of the CLI line format. Export is a full backup (`keCadangan`/`parseCadangan`): transaction lines plus `@anggaran`, `@saldo`, `@dompet` and `@kategori` lines (and a `#` header). Import merges with `gabungCadangan` and also accepts plain TSV or CLI files. The CLI skips `@`/`#` lines. Unlike the CLI, the app rewrites the whole file (temp file + atomic move) because it supports deleting. A file that fails to parse is renamed to `keuangan.tsv.rusak-<ts>`, never overwritten.
- Versions are pinned on purpose: AGP 9.3.1 / Gradle 9.7.1 (cached locally), compileSdk 36, Compose BOM 2025.08.00. Newer Compose/AndroidX needs compileSdk 37.1, which isn't installed.
- Updates and support (`Pembaruan.kt`): on start, at most once a day (`Prefs.cekVersi`), the app GETs `https://cicis.pages.dev/api/latest` and compares with `lebihBaru`. If a newer version exists, a snackbar "Unduh" opens `/download/android` in the browser. Pengaturan → Tentang has a manual check and the Saweria link. This is the only network use (`INTERNET` permission); financial data is never sent.
- Release: `sh scripts/rilis.sh "catatan"` builds a release APK signed with the key from `android/keystore.properties` (gitignored; the keystore is `~/.android/cicis-rilis.jks`, **back it up**: without it, updates can't be installed over existing installs) and creates GitHub release `v<versionName>` with `Cicis_<v>_android.apk`. Bump `versionCode`/`versionName` first.
- Download site (`site/`, Cloudflare Pages project `cicis`, https://cicis.pages.dev, direct upload, not Git-connected): after changing `site/`, deploy from `site/` with `npx wrangler pages deploy public --project-name cicis --branch main`. New APK releases need no redeploy. `functions/api/latest.js` reads the latest tag from the `github.com/.../releases/latest` redirect, and `functions/download/[platform].js` streams the APK so visitors never see the GitHub URL.
