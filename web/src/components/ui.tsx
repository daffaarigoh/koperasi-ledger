import { useEffect, useRef, type ReactNode } from "react";
import type { ApiError, LoanRow } from "../lib/api";

export function Page({ title, intro, actions, children }: { title: string; intro?: ReactNode; actions?: ReactNode; children: ReactNode }) {
  useEffect(() => { document.title = `${title} — Koperasi Ledger`; }, [title]);
  return (
    <>
      <div className="mb-7 flex flex-wrap items-end justify-between gap-4">
        <div><h1>{title}</h1>{intro && <p className="mt-2 max-w-2xl text-muted">{intro}</p>}</div>
        {actions}
      </div>
      {children}
    </>
  );
}

/** Shows loading and error states, and the content once the data is there. */
export function Loaded<T>({ query, children }: { query: { data?: T; error: ApiError | null; refetch: () => unknown }; children: (data: T) => ReactNode }) {
  if (query.data !== undefined) return children(query.data);
  if (query.error) {
    return (
      <div role="alert" className="border border-late bg-late-soft p-5">
        <p className="font-semibold">{query.error.message}</p>
        <button type="button" className="button-quiet mt-3" onClick={() => query.refetch()}>Coba lagi</button>
      </div>
    );
  }
  return (
    <div role="status">
      <span className="sr-only">Memuat…</span>
      {[0, 1, 2, 3].map(row => <div key={row} className="h-12 border-b border-line odd:bg-bar motion-safe:animate-pulse" />)}
    </div>
  );
}

export const Empty = ({ children }: { children: ReactNode }) => <p className="sheet p-5 font-medium">{children}</p>;

export function Problem({ error }: { error: ApiError | null }) {
  return error && <p role="alert" className="bg-late-soft px-4 py-3 font-medium text-late">{error.message}</p>;
}

const statuses: Record<LoanRow["status"], [label: string, style: string]> = {
  SUBMITTED: ["Menunggu pemeriksaan", "border-muted text-ink"],
  CHECKED: ["Menunggu persetujuan", "border-stamp text-stamp"],
  APPROVED: ["Siap dicairkan", "border-stamp bg-stamp text-white"],
  ACTIVE: ["Berjalan", "border-plum bg-plum text-white"],
  PAID: ["Lunas", "border-plum bg-bar text-plum"],
  REJECTED: ["Ditolak", "border-muted bg-white text-muted line-through"],
};
export const statusLabel = (status: LoanRow["status"]) => statuses[status][0];
export function Status({ value }: { value: LoanRow["status"] }) {
  const [label, style] = statuses[value];
  return <span className={`inline-block rounded-[3px] border px-2 py-0.5 text-sm font-semibold whitespace-nowrap ${style}`}>{label}</span>;
}

/** A native dialog: it keeps keyboard focus inside and closes with Escape. */
export function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current!;
    dialog.showModal();
    return () => dialog.close();
  }, []);
  return (
    <dialog ref={ref} aria-label={title} onCancel={event => { event.preventDefault(); onClose(); }}
      className="m-auto w-[min(32rem,calc(100vw-2rem))] rounded-md border-[6px] border-double border-plum/70 bg-white p-5 text-ink backdrop:bg-plum-dark/70 sm:p-6">
      <div className="mb-4 flex items-start justify-between gap-4">
        <h2>{title}</h2>
        <button type="button" onClick={onClose} className="button-quiet -mt-2">Tutup</button>
      </div>
      {children}
    </dialog>
  );
}

export function Pager({ page, pages, onChange }: { page: number; pages: number; onChange: (page: number) => void }) {
  if (pages < 2) return null;
  return (
    <nav aria-label="Halaman" className="mt-4 flex items-center justify-between gap-3">
      <button type="button" className="button-quiet" disabled={page === 0} onClick={() => onChange(page - 1)}>Lebih baru</button>
      <span className="text-sm">Halaman {page + 1} dari {pages}</span>
      <button type="button" className="button-quiet" disabled={page + 1 >= pages} onClick={() => onChange(page + 1)}>Lebih lama</button>
    </nav>
  );
}
