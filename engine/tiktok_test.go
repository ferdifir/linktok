package engine

import (
	"encoding/json"
	"errors"
	"testing"
	"time"

	"github.com/steampoweredtaco/gotiktoklive"
)

// stubLive membuat *gotiktoklive.Live minimal yang event-nya kita isi sendiri,
// supaya test tidak menyentuh jaringan.
func stubLive(t *testing.T) *gotiktoklive.Live {
	t.Helper()
	return &gotiktoklive.Live{Events: make(chan gotiktoklive.Event, 16)}
}

// withTikTok memasang pre-check + tracker palsu selama test.
func withTikTok(t *testing.T, alive bool, liveErr error, live *gotiktoklive.Live) {
	t.Helper()
	prevLive, prevTrack, prevClose := isLive, trackUser, closeLive
	isLive = func(username, apiKey string) (bool, error) { return alive, nil }
	trackUser = func(username, apiKey string) (*gotiktoklive.Live, error) {
		return live, liveErr
	}
	closeLive = func(*gotiktoklive.Live) {}
	t.Cleanup(func() { isLive, trackUser, closeLive = prevLive, prevTrack, prevClose })
}

// Event TikTok harus diterjemahkan ke JSON yang dipahami Kotlin.
func TestTiktokTranslatesEvents(t *testing.T) {
	live := stubLive(t)
	withTikTok(t, true, nil, live)

	out := &chanSink{ch: make(chan Event, 64)}
	stop := make(chan struct{})
	defer close(stop)
	go (&tiktokSource{username: "budi"}).run(out, stop, time.Second)

	// Lewati status connecting + connected.
	for i := 0; i < 2; i++ {
		select {
		case ev := <-out.ch:
			if ev.Type != TypeStatus {
				t.Fatalf("harusnya status, dapat %+v", ev)
			}
		case <-time.After(time.Second):
			t.Fatal("tidak ada status awal")
		}
	}

	live.Events <- gotiktoklive.ChatEvent{Comment: "halo", User: &gotiktoklive.User{Nickname: "Budi"}}
	live.Events <- gotiktoklive.GiftEvent{Name: "Rose", RepeatCount: 3, RepeatEnd: true, IsComboGift: true, User: &gotiktoklive.User{Username: "sari"}}
	live.Events <- gotiktoklive.GiftEvent{Name: "Rose", RepeatCount: 1, IsComboGift: true, User: &gotiktoklive.User{Username: "sari"}} // combo belum selesai -> dibuang
	live.Events <- gotiktoklive.LikeEvent{Likes: 5, User: &gotiktoklive.User{Nickname: "Andi"}}
	live.Events <- gotiktoklive.UserEvent{Event: gotiktoklive.USER_FOLLOW, User: &gotiktoklive.User{Nickname: "Dewi"}}
	live.Events <- gotiktoklive.UserEvent{Event: gotiktoklive.USER_JOIN, User: &gotiktoklive.User{Nickname: "Rizky"}}
	live.Events <- gotiktoklive.ViewersEvent{Viewers: 42}

	want := []string{TypeComment, TypeGift, TypeLike, TypeFollow, TypeJoin, TypeRoom}
	for _, w := range want {
		select {
		case ev := <-out.ch:
			if ev.Type != w {
				t.Fatalf("harusnya %s, dapat %s", w, ev.Type)
			}
			if ev.Type != TypeStatus && ev.Type != TypeRoom && ev.Username == "" {
				t.Fatalf("event %s tanpa username", ev.Type)
			}
		case <-time.After(time.Second):
			t.Fatalf("tidak ada event %s", w)
		}
	}

	// Gift combo yang belum selesai harus dibuang.
	select {
	case ev := <-out.ch:
		t.Fatalf("event tak terduga: %+v", ev)
	case <-time.After(80 * time.Millisecond):
	}
}

// Pre-check: kalau akun belum live, WebSocket TIDAK boleh dibuka.
// Inilah yang mencegah TikTok melihat koneksi bot ke room yang tidak siaran.
func TestTiktokSkipsConnectWhenNotLive(t *testing.T) {
	prevLive, prevTrack := isLive, trackUser
	called := false
	isLive = func(username, apiKey string) (bool, error) { return false, nil }
	trackUser = func(username, apiKey string) (*gotiktoklive.Live, error) {
		called = true
		return nil, errors.New("tidak boleh dipanggil")
	}
	t.Cleanup(func() { isLive, trackUser = prevLive, prevTrack })

	out := &chanSink{ch: make(chan Event, 16)}
	stop := make(chan struct{})
	go (&tiktokSource{username: "budi"}).run(out, stop, time.Second)

	deadline := time.After(time.Second)
	for {
		select {
		case ev := <-out.ch:
			if ev.Type == TypeStatus && ev.State == "waiting" {
				if called {
					t.Fatal("TrackUser dipanggil padahal akun tidak live")
				}
				close(stop)
				return
			}
		case <-deadline:
			t.Fatal("tidak masuk status waiting")
		}
	}
}

// Gagal upgrade WebSocket (HTTP 200) harus DICOBA ULANG, bukan menyerah.
// Ini penyebab live berhenti beberapa detik setelah mulai.
func TestTiktokRetriesAfterUpgradeFailure(t *testing.T) {
	prevLive, prevTrack, prevClose := isLive, trackUser, closeLive
	prevFast := fastRetry
	defer func() {
		isLive, trackUser, closeLive, fastRetry = prevLive, prevTrack, prevClose, prevFast
	}()

	fastRetry = 10 * time.Millisecond
	isLive = func(username, apiKey string) (bool, error) { return true, nil }

	attempts := 0
	live := stubLive(t)
	trackUser = func(username, apiKey string) (*gotiktoklive.Live, error) {
		attempts++
		if attempts == 1 {
			return nil, errors.New("Connection upgrade failed: unexpected HTTP response status: 200")
		}
		return live, nil
	}
	closeLive = func(*gotiktoklive.Live) {}

	out := &chanSink{ch: make(chan Event, 64)}
	stop := make(chan struct{})
	defer close(stop)
	go (&tiktokSource{username: "budi"}).run(out, stop, time.Second)

	deadline := time.After(3 * time.Second)
	for {
		select {
		case ev := <-out.ch:
			if ev.Type == TypeStatus && ev.State == "connected" {
				if attempts < 2 {
					t.Fatalf("tersambung tapi percobaan hanya %d", attempts)
				}
				return
			}
		case <-deadline:
			t.Fatalf("tidak pernah mencoba ulang (percobaan: %d)", attempts)
		}
	}
}

// Client name harus sama dengan linkteks — signer memberi kuota lebih besar
// ke client yang dikenal.
func TestClientNameMatchesLinkteks(t *testing.T) {
	if clientName != "ttlive-python" {
		t.Fatalf("client name %q, harusnya ttlive-python", clientName)
	}
}

// Username dari URL/nickname harus dibersihkan.
func TestCleanUsername(t *testing.T) {
	cases := map[string]string{
		"@budi":                             "budi",
		" budi ":                            "budi",
		"https://www.tiktok.com/@budi/live": "budi",
		"tiktok.com/@budi?lang=en":          "budi",
		"@budi/live":                        "budi",
	}
	for in, want := range cases {
		if got := cleanUsername(in); got != want {
			t.Fatalf("cleanUsername(%q) = %q, harusnya %q", in, got, want)
		}
	}
}

// Username salah -> berhenti, jangan mengulang selamanya.
func TestTiktokNotFoundStops(t *testing.T) {
	withTikTok(t, true, errors.New("Failed to fetch room ID: user not found"), nil)

	e := New()
	c := &collect{ch: make(chan string, 16)}
	e.SetListener(c)
	e.Connect("budi", "", false)
	defer e.Disconnect()

	deadline := time.After(2 * time.Second)
	for {
		select {
		case raw := <-c.ch:
			var ev Event
			_ = json.Unmarshal([]byte(raw), &ev)
			if ev.Type != TypeStatus || ev.State != "error" {
				continue
			}
			if ev.Message == "" {
				t.Fatal("pesan error kosong")
			}
			return
		case <-deadline:
			t.Fatal("tidak ada status error")
		}
	}
}

// chanSink menampung event untuk dibaca test.
type chanSink struct{ ch chan Event }

func (c *chanSink) emit(ev Event) { c.ch <- ev }
func (c *chanSink) status(state, message string) {
	c.ch <- Event{Type: TypeStatus, State: state, Message: message}
}
