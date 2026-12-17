package engine

import (
	"math/rand"
	"time"
)

// simSource memancarkan event palsu secara berkala — untuk menguji seluruh
// overlay tanpa TikTok dan tanpa jaringan sama sekali.
type simSource struct{}

var (
	simUsers    = []string{"@budi", "@sari", "@andi", "@dewi", "@rizky", "@putri"}
	simGifts    = []string{"🌹 Rose", "🐋 Paus Terbang", "🦁 Lion", "💎 Diamond"}
	simComments = []string{"keren banget!", "halo semua", "semangat!", "gass terus"}
	// Nilai koin kira-kira, supaya event simulasi punya field coins seperti
	// gift TikTok asli.
	simGiftCoins = map[string]int{
		"🌹 Rose":         1,
		"🐋 Paus Terbang": 1000,
		"🦁 Lion":         299,
		"💎 Diamond":      1,
	}
)

func (s *simSource) run(out sink, stop <-chan struct{}, interval time.Duration) {
	if interval <= 0 {
		interval = 3 * time.Second
	}
	out.status("connected", "Simulasi aktif")

	for {
		select {
		case <-stop:
			out.status("disconnected", "Simulasi berhenti")
			return
		case <-time.After(interval):
			out.emit(randomEvent())
		}
	}
}

func randomEvent() Event {
	user := simUsers[rand.Intn(len(simUsers))]
	switch rand.Intn(10) {
	case 0, 1, 2: // ~30% follow
		return Event{Type: TypeFollow, Username: user}
	case 3: // gift
		gift := simGifts[rand.Intn(len(simGifts))]
		return Event{
			Type:     TypeGift,
			Username: user,
			GiftName: gift,
			Count:    1,
			Coins:    simGiftCoins[gift],
		}
	case 4, 5: // like
		return Event{Type: TypeLike, Username: user, Count: 1 + rand.Intn(5)}
	default: // comment
		return Event{
			Type:     TypeComment,
			Username: user,
			Message:  simComments[rand.Intn(len(simComments))],
		}
	}
}
