package engine

import "encoding/json"

// Jenis event yang dikirim ke UI. Sengaja string sederhana supaya Kotlin
// tinggal switch tanpa enum yang harus sinkron.
const (
	TypeFollow  = "follow"
	TypeGift    = "gift"
	TypeLike    = "like"
	TypeComment = "comment"
	TypeJoin    = "join"
	TypeShare   = "share"
	TypeRoom    = "room"
	TypeStatus  = "status"
)

// Event adalah satu kejadian yang dikirim ke UI sebagai JSON.
// Field kosong dibuang (omitempty) supaya pesan ringkas di WebSocket/JNI.
type Event struct {
	Type     string `json:"type"`
	Username string `json:"username,omitempty"`
	Message  string `json:"message,omitempty"`
	GiftName string `json:"giftName,omitempty"`
	Count    int    `json:"count,omitempty"`
	State    string `json:"state,omitempty"`
	// Coins = total nilai koin gift (diamondCount x jumlah). 0 untuk event
	// selain gift.
	Coins int `json:"coins,omitempty"`
	// Ts = waktu kejadian (epoch ms), diisi saat emit supaya aplikasi web
	// penerima tidak perlu menebak urutan/umur event.
	Ts int64 `json:"ts,omitempty"`
}

func (e Event) JSON() string {
	b, err := json.Marshal(e)
	if err != nil {
		// Event selalu bisa di-marshal; ini jaring pengaman saja.
		return `{"type":"error"}`
	}
	return string(b)
}
