# LinkTok (Android)

Aplikasi Android (`com.ferdifir.linktok`) yang menampilkan **overlay reaktif
dari event TikTok Live di atas aplikasi/game lain**. Host membuka game seperti
biasa, overlay standby, dan tiap follow/gift/like memunculkan popup + bunyi +
TTS. TikTok sendiri yang men-*screen share* layar, jadi aplikasi ini **tidak**
menangkap layar dan **tidak** meng-encode stream.

Posisi, ukuran, dan template tiap jenis alert diatur di layar **Alert pack &
posisi** (pratinjau mini yang bisa diseret/dicubit, kartu Suara & Jenis event,
dengan bilah Simpan + Pratinjau yang selalu terlihat).

Repo ini berisi **source Android (Kotlin)** saja. Library inti native
(`app/libs/engine.aar`) adalah artefak internal yang tidak dipublikasikan dan
harus disediakan terpisah sebelum build.

## Status

| Bagian | Status |
|---|---|
| Overlay window di atas app/game lain | ✅ jalan |
| Foreground service + notifikasi | ✅ jalan |
| Antrean alert (satu per satu) | ✅ jalan |
| TTS + bunyi alert | ✅ jalan |
| Event live + mode simulasi | ✅ jalan |
| Alert pack (template per event, on/off, ikon, judul) | ✅ jalan |
| Posisi & ukuran overlay (pratinjau mini interaktif) | ✅ jalan |
| Server event lokal (`ws://127.0.0.1:8080/live`) | ✅ jalan |
| Mode Overlay / WebSocket / Keduanya | ✅ jalan |
| Halaman scene (HTML milik user di `/scene`) | ✅ jalan |
| Viewer scene internal (WebView full-bleed + bridge TTS) | ✅ jalan |
| Editor scene bawaan (Sora Editor + Monarch) | ✅ jalan |
| Kuota live gratis & aktivasi akses | ✅ jalan |

## Build

Prasyarat: JDK 17+, Android SDK, dan library internal
`app/libs/engine.aar` (tidak disertakan di repo ini).

```bash
# Letakkan library internal terlebih dahulu:
#   app/libs/engine.aar

./gradlew assembleDebug          # APK debug
./scripts/install.sh             # build debug + adb install + buka
./gradlew assembleRelease        # APK release dengan R8 + resource shrink
```

Build release memakai `app/proguard-rules.pro`; simpan
`app/build/outputs/mapping/release/mapping.txt` untuk membaca stack trace
versi rilis.

Untuk build rilis, salin `keystore.properties.example` menjadi
`keystore.properties` (sudah di-.gitignore), isi path keystore, password,
dan alias, lalu jalankan `./gradlew assembleRelease`. Tanpa file itu build
release tetap jalan tetapi memakai debug signing.

Versi yang dipakai: Gradle 9.1.0, AGP 9.0.1, Kotlin 2.3.20, compileSdk 36,
minSdk 26.

## Menjalankan di HP

1. Buka app. Layar utama menampilkan status di atas, kartu **Sumber live**,
   kartu **Izin**, dan satu tombol aksi utama yang menempel di bawah layar.
2. Isi **username TikTok yang live** di kartu Sumber live (boleh dengan `@`
   atau tempel URL profilnya), atau nyalakan **Mode simulasi** untuk uji tanpa
   live.
   - **Mode** ada di kartu Sumber live: *Overlay* (popup saja, tanpa server
     WebSocket), *WebSocket* (server event lokal saja, tanpa izin overlay),
     atau *Keduanya* (bawaan). Pilihan disimpan dan dikunci selama service
     berjalan.
3. Kartu **Izin** berisi lima baris: **Tampil di atas aplikasi lain** (wajib
   untuk mode Overlay/Keduanya), **Notifikasi**, **Bebas dari baterai**, serta
   **Kamera** dan **Mikrofon** (opsional, untuk halaman scene yang memakai
   `getUserMedia`). Baris yang sudah aktif bertanda *Aktif*; yang belum
   bertanda *Izinkan* dan bisa langsung diketuk.
4. Opsional: isi API key sumber event bila diperlukan.
5. Tekan tombol utama di bawah layar, lalu buka game/aplikasi lain. Saat
   service jalan, tombol yang sama berubah menjadi **Hentikan**.
6. **Alert pack & posisi** membuka layar pengaturan popup. **Server & halaman
   scene** dilipat: ketuk untuk melihat alamat WebSocket, tombol salin/buka
   halaman tes, dan pengelola file scene. Tombol **Editor scene** di kartu
   *Halaman scene* membuka editor kode bawaan untuk menyunting HTML utama dan
   file pendampingnya.

> Di HP Xiaomi/Oppo/Vivo/Realme: aktifkan **autostart** dan **kunci aplikasi** di
> daftar recent. Tanpa itu Android sering mematikan service.

## Arsitektur

```
app/ (Kotlin)
├─ MainActivity           izin, form, start/stop, status
├─ OverlayService         foreground service + window overlay + TTS
├─ GoEngine               pembungkus app/libs/engine.aar
├─ AlertPackActivity      pengaturan posisi, ukuran, template, ambang like
├─ OverlayConfig          setelan tersimpan + default alert pack
├─ AlertPack              event → Alert (template, ambang like)
├─ AlertQueue             antrean alert
├─ OverlayPreviewView     layar mini: seret & cubit popup
├─ EventServer            server HTTP + WebSocket lokal (127.0.0.1)
├─ SceneStore             simpan HTML utama + aset scene
├─ SceneEditorActivity    editor kode scene
└─ SceneWebViewActivity   viewer scene in-app (WebView + shim TTS)
```

- Event dari library internal masuk ke Kotlin sebagai JSON:
  `{"type":"follow","username":"@budi"}` (tipe lain: `gift`, `like`,
  `comment`, `share`, `join`, `room`, `status`).
- **AlertQueue** mencegah popup tabrakan.
- **AlertPack** memetakan event → template (ikon/judul/on-off) sesuai setelan
  user; template ada di `OverlayConfig` (SharedPreferences `overlay_config`).
- **Posisi & ukuran.** Window overlay selalu `MATCH_PARENT` agar bisa
  digambar; popup diletakkan dengan `leftMargin`/`topMargin` terhadap titik
  tengah persen layar (`posX`/`posY`), dijepit agar tidak keluar layar, dan
  ikut menyesuaikan saat layar diputar.
- **Pratinjau interaktif** (`OverlayPreviewView`): popup bisa diseret satu
  jari dan dicubit dua jari (skala 0,5–2,0× dengan snap 0,05×). Posisi
  disimpan sebagai persen layar.

### Peta file Android

```
app/src/main/java/com/ferdifir/linktok/
├─ MainActivity.kt        izin, form, start/stop, tampilan status
├─ OverlayService.kt      foreground service + window overlay + TTS
├─ AlertPackActivity.kt   pengaturan posisi, ukuran, template, ambang like
├─ OverlayConfig.kt       setelan tersimpan + default alert pack
├─ AlertPack.kt           event → Alert (template, ambang like)
├─ AlertQueue.kt          antrean alert
├─ MaxWidthLinearLayout.kt batas lebar popup
├─ OverlayPreviewView.kt  layar mini: seret & cubit popup
├─ AlertStyle.kt          ukuran teks & padding popup
├─ GoEngine.kt            pembungkus library internal
├─ LiveEvent.kt           model + parser JSON
├─ LiveBus.kt             bus event in-process
├─ EventServer.kt         server HTTP + WebSocket lokal (127.0.0.1)
├─ SceneStore.kt          simpan HTML utama + aset scene
├─ SceneEditorSupport.kt  tema & grammar editor
├─ SceneEditorActivity.kt editor kode scene
├─ SceneWebViewActivity.kt viewer scene in-app
├─ LiveQuota.kt           cek kuota live
├─ PaymentActivity.kt     layar aktivasi akses
└─ PaymentClient.kt       klien aktivasi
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
- Halaman tes: `http://127.0.0.1:8080/` (tombol **Buka halaman tes**).
- Kontrak event:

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

- **Halaman scene.** Satu file HTML milik user disajikan server di `/scene/`
  (mis. game/web buatan sendiri yang mendengarkan event). Pilih file lewat
  **Halaman scene → Pilih HTML** di layar utama; file disalin ke penyimpanan
  internal app (maks 5 MB, tanpa izin storage).
  - **Aset pendamping** (CSS, JS, gambar, suara) ditambahkan lewat **Tambah
    aset** atau **Impor folder**, disimpan di folder internal yang sama dan
    disajikan di `http://127.0.0.1:<port>/scene/<path-relatif>`.
  - `Content-Type` disesuaikan ekstensi; HTML/CSS/JS/JSON dikirim `no-store`,
    aset lain `max-age=300`. Path traversal dijawab **403**, berkas tak ada
    **404**.
  - **Editor scene** menyunting semua file scene dari `LinkTok`: buat file
    baru (boleh bersubfolder), impor dari HP, ganti nama, jadikan halaman
    utama, hapus file, simpan otomatis.
  - **Viewer WebView** (`SceneWebViewActivity`) full-bleed portrait/immersive,
    `javaScriptEnabled` + `domStorageEnabled`, navigasi dibatasi ke loopback
    server LinkTok. `speechSynthesis` disediakan lewat shim yang memanggil
    `TextToSpeech` native melalui bridge JS `LinkTokTts`.
  - Halaman scene boleh memakai kamera/mikrofon lewat `getUserMedia`; izin
    runtime diminta hanya dari origin loopback server LinkTok.
- `/scene` tanpa slash di-redirect **301** ke `/scene/` supaya path relatif
  di-resolve ke folder scene.

## Kuota live gratis & aktivasi

- Live non-simulasi dihitung hanya saat sumber event berstatus terhubung.
  Mode simulasi tidak dihitung.
- Batas gratis 2 jam per perangkat; kuota dicek saat menekan tombol mulai.
- Saat kuota habis, aplikasi menawarkan aktivasi akses 30 hari melalui
  halaman checkout resmi. Detail layanan backend tidak termasuk repo ini.

## Catatan

- Protokol TikTok dapat berubah sewaktu-waktu.
- Overlay akan ikut ter-capture oleh screen share TikTok karena MediaProjection
  menangkap komposisi layar.
- Belum ada: alert-pack eksternal (JSON/impor), ticker komentar, top-gifter,
  deteksi game via `UsageStatsManager`.

## Lisensi pihak ketiga

- **Sora Editor** (`io.github.rosemoe:editor`, `io.github.rosemoe:language-monarch`)
  — GNU Lesser General Public License v2.1, tanpa modifikasi. Sumber:
  <https://github.com/Rosemoe/sora-editor>.
- **Monarch / monarch-language-pack** (`io.github.dingyi222666.monarch:*`) —
  Apache License 2.0. Sumber:
  <https://github.com/dingyi222666/monarch-kt>.
- Teks lengkap lisensi dibundel di `app/src/main/assets/licenses/` dan bisa
  dibaca dari menu **Lisensi editor** di dalam aplikasi.
