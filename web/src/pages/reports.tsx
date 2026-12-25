import { useState } from "react";
import { Link } from "react-router";
import { Empty, Loaded, Page, Pager } from "../components/ui";
import { useApi, type Arrear, type AuditPage as AuditData, type TrialBalance } from "../lib/api";
import { amount, day, rupiah, time, today } from "../lib/format";

export function TrialBalancePage() {
  const [on, setOn] = useState(today());
  const query = useApi<TrialBalance>(on ? `/reports/trial-balance?on=${on}` : null);
  return (
    <Page title="Neraca saldo" intro="Jumlah debit dan kredit harus selalu sama."
      actions={<label className="label">Per tanggal<input type="date" required value={on} max={today()} onChange={event => setOn(event.target.value)} className="field font-normal" /></label>}>
      <Loaded query={query}>{data => (
        <div className="sheet overflow-x-auto">
          <table className="ledger">
            <thead><tr><th>Akun</th><th className="text-right">Debit</th><th className="text-right">Kredit</th></tr></thead>
            <tbody className="print">{data.rows.map(row => (
              <tr key={row.code}><th scope="row" className="font-normal"><span className="mr-3 hidden font-mono text-sm text-muted sm:inline">{row.code}</span>{row.name}</th><td className="num">{row.debit ? amount(row.debit) : ""}</td><td className="num">{row.credit ? amount(row.credit) : ""}</td></tr>
            ))}</tbody>
            <tfoot><tr><th scope="row">Total</th><td className="num">{amount(data.totalDebit)}</td><td className="num">{amount(data.totalCredit)}</td></tr></tfoot>
          </table>
        </div>
      )}</Loaded>
    </Page>
  );
}

export function ArrearsPage() {
  const query = useApi<Arrear[]>("/reports/arrears");
  return (
    <Page title="Tunggakan" intro="Angsuran yang lewat jatuh tempo. Denda berlaku mulai hari keempat.">
      <Loaded query={query}>{data => data.length === 0 ? <Empty>Tidak ada tunggakan. Semua angsuran dibayar tepat waktu.</Empty> : <>
        <p className="mb-3">{data.length} angsuran, total <strong className="font-mono">{rupiah(data.reduce((sum, row) => sum + row.installment + row.penalty, 0))}</strong> termasuk denda.</p>
        <div className="sheet overflow-x-auto">
          <table className="ledger">
            <thead><tr><th>Peminjam</th><th>Jatuh tempo</th><th className="text-right">Telat</th><th className="text-right">Angsuran</th><th className="text-right">Denda</th></tr></thead>
            <tbody className="print">{data.map(row => (
              <tr key={`${row.loanId}-${row.number}`}>
                <td><Link to={`/pinjaman/${row.loanId}`} className="link">{row.memberName}</Link><span className="block text-sm text-muted">Angsuran ke-{row.number}, pinjaman #{row.loanId}</span></td>
                <td className="whitespace-nowrap">{day(row.dueOn)}</td><td className="num text-late">{row.daysLate} hari</td><td className="num">{amount(row.installment)}</td><td className="num">{row.penalty ? amount(row.penalty) : ""}</td>
              </tr>
            ))}</tbody>
          </table>
        </div>
      </>}</Loaded>
    </Page>
  );
}

const words: Record<string, string> = {
  principal: "pokok", mandatory: "wajib", voluntary: "sukarela", SUBMITTED: "diajukan", CHECKED: "diperiksa", APPROVED: "disetujui", ACTIVE: "berjalan", PAID: "lunas", REJECTED: "ditolak",
};
function describe(value: unknown) {
  if (value === null || typeof value !== "object") return "";
  return Object.entries(value).map(([key, item]) => `${words[key] ?? key}: ${typeof item === "number" ? amount(item) : words[String(item)] ?? String(item)}`).join(", ");
}

export function AuditPage() {
  const [page, setPage] = useState(0);
  const query = useApi<AuditData>(`/audit?page=${page}`);
  return (
    <Page title="Jejak audit" intro="Siapa melakukan apa, kapan, dan nilai sebelum serta sesudahnya. Catatan ini tidak bisa diubah.">
      <Loaded query={query}>{data => data.items.length === 0 ? <Empty>Belum ada catatan.</Empty> : <>
        <ul className="print sheet divide-y divide-line">
          {data.items.map(row => (
            <li key={row.id} className="grid gap-1 p-4 sm:grid-cols-[9rem_1fr] sm:gap-4">
              <time dateTime={row.at} className="font-mono text-sm text-muted">{time(row.at)}</time>
              <div>
                <p><strong>{row.userName}</strong> {row.action.toLowerCase()}, {row.entity.toLowerCase()} #{row.entityId}</p>
                {row.before != null && <p className="text-sm text-muted">Sebelum: {describe(row.before)}</p>}
                {row.after != null && <p className="text-sm">{row.before != null && "Sesudah: "}{describe(row.after)}</p>}
              </div>
            </li>
          ))}
        </ul>
        <Pager page={page} pages={data.pages} onChange={next => { setPage(next); window.scrollTo(0, 0); }} />
      </>}</Loaded>
    </Page>
  );
}
