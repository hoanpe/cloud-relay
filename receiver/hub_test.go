package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

const host = "192.168.0.23"
const sampleSDP = "v=0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\na=fingerprint:sha-256 AA:BB\r\na=candidate:1 1 udp 123 192.168.0.24 55123 typ host generation 0\r\n"
const firstView = "0123456789abcdef"

func testHub() (*hub, *time.Time) {
	h := newHub(host, strings.Repeat("b", 64), false)
	now := time.Now()
	h.clock = func() time.Time { return now }
	h.rotate()
	return h, &now
}
func TestOnlyCurrentReceiverFeedback(t *testing.T) {
	h, _ := testHub()
	h.sender, h.viewer = "test-ticket", firstView
	h.approved, h.offer, h.answer = true, "offer", "answer"
	fps, delay := 27.0, 130
	h.stats = &metrics{Fps: &fps, Processing: &delay, State: "connected", Timing: [][6]int64{{1, 2, 3, 4, 5, 6}}}
	q := request{Ticket: h.sender, Command: "ack", Gen: h.gen}
	res, rc := h.phone(q)
	if rc != 200 || res["receiveMs"] != 130 || res["receiveFps"] != 27.0 || res["timing"] != nil || res["sdp"] != nil {
		t.Fatal(res)
	}
	h.stats.State = "disconnected"
	if res, _ = h.phone(q); res["receiveFps"] != nil || res["receiveMs"] != nil {
		t.Fatal(res)
	}
	h.stats.State = "connected"
	delay = -3
	fps = 9000
	if res, _ = h.phone(q); res["receiveFps"] != nil || res["receiveMs"] != nil {
		t.Fatal(res)
	}
	h.advance()
	if h.stats != nil {
		t.Fatal("old receiver statistics survived reset")
	}
}
func TestSingleUseAndApproval(t *testing.T) {
	h, clock := testHub()
	pin := h.pin
	result, rc := h.dispatch("/v1/pair", request{Code: pin, Device: "Test\x1f phone"}, "192.168.0.24")
	if rc != 200 || h.device != "Test phone" {
		t.Fatal(rc)
	}
	ticket := result["ticket"].(string)
	if _, rc = h.dispatch("/v1/pair", request{Code: pin}, host); rc != 409 {
		t.Fatal("PIN replay")
	}
	if _, rc = h.dispatch("/v1/poll", request{Ticket: "wrong"}, host); rc != 401 {
		t.Fatal("bad ticket")
	}
	if resp, _ := h.dispatch("/v1/poll", request{Ticket: ticket, SDP: sampleSDP}, host); resp["state"] != "confirm" || h.offer != "" {
		t.Fatal("early media")
	}
	if _, rc = h.control(request{ID: "expired", Command: "approve"}); rc != 409 || h.approved {
		t.Fatal("stale approval")
	}
	*clock = clock.Add(46 * time.Second)
	if _, rc = h.dispatch("/v1/poll", request{Ticket: ticket}, host); rc != 401 {
		t.Fatal("expired approval")
	}
}
func TestExpirationAndThrottle(t *testing.T) {
	h, clock := testHub()
	before := h.pinEnd
	*clock = clock.Add(121 * time.Second)
	h.expire()
	if !h.pinEnd.After(before) {
		t.Fatal("code not updated")
	}
	for range 5 {
		if _, rc := h.pair(request{Code: "invalid"}, host); rc != 403 {
			t.Fatal("invalid code")
		}
	}
	if _, rc := h.pair(request{Code: h.pin}, host); rc != 429 {
		t.Fatal("attempt limit")
	}
	*clock = clock.Add(31 * time.Second)
	if _, rc := h.pair(request{Code: h.pin}, host); rc != 200 {
		t.Fatal("not unlocked")
	}
	h.control(request{Command: "approve", ID: h.requestID})
	*clock = clock.Add(76 * time.Second)
	h.expire()
	if h.sender != "" || h.approved || h.pin == "" {
		t.Fatal("revocation")
	}
}
func TestViewerHandoffAndReconnect(t *testing.T) {
	h, clock := testHub()
	h.pair(request{Code: h.pin}, "192.168.0.24")
	h.control(request{Command: "approve", ID: h.requestID})
	if m, _ := h.phone(request{Ticket: h.sender}); m["state"] != "waiting" {
		t.Fatal("wait for viewer")
	}
	h.view(request{Role: "monitor", ID: firstView})
	gen := h.gen
	if m, _ := h.phone(request{Ticket: h.sender, Gen: gen, SDP: sampleSDP}); m["state"] != "answering" {
		t.Fatal(m)
	}
	if m, _ := h.view(request{Role: "monitor", ID: firstView, Gen: gen}); m["sdp"] == nil {
		t.Fatal("offer missing")
	}
	answer := strings.Replace(sampleSDP, "192.168.0.24", "my-private-host.local", 1)
	if m, _ := h.view(request{Role: "monitor", ID: firstView, Gen: gen, SDP: answer}); m["state"] != "active" {
		t.Fatal("answer failed")
	}
	if m, _ := h.phone(request{Ticket: h.sender, Gen: gen}); !strings.Contains(m["sdp"].(string), host) {
		t.Fatal("LAN mDNS substitution")
	}
	h.view(request{Role: "obs", ID: firstView + "2"})
	if h.gen == gen || h.offer != "" || h.answer != "" {
		t.Fatal("stale description")
	}
	if m, _ := h.view(request{Role: "monitor", ID: firstView, Gen: gen, SDP: answer}); m["state"] != "occupied" {
		t.Fatal("double decode")
	}
	h.phone(request{Ticket: h.sender, Gen: gen, SDP: sampleSDP})
	if h.offer != "" {
		t.Fatal("stale offer accepted")
	}
	fresh := h.gen
	h.phone(request{Ticket: h.sender, Gen: fresh, Command: "reset"})
	if h.gen == fresh {
		t.Fatal("reset failed")
	}
	*clock = clock.Add(13 * time.Second)
	h.expire()
	if h.viewer != "" || h.sender == "" {
		t.Fatal("viewer TTL")
	}
	h.phone(request{Ticket: h.sender, Command: "bye"})
	if h.sender != "" || h.approved {
		t.Fatal("bye failed")
	}
}
func TestLANFilter(t *testing.T) {
	h, _ := testHub()
	for _, ip := range []string{"localhost", "100.64.3.4", "127.0.0.1", "::1", "172.32.1.1", "169.254.0.3", "192.0.2.50", "192.168.2.300"} {
		if private(ip) {
			t.Fatalf("outside network %q", ip)
		}
	}
	for _, s := range []string{sampleSDP + "m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n", sampleSDP + sampleSDP,
		strings.Replace(sampleSDP, "sha-256", "md5", 1), strings.Replace(sampleSDP, "192.168.0.24", "203.0.113.4", 1),
		strings.Replace(sampleSDP, "typ host", "typ relay", 1), strings.Replace(sampleSDP, "udp", "tcp", 1)} {
		if _, err := h.filter(s, false); err == nil {
			t.Error("non-LAN or non-video data")
		}
	}
	trickle := strings.Split(sampleSDP, "a=candidate:")[0] + "a=ice-options:trickle renomination\r\n"
	if _, err := h.filter(trickle, false); err != nil {
		t.Error("candidate-free trickle offer")
	}
	if _, err := h.filter(trickle, true); err == nil {
		t.Error("answer missing host")
	}
}
func TestAPIIsolation(t *testing.T) {
	h, _ := testHub()
	for _, p := range []struct {
		mobile                       bool
		path, ip, host, origin, body string
		status                       int
	}{
		{true, "/local/control", "192.168.0.24:4000", host, "", "{}", 404},
		{true, "/v1/pair", "198.51.100.5:4000", host, "", "{}", 404},
		{true, "/v1/pair", "192.168.0.24:4000", host, "http://example.invalid", "{}", 404},
		{false, "/local/control", "127.0.0.1:4900", "example.invalid", "", "{}", 403},
		{false, "/local/control", "127.0.0.1:4900", uiHost, "http://example.invalid", "{}", 403},
		{false, "/local/control", "127.0.0.1:4900", uiHost, "", "{} {}", 400},
		{false, "/local/control", "127.0.0.1:4900", uiHost, "", "{\"unknown\":true}", 400},
		{false, "/local/control", "127.0.0.1:4900", uiHost, "", "{}", 200},
	} {
		w := httptest.NewRecorder()
		r := httptest.NewRequest(http.MethodPost, p.path, strings.NewReader(p.body))
		r.Host = p.host
		r.RemoteAddr = p.ip
		r.Header.Set("Content-Type", "application/json")
		r.Header.Set("X-May-Local", "1")
		r.Header.Set("Origin", p.origin)
		if p.mobile {
			h.mobile().ServeHTTP(w, r)
		} else {
			h.local().ServeHTTP(w, r)
		}
		if w.Code != p.status {
			t.Fatalf("%s expected %d, got %d", p.path, p.status, w.Code)
		}
		if w.Code == 200 {
			var body object
			if json.Unmarshal(w.Body.Bytes(), &body) != nil || body["pin"] == nil {
				t.Fatal("missing pairing code")
			}
		}
	}
}
