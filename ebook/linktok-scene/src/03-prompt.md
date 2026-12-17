# Bab 3 — Prompt Utama (Siap Copy-Paste)

## 3.1 Tiga bagian, satu metode

Chatbot tidak tahu tentang LinkTok atau selera visualmu. Prompt "buat game live yang keren" menyerahkan hampir semua keputusan kepadanya. Hasilnya mungkin berjalan, tetapi terasa seperti dashboard generik.

Gunakan tiga bagian berikut:

1. **System Contract** — aturan tetap: koneksi, data, keamanan, susunan kode.
2. **Scene Brief** — rancangan panggungmu: visual, interaksi, keadaan, batas.
3. **Acceptance Test** — input dan hasil yang harus dibuktikan di HP.

Jalur cepat: salin blok 3.2, lalu salah satu brief lengkap di 3.7 atau Bab 6. Jalur merancang sendiri: isi Bab 2.4, minta review (3.3), baru minta kode. Acceptance Test adalah bagian dari brief, bukan janji chatbot bahwa kode sudah berjalan.

## 3.2 System Contract — salin seluruh blok

Kontrak LinkTok di sini bersumber dari naskah dan contoh JSON di Lampiran B, bukan pemeriksaan APK baru. Aturan toleransi dan angka anggaran adalah pilihan rancangan halaman, bukan klaim tentang batas LinkTok.

```text
SYSTEM CONTRACT — SCENE LINKTOK
KERJA DAN OUTPUT
Mode: IMPLEMENT (ubah ke REVIEW bila brief belum matang).
Dalam REVIEW, jangan tulis kode. Daftar maksimal 5 keputusan
mekanik/visual yang belum jelas atau bertentangan, beri usulan
konkret, tunggu persetujuan.
Dalam IMPLEMENT, bila mekanik wajib bertentangan atau belum
ditentukan, ajukan pertanyaan spesifik. Untuk detail kecil,
pakai pilihan sederhana yang sesuai brief dan catat asumsi.
Jika jelas, langsung berikan satu blok HTML lengkap, kemudian
3-5 langkah pasang/uji dan catatan asumsi. Jangan basa-basi.
Jangan tambah fitur yang tidak diminta.

KONTEKS LINKTOK
- TikTok → LinkTok → WebSocket lokal → scene di Chrome HP sama.
- URL scene: http://127.0.0.1:<port>/scene/
- WebSocket: ws://127.0.0.1:<port>/live, port 8080–8089.
- Utamakan port location.port jika halaman berasal dari alamat
  loopback yang benar; lalu port terakhir berhasil (jika ada),
  lalu 8080–8089, tanpa duplikasi. Simpan port hanya setelah
  berhasil; localStorage gagal tidak boleh mematikan halaman.
- Satu socket/percobaan dan satu timer reconnect aktif.
  Percobaan tidak boleh menggantung: timeout 2 detik per port.
  Setelah satu siklus gagal atau socket putus, mulai ulang
  setelah 2,5 detik; tutup socket lama, abaikan callback lama.
  Event open bukan bukti koneksi TikTok. Jika port berubah,
  cek kartu Server event; buka ulang scene dari LinkTok bila perlu.
- Status transport (socket) dan status TikTok (event status)
  terpisah. Saat socket putus, status TikTok menjadi tidak diketahui.
- Tidak mengasumsikan pesan historis atau replay setelah reconnect.
- Semua path aset relatif dari index.html; bukan file://.

KONTRAK EVENT DARI NASKAH (satu objek JSON per pesan)
{"type":"comment","username":"@ani","message":"halo","ts":1797337187288}
{"type":"gift","username":"@budi","giftName":"Rose","count":2,"coins":6,"ts":1797337187288}
{"type":"like","username":"@ani","count":5,"ts":1797337187288}
{"type":"follow","username":"@budi","ts":1797337187288}
{"type":"share","username":"@ani","ts":1797337187288}
{"type":"join","username":"@dewi","ts":1797337187288}
{"type":"room","count":120,"ts":1797337187288}
{"type":"status","state":"connected","message":"contoh"}
Field | tipe | arti/validasi aplikasi
type | string | delapan tipe di atas
username | string | identitas tampilan, biasanya diawali @
message | string | teks bebas comment; pada status opsional
giftName | string | nama gift
count | bilangan bulat | gift/like > 0; room >= 0
coins | bilangan bulat | total koin pengiriman gift, BUKAN per item
ts | angka (opsional) | milidetik, bukan ID unik
state | string | status TikTok; nilai "connected" ada di contoh
Like biasanya 1–5 per gelombang; jangan kalikan coins dengan count.
Angka, identitas dan contoh di atas tidak menetapkan batas resmi APK.

VALIDASI DEFENSIF HALAMAN (bukan kontrak APK baru)
- try/catch JSON.parse di batas transport; abaikan null, array,
  JSON rusak, type tak dikenal, field wajib yang salah tipe.
- Abaikan angka negatif, pecahan atau bukan safe integer; count
  nol hanya sah untuk room. Gift coins=0 tidak memicu hadiah/skor.
  Tidak melakukan koersi string ke angka.
- Trim username; kosong → abaikan untuk mekanik per pengguna;
  username bukan ID akun yang terverifikasi. Potong label yang
  tampil hingga 24 karakter, jangan gunakan label terpotong
  sebagai kunci identitas. Tolak kunci lebih dari 128 karakter.
- Comment kosong setelah trim diabaikan. Batasi teks tampilan
  maksimum 120 karakter (brief boleh lebih ketat); tolak input
  lebih dari 1000 karakter sebelum pemrosesan.
- ts hilang/tidak valid tidak memblokir event. Gunakan jam lokal
  monotonic untuk cooldown/deadline; proses menurut urutan tiba.
  Jangan mengurutkan berdasarkan ts. Tidak ada ID event unik:
  jangan deduplikasi semua payload identik; terapkan aturan
  per user/putaran sesuai brief. Jangan klaim exactly-once.
- Untuk status, tampilkan connected atau label netral/status
  tidak dikenal secara aman; jangan menebak enum LinkTok.
  Jangan menampilkan message status mentah di panggung.
- room = angka terbaru, bukan dijumlahkan.
- Jangan tampilkan teks bebas penonton otomatis tanpa kebijakan
  moderasi brief. textContent mencegah injeksi, bukan kata kasar.

BENTUK KODE
- Satu index.html (di bawah 5 MB, target <= 250 KB tanpa aset).
  HTML/CSS/JS biasa, tanpa build, backend, API key, CDN, font
  online, fetch/XHR atau koneksi eksternal.
- Semua aset lokal/buatan sendiri. Gunakan textContent dan
  createElement; jangan gunakan innerHTML atau eval.
- Tepat satu CONFIG di awal script berisi semua angka/warna/
  durasi yang perlu diedit; state terpisah untuk data runtime.
- validateEvent(raw) → objek valid atau null.
- handleEvent(raw) → validasi lalu switch 8 tipe, default abaikan.
  WebSocket dan simulator memanggil fungsi yang sama.
- render() menggambar state tanpa membuat timer atau socket.
  Gabungkan render lewat satu requestAnimationFrame terjadwal
  bila state berubah; bila animasi kontinu, pakai satu loop saja.
- Pisahkan connect(), tick(now), dan resetScene(). Reset data/
  timer scene tanpa menggandakan koneksi atau handler.
- Simulasi lokal opt-in (?debug=1), tombol fixture, burst dan reset.
  Saat simulator aktif, jangan campur event nyata: tutup socket
  dan hentikan reconnect. Keluar simulasi: reset lalu sambung lagi.
  Panel debug/moderasi boleh scroll saat dibuka; scene tidak.
  Label SIMULASI jelas; debug tersembunyi saat live.
- Debug: status transport/TikTok, port, 10 event terakhir,
  jumlah antrean/objek/rekaman, error terakhir; teks aman.
  Tambahkan penghitung event diterima, ditolak dan dibuang.
- Jangan simpan data penonton permanen. Memori terbatas.

PERILAKU UMUM DAN ANTI-SLOP (default)
- Reaksi/konfirmasi event sah yang diterima untuk mekanik utama
  terlihat <= 1 detik saat tab aktif pada beban normal.
  Event yang diabaikan tidak perlu efek; untuk antrean,
  tampilkan konfirmasi/indikator jumlah item tanpa teks bebas.
- Batasi mekanik komentar maksimal 30 event/detik (jendela 1 detik;
  selebihnya dibuang, tercatat); brief boleh lebih ketat.
  Jangan batasi atau buang skor like/gift hanya demi animasi;
  gabungkan efek/render. Batasi penyimpanan per brief.
- Batas default: 40 partikel, 1 efek besar aktif, 3 efek antre,
  200 entri pengguna. Saat penuh ikuti brief; jika tidak ditentukan,
  buang efek tertua yang menunggu, tolak identitas baru.
  Hapus DOM/timer kedaluwarsa; tidak ada antrean tak terbatas.
- Scene tetap terbaca tanpa audio pada 360×640 dan 412×915.
  Kanvas portrait tanpa scroll horizontal/vertikal pada scene.
  Reduced motion: hilangkan getaran/partikel, pertahankan feedback.
- Satu fokus visual; jangan default ke dashboard SaaS, navbar,
  kartu bertumpuk, badge dekoratif, gradient neon, emoji dekoratif.
  Brief boleh memilih gaya tersebut secara sengaja.
- Tidak ada aktivitas penonton palsu saat live sepi.
  Jangan meniru aset atau karakter milik pihak lain.

KRITERIA SELESAI
Cek statis: 8 tipe diperiksa; field cocok; file lengkap;
satu jalur event; nilai/state/antrean terbatas; aturan konflik
jelas; tidak ada jaringan eksternal; teks tidak dirender sebagai HTML.
Periksa setiap Acceptance Test di brief terhadap implementasi.
Laporkan "belum diuji runtime" kecuali benar-benar menjalankannya;
bedakan pemeriksaan kode dengan hasil pengujian nyata.
Lampirkan langkah uji di HP; jangan mengarang hasil lolos.

TUGAS SAYA / SCENE BRIEF
[tempel brief lengkap dari Bab 2.4, 3.7 atau Bab 6 di sini]
```

## 3.3 Pakai di chatbot gratis

1. Buka chat baru. Tempel System Contract dan Scene Brief dalam pesan yang sama.
2. Jika masih merancang sendiri, ubah mode menjadi REVIEW. Baca usul AI. Jawab keputusan penting, perbarui brief, lalu minta IMPLEMENT sesuai brief final.
3. Jika blueprint sudah lengkap, langsung IMPLEMENT. Jangan biarkan AI mengubah aturan hanya agar kode lebih pendek.
4. Simpan blok kode sebagai `index.html` — bisa ditempel langsung lewat **Editor scene → Buat file baru** di `LinkTok`, atau disimpan di editor HP lalu dipilih lewat **Pilih HTML**. Nama file dari chatbot (mis. `gemini-code-….html`) juga boleh: `LinkTok` tetap menganggapnya halaman utama dan menampilkan nama aslinya. Bila jawaban terpotong, jangan jalankan file separuh; minta kelanjutan tepat dari baris terakhir atau pecah HTML/CSS dan script menjadi beberapa balasan/file (mis. `css/style.css`, `app.js`) yang bisa disatukan lewat **Editor scene**.
5. Simpan brief dan versi file — di catatan HP atau sebagai salinan file di folder scene lewat **Editor scene**. Setelah lolos uji, buat cadangan.

Prompt review tambahan:

```text
Review brief saja. Buat tabel: keputusan belum jelas | dampak |
usulan angka/aturan. Fokus pada konflik event, state, idle,
batas beban, moderasi dan posisi visual. Jangan tulis kode.
```

## 3.4 Anti-slop: ubah kata sifat menjadi keputusan

| Hindari jika berdiri sendiri | Tulis sebagai keputusan |
|---|---|
| Modern dan elegan | Latar hitam, teks krem serif, satu objek besar, tanpa kartu |
| Animasi keren | Objek naik 24 px dalam 400 ms, bertahan 2 detik lalu hilang |
| Game profesional | Target, indikator nyawa, feedback serangan, state menang/kalah |
| Ringan | Maksimal 40 partikel; hapus efek setelah 1 detik |
| Responsif | Tidak terpotong pada 360×640 dan 412×915 |
| Interaktif | Komentar valid menambah 1 poin dan indikator berubah |
| Tidak membosankan | Saat idle, objek berayun perlahan tiap 8 detik |
| Unik | Panggung seperti jendela kafe, bukan dashboard angka |

Kata sifat boleh menjadi arah kreatif, tetapi keputusan penting harus mempunyai contoh, kondisi, posisi, durasi atau ukuran. Jangan mengukur semua hal secara paksa: nuansa hangat bisa menjadi tema, asalkan palet dan komposisinya jelas.

## 3.5 Dari prototipe ke live-ready

- **Functional Prototype:** event benar, skor benar, state benar. Uji dulu tanpa efek berat.
- **Designed Scene:** pilih metafora panggung, palet, tipografi, feedback visual. Misalnya kuis terasa seperti studio TV, bukan formulir ujian.
- **Live-Ready:** jalankan uji sepi, banjir, reconnect, layar asli dan moderasi. Jangan mengaku live-ready sebelum lulus.

Untuk polish, kirim:

```text
Ubah hanya CSS dan render visual sesuai Visual Direction di brief.
Pertahankan handleEvent, nilai CONFIG mekanik, state, prioritas,
moderasi dan koneksi. Kembalikan HTML utuh. Sebutkan tes yang
harus diulang; jangan mengklaim telah menjalankannya.
```

## 3.6 Prompt tambahan dan revisi aman

**Debug / simulasi:** "Buka panel ?debug=1 sesuai System Contract. Tambahkan fixture T01–T10 dari brief, plus burst dan reset. Gunakan handleEvent yang sama, jangan duplikasi logika."

**Perubahan kecil:** "Ubah hanya [bagian]. Perilaku yang harus tetap: [ID tes]. Kembalikan file lengkap. Catat perubahan dan uji ulang."

**Konteks keliru:** "Ini halaman milik saya, membaca JSON dari WebSocket loopback LinkTok. Tidak ada login, scraping, API TikTok atau akses internet dari halaman. Gunakan kontrak yang saya tempel." Jika chatbot tetap tidak bisa membantu, pilih chatbot lain; jangan memaksanya mengakali aturan.

## 3.7 Contoh Scene Brief lengkap — Layar Kutipan & Suasana

Tempel blok berikut setelah System Contract. Angka di sini adalah rancangan scene contoh, bukan limit LinkTok.

```text
SCENE BRIEF: RUANG HUJAN
Identitas: jendela kafe malam; penonton menulis kutipan
dan memilih cuaca, lalu menunggu kata mereka tampil.
Visual: satu adegan portrait. Kutipan di tengah-atas (y 40%),
lebar 80%, serif 24–32 px, nama sans 14 px; status/room kecil
di y 16%. Sapaan di y 62%. Dasar #101820, teks #F5EBDD,
aksen #C49A6C. Tanpa kartu/neon. Hujan/salju max 40 partikel;
senja jingga, malam biru, kopi uap, salju putih. Crossfade 800 ms.
Mekanik: komentar bertanda petik mengisi antrean; tag mengubah
suasana; contoh instruksi di layar: "kutipan" atau #hujan.
Moderasi: seluruh teks bebas harus disetujui host sebelum
tampil, termasuk nama yang ditampilkan. Panel host (opt-in
?moderate=1, bukan simulator) punya setujui/tolak; simpan
maks 20 kandidat, buang tertua saat penuh. Tidak ada auto-approve.
Pada screen share, panel bisa terlihat saat dibuka; moderasi
sebelum live atau pada jeda. Nama tak disetujui tampil "Penonton".
Event | kondisi | reaksi
comment | teks dalam petik pertama, 1–120 karakter | kandidat
moderasi; cache komentar terakhir yang disetujui per user.
comment | tag pertama #hujan/#senja/#malam/#kopi/#salju,
tanpa peduli kapital, cooldown global 3 detik | ubah latar;
bila komentar juga berisi kutipan, kedua aksi boleh berlaku.
gift | coins 1–5 | tampilkan komentar terakhir yang sudah
disetujui dari pengirim selama 7 detik, atau "Terima kasih!"
jika tidak ada; coins lain abaikan.
like | semua | abaikan.
follow | semua | abaikan.
share | semua | abaikan.
join | user valid, cooldown 180 detik per user | sapaan
3 detik tanpa nama belum disetujui, antre maks 2.
room | valid | ganti jumlah penonton.
status | valid | info status TikTok; bukan status socket.
State: BASE (kutipan bawaan atau penonton), GIFT (override).
Mulai BASE dengan kutipan asli bawaan "Pelan-pelan juga maju."
Setiap 60 detik di BASE, ambil satu kutipan acak dari antrean
yang sudah disetujui (hapus setelah dipilih); jika kosong pakai
bawaan. Gift menyela BASE; simpan sisa waktu, kembalikan BASE
setelah antre gift habis. Gift lain antre maks 3; buang tertua
yang menunggu. Sapaan/latar independen, tidak menimpa kutipan.
Sepi: bawaan dan suasana tetap hidup; tidak ada user palsu.
Ramai: max 30 komentar/detik; antre kutipan 30 buang tertua;
moderasi 20; cache komentar/user dan cooldown max 200 user
masing-masing (eviksi tertua); tidak ada antre tak terbatas.
Saat socket putus: label offline, pergantian kutipan lokal
tetap berjalan; saat pulih lanjut tanpa mengarang event.
Acceptance Test (reset sebelum tiap tes kecuali disebut):
T01 #hujan → latar hujan; #salju dalam 3 detik → tidak berubah.
T02 "halo" → hanya kandidat; setujui → antre 1, setelah
60 detik tampil halo; tolak → tidak pernah tampil.
T03 comment kosong → tidak berubah; HTML literal pada kutipan
hanya kandidat, jika disetujui tampil teks, bukan elemen.
T04 gift 3 koin user dengan riwayat disetujui → tampil 7 detik
lalu kembali; gift 6 atau 0 → tidak mengubah kutipan.
T05 gift 3 tanpa riwayat → Terima kasih!; burst gift 10 → antre <=3.
T06 join user sama dua kali dalam 180 detik → satu sapaan.
T07 100 comment/detik × 10 detik → antre <=30, kandidat <=20,
tidak crash, counter drop bertambah.
T08 room 0 lalu 120 → tampil 0 lalu 120; status tidak mengubah WS.
T09 putus/mulai LinkTok → status WS pulih tanpa socket ganda.
T10 idle 60 detik → bawaan tetap tampil; dua viewport muat.
```

Moderasi sengaja dibuat ketat agar teks bebas tidak langsung muncul di siaran. Jika kamu tidak punya waktu menyetujui komentar, cukup gunakan tag suasana dan kutipan bawaan. Jangan menggantinya dengan filter kata yang dianggap sempurna.

Bab berikutnya membuktikan kode yang dihasilkan, bukan meminta chatbot memberi tanda centang kosong.
