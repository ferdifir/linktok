// Package engine adalah "otak" aplikasi overlay live.
//
// Semua logika event hidup di Go; UI Android hanya menggambar apa yang
// dikirim lewat Listener. Paket ini di-embed ke dalam APK memakai
// `gomobile bind` (lihat scripts/build-engine.sh).
//
// Alur:
//
//	Source (TikTok / simulasi) --Event--> Engine --OnEvent(JSON)--> Kotlin
package engine

import (
	"sync"
	"time"
)

// Listener diimplementasikan di sisi Android (Kotlin) untuk menerima event.
// gomobile menjembatani ini lewat reverse-binding: Kotlin membuat objek yang
// implements engine.Listener, Go memanggilnya.
type Listener interface {
	// OnEvent dipanggil dengan satu objek JSON,
	// mis. {"type":"follow","username":"@budi"}.
	OnEvent(json string)
}

// Engine menyambungkan satu sumber event ke satu Listener.
type Engine struct {
	mu       sync.Mutex
	listener Listener
	stop     chan struct{}
	running  bool

	// Dipakai test supaya simulasi tidak perlu menunggu detikan.
	simInterval time.Duration
}

// New membuat Engine kosong. Belum tersambung ke apa pun.
func New() *Engine {
	return &Engine{simInterval: 3 * time.Second}
}

// SetListener memasang penerima event. Boleh dipanggil kapan saja.
func (e *Engine) SetListener(l Listener) {
	e.mu.Lock()
	e.listener = l
	e.mu.Unlock()
}

// Connect mulai menyambung ke sumber event. Panggilan ini tidak memblokir;
// sumber berjalan di goroutine sendiri. Kalau sudah tersambung, sambungan
// lama diputus dulu.
//
// simulate=true memakai pemancar event palsu (tanpa TikTok, tanpa jaringan) —
// berguna untuk menguji seluruh overlay.
func (e *Engine) Connect(username, apiKey string, simulate bool) {
	e.Disconnect()

	stop := make(chan struct{})

	e.mu.Lock()
	e.stop = stop
	e.running = true

	src := newSource(simulate, username, apiKey)
	interval := e.simInterval
	e.mu.Unlock()

	go func() {
		src.run(e, stop, interval)
		e.mu.Lock()
		if e.stop == stop {
			e.running = false
			e.stop = nil
		}
		e.mu.Unlock()
	}()
}

// Disconnect menghentikan sumber yang sedang berjalan (bila ada).
func (e *Engine) Disconnect() {
	e.mu.Lock()
	stop := e.stop
	e.stop = nil
	e.running = false
	e.mu.Unlock()

	if stop != nil {
		close(stop)
	}
}

// SubmitAction menerima aksi dari UI (tombol, dsb.) berupa JSON.
// Saat ini belum ada aksi yang dipakai — disiapkan agar UI bisa mengirim
// perintah balik (mis. mark-as-read) tanpa mengubah API.
func (e *Engine) SubmitAction(json string) {
	_ = json
}

// -- sink internal -------------------------------------------------------

func (e *Engine) emit(ev Event) {
	e.mu.Lock()
	l := e.listener
	e.mu.Unlock()
	if l == nil {
		return
	}
	if ev.Ts == 0 {
		ev.Ts = time.Now().UnixMilli()
	}
	l.OnEvent(ev.JSON())
}

func (e *Engine) status(state, message string) {
	e.emit(Event{Type: TypeStatus, State: state, Message: message})
}
