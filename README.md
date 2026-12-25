# Koperasi Ledger

[Bahasa Indonesia](README.id.md)

Savings and loans for an employee cooperative, with books you can trace. Every rupiah is written as a balanced journal entry, and no single person can take a loan from request to cash.

![The passbook of a member, drawn like a banknote](docs/images/buku.png)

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
| Officer | Register members, record deposits, withdrawals, and installments, check loans, pay out approved loans |
| Manager | Approve or reject loans, reverse entries, read all reports, open and close accounts |
| Auditor | Read the journal, reports, and audit trail, without any way to change them |

## Screens

| A loan and its signatures | Trial balance |
|---|---|
| ![A loan with the stamps of the officer and the manager](docs/images/pinjaman.png) | ![Trial balance](docs/images/neraca.png) |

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

Open <http://127.0.0.1:8090>. The first build downloads everything and can take several minutes.

A new installation is empty. The first page asks for the name of the cooperative, its opening cash, and the manager's account, and it works only once. After that:

1. The manager creates accounts for officers and auditors under **Akun**. Every new account gets a temporary password that must be replaced at the first sign-in.
2. An officer registers members under **Anggota** and records their first deposit.
3. The manager gives members an account, so they can see their passbook and request a loan.

Set `POSTGRES_PASSWORD` in `.env` before the first start, and `SECURE_COOKIES=true` once the site runs over HTTPS. The API description is at <http://127.0.0.1:8090/v3/api-docs>.

## Built with

Java 25, Spring Boot 4, Spring Security, PostgreSQL 18, Flyway, React 19, TypeScript, TanStack Query, NumberFlow, and Tailwind CSS. The banknote patterns are drawn from formulas, so there are no picture files behind them.

The reasons behind the main choices are in [docs/keputusan.md](docs/keputusan.md) (Indonesian).

## Tests

- 84 server tests against a real PostgreSQL, started by Testcontainers. They check that debit equals credit after 400 random transactions, that 20 simultaneous withdrawals never overdraw, that the same request sent 10 times at once is recorded once, that the first setup works exactly once, and every endpoint against every role.
- Installment schedules are compared with numbers worked out by hand, plus 5,000 random loans that must add up exactly.
- 13 browser tests on phone and desktop sizes, including the first setup and one loan that goes from request to paid off with three different people.

```sh
./mvn.sh test                 # server, with Java 25 inside Docker
cd web && npm ci
npm run lint && npm run typecheck && npm test
npx playwright install chromium
npm run test:setup            # needs the app running on an empty database
npm run test:e2e              # needs sample data, see below
```

For the browser tests, start on an empty database with a password of your own choice. This fills it with fictional people and six months of transactions. Without `SAMPLE_PASSWORD`, nothing is ever filled in.

```sh
export SAMPLE_PASSWORD=choose-your-own
docker compose up -d --build --wait
```

## Limits

- The people and amounts in the pictures are sample data. The app does not move real money and does not claim to follow a specific accounting standard.
- There is no email: a manager hands over temporary passwords in person.
- Installments are paid in full, one at a time. Partial payments and early payoff with less interest are not supported.
- A disbursement cannot be reversed.
- Sessions live in memory, so a restart signs everyone out.
