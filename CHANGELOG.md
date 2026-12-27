# Changelog — LinkTok (Android)

Semua perubahan penting pada aplikasi dicatat di sini.

## [0.2.6] - 2026-12-27

### Peningkatan versi
- **Versi aplikasi dinaikkan ke 0.2.6 (versionCode 8)** untuk rilis build berikutnya.

### Diubah
- **Pratinjau Alert pack & posisi kini mengikuti sumber alert**: saat sumber
  Sociabuzz dipilih dan gaya alert sudah diambil, pratinjau memakai renderer
  native Sociabuzz (`SociabuzzAlertView`, Style 1 atau Style 2 sesuai pilihan)
  alih-alih popup LinkTok bawaan. Sumber TikTok tetap menampilkan popup
  Alert pack seperti sebelumnya.
- **Kartu pratinjau menjadi pratinjau penuh**: teks koordinat, skala, dan
  petunjuk panjang dihapus dari kartu; slider **Lebar maksimum** dan **Berapa
  lama muncul** dipindah ke kartu terpisah. Skala tetap bisa diubah dengan
  cubit dua jari.
- **Posisi potret dan lanskap disimpan terpisah** (`pos_x_landscape`/
  `pos_y_landscape` di `OverlayConfig`), dan kartu pratinjau punya toggle
  ringkas **Potret / Lanskap** mengambang di pojok kanan atas. Overlay memakai
  setelan sesuai orientasi layar saat alert tampil, sehingga posisi yang diatur
  di pratinjau lanskap sama dengan yang muncul saat game lanskap.
- **Skala alert Sociabuzz ikut menskalakan padding, jarak GIF, dan ukuran
  gambar** (bukan hanya teks), sehingga cubit terasa sebagai ukuran keseluruhan.

### Catatan rilis
- Build release R8 + resource shrinking berhasil untuk v0.2.6 (versionCode 8).

## [0.2.5] - 2026-12-27

### Peningkatan versi
- **Versi aplikasi dinaikkan ke 0.2.5 (versionCode 7)** untuk rilis build berikutnya.

### Ditambahkan
- **Alert pack Sociabuzz gaya TRIBE (Style 1 & Style 2) dirender native**:
  popup donasi dari sumber Sociabuzz tidak lagi memakai popup `Donasi` biasa,
  melainkan digambar dengan `SociabuzzAlertView` (tanpa WebView) sesuai
  konfigurasi dashboard Sociabuzz.
  - **Ambil gaya alert** dari halaman overlay Sociabuzz (tanpa login):
    `SociabuzzAlertConfigFetcher` membaca
    `sociabuzz.com/pro/tribe/alert1/v3/<id>` dan
    `sociabuzz.com/pro/tribe/alert2/v3/<id>` — warna (`#amount`/`#fullname`
    `colorAmount`, `#from-label` `colorFrom`, `#note` `colorNote`, `.color1`/
    `.color2` untuk kartu Style 2), `show_currency`, `min_amount_to_show`,
    GIF (`const src`, status `#gif_data`), suara default (`def_sound`), dan
    daftar `customAlert`. Disimpan di prefs (`SociabuzzAlertConfigStore`),
    disinkron diam-diam saat mulai dan lewat tombol **Ambil gaya alert**.
  - Pemilih **Style 1 · Teks / Style 2 · Kartu** di layar utama. Style 1:
    teks transparan ber-outline bayangan hitam; Style 2: kartu bersudut.
    Teks judul `<nominal> <dari> <nama>` (satu `TextView` ber-span warna agar
    wrap alami) + baris pesan, dengan wiggle `@keyframes wiggle` ala web.
  - Urutan suara mengikuti `sound_new()` di web: soundboard → custom alert →
    suara default (ditimpa `voicy_link`), lalu `tts`, lalu `voice_note`, dan
    cadangan `TextToSpeech` Android bila custom alert hanya punya `tts_text`.
    Diputar berurutan lewat `AlertAudioPlayer` (MediaPlayer).
  - Event `alert.hide` dari dashboard menyembunyikan alert berjalan (dan
    menghentikan suaranya); durasi tetap 12000 ms (`overlay_timeout`).
  - Filter `min_amount_to_show` berlaku untuk `notif`/`replay` (bukan `test`),
    termasuk aturan custom alert per nominal.
  - Tombol pratinjau (**Uji alert**) memakai gaya Sociabuzz bila konfigurasi
    sudah diambil.
  - Donasi dari sumber non-Sociabuzz tetap memakai popup `Donasi` / `AlertPack`
    seperti sebelumnya. Gaya custom (template Custom) tidak di-porting.

### Diperbaiki
- **Payload ber-`null` dari Sociabuzz tampil sebagai teks "null"** (mis.
  **Custom Test Alert** dashboard menampilkan `0 null`): `org.json` bawaan
  Android mengembalikan string `"null"` dari `optString()` untuk nilai null.
  Semua pembacaan field Sociabuzz kini lewat helper `JSONObject.str()` yang
  memperlakukan JSON null sebagai string kosong; nominal memakai
  `real_currency + real_amount` (atau `qty` + `traktir_item`) sehingga
  tampil `IDR12,000`.
- **Nama pendukung terpotong pada Alert Sociabuzz** ketika judul lebih lebar
  dari batas popup: judul kini satu `TextView` ber-span (wrap alami seperti
  span inline web) dengan `TextView.maxWidth` mengikuti batas lebar, tidak
  lagi 3 `TextView` sebaris yang saling menjepit. Bayangan teks Style 1
  dipertebal (mengikuti 5 lapis `text-shadow` web) supaya terbaca di latar
  terang.
- **Style 2 memakai warna teks yang benar**: di web Style 2 semua teks
  mewarisi `.color1`; sekarang nominal/nama/pesan di Style 2 memakai
  `colorText` (bukan warna Style 1).
- **`ACTION_RELOAD` tidak memanggil `startForeground`**: intent yang dikirim
  lewat `startForegroundService` bisa memicu
  `ForegroundServiceDidNotStartInTimeException` bila service belum jalan
  (muncul saat memuat ulang setelah ganti gaya alert). Sekarang
  `ensureForeground()` dipanggil seperti aksi lain.

### Verifikasi
- Diuji di TECNO LH6n (Android 14, 320 dpi) dengan build debug: **Ambil gaya
  alert** tersimpan (`style 1`, `colorAmount #00FF00`, `colorFrom #EEEEEE`,
  `colorNote #FFFF00`, `gifUrl`, `soundUrl`), render Style 1 dan Style 2,
  Dashboard **Test Alert** (`IDR10,000 dari Test`) dan **Custom Test Alert**
  (`IDR12,000 dari fred` + catatan `helo`, GIF, wiggle) tampil tanpa teks
  "null" atau terpotong.

## [0.2.4] - 2026-12-26

### Peningkatan versi
- **Versi aplikasi dinaikkan ke 0.2.4 (versionCode 6)** untuk rilis build berikutnya.

### Ditambahkan
- **Kamera overlay lokal (port fitur LinkCam)**: pratinjau kamera mengambang di
  atas aplikasi/game lain lewat `CameraOverlayService` (foreground service tipe
  `camera`, `TextureView` + Camera1). Berdiri sendiri dari `OverlayService`,
  server/live, kuota, dan redeem — tidak memerlukan koneksi jaringan.
  - Kartu **Kamera overlay** di layar utama: status aktif/nonaktif, tombol
    **Mulai kamera** / **Hentikan kamera**, dan **Pengaturan**.
  - Layar **Pengaturan kamera**: bentuk (lingkaran, persegi, sudut membulat,
    persegi panjang) dan rasio, ukuran, opasitas, warna dan ketebalan bingkai,
    kunci posisi, tembus sentuhan, pindah ke tengah, kamera belakang/depan,
    cermin, rotasi, zoom, senter, serta hemat baterai.
  - Interaksi: geser untuk memindahkan, cubit untuk mengubah ukuran
    (104–420 dp), ketuk untuk menampilkan bilah kontrol (ganti kamera,
    kecilkan, pengaturan, stop) yang hilang otomatis setelah 3,5 detik, mode
    mini bubble, dan kunci posisi/ukuran.
  - Notifikasi kontrol terpisah (`camera_overlay_controls`): kecilkan/pulihkan,
    tembus sentuhan (opasitas dibatasi 75%), dan hentikan kamera.
  - Izin `FOREGROUND_SERVICE_CAMERA`; izin kamera dan overlay diminta hanya
    saat **Mulai kamera** ditekan. Salinan izin **Kamera** di layar utama
    mencakup kamera overlay dan halaman scene. Fitur kamera tetap opsional
    (`android.hardware.camera` `required="false"`).

### Verifikasi
- Build release R8 + resource shrinking berhasil untuk v0.2.4 (versionCode 6).
  APK ditandatangani sertifikat release (`CN=LinkTok, O=Ferdifir, C=ID`) dan
  dipublikasikan di `https://linkgo.my.id/downloads/linktok.apk`
  (SHA-256 `9e0e40dd5ec53d95ef2124bb6b0c94ef83159ba7a1f6bd4bd5e374a54f3db9af`).
- Diuji di TECNO LH6n (Android 14) memakai APK release R8: kartu kamera
  overlay, mulai/stop kamera sebagai foreground service tipe `camera`, dan
  layar **Pengaturan kamera** berjalan tanpa crash/force close, tanpa aktivasi
  live maupun koneksi server.

## [0.2.3] - 2026-12-25

### Peningkatan versi
- **Versi aplikasi dinaikkan ke 0.2.3 (versionCode 5)** untuk rilis build berikutnya.

### Ditambahkan
- **Sumber event Sociabuzz TRIBE**: pilihan **Sumber event: TikTok / Sociabuzz**
  di layar utama. Tempel link overlay Sociabuzz (atau channel id-nya), lalu
  `SociabuzzClient` membaca alert dukungan langsung tanpa backend: auth
  `sociabuzz.com/pro/ably/auth`, tukar token Ably, dan langganan SSE channel
  overlay. Event `notif`/`test`/`replay` dipetakan ke event `donation`
  (`username`, `message`, `amount`, `currency`).
  - Popup **Donasi** baru di Alert pack (ikon 💝, nominal Rupiah, pesan
    pendukung, TTS, default aktif); event juga diteruskan ke WebSocket `/live`
    untuk halaman scene.
  - Tombol **Uji koneksi** memeriksa auth, token, dan sambungan SSE; status
    tersambung/menunggu/gagal tampil di kartu status. Mode simulasi tetap
    khusus sumber TikTok; sumber Sociabuzz tidak memerlukan username TikTok
    atau kuota live.
  - Catatan: endpoint Sociabuzz bersifat internal dan bisa berubah; link
    overlay bersifat rahasia dan jangan dibagikan. Diverifikasi di perangkat
    (TECNO LH6n): uji koneksi `Terhubung ke kanal …` dan Test Alert tampil
    sebagai popup `Donasi — Test · Rp10.000`.
- **Pemilih file di viewer scene**: `SceneWebViewActivity` kini
  mengimplementasikan `WebChromeClient.onShowFileChooser` memakai
  `FileChooserParams.createIntent()` dan `StartActivityForResult`, mendukung
  pilihan tunggal/ganda dan mengembalikan URI dari galeri/file ke
  `<input type="file">`. Callback dibersihkan saat batal atau activity
  ditutup. Diverifikasi di TECNO LH6n (Android 14): tombol **Pilih video
  layar** membuka photo picker, video terpilih tampil di scene.
- **Izin file & galeri**: manifest menambahkan `READ_EXTERNAL_STORAGE`
  (Android 12 ke bawah), `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`,
  `READ_MEDIA_AUDIO`, dan `READ_MEDIA_VISUAL_USER_SELECTED`. Kartu **Izin**
  di layar utama punya baris **File & galeri** yang meminta izin runtime
  sesuai versi Android, termasuk akses terbatas (foto/video pilihan) di
  Android 14+. Diverifikasi di TECNO LH6n (Android 14): allow all, allow
  limited access, dan deny semuanya memperbarui status dengan benar.
- **Release hardening (R8)**: build release kini memakai `isMinifyEnabled` +
  `isShrinkResources` dengan `app/proguard-rules.pro`. Nama class internal
  disamarkan (kecuali komponen manifest, bridge JS `TtsBridge`, dan bridge
  native engine), kode tak terpakai dipangkas, dan library engine internal
  memakai namespace `com.ferdifir.linktokbridge` agar consumer rule-nya tidak
  menjaga seluruh package aplikasi. Mapping disimpan di
  `app/build/outputs/mapping/release/mapping.txt`.
- **Viewer scene WebView internal** — satu-satunya cara membuka halaman dari
  `LinkTok`: tombol **Buka halaman scene** dan **Buka halaman tes** di layar
  utama serta menu editor semuanya membuka viewer ini. Jalur browser
  (`ACTION_VIEW`) dihapus.
  - `SceneWebViewActivity`: full-bleed portrait/immersive (cutout + system bar
    tersembunyi, keep screen on), `javaScriptEnabled` + `domStorageEnabled`,
    navigasi hanya ke `127.0.0.1`/`localhost` pada port server aktif, error
    overlay + **Muat ulang**, layar error HTTP, dan penanganan
    `onShowCustomView`/`onHideCustomView` untuk Fullscreen API.
  - `network_security_config.xml`: cleartext hanya loopback (`127.0.0.1`,
    `localhost`); host lain tetap HTTPS.
  - Shim `speechSynthesis`/`SpeechSynthesisUtterance` (document-start via
    `androidx.webkit:webkit:1.18.0`) di atas JS bridge `LinkTokTts` ke
    `TextToSpeech` native, termasuk locale id-ID, rate/pitch, dan
    `AudioAttributes` media; `TextToSpeech` tetap dimatikan saat activity
    ditutup.
  - Manifest menambahkan izin `CAMERA`, `RECORD_AUDIO`, dan
    `MODIFY_AUDIO_SETTINGS` (fitur kamera/mikrofon `required=false`).
    Kartu **Izin** di layar utama punya baris **Kamera** dan **Mikrofon**
    untuk meminta izin runtime; `WebChromeClient.onPermissionRequest` juga
    meminta izin saat halaman loopback memanggil `getUserMedia`, lalu
    memberi/menolak resource kamera/mikrofon sesuai hasil izin.
  - Remote debugging WebView hanya aktif pada build `debuggable`.
  - Verifikasi perangkat 2026-12-19 (TECNO LH6n, Android 14, WebView
    `159.0.8154.107`): scene M3 tampil full-bleed; `localStorage` + WebSocket
    `/live` tersambung; event uji `like` menaikkan agregat Suka 18 → 23; shim
    `speechSynthesis` id-ID memanggil Google TTS native dan callback
    `start`→`end` diterima (±3,2 dtk); Fullscreen API masuk
    (`document.fullscreenElement = stage`), Back keluar fullscreen, Back kedua
    kembali ke `MainActivity`; tanpa crash/FATAL. Detail dan batasan:
    `docs/webview-device-test.md`.
- **Editor scene bawaan** (tombol **Editor scene** di kartu *Halaman scene*):
  sunting HTML/JS/CSS langsung di `LinkTok` tanpa aplikasi editor lain.
  - Memakai **Sora Editor 0.24.6** + `language-monarch` dan
    `monarch-language-pack` untuk pewarnaan sintaks (HTML, CSS, JavaScript,
    TypeScript, XML, Markdown, SCSS) dengan tema gelap `ayu-dark`; tanpa
    modifikasi library, atribusi dan teks lisensi tersedia di menu
    **Lisensi editor**.
  - File HTML utama tetap disimpan fisik sebagai `index.html`, tetapi editor,
    kartu Halaman scene, dan header menampilkan **nama asli file** dari
    chatbot (mis. `gemini-code-….html`); mengganti nama file utama hanya
    mengubah nama tampilan.
  - Strip tab file untuk berpindah file; buat file baru (boleh bersubfolder,
    mis. `css/style.css`); impor file dari HP lewat pemilih dokumen; ganti
    nama; **Jadikan halaman utama** untuk file `.html`/`.htm` lain (isinya
    dipindah ke `index.html`, nama aslinya disimpan, file sumber dihapus);
    hapus file pendamping (HTML utama dilindungi).
  - I/O berjalan di satu executor; simpan otomatis saat pindah file atau
    keluar activity plus tombol **Simpan** manual. File biner / UTF-8 tidak
    valid dan file > 5 MB ditolak dengan pesan yang jelas.
  - Menu **Buka halaman scene** menyimpan suntingan lalu membuka
    `http://127.0.0.1:<port>/scene/` di viewer WebView internal (bila server
    aktif dan halaman utama tersedia).
- **Pratinjau interaktif untuk posisi & ukuran overlay** di layar Alert pack:
  layar mini berbentuk sesuai orientasi perangkat; popup bisa **diseret
  (drag)** dengan satu jari dan **dicubit (pinch)** dua jari untuk skala
  (`0.5×..2.0×`, snap 0,05×).
  - Posisi kini disimpan sebagai **persen lebar/tinggi layar** (titik tengah
    popup), bukan `anchor` + margin px → otomatis pas saat portrait maupun
    landscape; setelan lama dimigrasikan sekali saat dibaca.
  - Label live menampilkan *Titik tengah: N% lebar, N% tinggi layar* dan skala
    aktif.
  - Overlay asli dan pratinjau memakai rumus yang sama (`AlertStyle.kt`), jadi
    hasil pratinjau = hasil di layar; posisi popup dijepit agar tidak keluar
    layar dan ikut menyesuaikan saat layar diputar.
  - `OverlayService.reload()` (`ACTION_RELOAD`) menggambar ulang window tanpa
    menyalakan ulang service saat setelan berubah.
  - Menyimpan template per event kini memanen isian `EditText` yang terakhir
    diketik walau belum blur.
  - Slider Material di-snap ke step terdekat supaya nilai lama yang tidak
    kelipatan step tidak ditolak.
- **Pilihan mode Overlay / WebSocket / Keduanya** di layar utama.
  - *Overlay*: hanya popup alert di layar; server WebSocket lokal tidak dibuka.
  - *WebSocket*: hanya server event lokal `ws://127.0.0.1:8080/live`; tidak perlu izin overlay dan tidak ada popup.
  - *Keduanya*: overlay dan server WebSocket aktif bersamaan (perilaku sebelumnya, tetap menjadi bawaan).
- Pilihan mode disimpan di preferensi aplikasi dan dikunci selama service berjalan; hentikan dulu untuk mengganti mode.
- Kartu **Server event** menampilkan "Nonaktif — mode Overlay saja" saat server memang tidak dijalankan oleh mode terpilih.
- Subjudul izin overlay menjelaskan bahwa izin tidak wajib untuk mode WebSocket saja.
- **Halaman scene**: satu file HTML milik user disajikan server di
  `http://127.0.0.1:<port>/scene`, jadi aplikasi web/game buatan sendiri bisa
  dibuka langsung dari HP yang sama dan mendengarkan event lewat `/live`.
  - Kartu **Halaman scene** di layar utama: **Pilih HTML** (file picker,
    disalin ke penyimpanan internal app, maks 5 MB), nama file tampil di kartu,
    **Buka halaman scene** (membuka `/scene/` di WebView internal), **Hapus file scene**.
  - **Aset pendamping**: **Tambah aset** (pilih beberapa file CSS/JS/gambar/suara
    sekaligus) dan **Impor folder** (subfolder dipertahankan, `index.html` di
    akar folder diabaikan) — disimpan di penyimpanan internal app dengan nama
    aslinya, maks 5 MB per file, tanpa izin storage. Tombol **Hapus semua aset**
    mengosongkan aset saja; kartu menampilkan jumlah asetnya.
  - `/scene` → 404 dengan pesan "Belum ada halaman scene…" selama belum ada
    file; `SceneStore.kt` menyimpan/menghapus HTML dan asetnya.
  - `/scene/<path-relatif>` menyajikan aset (subfolder ikut), `Content-Type`
    per ekstensi; HTML/CSS/JS/JSON `no-store`, aset lain `max-age=300`.
    Path traversal (`../`, `%2e%2e`, absolut) → **403**; berkas tak ada → **404**.
  - `/scene` (tanpa slash penutup) → **301** ke `/scene/` agar `href`/`src`
    relatif di-resolution ke folder scene, bukan ke akar server.

### Diubah
- **Setelan posisi overlay** di layar Alert pack kini berupa pratinjau layar
  mini interaktif (seret & cubit) menggantikan pilihan Atas / Tengah / Bawah
  dan dua slider jarak tepi. Label *Posisi popup* + nilai skala di kanan atas
  kartu "Posisi & ukuran".
- Nama aplikasi tampil sebagai **LinkTok** (sebelumnya `linktok`) di launcher, notifikasi, dan halaman tes event. Package `com.ferdifir.linktok` tidak berubah.
- `OverlayService` sekarang menyalakan overlay dan/atau server event sesuai mode, bukan selalu keduanya.
- **Laman utama dirapikan** menjadi satu pekerjaan utama dengan satu tombol aksi
  menempel di bawah layar (*Mulai overlay* / *Mulai server* / *Mulai overlay +
  server*, berubah menjadi **Hentikan** saat berjalan).
  - Tombol **Tes** dihapus dari laman utama (pratinjau popup tetap ada di layar
    Alert pack).
  - Ikon pengaturan ganda di header dihapus; **Alert pack & posisi** cukup satu
    baris kartu.
  - **Server event** dan **Halaman scene** dilipat di bawah kartu **Server &
    halaman scene** (subjudulnya menampilkan status server).
  - Di dalam Halaman scene, aksi aset dilipat di bawah **Kelola aset**, dan aksi
    hapus (**Hapus semua aset**, **Hapus halaman scene**) meminta konfirmasi.
  - Saat service berjalan, Sumber live dan Mode dikunci/diredupkan; tombol
    utama berubah menjadi **Hentikan**.
  - Baris izin memakai label status **Aktif / Izinkan / Opsional**.
  - Label grup tidak lagi kapital berjarak lebar; kontras teks dan tombol utama
    diperbaiki agar lolos WCAG AA.
