package engine

import (
	"encoding/json"
	"testing"
	"time"
)

type collect struct{ ch chan string }

func (c *collect) OnEvent(j string) { c.ch <- j }

// Simulasi harus memancarkan event (bukan cuma status) dan JSON-nya valid.
func TestSimulateEmitsEvents(t *testing.T) {
	e := New()
	e.simInterval = 10 * time.Millisecond

	c := &collect{ch: make(chan string, 64)}
	e.SetListener(c)
	e.Connect("", "", true)
	defer e.Disconnect()

	deadline := time.After(2 * time.Second)
	for {
		select {
		case raw := <-c.ch:
			var ev Event
			if err := json.Unmarshal([]byte(raw), &ev); err != nil {
				t.Fatalf("JSON tidak valid: %v (%s)", err, raw)
			}
			if ev.Type == TypeStatus {
				continue
			}
			if ev.Username == "" {
				t.Fatalf("event tanpa username: %s", raw)
			}
			return
		case <-deadline:
			t.Fatal("tidak ada event dalam 2 detik")
		}
	}
}

// Setelah Disconnect, tidak boleh ada event lagi.
func TestDisconnectStopsEmission(t *testing.T) {
	e := New()
	e.simInterval = 5 * time.Millisecond

	c := &collect{ch: make(chan string, 256)}
	e.SetListener(c)
	e.Connect("", "", true)
	time.Sleep(50 * time.Millisecond)
	e.Disconnect()
	time.Sleep(30 * time.Millisecond)

	// Kosongkan buffer, lalu pastikan tetap kosong selama jendela singkat.
	for len(c.ch) > 0 {
		<-c.ch
	}
	select {
	case raw := <-c.ch:
		t.Fatalf("masih ada event setelah disconnect: %s", raw)
	case <-time.After(80 * time.Millisecond):
	}
}

// Tanpa username, mode TikTok harus mengirim status error, bukan menggantung.
func TestTiktokWithoutUsername(t *testing.T) {
	e := New()
	c := &collect{ch: make(chan string, 8)}
	e.SetListener(c)
	e.Connect("", "", false)
	defer e.Disconnect()

	select {
	case raw := <-c.ch:
		var ev Event
		_ = json.Unmarshal([]byte(raw), &ev)
		if ev.Type != TypeStatus || ev.State != "error" {
			t.Fatalf("harusnya status error, dapat: %s", raw)
		}
	case <-time.After(time.Second):
		t.Fatal("tidak ada status error")
	}
}
