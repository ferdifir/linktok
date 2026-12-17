# Lampiran — Contekan JSON & Template Reset Chat

## A. Alamat dan port

| Hal | Nilai |
|---|---|
| WebSocket | `ws://127.0.0.1:8080/live` |
| Port cadangan | `8080` sampai `8089`; prioritaskan port URL scene dan port terakhir berhasil |
| Halaman tes | `http://127.0.0.1:8080/` |
| Halaman scene | `http://127.0.0.1:8080/scene/` |
| Batas jaringan | Loopback saja, satu HP yang sama |
| Mode yang membuka server | **WebSocket** dan **Keduanya** |

Alamat `/scene` tanpa garis miring di akhir otomatis diarahkan ke `/scene/` agar path aset relatif tetap benar.

Selalu pakai alamat yang tertulis di kartu **Server event** pada layar utama `LinkTok`.

## B. Kontrak event

Setiap pesan adalah satu objek JSON. Ini ringkasan dari naskah asal, belum diverifikasi ulang pada APK. Contoh bukan daftar lengkap nilai enum atau jaminan urutan/pengiriman. Aturan validasi System Contract Bab 3.2 merupakan kebijakan aplikasi, bukan tambahan kontrak resmi.

### follow

```json
{"type":"follow","username":"@budi","ts":1797337187288}
```

### gift

```json
{"type":"gift","username":"@budi","giftName":"Rose","count":1,"coins":1,"ts":1797337187288}
```

`count` adalah jumlah gift. `coins` adalah total nilai koin untuk pengiriman itu. Jangan dikali count lagi.

### like

```json
{"type":"like","username":"@ani","count":5,"ts":1797337187288}
```

`count` adalah jumlah like pada gelombang tersebut, biasanya 1 sampai 5. Popup overlay bawaan menggabungkan like sampai ambang tertentu, tetapi event WebSocket tetap dikirim per gelombang.

### share

```json
{"type":"share","username":"@ani","ts":1797337187288}
```

### join

```json
{"type":"join","username":"@dewi","ts":1797337187288}
```

### comment

```json
{"type":"comment","username":"@e","message":"keren","ts":1797337187288}
```

`message` adalah teks bebas penonton. Filter komentar di Alert pack hanya memengaruhi popup overlay; event `comment` tetap dikirim ke WebSocket walaupun tidak lolos filter.

### room

```json
{"type":"room","count":120,"ts":1797337187288}
```

### status

```json
{"type":"status","state":"connected","message":"..."}
```

Beberapa versi juga mengirim event internal bertipe `server` dengan `state` bernilai `ready` atau `stopped`. Halaman yang baik mengabaikan tipe yang tidak dikenal tanpa error.

### Tabel ringkas field

| Tipe | Field utama menurut naskah | Field opsional |
|---|---|---|
| `follow` | `type`, `username` | `ts` |
| `gift` | `type`, `username`, `giftName`, `count`, `coins` | `ts` |
| `like` | `type`, `username`, `count` | `ts` |
| `share` | `type`, `username` | `ts` |
| `join` | `type`, `username` | `ts` |
| `comment` | `type`, `username`, `message` | `ts` |
| `room` | `type`, `count` | `ts` |
| `status` | `type`, `state` | `message` |

## C. Mengirim event palsu

Klien boleh mengirim perintah berikut ke WebSocket:

```json
{"action":"test","type":"follow"}
{"action":"test","type":"gift"}
{"action":"test","type":"like"}
{"action":"test","type":"share"}
{"action":"test","type":"join"}
{"action":"test","type":"comment"}
{"action":"test","type":"room"}
{"action":"test","type":"comment","message":"teks bebas"}
```

Tanpa `message`, halaman tes memakai contoh komentar bawaan. Perintah `test` didukung saat `LinkTok` berjalan dengan mode simulasi maupun mode biasa.

## D. Template reset chat

Gunakan saat chat panjang atau AI lupa konteks. Salin kontrak kanonis Bab 3.2 tanpa menyingkat field, lalu brief terakhir. Jangan membuat salinan kontrak kedua yang berbeda.

```text
RESET PROYEK
[tempel System Contract 3.2 utuh, mode REVIEW/IMPLEMENT]
[tempel Scene Brief terakhir dan semua Acceptance Test]
Versi HTML terakhir yang stabil: [...]
Tes yang sudah saya jalankan dan hasilnya: [...]
Gejala/ID tes yang gagal: [...]
Perubahan yang saya minta: [...]
[tempel HTML terakhir]
Pertahankan perilaku dan tes lain. Catat asumsi dan perubahan.
Berikan kode utuh jika IMPLEMENT. Jangan klaim pengujian runtime
yang tidak dilakukan.
```

## E. Contekan kartu Halaman scene

Kartu **Halaman scene** di layar utama `LinkTok` menggantikan server lokal terpisah:

| Tombol | Fungsi |
|---|---|
| **Pilih HTML** | Menyalin satu file HTML (maks 5 MB) ke penyimpanan aplikasi; nama asli file menjadi nama tampilan |
| **Editor scene** | Menyunting semua file scene di dalam `LinkTok` (lihat di bawah) |
| **Buka halaman scene** | Membuka `http://127.0.0.1:<port>/scene/` di browser |
| **Hapus file scene** | Menghapus HTML; `/scene/` kembali 404 sampai ada file baru |
| **Tambah aset** | Memilih beberapa file pendamping sekaligus (CSS, JS, gambar, suara) |
| **Impor folder** | Menyalin satu folder beserta subfoldernya; `index.html` di akar folder diabaikan |
| **Hapus semua aset** | Mengosongkan aset pendamping tanpa menyentuh HTML |

Di dalam **Editor scene**:

| Aksi | Fungsi |
|---|---|
| Strip tab file | Berpindah file; suntingan tersimpan otomatis saat pindah tab |
| **Simpan** (ikon atas) | Menyimpan file yang sedang dibuka |
| **Buat file baru** | Nama boleh bersubfolder, mis. `css/style.css` |
| **Impor file dari HP** | Menyalin satu file dari pemilih dokumen ke folder scene |
| **Ganti nama file** | Untuk HTML utama hanya mengubah nama tampilan; file lain memakai nama/path baru |
| **Jadikan halaman utama** | Untuk `.html`/`.htm` selain `index.html`: isinya pindah ke `index.html`, nama aslinya jadi nama tampilan, file sumber dihapus |
| **Hapus file** | Menghapus file pendamping; HTML utama dilindungi |
| **Buka halaman scene** | Menyimpan lalu membuka `/scene/` di browser (server harus aktif) |
| **Lisensi editor** | Menampilkan atribusi dan teks lisensi Sora Editor (LGPL-2.1) & Monarch (Apache-2.0) |

- File HTML utama disimpan fisik sebagai `index.html`, tetapi nama aslinya (mis. `gemini-code-….html`) tetap ditampilkan di kartu, tab, dan header editor.
- File biner, UTF-8 tidak valid, atau lebih dari 5 MB ditolak dengan pesan error.
- Halaman dan aset hanya tersedia saat service berjalan dalam mode **WebSocket** atau **Keduanya**.
- Path aset ditulis relatif dari `index.html`, misalnya `style.css` atau `assets/sprite.png`.
- Berkas HTML/CSS/JS/JSON dikirim tanpa cache (`no-store`), jadi suntingan langsung terlihat setelah muat ulang.
- Berkas yang mencoba keluar dari folder scene (`../`, `%2e%2e`, path absolut) ditolak dengan kode 403.

## F. Contekan pemeriksaan cepat

| Pertanyaan | Jawaban cepat |
|---|---|
| Kenapa server tidak terbuka? | Mode mungkin masih **Overlay**. Ganti ke **WebSocket** atau **Keduanya**, hentikan dulu service-nya. |
| Kenapa `/scene/` 404? | Belum ada HTML utama. Buat file di **Editor scene**, atau tekan **Pilih HTML** di kartu Halaman scene. |
| Kenapa CSS atau gambar tidak muncul? | Path aset diawali `/` atau file belum ditambahkan lewat **Editor scene**, **Tambah aset**, atau **Impor folder**. |
| Kenapa nama file di kartu bukan `index.html`? | Itu nama asli file dari chatbot; `LinkTok` menyimpan file utama secara fisik sebagai `index.html` tetapi mempertahankan nama aslinya untuk tampilan. |
| Kenapa port bukan 8080? | Port 8080 sedang dipakai. Pakai alamat di kartu Server event dan utamakan port URL, lalu fallback 8080–8089. |
| Kenapa event masuk di halaman tes tapi tidak di halaman saya? | Periksa nama field dan tipe event. Mulai chat baru dengan Master Prompt bila perlu. |
| Kenapa suara tidak berbunyi? | Browser butuh satu sentuhan pengguna sebelum memutar audio. Tambahkan tombol aktifkan suara. |
| Kenapa halaman lambat? | Terlalu banyak elemen atau animasi. Batasi jumlah reaksi dan bersihkan elemen lama. |
| Apakah perlu API key? | Tidak. Halaman scene hanya bicara dengan WebSocket lokal. API key hanya relevan untuk sumber TikTok di dalam `LinkTok`. |

## G. Istilah

- **Event** — satu pesan JSON dari `LinkTok`, misalnya satu komentar.
- **Payload** — isi event, misalnya `username` dan `message`.
- **WebSocket** — saluran dua arah yang tetap terbuka antara `LinkTok` dan halaman.
- **Loopback** — alamat `127.0.0.1` yang hanya bisa diakses dari HP yang sama.
- **Mode simulasi** — event palsu dari `LinkTok` untuk pengujian tanpa TikTok.
- **Halaman scene** — fitur `LinkTok` yang menyajikan satu file HTML milikmu (dan aset pendampingnya) di `http://127.0.0.1:<port>/scene/`.
- **Editor scene** — editor kode bawaan `LinkTok` (Sora Editor + Monarch) untuk membuat, mengimpor, mengganti nama, menghapus, dan menyimpan file scene, termasuk menjadikan file HTML lain sebagai halaman utama.
- **Alert pack** — pengaturan popup bawaan `LinkTok` (ikon, judul, posisi, ukuran, suara).
- **System Contract** — kontrak teknis tetap di Bab 3.2.
- **Scene Brief** — spesifikasi kreatif dan perilaku dari Bab 2.4.
- **State** — kondisi aktif panggung, misalnya QUESTION atau RESULT.
- **Acceptance Test** — input terkontrol dan hasil yang diperiksa di HP.
- **Fixture** — contoh event lokal untuk pengujian.

## H. Fixture untuk simulator lokal

Salin satu baris JSON ke input debug. Setiap baris berdiri sendiri, bukan satu array. Angka di sini contoh tes (termasuk input rusak), bukan batas APK.

```json
{"type":"comment","username":"@uji","message":"#hujan"}
{"type":"gift","username":"@uji","giftName":"Contoh","count":3,"coins":12}
{"type":"like","username":"@uji","count":5}
{"type":"follow","username":"@uji"}
{"type":"share","username":"@uji"}
{"type":"join","username":"@uji"}
{"type":"room","count":0}
{"type":"status","state":"connected","message":"simulasi"}
{"type":"comment","username":"@uji","message":"   "}
{"type":"comment","username":"@uji","message":"<b>tes</b>"}
{"type":"gift","username":"@uji","giftName":"Contoh","count":1,"coins":0}
{"type":"like","username":"@uji","count":-1}
{"type":"room","count":"120"}
{"type":"future"}
null
```

Input sengaja rusak (bukan JSON): `{oops`. Harus ditolak parser tanpa crash. Untuk tes yang butuh waktu, label, atau state tertentu, urutkan fixture dengan reset dan jeda sesuai brief. Simulasi tidak membuktikan integrasi transport; gunakan Bab 4.3 dan 4.5.

## I. Contekan anti-slop

Jangan memakai kata berikut sebagai satu-satunya spesifikasi:

| Kata | Tambahkan |
|---|---|
| modern / elegan | metafora, palet, tipografi, komposisi |
| keren / seru | reaksi terukur dan alasan mengulang |
| ringan / responsif | batas objek, antrean, ukuran layar dan tes burst |
| smooth | durasi, easing, reduced motion |
| seperti profesional | objek utama dan state, tanpa meniru aset pihak lain |

Sebelum generate: isi seluruh delapan event, sepi, ramai, konflik, moderasi dan tes. Sebelum live: uji nyata, jangan percaya centang otomatis.
