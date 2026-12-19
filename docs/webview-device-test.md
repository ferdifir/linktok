# Verifikasi WebView scene di perangkat — 2026-12-19

Perangkat: TECNO LH6n, Android 14 (`1006925368001415`).
Aplikasi: `com.ferdifir.linktok` build debug (`assembleDebug`), WebView
`com.google.android.webview` `159.0.8154.107`, scene M3 dari LinkTok `/scene/`
(`http://127.0.0.1:8080/scene/`).

## Hasil yang terverifikasi

- Tombol **Buka di WebView** di kartu *Halaman scene* membuka
  `SceneWebViewActivity`; scene M3 tampil full-bleed portrait/immersive.
- `localStorage` dan WebSocket `ws://127.0.0.1:8080/live` bekerja di dalam
  WebView (`LinkTok :8080 tersambung`).
- Event uji `like` dari server LinkTok diterima scene; agregat `Suka` naik
  18 → 23.
- Shim `speechSynthesis` / `SpeechSynthesisUtterance` terpasang sebelum skrip
  halaman; `getVoices()` mengembalikan voice `id-ID`. Bridge `LinkTokTts`
  memanggil Google TTS native (log `GoogleTTSServiceImpl` + `Synthesis request
  ... ind-IDN`), dan callback JS `start` → `end` diterima (±3,2 dtk untuk
  kalimat uji).
- Antarmuka Fullscreen halaman masuk lewat `onShowCustomView`
  (`document.fullscreenElement = stage`); tombol Back pertama keluar
  fullscreen, Back kedua kembali ke `MainActivity`.
- Socket debugging WebView (`webview_devtools_remote_<pid>`) hanya muncul di
  build `debuggable`.

Screenshot:
- `m3-phone-webview-scene.png` — scene M3 di `SceneWebViewActivity`.
- `m3-phone-webview-fullscreen.png` — setelah Fullscreen API aktif.

## Belum diverifikasi

- Kualitas/audibilitas suara TTS di speaker atau di dalam capture TikTok
  (baru log engine native + callback JS).
- Capture layar/audio TikTok LIVE **nyata** dengan WebView di foreground.
- Menu editor **Buka di WebView** (kode sudah terkompilasi; belum ditap
  terpisah di perangkat — tombol di layar utama yang diuji).
- Soak 1–4 jam dan perilaku freezer HiOS jangka panjang dengan
  `cached_apps_freezer=device_default`.
- Error overlay + **Muat ulang** saat server mati/port pindah di layar ini.
