# LinkTok

Aplikasi Android untuk menampilkan overlay interaktif dari event TikTok Live di atas aplikasi atau game lain. Pengguna cukup membuka game seperti biasa, sementara LinkTok menampilkan popup, suara, dan TTS saat ada follow, gift, like, komentar, share, atau join.

## Fitur

- Overlay popup reaktif dengan suara dan TTS di atas aplikasi lain
- Sumber event **Sociabuzz TRIBE**: tempel link overlay Sociabuzz, lalu alert dukungan dirender native dengan gaya **Style 1 (teks)** atau **Style 2 (kartu)** yang warnanya, GIF, suaranya, dan batas nominalnya diambil dari dashboard Sociabuzz (**Ambil gaya alert**)
- Kamera overlay lokal bergaya LinkCam: pratinjau mengambang, bentuk/rasio, ukuran, opasitas, bingkai, cermin, rotasi, zoom, senter, hemat baterai, mode mini, dan kontrol notifikasi — tanpa server maupun kuota live
- Pengaturan alert pack: template, ikon, judul, ukuran, durasi, dan ambang like
- Posisi dan ukuran overlay yang dapat diatur lewat pratinjau interaktif (pratinjau penuh mengikuti gaya Sociabuzz Style 1/2 bila sumber Sociabuzz, dengan posisi potret dan lanskap terpisah)
- Mode Overlay, WebSocket, atau keduanya
- Server event lokal `ws://127.0.0.1:8080/live` untuk aplikasi atau game web di perangkat yang sama
- Halaman scene HTML custom dengan aset pendamping
- Viewer scene internal (WebView) dan editor kode bawaan
- Mode simulasi untuk pengujian tanpa live TikTok
- Aktivasi akses live 30 hari melalui kode redeem

## Kebutuhan

- JDK 17
- Android SDK 36
- Gradle 9.1.0 melalui Gradle Wrapper
- Library internal `app/libs/engine.aar` (tidak disertakan di repositori ini)

## Build

Letakkan library internal terlebih dahulu di `app/libs/engine.aar`, lalu jalankan:

```bash
# APK debug
./gradlew assembleDebug

# Build debug lalu pasang ke perangkat via adb
./scripts/install.sh

# APK release (R8 + resource shrink)
./gradlew assembleRelease
```

Untuk build release dengan signing key sendiri, salin `keystore.properties.example` menjadi `keystore.properties`, isi path keystore, password, dan alias, lalu jalankan `./gradlew assembleRelease`. Tanpa file tersebut, build release tetap berjalan menggunakan debug signing.

Mapping R8 release tersimpan di `app/build/outputs/mapping/release/mapping.txt`.

## Instalasi

1. Build APK atau gunakan APK rilis yang tersedia.
2. Pasang APK di perangkat Android 8.0+ (minSdk 26).
3. Buka LinkTok dan ikuti langkah izin di layar utama.

## Penggunaan

Geser banner Beranda atau sentuh indikator untuk membuka Mulai Live, Alert Pack, dan Scene. Beranda menampilkan statistik lokal tujuh hari. Pilih Puncak, Like, atau Gift untuk mengganti grafik. Puncak adalah jumlah penonton bersamaan tertinggi. Simulasi dan event dari halaman tes tidak masuk statistik maupun riwayat.

- **Scene** menyimpan proyek HTML secara terpisah. Scene lama tetap tersedia sebagai proyek pertama. Hentikan live sebelum berpindah proyek. Pilih gambar sampul dari perangkat atau sertakan thumbnail.webp, thumbnail.jpg, atau thumbnail.png di akar folder scene. Gambar pilihan perangkat diprioritaskan dan disimpan di luar server scene. Gunakan **Template → Live Pulse** untuk membuat contoh penghitung like dan interaksi.
- **Alert** menampilkan 20 popup terakhir berdasarkan waktu dan kategori tanpa menyimpan isi komentar. Pilih **Pengaturan & Preview** untuk mengatur Modern Glow, posisi potret dan lanskap, lalu simpan.
- **Profil** memakai Supabase Auth dari proyek pembayaran LinkTok untuk masuk dengan email, menampilkan identitas, mengubah metadata nama dan mengganti kata sandi. Sesi hanya disimpan di memori dan berakhir saat proses aplikasi ditutup; access token diperbarui otomatis lewat refresh token, dan bila sesi dicabut server aplikasi kembali ke form masuk. LinkGo dan LinkTok menggunakan proyek Supabase yang sama. Aplikasi dan Affiliate mencoba membaca ringkasan akun melalui RPC yang dijelaskan di bawah. Jika belum tersedia, gunakan pintasan LinkGo dengan sesi browser terpisah.

### Mulai live

1. Pilih **Buat Live Sekarang** di Beranda. Isi username TikTok yang sedang live, atau aktifkan **Mode simulasi** untuk pengujian tanpa live.
2. Pilih mode: **Overlay**, **WebSocket**, atau **Keduanya**.
3. Berikan izin yang diperlukan:
   - **Tampil di atas aplikasi lain** untuk mode Overlay/Keduanya
   - **Notifikasi**
   - **Bebas dari baterai**
   - **Kamera**, **Mikrofon**, dan **File & galeri** (opsional, untuk halaman scene)
4. Tekan tombol mulai, lalu buka game atau aplikasi lain.
5. Atur tampilan popup melalui **Alert pack & posisi**, serta halaman scene melalui **Server & halaman scene**.

### Kamera overlay lokal

Kartu **Kamera overlay** di halaman Mulai Live menjalankan pratinjau kamera mengambang yang sepenuhnya lokal (tanpa server, live TikTok, kuota, atau redeem) dan bisa berjalan bersamaan dengan overlay live:

1. Tekan **Mulai kamera**; izin kamera dan tampil di atas aplikasi lain diminta saat itu juga.
2. Geser pratinjau untuk memindahkan, cubit untuk mengubah ukuran, ketuk untuk menampilkan kontrol ganti kamera, kecilkan, pengaturan, dan stop.
3. Buka **Pengaturan** untuk bentuk/rasio, ukuran, opasitas, bingkai, kunci posisi, tembus sentuhan, cermin, rotasi, zoom, senter, dan hemat baterai.
4. Gunakan notifikasi **Kamera overlay** untuk mode mini, tembus sentuhan, atau menghentikan kamera.

> Pada perangkat Xiaomi, Oppo, Vivo, dan Realme, aktifkan autostart serta kunci aplikasi di daftar recent apps agar service tidak dimatikan sistem.

## Aktivasi

LinkTok merupakan aplikasi berbayar. Akses live TikTok diaktifkan per perangkat selama 30 hari:

1. Buka **Profil → Akun → Langganan & redeem**.
2. Pilih **Beli akses 30 hari** untuk membuka halaman checkout resmi.
3. Setelah pembayaran berhasil, masukkan kode redeem yang diterima.
4. Kode redeem hanya dapat digunakan sekali dan terikat pada perangkat pertama yang menggunakannya.

Mode simulasi tetap dapat digunakan tanpa aktivasi.

## Struktur Proyek

```text
.
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── java/com/ferdifir/linktok/
│       ├── res/
│       └── assets/
├── gradle/wrapper/
├── scripts/install.sh
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── keystore.properties.example
└── README.md
```

## Teknologi

- Kotlin dan Android SDK (compileSdk 36, minSdk 26)
- Material 3 dan AndroidX
- Android WebView + AndroidX WebKit
- Sora Editor dan Monarch untuk editor kode scene

## Lisensi Pihak Ketiga

- **Sora Editor** — GNU Lesser General Public License v2.1
  (<https://github.com/Rosemoe/sora-editor>)
- **Monarch / monarch-language-pack** — Apache License 2.0
  (<https://github.com/dingyi222666/monarch-kt>)

Teks lisensi tersedia di `app/src/main/assets/licenses/` dan dapat dibaca dari menu **Lisensi editor** di dalam aplikasi.

## Pratinjau Profil

Pada APK debug saat belum masuk, pilih **Profil → Pratinjau profil tanpa login** untuk mencoba tab Aplikasi, Affiliate dan Akun dengan data contoh. Pratinjau tidak mengirim transaksi atau perubahan akun. Gunakan ikon roda gigi untuk membuka pengaturan profil. Kontrol pengelolaan aplikasi dan payout mengarah ke LinkGo saat memakai akun asli.

## Integrasi profil LinkGo dalam pengembangan

Klien memanggil GET `/rest/v1/rpc/linktok_my_profile` dengan JWT pengguna. Fungsinya ada di `supabase/linktok_profile.sql` (security definer, hanya `authenticated`, memakai `auth.uid()` dan menolak pengguna anonim). Jalankan file itu di project Supabase LinkGo setelah mencocokkan nama tabel LinkGo di bagian **INTEGRASI** dengan skema sebenarnya. Saldo dihitung dari transaksi yang sah, bukan dari metadata pengguna.

- Respons berupa objek JSON dengan `user_id`, `apps` dan `affiliate`. Contoh data sintetis tersedia di `scripts/checks/DashboardTest.java`.
- Setiap aplikasi memiliki judul, waktu pembuatan, visibilitas dan tautan opsional dan gambar `thumbnail_url` di https://linkgo.my.id/. Jumlah uang dinyatakan dalam rupiah bulat. Data penjualan dan payout hanya memerlukan tanggal, jumlah dan status.
- Unggah, perubahan visibilitas, penghapusan dan pengajuan payout tetap dilakukan di situs LinkGo. Aplikasi tidak mengumpulkan rekening atau mengirim perintah transaksi.

### Uji kontrak

```bash
javac -cp app/build/tmp/kotlin-classes/debug:<json.jar> -d /tmp/check scripts/checks/DashboardTest.java
java  -cp /tmp/check:app/build/tmp/kotlin-classes/debug:<json.jar>:<kotlin-stdlib.jar> DashboardTest
```

`DashboardTest` memeriksa bentuk respons RPC, penolakan saldo negatif/angka tidak valid/tanggal rusak, `affiliate: null`, dan pembuangan tautan di luar `https://linkgo.my.id/`.
