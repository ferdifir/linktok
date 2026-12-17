package engine

import (
	"fmt"
	"os"
	"strings"
	"time"

	"github.com/steampoweredtaco/gotiktoklive"
)

// tiktokSource membaca event dari TikTok Live — hasil porting langsung dari
// `linkteks/live-connector/connector.py` (fungsi `_run_tiktok`).
//
// Alur yang dipertahankan sama persis dengan versi Python yang sudah terbukti
// tidak memicu suspend:
//
//  1. pre-check is_live (murah, tanpa kuota signing). Kalau belum live,
//     jangan buka WebSocket sama sekali — ini yang mencegah TikTok melihat
//     koneksi bot ke room yang tidak siaran.
//  2. baru sambung penuh, pakai API key EulerStream kalau ada.
//  3. gagal -> tunggu, ulang. Akun tidak ditemukan -> berhenti.
//
// Perbedaan penting dari versi sebelumnya: client name dilaporkan sebagai
// "ttlive-python" (sama dengan linkteks), bukan "gotiktok_live". Signer
// EulerStream memberi kuota jauh lebih besar ke client yang dikenal.
type tiktokSource struct {
	username string
	apiKey   string
}

// clientName sama dengan yang dipakai linkteks. Signer EulerStream mengukur
// kuota per client; nama yang tidak dikenal mendapat jatah anonim yang kecil.
const clientName = "ttlive-python"

// Jeda sebelum mencoba lagi. TikTok sering menolak percobaan pertama
// (HTTP 200 pada upgrade WebSocket) lalu berhasil pada percobaan berikutnya,
// jadi retry pertama dibuat cepat. Setelah beberapa kali gagal, jeda
// diperpanjang supaya tidak dianggap bot.
var (
	fastRetry      = 3 * time.Second
	retryDelay     = 30 * time.Second
	maxFastRetries = 5
)

// Variabel yang bisa di-stub test supaya tidak memukul jaringan.
var (
	// isLive mengecek status siaran tanpa membuka WebSocket.
	isLive = isLiveReal
	// trackUser membuat sambungan penuh ke live.
	trackUser = trackUserReal
	// closeLive memutus sambungan.
	closeLive = func(l *gotiktoklive.Live) { l.Close() }
)

// newTikTok membuat klien dengan konfigurasi yang sama seperti linkteks.
func newTikTok(apiKey string) (*gotiktoklive.TikTok, error) {
	opts := []gotiktoklive.TikTokLiveOption{gotiktoklive.DisableSigningLimitsValidation}
	if apiKey != "" {
		opts = append(opts, gotiktoklive.SigningApiKey(apiKey))
	}
	if url := strings.TrimSpace(os.Getenv("LIVE_OVERLAY_SIGNER_URL")); url != "" {
		opts = append(opts, gotiktoklive.SigningUrl(url))
	}

	tiktok, err := gotiktoklive.NewTikTokWithApiKey(clientName, apiKey, opts...)
	if err != nil {
		return nil, fmt.Errorf("siapkan klien TikTok: %w", err)
	}
	// Library menulis info/warning ke stderr; matikan supaya logcat tidak
	// banjir selama live berjam-jam.
	tiktok.SetInfoHandler(func(...interface{}) {})
	tiktok.SetWarnHandler(func(...interface{}) {})
	tiktok.SetDebugHandler(func(...interface{}) {})
	tiktok.SetErrorHandler(func(...interface{}) {})
	return tiktok, nil
}

// isLiveReal meniru `probe.is_live()` di linkteks: cek murah, tanpa signing.
func isLiveReal(username, apiKey string) (bool, error) {
	tiktok, err := newTikTok(apiKey)
	if err != nil {
		return false, err
	}
	info, err := tiktok.GetLiveRoomUserInfo(username)
	if err != nil {
		return false, err
	}
	return tiktok.IsLive(info)
}

// trackUserReal membuka sambungan penuh ke live.
func trackUserReal(username, apiKey string) (*gotiktoklive.Live, error) {
	tiktok, err := newTikTok(apiKey)
	if err != nil {
		return nil, err
	}
	return tiktok.TrackUser(username)
}

func (s *tiktokSource) run(out sink, stop <-chan struct{}, _ time.Duration) {
	username := cleanUsername(s.username)
	if username == "" {
		out.status("error", "Username TikTok belum diisi")
		return
	}

	apiKey := strings.TrimSpace(s.apiKey)
	if apiKey == "" {
		// Sama seperti linkteks: key boleh datang dari env.
		apiKey = firstEnv("EULER_STREAM_API_KEY", "SIGN_API_KEY")
	}

	// Gagal upgrade WebSocket (HTTP 200) bukan alasan menyerah: TikTok
	// menolak percobaan pertama cukup sering, percobaan berikutnya biasanya
	// lolos. Yang penting jangan menyerah seperti versi sebelumnya.
	fails := 0
	for {
		out.status("connecting", "Menyambung ke @"+username+"…")

		// 1. Pre-check. Gagal cek (jaringan/blokir) -> alive nil, biarkan
		//    sambungan penuh yang menilai.
		alive, err := isLive(username, apiKey)
		if err != nil {
			logErr("precheck", err)
		}
		if err == nil && !alive {
			out.status("waiting", "Menunggu siaran dimulai…")
			if !sleepOrStop(stop, retryDelay) {
				out.status("disconnected", "Sambungan dihentikan")
				return
			}
			continue
		}

		// 2. Sambung penuh.
		connected, ok, fatal := s.session(out, stop, username, apiKey)
		if fatal {
			return
		}
		if !ok {
			out.status("disconnected", "Sambungan dihentikan")
			return
		}
		if connected {
			fails = 0
		} else {
			fails++
		}

		// 3. Ulang. Percobaan awal cepat, lalu melambat.
		delay := retryDelay
		if fails > 0 && fails <= maxFastRetries {
			delay = fastRetry
			out.status("waiting", fmt.Sprintf("Mencoba ulang (%d/%d)…", fails, maxFastRetries))
		}
		if !sleepOrStop(stop, delay) {
			out.status("disconnected", "Sambungan dihentikan")
			return
		}
	}
}

// session membuka satu sambungan live dan meneruskan event sampai sesi
// berakhir.
//
//	connected = WebSocket benar-benar terbentuk (ada status connected)
//	ok        = boleh mencoba lagi (false = diminta berhenti)
//	fatal     = mengulang tidak akan menolong (username salah)
func (s *tiktokSource) session(out sink, stop <-chan struct{}, username, apiKey string) (connected, ok, fatal bool) {
	live, err := trackUser(username, apiKey)
	if err != nil {
		logErr("track", err)
		if isUserNotFound(err) {
			// Sama seperti UserNotFoundError di linkteks: berhenti.
			out.status("error", "Akun TikTok tidak ditemukan atau belum bisa LIVE. Periksa username.")
			return false, false, true
		}
		if isRateLimited(err) {
			out.status("waiting", "Kuota koneksi TikTok habis. Mengulang otomatis…")
			return false, true, false
		}
		out.status("waiting", userMessage(err))
		return false, true, false
	}
	defer closeLive(live)

	out.status("connected", "Tersambung ke @"+username)
	connected = true

	for {
		select {
		case <-stop:
			return connected, false, false
		case ev, ok := <-live.Events:
			if !ok {
				out.status("waiting", "Siaran berakhir. Menunggu siaran berikutnya…")
				return connected, true, false
			}
			// Event riwayat dikirim TikTok saat baru menyambung; linkteks
			// juga tidak menampilkannya.
			if h, ok := ev.(interface{ IsHistory() bool }); ok && h.IsHistory() {
				continue
			}
			for _, e := range translate(ev) {
				out.emit(e)
			}
		}
	}
}

func firstEnv(names ...string) string {
	for _, n := range names {
		if v := strings.TrimSpace(os.Getenv(n)); v != "" {
			return v
		}
	}
	return ""
}

// sleepOrStop menunggu d lalu true, atau false kalau stop ditutup.
func sleepOrStop(stop <-chan struct{}, d time.Duration) bool {
	t := time.NewTimer(d)
	defer t.Stop()
	select {
	case <-stop:
		return false
	case <-t.C:
		return true
	}
}

// translate memetakan event library ke event overlay. Mengikuti pemetaan
// handler di connector.py.
func translate(ev gotiktoklive.Event) []Event {
	switch e := ev.(type) {
	case gotiktoklive.GiftEvent:
		// Combo: hanya kiriman terakhir yang dihitung (sama dengan
		// `streakEnd` di linkteks), supaya overlay tidak menampilkan
		// "1 gift" berkali-kali.
		if e.IsComboGift && !e.RepeatEnd {
			return nil
		}
		count := e.RepeatCount
		if count < 1 {
			count = 1
		}
		coins := e.Diamonds * count
		return []Event{{
			Type:     TypeGift,
			Username: displayName(e.User),
			GiftName: e.Name,
			Count:    count,
			Coins:    coins,
		}}

	case gotiktoklive.ChatEvent:
		if e.Comment == "" {
			return nil
		}
		return []Event{{
			Type:     TypeComment,
			Username: displayName(e.User),
			Message:  e.Comment,
		}}

	case gotiktoklive.LikeEvent:
		count := e.Likes
		if count < 1 {
			count = 1
		}
		return []Event{{
			Type:     TypeLike,
			Username: displayName(e.User),
			Count:    count,
		}}

	case gotiktoklive.UserEvent:
		switch e.Event {
		case gotiktoklive.USER_FOLLOW:
			return []Event{{Type: TypeFollow, Username: displayName(e.User)}}
		case gotiktoklive.USER_JOIN:
			return []Event{{Type: TypeJoin, Username: displayName(e.User)}}
		case gotiktoklive.USER_SHARE:
			return []Event{{Type: TypeShare, Username: displayName(e.User)}}
		}

	case gotiktoklive.ViewersEvent:
		return []Event{{Type: TypeRoom, Count: e.Viewers}}
	}
	return nil
}

// displayName memilih nama yang enak dibaca di overlay.
func displayName(u *gotiktoklive.User) string {
	if u == nil {
		return ""
	}
	if u.Nickname != "" {
		return u.Nickname
	}
	if u.Username != "" {
		return "@" + u.Username
	}
	return ""
}

// cleanUsername membuang @ dan spasi, juga URL live yang tidak sengaja
// ditempel dari aplikasi TikTok.
func cleanUsername(raw string) string {
	u := strings.TrimSpace(raw)
	if i := strings.Index(u, "tiktok.com/"); i >= 0 {
		u = u[i+len("tiktok.com/"):]
	}
	u = strings.TrimPrefix(u, "@")
	if i := strings.IndexAny(u, "/?#"); i >= 0 {
		u = u[:i]
	}
	return strings.TrimSpace(u)
}

func isUserNotFound(err error) bool {
	msg := strings.ToLower(err.Error())
	return strings.Contains(msg, "not capable of going live") ||
		strings.Contains(msg, "failed to fetch room id") ||
		strings.Contains(msg, "user not found")
}

func isRateLimited(err error) bool {
	msg := strings.ToLower(err.Error())
	return strings.Contains(msg, "rate limit") ||
		strings.Contains(msg, "429") ||
		strings.Contains(msg, "signature")
}

// userMessage menerjemahkan error library menjadi kalimat yang berguna di
// layar pengaturan.
func userMessage(err error) string {
	msg := strings.ToLower(err.Error())
	switch {
	case isUserNotFound(err):
		return "Akun ini sedang tidak LIVE. Mulai siaran dulu, lalu sambung lagi."
	case isRateLimited(err):
		return "Kuota signing habis / diblokir TikTok. Isi API key EulerStream di Pengaturan."
	case strings.Contains(msg, "timeout"), strings.Contains(msg, "deadline exceeded"),
		strings.Contains(msg, "dial tcp"), strings.Contains(msg, "no such host"):
		return "Jaringan bermasalah. Periksa koneksi internet lalu coba lagi."
	}
	return "Gagal menyambung ke TikTok: " + err.Error()
}

// logErr mencatat error asli ke logcat (tag "GoLog") supaya bisa didiagnosis
// lewat adb tanpa membocorkan detail teknis ke layar pengguna.
func logErr(where string, err error) {
	if err == nil {
		return
	}
	fmt.Fprintln(os.Stderr, "LiveOverlay "+where+":", err.Error())
}
