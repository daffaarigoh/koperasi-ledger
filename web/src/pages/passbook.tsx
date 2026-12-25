import { Link } from "react-router";
import { Balances, LoanList, Movements, StatementForm } from "../components/passbook";
import { Loaded, Page } from "../components/ui";
import { useApi, type MemberView } from "../lib/api";

export function PassbookPage() {
  const query = useApi<MemberView>("/me/member");
  return (
    <Page title="Buku tabungan" actions={<Link to="/ajukan" className="button">Ajukan pinjaman</Link>}>
      <Loaded query={query}>{data => (
        <div className="grid grid-cols-1 gap-8">
          <Balances balances={data.balances} />
          <section><h2 className="mb-3">Pinjaman</h2><LoanList loans={data.loans} empty="Kamu tidak punya pinjaman." /></section>
          <section><h2 className="mb-3">Transaksi terakhir</h2><Movements movements={data.movements} /></section>
          <section><h2 className="mb-3">Rekening koran</h2><StatementForm path="/me/statement.pdf" /></section>
        </div>
      )}</Loaded>
    </Page>
  );
}
