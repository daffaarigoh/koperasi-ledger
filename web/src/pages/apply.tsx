import { useDeferredValue, useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Loaded, Page, Problem } from "../components/ui";
import { api, useSend, type ApiError, type LoanView, type Simulation } from "../lib/api";
import { amount, day, percent, rupiah } from "../lib/format";

export function ApplyPage() {
  const navigate = useNavigate();
  const [value, setValue] = useState(3_000_000);
  const [months, setMonths] = useState(6);
  const [method, setMethod] = useState<"FLAT" | "DECLINING">("FLAT");
  const terms = { amount: value, months, method };
  const valid = Number.isInteger(value) && value >= 500_000 && value <= 20_000_000;
  const asked = useDeferredValue(JSON.stringify(terms));
  const simulation = useQuery<Simulation, ApiError>({
    queryKey: ["simulation", asked], enabled: valid, placeholderData: previous => previous,
    queryFn: () => api<Simulation>("/loans/simulation", JSON.parse(asked) as object),
  });
  const send = useSend<LoanView>("/loans");

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const purpose = new FormData(event.currentTarget).get("purpose");
    send.mutate({ terms, purpose }, { onSuccess: loan => navigate(`/pinjaman/${loan.loan.id}`) });
  }

  return (
    <Page title="Ajukan pinjaman" intro="Petugas memeriksa pengajuanmu, lalu manajer yang memutuskan. Satu orang tidak bisa mencairkan sendirian.">
      <div className="grid grid-cols-1 gap-8 lg:grid-cols-[20rem_minmax(0,1fr)]">
        <form onSubmit={submit} className="sheet grid content-start gap-5 p-5">
          <label className="label">Jumlah pinjaman (Rp)
            <input type="number" required min={500_000} max={20_000_000} step={1} value={value || ""} onChange={event => setValue(Number(event.target.value))} className="field font-mono font-normal" />
            <span className="text-sm font-normal text-muted">Rp500.000 sampai Rp20.000.000</span>
          </label>
          <label className="label">Lama pinjaman
            <select value={months} onChange={event => setMonths(Number(event.target.value))} className="field font-normal">
              {Array.from({ length: 22 }, (_, i) => i + 3).map(count => <option key={count} value={count}>{count} bulan</option>)}
            </select>
          </label>
          <fieldset className="grid gap-2">
            <legend className="mb-1 font-medium">Jenis bunga</legend>
            {([["FLAT", "Flat, 1% per bulan", "Dihitung dari pinjaman awal. Angsuran tetap sama."], ["DECLINING", "Menurun, 1,5% per bulan", "Dihitung dari sisa pinjaman. Angsuran makin kecil."]] as const).map(([key, name, note]) => (
              <label key={key} className="flex gap-3 border border-line p-3 has-checked:border-plum has-checked:bg-bar">
                <input type="radio" name="method" checked={method === key} onChange={() => setMethod(key)} className="mt-1 size-4 accent-plum" />
                <span><span className="font-medium">{name}</span><span className="block text-sm text-muted">{note}</span></span>
              </label>
            ))}
          </fieldset>
          <label className="label">Keperluan<input name="purpose" required maxLength={200} placeholder="Misalnya: servis motor" className="field font-normal" /></label>
          <Problem error={send.error} />
          <button className="button" disabled={send.isPending || !valid}>{send.isPending ? "Mengirim…" : "Kirim pengajuan"}</button>
        </form>
        <section aria-live="polite">
          <h2 className="mb-3">Simulasi angsuran</h2>
          {valid ? <Loaded query={simulation}>{data => (
            <div className="sheet overflow-x-auto">
              <table className="ledger">
                <thead><tr><th>Jatuh tempo</th><th className="text-right">Pokok</th><th className="text-right">Bunga</th><th className="text-right">Angsuran</th></tr></thead>
                <tbody className="print">{data.rows.map(row => (
                  <tr key={row.number}><td>{day(row.dueOn)}</td><td className="num">{amount(row.principal)}</td><td className="num">{amount(row.interest)}</td><td className="num font-medium">{amount(row.principal + row.interest)}</td></tr>
                ))}</tbody>
                <tfoot><tr><th scope="row">Total</th><td className="num">{amount(data.total - data.totalInterest)}</td><td className="num">{amount(data.totalInterest)}</td><td className="num">{amount(data.total)}</td></tr></tfoot>
              </table>
              <p className="p-3 text-sm text-muted">Bunga {percent(data.rateBp)} per bulan, total bunga {rupiah(data.totalInterest)}. Tanggal pastinya dihitung sejak uang dicairkan.</p>
            </div>
          )}</Loaded> : <p className="sheet p-5">Isi jumlah antara Rp500.000 dan Rp20.000.000.</p>}
        </section>
      </div>
    </Page>
  );
}
