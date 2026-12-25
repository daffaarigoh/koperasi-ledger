import { defineConfig, devices } from "@playwright/test";

// Runs against an app that is already up, such as with `docker compose up`.
export default defineConfig({
  testDir: "e2e",
  workers: 1,
  timeout: 45_000,
  reporter: [["list"]],
  use: {
    baseURL: process.env.BASE_URL ?? "http://127.0.0.1:8090",
    channel: process.env.BROWSER_CHANNEL,
    locale: "id-ID",
    timezoneId: "Asia/Jakarta",
    actionTimeout: 8_000,
    screenshot: "only-on-failure",
  },
  projects: [
    { name: "phone", use: { ...devices["Pixel 7"], viewport: { width: 375, height: 812 } } },
    { name: "desktop", use: { ...devices["Desktop Chrome"], viewport: { width: 1440, height: 900 } } },
  ],
});
