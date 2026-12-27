package main

import (
	"crypto/tls"
	"net"
	"net/http"
	"os"
	"sync/atomic"
	"testing"
	"time"
)

// TestManualNetworkRecovery is an opt-in physical-device integration test.
// The test server drops only its own HTTPS signaling requests for 12 seconds.
// It does not change a system network adapter or firewall, and does not
// intercept application traffic from other processes. Excluded from go build.
func TestManualNetworkRecovery(t *testing.T) {
	if os.Getenv("MAY_MANUAL_RECOVERY") != "yes" {
		t.Skip("Needs a test phone, a local Browser Source and an operator to confirm the code")
	}
	ips := interfaces()
	if len(ips) == 0 {
		t.Fatal("No private adapter")
	}
	ip := ips[0]
	cert, fp, err := identity(ip)
	if err != nil {
		t.Fatal(err)
	}
	ui, err := net.Listen("tcp4", uiHost)
	if err != nil {
		t.Fatal(err)
	}
	defer ui.Close()
	phone, err := tls.Listen("tcp4", net.JoinHostPort(ip, phonePort), &tls.Config{
		MinVersion: tls.VersionTLS12, Certificates: []tls.Certificate{cert},
	})
	if err != nil {
		t.Fatal(err)
	}
	defer phone.Close()
	h := newHub(ip, fp, false)
	var offline atomic.Bool
	var dropped atomic.Int32
	handler := h.mobile()
	interrupted := http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if offline.Load() && r.URL.Path == "/v1/poll" {
			dropped.Add(1)
			panic(http.ErrAbortHandler)
		}
		handler.ServeHTTP(w, r)
	})
	web, signal := server(h.local()), server(interrupted)
	defer web.Close()
	defer signal.Close()
	go web.Serve(ui)
	go signal.Serve(phone)
	t.Log("Open http://127.0.0.1:58641/ on this PC. Pair a phone and verify its code.")
	type snapshot struct {
		session             string
		generation, decoded int64
		codec               string
	}
	read := func() snapshot {
		h.Lock()
		defer h.Unlock()
		var s snapshot
		if h.approved && h.stats != nil && h.stats.State == "connected" && h.stats.Decoded != nil {
			s = snapshot{h.requestID, h.gen, *h.stats.Decoded, h.stats.Codec}
		}
		return s
	}
	wait := func(limit time.Duration, match func(snapshot) bool) snapshot {
		t.Helper()
		until := time.Now().Add(limit)
		for time.Now().Before(until) {
			s := read()
			if match(s) {
				return s
			}
			select {
			case <-h.quit:
				t.Fatal("Stopped from local dashboard")
			case <-time.After(200 * time.Millisecond):
			}
		}
		t.Fatal("Timed out before media evidence")
		return snapshot{}
	}
	first := wait(140*time.Second, func(s snapshot) bool { return s.decoded >= 160 })
	t.Logf("Before disconnect: %s generation %d, %d decoded", first.codec, first.generation, first.decoded)
	offline.Store(true)
	select {
	case <-h.quit:
		t.Fatal("Stopped from local dashboard")
	case <-time.After(12 * time.Second):
	}
	offline.Store(false)
	back := time.Now()
	if dropped.Load() < 2 {
		t.Fatal("Insufficient interrupted polls")
	}
	next := wait(50*time.Second, func(s snapshot) bool {
		return s.session == first.session && s.generation > first.generation && s.decoded > 10
	})
	resume := time.Since(back)
	last := wait(15*time.Second, func(s snapshot) bool {
		return s.session == first.session && s.generation == next.generation && s.decoded > next.decoded+50
	})
	t.Logf("Aborted polls %d, recovery observed within %v of release, same pairing, %s generation %d with %d to %d decoded",
		dropped.Load(), resume.Round(time.Millisecond), last.codec, last.generation, next.decoded, last.decoded)
	h.Lock()
	h.hangup()
	h.Unlock()
	time.Sleep(1800 * time.Millisecond)
}
