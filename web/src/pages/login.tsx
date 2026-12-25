import { useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, ApiError, type User } from "../lib/api";
import { Problem } from "../components/ui";

const demo = [["Anggota", "anggota@demo.test"], ["Petugas", "petugas@demo.test"], ["Manajer", "manajer@demo.test"], ["Auditor", "auditor@demo.test"]] as const;

export function LoginPage() {
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [error, setError] = useState<ApiError | null>(null);
  const [sending, setSending] = useState(false);
  const [email, setEmail] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSending(true);
    setError(null);
    try {
      const user = await api<User>("/auth/login", Object.fromEntries(new FormData(event.currentTarget)));
      queries.clear();
      queries.setQueryData(["/auth/me"], user);
      navigate("/", { replace: true });
    } catch (caught) {
      setError(caught as ApiError);
      setSending(false);
    }
  }

  return (
    <main className="grid min-h-dvh lg:grid-cols-[1.1fr_1fr]">
      <section className="on-green flex flex-col justify-end bg-green p-6 text-white sm:p-12">
        <div aria-hidden="true" className="mb-10 hidden flex-1 bg-[repeating-linear-gradient(var(--color-green-dark)_0_2.5rem,transparent_2.5rem_5rem)] lg:block" />
        <h1 className="text-4xl sm:text-5xl">Koperasi Ledger</h1>
        <p className="mt-3 max-w-md text-lg">Setiap rupiah tercatat dua sisi. Setiap pinjaman ditandatangani lebih dari satu orang.</p>
      </section>
      <section className="flex items-center p-6 sm:p-12">
        <div className="mx-auto w-full max-w-sm">
          <h2 className="text-2xl">Masuk</h2>
          <form onSubmit={submit} className="mt-5 grid gap-4">
            <label className="label">Email<input name="email" type="email" required autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} className="field font-normal" /></label>
            <label className="label">Kata sandi<input name="password" type="password" required autoComplete="current-password" className="field font-normal" /></label>
            <Problem error={error} />
            <button className="button" disabled={sending}>{sending ? "Sebentar…" : "Masuk"}</button>
          </form>
          <div className="mt-8 border-t border-line pt-5">
            <p className="font-medium">Akun demo, kata sandi <code className="font-mono">demo1234</code></p>
            <div className="mt-3 grid grid-cols-2 gap-2">
              {demo.map(([role, address]) => <button key={role} type="button" className="button-quiet" onClick={() => setEmail(address)}>{role}</button>)}
            </div>
            <p className="mt-4 text-sm text-muted">Koperasi, orang, dan uang di sini fiktif.</p>
          </div>
        </div>
      </section>
    </main>
  );
}
