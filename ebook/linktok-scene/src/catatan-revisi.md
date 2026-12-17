# Catatan perubahan — Edisi revisi LinkTok

Versi terpisah dari delapan Markdown asli. Naskah sumber tidak ditimpa.

## Revisi terbaru — Editor scene

- `LinkTok` kini punya **Editor scene** bawaan (Sora Editor + Monarch) untuk membuat/menyunting HTML, CSS, JS, mengganti nama, mengimpor file, menghapus file pendamping, dan menjadikan file `.html`/`.htm` lain sebagai halaman utama.
- File HTML utama boleh berasal dari chatbot dengan nama selain `index.html`; `LinkTok` menyimpan fisiknya sebagai `index.html` tetapi tetap menampilkan nama aslinya.
- Naskah diperbarui di `00-pembuka.md`, `01-cara-kerja.md`, `03-prompt.md`, `04-rakit-uji.md`, `05-debugging.md`, `07-lampiran.md`, dan `outline.md`. Editor HP eksternal (Acode/Spck) tetap disebut sebagai alternatif opsional.

## Ringkasan per file

| File | Perubahan utama |
|---|---|
| 00-pembuka.md | Tujuan pembelajaran dan dua jalur: cepat atau merancang sendiri. |
| 01-cara-kerja.md | Status transport vs TikTok, prioritas port, timestamp opsional sesuai contoh. |
| 02-ide.md | Scene Brief, Visual Direction, mekanik, state, prioritas, moderasi, tes. |
| 03-prompt.md | System Contract kanonis, validasi defensif, struktur kode, jalur review dan implementasi, anti-slop, Ruang Hujan lengkap. |
| 04-rakit-uji.md | Simulator lokal HP-only, fixture, stress test, acceptance test, reconnect nyata; hapus ketergantungan Node.js. |
| 05-debugging.md | Diagnosis berbasis ID tes, versi, kontrak, perubahan minimal, regresi dan polish. |
| 06-blueprint.md | Empat brief siap tempel; masing-masing 8 tipe event dan 10 tes, visual dan state berbeda. |
| 07-lampiran.md | Reset merujuk kontrak kanonis, fixture JSON, contekan anti-slop dan arti istilah. |

## Keputusan desain dalam revisi

- Anggaran contoh 30 komentar/detik, 200 identitas, 40 partikel, timeout percobaan port 2 detik, format CONFIG dan target 250 KB adalah kebijakan aplikasi usulan. Bukan limit/fitur resmi LinkTok. Batas impor 5 MB berasal dari naskah awal.
- WebSocket memakai port URL scene terlebih dahulu, lalu port terakhir berhasil dan fallback 8080–8089; satu koneksi dan satu timer. Status TikTok dipisahkan dari transport. Reconnect tidak diasumsikan memiliki replay.
- Gift dihitung dari `coins` total sebagaimana Lampiran asli, tidak dikali `count`.
- Kuis tidak memberikan hak menjawab ulang karena gift; gift hanya apresiasi visual, sehingga mekanik kuis tetap adil. Tarik tambang memakai rumus eksplisit, Monster memiliki serangan berkala dan kondisi kalah yang sebelumnya belum lengkap.
- Papan apresiasi memiliki label peserta anonim dan moderasi nama. Ruang Hujan memerlukan persetujuan host untuk teks bebas; kandidat tidak tampil otomatis. Panel moderasi dapat terlihat pada screen share ketika dibuka.
- Studi kasus lama tetap sebagai pembahasan; blueprint diarahkan pada desain orisinal, tanpa aset pihak lain.
- HTML memakai layout responsif, warna teal dan tipografi sistem; PDF A4 dengan tabel, kotak prompt monospaced, nomor halaman, dan daftar isi bertaut. Tidak ada template render lama dalam delapan sumber, sehingga tampilan edisi ini didesain ulang secara mandiri.

## Verifikasi yang dilakukan

- Delapan Markdown tersedia dan telah direvisi; tidak ada rujukan lama “spesifikasi satu paragraf” dalam naskah final.
- HTML berisi delapan bagian; 7 tautan daftar isi internal valid, tidak ada ID duplikat.
- PDF dapat dibuka dan diekstrak dengan PyMuPDF: 31 halaman, 7 tautan daftar isi internal, tidak ada blok teks di luar batas halaman. Semua baris blok kode/prompt yang panjangnya lebih dari 15 karakter alfanumerik ditemukan dalam ekstraksi PDF setelah normalisasi karakter/spasi.
- Pemeriksaan visual sampel PDF: halaman 1, 11, 21, 31; tata letak judul, tabel, kode dan footer terbaca.
- 15 fixture JSON di Lampiran H dapat diparse (input rusak `{oops` sengaja bukan JSON). Empat blueprint masing-masing memuat T01–T10, dan contoh Ruang Hujan juga memiliki 10 tes.
- HTML dibentuk dari Markdown melalui Pandoc; PDF dari HTML melalui ReportLab. Mesin Chromium lokal tidak tersedia secara fungsional dan XeLaTeX gagal memuat format, sehingga PDF dirender dengan ReportLab dan HTML diperiksa secara struktural, bukan melalui viewport browser live.

## Batasan pengujian

Belum ada pengujian APK LinkTok, TikTok Live, browser Android, kode hasil chatbot gratis, port bentrok nyata, performa 100 event/detik, atau safe zone pada perangkat nyata. Tidak ada klaim bahwa aplikasi hasil prompt telah lulus acceptance test. Kontrak LinkTok mengikuti naskah yang diberikan dan perlu dicocokkan dengan APK sebelum publikasi. Tidak ada benchmark kualitas hasil chatbot atau bukti bahwa AI slop hilang sepenuhnya. Angka yang belum diuji adalah target rancangan.

Untuk pembaca, gunakan Bab 4 untuk mengisi hasil uji nyata (Lulus/Gagal/Belum diuji). Uji ulang setiap perubahan kode.
