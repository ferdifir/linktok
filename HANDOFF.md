# Handoff — LinkTok sebagai server event (satu perangkat)

Status: **selesai & terverifikasi di device** (build lolos, HTTP 200, WS
broadcast jalan, README diperbarui). Dokumen ini cukup untuk agent lain
melanjutkan tanpa membaca riwayat chat.

Lokasi proyek: `/home/ferdifir/develop/loker/live/android-overlay`
(bukan git repo). Device: `1006925368001415`.

---

## 1. Tujuan fitur

`LinkTok` (overlay event TikTok Live) juga menjadi **server event lokal** supaya
aplikasi web/game lain di **HP yang sama** bisa bereaksi otomatis (gift → spawn
monster, like → tambah nyawa, dst).

**Keputusan user: fokus satu device** — server hanya `127.0.0.1`, tidak ada IP
LAN/Wi-Fi/tethering, tidak ada switch izin jaringan. Contoh aplikasi
(Linkteks/Salty Spitoon) **ditunda**.

## 2. Kontrak event (publik — jangan diubah sembarangan)

WebSocket: `ws://127.0.0.1:8080/live` (port auto 8080–8089 kalau bentrok).
Halaman tes: `http://127.0.0.1:8080/`.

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

Klien boleh mengirim ke server: `{"action":"test","type":"follow"}` (memancing
event palsu; didukung juga: `gift, like, share, join, comment, room`).

## 3. Yang sudah dikerjakan

### Go (`engine/`)

- `event.go`: `Event` + field `Coins` (`json:"coins,omitempty"`) dan `Ts`
  (`json:"ts,omitempty"`).
- `engine.go`: `emit()` mengisi `Ts = time.Now().UnixMilli()` bila 0.
- `tiktok.go`: gift mengisi `Coins = e.Diamonds * count`.
- `sim.go`: `simGiftCoins` map, gift simulasi membawa `Coins`.
- Status: `gofmt`/`go vet`/`go test -race` **lolos**; `app/libs/engine.aar`
  **sudah di-rebuild** (`./scripts/build-engine.sh`).

### Kotlin (`app/src/main/java/com/ferdifir/linktok/`)

- `LiveEvent.kt`: tambah `coins: Int`, `ts: Long` + parsing.
- `EventServer.kt` (**baru, sudah dibersihkan**): `EventServer` dengan
  `start()`/`stop()`/`broadcast(json)`/`handleClientText`, `ServerSocket` di
  `InetAddress.getLoopbackAddress()`, port 8080–8089, HTTP `GET /` menyajikan
  `assets/test.html`, 404/204, WebSocket handshake + frame (ping→pong, close,
  teks). Status statis: `running`, `wsUrl`, `clients`, `lastError`.
- `OverlayService.kt`: field `server: EventServer?`; dibuat di `onCreate`
  (`it.start()`, `onFake` → `handler.post { injectFake(type) }`, `onState` →
  `postServerState()`); `handleEvent()` memanggil `server?.broadcast(json)`
  paling awal; `postServerState()` mengirim
  `LiveEvent(type="server", state="ready"/"stopped", message=wsUrl/lastError)`;
  `injectFake(type)` membuat event JSON palsu; `onDestroy` memanggil
  `server?.stop()`.
- `MainActivity.kt`: field `serverStatus/serverUrl/serverClients/btnServerCopy/
  btnServerOpen`; `renderServer()` (dipanggil dari `renderRunning()`),
  `copyServerUrl()`, `openTestPage()` → `http://127.0.0.1:<port>/`;
  `onBusEvent` menangani `event.type == "server"`.
- `assets/test.html` (**baru**): halaman tes dark theme, status koneksi,
  `new WebSocket(location.host + '/live')` dengan reconnect, tombol event
  palsu, log JSON real-time.

### Res

- `activity_main.xml`: seksi **"Server event"** (kartu: `server_status`,
  `server_url` monospace selectable, `server_clients`, dua tombol
  `btn_server_copy`/`btn_server_open`).
- `strings.xml`: `server_title`, `server_off`, `server_on`,
  `server_clients_none`, `server_copy`, `server_open` (string `server_lan_*`
  **sudah dihapus**).

## 4. Yang SUDAH terverifikasi di device

- Halaman tes: `curl http://10.186.115.145:8080/` → HTTP 200 (8762 byte) —
  waktu itu masih bind `0.0.0.0`.
- WebSocket: `ws.open` → `MSG {"type":"server","state":"ready"}`.
- Broadcast: logcat `broadcast conns=1 {"type":"follow","username":"@tester"}`
  + popup "Follow baru! @tester" muncul di overlay.
- Kartu server tampil benar (alamat + "Belum ada aplikasi yang terhubung").

## 4b. Perbaikan setelah handoff (sudah selesai)

- `EventServer.broadcast()` dipanggil dari main thread → `sendFrame` kena
  `NetworkOnMainThreadException` (event tidak pernah sampai ke klien). Sekarang
  pengiriman dijalankan di executor satu thread (`linktok-send`), urutan event
  terjaga; `stop()` memanggil `shutdownNow()`.
- Terverifikasi ulang di device: `curl http://127.0.0.1:8080/` → 200 (8762 B),
  WS menerima event simulasi + event `gift` palsu dari `{"action":"test"}`.
- Catatan logcat device: `log.tag` default `I`, jadi `Log.d` tidak tampil.

## 4c. Pilihan mode (Overlay / WebSocket / Keduanya)

- `OverlayService` punya `MODE_OVERLAY`/`MODE_SERVER`/`MODE_BOTH` + helper
  `includesOverlay()`/`includesServer()`. Mode dikirim lewat extra `mode`.
- `onCreate` tidak lagi selalu `addOverlay()`/`start()` server; `applyMode(mode)`
  dipanggil di `onStartCommand` (ACTION_START/ACTION_TEST) dan idempoten.
- Mode **WebSocket** tidak butuh izin overlay; `handleEvent` tidak enqueue alert
  saat overlay nonaktif. Mode **Overlay** tidak membuka port server.
- MainActivity: `MaterialButtonToggleGroup` `group_mode` (default `both`,
  disimpan di prefs key `mode`), dikunci selama `OverlayService.running`.
- Build `assembleDebug` lolos. Terverifikasi di device (mode simulasi): mode
  WebSocket saja (port 8080 hidup, tanpa window overlay), mode Overlay saja
  (port tertutup, window overlay ada, kartu server "Nonaktif — mode Overlay
  saja"), mode Keduanya (popup + WS), persistensi pilihan setelah app dibuka
  ulang, dan toggle mode terkunci saat service jalan.

## 5. Langkah berikutnya (sudah dikerjakan — sisakan untuk referensi)

1. **Build** (wajib dulu — edit pembersihan LAN terakhir belum dikompilasi):

   ```bash
   cd /home/ferdifir/develop/loker/live/android-overlay
   ANDROID_HOME=/home/ferdifir/Android/Sdk ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

2. **Cek sisa referensi** ke API yang dihapus (kalau build gagal):
   `lanEnabled`, `setLan`, `addresses`, `lanHosts`, `switchLan`,
   `switch_lan`, `row_lan`, `server_lan_*`, `EventServer.PATH_LIVE`
   (konstanta masih ada, aman).

3. **Verifikasi `127.0.0.1`** — catatan penting: adb sudah mem-forward TCP
   **8080 hanya** (bukan 8081+). Setelah app bersih, pastikan server dapat
   8080; kalau tidak, `adb forward --remove tcp:8080` lalu sambung ulang.

   ```bash
   adb shell am start -n com.ferdifir.linktok/.MainActivity; sleep 2
   adb shell input tap 258 455          # tombol Mulai (switch simulasi ~(596,1486) jika perlu)
   curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1:8080/
   node -e 'const ws=new WebSocket("ws://127.0.0.1:8080/live");ws.onopen=()=>setTimeout(()=>ws.send(JSON.stringify({action:"test",type:"gift"})),500);ws.onmessage=e=>console.log(e.data);setTimeout(()=>process.exit(0),4000)'
   ```

   Harapan: HTTP 200, terima `{"type":"server"...}`, lalu event `gift` palsu.

4. **Screenshot** layar utama (kartu server) → **hapus file di `/sdcard`
   segera setelah pull** (user pernah komplain 99 file tertinggal). Jangan
   hapus `sinarozora.png`/`window.xml` (milik user).

5. **Update `README.md`**: bagian server event (kontrak JSON, port, halaman
   tes, tombol Salin/Buka halaman tes, catatan "satu perangkat saja") + baris
   di tabel Status.

6. **Opsional berikutnya (belum dikerjakan, jangan mulai tanpa izin):** contoh
   aplikasi Linkteks & Salty Spitoon di `/sample/...`; event turunan
   (`like_milestone`, `gift_threshold`); snapshot state saat klien baru konek.

## 6. Aturan/jebakan yang sudah terbukti

- Jangan tampilkan IP LAN, jangan tambah switch jaringan — keputusan user
  "satu device".
- Tap otomatis adb sering **tidak kena** (dialog/banner berubah posisi) →
  selalu verifikasi lewat screenshot sesudahnya, jangan percaya tap buta.
- Log debug sementara **sudah dihapus** dari `EventServer.kt`/`OverlayService.kt`
  (jangan dikembalikan kalau tidak perlu).
- Port 8080 adb-forward bisa "menipu" (curl 200 padahal app mati) — matikan
  forward saat ragu.
- Screenshot workflow: `screencap -p /sdcard/x.png` → `pull` ke
  `/tmp/opencode/x.png` → `rm /sdcard/x.png`.
- Overlay popup: jangan `lp.width = maxW` / `minWidth` (regresi lama).
- Build: `ANDROID_HOME=/home/ferdifir/Android/Sdk ./gradlew assembleDebug`.
- Engine AAR rebuild hanya perlu kalau Go berubah: `./scripts/build-engine.sh`.
