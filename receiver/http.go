package main

import (
	"encoding/json"
	"io"
	"mime"
	"net"
	"net/http"
	"strings"
)

func secure(w http.ResponseWriter) {
	hd := w.Header()
	hd.Set("Cache-Control", "no-store")
	hd.Set("X-Content-Type-Options", "nosniff")
	hd.Set("X-Frame-Options", "DENY")
	hd.Set("Referrer-Policy", "no-referrer")
	hd.Set("Cross-Origin-Resource-Policy", "same-origin")
	hd.Set("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
	hd.Set("Content-Security-Policy", "default-src 'self'; style-src 'self'; script-src 'self'; media-src 'self' blob:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")
}
func jsonResponse(w http.ResponseWriter, obj object, status int) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(obj)
}
func (h *hub) api(w http.ResponseWriter, r *http.Request, ip string) {
	ct, _, _ := mime.ParseMediaType(r.Header.Get("Content-Type"))
	if r.Method != "POST" || ct != "application/json" {
		jsonResponse(w, object{"error": "post_json"}, 405)
		return
	}
	var req request
	body := http.MaxBytesReader(w, r.Body, 98304)
	decoder := json.NewDecoder(body)
	decoder.DisallowUnknownFields()
	if decoder.Decode(&req) != nil || decoder.Decode(&struct{}{}) != io.EOF {
		jsonResponse(w, object{"error": "json"}, 400)
		return
	}
	res, code := h.dispatch(r.URL.Path, req, ip)
	jsonResponse(w, res, code)
}
func (h *hub) dispatch(path string, req request, ip string) (object, int) {
	h.Lock()
	defer h.Unlock()
	h.expire()
	switch path {
	case "/v1/pair":
		return h.pair(req, ip)
	case "/v1/poll":
		return h.phone(req)
	case "/local/control":
		return h.control(req)
	case "/local/view":
		return h.view(req)
	}
	return object{"error": "unknown"}, 404
}

func (h *hub) mobile() http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		secure(w)
		addr, _, err := net.SplitHostPort(r.RemoteAddr)
		if err != nil || !(private(addr) || h.test && addr == "127.0.0.1") ||
			(r.URL.Path != "/v1/pair" && r.URL.Path != "/v1/poll") || r.Header.Get("Origin") != "" {
			http.NotFound(w, r)
			return
		}
		h.api(w, r, addr)
	})
}

func (h *hub) local() http.Handler {
	files := map[string]string{"/": "index.html", "/obs": "video.html", "/monitor": "video.html",
		"/timing.js": "timing.js", "/view.js": "view.js", "/panel.js": "panel.js", "/style.css": "style.css", "/mark.svg": "mark.svg"}
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		secure(w)
		// OBS injects Custom CSS into its own source. Keep the script policy
		// unchanged, and allow that styling only on the video endpoint.
		if r.URL.Path == "/obs" {
			policy := w.Header().Get("Content-Security-Policy")
			w.Header().Set("Content-Security-Policy", strings.Replace(policy, "style-src 'self'", "style-src 'self' 'unsafe-inline'", 1))
		}
		origin := r.Header.Get("Origin")
		if r.Host != uiHost || (origin != "" && origin != "http://"+uiHost) ||
			r.Header.Get("Sec-Fetch-Site") == "cross-site" {
			http.Error(w, "Local access only", 403)
			return
		}
		if strings.HasPrefix(r.URL.Path, "/local/") {
			if r.Header.Get("X-May-Local") != "1" || (r.URL.Path != "/local/control" && r.URL.Path != "/local/view") {
				http.Error(w, "Local UI only", 403)
				return
			}
			h.api(w, r, "")
			return
		}
		file, found := files[r.URL.Path]
		if !found || r.Method != "GET" {
			http.NotFound(w, r)
			return
		}
		b, err := web.ReadFile("web/" + file)
		if err != nil {
			http.NotFound(w, r)
			return
		}
		ext := file[strings.LastIndex(file, "."):]
		kind := map[string]string{".js": "text/javascript", ".svg": "image/svg+xml", ".css": "text/css", ".html": "text/html"}[ext]
		w.Header().Set("Content-Type", kind+"; charset=utf-8")
		_, _ = w.Write(b)
	})
}
