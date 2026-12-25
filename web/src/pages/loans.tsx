import { useSearchParams } from "react-router";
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
      <Loaded query={query}>{data => (
        <>
          <div role="group" aria-label="Status" className="mb-4 flex flex-wrap gap-2">
            {[undefined, ...filters].map(item => (
              <button key={item ?? "all"} type="button" aria-pressed={item === status} onClick={() => setSearch(item ? { status: item } : {})}
                className="button-quiet px-3 text-sm aria-pressed:bg-green aria-pressed:text-white">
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
