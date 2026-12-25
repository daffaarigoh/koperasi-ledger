import { expect, test } from "@playwright/test";

// Needs a server with an empty database, so it runs apart from the other tests: npm run test:setup
test("a new cooperative starts with an empty, balanced book", async ({ page }) => {
  await page.goto("/");
  await expect(page).toHaveURL(/\/mulai$/);
  await page.getByLabel("Nama koperasi").fill("Koperasi Tunas");
  await page.getByLabel("Modal awal di kas").fill("5000000");
  await page.getByLabel("Nama", { exact: true }).fill("Rina Wijaya");
  await page.getByLabel("Email").fill("rina@example.com");
  await page.getByLabel("Kata sandi").fill("sandi-untuk-tes");
  await page.getByRole("button", { name: "Buka koperasi" }).click();
  await expect(page.getByRole("heading", { name: "Belum ada pinjaman" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Koperasi Tunas" })).toBeVisible();
  await page.goto("/neraca");
  await expect(page.locator("tfoot td")).toHaveText(["5.000.000", "5.000.000"]);
  await page.goto("/mulai");
  await expect(page).not.toHaveURL(/mulai/);
});
