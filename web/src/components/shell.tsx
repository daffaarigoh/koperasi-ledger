import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { Link, NavLink, Outlet, useLocation } from "react-router";
import { api, useApi, type SetupState } from "../lib/api";
import { WaveBand } from "./guilloche";
import { useUser } from "./session";
import { roleNames } from "../lib/format";

export function Shell() {
  const user = useUser();
  const queries = useQueryClient();
  const { pathname } = useLocation();
  const tabs = useRef<HTMLElement>(null);
  const cooperative = useApi<SetupState>("/setup").data?.cooperative ?? "Koperasi Ledger";
  const staff = user.role !== "MEMBER";
  const books = user.role === "MANAGER" || user.role === "AUDITOR";
  const links: [string, string][] = [
    ...(staff ? [["/pinjaman", "Pinjaman"], ["/anggota", "Anggota"], ["/tunggakan", "Tunggakan"]] as [string, string][] : []),
    ...(books ? [["/jurnal", "Jurnal"], ["/neraca", "Neraca saldo"], ["/audit", "Jejak audit"]] as [string, string][] : []),
    ...(user.role === "MANAGER" ? [["/akun", "Akun"]] as [string, string][] : []),
    ...(user.memberId !== null ? [["/buku", staff ? "Buku saya" : "Buku tabungan"], ["/ajukan", "Ajukan pinjaman"]] as [string, string][] : []),
  ];

  // On a phone the open tab may be outside the visible part of the row.
  useEffect(() => { tabs.current?.querySelector("[aria-current=page]")?.scrollIntoView({ block: "nearest", inline: "center" }); }, [pathname]);

  async function signOut() {
    await api("/auth/logout", {}).catch(() => {});
    queries.clear();
    window.location.assign("/masuk");
  }

  return (
    <div className="min-h-dvh overflow-x-clip">
      <a href="#isi" className="sr-only focus:not-sr-only focus:absolute focus:z-10 focus:bg-white focus:p-3">Langsung ke isi</a>
      <header className="on-plum relative bg-plum text-white">
        <WaveBand className="absolute inset-0 text-rose/25" />
        <div className="relative mx-auto max-w-6xl px-4 sm:px-8">
          <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-1 pt-4 pb-3 sm:pt-6 sm:pb-5">
            <Link to="/" className="font-display text-2xl leading-tight font-semibold sm:text-3xl">{cooperative}</Link>
            <div className="flex items-center gap-1 text-sm">
              <p className="mr-2"><span className="font-semibold">{user.name}</span>, {roleNames[user.role].toLowerCase()}</p>
              <NavLink to="/sandi" className="flex min-h-11 items-center px-2 underline underline-offset-4">Ganti sandi</NavLink>
              <button type="button" onClick={signOut} className="min-h-11 px-2 underline underline-offset-4">Keluar</button>
            </div>
          </div>
          <nav ref={tabs} aria-label="Utama" className="-mx-4 flex gap-1 overflow-x-auto px-4 pt-1 [scrollbar-width:none] sm:mx-0 sm:px-0">
            {links.map(([to, label]) => (
              <NavLink key={to} to={to} className="flex min-h-11 items-center rounded-t-md bg-plum-dark/70 px-4 font-medium whitespace-nowrap transition-colors hover:bg-plum-dark aria-[current=page]:bg-paper aria-[current=page]:font-semibold aria-[current=page]:text-plum">{label}</NavLink>
            ))}
          </nav>
        </div>
      </header>
      <main id="isi" className="mx-auto max-w-6xl min-w-0 px-4 py-7 sm:px-8 sm:py-11"><Outlet /></main>
    </div>
  );
}
