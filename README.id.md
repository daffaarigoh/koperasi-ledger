# Koperasi Ledger

[English](README.md)

Simpan pinjam koperasi karyawan dengan pembukuan yang bisa ditelusuri. Setiap rupiah ditulis sebagai jurnal yang seimbang, dan tidak ada satu orang pun yang bisa membawa pinjaman dari pengajuan sampai uang cair sendirian.

![Pinjaman dengan tanda tangan petugas dan manajer](docs/images/pinjaman.png)

## Masalahnya

Banyak koperasi kecil mencatat keuangan di spreadsheet. Siapa pun yang punya filenya bisa mengubah angka lama, dan satu orang bisa menyetujui sekaligus mencairkan pinjaman yang sama. Saat uang kas tidak cocok, tidak ada yang tahu sebabnya.

Aplikasi ini mengatasinya dengan tiga cara:

- **Jurnal hanya bisa ditambah.** PostgreSQL menolak semua perubahan dan penghapusan pada jurnal dan jejak audit. Kesalahan dibetulkan dengan jurnal pembalik.
- **Yang menandatangani harus orang berbeda.** Pemeriksa pinjaman tidak bisa menyetujuinya, dan pengurus tidak bisa memproses uangnya sendiri.
- **Tidak ada yang tercatat dua kali.** Menekan tombol lagi setelah internet putus tidak membuat pembayaran ganda.

## Alur pinjaman

```mermaid
flowchart LR
  A([Anggota mengajukan]) --> B{Petugas memeriksa}
  B -->|lolos| C{Manajer memutuskan}
  B -->|tidak lolos| X([Ditolak])
  C -->|menolak| X
  C -->|setuju| D[Petugas mencairkan]
  D --> E[(Jurnal yang seimbang)]
  D --> F[Anggota mengangsur]
  F --> E
  F -->|angsuran terakhir| G([Lunas])
  M[Manajer membalik kesalahan] --> E
```

| Peran | Yang bisa dilakukan |
|---|---|
| Anggota | Melihat simpanan dan angsuran, simulasi dan pengajuan pinjaman, mengunduh rekening koran PDF |
| Petugas | Mencatat setoran, penarikan, dan angsuran, memeriksa pinjaman, mencairkan yang sudah disetujui |
| Manajer | Menyetujui atau menolak pinjaman, membalik jurnal, membaca semua laporan |
| Auditor | Membaca jurnal, laporan, dan jejak audit, tanpa bisa mengubah apa pun |

## Tampilan

| Jurnal | Neraca saldo |
|---|---|
| ![Jurnal](docs/images/jurnal.png) | ![Neraca saldo](docs/images/neraca.png) |

| Pinjaman | Buku tabungan di ponsel |
|---|---|
| ![Pinjaman](docs/images/daftar-pinjaman.png) | <img src="docs/images/ponsel-buku.png" alt="Buku tabungan di ponsel" width="260"> |

## Menjalankan

Yang dibutuhkan hanya Docker.

```sh
git clone https://github.com/daffaarigoh/koperasi-ledger.git
cd koperasi-ledger
docker compose up --build
```

Buka <http://127.0.0.1:8090>. Build pertama mengunduh semua kebutuhannya dan bisa makan beberapa menit. Database terisi 40 anggota fiktif dan transaksi enam bulan.

| Peran | Email | Kata sandi |
|---|---|---|
| Anggota | `anggota@demo.test` | `demo1234` |
| Anggota tanpa pinjaman | `anggota2@demo.test` | `demo1234` |
| Petugas | `petugas@demo.test` | `demo1234` |
| Manajer | `manajer@demo.test` | `demo1234` |
| Auditor | `auditor@demo.test` | `demo1234` |

Untuk mengulang dengan data baru: `docker compose down -v`. Deskripsi API ada di <http://127.0.0.1:8090/v3/api-docs>.

## Teknologi

Java 25, Spring Boot 4, Spring Security, PostgreSQL 18, Flyway, React 19, TypeScript, TanStack Query, dan Tailwind CSS.

Alasan di balik pilihan utamanya ada di [docs/keputusan.md](docs/keputusan.md).

## Tes

- 72 tes server dengan PostgreSQL sungguhan lewat Testcontainers. Yang diperiksa: debit sama dengan kredit setelah 400 transaksi acak, 20 penarikan bersamaan tidak pernah membuat saldo minus, permintaan yang sama dikirim 10 kali sekaligus hanya tercatat sekali, dan setiap endpoint untuk setiap peran.
- Jadwal angsuran dibandingkan dengan hitungan tangan, ditambah 5.000 pinjaman acak yang jumlahnya harus persis.
- 10 tes browser di ukuran ponsel dan desktop, termasuk satu pinjaman dari pengajuan sampai lunas dengan tiga orang berbeda.

```sh
./mvn.sh test                 # server, dengan Java 25 di dalam Docker
cd web && npm ci
npm run lint && npm run typecheck && npm test
npx playwright install chromium && npm run test:e2e   # aplikasinya harus sedang berjalan
```

## Batasan

- Koperasi, orang, dan uangnya fiktif. Aplikasi ini tidak memindahkan uang sungguhan dan tidak mengklaim mengikuti standar akuntansi tertentu.
- Belum ada halaman untuk menambah anggota, membuat akun, atau mengganti kata sandi.
- Angsuran dibayar penuh satu per satu. Bayar sebagian dan pelunasan awal dengan potongan bunga belum ada.
- Pencairan tidak bisa dibalik.
- Sesi disimpan di memori, jadi semua orang harus masuk lagi setelah aplikasi dimulai ulang.
