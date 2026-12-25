import { useMutation } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { Navigate } from "react-router";
import { Entrance } from "../components/entrance";
import { Loaded, Problem } from "../components/ui";
import { api, useApi, useSignIn, type ApiError, type SetupState } from "../lib/api";
import { rupiah } from "../lib/format";

/** Shown once, on a new installation: names the cooperative and creates its first manager. */
export function SetupPage() {
  const state = useApi<SetupState>("/setup");
  const signIn = useSignIn("/auth/login");
  const [capital, setCapital] = useState("");
  const create = useMutation<SetupState, ApiError, Record<string, FormDataEntryValue>>({
    mutationFn: body => api<SetupState>("/setup", { ...body, capital: Number(body.capital) }),
    onSuccess: (_, body) => signIn.mutate({ email: body.email, password: body.password }),
  });
  const busy = create.isPending || create.isSuccess;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    create.mutate(Object.fromEntries(new FormData(event.currentTarget)));
  }
  return (
    <Entrance title="Siapkan koperasi" name="Buka buku pertama" line="Beri nama koperasimu dan buat akun manajer. Langkah ini hanya sekali.">
      <Loaded query={state}>{({ needed }) => !needed && !busy ? <Navigate to="/masuk" replace /> : (
        <form onSubmit={submit} className="grid gap-4">
          <h2 className="mb-1 text-4xl">Siapkan koperasi</h2>
          <label className="label">Nama koperasi<input name="cooperative" required maxLength={80} autoComplete="organization" className="field font-normal" /></label>
          <label className="label">Modal awal di kas (Rp)
            <input name="capital" type="number" required min={0} max={100_000_000_000} step={1} value={capital} onChange={event => setCapital(event.target.value)} className="field font-mono font-normal" />
            <span className="text-sm font-normal text-muted">{Number(capital) > 0 ? `${rupiah(Number(capital))} menjadi jurnal pertama.` : "Isi 0 kalau belum ada."}</span>
          </label>
          <fieldset className="mt-2 grid gap-4 border-t border-line pt-4">
            <legend className="font-display text-xl font-semibold">Akun manajer</legend>
            <label className="label">Nama<input name="name" required maxLength={80} autoComplete="name" className="field font-normal" /></label>
            <label className="label">Email<input name="email" type="email" required maxLength={200} autoComplete="email" className="field font-normal" /></label>
            <label className="label">Kata sandi<input name="password" type="password" required minLength={8} maxLength={72} autoComplete="new-password" className="field font-normal" /><span className="text-sm font-normal text-muted">Paling sedikit 8 karakter</span></label>
          </fieldset>
          <Problem error={create.error ?? signIn.error} />
          <button className="button" disabled={busy}>{busy ? "Menyiapkan…" : "Buka koperasi"}</button>
        </form>
      )}</Loaded>
    </Entrance>
  );
}
