# Bikin Aplikasi Live TikTok Interaktif dengan Chatbot AI Gratis

## Edisi revisi — rancang panggung, buat brief, rakit kode, dan uji di HP

---

## Tentang buku ini

Buku ini mengajarkan satu alur kerja yang bisa kamu ulangi untuk ide apa pun:

1. `LinkTok` menangkap event TikTok Live dari HP.
2. `LinkTok` mengirim event itu ke WebSocket lokal di HP yang sama.
3. Halaman HTML/JS yang kamu bangun bereaksi terhadap event tersebut.
4. `LinkTok` juga menyajikan halaman HTML/JS-mu di `/scene/`, jadi Chrome tinggal membukanya tanpa server tambahan.

Semua kode halaman dibuat dengan bantuan **chatbot AI gratis** — tanpa coding agent berbayar, tanpa laptop, tanpa backend. Kamu cukup memegang HP Android, mengetik prompt, menempel kode, lalu menguji hasilnya dengan mode simulasi `LinkTok`.

Buku ini memakai dua studi kasus dari naskah asal untuk melatih cara menerjemahkan event menjadi prompt: **Salty Spitoon**, panggung 3D pintu klub bawah laut tempat penjaga bernama Reg menguji penonton, dan **Layar Kutipan & Suasana**, panggung kutipan yang berubah suasana mengikuti tag komentar. Keduanya hanya contoh analisis; untuk membangun panggung sendiri gunakan brief orisinal, bukan meniru karakter atau aset pihak lain.

## Untuk siapa buku ini

- Streamer yang ingin membuat live TikTok lebih interaktif.
- Pembuat konten yang pernah memakai OBS + alert, tapi ingin bereaksi lebih dari sekadar popup.
- Pemula yang belum bisa menulis kode dan mau belajar lewat prompt yang terarah.
- Siapa pun yang penasaran bagaimana event TikTok bisa menggerakkan halaman web di HP.

Kamu tidak perlu paham JavaScript untuk membaca buku ini. Kalau nanti ada kode yang perlu diubah sedikit, setiap perubahan selalu disertai prompt siap pakai.

## Yang perlu disiapkan

| Kebutuhan | Keterangan |
|---|---|
| HP Android | Android 8 ke atas. `LinkTok` diuji di Android 14. |
| APK `LinkTok` | Aplikasi penangkap event TikTok Live. |
| Chrome | Browser untuk membuka halaman scene. |
| Editor HP (opsional) | `LinkTok` sudah punya **Editor scene** bawaan untuk membuat/menyunting file HTML, CSS, dan JS. Aplikasi editor lain seperti Acode atau Spck tetap bisa dipakai, dan tidak perlu Termux karena halaman disajikan oleh `LinkTok`. |
| Chatbot AI gratis | ChatGPT, Gemini, Claude, DeepSeek, atau lainnya yang bisa dibuka dari HP. |
| Akun TikTok | Untuk uji akhir. Mode simulasi tidak memerlukannya. |

## Cara membaca buku ini

- **Bab 1** menjelaskan cara kerja sistem dan menyiapkan `LinkTok` dalam 10 menit.
- **Bab 2** membantu mengubah ide menjadi Scene Brief dengan arah visual, mekanik, state, dan tes.
- **Bab 3** berisi System Contract, Scene Brief dan Acceptance Test.
- **Bab 4** memandu merakit, menjalankan, dan menguji hasil kode.
- **Bab 5** berisi jurus debugging saat hasil AI tidak berjalan mulus.
- **Bab 6** menyediakan empat blueprint ide yang bisa langsung dipakai.
- **Lampiran** berisi contekan kontrak JSON `LinkTok` dan template reset chat.

Jalur cepat: Bab 1 → System Contract Bab 3.2 + brief Bab 3.7 atau Bab 6 → Bab 4. Jalur ide sendiri: Bab 1 → Bab 2.4 → review dan implementasi Bab 3 → Bab 4 → Bab 5 untuk revisi. Tujuan buku bukan sekadar kode berjalan, melainkan panggung orisinal yang menarik, stabil, dan dapat diuji.

## Daftar isi

1. [Bab 1 — Cara Kerja & Persiapan 10 Menit (HP Only)](01-cara-kerja.md)
2. [Bab 2 — Meracik Ide dari 8 Sinyal Penonton](02-ide.md)
3. [Bab 3 — Prompt Utama (Siap Copy-Paste)](03-prompt.md)
4. [Bab 4 — Rakit, Jalankan, dan Uji Simulasi di HP](04-rakit-uji.md)
5. [Bab 5 — Jurus Debugging & Anti-Error Bareng AI](05-debugging.md)
6. [Bab 6 — 4 Blueprint Ide Lain Tinggal Pakai](06-blueprint.md)
7. [Lampiran — Contekan JSON & Template Reset Chat](07-lampiran.md)

---

*Catatan versi: naskah ini mengikuti `LinkTok` dengan mode Overlay / WebSocket / Keduanya, kartu **Halaman scene** untuk menyajikan HTML di `/scene/`, **Editor scene** bawaan untuk menyunting HTML/CSS/JS (termasuk file hasil chatbot yang namanya bukan `index.html`), dan kontrak event delapan jenis. Kontrak bersumber dari naskah awal; edisi ini belum menguji ulang APK. Angka batas scene adalah rancangan aplikasi. Periksa kembali layar Server event di aplikasi kalau alamat WebSocket di HP-mu berbeda.*
