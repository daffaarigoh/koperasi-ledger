# Portfolio entry

**Title:** Koperasi Ledger

**Problem**
- ID: Koperasi kecil sering mencatat keuangan di spreadsheet. Angka lama bisa diubah siapa saja, dan satu orang bisa menyetujui sekaligus mencairkan pinjaman.
- EN: Small cooperatives often keep their books in a spreadsheet. Anyone can change old numbers, and one person can both approve and pay out a loan.

**Approach**
- ID: Setiap transaksi menjadi jurnal dua sisi yang hanya bisa ditambah. PostgreSQL sendiri menolak jurnal yang tidak seimbang atau diubah. Pemeriksa dan penyetuju pinjaman harus orang berbeda.
- EN: Every transaction becomes a two-sided journal entry that can only be added. PostgreSQL itself refuses entries that do not balance or are changed. Checking and approving a loan takes two different people.

**Result**
- ID: Alur pinjaman lengkap untuk empat peran, dengan 72 tes server, termasuk 20 penarikan bersamaan yang tidak pernah membuat saldo minus.
- EN: A complete loan flow for four roles, with 72 server tests, including 20 simultaneous withdrawals that never overdraw.

**Tags:** Java, Spring Boot, React, PostgreSQL

**Flowchart steps**

| # | ID | EN |
|---|---|---|
| 1 | Anggota mengajukan pinjaman | Member requests a loan |
| 2 | Petugas memeriksa | Officer checks it |
| 3 | Manajer menyetujui | Manager approves it |
| 4 | Petugas mencairkan | Officer pays it out |
| 5 | Jurnal seimbang tersimpan | Balanced entry is saved |
| 6 | Anggota mengangsur sampai lunas | Member pays until it is paid off |

Branches: fails the check or is not approved → rejected with a reason. Wrong entry → the manager adds a reversal.

**Screenshot:** `docs/images/pinjaman.png` (1600×900)

**Limits to state:** the cooperative, its members, and the money are fictional.
