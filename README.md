# Koperasi Ledger

[Bahasa Indonesia](README.id.md)

Savings and loans for an employee cooperative, with books you can trace. Every rupiah is written as a balanced journal entry, and no single person can take a loan from request to cash.

![A loan with the signatures of the officer and the manager](docs/images/pinjaman.png)

## The problem

Many small cooperatives in Indonesia keep their books in a spreadsheet. Anyone with the file can change an old number, and one person can approve and pay out the same loan. When the cash does not match, nobody can say why.

This app fixes that in three ways:

- **Entries can only be added.** PostgreSQL refuses every update and delete on the journal and the audit trail. Mistakes are corrected with a reversal entry.
- **Different people sign.** The person who checks a loan cannot approve it, and staff cannot process their own money.
- **Nothing happens twice.** Pressing a button again after a lost connection does not record the payment twice.

## How a loan works

```mermaid
flowchart LR
  A([Member applies]) --> B{Officer checks}
  B -->|passes| C{Manager decides}
  B -->|fails| X([Rejected])
  C -->|rejects| X
  C -->|approves| D[Officer disburses]
  D --> E[(Balanced journal entry)]
  D --> F[Member pays installments]
  F --> E
  F -->|last one paid| G([Paid off])
  M[Manager reverses a mistake] --> E
```

| Role | Can do |
|---|---|
| Member | See savings and installments, simulate and request a loan, download a PDF statement |
| Officer | Record deposits, withdrawals, and installments, check loans, pay out approved loans |
| Manager | Approve or reject loans, reverse entries, read all reports |
| Auditor | Read the journal, reports, and audit trail, without any way to change them |

## Screens

| Journal | Trial balance |
|---|---|
| ![Journal](docs/images/jurnal.png) | ![Trial balance](docs/images/neraca.png) |

| Loans | Passbook on a phone |
|---|---|
| ![Loans](docs/images/daftar-pinjaman.png) | <img src="docs/images/ponsel-buku.png" alt="Passbook on a phone" width="260"> |

## Run it

You only need Docker.

```sh
git clone https://github.com/daffaarigoh/koperasi-ledger.git
cd koperasi-ledger
docker compose up --build
```

Open <http://127.0.0.1:8090>. The first build downloads everything and can take several minutes. The database is filled with 40 fictional members and six months of transactions.

| Role | Email | Password |
|---|---|---|
| Member | `anggota@demo.test` | `demo1234` |
| Member without a loan | `anggota2@demo.test` | `demo1234` |
| Officer | `petugas@demo.test` | `demo1234` |
| Manager | `manajer@demo.test` | `demo1234` |
| Auditor | `auditor@demo.test` | `demo1234` |

To start over with fresh data: `docker compose down -v`. The API description is at <http://127.0.0.1:8090/v3/api-docs>.

## Built with

Java 25, Spring Boot 4, Spring Security, PostgreSQL 18, Flyway, React 19, TypeScript, TanStack Query, and Tailwind CSS.

The reasons behind the main choices are in [docs/keputusan.md](docs/keputusan.md) (Indonesian).

## Tests

- 72 server tests against a real PostgreSQL, started by Testcontainers. They check that debit equals credit after 400 random transactions, that 20 simultaneous withdrawals never overdraw, that the same request sent 10 times at once is recorded once, and every endpoint against every role.
- Installment schedules are compared with numbers worked out by hand, plus 5,000 random loans that must add up exactly.
- 10 browser tests on phone and desktop sizes, including one loan that goes from request to paid off with three different people.

```sh
./mvn.sh test                 # server, with Java 25 inside Docker
cd web && npm ci
npm run lint && npm run typecheck && npm test
npx playwright install chromium && npm run test:e2e   # needs the app running
```

## Limits

- The cooperative, the people, and the money are fictional. The app does not move real money and does not claim to follow a specific accounting standard.
- New members, new accounts, and password changes have no page yet.
- Installments are paid in full, one at a time. Partial payments and early payoff with less interest are not supported.
- A disbursement cannot be reversed.
- Sessions live in memory, so a restart signs everyone out.
