import { useDeferredValue, useState, type FormEvent } from "react";
import { useUser } from "../components/session";
import { Dialog, Loaded, Page, Problem } from "../components/ui";
import { useApi, useSend, type AccountRow, type MemberRow, type NewAccount, type Role } from "../lib/api";
import { roleNames } from "../lib/format";

export function AccountsPage() {
  const user = useUser();
  const query = useApi<AccountRow[]>("/accounts");
  const [adding, setAdding] = useState(false);
  const [changing, setChanging] = useState<{ account: AccountRow; what: "password" | "active" } | null>(null);
  const [created, setCreated] = useState<NewAccount | null>(null);
  return (
    <Page title="Akun" intro="Akun baru mendapat kata sandi sementara yang harus diganti saat pertama masuk." actions={<button type="button" className="button" onClick={() => setAdding(true)}>Buat akun</button>}>
      <Loaded query={query}>{data => (
        <ul className="print sheet divide-y divide-line">
          {data.map(account => (
            <li key={account.id} className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2 p-4">
              <div className={account.active ? "" : "text-muted"}>
                <p className="font-semibold">{account.name}{account.email === user.email && " (kamu)"}</p>
                <p className="text-sm break-all text-muted">{account.email}</p>
                <p className="text-sm">{roleNames[account.role]}{account.memberNumber && `, anggota ${account.memberNumber}`}{!account.active ? ", ditutup" : account.mustChangePassword && ", belum mengganti sandi sementara"}</p>
              </div>
              {account.email !== user.email && (
                <div className="flex flex-wrap gap-2">
                  {account.active && <button type="button" className="button-quiet" aria-label={`Atur ulang sandi ${account.name}`} onClick={() => setChanging({ account, what: "password" })}>Atur ulang sandi</button>}
                  <button type="button" className="button-quiet" aria-label={`${account.active ? "Tutup" : "Buka"} akun ${account.name}`} onClick={() => setChanging({ account, what: "active" })}>{account.active ? "Tutup akun" : "Buka lagi"}</button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}</Loaded>
      {adding && <AddAccount onClose={() => setAdding(false)} onCreated={account => { setAdding(false); setCreated(account); }} />}
      {changing && <Change {...changing} onClose={() => setChanging(null)} onPassword={account => { setChanging(null); setCreated(account); }} />}
      {created && <TemporaryPassword created={created} onClose={() => setCreated(null)} />}
    </Page>
  );
}

function AddAccount({ onClose, onCreated }: { onClose: () => void; onCreated: (account: NewAccount) => void }) {
  const send = useSend<NewAccount>("/accounts");
  const [role, setRole] = useState<Role>("OFFICER");
  const [text, setText] = useState("");
  const [memberId, setMemberId] = useState("");
  const [name, setName] = useState("");
  const search = useDeferredValue(text);
  const members = useApi<MemberRow[]>(role === "AUDITOR" ? null : `/members?q=${encodeURIComponent(search)}`).data ?? [];

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    send.mutate({ name, email: new FormData(event.currentTarget).get("email"), role, memberId: role === "AUDITOR" || !memberId ? null : Number(memberId) }, { onSuccess: onCreated });
  }
  return (
    <Dialog title="Buat akun" onClose={onClose}>
      <form onSubmit={submit} className="grid gap-4">
        <label className="label">Peran
          <select value={role} onChange={event => setRole(event.target.value as Role)} className="field font-normal">
            {(["OFFICER", "MEMBER", "MANAGER", "AUDITOR"] as const).map(item => <option key={item} value={item}>{roleNames[item]}</option>)}
          </select>
        </label>
        {role !== "AUDITOR" && (
          <div className="grid gap-3 bg-bar p-3 sm:grid-cols-2">
            <label className="label">Cari anggota<input type="search" value={text} maxLength={80} onChange={event => setText(event.target.value)} placeholder="Nama atau nomor" className="field font-normal" /></label>
            <label className="label">Anggota
              <select value={memberId} required={role === "MEMBER"} className="field font-normal" onChange={event => {
                setMemberId(event.target.value);
                const member = members.find(item => item.id === Number(event.target.value));
                if (member) setName(member.name);
              }}>
                <option value="">{role === "MEMBER" ? "Pilih anggota" : "Bukan anggota"}</option>
                {members.map(member => <option key={member.id} value={member.id}>{member.number}, {member.name}</option>)}
              </select>
            </label>
          </div>
        )}
        <label className="label">Nama<input value={name} onChange={event => setName(event.target.value)} required maxLength={80} autoComplete="off" className="field font-normal" /></label>
        <label className="label">Email<input name="email" type="email" required maxLength={200} autoComplete="off" className="field font-normal" /></label>
        <Problem error={send.error} />
        <button className="button" disabled={send.isPending}>{send.isPending ? "Membuat…" : "Buat akun ini"}</button>
      </form>
    </Dialog>
  );
}

function Change({ account, what, onClose, onPassword }: { account: AccountRow; what: "password" | "active"; onClose: () => void; onPassword: (account: NewAccount) => void }) {
  const send = useSend<NewAccount | AccountRow>(`/accounts/${account.id}/${what}`);
  const [title, text, label] = what === "password"
    ? [`Atur ulang sandi ${account.name}?`, "Sandi lama langsung tidak berlaku. Kamu mendapat sandi sementara untuk diberikan ke pemilik akun.", "Buat sandi sementara"]
    : account.active
      ? [`Tutup akun ${account.name}?`, "Pemilik akun langsung keluar dan tidak bisa masuk lagi. Semua catatannya tetap ada.", "Tutup akun ini"]
      : [`Buka akun ${account.name}?`, "Pemilik akun bisa masuk lagi dengan kata sandi terakhirnya.", "Buka akun ini"];
  return (
    <Dialog title={title} onClose={onClose}>
      <div className="grid gap-4">
        <p>{text}</p>
        <Problem error={send.error} />
        <button type="button" className="button-stamp" disabled={send.isPending} onClick={() => send.mutate(what === "password" ? {} : { active: !account.active }, {
          onSuccess: result => "temporaryPassword" in result ? onPassword(result) : onClose(),
        })}>{label}</button>
      </div>
    </Dialog>
  );
}

function TemporaryPassword({ created, onClose }: { created: NewAccount; onClose: () => void }) {
  const [copied, setCopied] = useState(false);
  return (
    <Dialog title={`Sandi sementara ${created.account.name}`} onClose={onClose}>
      <div className="grid gap-4">
        <p>Berikan langsung ke orangnya. Sandi ini hanya ditampilkan sekali, dan harus diganti saat masuk.</p>
        <p className="border border-dashed border-plum bg-bar p-4 text-center font-mono text-2xl font-semibold tracking-wider break-all" data-testid="temporary-password">{created.temporaryPassword}</p>
        <button type="button" className="button" onClick={() => void navigator.clipboard.writeText(created.temporaryPassword).then(() => setCopied(true), () => setCopied(false))}>{copied ? "Sudah disalin" : "Salin sandi"}</button>
      </div>
    </Dialog>
  );
}
