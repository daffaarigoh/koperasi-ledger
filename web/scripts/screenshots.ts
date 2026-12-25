import { chromium } from "@playwright/test";

/** Takes the pictures for the README from a app started with sample data:
 * SAMPLE_PASSWORD=... node scripts/screenshots.ts */
const base = process.env.BASE_URL ?? "http://127.0.0.1:8090";
const browser = await chromium.launch({ channel: process.env.BROWSER_CHANNEL });

async function shoot(user: string, size: { width: number; height: number }, shots: [path: string, name: string][]) {
  const page = await browser.newPage({ viewport: size, locale: "id-ID", timezoneId: "Asia/Jakarta" });
  await page.goto(`${base}/masuk`);
  await page.getByLabel("Email").fill(`${user}@example.com`);
  await page.getByLabel("Kata sandi", { exact: true }).fill(process.env.SAMPLE_PASSWORD ?? "");
  await page.getByRole("button", { name: "Masuk", exact: true }).click();
  await page.getByRole("navigation", { name: "Utama" }).waitFor();
  for (const [path, name] of shots) {
    await page.goto(base + path);
    await page.locator(".ledger tbody tr, main .sheet li").first().waitFor();
    await page.evaluate(() => document.fonts.ready);
    // Lets the digits, the rows, and the stamps come to rest.
    await page.waitForTimeout(1800);
    await page.screenshot({ path: `../docs/images/${name}.png` });
  }
  await page.close();
}

const wide = { width: 1600, height: 900 };
const phone = { width: 375, height: 812 };
const loan = process.env.LOAN ?? "1";
await shoot("manajer", wide, [[`/pinjaman/${loan}`, "pinjaman"], ["/jurnal", "jurnal"], ["/neraca", "neraca"], ["/tunggakan", "tunggakan"], ["/audit", "audit"]]);
await shoot("petugas", wide, [["/pinjaman", "daftar-pinjaman"]]);
await shoot("anggota", wide, [["/buku", "buku"]]);
await shoot("anggota", phone, [["/buku", "ponsel-buku"], ["/ajukan", "ponsel-ajukan"]]);
await browser.close();
