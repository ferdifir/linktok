# Bab 2 — Meracik Ide dari 8 Sinyal Penonton

## 2.1 Peta ide per event

Delapan event `LinkTok` bukan sekadar daftar fitur. Masing-masing punya karakter yang cocok untuk jenis reaksi berbeda.

| Event | Karakter | Cocok untuk |
|---|---|---|
| `comment` | Paling kaya: ada teks bebas | Kuis, voting, kutipan, tebakan, pemicu kata kunci, percakapan dengan karakter |
| `gift` | Paling bernilai dan mencolok | Efek besar, VIP, spawn monster, hadiah, papan donatur |
| `like` | Ringan dan sering datang berkelompok | Meteran, nyawa, suhu, progres bar, latar yang makin hidup |
| `follow` | Langka dan personal | Sambutan nama, stempel, bunyi khas, penghitung |
| `share` | Setengah langka | Pengali skor, pintu rahasia, ucapan terima kasih |
| `join` | Sangat sering saat live ramai | Sapaan singkat, denyut penonton, tidak cocok untuk efek besar |
| `room` | Angka agregat | Target penonton, skala suasana, indikator "ramai/sepi" |
| `status` | Bukan aksi penonton | Indikator sambungan, pesan error, overlay "menunggu live" |

Aturan praktisnya:

- **Komentar adalah otak interaksi.** Kalau idemu butuh penonton melakukan sesuatu, hampir pasti lewat `comment`.
- **Gift adalah momen panggung.** Satu gift layak mendapat reaksi yang lebih besar daripada satu komentar.
- **Like adalah latar.** Jangan jadikan like satu-satunya sumber hiburan; gelombangnya kecil dan cepat.
- **Join dan room adalah pengiring.** Pakai untuk memperkaya suasana, bukan sebagai pusat permainan.

## 2.2 Studi kasus: Salty Spitoon

Salty Spitoon adalah panggung 3D di mana penonton datang ke pintu klub bawah laut. Di pintu ada Reg, penjaga yang menilai apakah penonton cukup tangguh untuk masuk.

Pemetaannya ke delapan sinyal:

| Event | Reaksi di Salty Spitoon |
|---|---|
| `comment` | Penonton masuk antrean, ditanya, lalu komentarnya dinilai. Ada kata kunci pemicu dan aturan konten. |
| `gift` | Pengirim langsung masuk sebagai VIP tanpa uji. Pintu dibuka lebar, ada konfeti dan papan VIP. |
| `like` | Menggerakkan Toughness Meter dan memicu reaksi ringan seperti hujan hati. |
| `follow` | Reaksi ringan dan sapaan. |
| `share` | Reaksi ringan. |
| `join` | Menambah ramai suasana, tidak semua disapa satu per satu. |
| `room` | Menjadi konteks skala panggung. |
| `status` | Menentukan apakah panggung menampilkan pesan menunggu atau siap. |

Pelajaran penting dari Salty Spitoon:

1. **Satu event utama, satu alur.** Komentar memicu antrean dan penilaian, bukan lima hal sekaligus.
2. **Gift punya jalur khusus.** Penonton yang memberi hadiah tidak ikut antrean panjang.
3. **Antrean mencegah tabrakan.** Kalau sepuluh komentar datang berbarengan, panggung tetap memprosesnya satu per satu.
4. **Semua masuk lewat satu pintu.** Baik event dari TikTok maupun tombol simulasi memanggil fungsi yang sama, sehingga mode simulasi benar-benar mewakili kondisi asli.

## 2.3 Studi kasus kedua: layar kutipan dan suasana

Ide lain yang lebih sederhana: layar panggung menampilkan kutipan pilihan dari komentar penonton.

| Event | Reaksi |
|---|---|
| `comment` | Komentar yang berisi kutipan dalam tanda petik masuk antrean. Tag seperti `#hujan`, `#senja`, `#malam`, `#kopi`, `#salju` mengganti suasana latar sesuai cooldown. Kutipan perlu persetujuan host. |
| `gift` | Gift 1–5 koin memakai kutipan terakhir pengirim yang sudah disetujui. |
| `join` | Sapaan selamat datang singkat dengan antrean dan jeda. |
| `like`, `follow`, `share` | Diterima, tetapi tidak mengubah panggung utama. |
| `room` | Ditampilkan sebagai jumlah penonton. |
| `status` | Informasi koneksi TikTok, terpisah dari socket. |

Contoh ini menunjukkan bahwa tidak semua event harus bereaksi besar. Kadang event tertentu cukup "didengar" dan dicatat, sementara panggung utama tetap fokus pada satu pengalaman.

## 2.4 Formula Scene Brief

Ide bebas seperti "bikin live-nya seru" belum memberi tahu AI apa yang harus dibuat. Isi template ringkas ini dulu di catatan HP. Jika satu event tidak dipakai, tulis "abaikan".

```text
SCENE BRIEF
Nama panggung:
Pengalaman penonton (satu kalimat):
Mekanik utama + alasan ingin mengulang:
Visual Direction:
- Dunia/metafora, objek utama, posisi/ukuran:
- Warna (3–4), tipografi, animasi (durasi):
- Elemen yang tidak boleh dibuat:
Event | kondisi | perubahan state | feedback/durasi
comment |
gift |
like |
follow |
share |
join |
room |
status |
State awal, transisi dan reset:
Saat sepi:
Saat ramai: batas user, item, antrean, aturan saat penuh:
Saat putus/pulih:
Prioritas jika dua reaksi bertabrakan:
Moderasi: teks/nama yang boleh tampil dan cara persetujuan:
Acceptance Test: input | hasil yang harus terlihat
- Event utama:
- Event tidak valid dan duplikat:
- Sepi/ramai:
- Putus/pulih:
- Tampilan 360×640 dan 412×915:
```

Mulai sederhana. Contoh: panggung jendela hujan, kutipan di tengah, tiga warna redup, komentar #hujan mengubah latar dalam 800 ms, kutipan disetujui host sebelum tampil. Isi event lain dan batasnya dengan contoh lengkap Bab 3.7. Jadikan brief sebagai input TUGAS SAYA di Bab 3.

**Panggung sedang melakukan apa?** Itulah state. Misalnya pintu klub orisinal: IDLE (menunggu) → QUESTION (bertanya) → WAITING_ANSWER (satu peserta aktif) → JUDGING (menilai) → RESULT (hasil) → IDLE. Komentar yang masuk saat RESULT tidak boleh mengganti peserta aktif. Gift bisa punya antrean sendiri, tetapi aturan prioritas perlu ditetapkan dulu. Diagram alur sederhana seperti ini mencegah AI mengarang perilaku.

**Dua brief, satu mekanik:** kuis dapat terlihat seperti studio TV retro dengan papan soal dan lampu, atau arena kristal dengan jawaban seperti empat pintu. Pilih satu metafora, satu fokus, contoh warna dan letak. Ini lebih terarah daripada sekadar "modern".

## 2.5 Aturan ide yang berhasil di live

**1. Reaksi harus terlihat dalam satu detik.** Penonton tidak menunggu animasi pembuka. Event masuk, perubahan langsung tampak.

**2. Satu event, satu arti yang jelas.** Kalau gift memicu ledakan, perubahan warna, bunyi, dan papan skor sekaligus, penonton tidak tahu apa yang sedang dirayakan. Pilih satu momen utama.

**3. Harus tetap bisa dinikmati tanpa suara.** Banyak penonton menonton sambil mematikan suara. Efek visual tidak boleh bergantung pada audio.

**4. Jangan bergantung pada penonton membaca instruksi panjang.** Kalau butuh komentar dengan format tertentu, tulis contohnya di layar, bukan paragraf aturan.

**5. Siapkan keadaan sepi.** Live tidak selalu ramai. Panggung harus punya tampilan yang enak dilihat saat tidak ada event, bukan layar kosong yang membingungkan.

**6. Pikirkan apa yang terjadi saat event banjir.** Live besar bisa mengirim puluhan komentar per detik. Tentukan mana yang diabaikan, mana yang diantrekan, dan mana yang langsung diproses.

**7. Mulai dari satu mekanik.** Salty Spitoon tidak dimulai dengan lima permainan. Mulai dari satu interaksi yang jalan, uji, baru tambah.

## 2.6 Latihan lima menit

Tulis tiga ide pendek di catatan HP: nama panggung, objek utama, satu tindakan penonton, satu akibat yang terlihat, dan alasan mengulang interaksi.

Pilih satu yang paling sederhana, lalu isi template 2.4. Coba jelaskan keadaan awal, sepi dan ramai kepada teman tanpa istilah teknis. Jika masih sulit, sederhanakan mekanik. Bab 6 sudah berisi brief lengkap untuk jalur cepat; Bab 3.3 membantu review brief buatan sendiri.
