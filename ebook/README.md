# Folder Ebook

Semua ebook proyek ini tinggal di sini. Satu folder = satu ebook.
Naskah ditulis dalam Markdown, lalu dirender jadi satu file HTML mandiri
(siap halaman mengikuti tema bersama) dan opsional di-export ke PDF.

## Struktur

```
ebook/
├── README.md                 ← file ini
├── _tools/                   ← alat bersama untuk semua ebook
│   ├── render.mjs            ← Markdown → ebook.html
│   ├── export-pdf.sh         ← render + cetak ke PDF (butuh Chrome)
│   └── theme.mjs             ← CSS + template HTML (tema bersama)
└── <slug>/                   ← satu folder per ebook
    ├── outline.md            ← (opsional) kerangka / catatan perencanaan
    ├── src/                  ← naskah Markdown, urut nama file
    │   ├── 00-pembuka.md     ← wajib: jadi cover + bagian pembuka
    │   ├── 01-cara-kerja.md  ← bab 1
    │   ├── 02-ide.md
    │   └── ...
    ├── ebook.html            ← hasil render (jangan diedit manual)
    └── ebook.pdf             ← hasil export (jangan diedit manual)
```

Ebook yang ada sekarang:

| Slug | Judul |
|---|---|
| `linktok-scene` | Bikin Aplikasi Live TikTok Interaktif dengan Chatbot AI Gratis |

## Cara pakai

```bash
# dari folder ebook/
node _tools/render.mjs linktok-scene      # hanya render HTML
bash _tools/export-pdf.sh linktok-scene   # render + PDF (butuh Google Chrome / Chromium)
```

Butuh Node.js. Untuk PDF, butuh Chrome/Chromium (`CHROME=/path/ke/chrome` bila
tidak terdeteksi otomatis).

## Menambah ebook baru

1. Buat folder baru dengan slug yang jelas, misalnya `ebook/salty-spitoon/`.
2. Buat `ebook/salty-spitoon/src/`.
3. Isi naskah mulai dari `00-pembuka.md`, lalu `01-*.md`, `02-*.md`, dst.
4. Jalankan `node _tools/render.mjs salty-spitoon`.
5. Jalankan `bash _tools/export-pdf.sh salty-spitoon` bila perlu PDF.

Tidak perlu mendaftarkan bab di mana pun — renderer membaca semua `src/NN-*.md`
lalu secara otomatis menentukan:

- Baris `# Bab N — Judul` → eyebrow "Bab N" + judul bab.
- Baris `# Lampiran — Judul` → eyebrow "Lampiran" + judul lampiran.
- `00-pembuka.md` → cover (baris 1 = judul, baris 3 = subjudul) + bagian pembuka.

Link antar-bab di Markdown cukup ditulis nama filenya,
misalnya `[Bab 1 ...](01-cara-kerja.md)`; renderer memetakannya ke anchor
bab yang benar di HTML (`#bab-1`).

## Tema

Tampilan semua ebook memakai `_tools/theme.mjs` (CSS + template HTML).
Kalau ingin mengubah gaya semua ebook sekaligus, edit file itu lalu render
ulang. Placeholder yang tersedia untuk template: `{{title}}`, `{{subtitle}}`,
`{{content}}`, `{{description}}`, `{{kicker}}`.
