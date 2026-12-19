# LinkTok (Android)

Aplikasi Android (`com.ferdifir.linktok`) yang menampilkan **overlay reaktif
dari event TikTok Live di atas aplikasi/game lain**. Host membuka game seperti
biasa, overlay standby, dan tiap follow/gift/like memunculkan popup + bunyi +
TTS. TikTok sendiri yang men-*screen share* layar, jadi aplikasi ini **tidak**
menangkap layar dan **tidak** meng-encode stream.

Posisi, ukuran, dan template tiap jenis alert diatur di layar **Alert pack &
posisi** (pratinjau mini yang bisa diseret/dicubit, kartu Suara & Jenis event,
dengan bilah Simpan + Pratinjau yang selalu terlihat).

```
APK
├─ engine/            Go: sumber event + "otak" (dibungkus jadi engine.aar)
└─ app/               Kotlin: OverlayService + AlertQueue + layar pengaturan
```

## Status

| Bagian | Status |
|---|---|
| Overlay window di atas app/game lain | ✅ jalan (diuji di TECNO POVA Neo 3, Android 14) |
| Foreground service + notifikasi | ✅ jalan |
| Antrean alert (satu per satu) | ✅ jalan |
| TTS + bunyi alert | ✅ jalan (TTS bahasa Indonesia bila tersedia) |
| Go core → Kotlin (gomobile) | ✅ jalan |
| Sumber **simulasi** (event palsu) | ✅ jalan |
| Sumber **TikTok asli** | ✅ jalan (diuji di live sungguhan, event join/comment/gift masuk) |
| Alert pack (template per event, on/off, ikon, judul) | ✅ jalan |
| Posisi overlay (pratinjau mini: seret & cubit popup, disimpan sebagai % layar) | ✅ jalan |
| Ukuran overlay (skala lewat cubit atau slider, lebar maksimum, durasi) | ✅ jalan |
| Ambang like (berapa like baru di-notice) | ✅ jalan |
| Tipe event room (jumlah penonton) | ✅ bisa diaktifkan di Alert pack |
| Server event lokal (`ws://127.0.0.1:8080/live`) | ✅ jalan (satu perangkat, tanpa LAN) |
| Mode Overlay / WebSocket / Keduanya | ✅ jalan |
| Halaman scene (HTML milik user di `/scene`) | ✅ jalan |
| Buka scene di WebView internal (tambahan; browser tetap ada) | ✅ jalan (diuji TECNO LH6n, Android 14, WebView 159; WS + bridge TTS memanggil engine native; audible & capture TikTok belum diuji) |
| Editor scene bawaan (Sora Editor + Monarch) | ✅ jalan |

## Build

Prasyarat: JDK 17+, Go 1.24+, Android SDK + NDK, dan `gomobile`.

```bash
go install golang.org/x/mobile/cmd/gomobile@latest
go install golang.org/x/mobile/cmd/gobind@latest
export ANDROID_HOME=$HOME/Android/Sdk

./scripts/build-engine.sh        # Go -> app/libs/engine.aar
./gradlew assembleDebug          # APK
./scripts/install.sh             # build + adb install + buka
```

Versi yang dipakai: Gradle 9.1.0, AGP 9.0.1, Kotlin 2.3.20, compileSdk 36,
minSdk 26.

## Menjalankan di HP

1. Buka app. Layar utama menampilkan status di atas, kartu **Sumber live**,
   kartu **Izin**, dan satu tombol aksi utama yang menempel di bawah layar.
2. Isi **username TikTok yang live** di kartu Sumber live (boleh dengan `@`
   atau tempel URL profilnya), atau nyalakan **Mode simulasi** untuk uji tanpa
   TikTok.
   - **Mode** ada di kartu Sumber live: *Overlay* (popup saja, tanpa server
     WebSocket), *WebSocket* (server event lokal saja, tanpa izin overlay),
     atau *Keduanya* (bawaan). Pilihan disimpan dan dikunci selama service
     berjalan. Teks tombol utama mengikuti mode (*Mulai overlay* / *Mulai
     server* / *Mulai overlay + server*).
3. Kartu **Izin** berisi tiga baris: **Tampil di atas aplikasi lain** (wajib
   untuk mode Overlay/Keduanya), **Notifikasi**, dan **Bebas dari baterai**.
   Baris yang sudah aktif bertanda *Aktif*; yang belum bertanda *Izinkan* dan
   bisa langsung diketuk.
4. Opsional: isi **API key EulerStream** sekali, tersimpan otomatis.
5. Tekan tombol utama di bawah layar, lalu buka game/aplikasi lain. Saat
   service jalan, tombol yang sama berubah menjadi **Hentikan**.
6. **Alert pack & posisi** membuka layar pengaturan popup. **Server & halaman
   scene** dilipat: ketuk untuk melihat alamat WebSocket, tombol salin/buka
   halaman tes, dan pengelola file scene. Tombol **Editor scene** di kartu
   *Halaman scene* membuka editor kode bawaan untuk menyunting HTML utama
   (dengan nama aslinya) dan file pendampingnya.

> Di HP Xiaomi/Oppo/Vivo/Realme: aktifkan **autostart** dan **kunci aplikasi** di
> daftar recent. Tanpa itu Android sering mematikan service.

## Arsitektur

```
engine/ (Go)                       app/ (Kotlin)
─────────────                      ─────────────
simSource  ─┐                      MainActivity  (izin + start/stop)
tiktokSource┘→ Engine              OverlayService (foreground)
                 │  OnEvent(JSON)      ├─ WindowManager: TYPE_APPLICATION_OVERLAY
                 └──────────────────►  ├─ AlertQueue (satu alert sekaligus)
                                       ├─ TTS + ToneGenerator
                                       └─ LiveBus → MainActivity (status)
```

- **Go = otak.** Semua logika event di `engine/`. Kotlin hanya menggambar.
- **JSON sebagai kontrak** (gomobile hanya mendukung tipe terbatas):
  `{"type":"follow","username":"@budi"}`.
- **AlertQueue** mencegah popup tabrakan — pola sama dengan antrean alert
  OBS/StreamElements.
- **AlertPack** memetakan event → template (ikon/judul/on-off) sesuai setelan
  user. Semua template ada di `OverlayConfig` (SharedPreferences
  `overlay_config`), jadi bisa diubah tanpa rekompilasi.
- **Posisi & ukuran.** Window overlay selalu `MATCH_PARENT` (syarat agar bisa
  digambar sama sekali); popup diletakkan dengan `leftMargin`/`topMargin`
  terhadap titik tengah persen layar (`posX`/`posY` di `OverlayConfig`),
  dijepit agar tidak keluar layar, dan ikut menyesuaikan saat layar diputar
  (listener `onLayoutChange`). Ukuran popup `wrap_content` dibatasi
  `MaxWidthLinearLayout`, teks & padding dikali `scale` lewat
  `styleAlertView` (`AlertStyle.kt`) — dipakai bersama oleh overlay asli dan
  pratinjau supaya hasil pratinjau sama dengan yang tampil di layar.
- **Pratinjau interaktif** (`OverlayPreviewView`): layar mini mengikuti
  orientasi perangkat, popup bisa diseret satu jari dan dicubit dua jari
  (`ScaleGestureDetector`, snap 0,05×, rentang 0.5–2.0×). Posisi disimpan
  sebagai persen layar, jadi tetap pas di portrait maupun landscape.
- Window overlay dibuat `MATCH_PARENT` + `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE`
  supaya tidak mengganggu sentuhan game. (Jangan `WRAP_CONTENT` — frame-nya
  akan 0x0 dan overlay tak pernah kelihatan.)

### Peta file

```
engine/
├─ engine.go       Engine: New/SetListener/Connect/Disconnect/SubmitAction
├─ event.go        struct Event + konstanta tipe (follow/gift/like/comment/status)
├─ source.go       antarmuka source + pemilih sim vs tiktok
├─ sim.go          pemancar event palsu
├─ tiktok.go       sumber TikTok asli (gotiktoklive + signer EulerStream)
├─ engine_test.go  tes: simulasi memancarkan event, disconnect berhenti
└─ tiktok_test.go  tes: terjemahan event TikTok, username, pesan error
app/src/main/java/com/ferdifir/linktok/
├─ MainActivity.kt        izin, form, start/stop, tampilan status
├─ OverlayService.kt      foreground service + window overlay + TTS
├─ AlertPackActivity.kt   layar pengaturan: posisi, ukuran, template, ambang like
├─ OverlayConfig.kt       setelan tersimpan + default alert pack
├─ AlertPack.kt           event → Alert (template, ambang like)
├─ AlertQueue.kt          antrean alert
├─ MaxWidthLinearLayout.kt  batas lebar popup (wrap_content)
├─ OverlayPreviewView.kt  layar mini: seret & cubit popup (pratinjau posisi)
├─ AlertStyle.kt          ukuran teks & padding popup (dipakai overlay + pratinjau)
├─ GoEngine.kt            pembungkus engine.aar
├─ LiveEvent.kt           model + parser JSON
├─ LiveBus.kt             bus event in-process
├─ EventServer.kt         server HTTP + WebSocket lokal (127.0.0.1): / , /scene , /live
├─ SceneStore.kt          simpan HTML utama + aset scene (baca/tulis teks, impor, rename, set main)
├─ SceneEditorSupport.kt  inisialisasi tema & grammar Sora/Monarch untuk editor
├─ SceneEditorActivity.kt editor kode scene: tab file, autosave, impor, kelola file
├─ SceneWebViewActivity.kt viewer scene in-app (WebView full-bleed + shim TTS native)
└─ Alert.kt               model satu popup
app/src/main/assets/
├─ test.html              halaman tes server event (dibuka di browser HP)
├─ textmate/ayu-dark.json tema Monarch gelap untuk editor
└─ licenses/              teks lisensi LGPL-2.1 (Sora) & Apache-2.0 (Monarch)
```

## Server event (aplikasi lain di HP yang sama)

Selama overlay berjalan, `LinkTok` membuka WebSocket lokal untuk aplikasi
web/game lain **di HP yang sama** — mis. gift memicu spawn monster, like
menambah nyawa. Sengaja **hanya `127.0.0.1`** (tanpa IP LAN/Wi-Fi/tethering).
Server ikut hidup di mode **WebSocket** dan **Keduanya**; di mode **Overlay**
server sengaja mati dan port tidak dibuka. Mode **WebSocket** tidak memerlukan
izin overlay.

- WebSocket: `ws://127.0.0.1:8080/live` (port dicoba 8080–8089; kalau bentrok
  pindah ke nomor berikutnya — alamat yang dipakai tampil di kartu **Server
  event** di layar utama).
- Halaman tes: `http://127.0.0.1:8080/` (tombol **Buka halaman tes**; tombol
  **Salin** menyalin URL WebSocket). Halaman tes punya tombol event palsu dan
  log JSON real-time.
- Kontrak event (sama dengan event overlay):

```json
{"type":"follow","username":"@budi","ts":1797337187288}
{"type":"gift","username":"@budi","giftName":"Rose","count":1,"coins":1,"ts":...}
{"type":"like","username":"@ani","count":5,"ts":...}
{"type":"share","username":"@ani","ts":...}
{"type":"join","username":"@dewi","ts":...}
{"type":"comment","username":"@e","message":"keren","ts":...}
{"type":"room","count":120,"ts":...}
{"type":"status","state":"connected","message":"..."}
```

- **Halaman scene.** Satu file HTML milik user bisa disajikan server di `/scene/`
  (mis. game/web buatan sendiri yang mendengarkan event). Pilih file lewat
  **Halaman scene → Pilih HTML** di layar utama; file disalin ke penyimpanan
  internal app (maks 5 MB, tanpa izin storage), namanya tampil di kartu.
  **Buka halaman scene** membuka `http://127.0.0.1:<port>/scene/` di browser,
  **Hapus file scene** mengembalikannya ke keadaan kosong (`/scene/` → 404).
  - **Aset pendamping.** Tambahkan CSS, JS, gambar, suara, dll. lewat
    **Tambah aset** (pilih beberapa file sekaligus) atau **Impor folder**
    (subfolder ikut terbawa, `index.html` di akar folder diabaikan).
    Berkas disimpan di folder internal yang sama dengan nama aslinya, lalu
    disajikan di `http://127.0.0.1:<port>/scene/<path-relatif>` — jadi
    `<link href="style.css">`, `<script src="app.js">`, `<img src="assets/sprite.png">`
    di HTML cukup ditulis relatif seperti biasa.
  - `Content-Type` disesuaikan ekstensi; HTML/CSS/JS/JSON dikirim `no-store`
    (edit langsung terlihat), aset lain `max-age=300`. Path yang keluar folder
    (`../`, `%2e%2e`, path absolut) dijawab **403**, berkas tak ada **404**.
  - **Hapus semua aset** menghapus aset pendamping tanpa menyentuh HTML;
    memilih HTML baru bernama `index.html` juga mengosongkan aset lama.
  - **Editor scene** (tombol di kartu *Halaman scene*). Menyunting semua file
    di folder scene langsung dari `LinkTok`; fitur kartu *Halaman scene* di
    atas tetap berfungsi seperti biasa.
    - File HTML utama disimpan fisik sebagai `index.html`, tetapi nama asli
      dari chatbot (mis. `gemini-code-….html`) dipertahankan sebagai nama
      tampilan di kartu, tab, dan header editor. Mengganti nama file utama
      hanya mengubah nama tampilan; file pendamping memakai nama/path aslinya.
    - **Buat file baru** (boleh bersubfolder, mis. `css/style.css`), **impor
      file dari HP**, **ganti nama**, **jadikan halaman utama** (khusus
      `.html`/`.htm` selain `index.html`: isinya dipindah ke `index.html`,
      nama aslinya disimpan, file sumber dihapus), dan **hapus file**
      (`index.html` dilindungi).
    - Menyimpan otomatis saat pindah file atau saat activity berhenti, plus
      tombol **Simpan**. File biner, UTF-8 tidak valid, atau > 5 MB ditolak.
    - Pewarnaan sintaks memakai **Sora Editor 0.24.6** +
      `language-monarch` + `monarch-language-pack` (HTML, CSS, JavaScript,
      TypeScript, XML, Markdown, SCSS; `.json` tampil sebagai teks biasa)
      dengan tema gelap `ayu-dark`. Library dipakai tanpa modifikasi; teks
      lisensi ada di menu **Lisensi editor**.
    - Menu **Buka halaman scene** menyimpan suntingan lalu membuka
      `http://127.0.0.1:<port>/scene/` (butuh server aktif dan HTML utama).
    - Menu **Buka di WebView** menyimpan suntingan lalu membuka halaman yang
      sama di viewer internal.
  - **Buka di WebView** (tambahan, bukan pengganti browser). Tombol di kartu
    *Halaman scene* (dan menu editor) membuka `http://127.0.0.1:<port>/scene/`
    di `SceneWebViewActivity`:
    - Full-bleed portrait/immersive (status & navigation bar disembunyikan,
      menggambar sampai area cutout, layar tetap menyala), jadi cocok untuk
      screen share TikTok “Entire screen”. Tombol **Fullscreen** halaman
      ditangani lewat `WebChromeClient.onShowCustomView`/`onHideCustomView`.
    - `javaScriptEnabled` + `domStorageEnabled` aktif; navigasi dibatasi hanya
      ke `127.0.0.1`/`localhost` pada port server LinkTok. JavaScript dan DOM
      storage tetap wajib diaktifkan karena default WebView mati.
    - `network_security_config.xml` hanya mengizinkan cleartext ke loopback
      (`127.0.0.1`, `localhost`) untuk HTTP/WS server lokal; host lain tetap
      wajib HTTPS.
    - `speechSynthesis` tidak tersedia di Android WebView, jadi
      `SceneWebViewActivity` menyuntikkan shim `speechSynthesis` /
      `SpeechSynthesisUtterance` sebelum skrip halaman (`androidx.webkit`
      `addDocumentStartJavaScript`, fallback `onPageStarted`) yang memanggil
      JS bridge `LinkTokTts` ke `TextToSpeech` native (bahasa id-ID, rate/pitch,
      `AudioAttributes` `USAGE_MEDIA`/`CONTENT_TYPE_SPEECH`, antrean maks 8).
    - Remote debugging WebView (`webview_devtools_remote_<pid>`) hanya aktif
      di build yang `debuggable`; build rilis tidak membukanya.
    - Tidak mengubah alur browser: tombol **Buka halaman scene** tetap membuka
      Chrome/`ACTION_VIEW` seperti sebelumnya.
  - `/scene` tanpa slash di-redirect **301** ke `/scene/` supaya path relatif
    di-resolve ke folder scene, bukan ke akar server (RFC 3986 §5.2).
- Klien boleh mengirim `{"action":"test","type":"follow"}` untuk memancing
  event palsu (`gift`, `like`, `share`, `join`, `comment`, `room` juga
  didukung). Khusus `comment`, tambahkan `"message":"teks bebas"` untuk menguji
  aturan komentar; tanpa `message`, halaman tes memakai contoh bawaan.

## Sumber TikTok asli

`engine/tiktok.go` memakai `github.com/steampoweredtaco/gotiktoklive`. Alurnya:

1. username → `room_id` (`tiktok.com/api-live/user/room`)
2. ambil info room + status live
3. minta URL WebSocket dari signer (`https://tiktok.eulerstream.com`)
4. buka WebSocket, decode protobuf Webcast → event bertipe

### API key EulerStream

Kolom **API key** di layar pengaturan (tersimpan otomatis, tidak perlu diketik
ulang). Tanpa key, sambungan tetap jalan memakai kuota anonim — key hanya
menaikkan kuota signing sehingga lebih jarang diblokir TikTok.

Signer bisa diganti lewat env `LIVE_OVERLAY_SIGNER_URL` (harus kompatibel dengan
API signing EulerStream).

### Pemetaan event

| Event TikTok | Event overlay | Bawaan | Bisa dinyalakan? |
|---|---|---|---|
| Follow | `follow` | ✅ popup + TTS | ✅ |
| Gift | `gift` | ⛔ mati bawaan — gift ramai di live besar (combo dihitung sekali saat selesai) | ✅ |
| Like | `like` | ✅ popup setelah ambang like (bawaan 10) | ✅ |
| Komentar | `comment` | ⛔ mati bawaan — hanya yang cocok aturan | ✅ |
| Share | `share` | ✅ popup singkat | ✅ |
| Join | `join` | ⛔ terlalu ramai saat live rame | ✅ |
| Jumlah penonton | `room` | ⛔ | ✅ |

**Filter komentar.** Komentar hanya menjadi popup kalau saklar *Komentar* aktif
dan teksnya cocok dengan aturan di Alert pack. Aturannya satu mode cocok —
*Mengandung*, *Persis*, *Diawali*, atau *Regex* — plus daftar pola satu per
baris; semua mode tidak peka huruf besar/kecil. Daftar kosong berarti semua
komentar lolos. Aturan bekerja pada teks mentah, jadi komentar biasa
(`keren banget`) maupun berformat (mis. teks berkutip) bisa diatur dengan cara
yang sama. Event `comment` tetap dikirim ke WebSocket walaupun tidak lolos
filter popup.

**Ambang like.** TikTok mengirim like per gelombang kecil (1–5 like). Popup like
baru muncul setelah like terkumpul sebanyak *Popup like setelah: N like* (diatur
di Alert pack). Judul popupnya = total like yang terkumpul (mis. `3 like`).

Event riwayat (dikirim TikTok saat baru menyambung) dibuang supaya overlay tidak
meledak di detik pertama.

### Alert pack & posisi overlay

Tombol **Alert pack & posisi** di layar utama membuka layar pengaturan yang
dikelompokkan per kartu: Posisi & ukuran, Suara, lalu Jenis event.

Posisi dan ukuran popup diatur langsung di **pratinjau layar mini**: seret
popup satu jari untuk memindahkannya, cubit dua jari untuk mengubah skalanya
(material slider `Lebar maksimum` dan `Berapa lama muncul` tetap tersedia di
bawahnya). Posisi disimpan sebagai **persen lebar/tinggi layar** (titik tengah
popup), jadi tetap pas saat portrait maupun landscape.

| Setelan | Keterangan |
|---|---|
| Posisi popup | Diseret di pratinjau layar mini → tersimpan sebagai % layar |
| Skala popup | Dicubit di pratinjau, `0.5×..2.0×` (snap 0,05×) — mengalikan ukuran teks & padding |
| Lebar maksimum | `120..360dp` (dibatasi juga 85% lebar layar) |
| Berapa lama muncul | `1000..8000ms` |
| Nada alert | Mati / Beep / Alert / Like |
| TTS | on/off — "Bacakan dengan suara" |
| Template per event | switch + ikon + judul (follow, gift, like, share, join, room) |
| Ambang like | `1..100` |

Pratinjau juga menampilkan label **Titik tengah: N% lebar, N% tinggi layar**
dan skala aktif. Setelan posisi lama (`anchor` + `margin`) dimigrasikan
otomatis saat pertama kali dibaca, jadi pengguna lama tidak kehilangan
setelannya.

Setiap slider menampilkan nilainya di kanan label. Bilah bawah selalu terlihat:
**Simpan** (aksi utama), **Pratinjau** (menyimpan lalu menampilkan satu popup
contoh), dan ikon putar-ulang di kanan atas header untuk kembali ke default
(belum tersimpan sampai **Simpan** ditekan). Semua langsung berlaku; kalau
overlay sedang jalan, service membaca ulang via `ACTION_RELOAD`.

### Catatan teknis

- **Izin `INTERNET` wajib.** Sebelum ditambahkan, semua koneksi gagal dengan
  `dial tcp: lookup www.tiktok.com: no such host`.
- **Client name `ttlive-python`** — sama dengan linkteks. Signer EulerStream
  mengukur kuota per client; nama yang tidak dikenal (`gotiktok_live`) mendapat
  jatah anonim kecil sehingga TikTok cepat memblokir.
- **Pre-check sebelum menyambung.** `is_live` dicek dulu (murah, tanpa kuota
  signing). Kalau akun belum live, WebSocket **tidak** dibuka sama sekali —
  inilah yang mencegah TikTok melihat koneksi bot ke room yang tidak siaran.
- **HTTP 200 pada upgrade WebSocket adalah hal biasa.** TikTok sering menolak
  percobaan pertama lalu berhasil di berikutnya. Engine mencoba ulang cepat
  (3 detik, 5 kali) lalu melambat ke 30 detik. Versi pertama menyerah di
  percobaan pertama — itu penyebab live berhenti beberapa detik setelah mulai.
- Error dari library diterjemahkan ke pesan yang berguna ("Akun ini sedang tidak
  LIVE…", "Username tidak ditemukan…", "Kuota signing habis…"). Pesan aslinya
  dicatat ke logcat dengan tag `GoLog`.

## Catatan

- **Signing TikTok** adalah bagian tersulit; library Go menitip ke layanan
  signing (kuota). Alternatif mandiri: embed JS runtime murni-Go (`goja`) +
  skrip signer.
- Protokol TikTok bersifat reverse-engineered — bisa rusak bila TikTok berubah.
- Overlay akan ikut ter-capture oleh screen share TikTok karena MediaProjection
  menangkap komposisi layar. **Belum diverifikasi** di sesi live sungguhan —
  tolong uji dengan akun tes sebelum live beneran.
- Belum ada: alert-pack eksternal (JSON/impor), ticker komentar, top-gifter,
  deteksi game via `UsageStatsManager`.

## Lisensi pihak ketiga

- **Sora Editor** (`io.github.rosemoe:editor`, `io.github.rosemoe:language-monarch`)
  — GNU Lesser General Public License v2.1, tanpa modifikasi. Sumber:
  <https://github.com/Rosemoe/sora-editor>.
- **Monarch / monarch-language-pack** (`io.github.dingyi222666.monarch:*`) —
  Apache License 2.0. Sumber: <https://github.com/dingyi222666/monarch-kt>.
- Teks lengkap lisensi dibundel di `app/src/main/assets/licenses/` dan bisa
  dibaca dari menu **Lisensi editor** di dalam aplikasi.
