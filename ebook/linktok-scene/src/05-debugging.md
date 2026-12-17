# Bab 5 — Jurus Debugging & Anti-Error Bareng AI

## 5.1 Prinsip: jangan menebak, kumpulkan bukti

Saat halaman tidak berjalan, chatbot tidak bisa melihat layarmu. Kalau kamu hanya bilang "tidak jalan", AI akan menebak dan sering memperbaiki hal yang salah. Empat bukti berikut membuat jawaban AI jauh lebih tepat:

1. **Gejala** — apa yang kamu lihat, di langkah mana.
2. **Pesan error** — teks merah dari console atau panel debug.
3. **Potongan kode** — fungsi yang dicurigai, bukan seluruh file bila terlalu panjang.
4. **ID tes dan brief** — perilaku yang gagal, versi HTML, input, state sebelum dan sesudah.

## 5.2 Template prompt debugging

```text
Halaman saya tidak berjalan seperti yang diharapkan.

ID TES DAN VERSI HTML
[tempel ID, brief terkait dan versi file]

YANG SAYA LAKUKAN
[contoh: buka http://127.0.0.1:8080/scene/, lalu klik tombol follow di
halaman tes LinkTok]

YANG SAYA HARAPKAN
[contoh: muncul nama penonton dan animasi]

YANG TERJADI
[contoh: status di halaman tetap "menyambung", tidak ada reaksi]

PESAN ERROR DI CONSOLE
[tempel teks error lengkap, atau tulis "tidak ada error"]

KODE YANG RELEVAN
[tempel fungsi atau blok yang menangani WebSocket]

TOLONG
1. Sebutkan penyebab paling mungkin.
2. Berikan perbaikan minimal, jangan menulis ulang seluruh file.
3. Pertahankan CONFIG, state, handleEvent, keamanan dan tes lain.
4. Kembalikan HTML utuh; jika terlalu panjang, jelaskan lokasi
   perubahan dan blok pengganti dengan batas yang jelas.
5. Sebutkan tes regresi yang harus saya ulang, jangan mengaku lulus.
```

Kalau kamu tidak tahu bagian kode mana yang relevan, tempel seluruh file. Tapi sebutkan dengan jelas gejala dan pesan errornya.

## 5.3 Cara melihat error di HP

Chrome Android tidak menampilkan console secara langsung. Ada tiga cara:

**A. Panel debug buatan sendiri.** Minta chatbot menambahkan panel debug seperti di Bab 3. Ini cara paling mudah karena panel tampil di halaman yang sama.

**B. Remote debugging lewat USB.** Sambungkan HP ke komputer, buka `chrome://inspect` di Chrome komputer, lalu pilih tab HP. Ini memberi console lengkap, tetapi membutuhkan komputer.

**C. Log sementara di layar.** Minta chatbot menampilkan pesan error di elemen kecil di halaman:

```text
Tambahkan penangan window.onerror yang menampilkan pesan error
terakhir di sebuah elemen kecil di pojok bawah layar. Jangan pakai
alert. Elemen ini hanya terlihat jika ada error.
```

## 5.4 Tabel gejala dan penyebab umum

| Gejala | Penyebab paling sering | Cara memeriksa |
|---|---|---|
| Layar putih total | Error JavaScript saat halaman dimuat | Lihat panel debug atau remote console |
| Halaman tampil, status tidak pernah tersambung | Mode `LinkTok` masih **Overlay**; service belum dimulai; port salah | Cek kartu Server event, pastikan **Server aktif** |
| Tersambung sebentar lalu putus | Halaman tidak mencoba ulang; `LinkTok` dihentikan | Cek logika reconnect 2,5 detik |
| Event masuk di halaman tes tapi tidak di halaman scene | Nama field salah atau tipe event tidak dikenali | Bandingkan dengan kontrak di Lampiran |
| Komentar tampil, gift tidak | Kode hanya menangani `comment` | Minta AI menambah handler `gift` |
| Teks penonton tampil sebagai kode HTML | Kode memakai `innerHTML` | Ganti ke `textContent` |
| Suara tidak keluar | Browser memblokir audio sebelum ada sentuhan pengguna | Minta tombol "Aktifkan suara" yang dipanggil sekali di awal |
| Halaman makin lambat | Efek atau elemen menumpuk tanpa dibersihkan | Batasi jumlah partikel dan hapus elemen lama |
| Tampilan terpotong di HP | Layout dirancang untuk desktop | Minta perbaikan untuk portrait 9:16 |
| Halaman menampilkan 404 "Belum ada halaman scene" | Belum ada HTML utama | Buat file di **Editor scene**, atau tekan **Pilih HTML** di kartu Halaman scene, lalu buka lagi |
| CSS, JS, atau gambar tidak termuat | Path aset diawali `/` atau aset belum ditambahkan | Pakai path relatif (`style.css`, `assets/a.png`) dan tambahkan lewat **Editor scene** (buat/impor), **Tambah aset**, atau **Impor folder** |
| Halaman jalan di laptop, tidak di HP | Memakai file eksternal atau `file://` yang dialihkan ke `content://` | Simpan di **Editor scene** atau pilih lewat **Pilih HTML**, lalu buka dengan **Buka halaman scene** |
| Editor scene menolak file | File biner, UTF-8 tidak valid, atau lebih dari 5 MB | Simpan sebagai teks UTF-8 biasa di bawah 5 MB |

## 5.5 Tiga masalah yang paling sering terjadi

### Masalah 1: WebSocket tidak tersambung

Periksa berurutan:

1. `LinkTok` benar-benar berjalan? Kartu Server event harus bertuliskan **Server aktif**.
2. Mode-nya apa? Mode **Overlay** tidak membuka server. Ganti ke **WebSocket** atau **Keduanya**.
3. Alamat di kartu Server event sama dengan yang dipakai halaman? Kalau kartu menulis `8081`, halaman harus mencoba `8081`.
4. Halaman dibuka lewat tombol **Buka halaman scene** di `LinkTok` (`http://127.0.0.1:<port>/scene/`)? Jangan dari `file://`, karena Chrome Android bisa mengalihkannya ke `content://media/...`.
5. Apakah ada aplikasi lain yang memakai port tersebut? `LinkTok` akan pindah port, tetapi kode halaman harus ikut mencoba rentang `8080–8089`.

Kalau semua benar, minta AI memeriksa bagian koneksi dengan prompt:

```text
Periksa fungsi koneksi WebSocket di kode ini. Pastikan ia mencoba
port URL scene dulu, lalu port terakhir berhasil dan 8080–8089.
Satu socket dan satu timer; timeout percobaan 2 detik, jeda
reconnect 2,5 detik setelah siklus gagal atau terputus. Jelaskan masalahnya sebelum
memberi perbaikan.
```

### Masalah 2: Audio diblokir browser

Chrome tidak mengizinkan suara atau TTS berbunyi sebelum pengguna menyentuh halaman. Ini bukan bug.

Solusinya: minta tombol kecil **Aktifkan suara** yang membuat satu bunyi pendek atau memanggil `speechSynthesis` saat ditekan. Setelah itu audio lain biasanya diizinkan untuk sesi tersebut. Jangan mengandalkan audio untuk informasi penting; tetap sediakan reaksi visual.

### Masalah 3: Event datang terlalu cepat

Saat live ramai, `comment`, `like`, dan `join` bisa datang puluhan per detik. Kalau setiap event membuat elemen baru, halaman akan berat dan akhirnya berhenti.

Minta AI menambahkan pagar:

```text
Batasi reaksi sesuai angka di Scene Brief dan System Contract.
Gabungkan render dan efek; jangan membuang skor like/gift hanya
untuk mengurangi animasi. Hapus DOM/timer yang sudah selesai.
Gunakan counter dan ulang burst U06. Jangan mengubah batas
atau mekanik tanpa persetujuan.
```

## 5.6 Saat AI berhalusinasi

Kadang AI mengarang field yang tidak ada, misalnya `giftCount` padahal kontraknya `count`, atau menambahkan `fetch` ke alamat internet. Tanda-tandanya:

- Kode memakai nama field yang tidak ada di kontrak.
- Ada URL `https://` selain WebSocket lokal.
- Ada library dari CDN.
- AI mengaku sudah menguji padahal tidak bisa menjalankan kode.

Cara mengembalikannya:

```text
Berhenti. Kontrak event LinkTok hanya berisi field berikut:
[tempel kontrak dari Lampiran].
Periksa kode ini dan sebutkan semua tempat yang memakai field di
luar daftar itu. Jangan menambah fitur baru. Perbaiki hanya field
yang salah.
```

Kalau percakapan sudah terlalu panjang dan AI mulai lupa kontrak, mulai chat baru dan tempel System Contract, brief final, tes dan kode terakhir (Lampiran D). Ini lebih cepat daripada memperbaiki berulang kali.

## 5.7 Checklist sebelum menyerah pada satu kode

- [ ] Sudah membaca pesan error di console atau panel debug.
- [ ] Sudah memastikan `LinkTok` aktif dan mode-nya benar.
- [ ] Sudah mencoba mengirim event dari halaman tes.
- [ ] Sudah membandingkan nama field dengan kontrak di Lampiran.
- [ ] Sudah memilih ulang file HTML di LinkTok, muat ulang, mengulang tes gagal dan tes regresi.
- [ ] Sudah mencoba di chat baru dengan Master Prompt bila AI mulai berputar.

Kalau kode dari AI tetap bermasalah setelah dua kali perbaikan, lebih baik minta versi yang lebih sederhana:

```text
Tulis ulang fitur ini dengan versi paling sederhana yang memenuhi
kebutuhan. Kurangi animasi dan efek. Prioritaskan agar event masuk
dan tampil dengan benar. Kode harus satu file dan mudah dibaca. Jangan menghapus
fitur wajib; jika batasan perlu berubah, usulkan perubahan brief.
```

Sering kali versi sederhana yang jalan lebih berharga daripada versi megah yang tidak pernah selesai.

## 5.8 Debugging visual tanpa merusak mekanik

Jika skor benar tetapi tampilan generik, jangan meminta "buat lebih keren". Tempel Visual Direction, beri tangkapan layar dan sebutkan dua perubahan spesifik (misalnya simpul tali terlalu kecil, timer menutup soal). Minta perubahan CSS/render saja seperti Bab 3.5. Ulang acceptance test mekanik setelah polish. Simpan versi sebelumnya jika hasil baru lebih buruk.
