import { useState, type CSSProperties, type FormEvent } from "react";
import { Link, useParams } from "react-router";
import { useUser } from "../components/session";
import { Dialog, Loaded, Page, Problem, Status } from "../components/ui";
import { useApi, useSend, type LoanView } from "../lib/api";
import { amount, day, methods, percent, rupiah } from "../lib/format";

type Action = "check" | "approve" | "reject" | "disburse" | "payments";

/** What this user may do now. The server checks the same rules again. */
function actionsFor(view: LoanView, role: string): Action[] {
  if (view.own) return [];
  const { status } = view.loan;
  if (role === "OFFICER") return status === "SUBMITTED" ? ["check", "reject"] : status === "APPROVED" ? ["disburse"] : status === "ACTIVE" ? ["payments"] : [];
  if (role === "MANAGER" && status === "CHECKED") return ["approve", "reject"];
  return [];
}

export function LoanPage() {
  const { id } = useParams();
  const user = useUser();
  const query = useApi<LoanView>(`/loans/${id}`);
  const [open, setOpen] = useState<Action | null>(null);
  return (
    <Page title={`Pinjaman #${id}`} actions={query.data && <Status value={query.data.loan.status} />}>
      <Loaded query={query}>{view => {
        const next = view.installments.find(item => item.paidOn === null);
        const labels: Record<Action, string> = {
          check: "Lolos pemeriksaan", approve: "Setujui pinjaman", reject: "Tolak", disburse: `Cairkan ${rupiah(view.loan.amount)}`,
          payments: next ? `Terima angsuran ke-${next.number}, ${rupiah(next.total)}` : "",
        };
        const actions = actionsFor(view, user.role);
        return (
          <div className="grid grid-cols-1 gap-8">
            <dl className="sheet grid gap-x-8 gap-y-3 p-5 sm:grid-cols-2">
              <Fact name="Peminjam">{user.role === "MEMBER" ? view.loan.memberName : <Link to={`/anggota/${view.loan.memberId}`} className="link">{view.loan.memberName}, {view.loan.memberNumber}</Link>}</Fact>
              <Fact name="Jumlah"><span className="font-mono text-xl font-semibold">{rupiah(view.loan.amount)}</span></Fact>
              <Fact name="Lama dan bunga">{view.loan.months} bulan, {methods[view.loan.method].toLowerCase()} {percent(view.rateBp)} per bulan</Fact>
              <Fact name="Keperluan">{view.purpose}</Fact>
            </dl>

            <section>
              <h2 className="mb-3">Tanda tangan</h2>
              <ol className="grid grid-cols-2 gap-3 lg:grid-cols-4">
                <Stamp row={0} title="Diajukan" step={view.submitted} />
                <Stamp row={1} title="Diperiksa" step={view.checked} />
                {view.rejected ? <Stamp row={2} title="Ditolak" step={view.rejected} /> : <>
                  <Stamp row={2} title="Disetujui" step={view.approved} />
                  <Stamp row={3} title="Dicairkan" step={view.disbursed} />
                </>}
              </ol>
            </section>

            {actions.length > 0 && (
              <div className="flex flex-wrap gap-3 rounded-[3px] bg-stamp-soft p-4">
                {actions.map(action => <button key={action} type="button" className={action === "reject" ? "button-quiet" : "button-stamp"} onClick={() => setOpen(action)}>{labels[action]}</button>)}
              </div>
            )}
            {view.own && user.role !== "MEMBER" && <p className="rounded-[3px] bg-stamp-soft p-4 font-medium">Ini pinjamanmu sendiri, jadi orang lain yang harus memprosesnya.</p>}

            {view.installments.length > 0 && (
              <section>
                <h2 className="mb-3">Jadwal angsuran</h2>
                <div className="sheet overflow-x-auto">
                  <table className="ledger">
                    <thead><tr><th>Jatuh tempo</th><th className="text-right">Pokok</th><th className="text-right">Bunga</th><th className="text-right">Denda</th><th className="text-right">Total</th><th>Status</th></tr></thead>
                    <tbody className="print">{view.installments.map(item => (
                      <tr key={item.number}>
                        <td className="whitespace-nowrap">{day(item.dueOn)}</td><td className="num">{amount(item.principal)}</td><td className="num">{amount(item.interest)}</td>
                        <td className="num">{item.penalty ? amount(item.penalty) : ""}</td><td className="num font-medium">{amount(item.total)}</td>
                        <td className="whitespace-nowrap">{item.paidOn ? `Dibayar ${day(item.paidOn)}` : item.daysLate > 0 ? <strong className="text-late">Telat {item.daysLate} hari</strong> : "Belum"}</td>
                      </tr>
                    ))}</tbody>
                  </table>
                </div>
              </section>
            )}
            {open && <ActionDialog key={open} action={open} label={labels[open]} view={view} due={next?.total ?? 0} onClose={() => setOpen(null)} />}
          </div>
        );
      }}</Loaded>
    </Page>
  );
}

const Fact = ({ name, children }: { name: string; children: React.ReactNode }) => <div><dt className="text-sm text-muted">{name}</dt><dd className="font-medium">{children}</dd></div>;

/** An empty box on the form until somebody signs. Then their stamp comes down on it. */
function Stamp({ title, step, row }: { title: string; step: LoanView["checked"]; row: number }) {
  if (!step) return <li className="grid min-h-36 place-content-center border border-dashed border-muted/60 p-3 text-center text-muted">Belum {title.toLowerCase()}</li>;
  return (
    <li className="grid min-h-36 content-start gap-2 border border-line bg-white p-3">
      <div style={{ "--row": row, rotate: `${[-4, 3, -2, 4][row]}deg` } as CSSProperties} className={`stamped mx-auto mt-1 w-fit rounded-xl border-[3px] px-4 py-1.5 text-center outline-1 -outline-offset-[7px] ${title === "Ditolak" ? "border-late text-late outline-late/50" : "border-stamp text-stamp outline-stamp/50"}`}>
        <p className="font-display text-xl font-bold">{title}</p>
        <p className="font-mono text-xs font-semibold">{day(step.on)}</p>
      </div>
      <p className="text-center font-semibold">{step.by}</p>
      {step.note && <p className="text-sm text-muted">{step.note}</p>}
    </li>
  );
}

function ActionDialog({ action, label, view, due, onClose }: { action: Action; label: string; view: LoanView; due: number; onClose: () => void }) {
  const send = useSend<LoanView>(`/loans/${view.loan.id}/${action}`);
  const field = action === "check" ? ["note", "Hasil pemeriksaan", "Misalnya: angsuran di bawah 30% gaji"] : action === "reject" ? ["reason", "Alasan penolakan", "Alasan ini bisa dibaca peminjam"] : null;
  const explain = {
    check: "Setelah ini, manajer yang memutuskan.", reject: "Pengajuan ini akan ditutup.",
    approve: `Kamu menyetujui pinjaman ${rupiah(view.loan.amount)} untuk ${view.loan.memberName}. Petugas yang akan mencairkannya.`,
    disburse: `Serahkan ${rupiah(view.loan.amount)} ke ${view.loan.memberName}, lalu catat di sini. Jurnalnya tidak bisa dihapus.`,
    payments: `Pastikan kamu sudah menerima ${rupiah(due)} dari ${view.loan.memberName}. Jurnalnya tidak bisa dihapus.`,
  }[action];

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const text = Object.fromEntries(new FormData(event.currentTarget));
    send.mutate(action === "payments" ? { amount: due } : text, { onSuccess: onClose });
  }
  return (
    <Dialog title={label} onClose={onClose}>
      <form onSubmit={submit} className="grid gap-4">
        <p>{explain}</p>
        {field && <label className="label">{field[1]}<textarea name={field[0]} required maxLength={500} rows={3} placeholder={field[2]} className="field font-normal" /></label>}
        <Problem error={send.error} />
        <button className="button-stamp" disabled={send.isPending}>{send.isPending ? "Menyimpan…" : action === "payments" ? "Uang sudah diterima" : label}</button>
      </form>
    </Dialog>
  );
}
