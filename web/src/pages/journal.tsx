import { useState, type FormEvent } from "react";
import { Link, useSearchParams } from "react-router";
import { useUser } from "../components/session";
import { Dialog, Empty, Loaded, Page, Pager, Problem } from "../components/ui";
import { useApi, useSend, type Entry, type EntryPage } from "../lib/api";
import { amount, day, kinds } from "../lib/format";

export function JournalPage() {
  const user = useUser();
  const [search, setSearch] = useSearchParams();
  const kind = Object.keys(kinds).find(item => item === search.get("jenis")) ?? "";
  const page = Math.max(0, Number.parseInt(search.get("hal") ?? "1", 10) - 1 || 0);
  const query = useApi<EntryPage>(`/journals?page=${page}${kind && `&kind=${kind}`}`);
  const [reversing, setReversing] = useState<Entry | null>(null);
  const reversible = (entry: Entry) => user.role === "MANAGER" && entry.reversedById === null && ["DEPOSIT", "WITHDRAWAL", "INSTALLMENT"].includes(entry.kind);

  return (
    <Page title="Jurnal" intro="Jurnal hanya bisa ditambah. Database menolak setiap perubahan dan penghapusan.">
      <label className="label mb-4 max-w-xs">Jenis
        <select value={kind} onChange={event => setSearch(event.target.value ? { jenis: event.target.value } : {})} className="field font-normal">
          <option value="">Semua jurnal</option>
          {Object.entries(kinds).map(([value, name]) => <option key={value} value={value}>{name}</option>)}
        </select>
      </label>
      <Loaded query={query}>{data => data.items.length === 0 ? <Empty>Tidak ada jurnal di sini.</Empty> : <>
        <ul className="sheet">
          {data.items.map(entry => (
            <li key={entry.id} className="p-4 odd:bg-bar">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="font-semibold"><span className="font-mono">#{entry.id}</span> {entry.description}</p>
                  <p className="text-sm text-muted">{day(entry.date)}{entry.member && `, ${entry.member}`}{entry.createdBy && `, dicatat ${entry.createdBy}`}{entry.loanId && <>, <Link className="text-green underline" to={`/pinjaman/${entry.loanId}`}>pinjaman #{entry.loanId}</Link></>}</p>
                </div>
                {entry.reversedById !== null && <span className="border border-stamp px-2 py-0.5 text-sm font-semibold text-stamp">Dibalik oleh #{entry.reversedById}</span>}
                {reversible(entry) && <button type="button" className="button-quiet" onClick={() => setReversing(entry)} aria-label={`Balik jurnal ${entry.id}`}>Balik</button>}
              </div>
              <Lines entry={entry} />
            </li>
          ))}
        </ul>
        <Pager page={page} pages={data.pages} onChange={next => { setSearch({ ...(kind && { jenis: kind }), hal: String(next + 1) }); window.scrollTo(0, 0); }} />
      </>}</Loaded>
      {reversing && <ReverseDialog entry={reversing} onClose={() => setReversing(null)} />}
    </Page>
  );
}

function Lines({ entry }: { entry: Entry }) {
  return (
    <table className="mt-2 w-full max-w-2xl">
      <thead className="sr-only"><tr><th>Akun</th><th>Debit</th><th>Kredit</th></tr></thead>
      <tbody>{entry.lines.map(line => (
        <tr key={line.accountCode}>
          <td className={`py-0.5 ${line.credit ? "pl-6" : ""}`}>{line.accountName}</td>
          <td className="num w-24 sm:w-28 py-0.5">{line.debit ? amount(line.debit) : ""}</td><td className="num w-24 sm:w-28 py-0.5">{line.credit ? amount(line.credit) : ""}</td>
        </tr>
      ))}</tbody>
    </table>
  );
}

function ReverseDialog({ entry, onClose }: { entry: Entry; onClose: () => void }) {
  const send = useSend<Entry>(`/journals/${entry.id}/reverse`);
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    send.mutate(Object.fromEntries(new FormData(event.currentTarget)), { onSuccess: onClose });
  }
  return (
    <Dialog title={`Balik jurnal #${entry.id}?`} onClose={onClose}>
      <form onSubmit={submit} className="grid gap-4">
        <p>{entry.description}. Jurnal baru dengan debit dan kredit tertukar akan dibuat, dan jurnal lama tetap tersimpan.</p>
        <label className="label">Alasan<input name="reason" required maxLength={200} placeholder="Misalnya: salah anggota" className="field font-normal" /></label>
        <Problem error={send.error} />
        <button className="button-stamp" disabled={send.isPending}>Buat jurnal pembalik</button>
      </form>
    </Dialog>
  );
}
