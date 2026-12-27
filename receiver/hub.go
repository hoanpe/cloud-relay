package main

import (
	"crypto/rand"
	"crypto/subtle"
	"encoding/hex"
	"errors"
	"fmt"
	"math/big"
	"net"
	"strconv"
	"strings"
	"sync"
	"time"
	"unicode"
)

// The control plane has one sender, one consumer and one monotonically increasing
// generation. Stale answers and heartbeats cannot change the new connection.
type hub struct {
	sync.Mutex
	ip, fingerprint                    string
	test, measure                      bool
	clock                              func() time.Time
	quit                               chan struct{}
	pin                                string
	pinEnd, lockedUntil                time.Time
	badPins                            int
	sender, device, address, requestID string
	approved                           bool
	senderEnd                          time.Time
	viewer, role                       string
	viewerEnd                          time.Time
	gen                                int64
	offer, answer                      string
	stats                              *metrics
}
type metrics struct {
	Width          int        `json:"width"`
	Height         int        `json:"height"`
	Fps            *float64   `json:"fps"`
	Decoded        *int64     `json:"decoded"`
	Dropped        *int64     `json:"dropped"`
	Lost           *int64     `json:"lost"`
	Rtt            *float64   `json:"rttMs"`
	Kbps           *float64   `json:"kbps"`
	Codec          string     `json:"codec"`
	Decoder        string     `json:"decoder"`
	PowerEfficient *bool      `json:"powerEfficient"`
	Processing     *int       `json:"processingMs"`
	Buffer         *int       `json:"bufferMs"`
	State          string     `json:"state"`
	Timing         [][6]int64 `json:"timing,omitempty"`
}
type request struct {
	Code    string   `json:"code"`
	Device  string   `json:"device"`
	Ticket  string   `json:"ticket"`
	Gen     int64    `json:"gen"`
	SDP     string   `json:"sdp"`
	Command string   `json:"command"`
	ID      string   `json:"id"`
	Role    string   `json:"role"`
	Stats   *metrics `json:"stats"`
}
type object map[string]any

func token(n int) string {
	p := make([]byte, n)
	if _, err := rand.Read(p); err != nil {
		panic(err)
	}
	return hex.EncodeToString(p)
}
func newHub(ip, fp string, test bool) *hub {
	h := &hub{ip: ip, fingerprint: fp, test: test, clock: time.Now, quit: make(chan struct{}, 1)}
	h.rotate()
	return h
}
func (h *hub) rotate() {
	n, err := rand.Int(rand.Reader, big.NewInt(1000000))
	if err != nil {
		panic(err)
	}
	h.pin = fmt.Sprintf("%06d", n)
	h.pinEnd = h.clock().Add(120 * time.Second)
	h.badPins = 0
}
func (h *hub) advance() {
	h.gen++
	h.offer = ""
	h.answer = ""
	h.stats = nil
}
func (h *hub) hangup() {
	h.sender = ""
	h.device = ""
	h.address = ""
	h.requestID = ""
	h.approved = false
	h.advance()
	h.rotate()
}
func (h *hub) expire() {
	now := h.clock()
	if h.sender != "" && !now.Before(h.senderEnd) {
		h.hangup()
	}
	if h.viewer != "" && !now.Before(h.viewerEnd) {
		h.viewer = ""
		h.role = ""
		h.advance()
	}
	if h.sender == "" && !now.Before(h.pinEnd) {
		h.rotate()
	}
}
func cleanName(s string) string {
	r := []rune(strings.TrimSpace(s))
	if len(r) > 48 {
		r = r[:48]
	}
	return strings.Map(func(c rune) rune {
		if !unicode.IsGraphic(c) {
			return -1
		}
		return c
	}, string(r))
}
func equalSecret(a, b string) bool {
	return a != "" && subtle.ConstantTimeCompare([]byte(a), []byte(b)) == 1
}
func (h *hub) pair(req request, addr string) (object, int) {
	if h.sender != "" {
		return object{"error": "busy"}, 409
	}
	if h.clock().Before(h.lockedUntil) {
		return object{"error": "slow_down"}, 429
	}
	if !equalSecret(h.pin, req.Code) {
		h.badPins++
		if h.badPins >= 5 {
			h.lockedUntil = h.clock().Add(30 * time.Second)
			h.rotate()
		}
		return object{"error": "invalid_pin"}, 403
	}
	h.sender = token(32)
	h.requestID = token(12)
	h.device = cleanName(req.Device)
	h.address = addr
	h.pin = ""
	h.senderEnd = h.clock().Add(45 * time.Second)
	return object{"ticket": h.sender, "state": "confirm"}, 200
}
func (h *hub) phone(req request) (object, int) {
	if !equalSecret(h.sender, req.Ticket) {
		return object{"error": "expired"}, 401
	}
	if req.Command == "bye" {
		h.hangup()
		return object{"state": "closed"}, 200
	}
	if !h.approved {
		return object{"state": "confirm"}, 200
	}
	h.senderEnd = h.clock().Add(75 * time.Second)
	if h.viewer == "" {
		return object{"state": "waiting", "gen": h.gen}, 200
	}
	if req.Gen == h.gen {
		if req.Command == "reset" {
			h.advance()
		} else if req.SDP != "" && h.offer == "" {
			sdp, err := h.filter(req.SDP, false)
			if err != nil {
				return object{"error": "offer"}, 400
			}
			h.offer = sdp
		}
	}
	res := object{"gen": h.gen, "state": "offer", "serverMs": h.clock().UnixMilli()}
	if h.offer != "" {
		res["state"] = "answering"
	}
	if h.answer != "" {
		res["state"] = "active"
		if s := h.stats; s != nil && s.State == "connected" {
			// Only aggregate receiver feedback. No SDP, time strip or PC identity is needed here.
			if s.Fps != nil && *s.Fps >= 0 && *s.Fps <= 300 {
				res["receiveFps"] = *s.Fps
			}
			if s.Processing != nil && *s.Processing >= 0 && *s.Processing <= 60000 {
				res["receiveMs"] = *s.Processing
			}
		}
		if req.Command != "ack" || req.Gen != h.gen {
			res["sdp"] = h.answer
		}
	}
	return res, 200
}
func (h *hub) view(req request) (object, int) {
	if len(req.ID) < 16 || len(req.ID) > 100 || (req.Role != "obs" && req.Role != "monitor") {
		return object{"error": "viewer"}, 400
	}
	if req.Command == "leave" {
		if req.ID == h.viewer {
			h.viewer = ""
			h.role = ""
			h.advance()
		}
		return object{"state": "idle"}, 200
	}
	if req.ID != h.viewer {
		if h.viewer != "" && (h.role == "obs" || req.Role == "monitor") {
			return object{"state": "occupied"}, 200
		}
		h.viewer = req.ID
		h.role = req.Role
		h.advance()
	}
	h.viewerEnd = h.clock().Add(12 * time.Second)
	if !h.approved {
		return object{"state": "idle", "gen": h.gen}, 200
	}
	if req.Gen == h.gen {
		if req.Command == "reset" {
			h.advance()
		} else {
			if h.offer != "" && req.SDP != "" && h.answer == "" {
				sdp, err := h.filter(req.SDP, true)
				if err != nil {
					return object{"error": "answer"}, 400
				}
				h.answer = sdp
			}
			if req.Stats != nil && h.answer != "" {
				if !h.measure || len(req.Stats.Timing) > 120 {
					req.Stats.Timing = nil
				}
				h.stats = req.Stats
			}
		}
	}
	res := object{"gen": h.gen, "state": "waiting", "measure": h.measure}
	if h.offer != "" && h.answer == "" {
		res["sdp"] = h.offer
		res["state"] = "answer"
	}
	if h.answer != "" {
		res["state"] = "active"
	}
	return res, 200
}
func (h *hub) control(req request) (object, int) {
	switch req.Command {
	case "rotate":
		if h.sender == "" {
			h.rotate()
		}
	case "approve", "end":
		if h.sender == "" || !equalSecret(h.requestID, req.ID) {
			return object{"error": "stale"}, 409
		}
		if req.Command == "end" {
			h.hangup()
		} else if !h.approved {
			h.approved = true
			h.senderEnd = h.clock().Add(75 * time.Second)
			h.advance()
		}
	case "quit":
		select {
		case h.quit <- struct{}{}:
		default:
		}
	case "", "status":
	default:
		return object{"error": "command"}, 400
	}
	state := "open"
	end := h.pinEnd
	if h.sender != "" {
		state = "confirm"
		end = h.senderEnd
		if h.approved {
			state = "paired"
		}
	}
	return object{"state": state, "ip": h.ip, "fingerprint": h.fingerprint, "pin": h.pin,
		"seconds": int(end.Sub(h.clock()).Seconds() + 0.99), "delay": max(0, int(h.lockedUntil.Sub(h.clock()).Seconds()+0.99)),
		"device": h.device, "peer": h.address, "request": h.requestID, "viewer": h.role,
		"stats": h.stats, "test": h.test}, 200
}

// Forward a single DTLS-protected video m-line and private IPv4 host candidates.
// The browser can hide an interface using mDNS. Only replace its local label
// with this program's selected LAN address. Never resolve arbitrary DNS names.
func (h *hub) filter(raw string, answer bool) (string, error) {
	var out strings.Builder
	media, candidates, announced := 0, 0, 0
	fingerprint := false
	bad := errors.New("expected a host-only LAN video session")
	if len(raw) > 64000 || strings.ContainsRune(raw, 0) {
		return "", bad
	}
	for _, part := range strings.Split(raw, "\n") {
		line := strings.TrimSuffix(part, "\r")
		if line == "" {
			continue
		}
		if strings.ContainsRune(line, '\r') {
			return "", bad
		}
		switch {
		case strings.HasPrefix(line, "m="):
			if !strings.HasPrefix(line, "m=video ") || !strings.Contains(line, " UDP/TLS/RTP/SAVPF ") {
				return "", bad
			}
			media++
		case strings.HasPrefix(line, "a=fingerprint:sha-256 "):
			fingerprint = true
		case strings.HasPrefix(line, "a=remote-candidates:"), strings.HasPrefix(line, "a=ice-lite"), strings.HasPrefix(line, "a=ice-mismatch"):
			continue
		case strings.HasPrefix(line, "a=candidate:"):
			announced++
			fields := strings.Fields(line)
			if len(fields) < 8 || fields[1] != "1" || !strings.EqualFold(fields[2], "udp") || fields[6] != "typ" || fields[7] != "host" {
				continue
			}
			port, err := strconv.Atoi(fields[5])
			if err != nil || port <= 0 || port > 65535 {
				continue
			}
			if strings.HasSuffix(fields[4], ".local") {
				if answer {
					fields[4] = h.ip
				} else {
					fields[4] = h.address
				}
			}
			if answer && !h.test && fields[4] != h.ip {
				continue
			}
			if !private(fields[4]) && !(h.test && net.ParseIP(fields[4]).IsLoopback()) {
				continue
			}
			if h.test && answer && net.ParseIP(fields[4]).IsLoopback() && h.address == "127.0.0.1" {
				fields[4] = "10.0.2.2"
			}
			line = strings.Join(fields[:8], " ")
			candidates++
		case strings.HasPrefix(line, "c="):
			line = "c=IN IP4 0.0.0.0"
		case strings.HasPrefix(line, "a=rtcp:"):
			line = "a=rtcp:9 IN IP4 0.0.0.0"
		}
		out.WriteString(line)
		out.WriteString("\r\n")
	}
	// Some Unified Plan builds omit trickled candidates from localDescription.
	// The controlling sender can still initiate ICE toward a host-only answer.
	fmt.Printf("WebRTC answer=%t video=%d DTLS=%t hosts=%d/%d\n", answer, media, fingerprint, candidates, announced)
	if media != 1 || !fingerprint || (candidates == 0 && (answer || !strings.Contains(raw, "a=ice-options:trickle"))) {
		return "", bad
	}
	return out.String(), nil
}
