# Panduan Presentasi: Meja Resto

## Alur demo (±7 menit)
1. **Login dan menu**: buka aplikasi, masukkan akun uji di dialog Masuk (tunjukkan juga akun salah → pesan 401), lalu GET menu.php menampilkan menu.
2. **Pesan**: meja 5, 2 porsi Nasi Goreng. Tunjukkan estimasi dan validasi (meja 0 ditolak). Kirim → HTTP 201, ID, total dari server.
3. **Idempotensi**: matikan jaringan lalu Kirim → muncul "Transaksi belum dikonfirmasi". Nyalakan jaringan, Kirim ulang → HTTP 200 dengan ID yang sama. *(Ini juga melengkapi skenario 3 di laporan.)*
4. **Riwayat dan detail**: buka Riwayat, Muat halaman berikutnya (jika ada), buka detail.
5. **Status**: baru → diproses → selesai (dengan dialog konfirmasi); buat satu pesanan lain lalu batalkan.
6. **Statistik**: pilih tanggal hari ini lalu tanggal kosong (hasil 0 dan Rp0).
7. **Back**: dari Detail tekan Back, kembali ke Riwayat.

## Tiga bagian kode untuk dijelaskan
| Topik | Lokasi | Intinya |
|---|---|---|
| Idempotensi POST | `RestoranViewModel.sendOrder()`, `savePending()` | Kunci UUID dan isi disimpan lokal **sebelum** dikirim; kirim ulang memakai yang sama, jadi server membalas 200 dan tidak menggandakan pesanan. |
| Statistik | `RestoranApi.hitungStatistik()` | Daftar tidak berisi total, jadi detail diambil hanya untuk pesanan selesai. Bila satu langkah gagal, hasil tidak ditampilkan. |
| Alur status | `Models.tujuanStatus()`, `DetailScreen.kt` | Hanya transisi yang diizinkan server yang punya tombol. |

## Pertanyaan yang mungkin muncul
- *Kenapa `retryOnConnectionFailure(false)`?* Supaya OkHttp tidak mengirim ulang POST diam-diam; pengiriman ulang diatur aplikasi lewat kunci yang sama.
- *Kenapa kunci disimpan di SharedPreferences?* Agar tetap ada walau aplikasi ditutup saat koneksi putus.
- *Kenapa HTTP?* Server praktikum belum menyediakan HTTPS; HTTP hanya diizinkan untuk IP itu di varian debug.
- *Kenapa waktu berbeda dari server?* Server menyimpan UTC; aplikasi menampilkan WIB.
- *Bagaimana akun diamankan?* Server memakai Basic Auth. Username dan kata sandi dimasukkan saat aplikasi berjalan, hanya disimpan di memori, dan dikirim lewat header Authorization; tidak ada di kode, penyimpanan, atau log. HTTP hanya untuk praktikum dengan akun uji.
