import { afterEach, expect, it, vi } from "vitest";
import { percent, rupiah, signed, today } from "./format";

afterEach(() => { vi.useRealTimers(); });

it("writes money the Indonesian way", () => {
  expect(rupiah(1250000)).toBe("Rp1.250.000");
  expect(rupiah(-500)).toBe("−Rp500");
  expect(signed(-343333)).toBe("−343.333");
  expect(signed(0)).toBe("");
  expect(percent(150)).toBe("1,5%");
});

it("uses the date in Jakarta, and stays inside short months", () => {
  vi.useFakeTimers({ now: new Date("2027-03-30T18:00:00Z") });
  expect(today()).toBe("2027-03-31");
  expect(today(-1)).toBe("2027-02-28");
  expect(today(-3)).toBe("2026-12-31");
});
