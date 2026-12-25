import { useDeferredValue, useState } from "react";
import { Link } from "react-router";
import { Empty, Loaded, Page } from "../components/ui";
import { useApi, type MemberRow } from "../lib/api";
import { amount } from "../lib/format";

export function MembersPage() {
  const [text, setText] = useState("");
  const query = useApi<MemberRow[]>(`/members?q=${encodeURIComponent(useDeferredValue(text))}`);
  return (
    <Page title="Anggota">
      <label className="label mb-4 max-w-md">Cari nama atau nomor<input type="search" value={text} maxLength={80} onChange={event => setText(event.target.value)} className="field font-normal" /></label>
      <Loaded query={query}>{data => data.length === 0 ? <Empty>Tidak ada anggota yang cocok.</Empty> : (
        <div className="sheet overflow-x-auto">
          <table className="ledger">
            <thead><tr><th>Anggota</th><th className="hidden sm:table-cell">Bagian</th><th className="text-right">Simpanan</th><th className="text-right">Sisa pinjaman</th></tr></thead>
            <tbody>{data.map(member => (
              <tr key={member.id}>
                <td><Link to={`/anggota/${member.id}`} className="font-semibold text-green underline">{member.name}</Link><span className="block text-sm text-muted">{member.number}</span></td>
                <td className="hidden sm:table-cell">{member.department}</td><td className="num">{amount(member.savings)}</td><td className="num">{member.owed ? amount(member.owed) : ""}</td>
              </tr>
            ))}</tbody>
          </table>
        </div>
      )}</Loaded>
    </Page>
  );
}
