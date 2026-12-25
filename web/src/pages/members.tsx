import { useDeferredValue, useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { useUser } from "../components/session";
import { Dialog, Empty, Loaded, Page, Problem } from "../components/ui";
import { useApi, useSend, type MemberRow } from "../lib/api";
import { amount } from "../lib/format";

export function MembersPage() {
  const officer = useUser().role === "OFFICER";
  const [text, setText] = useState("");
  const [adding, setAdding] = useState(false);
  const query = useApi<MemberRow[]>(`/members?q=${encodeURIComponent(useDeferredValue(text))}`);
  return (
    <Page title="Anggota" actions={officer && <button type="button" className="button" onClick={() => setAdding(true)}>Daftarkan anggota</button>}>
      <label className="label mb-4 max-w-md">Cari nama atau nomor<input type="search" value={text} maxLength={80} onChange={event => setText(event.target.value)} className="field font-normal" /></label>
      <Loaded query={query}>{data => data.length === 0 ? <Empty>{text ? "Tidak ada anggota yang cocok." : "Belum ada anggota. Petugas mendaftarkan anggota pertama dari halaman ini."}</Empty> : (
        <div className="sheet overflow-x-auto">
          <table className="ledger">
            <thead><tr><th>Anggota</th><th className="hidden sm:table-cell">Bagian</th><th className="text-right">Simpanan</th><th className="text-right">Sisa pinjaman</th></tr></thead>
            <tbody className="print">{data.map(member => (
              <tr key={member.id}>
                <td><Link to={`/anggota/${member.id}`} className="link">{member.name}</Link><span className="block text-sm text-muted">{member.number}</span></td>
                <td className="hidden sm:table-cell">{member.department}</td><td className="num">{amount(member.savings)}</td><td className="num">{member.owed ? amount(member.owed) : ""}</td>
              </tr>
            ))}</tbody>
          </table>
        </div>
      )}</Loaded>
      {adding && <AddMember onClose={() => setAdding(false)} />}
    </Page>
  );
}

function AddMember({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate();
  const send = useSend<MemberRow>("/members");
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    send.mutate(Object.fromEntries(new FormData(event.currentTarget)), { onSuccess: member => navigate(`/anggota/${member.id}`) });
  }
  return (
    <Dialog title="Daftarkan anggota" onClose={onClose}>
      <form onSubmit={submit} className="grid gap-4">
        <label className="label">Nama lengkap<input name="name" required maxLength={80} autoComplete="off" className="field font-normal" /></label>
        <label className="label">Bagian atau unit kerja<input name="department" required maxLength={60} autoComplete="off" placeholder="Misalnya: Gudang" className="field font-normal" /></label>
        <p className="text-sm text-muted">Nomor anggota dibuat otomatis. Setelah ini, catat simpanan pokoknya.</p>
        <Problem error={send.error} />
        <button className="button" disabled={send.isPending}>{send.isPending ? "Menyimpan…" : "Simpan anggota"}</button>
      </form>
    </Dialog>
  );
}
