# Bab 4 — Rakit, Jalankan, dan Uji Simulasi di HP

## 4.1 Menyimpan kode hasil AI

Kamu akan mendapat satu blok kode HTML. Paling praktis, kerjakan langsung di **Editor scene** milik `LinkTok`:

1. Di layar utama `LinkTok`, cari kartu **Halaman scene**, lalu tekan **Editor scene**.
2. Tekan **Buat file baru**, isi `index.html` (atau nama asli file dari chatbot, mis. `gemini-code-….html`), lalu tempel seluruh kode dan tekan **Simpan**.
3. Untuk file pendamping, buat file baru dengan path bersubfolder (mis. `css/style.css`, `app.js`) atau pakai menu **Impor file dari HP**. Semua file muncul sebagai tab di editor.
4. Buat cadangan dengan mengganti nama file (mis. `index.v1.html`) sebelum bereksperimen lagi.

Alternatifnya, simpan dulu di aplikasi editor HP seperti Acode atau Spck, lalu pindahkan ke `LinkTok`:

1. Di layar utama `LinkTok`, cari kartu **Halaman scene**.
2. Tekan **Pilih HTML**, lalu pilih file hasil chatbot (tidak harus bernama `index.html`; maks 5 MB). File disalin ke penyimpanan aplikasi dan nama aslinya tetap tampil.
3. Kalau halaman memakai CSS, JS, gambar, atau suara pendamping, tekan **Tambah aset** (bisa beberapa file sekaligus) atau **Impor folder** (subfolder ikut terbawa; `index.html` di akar folder diabaikan).
4. Setelah service berjalan, tekan **Buka halaman scene**. Chrome akan membuka:

```text
http://127.0.0.1:8080/scene/
```

Port mengikuti yang tertulis di kartu **Server event**. Di kartu Halaman scene, nama file dan jumlah aset yang tersimpan akan tampil; **Hapus file scene** dan **Hapus semua aset** tersedia kalau ingin mengulang dari bersih. Aset pendamping dirujuk dengan path relatif dari `index.html`, misalnya `<script src="app.js">` atau `<img src="assets/sprite.png">`.

Di **Editor scene**, menu ⋮ menyediakan **Jadikan halaman utama** untuk file `.html`/`.htm` lain (isinya menggantikan halaman utama sekarang dan file itu menjadi `index.html`), **Ganti nama file**, **Hapus file**, dan **Buka halaman scene**. File utama (`index.html` fisik) tidak bisa dihapus; mengganti namanya hanya mengubah nama tampilan. Suntingan disimpan otomatis saat pindah tab atau keluar editor, dan tombol **Simpan** menyimpannya kapan pun.

## 4.2 Urutan menjalankan

Gunakan urutan ini setiap kali mulai menguji:

1. **Simpan kode** hasil AI — tempel di **Editor scene → Buat file baru**, atau simpan di editor HP lalu pilih lewat **Pilih HTML**.
2. **Tambahkan aset pendamping** lewat **Editor scene** (buat/impor), **Tambah aset**, atau **Impor folder** bila ada.
3. **Nyalakan Mode simulasi**, pilih mode **WebSocket** atau **Keduanya**, lalu tekan **Mulai**.
4. **Catat alamat WebSocket** di kartu Server event. Contoh: `ws://127.0.0.1:8080/live`.
5. **Buka halaman scene** lewat tombol **Buka halaman scene** di `LinkTok` (atau **Editor scene → ⋮ → Buka halaman scene**). Chrome membuka `http://127.0.0.1:8080/scene/`. Jangan membuka file HTML langsung lewat `file://`, karena Chrome Android sering mengalihkannya ke `content://media/...` dan `localStorage` gagal berjalan.
6. **Periksa indikator sambungan** di halaman. Pastikan indikator socket dan TikTok terpisah.
7. **Buka halaman tes `LinkTok`** di tab lain (`http://127.0.0.1:8080/`) untuk memancing event.

Kalau langkah 6 belum tersambung, jangan lanjut ke pengujian event. Perbaiki sambungan dulu. Kesalahan paling sering adalah lupa menekan **Mulai** di `LinkTok`, atau salah mode (mode **Overlay** memang tidak membuka server).

## 4.3 Uji integrasi lewat halaman tes

Halaman tes LinkTok memancing event sungguhan pada jalur WebSocket, meskipun datanya simulasi. Pastikan simulator lokal di scene tidak aktif. Pancing satu event, kembali ke tab scene dan amati perubahan. Android bisa menunda tab latar; untuk mengukur durasi atau banjir event gunakan simulator lokal pada tab aktif.

| Tombol | Yang diperiksa |
|---|---|
| comment | Aturan kata kunci, moderasi, satu jawaban atau cooldown |
| gift | coins total, bukan coins × count; efek sesuai brief |
| like | count ditambahkan bila digunakan; tidak bereaksi bila diabaikan |
| follow, share, join | Reaksi atau abaikan sesuai brief; tidak menumpuk |
| room | Angka terakhir, termasuk 0, bukan total kumulatif |
| status | Pisahkan status TikTok dari status WebSocket; uji melalui perubahan koneksi atau fixture |

Gunakan pesan `#hujan`, `"hidup itu seperti kopi"`, `<b>tes</b>`, spasi dan teks panjang. Jika brief tidak memakai teks tersebut, tidak ada efek adalah hasil yang benar. Jika teks disetujui untuk tampil, tanda HTML harus terlihat sebagai teks biasa.

## 4.4 Uji lokal dari HP — tanpa komputer

Buka scene dengan menambahkan `?debug=1` setelah `/scene/`. Panel debug tidak otomatis masuk simulasi; tekan **Mulai simulasi**. Panggung harus berlabel SIMULASI dan memutus WebSocket agar event asli tidak bercampur. Tombol fixture mengirim data dari Lampiran H ke `handleEvent()` yang juga dipakai WebSocket; input JSON rusak harus melewati parser yang sama. Reset sebelum setiap tes kecuali petunjuk tes menyebut rangkaian.

Jika panel belum lengkap, minta chatbot:

```text
Lengkapi simulator lokal ?debug=1 sesuai System Contract.
Tambahkan tombol fixture delapan tipe, masukan JSON manual,
reset, dan burst 100 comment/detik selama 10 detik (1000
total, jadwal 10 event/100 ms menggunakan timer, tanpa
memperpanjang burst jika tab tertunda). Lewatkan input JSON
melalui parser transport yang sama, bukan eval.
Tampilkan counter diterima/ditolak/dibuang, jumlah state,
antrean dan objek aktif. Tambahkan tombol Stop burst.
Simulator tidak boleh mengirim event ke LinkTok; saat keluar
batalkan timer burst, reset dan aktifkan reconnect.
```

Alamat 127.0.0.1 berlaku untuk perangkat yang menjalankan browser. Komputer lain tidak bisa mengakses loopback HP lewat alamat tersebut. Kamu tidak butuh Node.js, Termux, atau laptop.

### Acceptance Test — catat hasil, bukan tebakan

Jalankan T01–T10 dalam brief, tambah uji umum berikut. Tandai Lulus/Gagal/Belum diuji dan catat gejala serta versi HTML. Gunakan stopwatch HP untuk perkiraan durasi; angka bukan jaminan performa semua HP.

| ID | Input / langkah | Hasil yang diharapkan |
|---|---|---|
| U01 | Event utama sah pada tab aktif | Feedback terlihat dalam ≤1 detik (kecuali antrean terjadwal; konfirmasi masuk antrean cukup) |
| U02 | JSON rusak, null, tipe tidak dikenal, salah tipe field | Tidak error dan tidak mengubah state mekanik |
| U03 | Gift coins 0, count negatif, room 0 | Gift tidak memberi skor/efek, count negatif ditolak, room 0 valid |
| U04 | Komentar kosong, HTML, sangat panjang | Tidak ada injeksi; teks dipotong/ditolak sesuai brief, moderasi berlaku |
| U05 | User sama 2 kali, ts hilang/acak | Cooldown atau aturan putaran berlaku; tidak menebak deduplikasi |
| U06 | Burst 100 komentar/detik 10 detik | Batas antrean/user/objek ditaati, drop tercatat; tab masih berfungsi |
| U07 | Diam ≥60 detik | Idle sesuai brief, tidak ada penonton palsu |
| U08 | Dua ukuran portrait dan reduced motion | Scene terbaca, tidak terpotong, feedback tetap ada |
| U09 | Reconnect nyata (4.5) | Satu socket, indikator berbeda, tidak ada reset tak diminta |
| U10 | Keluar simulator dan tutup debug | Timer burst berhenti, reset, event nyata saja |

Uji dua viewport pada HP berbeda jika tersedia. Jika hanya satu HP, uji ukuran aslinya dan tandai ukuran lain Belum diuji; jangan mengklaim pemeriksaan yang tidak dilakukan. Panel debug boleh scroll ketika dibuka; panggung live tidak. Perhatikan panas HP, lag sentuhan, penggunaan memori yang tampak lewat counter, dan ulang burst beberapa kali. Jangan menganggap 100/detik sebagai kapasitas resmi LinkTok.

## 4.5 Uji sambungan putus dan pulih

1. Keluar dari simulator lokal; pastikan socket tersambung.
2. Tekan **Hentikan** di LinkTok tanpa menutup tab scene. Kembali ke scene. Status socket harus terputus; status TikTok tidak diketahui.
3. Tekan **Mulai**, lihat port di kartu Server event, kembali ke scene.
4. Tunggu reconnect: siklus 2,5 detik ditambah waktu percobaan port (timeout 2 detik per port). Tab latar bisa ditunda Android; ukur pada tab aktif.
5. Bila port berubah, periksa koneksi ke port baru; bila halaman ikut gagal dimuat, buka kembali scene lewat LinkTok. Muat ulang bisa mereset data memori.
6. Pancing satu event, pastikan tidak diproses ganda. Catat hasil.

## 4.6 Uji alur live nyata

Setelah simulasi lolos, saatnya mencoba alur nyata:

1. Hentikan service di `LinkTok`.
2. Ganti mode ke **Keduanya** bila ingin popup bawaan juga tampil, atau tetap **WebSocket** bila hanya halaman scene.
3. Matikan Mode simulasi, isi username TikTok yang sedang live.
4. Tekan **Mulai**.
5. Buka Chrome dengan halaman scene, lalu pindah ke aplikasi TikTok dan mulai live dengan mode screen share.
6. Minta satu akun lain mengirim komentar, like, dan gift.

Beberapa hal yang perlu diperhatikan:

- **Jangan biarkan layar mati.** Atur waktu tidur layar ke "tidak pernah" selama pengujian.
- **Aktifkan mode Jangan Ganggu** agar notifikasi lain tidak muncul di layar live.
- **Kunci aplikasi di daftar recent** agar `LinkTok` dan Chrome tidak ditutup paksa.
- **Uji dengan akun tes dulu.** Jangan langsung live di akun besar dengan kode yang belum teruji.
- **Geser floating widget TikTok ke tepi.** Saat memakai mode Mobile Gaming / Screen Share, TikTok memunculkan ikon kamera atau komentar kecil yang ikut terekam bila dibiarkan di tengah layar.
- **Sembunyikan bilah alamat Chrome.** Buka menu Chrome lalu pilih **Tambahkan ke Layar Utama** (Add to Home Screen). Perilaku layar penuh bergantung pada Chrome dan halaman; periksa hasilnya, jangan anggap bilah URL pasti hilang.

## 4.7 Opsional — Zona aman UI TikTok LIVE

Bagian ini **opsional**. Lewati saja kalau halaman scene hanya diuji di Chrome atau di layar terpisah. Lakukan kalau halaman scene akan ditumpuk di atas siaran TikTok LIVE di HP yang sama, karena UI TikTok akan menutupi sebagian layar.

**Tidak ada angka resmi dari TikTok untuk LIVE.** Angka safe zone yang sering dikutip (atas 130 px, bawah 484 px, kiri 44 px, kanan 140 px) berlaku untuk video/iklan In-Feed, **bukan** LIVE. Angka di bawah adalah estimasi komunitas dari pengukuran layar HP; anggap sebagai margin, bukan ukuran pasti.

Estimasi area yang tertutup UI TikTok LIVE pada kanvas 1080×1920:

| Zona | Yang menutupi | Estimasi cakupan |
|---|---|---|
| Atas | Avatar host, nama, jumlah penonton, tombol tutup | 12–15% → ±230–280 px |
| Bawah | Feed komentar, input, tombol gift/like/share | 25–36% → ±480–690 px |
| Kanan (dari tengah ke bawah) | Hati/like dan gift combo | 12% → ±130 px |
| Tengah | Kosong — area paling aman | Y ±280–1240 px (±50% tinggi) |

Pedoman praktis:

- Taruh konten penting di **tengah-atas**, kira-kira Y 280–1240 px pada kanvas 1080×1920.
- Jangan taruh teks penting di **kuartal bawah** (di bawah ±1240–1400 px) atau di **tepi kanan bagian bawah**.
- Gift alert dan goal bar paling aman di tengah atau tepat di bawah header (±260 px dari atas), bukan di pojok.
- Label minimal ±500–600 px lebarnya di kanvas 1080 agar terbaca di HP.
- `env(safe-area-inset-top)` dan `env(safe-area-inset-bottom)` hanya menangani notch/gesture bar HP, **bukan** UI TikTok.
- Posisi UI bergeser antar versi aplikasi, rasio layar, ukuran font sistem, dan jumlah komentar. Verifikasi dengan live tes singkat di HP.

Kalau ingin menerapkannya, kamu bisa meminta chatbot menyesuaikan tata letak tanpa mengubah logika. Kirim prompt tambahan ini ke percakapan yang sama:

```text
Ubah HANYA posisi dan batas tata letak halaman. Jangan mengubah logika WebSocket, penanganan event, atau keamanan teks.

Anggap halaman ditampilkan di atas UI TikTok LIVE pada kanvas portrait 9:16, dengan estimasi area tertutup: atas 14% tinggi layar, bawah 34% tinggi layar, dan tepi kanan 13% lebar layar mulai dari tengah ke bawah.

Terapkan:
1. Definisikan variabel CSS --safe-top: 14vh; --safe-bottom: 34vh; --safe-right: 13vw; dan pakai di seluruh elemen HUD, sapaan, dan lampion.
2. Letakkan HUD (jumlah penonton/status) di bawah --safe-top dan tidak melewati --safe-right.
3. Letakkan sapaan follow/share/join di atas --safe-bottom.
4. Batasi kemunculan lampion dan efek gift di antara --safe-top dan --safe-bottom, dan jangan sampai masuk tepi kanan.
5. Teks penting tetap berada di tengah-atas layar; jangan ada elemen penting di kuartal bawah.
6. Tampilan harus tetap enak dilihat saat tidak ada event dan tidak ada elemen yang keluar layar.

Kembalikan kode utuh yang sudah diubah dalam satu blok kode.
```

Setelah kode baru dipasang, uji ulang Bab 4.3 dan lihat hasilnya di HP dengan UI TikTok aktif. Kalau ada elemen yang masih tertutup, geser ke atas atau ke tengah, lalu minta chatbot menyesuaikan lagi.

## 4.8 Checklist sebelum Go Live

- [ ] Semua event di Bab 4.3 dan T01–T10 brief telah diuji; event yang diabaikan tidak bereaksi.
- [ ] File HTML utama (dan aset pendamping) sudah ada di `LinkTok` lewat **Editor scene** atau **Pilih HTML**; tidak ada pesan gagal simpan, dan edit terakhir sudah tersimpan.
- [ ] Komentar dengan simbol HTML tidak merusak halaman.
- [ ] Sambungan pulih otomatis setelah `LinkTok` dihentikan dan dimulai lagi.
- [ ] Port cadangan diuji bila tersedia; jika belum bisa, catat Belum diuji.
- [ ] Halaman tetap enak dilihat saat tidak ada event.
- [ ] Halaman tidak error saat menerima event yang tidak dikenal.
- [ ] Tidak ada jaringan eksternal dari scene; aset hanya lokal dan WebSocket LinkTok. Debug/simulasi ditutup.
- [ ] Tampilan muat di layar portrait dan teks terbaca.
- [ ] Layar tidak tidur, notifikasi lain dimatikan, aplikasi dikunci.
- [ ] Akun tes sudah mencoba alur penuh.

Kalau ada yang gagal, jangan langsung menyalahkan AI atau `LinkTok`. Bab 5 berisi cara mencari penyebabnya dengan cepat.
