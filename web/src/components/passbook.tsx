import { useState } from "react";
import { Link } from "react-router";
import type { MemberView } from "../lib/api";
import { day, rupiah, signed, today } from "../lib/format";
import { Empty, Status } from "./ui";

export function Balances({ balances }: { balances: MemberView["balances"] }) {
  const total = balances.principal + balances.mandatory + balances.voluntary;
  return (
    <section aria-label="Saldo simpanan" className="on-green grid bg-green text-white sm:grid-cols-[1.4fr_1fr]">
      <div className="p-5 sm:p-7">
        <p>Total simpanan</p>
        <p className="mt-1 font-mono text-3xl font-semibold tabular-nums sm:text-4xl">{rupiah(total)}</p>
      </div>
      <dl className="grid content-center gap-2 bg-green-dark p-5 sm:p-7">
        {([["Pokok", balances.principal], ["Wajib", balances.mandatory], ["Sukarela", balances.voluntary]] as const).map(([name, value]) => (
          <div key={name} className="flex justify-between gap-4"><dt>{name}</dt><dd className="font-mono tabular-nums">{rupiah(value)}</dd></div>
        ))}
      </dl>
    </section>
  );
}

export function LoanList({ loans, empty, showMember = false }: { loans: MemberView["loans"]; empty: string; showMember?: boolean }) {
  if (loans.length === 0) return <Empty>{empty}</Empty>;
  return (
    <ul className="sheet">
      {loans.map(loan => (
        <li key={loan.id} className="relative flex flex-wrap items-center justify-between gap-x-6 gap-y-2 px-4 py-3 odd:bg-bar hover:bg-line/60">
          <div>
            <Link to={`/pinjaman/${loan.id}`} className="font-semibold underline-offset-4 after:absolute after:inset-0 hover:underline">
              {showMember ? loan.memberName : `Pinjaman #${loan.id}`}
            </Link>
            <p className="text-sm text-muted">{showMember && `#${loan.id}, `}diajukan {day(loan.submittedOn)}, {loan.months} bulan</p>
          </div>
          <div className="flex items-center gap-4"><span className="num font-medium">{rupiah(loan.amount)}</span><Status value={loan.status} /></div>
        </li>
      ))}
    </ul>
  );
}

export function Movements({ movements }: { movements: MemberView["movements"] }) {
  if (movements.length === 0) return <Empty>Belum ada transaksi.</Empty>;
  return (
    <div className="sheet overflow-x-auto">
      <table className="ledger">
        <thead><tr><th>Transaksi</th><th className="text-right">Simpanan</th><th className="text-right">Pinjaman</th></tr></thead>
        <tbody>
          {movements.map(item => (
            <tr key={item.entryId}>
              <td>{item.description}<span className="block text-sm text-muted">{day(item.date)}</span></td>
              <td className="num">{signed(item.savings)}</td><td className="num">{signed(item.loan)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function StatementForm({ path }: { path: string }) {
  const [from, setFrom] = useState(today(-3));
  const [to, setTo] = useState(today());
  const valid = from && to && from <= to;
  return (
    <div className="sheet grid grid-cols-2 items-end gap-3 p-4 sm:grid-cols-[1fr_1fr_auto]">
      <label className="label">Dari<input type="date" value={from} max={to} onChange={event => setFrom(event.target.value)} className="field font-normal" /></label>
      <label className="label">Sampai<input type="date" value={to} max={today()} onChange={event => setTo(event.target.value)} className="field font-normal" /></label>
      {valid
        ? <a href={`/api${path}?from=${from}&to=${to}`} target="_blank" rel="noreferrer" className="button-quiet col-span-2 sm:col-span-1">Buka rekening koran (PDF)</a>
        : <p role="alert" className="col-span-2 text-sm sm:col-span-1">Tanggal awal harus sebelum tanggal akhir.</p>}
    </div>
  );
}
