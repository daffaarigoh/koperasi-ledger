import { useState, type FormEvent } from "react";
import { Entrance } from "../components/entrance";
import { useUser } from "../components/session";
import { Page, Problem } from "../components/ui";
import { ApiError, useSignIn } from "../lib/api";

function PasswordForm({ currentLabel, onDone }: { currentLabel: string; onDone?: () => void }) {
  const save = useSignIn("/auth/password", onDone);
  const [different, setDifferent] = useState(false);
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const { current, password, again } = Object.fromEntries(new FormData(event.currentTarget)) as Record<string, string>;
    setDifferent(password !== again);
    if (password === again) save.mutate({ current, password });
  }
  return (
    <form onSubmit={submit} className="grid gap-4">
      <label className="label">{currentLabel}<input name="current" type="password" required maxLength={200} autoComplete="current-password" className="field font-normal" /></label>
      <label className="label">Kata sandi baru<input name="password" type="password" required minLength={8} maxLength={72} autoComplete="new-password" className="field font-normal" /><span className="text-sm font-normal text-muted">Paling sedikit 8 karakter</span></label>
      <label className="label">Ulangi kata sandi baru<input name="again" type="password" required maxLength={72} autoComplete="new-password" className="field font-normal" /></label>
      <Problem error={different ? new ApiError(0, "Kedua kata sandi baru tidak sama.") : save.error} />
      <button className="button" disabled={save.isPending}>{save.isPending ? "Menyimpan…" : "Simpan kata sandi"}</button>
    </form>
  );
}

export function PasswordPage() {
  const [done, setDone] = useState(false);
  return (
    <Page title="Ganti kata sandi" intro="Setelah diganti, akunmu keluar dari semua perangkat lain.">
      <div className="sheet max-w-md p-5">
        {done ? <p role="status" className="font-medium">Kata sandi baru sudah tersimpan.</p> : <PasswordForm currentLabel="Kata sandi sekarang" onDone={() => setDone(true)} />}
      </div>
    </Page>
  );
}

/** The only page someone with a temporary password can use. */
export function FirstPasswordPage() {
  const user = useUser();
  return (
    <Entrance title="Buat kata sandi" name={`Halo, ${user.name}`} line="Kata sandi dari manajer hanya untuk masuk pertama kali. Buat yang baru, yang hanya kamu tahu.">
      <h2 className="mb-6 text-4xl">Buat kata sandi</h2>
      <PasswordForm currentLabel="Kata sandi sementara" />
    </Entrance>
  );
}
