import { useEffect, type ReactNode } from "react";
import { Rosette } from "./guilloche";

/** The pages people see before they are inside: signing in, the first setup, and a new password. */
export function Entrance({ title, name, line, children }: { title: string; name: string; line: string; children: ReactNode }) {
  useEffect(() => { document.title = `${title} — Koperasi Ledger`; }, [title]);
  return (
    <main className="grid min-h-dvh lg:grid-cols-[1.15fr_1fr]">
      <section className="on-plum relative isolate flex min-h-64 flex-col justify-end overflow-hidden bg-plum p-6 text-white sm:p-12">
        <Rosette lineWidth={.6} className="absolute top-[30%] left-1/2 -z-10 w-[38rem] max-w-none -translate-x-1/2 -translate-y-1/2 text-rose/60 lg:top-[40%] lg:w-[min(58rem,95%)]" />
        <div aria-hidden="true" className="absolute inset-x-0 bottom-0 -z-10 h-2/3 bg-linear-to-t from-plum via-plum/85 to-transparent" />
        <h1 className="text-5xl sm:text-6xl xl:text-7xl">{name}</h1>
        <p className="mt-3 max-w-md text-lg">{line}</p>
      </section>
      <section className="flex items-center p-6 sm:p-12"><div className="mx-auto w-full max-w-md">{children}</div></section>
    </main>
  );
}
