const number = new Intl.NumberFormat("id-ID");
export const amount = (value: number) => number.format(value);
export const rupiah = (value: number) => `${value < 0 ? "−" : ""}Rp${number.format(Math.abs(value))}`;
export const signed = (value: number) => (value === 0 ? "" : `${value > 0 ? "+" : "−"}${number.format(Math.abs(value))}`);

const dayFormat = new Intl.DateTimeFormat("id-ID", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
/** For plain dates such as 2026-12-25. */
export const day = (date: string) => dayFormat.format(new Date(`${date}T00:00:00Z`));

const timeFormat = new Intl.DateTimeFormat("id-ID", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit", timeZone: "Asia/Jakarta" });
export const time = (moment: string) => timeFormat.format(new Date(moment));

/** Today in Jakarta as 2026-12-25, moved by a number of months. */
export function today(months = 0) {
  const now = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Jakarta" }).format(new Date());
  if (months === 0) return now;
  const [year, month, date] = now.split("-").map(Number) as [number, number, number];
  const lastDay = new Date(Date.UTC(year, month + months, 0)).getUTCDate();
  return new Date(Date.UTC(year, month - 1 + months, Math.min(date, lastDay))).toISOString().slice(0, 10);
}

export const percent = (basisPoints: number) => `${number.format(basisPoints / 100)}%`;
export const roleNames = { MEMBER: "Anggota", OFFICER: "Petugas", MANAGER: "Manajer", AUDITOR: "Auditor" } as const;
export const methods = { FLAT: "Flat", DECLINING: "Menurun" } as const;
export const kinds = {
  OPENING: "Modal", DEPOSIT: "Setoran", WITHDRAWAL: "Penarikan", DISBURSEMENT: "Pencairan", INSTALLMENT: "Angsuran", REVERSAL: "Pembalik",
} as const;
