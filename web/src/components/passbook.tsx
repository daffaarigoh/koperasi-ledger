import { useState, type PointerEvent } from "react";
import { Link } from "react-router";
import type { MemberView } from "../lib/api";
import { day, signed, today } from "../lib/format";
import { Rosette } from "./guilloche";
import { Money } from "./money";
import { Empty, Status } from "./ui";

function tilt(event: PointerEvent<HTMLElement>) {
  const box = event.currentTarget.getBoundingClientRect();
  event.currentTarget.style.setProperty("--tilt", String(((event.clientX - box.left) / box.width - .5) * 2));
}

/** The savings of one member, printed like a banknote with their member number as the serial number. */
export function Balances({ view }: { view: MemberView }) {
  const { balances, member } = view;
  const total = balances.principal + balances.mandatory + balances.voluntary;
  return (
    <section aria-label="Saldo simpanan" onPointerMove={tilt} className="relative overflow-hidden rounded-md border-[6px] border-double border-plum/70 bg-[#f7dfe9]">
      <Rosette className="absolute top-1/2 -right-24 w-[26rem] -translate-y-1/2 text-plum/20 sm:right-4 sm:text-plum/45 sm:w-[30rem]" />
      <div aria-hidden="true" className="foil absolute inset-y-0 left-[4.5%] w-2.5 sm:left-[3.5%] sm:w-4" />
      <div className="relative py-5 pr-4 pl-[12%] sm:py-8 sm:pr-8 sm:pl-[10%]">
        <div className="flex flex-wrap items-baseline justify-between gap-x-6">
          <p className="font-medium">Total simpanan</p>
          <p className="bg-[#f7dfe9] px-1.5 font-mono font-semibold text-late">{member.number}</p>
        </div>
        <p className="mt-1 w-fit bg-[#f7dfe9]/80 font-display text-[clamp(2.4rem,9vw,5.25rem)] leading-none font-semibold text-plum"><Money value={total} /></p>
        <p className="mt-1 w-fit bg-[#f7dfe9]/80 text-lg">{member.name}</p>
        <dl className="mt-5 grid w-full max-w-xl grid-cols-3 gap-3 border-t border-plum/50 bg-[#f7dfe9]/85 pt-3 sm:mt-8">
          {([["Pokok", balances.principal], ["Wajib", balances.mandatory], ["Sukarela", balances.voluntary]] as const).map(([name, value]) => (
            <div key={name}><dt className="text-sm">{name}</dt><dd className="font-mono text-sm font-semibold whitespace-nowrap sm:text-lg"><Money value={value} /></dd></div>
          ))}
        </dl>
      </div>
    </section>
  );
}

export function LoanList({ loans, empty, showMember = false }: { loans: MemberView["loans"]; empty: string; showMember?: boolean }) {
  if (loans.length === 0) return <Empty>{empty}</Empty>;
  return (
    <ul className="print sheet divide-y divide-line">
      {loans.map(loan => (
        <li key={loan.id} className="group relative grid grid-cols-[1fr_auto] items-center gap-x-6 gap-y-2 px-4 py-3.5 hover:bg-bar sm:grid-cols-[1fr_9rem_12rem]">
          <div>
            <Link to={`/pinjaman/${loan.id}`} className="font-semibold underline-offset-4 after:absolute after:inset-0 group-hover:underline">
              {showMember ? loan.memberName : `Pinjaman #${loan.id}`}
            </Link>
            <p className="text-sm text-muted">{showMember && `#${loan.id}, `}diajukan {day(loan.submittedOn)}, {loan.months} bulan</p>
          </div>
          <Money value={loan.amount} className="text-right font-mono font-semibold" />
          <div className="col-span-2 sm:col-span-1 sm:text-right"><Status value={loan.status} /></div>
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
        <tbody className="print">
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
