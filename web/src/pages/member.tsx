import { useState, type FormEvent } from "react";
import { useParams } from "react-router";
import { Balances, LoanList, Movements, StatementForm } from "../components/passbook";
import { useUser } from "../components/session";
import { Dialog, Loaded, Page, Problem } from "../components/ui";
import { useApi, useSend, type MemberView } from "../lib/api";
import { rupiah } from "../lib/format";

export function MemberPage() {
  const { id } = useParams();
  const user = useUser();
  const query = useApi<MemberView>(`/members/${id}`);
  const [open, setOpen] = useState<"deposits" | "withdrawals" | null>(null);
  const [saved, setSaved] = useState("");
  const member = query.data?.member;
  const own = member?.id === user.memberId;
  return (
    <Page title={member?.name ?? "Anggota"} intro={member && `${member.number}, ${member.department}`} actions={user.role === "OFFICER" && member && !own && (
      <div className="flex gap-3">
        <button type="button" className="button" onClick={() => { setSaved(""); setOpen("deposits"); }}>Catat setoran</button>
        <button type="button" className="button-quiet" onClick={() => { setSaved(""); setOpen("withdrawals"); }}>Catat penarikan</button>
      </div>
    )}>
      <Loaded query={query}>{data => (
        <div className="grid grid-cols-1 gap-8">
          {saved && <p role="status" className="border-l-4 border-green bg-white p-4 font-medium">{saved}</p>}
          {own && <p className="border-l-4 border-stamp bg-white p-4 font-medium">Ini akunmu sendiri, jadi petugas lain yang harus mencatat transaksinya.</p>}
          <Balances balances={data.balances} />
          <section><h2 className="mb-3">Pinjaman</h2><LoanList loans={data.loans} empty="Anggota ini tidak punya pinjaman." /></section>
          <section><h2 className="mb-3">Transaksi terakhir</h2><Movements movements={data.movements} /></section>
          <section><h2 className="mb-3">Rekening koran</h2><StatementForm path={`/members/${data.member.id}/statement.pdf`} /></section>
          {open && <SavingsDialog key={open} view={data} kind={open} onClose={() => setOpen(null)} onSaved={text => { setSaved(text); setOpen(null); }} />}
        </div>
      )}</Loaded>
    </Page>
  );
}

function SavingsDialog({ view, kind, onClose, onSaved }: { view: MemberView; kind: "deposits" | "withdrawals"; onClose: () => void; onSaved: (text: string) => void }) {
  const send = useSend<{ amount: number }>(`/members/${view.member.id}/${kind}`);
  const deposit = kind === "deposits";
  const needsPrincipal = view.balances.principal === 0;
  const [type, setType] = useState(needsPrincipal ? "PRINCIPAL" : "MANDATORY");
  const [value, setValue] = useState(deposit ? (needsPrincipal ? 100_000 : 50_000) : 0);

  function submit(event: FormEvent) {
    event.preventDefault();
    send.mutate(deposit ? { type, amount: value } : { amount: value }, {
      onSuccess: () => onSaved(`${deposit ? "Setoran" : "Penarikan"} ${rupiah(value)} sudah tercatat.`),
    });
  }
  return (
    <Dialog title={deposit ? "Catat setoran" : "Catat penarikan"} onClose={onClose}>
      <form onSubmit={submit} className="grid gap-4">
        {deposit ? (
          <label className="label">Jenis simpanan
            <select value={type} className="field font-normal" onChange={event => { setType(event.target.value); if (event.target.value !== "VOLUNTARY") setValue(event.target.value === "PRINCIPAL" ? 100_000 : 50_000); }}>
              {needsPrincipal && <option value="PRINCIPAL">Pokok, Rp100.000 sekali saja</option>}
              <option value="MANDATORY">Wajib, Rp50.000 per bulan</option>
              <option value="VOLUNTARY">Sukarela, bebas</option>
            </select>
          </label>
        ) : <p>Saldo sukarela yang bisa ditarik: <strong className="font-mono">{rupiah(view.balances.voluntary)}</strong></p>}
        <label className="label">Jumlah (Rp)
          <input type="number" required min={1000} step={1} value={value || ""} readOnly={type === "PRINCIPAL" && deposit} onChange={event => setValue(Number(event.target.value))} className="field font-mono font-normal" />
        </label>
        <p className="text-sm text-muted">Jurnal yang sudah tersimpan tidak bisa dihapus. Kalau salah, manajer membuat jurnal pembalik.</p>
        <Problem error={send.error} />
        <button className="button" disabled={send.isPending}>{send.isPending ? "Menyimpan…" : deposit ? "Simpan setoran" : "Simpan penarikan"}</button>
      </form>
    </Dialog>
  );
}
