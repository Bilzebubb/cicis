import { latestVersion } from "../../lib/release.js";

// Versi terbaru: dipakai halaman dan cek pembaruan di aplikasi ({ version: "0.2.0" }).
export async function onRequestGet() {
  try {
    return Response.json(await latestVersion(), { headers: { "Cache-Control": "no-cache" } });
  } catch {
    return Response.json({ version: null }, { status: 502 });
  }
}
