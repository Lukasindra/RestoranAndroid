# Meja Resto — Tugas Akhir Pemrograman Android

Aplikasi pelayan restoran berbasis Kotlin, XML (layout utama + komponen dinamis), ViewModel, Retrofit, OkHttp, Gson dan coroutine. Backend tetap REST API PHP/MySQL yang disediakan dosen; aplikasi tidak terhubung langsung ke database.

## 1. Persiapan dan cara membuka proyek

- Android Studio dengan Android SDK Platform 35, JDK 17 (dapat menggunakan Embedded JDK Android Studio), koneksi internet untuk dependensi, dan emulator/perangkat Android 8.0 (API 26) atau lebih baru.
- Versi proyek: Android Gradle Plugin 8.6.1, Gradle 8.7, Kotlin 1.9.24. Gunakan JDK 17 untuk Gradle.
- Ekstrak ZIP. Jangan membuka file ZIP langsung sebagai proyek.
- Gradle Wrapper JAR dan skrip standar belum dibundel karena lingkungan pembuat proyek tidak dapat mengunduh Gradle. Jalankan bootstrap **sekali** pada komputer yang memiliki akses internet. Skrip mengambil distribusi resmi Gradle 8.7, memeriksa SHA-256 yang diterbitkan Gradle, lalu membuat wrapper standar.
  - Windows: jika `java -version` belum tersedia, atur JAVA_HOME ke JDK 17 (mis. folder `jbr` Android Studio, jika versi kompatibel) dan tambahkan `%JAVA_HOME%\bin` ke PATH. Jalankan `setup-gradle.bat` dari folder proyek. Alternatif: jika sudah memiliki Gradle 8.7, jalankan `gradle wrapper --gradle-version 8.7 --distribution-type bin` dari folder proyek setelah SDK dikonfigurasi.
  - Linux/macOS: pastikan Java, curl, unzip, dan utilitas SHA-256 tersedia. Jalankan `sh setup-gradle.sh`.
- Di Android Studio: **File > Open** → pilih folder `Restoran` yang berisi `settings.gradle.kts` → tunggu Gradle Sync → pilih JDK 17 bila diminta → pasang SDK 35 jika diperlukan.
- Pilih build variant `debug`, emulator/perangkat, lalu klik **Run**.
- Saat dibuka, aplikasi meminta username dan kata sandi akun uji dari dosen, lalu memuat Menu. Jika server menjawab HTTP 401, dialog masuk muncul lagi.
- APK debug setelah build: `app/build/outputs/apk/debug/app-debug.apk`. Buat lewat Build > Build APK(s) atau terminal `gradlew.bat assembleDebug` (Windows) / `./gradlew assembleDebug` (Linux/macOS).

## 2. Konfigurasi dan keamanan

Alamat dasar disimpan terpusat dalam `app/build.gradle.kts` sebagai `BuildConfig.BASE_URL`:

- Debug: `http://203.194.114.244/api_restoran/` (sesuai panduan tugas akhir).
- Release: `https://203.194.114.244/api_restoran/` sebagai konfigurasi awal. Ganti dengan domain HTTPS yang benar dan sertifikat valid dari administrator sebelum penggunaan release; layanan HTTPS belum diverifikasi.
- HTTP hanya diizinkan untuk IP tersebut di `app/src/debug/res/xml/network_security_config.xml`. Varian release menolak cleartext. Jika IP praktikum berubah, ubah URL debug dan domain pengecualian debug bersama-sama.
- Setiap request memakai Basic Auth. Akun hanya disimpan di memori (tidak di kode, penyimpanan, atau log). Redirect dan retry otomatis dinonaktifkan. HTTP hanya untuk praktikum dengan akun uji dan data fiktif.
- Transaksi POST yang hasilnya belum diketahui disimpan lokal sebelum dikirim, dengan UUID dan body yang sama. Data lokal ini berisi nomor meja, kode makanan dan porsi, tanpa kata sandi. Slot transaksi dibedakan berdasarkan URL; transaksi dapat dipulihkan saat aplikasi dibuka ulang. Backup aplikasi dinonaktifkan.
- Jangan mengabaikan validasi TLS atau menambahkan autentikasi ke log. Jangan commit `local.properties`, password, atau keystore.

## 3. Fitur

| Layar | Implementasi |
|---|---|
| Menu | Kode, nama, harga rupiah; muat ulang dan keadaan kosong |
| Pesanan baru | Nomor meja, porsi tiap makanan, estimasi, validasi 1–999, 1–50 jenis, satu entri per kode, UUID, cegah klik ganda |
| Riwayat | Maks. 50 pesanan per halaman, cursor `sebelum`, deduplikasi ID, pencarian detail melalui ID |
| Detail | ID, meja, waktu WIB, status, harga satuan, porsi, subtotal dan total server |
| Update status | Baru → diproses / dibatalkan; diproses → selesai; tanpa tombol transisi untuk status terminal |
| Statistik | DatePicker, filter tanggal server WIB, seluruh halaman, deduplikasi ID, jumlah per status dan nilai pesanan selesai |

Status HTTP POST 201/200 ditampilkan setelah berhasil. Jika koneksi terputus, pilih **Kirim ulang transaksi**; jangan membuat transaksi baru sebelum memastikan hasil transaksi lama. Tombol lepas transaksi lokal bukan pembatalan di server.

## 4. Kontrak API sesuai source PHP

| Metode | Jalur | Bentuk data |
|---|---|---|
| GET | `menu.php` | `data`: array makanan |
| POST | `pesanan.php` | `data`: objek detail, HTTP 201 atau 200 |
| GET | `pesanan.php` | `data`: array ringkasan, `sebelum_berikutnya`: string/null |
| GET | `pesanan.php?id=1` | `data`: objek detail |
| PATCH | `pesanan.php?id=1` | `data`: objek detail terbaru |
| GET | `pesanan.php?tanggal_awal=2026-11-30&tanggal_akhir=2026-11-30` | daftar terfilter, cursor bila ada |

Contoh POST:

```json
{"nomor_meja":5,"items":[{"kode_makanan":"M01","jumlah_porsi":2}]}
```

Header `Idempotency-Key`: UUID unik untuk satu transaksi. `Content-Type: application/json` ditetapkan converter Retrofit.

Contoh PATCH: `{"status":"diproses"}`.

ID adalah string karena backend memakai BIGINT UNSIGNED. Harga, subtotal dan total adalah Long. Waktu `dibuat_pada` berupa ISO UTC dengan akhiran Z, ditampilkan dalam Asia/Jakarta. Pesan error JSON menggunakan field `pesan`.

### Statistik

Panduan tugas akhir menyebut perlu mengecek apakah filter tanggal tersedia. Source PHP dalam ZIP yang disediakan sudah menyediakan `tanggal_awal`, `tanggal_akhir`, serta pagination. Karena itu proyek menggunakan filter server (satu tanggal sebagai awal dan akhir), bukan mengambil seluruh riwayat tanpa filter. Daftar hanya berisi ID, meja, status, waktu, tanpa total; ambil detail setiap pesanan selesai dan jumlahkan `total_rupiah` dengan Long. ID ganda dihitung sekali. Jika halaman atau detail gagal, rekap baru tidak dipublikasikan; data sebelumnya ditandai sebagai data lama.

Perlu dikonfirmasi server yang aktif menjalankan versi PHP lampiran. Statistik tidak merupakan snapshot transaksi atomik bila pengguna lain mengubah status saat halaman sedang dibaca; muat ulang untuk angka terbaru.

## 5. Struktur source

```
app/src/main/java/id/ac/restoran/
  Models.kt             # data class dan validasi
  RestoranApi.kt        # endpoint, HTTP Basic Auth dan statistik
  RestoranViewModel.kt  # state, coroutine, retry, transaksi lokal
  MainActivity.kt       # UI Android dan navigasi
app/src/main/res/layout/activity_main.xml
app/src/debug/res/xml/network_security_config.xml
app/src/release/res/xml/network_security_config.xml
app/src/test/java/id/ac/restoran/RestoranTest.kt
```

## 6. Pengujian

Jalankan `gradlew.bat testDebugUnitTest` atau `./gradlew testDebugUnitTest`. Test JUnit/MockWebServer mencakup validasi, status, request tanpa Authorization, filter tanggal, pagination/deduplikasi, detail, hasil kosong/gagal, dan POST berulang. Respons mock hanya memeriksa perilaku klien, bukan membuktikan idempotensi server sebenarnya.

Pengujian nyata dengan data fiktif:

| No. | Skenario | Hasil yang diharapkan |
|---|---|---|
| 1 | Buka aplikasi lalu masuk | GET 200, menu aktif dan harga rupiah |
| 2 | Meja 5, pilih porsi menu aktif | POST 201, ID, baru, total sesuai detail |
| 3 | Ulang POST dengan key/body sama di Postman atau pulihkan transaksi yang responsnya terputus | 200, ID yang sama (catat key milik transaksi uji sendiri) |
| 4 | Buka riwayat, detail, muat halaman berikutnya bila tersedia | Tidak ada ID ganda; detail benar |
| 5 | Pesanan uji pertama baru → diproses → selesai | Setiap PATCH 200, tombol sesuai status |
| 6 | Pesanan uji berbeda baru → dibatalkan | PATCH 200, status terminal |
| 7 | Meja 0/1000, porsi 1000, tanpa pilihan | Ditolak sebelum POST |
| 8 | Jaringan diputus atau server mengembalikan 401 | Pesan akses/koneksi; hubungi administrator jika 401 atau coba kembali jika jaringan gagal |
| 9 | Pilih tanggal yang ada pesanan dan tanggal kosong | Rekap cocok data server; kosong menghasilkan 0/Rp0 |
| 10 | Putus koneksi saat statistik mengambil halaman | Tidak menampilkan hasil parsial sebagai lengkap |

**Status verifikasi:** APK debug berhasil dibuild. Jalankan unit test dan skenario di atas pada emulator/perangkat, lalu catat hasil nyata di laporan. Jangan menuliskan skenario lulus sebelum benar-benar diuji.


## 7. Struktur kode dan navigasi

```
app/src/main/java/id/ac/restoran/
├── MainActivity.kt        Activity tunggal: menggambar ulang layar dari state, tombol Back
├── RestoranViewModel.kt   State dan semua request; idempotensi POST; pesan error
├── RestoranApi.kt         Kontrak Retrofit, konfigurasi OkHttp, hitungStatistik()
├── Models.kt              Model data, tujuanStatus() dan validasiPesanan()
├── Ui.kt                  Pembangun komponen (teks, kartu, tombol, isian) dan pemformat
└── MenuScreen.kt · OrderScreen.kt · HistoryScreen.kt · DetailScreen.kt · StatsScreen.kt
```

Tombol Back: dari Detail kembali ke Riwayat, dari Pesan/Riwayat/Statistik kembali ke Menu, dan dari Menu keluar aplikasi. Tombol Back diabaikan selama request berjalan.

Penyempurnaan tampilan: status pesanan memakai lencana berwarna (biru = baru, kuning = diproses, hijau = selesai, merah = dibatalkan); kartu riwayat dapat diketuk langsung untuk membuka detail; kesalahan validasi isian tidak menampilkan tombol "Coba kembali" (hanya kegagalan jaringan/server yang bisa diulang).

## 8. Pengumpulan

Buat repositori GitHub berisi proyek ini dan berikan akses kepada dosen jika privat. Kumpulkan: tautan repositori, proyek beserta README ini, laporan singkat (tangkapan layar fitur, hasil pengujian nyata, cara menentukan tanggal dan menghitung statistik), serta APK debug (`app/build/outputs/apk/debug/app-debug.apk`) atau demonstrasi sesuai arahan dosen. Jangan unggah `local.properties`, kata sandi, atau keystore; backend PHP tidak perlu diunggah kecuali diminta.
