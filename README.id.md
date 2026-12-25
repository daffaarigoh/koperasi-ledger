# Koperasi Ledger

[English](README.md)

Simpan pinjam koperasi karyawan dengan pembukuan yang bisa ditelusuri. Setiap rupiah ditulis sebagai jurnal yang seimbang, dan tidak ada satu orang pun yang bisa membawa pinjaman dari pengajuan sampai uang cair sendirian.

![Buku tabungan anggota, digambar seperti uang kertas](docs/images/buku.png)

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

| Pinjaman dan tanda tangannya | Neraca saldo |
|---|---|
| ![Pinjaman dengan stempel petugas dan manajer](docs/images/pinjaman.png) | ![Neraca saldo](docs/images/neraca.png) |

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

Buka <http://127.0.0.1:8090>. Build pertama mengunduh semua kebutuhannya dan bisa makan beberapa menit.

Instalasi baru masih kosong. Halaman pertama meminta nama koperasi, modal awal di kas, dan akun manajer, dan hanya bisa dipakai sekali. Setelah itu:

1. Manajer membuat akun petugas dan auditor di halaman **Akun**. Setiap akun baru mendapat kata sandi sementara yang harus diganti saat pertama masuk.
2. Petugas mendaftarkan anggota di halaman **Anggota** dan mencatat setoran pertamanya.
3. Manajer membuatkan akun untuk anggota, supaya mereka bisa melihat buku tabungan dan mengajukan pinjaman.

Isi `POSTGRES_PASSWORD` di `.env` sebelum pertama kali dijalankan, dan `SECURE_COOKIES=true` kalau situsnya sudah memakai HTTPS. Deskripsi API ada di <http://127.0.0.1:8090/v3/api-docs>.

## Teknologi

Java 25, Spring Boot 4, Spring Security, PostgreSQL 18, Flyway, React 19, TypeScript, TanStack Query, NumberFlow, dan Tailwind CSS. Pola uang kertasnya digambar dari rumus, jadi tidak ada file gambar di baliknya.

Alasan di balik pilihan utamanya ada di [docs/keputusan.md](docs/keputusan.md).

## Tes

- 84 tes server dengan PostgreSQL sungguhan lewat Testcontainers. Yang diperiksa: debit sama dengan kredit setelah 400 transaksi acak, 20 penarikan bersamaan tidak pernah membuat saldo minus, permintaan yang sama dikirim 10 kali sekaligus hanya tercatat sekali, penyiapan pertama hanya berhasil sekali, dan setiap endpoint untuk setiap peran.
- Jadwal angsuran dibandingkan dengan hitungan tangan, ditambah 5.000 pinjaman acak yang jumlahnya harus persis.
- 13 tes browser di ukuran ponsel dan desktop, termasuk penyiapan pertama dan satu pinjaman dari pengajuan sampai lunas dengan tiga orang berbeda.

```sh
./mvn.sh test                 # server, dengan Java 25 di dalam Docker
cd web && npm ci
npm run lint && npm run typecheck && npm test
npx playwright install chromium
npm run test:setup            # aplikasi berjalan dengan database kosong
npm run test:e2e              # perlu data contoh, lihat di bawah
```

Untuk tes browser, mulai dari database kosong dengan kata sandi pilihanmu sendiri. Database lalu terisi orang fiktif dan transaksi enam bulan. Tanpa `SAMPLE_PASSWORD`, tidak ada data yang diisi.

```sh
export SAMPLE_PASSWORD=pilih-sendiri
docker compose up -d --build --wait
```

## Batasan

- Orang dan angka di gambar adalah data contoh. Aplikasi ini tidak memindahkan uang sungguhan dan tidak mengklaim mengikuti standar akuntansi tertentu.
- Tidak ada email: manajer memberikan kata sandi sementara secara langsung.
- Angsuran dibayar penuh satu per satu. Bayar sebagian dan pelunasan awal dengan potongan bunga belum ada.
- Pencairan tidak bisa dibalik.
- Sesi disimpan di memori, jadi semua orang harus masuk lagi setelah aplikasi dimulai ulang.
