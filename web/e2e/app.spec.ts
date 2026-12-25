import { expect, test, type Browser, type Page } from "@playwright/test";

/** The server must have been started on an empty database with the same SAMPLE_PASSWORD. */
const password = process.env.SAMPLE_PASSWORD ?? "";

async function signIn(page: Page, name: string) {
  await page.goto("/masuk");
  await page.getByLabel("Email").fill(`${name}@example.com`);
  await page.getByLabel("Kata sandi", { exact: true }).fill(password);
  await page.getByRole("button", { name: "Masuk", exact: true }).click();
  await expect(page.getByRole("navigation", { name: "Utama" })).toBeVisible();
}

/** Every person gets their own browser session. */
async function as(browser: Browser, name: string, options: object) {
  const page = await (await browser.newContext(options)).newPage();
  await signIn(page, name);
  return page;
}

async function fits(page: Page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)).toBeLessThanOrEqual(0);
}

test("a loan goes from request to paid off, with a different person at each step", async ({ browser }, info) => {
  test.setTimeout(60_000);
  const { viewport, userAgent, isMobile, hasTouch } = info.project.use;
  const options = { viewport, userAgent, isMobile, hasTouch };
  const member = await as(browser, info.project.name === "phone" ? "anggota2" : "anggota3", options);
  await member.goto("/ajukan");
  await member.getByLabel("Jumlah pinjaman").fill("1000000");
  await member.getByLabel("Lama pinjaman").selectOption("3");
  await expect(member.getByRole("cell", { name: "343.334" })).toBeVisible();
  await fits(member);
  await member.getByLabel("Keperluan").fill("Servis motor");
  await member.getByRole("button", { name: "Kirim pengajuan" }).click();
  await expect(member.getByText("Menunggu pemeriksaan")).toBeVisible();
  const path = new URL(member.url()).pathname;

  const officer = await as(browser, "petugas", options);
  await officer.goto(path);
  await officer.getByRole("button", { name: "Lolos pemeriksaan" }).click();
  await officer.getByLabel("Hasil pemeriksaan").fill("Angsuran di bawah 30% gaji");
  await officer.getByRole("dialog").getByRole("button", { name: "Lolos pemeriksaan" }).click();
  await expect(officer.getByText("Menunggu persetujuan")).toBeVisible();
  await expect(officer.getByRole("button", { name: "Setujui pinjaman" })).toHaveCount(0);

  const manager = await as(browser, "manajer", options);
  await manager.goto(path);
  await manager.getByRole("button", { name: "Setujui pinjaman" }).click();
  await manager.getByRole("dialog").getByRole("button", { name: "Setujui pinjaman" }).click();
  await expect(manager.getByText("Siap dicairkan")).toBeVisible();

  await officer.reload();
  await officer.getByRole("button", { name: "Cairkan Rp1.000.000" }).click();
  await officer.getByRole("dialog").getByRole("button", { name: "Cairkan Rp1.000.000" }).click();
  await expect(officer.getByText("Jadwal angsuran")).toBeVisible();
  await fits(officer);

  const number = path.split("/").pop()!;
  await manager.goto("/jurnal?jenis=DISBURSEMENT");
  await expect(manager.getByText(`Pencairan pinjaman #${number}`)).toBeVisible();
  await fits(manager);

  for (const part of [1, 2, 3]) {
    await officer.getByRole("button", { name: `Terima angsuran ke-${part}` }).click();
    await officer.getByRole("button", { name: "Uang sudah diterima" }).click();
    await expect(officer.getByRole("dialog")).toHaveCount(0);
  }
  await member.reload();
  await expect(member.getByText("Lunas", { exact: true })).toBeVisible();
  await fits(member);
});

test("a mistake is corrected with a reversal entry", async ({ page, browser }) => {
  await signIn(page, "petugas");
  await page.goto("/anggota");
  await page.getByLabel("Cari nama atau nomor").fill("A-030");
  await page.getByRole("row", { name: /A-030/ }).getByRole("link").click();
  await page.getByRole("button", { name: "Catat setoran" }).click();
  await page.getByLabel("Jenis simpanan").selectOption("VOLUNTARY");
  await page.getByLabel("Jumlah (Rp)").fill("75000");
  await page.getByRole("button", { name: "Simpan setoran" }).click();
  await expect(page.getByRole("status")).toHaveText("Setoran Rp75.000 sudah tercatat.");

  const manager = await as(browser, "manajer", {});
  await manager.goto("/jurnal?jenis=DEPOSIT");
  await manager.getByRole("button", { name: /^Balik jurnal/ }).first().click();
  await manager.getByLabel("Alasan").fill("Salah jumlah");
  await manager.getByRole("button", { name: "Buat jurnal pembalik" }).click();
  await expect(manager.getByText(/^Dibalik oleh/).first()).toBeVisible();
  await manager.goto("/neraca");
  const totals = await manager.locator("tfoot td").allTextContents();
  expect(totals[0]).toBe(totals[1]);
});

test("an auditor can read everything and change nothing", async ({ page }) => {
  await signIn(page, "auditor");
  for (const path of ["/pinjaman", "/anggota", "/tunggakan", "/jurnal", "/neraca", "/audit"]) {
    await page.goto(path);
    await expect(page.locator(".ledger tbody tr, main .sheet li").first()).toBeVisible();
    await expect(page.getByRole("button", { name: /Balik|Setujui|Tolak|Cairkan|Catat/ })).toHaveCount(0);
    await fits(page);
  }
});

test("a member cannot open staff pages or someone else's loan", async ({ page }) => {
  await signIn(page, "anggota");
  await fits(page);
  await page.goto("/jurnal");
  await expect(page.getByRole("heading", { name: "Bukan untuk peranmu" })).toBeVisible();
  const own = await page.request.get("/api/me/member");
  const ownLoans = ((await own.json()) as { loans: { id: number }[] }).loans.map(loan => loan.id);
  const other = [1, 2, 3].find(id => !ownLoans.includes(id))!;
  await page.goto(`/pinjaman/${other}`);
  await expect(page.getByRole("alert")).toContainText("Pinjaman tidak ditemukan");
});

test("works with only a keyboard", async ({ page }) => {
  await signIn(page, "petugas");
  await page.goto("/anggota?");
  const link = page.getByRole("row", { name: /A-031/ }).getByRole("link");
  await link.focus();
  await page.keyboard.press("Enter");
  await page.getByRole("button", { name: "Catat penarikan" }).focus();
  await page.keyboard.press("Enter");
  await expect(page.getByRole("dialog")).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("a new member gets an account and replaces the temporary password", async ({ page, browser }, info) => {
  const { viewport, isMobile, hasTouch } = info.project.use;
  const options = { viewport, isMobile, hasTouch };
  const name = `Wulan ${Date.now()}`;
  await signIn(page, "petugas");
  await page.goto("/anggota");
  await page.getByRole("button", { name: "Daftarkan anggota" }).click();
  await page.getByLabel("Nama lengkap").fill(name);
  await page.getByLabel("Bagian atau unit kerja").fill("Gudang");
  await page.getByRole("button", { name: "Simpan anggota" }).click();
  await expect(page.getByRole("heading", { name })).toBeVisible();
  await page.getByRole("button", { name: "Catat setoran" }).click();
  await page.getByRole("button", { name: "Simpan setoran" }).click();
  await expect(page.getByRole("status")).toHaveText("Setoran Rp100.000 sudah tercatat.");

  const manager = await as(browser, "manajer", options);
  await manager.goto("/akun");
  await fits(manager);
  await manager.getByRole("button", { name: "Buat akun" }).click();
  await manager.getByLabel("Peran").selectOption("MEMBER");
  await manager.getByLabel("Cari anggota").fill(name);
  await expect(manager.getByRole("combobox", { name: /^Anggota/ }).getByRole("option")).toHaveCount(2);
  await manager.getByRole("combobox", { name: /^Anggota/ }).selectOption({ index: 1 });
  await expect(manager.getByLabel("Nama", { exact: true })).toHaveValue(name);
  const email = `wulan-${info.project.name}-${Date.now()}@example.com`;
  await manager.getByLabel("Email").fill(email);
  await manager.getByRole("button", { name: "Buat akun ini" }).click();
  const temporary = (await manager.getByTestId("temporary-password").textContent())!;

  const member = await (await browser.newContext(options)).newPage();
  await member.goto("/masuk");
  await member.getByLabel("Email").fill(email);
  await member.getByLabel("Kata sandi", { exact: true }).fill(temporary);
  await member.getByRole("button", { name: "Masuk", exact: true }).click();
  await member.getByLabel("Kata sandi sementara").fill(temporary);
  await member.getByLabel(/^Kata sandi baru/).fill("sandi-milik-wulan");
  await member.getByLabel("Ulangi kata sandi baru").fill("sandi-milik-wulan");
  await member.getByRole("button", { name: "Simpan kata sandi" }).click();
  await expect(member.getByRole("heading", { name: "Buku tabungan" })).toBeVisible();
  await expect(member.getByRole("cell", { name: "+100.000" })).toBeVisible();
  await fits(member);

  await manager.keyboard.press("Escape");
  await manager.getByRole("button", { name: `Tutup akun ${name}` }).click();
  await manager.getByRole("button", { name: "Tutup akun ini" }).click();
  await expect(manager.getByRole("dialog")).toHaveCount(0);
  await member.goto("/buku");
  await expect(member.getByRole("heading", { name: "Masuk" })).toBeVisible();
});
