import "@fontsource-variable/bodoni-moda/opsz.css";
import "@fontsource/ibm-plex-sans/400.css";
import "@fontsource/ibm-plex-sans/500.css";
import "@fontsource/ibm-plex-sans/600.css";
import "@fontsource/ibm-plex-mono/400.css";
import "@fontsource/ibm-plex-mono/600.css";
import "./index.css";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode, type ReactNode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Link, Navigate, Route, Routes } from "react-router";
import { Session, useUser } from "./components/session";
import { Shell } from "./components/shell";
import { Loaded, Page } from "./components/ui";
import { ApiError, useApi, type Role, type User } from "./lib/api";
import { AccountsPage } from "./pages/accounts";
import { ApplyPage } from "./pages/apply";
import { JournalPage } from "./pages/journal";
import { LoanPage } from "./pages/loan";
import { LoansPage } from "./pages/loans";
import { LoginPage } from "./pages/login";
import { MemberPage } from "./pages/member";
import { MembersPage } from "./pages/members";
import { PassbookPage } from "./pages/passbook";
import { FirstPasswordPage, PasswordPage } from "./pages/password";
import { SetupPage } from "./pages/setup";
import { ArrearsPage, AuditPage, TrialBalancePage } from "./pages/reports";

const queries = new QueryClient({
  defaultOptions: { queries: { retry: (count, error) => count < 2 && !(error instanceof ApiError && error.status >= 400 && error.status < 500), staleTime: 5_000 } },
});

function SignedIn() {
  const query = useApi<User>("/auth/me");
  if (query.error?.status === 401) return <Navigate to="/masuk" replace />;
  return <Loaded query={query}>{user => <Session value={user}>{user.mustChangePassword ? <FirstPasswordPage /> : <Shell />}</Session>}</Loaded>;
}

function Home() {
  return <Navigate to={useUser().role === "MEMBER" ? "/buku" : "/pinjaman"} replace />;
}

/** Hides pages the role cannot use. The server decides what data it really gets. */
function Only({ roles, children }: { roles: Role[]; children: ReactNode }) {
  return roles.includes(useUser().role) ? children : <Page title="Bukan untuk peranmu">Halaman ini tidak tersedia untuk akunmu. <Link to="/" className="link">Kembali ke awal</Link></Page>;
}
const staff: Role[] = ["OFFICER", "MANAGER", "AUDITOR"];
const books: Role[] = ["MANAGER", "AUDITOR"];

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queries}>
      <BrowserRouter>
        <Routes>
          <Route path="/masuk" element={<LoginPage />} />
          <Route path="/mulai" element={<SetupPage />} />
          <Route element={<SignedIn />}>
            <Route index element={<Home />} />
            <Route path="/buku" element={<PassbookPage />} />
            <Route path="/ajukan" element={<ApplyPage />} />
            <Route path="/pinjaman" element={<Only roles={staff}><LoansPage /></Only>} />
            <Route path="/pinjaman/:id" element={<LoanPage />} />
            <Route path="/anggota" element={<Only roles={staff}><MembersPage /></Only>} />
            <Route path="/anggota/:id" element={<Only roles={staff}><MemberPage /></Only>} />
            <Route path="/tunggakan" element={<Only roles={staff}><ArrearsPage /></Only>} />
            <Route path="/jurnal" element={<Only roles={books}><JournalPage /></Only>} />
            <Route path="/neraca" element={<Only roles={books}><TrialBalancePage /></Only>} />
            <Route path="/audit" element={<Only roles={books}><AuditPage /></Only>} />
            <Route path="/akun" element={<Only roles={["MANAGER"]}><AccountsPage /></Only>} />
            <Route path="/sandi" element={<PasswordPage />} />
            <Route path="*" element={<Page title="Halaman tidak ada">Alamat ini tidak ditemukan. <Link to="/" className="link">Kembali ke awal</Link></Page>} />
          </Route>
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
);
