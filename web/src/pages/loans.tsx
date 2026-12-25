import { Link, useSearchParams } from "react-router";
import { useUser } from "../components/session";
import { LoanList } from "../components/passbook";
import { Loaded, Page, statusLabel } from "../components/ui";
import { useApi, type LoanRow } from "../lib/api";

const filters = ["SUBMITTED", "CHECKED", "APPROVED", "ACTIVE", "PAID", "REJECTED"] as const;

export function LoansPage() {
  const [search, setSearch] = useSearchParams();
  const status = filters.find(item => item === search.get("status"));
  const query = useApi<LoanRow[]>("/loans");
  return (
    <Page title="Pinjaman" intro="Petugas memeriksa, manajer menyetujui, petugas mencairkan.">
      <Loaded query={query}>{data => data.length === 0 ? <FirstSteps /> : (
        <>
          <div role="group" aria-label="Status" className="mb-4 flex flex-wrap gap-2">
            {[undefined, ...filters].map(item => (
              <button key={item ?? "all"} type="button" aria-pressed={item === status} onClick={() => setSearch(item ? { status: item } : {})}
                className="button-quiet px-3 text-sm aria-pressed:bg-plum aria-pressed:text-white">
                {item ? statusLabel(item) : "Semua"} ({item ? data.filter(loan => loan.status === item).length : data.length})
              </button>
            ))}
          </div>
          <LoanList showMember loans={status ? data.filter(loan => loan.status === status) : data} empty="Tidak ada pinjaman dengan status ini." />
        </>
      )}</Loaded>
    </Page>
  );
}

/** A new cooperative has no loans yet, so this page says what has to happen first. */
function FirstSteps() {
  const manager = useUser().role === "MANAGER";
  return (
    <section className="sheet p-5 sm:p-7">
      <h2>Belum ada pinjaman</h2>
      <ol className="print mt-4 grid gap-3">
        {[
          <>Manajer membuat akun petugas{manager && <> di halaman <Link to="/akun" className="link">Akun</Link></>}.</>,
          <>Petugas mendaftarkan anggota di halaman <Link to="/anggota" className="link">Anggota</Link> dan mencatat simpanan pokoknya.</>,
          "Manajer membuat akun untuk anggota, supaya mereka bisa melihat buku tabungan dan mengajukan pinjaman.",
        ].map((step, i) => <li key={i} className="flex gap-4"><span aria-hidden="true" className="font-display text-2xl leading-6 font-semibold text-plum">{i + 1}</span><span>{step}</span></li>)}
      </ol>
    </section>
  );
}
