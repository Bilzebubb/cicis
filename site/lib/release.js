// Rilis terbaru dibaca dari redirect github.com/.../releases/latest (bukan API, jadi tanpa batas permintaan).
// Alamat GitHub hanya dipakai di server ini; pengunjung dan aplikasi hanya melihat alamat situs.
const REPO = "Bilzebubb/cicis";

export async function latestVersion() {
  const response = await fetch(`https://github.com/${REPO}/releases/latest`, { redirect: "manual" });
  const tag = (response.headers.get("Location") ?? "").match(/\/releases\/tag\/v?([^/?#]+)$/)?.[1];
  if (!tag) throw new Error(`rilis terbaru tidak ditemukan (${response.status})`);
  return { version: decodeURIComponent(tag) };
}

export const FILES = {
  android: { name: (v) => `Cicis_${v}_android.apk`, type: "application/vnd.android.package-archive" },
};

export const assetUrl = (version, name) => `https://github.com/${REPO}/releases/download/v${version}/${name}`;
