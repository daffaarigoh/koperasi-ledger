# Keputusan teknis

## 1. Pembukuan dua sisi, bukan kolom saldo

**Pilihan:** setiap uang masuk atau keluar ditulis sebagai jurnal dengan debit dan kredit yang sama besar. Saldo dihitung dari jurnal.

**Alasan:** kolom saldo hanya memberi tahu angka terakhir. Jurnal memberi tahu dari mana angka itu datang, dan selisih langsung terlihat di neraca saldo.

**Kekurangan:** saldo harus dijumlahkan setiap kali dibaca. Untuk koperasi kecil ini masih cepat. Kalau jurnalnya jutaan, perlu saldo ringkasan per bulan.

## 2. Aturan "seimbang" dan "tidak bisa diubah" ada di PostgreSQL

**Pilihan:** trigger database menolak jurnal yang tidak seimbang, serta semua perintah ubah dan hapus pada jurnal dan jejak audit.

**Alasan:** kode aplikasi bisa punya bug, dan orang bisa membuka database langsung. Aturan di database tetap berlaku untuk keduanya.

**Kekurangan:** pemilik database masih bisa mematikan trigger. Di produksi, aplikasi sebaiknya memakai akun database yang bukan pemilik tabel.

## 3. Salah catat dibetulkan dengan jurnal pembalik

**Pilihan:** manajer membuat jurnal baru dengan debit dan kredit tertukar. Jurnal lama tetap ada.

**Alasan:** auditor bisa melihat kesalahan dan perbaikannya. Untuk angsuran, hanya pembayaran terakhir yang bisa dibalik supaya jadwalnya tidak bolong.

**Kekurangan:** pencairan belum bisa dibalik. Kasus itu perlu alur sendiri, karena uangnya sudah di tangan peminjam.

## 4. Kunci baris untuk transaksi yang bersamaan

**Pilihan:** sebelum mengubah saldo, transaksi mengunci baris anggotanya. Transaksi lain untuk anggota yang sama menunggu.

**Alasan:** tanpa kunci, dua penarikan bersamaan bisa sama-sama membaca saldo Rp100.000 lalu sama-sama mengambil Rp60.000. Tes menjalankan 20 penarikan sekaligus, dan hanya satu yang berhasil.

**Kekurangan:** urutan mengunci harus selalu sama supaya tidak saling menunggu selamanya. Baris kas juga dikunci di setiap jurnal, jadi semua transaksi uang berjalan satu per satu. Untuk satu koperasi ini cukup, untuk ribuan transaksi per detik tidak.

## 5. Kunci idempotensi untuk setiap transaksi uang

**Pilihan:** browser mengirim kunci unik bersama setiap transaksi. Kunci yang sama hanya diproses sekali, dan permintaan ulang mendapat jawaban yang pertama.

**Alasan:** kalau internet putus setelah tombol ditekan, petugas bisa mencoba lagi tanpa takut tercatat dua kali.

**Kekurangan:** tabel kuncinya terus bertambah. Di produksi, kunci lama perlu dihapus berkala.

## 6. Pemeriksa dan penyetuju harus berbeda, dijaga di dua tempat

**Pilihan:** aturan ini ada di kode Java dan juga di `CHECK` pada tabel pinjaman. Petugas dan manajer yang juga anggota tidak bisa memproses transaksi mereka sendiri.

**Alasan:** ini pengaman utama koperasi. Satu orang tidak boleh bisa mencairkan uang untuk dirinya sendiri.

**Kekurangan:** koperasi dengan satu petugas dan satu manajer tidak bisa memproses transaksi milik petugas itu.

## 7. Rupiah bulat, sisa pembulatan masuk ke angsuran terakhir

**Pilihan:** semua uang disimpan sebagai bilangan bulat rupiah. Bunga dihitung dalam seperseratus persen, bukan pecahan desimal.

**Alasan:** `double` tidak bisa menyimpan 0,1 dengan tepat. Dengan bilangan bulat, jumlah angsuran selalu persis sama dengan pinjaman.

**Kekurangan:** angsuran terakhir bisa berbeda beberapa rupiah dari yang lain.

## 8. Sesi dengan cookie dan satu aplikasi

**Pilihan:** Spring Boot menyajikan API dan tampilan React dari alamat yang sama. Login memakai cookie sesi, bukan token di `localStorage`.

**Alasan:** cookie `HttpOnly` tidak bisa dibaca JavaScript. Dengan satu alamat, tidak perlu mengatur CORS.

**Kekurangan:** sesi disimpan di memori, jadi semua orang harus login lagi saat aplikasi dimulai ulang. Untuk lebih dari satu server, sesi harus dipindah ke database atau Redis.

## 9. Penyiapan pertama lewat halaman web, tanpa akun bawaan

**Pilihan:** instalasi baru tidak punya akun apa pun. Halaman pertama membuat koperasi dan satu manajer, lalu tidak bisa dipakai lagi. Akun lain dibuat manajer dengan kata sandi sementara.

**Alasan:** akun bawaan dengan sandi yang tertulis di dokumentasi sering lupa diganti. Tabel `cooperative` hanya bisa berisi satu baris, jadi dua permintaan bersamaan tidak bisa membuat dua manajer.

**Kekurangan:** orang pertama yang membuka alamatnya menjadi manajer. Siapkan koperasinya sebelum alamat itu dibagikan.

## 10. Akun yang ditutup langsung keluar

**Pilihan:** setiap permintaan memeriksa di database apakah akunnya masih aktif dan kata sandinya masih sama.

**Alasan:** petugas yang berhenti tidak boleh tetap bisa mencatat uang sampai sesinya habis dua jam kemudian.

**Kekurangan:** satu kueri kecil tambahan per permintaan.
