import { FILES, assetUrl, latestVersion } from "../../lib/release.js";

// /download/<platform>: alirkan file rilis terbaru dari situs ini, supaya pengunjung tidak melihat alamat asalnya.
export async function onRequestGet({ params }) {
  const file = FILES[params.platform];
  if (!file) return new Response("Platform tidak dikenal.", { status: 404 });
  try {
    const { version } = await latestVersion();
    const name = file.name(version);
    // File rilis tidak pernah berubah untuk versi yang sama: simpan di cache Cloudflare.
    const upstream = await fetch(assetUrl(version, name), { cf: { cacheTtl: 86400, cacheEverything: true } });
    if (!upstream.ok || !upstream.body) throw new Error(`asset ${upstream.status}`);
    const headers = new Headers({
      "Content-Type": file.type,
      "Content-Disposition": `attachment; filename="${name}"`,
      // alamat ini berarti "versi terbaru": browser tidak boleh menyimpannya, nanti rilis baru tetap memberi file lama
      "Cache-Control": "no-store",
    });
    const length = upstream.headers.get("Content-Length");
    if (length) headers.set("Content-Length", length);
    return new Response(upstream.body, { headers });
  } catch {
    return new Response("File belum bisa diunduh. Coba lagi beberapa saat lagi.", {
      status: 502,
      headers: { "Content-Type": "text/plain; charset=utf-8" },
    });
  }
}
