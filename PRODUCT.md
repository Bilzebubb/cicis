# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

For now a single user: the developer, tracking their own daily finances in Indonesia. A public release (likely Play Store, Indonesian users) is a possible later step, so new work should not assume the user knows the code or the TSV format.

## Product Purpose

Cicis records daily income, expenses and transfers across cash, e-wallets and bank accounts, and shows where the money goes: balance per wallet, monthly totals, spending per category, budgets, savings goals, debts and recurring bills/installments. Success means logging a transaction takes seconds and the balances match reality.

## Positioning

- **Offline, data you own:** no account, no server. Data lives in plain TSV files readable by the companion Rust CLI, with full-backup export/import and automatic backups to a folder the user chooses.
- **Built for Indonesia:** local e-wallets and banks (GoPay, OVO, DANA, ShopeePay, BCA, SeaBank, Bank Jago, ...), whole-rupiah amounts with `.` thousand separators, Indonesian language throughout, and the 50/30/20 rule.
- **Fast to log:** home-screen widget, static shortcuts and a daily reminder notification open the entry form directly.
- **Free, no ads:** no monetization, subscriptions or ads.

## Operating Context

Used on the user's own Android phone, mostly for quick entries right after spending, plus occasional reviews of the month (Statistik, Anggaran). The CLI (`src/main.rs`) reads and writes the same line format from a terminal.

## Capabilities and Constraints

- Tabs: Beranda, Transaksi, Statistik, Anggaran; plus Utang, Pengaturan, Kategori and recurring schedules.
- Kotlin + Jetpack Compose (Material 3), single activity, no ViewModel/DB. Versions are pinned (compileSdk 36, Compose BOM 2025.08.00); newer AndroidX is not available.
- All UI copy, identifiers and messages are in Indonesian.
- App lock with PIN/biometric; `FLAG_SECURE` is on while a PIN is set.
- Delete is undone via snackbar rather than confirmed; stopping a recurring schedule is confirmed.
- TSV line format must stay compatible with the CLI and with existing user files.

## Brand Commitments

- Name: **Cicis**.
- Language: Indonesian, plain and friendly-practical (e.g. "Urungkan", "Lihat semua").

## Evidence on Hand

No users, testimonials, store listing, screenshots set or logo assets yet. Do not invent user counts, ratings or reviews.

## Product Principles

1. Logging comes first: any change that adds steps to recording a transaction needs a strong reason.
2. The user's data is theirs: offline by default, readable files, no lock-in, never silently destroy data.
3. Numbers must be trustworthy: balances, signs and colors for income/expense stay unambiguous.
4. Local by default: Indonesian language, rupiah conventions and local financial services, not translated generic finance.
5. Ready to go public: avoid assumptions that only work for the developer.

## Accessibility & Inclusion

No product-specific requirement beyond standard Android practice: sufficient contrast in light and dark themes, 48dp touch targets, respect system font scaling.
