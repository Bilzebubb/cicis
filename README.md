# Cicis

Cicis is a free personal finance app for Android. You record income, expenses, and transfers, and it tracks the balance of every wallet: cash, e-wallets, and bank accounts. It has no ads and no account, and your data stays on your phone.

The app is available in English and Indonesian.

**Download:** [cicis.pages.dev](https://cicis.pages.dev) (Android 8.0 or newer)

<p>
  <img src="site/public/assets/shot-beranda.png" alt="Home screen: total balance, wallet lines, and recent transactions" width="240" />
  <img src="site/public/assets/shot-statistik.png" alt="Stats: spending by category and by month" width="240" />
  <img src="site/public/assets/shot-form.png" alt="Transaction form: amount, category, wallet, and note" width="240" />
</p>

## Features

- **Every wallet in one place.** Cash, e-wallets (GoPay, OVO, DANA, ShopeePay, and more), and bank accounts. Transfers between wallets can include an admin fee.
- **Quick entry.** A home screen widget, app icon shortcuts, and a daily reminder that opens the form directly.
- **50/30/20 budgets.** Set a monthly limit per category. Categories are grouped into needs, wants, and savings.
- **Recurring transactions and installments.** These are recorded on their due dates, and the home screen shows a month-end balance estimate.
- **Debts, loans, and savings goals.** See who owes whom and how close you are to each goal.
- **Stats.** Spending and income by category, a month-to-month comparison, and a 6-month trend.
- **Privacy.** A PIN or fingerprint lock, and automatic daily backups to a folder you choose. You can export and import a backup file at any time.

## Privacy

Cicis never sends your financial data anywhere. It connects to the internet for one thing only: once a day it checks for a newer version at `https://cicis.pages.dev/api/latest`.

## Repository layout

| Path | What it is |
|---|---|
| `android/` | The Android app (Kotlin, Jetpack Compose) |
| `src/main.rs` | A small command-line version in Rust, with no dependencies. It reads the same data format. |
| `site/` | The download site (Cloudflare Pages) |
| `scripts/rilis.sh` | Release script: builds a signed APK and publishes a GitHub release |

The source code, identifiers, and the CLI are in Indonesian. The Android app has English and Indonesian text.

## Building

### Android app

Requirements: JDK 17+ and the Android SDK with compileSdk 36. Run these from `android/`:

```sh
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # APK in app/build/outputs/apk/debug/
./gradlew installDebug        # install on a connected device
```

### CLI

```sh
cargo run -- keluar 25.000 makan nasi padang   # add an expense
cargo run -- masuk 5000000 gaji                 # add income
cargo run -- daftar | saldo | ringkasan         # list / balance / spending per category
cargo test
```

The CLI stores data in `keuangan.tsv` in the current directory.

## Data format

Transactions are plain tab-separated text, one per line:

```
date	type	amount	category	note	[wallet	[to_wallet	[person]]]
2026-12-08	keluar	162940	Makan di Luar	ramen	Bank Jago
```

`type` is `masuk` (income), `keluar` (expense), or `transfer`. Amounts are whole rupiah. A backup file contains the same lines plus `@`-prefixed lines for budgets, opening balances, wallets, categories, recurring transactions, and goals.

## Support

Cicis is free. If it helps you, you can support it on [Saweria](https://saweria.co/Bilzebub).
