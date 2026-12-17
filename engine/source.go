package engine

import "time"

// sink adalah tujuan event dari sebuah source (dipenuhi oleh *Engine).
type sink interface {
	emit(Event)
	status(state, message string)
}

// source menghasilkan event sampai stop ditutup.
type source interface {
	run(s sink, stop <-chan struct{}, interval time.Duration)
}

// newSource memilih implementasi sumber event.
func newSource(simulate bool, username, apiKey string) source {
	if simulate {
		return &simSource{}
	}
	return &tiktokSource{username: username, apiKey: apiKey}
}
