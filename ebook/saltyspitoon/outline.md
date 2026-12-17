# Outline Ebook: Membangun Aplikasi Live 3D Interaktif

**Judul kerja:** Membangun Aplikasi Live 3D Interaktif: Karakter Penilai di
Layar TikTok Live

1. **Bab 1: Pola Dasar Aplikasi Live 3D**
   - Panggung live 3D: dunia, kamera, karakter, gerak kontinu
   - Pola: penonton mengirim → karakter menilai → hasil diumumkan
   - Empat bahan: pemicu, peran/tokoh, aturan penilaian, tampilan hasil
   - Contoh peran: penjaga pintu, petugas imigrasi, standup comedy, juri audisi
   - Teknologi: Three.js via CDN, ES Modules, tanpa build step
   - Struktur: `app.js` entry tipis + modul satu tanggung jawab

2. **Bab 2: Dunia 3D & Kamera**
   - Renderer + loop, scene + kamera portrait 9:16, cahaya, lantai
   - Contoh Salty Spitoon: fog bawah laut, posisi kamera
   - Aturan 9:16: karakter di tengah, ruang atas header TikTok, ruang bawah panel
   - Latihan: scene + kamera + lantai + cahaya

3. **Bab 3: Karakter 3D**
   - Merakit karakter dari primitif Three.js; tekstur dari canvas
   - Ekspresi mengikuti keadaan: netral, bertanya, mendengar, setuju, menolak
   - Cara lain: model GLTF, sprite 2D berbayangan 3D
   - Latihan: satu karakter + 3 ekspresi

4. **Bab 4: Gerak & Pose**
   - Loop animasi (`requestAnimationFrame` + `Clock`), `dt` dibatasi
   - Komposisi pose per frame: napas → menilai → idle → reaksi singkat
   - Transisi `lerp`
   - Idle saat sepi
   - Latihan: napas + satu gerakan idle

5. **Bab 5: Panggung & Latar**
   - Jenis latar: ruangan, latar bergerak, polos
   - Prop statis: mendukung peran, koordinat diukur dari kamera
   - Dekorasi ringan: awan, gelembung, partikel ambient
   - Benda panggung sebagai bagian penilaian (papan rekor, papan skor)
   - Latihan: 5 benda latar + posisinya

6. **Bab 6: Efek Visual & Performa**
   - Efek peristiwa: hujan hati, konfeti, partikel menang
   - Objek dipool, tanpa alokasi per frame
   - Tekstur canvas, batasi `devicePixelRatio`
   - Latihan: satu sistem partikel dipool

7. **Bab 7: Interaksi — Dari Komentar ke Reaksi 3D**
   - Satu pintu `handleEvent(type, payload)`
   - Parser komentar: `"..."`, `#tag`, `!join`, jawaban kuis
   - State machine antrean → menggerakkan posisi, pose, ekspresi
   - Reaksi ringan like/follow/share/gift; perlakuan donatur
   - Hook antar modul (`setOnVipStart`, `setOnRecordChange`)
   - Latihan: satu event ke perubahan 3D

8. **Bab 8: Penilaian, Suara, dan Koneksi TikTok**
   - Cara menilai: acak, ambang, guardrail + LLM, voting penonton
   - Kunci API di connector, bukan browser
   - Suara: klip TTS karakter, suara penonton hybrid, satu kanal bicara
   - Connector Python TikTokLive → WebSocket; mode simulasi
   - Meter/progresi & papan rekor
   - Latihan: sumber event (simulasi/connector) ke 3D

9. **Lampiran: Contekan**
   - Peta modul & aturan dependensi
   - Angka penting di config (kamera, timing, ambang)
   - Checklist performa 3D
   - Daftar peran kosong: penjaga pintu, imigrasi, standup, juri, ...
