import { useQueryClient } from "@tanstack/react-query";
import { NavLink, Outlet } from "react-router";
import { api } from "../lib/api";
import { useUser } from "./session";

const roleNames = { MEMBER: "Anggota", OFFICER: "Petugas", MANAGER: "Manajer", AUDITOR: "Auditor" };

export function Shell() {
  const user = useUser();
  const queries = useQueryClient();
  const staff = user.role !== "MEMBER";
  const books = user.role === "MANAGER" || user.role === "AUDITOR";
  const links: [string, string][] = [
    ...(staff ? [["/pinjaman", "Pinjaman"], ["/anggota", "Anggota"], ["/tunggakan", "Tunggakan"]] as [string, string][] : []),
    ...(books ? [["/jurnal", "Jurnal"], ["/neraca", "Neraca saldo"], ["/audit", "Jejak audit"]] as [string, string][] : []),
    ...(user.memberId !== null ? [["/buku", staff ? "Buku saya" : "Buku tabungan"], ["/ajukan", "Ajukan pinjaman"]] as [string, string][] : []),
  ];

  async function signOut() {
    await api("/auth/logout", {}).catch(() => {});
    queries.clear();
    window.location.assign("/masuk");
  }

  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[15rem_1fr]">
      <a href="#isi" className="sr-only focus:not-sr-only focus:absolute focus:z-10 focus:bg-white focus:p-3">Langsung ke isi</a>
      <header className="on-green bg-green text-white lg:sticky lg:top-0 lg:flex lg:h-dvh lg:flex-col">
        <div className="flex items-center justify-between gap-3 px-4 pt-3 lg:block lg:px-6 lg:pt-7">
          <p className="text-xl leading-tight font-semibold">Koperasi Ledger</p>
          <div className="text-right text-sm lg:mt-4 lg:text-left"><p className="font-semibold">{user.name}</p><p>{roleNames[user.role]}</p></div>
        </div>
        <nav aria-label="Utama" className="mt-2 flex overflow-x-auto px-1 lg:mt-6 lg:flex-1 lg:flex-col lg:overflow-visible lg:px-3">
          {links.map(([to, label]) => (
            <NavLink key={to} to={to} className="px-3 py-3 font-medium whitespace-nowrap hover:bg-green-dark aria-[current=page]:bg-paper aria-[current=page]:text-green-dark">{label}</NavLink>
          ))}
          <button type="button" onClick={signOut} className="px-3 py-3 text-left font-medium whitespace-nowrap hover:bg-green-dark lg:mt-auto lg:mb-4">Keluar</button>
        </nav>
      </header>
      <main id="isi" className="min-w-0 px-4 py-6 sm:px-8 sm:py-9"><div className="mx-auto max-w-5xl"><Outlet /></div></main>
    </div>
  );
}
