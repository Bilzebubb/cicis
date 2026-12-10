use std::collections::BTreeMap;
use std::fs::{self, OpenOptions};
use std::io::Write;
use std::time::{SystemTime, UNIX_EPOCH};

const FILE: &str = "keuangan.tsv";

struct Tx {
    tanggal: String,
    jenis: String, // "masuk", "keluar", atau "transfer" (dari app Android: pindah dompet, saldo total tetap)
    jumlah: i64,   // rupiah, tanpa desimal
    kategori: String,
    catatan: String,
}

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    if let Err(e) = run(&args) {
        eprintln!("Error: {e}");
        std::process::exit(1);
    }
}

fn run(args: &[String]) -> Result<(), String> {
    match args.first().map(String::as_str) {
        Some(j @ ("masuk" | "keluar")) if args.len() >= 3 => {
            let jumlah = parse_jumlah(&args[1])?;
            let tx = Tx {
                tanggal: hari_ini(),
                jenis: j.into(),
                jumlah,
                kategori: bersih(&args[2]),
                catatan: bersih(&args[3..].join(" ")),
            };
            let mut f = OpenOptions::new().create(true).append(true).open(FILE).map_err(|e| e.to_string())?;
            writeln!(f, "{}\t{}\t{}\t{}\t{}", tx.tanggal, tx.jenis, tx.jumlah, tx.kategori, tx.catatan)
                .map_err(|e| e.to_string())?;
            println!("Tersimpan: {} Rp{} ({})", tx.jenis, rp(tx.jumlah), tx.kategori);
        }
        Some("daftar") => {
            for (i, t) in muat()?.iter().enumerate() {
                let tanda = match t.jenis.as_str() { "masuk" => '+', "keluar" => '-', _ => '~' };
                println!("{:>3}. {} {}Rp{:>12}  {:<12} {}", i + 1, t.tanggal, tanda, rp(t.jumlah), t.kategori, t.catatan);
            }
        }
        Some("saldo") => {
            let (masuk, keluar) = total(&muat()?);
            println!("Pemasukan  : Rp{}\nPengeluaran: Rp{}\nSaldo      : Rp{}", rp(masuk), rp(keluar), rp(masuk - keluar));
        }
        Some("ringkasan") => {
            let mut per: BTreeMap<String, i64> = BTreeMap::new();
            for t in muat()?.iter().filter(|t| t.jenis == "keluar") {
                *per.entry(t.kategori.clone()).or_default() += t.jumlah;
            }
            println!("Pengeluaran per kategori:");
            for (k, v) in per {
                println!("  {:<15} Rp{:>12}", k, rp(v));
            }
        }
        _ => println!(
            "Pemakaian:\n  keuangan masuk  <jumlah> <kategori> [catatan]\n  keuangan keluar <jumlah> <kategori> [catatan]\n  keuangan daftar\n  keuangan saldo\n  keuangan ringkasan\n\nContoh: keuangan keluar 25.000 makan nasi padang"
        ),
    }
    Ok(())
}

fn muat() -> Result<Vec<Tx>, String> {
    muat_dari(std::path::Path::new(FILE))
}

fn muat_dari(path: &std::path::Path) -> Result<Vec<Tx>, String> {
    let isi = match fs::read_to_string(path) {
        Ok(s) => s,
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(vec![]),
        Err(e) => return Err(e.to_string()),
    };
    isi.lines()
        .enumerate()
        // baris '@' (anggaran, saldo awal, dll.) dan '#' dari backup app Android dilewati
        .filter(|(_, l)| !l.trim().is_empty() && !l.starts_with('@') && !l.starts_with('#'))
        .map(|(i, l)| {
            let c: Vec<&str> = l.splitn(8, '\t').collect(); // kolom dompet & tujuan transfer (dari app Android) diabaikan
            let rusak = || format!("{FILE} baris {} rusak", i + 1);
            if c.len() < 4 || !matches!(c[1], "masuk" | "keluar" | "transfer") {
                return Err(rusak());
            }
            // utang (kolom ke-8 `pihak`) & penyesuaian saldo = netral seperti di app: bukan pemasukan/pengeluaran
            let netral = c.get(7).is_some_and(|p| !p.trim().is_empty()) || c[3] == "Penyesuaian saldo";
            Ok(Tx {
                tanggal: c[0].into(),
                jenis: if netral { "transfer".into() } else { c[1].into() },
                jumlah: c[2].parse().map_err(|_| rusak())?,
                kategori: c[3].into(),
                catatan: c.get(4).unwrap_or(&"").to_string(),
            })
        })
        .collect()
}

fn total(txs: &[Tx]) -> (i64, i64) {
    txs.iter().fold((0, 0), |(m, k), t| match t.jenis.as_str() {
        "masuk" => (m + t.jumlah, k),
        "keluar" => (m, k + t.jumlah),
        _ => (m, k), // transfer
    })
}

/// Terima "25000", "25.000", "25_000". Harus > 0.
fn parse_jumlah(s: &str) -> Result<i64, String> {
    let n: i64 = s.replace(['.', '_'], "").parse().map_err(|_| format!("jumlah tidak valid: {s}"))?;
    if n <= 0 {
        return Err("jumlah harus lebih dari 0".into());
    }
    Ok(n)
}

/// Tab/newline akan merusak format file.
fn bersih(s: &str) -> String {
    s.replace(['\t', '\n', '\r'], " ")
}

/// 1500000 -> "1.500.000"
fn rp(n: i64) -> String {
    let s = n.unsigned_abs().to_string();
    let mut out = String::new();
    for (i, ch) in s.chars().enumerate() {
        if i > 0 && (s.len() - i) % 3 == 0 {
            out.push('.');
        }
        out.push(ch);
    }
    if n < 0 { format!("-{out}") } else { out }
}

// shortcut: tanggal UTC, bukan zona waktu lokal; pakai crate chrono kalau perlu WIB tepat.
fn hari_ini() -> String {
    let hari = (SystemTime::now().duration_since(UNIX_EPOCH).unwrap().as_secs() / 86400) as i64;
    let (y, m, d) = civil(hari);
    format!("{y:04}-{m:02}-{d:02}")
}

// Algoritma days-from-civil Howard Hinnant (kebalikannya).
fn civil(z: i64) -> (i64, u32, u32) {
    let z = z + 719468;
    let era = z.div_euclid(146097);
    let doe = z.rem_euclid(146097);
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = (doy - (153 * mp + 2) / 5 + 1) as u32;
    let m = if mp < 10 { mp + 3 } else { mp - 9 } as u32;
    let y = yoe + era * 400 + if m <= 2 { 1 } else { 0 };
    (y, m, d)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cek() {
        assert_eq!(parse_jumlah("25.000"), Ok(25000));
        assert!(parse_jumlah("-5").is_err());
        assert!(parse_jumlah("abc").is_err());
        assert_eq!(rp(1500000), "1.500.000");
        assert_eq!(rp(-999), "-999");
        assert_eq!(civil(0), (1970, 1, 1));
        assert_eq!(civil(20796), (2026, 12, 9));
        let t = |j: &str, n| Tx { tanggal: "".into(), jenis: j.into(), jumlah: n, kategori: "".into(), catatan: "".into() };
        assert_eq!(total(&[t("masuk", 100), t("keluar", 30), t("transfer", 50)]), (100, 30));
        let f = std::env::temp_dir().join("keuangan-cek.tsv");
        fs::write(&f, "2026-12-09\tmasuk\t10000\tMeminjam\t\tTunai\t\tBudi\n2026-12-09\tkeluar\t500\tPenyesuaian saldo\t\tTunai\n2026-12-09\tkeluar\t30\tmakan\n").unwrap();
        assert_eq!(total(&muat_dari(&f).unwrap()), (0, 30));
    }
}
