import { useState, type FormEvent } from "react";
import { Navigate } from "react-router";
import { Entrance } from "../components/entrance";
import { Problem } from "../components/ui";
import { useApi, useSignIn, type SetupState } from "../lib/api";

export function LoginPage() {
  const setup = useApi<SetupState>("/setup").data;
  const signIn = useSignIn("/auth/login");
  const [shown, setShown] = useState(false);
  if (setup?.needed) return <Navigate to="/mulai" replace />;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    signIn.mutate(Object.fromEntries(new FormData(event.currentTarget)));
  }
  return (
    <Entrance title="Masuk" name={setup?.cooperative ?? "Koperasi Ledger"} line="Setiap rupiah tercatat dua sisi. Setiap pinjaman ditandatangani lebih dari satu orang.">
      <h2 className="text-4xl">Masuk</h2>
      <form onSubmit={submit} className="mt-6 grid gap-4">
        <label className="label">Email<input name="email" type="email" required autoComplete="email" className="field font-normal" /></label>
        <label className="label">Kata sandi<input name="password" type={shown ? "text" : "password"} required autoComplete="current-password" className="field font-normal" /></label>
        <label className="flex min-h-11 items-center gap-3"><input type="checkbox" checked={shown} onChange={event => setShown(event.target.checked)} className="size-4 accent-plum" />Tampilkan kata sandi</label>
        <Problem error={signIn.error} />
        <button className="button" disabled={signIn.isPending}>{signIn.isPending ? "Sebentar…" : "Masuk"}</button>
      </form>
      <p className="mt-6 text-muted">Belum punya akun atau lupa kata sandi? Hubungi manajer koperasimu.</p>
    </Entrance>
  );
}
