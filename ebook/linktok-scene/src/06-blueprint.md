# Bab 6 — 4 Blueprint Ide Lain Tinggal Pakai

Salin System Contract (3.2), lalu ganti bagian TUGAS SAYA dengan salah satu blok berikut. Semuanya memakai angka rancangan scene, bukan batas resmi LinkTok. Uji di HP sesuai Bab 4. Identitas visual boleh kamu ubah, tetapi jangan mengubah mekanik tanpa memperbarui tes.

## 6.1 Kuis Komentar — Studio Kilat

**Konsep:** studio kuis TV; penonton ingin menjawab benar lebih cepat, bukan membeli kemenangan.

```text
SCENE BRIEF: STUDIO KILAT
Visual: panggung TV retro, papan soal tunggal y 20–43%,
empat pilihan A–D dalam dua baris y 44–64%; timer di atas
soal, pinggir cahaya kuning; navy #13213B, krem #FFF4D8,
kuning #FFCC4D, merah #B52F36; sans tebal 24 px soal,
18 px pilihan; tanpa kartu kaca. Efek benar flash outline
hijau 300 ms, salah outline merah 300 ms tanpa goyangan.
Instruksi tetap: "Ketik A, B, C, atau D".
Data lokal: 5 soal orisinal tetap, masing-masing 4 pilihan
unik dan 1 kunci; soal pertama "2 + 3?" A 4 B 5 C 6 D 7.
Terima hanya huruf atau teks pilihan yang cocok tepat setelah
trim dan lowercase. Jangan tampilkan komentar/nama mentah.
Nama peserta berupa label lokal P001 dst (maks 200).
Event | kondisi | reaksi
comment | QUESTION, pilihan cocok, peserta belum menjawab |
catat 1 jawaban (benar/salah); benar +1 skor, catat urutan
benar; indikator jumlah jawaban dan feedback berubah.
gift | coins >0 | nyalakan lampu apresiasi 600 ms, tanpa skor
atau hak menjawab tambahan; gabungkan jika sedang menyala.
like | valid | lampu tepi menyala 300 ms, gabungkan efek.
follow | valid | sapaan tetap "Selamat datang!" 2 detik.
share | QUESTION | tambah 5 detik, max +10 detik per putaran.
join | valid | abaikan.
room | valid | ubah jumlah penonton, bukan jumlah peserta.
status | valid | indikator TikTok.
State: QUESTION 30 detik → RESULT 4 detik → QUESTION berikut.
Pada RESULT tampilkan kunci dan maksimal 3 label penjawab
benar tercepat (urutan tiba, bukan ts), beserta skor kumulatif.
Tidak ada jawaban/share diterima setelah deadline; tick dahulu
sebelum handleEvent. Setelah 5 soal → END 8 detik tampil
3 skor kumulatif tertinggi (seri: label urutan masuk), reset.
Jika tidak ada jawaban, tampil "Belum ada jawaban benar".
Sepi: timer tetap jalan, tidak membuat jawaban palsu.
Ramai: 30 comment/detik maks, 200 peserta selama sesi;
tolak identitas baru jika penuh, hitung event valid lain.
Sapaan max 1 aktif + 2 antre, buang tertua; tidak menutup soal.
Koneksi putus: timer/soal tetap berjalan, label offline;
pulih tanpa reset atau replay. Tidak ada penyimpanan permanen.
Acceptance Test (reset tiap tes):
T01 B, b atau " 5 " dari user berbeda → masing-masing +1.
T02 user A lalu B dalam putaran → satu jawaban, skor 0.
T03 komentar kosong/X → tidak tercatat; user HTML → label aman.
T04 share 3x → deadline bertambah 10 detik saja.
T05 gift coins 6 count 2 → skor tetap; like juga tetap.
T06 saat RESULT kirim B → abaikan; soal berikut menerima user.
T07 201 identitas dengan jeda agar tidak kena rate limit → max 200; burst 100/detik ×10 detik → stabil.
T08 room 0 dan status connected → 0; status WS independen.
T09 putus/pulih → timer tetap maju, satu socket.
T10 lima putaran → END lalu reset; idle dan kedua viewport muat.
```

Gift dibuat sebagai apresiasi visual, bukan hak menjawab ulang. Ini pilihan desain agar kuis tetap mudah dipahami dan adil.

## 6.2 Voting dan Tarik Tambang — Arena Dua Kubu

**Konsep:** tali sungguhan secara visual, bukan dua kartu polling. Penonton melihat tarikan mereka mengubah posisi simpul.

```text
SCENE BRIEF: ARENA DUA KUBU
Visual: arena tali horizontal y 43%; garis tengah putih,
simpul di tengah dan dua tim siluet geometris orisinal.
Kubu MERAH #B93232 kiri, BIRU #235DA8 kanan, dasar #F3E8CF.
Label besar kedua tim, skor 24 px, timer y 20%; jelaskan
"#merah / #biru" di y 62%. Simpul bergerak 200 ms ease-out,
posisi 15–85% lebar. Tanpa dashboard, efek maks 20 partikel.
Mekanik: skor merah M, biru B; posisi simpul = clamp(50 +
35*(B-M)/max(1,B+M),15,85) persen. Skor tetap terlihat.
Event | kondisi | reaksi
comment | PLAY, tepat satu tag kubu (kapital diabaikan),
cooldown 500 ms/user | pilih kubu terakhir, +1 tarikan.
Jika dua tag berbeda atau tidak ada tag, abaikan.
gift | PLAY, coins>0 dan punya kubu | tambah
min(20,max(1,floor(coins/10))) ke kubu terakhir; jika belum
punya kubu abaikan; efek tali 400 ms.
like | PLAY, punya kubu | efek tepi kubu 250 ms, tanpa skor.
follow | PLAY, belum punya kubu | masuk kubu acak dan +1;
jika sudah punya kubu tidak berubah.
share | PLAY, punya kubu, cooldown 5 detik/user | +1 tarikan.
join | valid | abaikan.
room | valid | ganti indikator jumlah penonton.
status | valid | indikator TikTok.
State: PLAY 60 detik → RESULT 5 detik → PLAY reset skor,
pilihan kubu dan cooldown; tampil merah/biru menang
berdasarkan skor, atau SERI. Deadline diperiksa sebelum event;
RESULT mengabaikan aksi skor. room/status tetap diproses.
Sepi: tali diam, bendera berayun tiap 8 detik; seri bila 0:0.
Ramai: 30 comment/detik, 200 identitas per putaran, tolak
user baru ketika penuh; jumlah skor masing-masing cap
1.000.000 per putaran. Gabungkan render per frame, tanpa
antrean animasi tarikan. Tidak tampilkan nama/komentar.
Putus: label offline, ronde tetap jalan; pulih tanpa reset.
Acceptance Test (reset tiap tes):
T01 #MERAH → M=1; #biru dari user lain → B=1, simpul 50%.
T02 #merah #biru → tidak berubah; komentar kosong → tidak berubah.
T03 user sama 2 tag sah dalam 500 ms → hanya 1 tarikan.
T04 pilih biru; gift coins=25 count=3 → B dari 1 menjadi 3.
Gift coins=0 atau user tanpa tim → tidak berubah.
T05 follow baru → satu tim +1; follow ulang → tidak berubah.
T06 share dua kali dalam 5 detik → +1 saja; like tanpa skor.
T07 100 komentar/detik ×10 detik → identitas <=200,
render stabil; simpul selalu 15–85%.
T08 room 0 valid; room -1 ditolak. Status tidak mengubah skor.
T09 setelah 60 detik hasil sesuai skor, event saat RESULT
diabaikan, setelah 5 detik reset; putus/pulih tidak reset.
T10 idle seri; kedua viewport tidak terpotong, reduced motion aman.
```

## 6.3 Papan Like dan Gift — Panggung Apresiasi

**Konsep:** tiga posisi podium, seperti papan skor pertunjukan. Like tetap punya nilai; gift tidak dihitung dua kali.

```text
SCENE BRIEF: PANGGUNG APRESIASI
Visual: podium peringkat 2–1–3 di y 35–58%, podium 1 paling
tinggi; nama label dan angka terbaca (18 px); latar teater
arang #17191E, emas #D8B65B, krem #F7F2E8. Lampu sorot
statis, peralihan posisi 300 ms tanpa kedip; ticker y 63%.
Instruksi: "Like dan gift menambah poin". Tanpa card/sidebar.
Data user: key username utuh tervalidasi; label P001 dst.
Nama asli hanya tampil bila host menyetujui di panel opt-in
?moderate=1; max 20 kandidat nama, buang tertua, tidak auto-
approve. Saat screen share, buka panel hanya saat jeda.
Mekanik per user: L = total like, C = total coins; urutkan
dengan integer 10*C + L (poin tampil /10 dengan 1 desimal).
Seri: urutan masuk pertama lebih dulu. Cap L,C masing-masing
1.000.000. Tidak pernah coins*count.
Event | kondisi | reaksi
like | valid | L += count; bila melewati kelipatan 50 per user,
satu perayaan 600 ms meski melewati banyak milestone.
gift | coins>0 | C += coins; update ranking; perayaan 800 ms
jika coins >=10.
comment | tepat "!halo" | ticker teks tetap "Halo!" 3 detik;
tanpa teks penonton, cooldown 5 detik/user.
follow | valid | ticker "Terima kasih sudah mengikuti!" 3 detik.
share | valid | ticker "Terima kasih sudah berbagi!" 3 detik.
join | valid | abaikan.
room | valid | ganti jumlah penonton.
status | valid | indikator TikTok.
State: RUNNING terus; podium kosong tampil "Belum ada poin".
Efek dan ticker independen, satu efek besar aktif; gift
prioritas atas like yang menunggu, tidak memotong efek aktif;
max 3 efek antre buang tertua dari prioritas terendah;
ticker 1 aktif + 2 antre, buang tertua.
Sepi: lampu statis, skor tetap, tidak ada peringkat palsu.
Ramai: max 200 record user (like/gift/comment dengan cooldown
memakai batas bersama); tolak identitas baru saat penuh,
data lama tetap. Render skor max sekali per frame.
Reset hanya tombol host di panel debug atau muat ulang scene.
Putus: label offline dan skor tetap; pulih tidak mereset.
Acceptance Test (reset tiap tes):
T01 like count=5 → L=5, poin 0.5.
T02 gift count=3 coins=12 → C=12, poin 12.0 (bukan 36).
T03 L=49 lalu count=5 → L=54 dan satu perayaan.
T04 dua user poin setara → user pertama tetap di atas.
T05 !halo → ticker Halo!; HTML bebas → tidak tampil.
T06 nama tidak disetujui → label P; setujui → nama aman.
T07 201 user (like 1 tiap user) → record <=200; burst like/gift tidak hilangkan
skor user yang diterima kecuali cap; antre efek <=3.
T08 gift 0, count -1, JSON rusak → tidak mengubah poin.
T09 putus dan pulih → ranking tetap, satu socket.
T10 room 0, status, idle; reset skor, kedua viewport muat.
```

## 6.4 Mini-Game Reaktif — Monster dan Nyawa

**Konsep:** satu monster orisinal dari bentuk geometris, diserang bersama oleh penonton. Tidak perlu aset game lain.

```text
SCENE BRIEF: PENJAGA KRISTAL
Visual: gua batu biru tua #152B36, monster kristal buatan
sendiri dengan tiga tanduk geometris warna #83DBCF,
mata bulat, retakan cahaya. Monster pusat y 37%, lebar 48%.
HP monster di y 20%, HP tim di y 62%, teks 18 px dan angka
HP terlihat. Instruksi "Ketik serang • Like untuk pulih".
Serangan kilat putih 150 ms, kalah pecahan max 30 partikel
2 detik; tanpa efek getar layar. Reduced motion pakai label.
Mekanik: ronde 1 HP monster 20, HP tim 100; max HP monster
min(200,20+5*(ronde-1)), ronde max 37. Monster menyerang
tim -5 setiap 3 detik ketika ACTIVE; saat offline/idle tetap
berjalan, tidak dianggap aksi penonton.
Event | kondisi | reaksi
comment | ACTIVE, tepat "serang" atau "tembak" setelah
trim/lowercase, cooldown 500 ms/user | monster HP -1;
jangan proses ulang satu komentar.
gift | ACTIVE, coins>0 | monster max HP dan HP sekarang
naik min(10,max(1,floor(coins/10))) hingga cap 200
(tambah hanya selisih max HP); kilat aura 400 ms.
like | ACTIVE | HP tim +count sampai 100.
follow | ACTIVE | HP tim +1 sampai 100.
share | ACTIVE | HP tim +1 sampai 100.
join | valid | abaikan.
room | valid | ganti jumlah penonton.
status | valid | indikator TikTok.
State: ACTIVE → WIN (monster 0) atau LOSE (tim 0), 2 detik
→ ACTIVE. WIN naik ronde (cap 37), LOSE ulang ronde yang sama.
Keduanya reset HP tim 100, HP monster ke rumus ronde, cooldown.
Periksa deadline serangan monster sebelum event. Jika tim
mencapai 0 pada tick, LOSE lebih dulu; event selanjutnya
saat WIN/LOSE diabaikan kecuali room/status. Tidak ada gift
atau serangan tertunda. Timer serangan berikut dari awal ACTIVE.
Sepi: monster bernapas tiap 3 detik; permainan dapat kalah
karena serangan monster, tanpa penonton palsu.
Ramai: <=30 comment/detik, max 200 key cooldown per ronde,
tolak penyerang baru jika penuh; gabungkan efek serangan,
max 30 partikel, tidak antre. HP tidak negatif.
Putus: label offline, ronde tetap jalan; pulih tanpa replay.
Acceptance Test (reset tiap tes):
T01 serang user A → monster 19; "SERANG" user B → 18.
T02 user A dua serangan <500 ms → -1 saja; "menyerang" abaikan.
T03 gift coins=5 count=3 → monster max/current 21;
coins=0 tidak berubah; gift berulang max HP <=200.
T04 setelah tick pertama tim 95; like 5 →100; like lagi →100.
T05 20 user berbeda serang sebelum tim kalah → WIN 2s,
ronde 2 HP 25.
T06 tanpa heal hingga tim 0 → LOSE 2s, ulang ronde HP tim100.
T07 event serang/gift saat WIN/LOSE → tidak ubah HP.
T08 burst 100 comment/detik ×10 detik → max 200 cooldown,
partikel <=30, tidak negatif; malformed JSON aman.
T09 putus/pulih, label benar, tidak menggandakan tick/socket.
T10 room 0, status, idle dan kedua viewport muat.
```

## 6.5 Cara memilih blueprint

| Kalau kamu ingin... | Pilih |
|---|---|
| Interaksi yang mudah dipahami penonton baru | Studio Kilat |
| Live kompetitif dan kerja sama | Arena Dua Kubu |
| Apresiasi like dan donasi | Panggung Apresiasi |
| Nuansa gaming dan aksi cepat | Penjaga Kristal |

Mulai satu blueprint, jalankan acceptance test, lalu polish. Angka, warna, dan mekanik di Bab 6 adalah pilihan contoh yang dapat kamu ubah; ubah brief dan tes bersamaan. Jangan gabungkan empat permainan sebelum masing-masing stabil.
