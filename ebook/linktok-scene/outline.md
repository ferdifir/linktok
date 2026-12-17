# Outline Ebook: Bikin Aplikasi Live TikTok Interaktif dengan Chatbot AI Gratis

**Judul kerja:** Bikin Aplikasi Live TikTok Interaktif dengan Chatbot AI Gratis: Prompt, Rakit Kode, Uji, dan Sambungkan ke APK LinkTok

Fokus: membangun aplikasi scene HTML/JS memakai chatbot AI gratis (tanpa coding agent), lalu menyambungkannya ke APK LinkTok. Studi kasus: proyek Salty Spitoon.

---

1. **Bab 1: Cara Kerja & Persiapan 10 Menit (HP Only)**
* Konsep singkat: `LinkTok` menangkap event TikTok → kirim ke WebSocket lokal → layar HTML kamu bereaksi.
* Instal `LinkTok`, centang 3 izin wajib, pilih mode, nyalakan *Mode Simulasi*, lalu siapkan halaman HTML — bisa langsung pakai **Editor scene** bawaan `LinkTok` (termasuk untuk file hasil chatbot yang namanya bukan `index.html`), atau editor HP lain lalu salin lewat *Pilih HTML*; halaman disajikan lewat kartu *Halaman scene* di `LinkTok`.


2. **Bab 2: Meracik Ide dari 8 Sinyal Penonton**
* Tabel ringkas 8 event `LinkTok` (`comment`, `gift`, `like`, `follow`, `share`, `join`, `room`, `status`) dan cara mengubahnya jadi ide konten (contoh: Layar Kutipan & Suasana).
* Formula mengubah ide bebas menjadi *Spesifikasi 1 Paragraf*.


3. **Bab 3: Prompt Utama (Siap Copy-Paste)**
* Satu paket **Master Prompt** yang sudah berisi aturan kode modular, deteksi port `8080–8089`, *auto-reconnect*, dan kontrak JSON `LinkTok`.
* Cara minta AI membuat kode utuh per file tanpa terpotong.


4. **Bab 4: Rakit, Jalankan, dan Uji Simulasi di HP**
* Menyimpan kode AI lewat **Editor scene** bawaan `LinkTok` (buat file HTML/CSS/JS, tempel, simpan otomatis) atau lewat editor HP lalu memilihnya lewat kartu *Halaman scene* di `LinkTok` (beserta aset pendamping), termasuk file bernama selain `index.html`, dan membukanya di Chrome lewat `http://127.0.0.1:8080/scene/`.
* Menguji semua reaksi memakai fitur tes `LinkTok` sebelum pakai akun TikTok asli.


5. **Bab 5: Jurus Debugging & Anti-Error Bareng AI**
* Template prompt khusus saat layar blank, WebSocket putus, atau audio tidak bunyi di Chrome Android.
* Checklist singkat sebelum tekan *Go Live* (kunci layar tetap menyala, posisi *screen share*, cek kuota signing/API key).


6. **Bab 6: 4 Blueprint Ide Lain Tinggal Pakai**
* Kumpulan 4 *prompt* jadi untuk ide berbeda (Kuis Komentar, Voting/Tarik Tambang Layar, Leaderboard Like & Gift, dan Mini-Game Reaktif) yang bisa langsung dimodifikasi pembaca.


7. **Lampiran Singkat (1–2 Halaman):** Contekan JSON `LinkTok` & Template Prompt Reset Chat.
