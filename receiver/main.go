// Cloud Relay only coordinates two WebRTC peers. It never parses an avatar or decodes media.
package main

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"embed"
	"encoding/hex"
	"errors"
	"flag"
	"fmt"
	"io"
	"log"
	"math/big"
	"net"
	"net/http"
	"net/netip"
	"os"
	"os/exec"
	"os/signal"
	"runtime"
	"sort"
	"strings"
	"time"
)

//go:embed web/*
var web embed.FS

const uiHost = "127.0.0.1:58641"
const phonePort = "58642"

func private(s string) bool {
	a, err := netip.ParseAddr(s)
	return err == nil && a.Is4() && a.IsPrivate()
}
func interfaces() []string {
	var ips []string
	all, _ := net.Interfaces()
	for _, n := range all {
		if n.Flags&net.FlagUp == 0 || n.Flags&net.FlagLoopback != 0 || n.Flags&net.FlagPointToPoint != 0 {
			continue
		}
		addrs, _ := n.Addrs()
		for _, a := range addrs {
			ip, _, _ := net.ParseCIDR(a.String())
			if private(ip.String()) {
				ips = append(ips, ip.String())
			}
		}
	}
	// Prefer common home Wi-Fi subnets over virtual adapters.
	score := func(ip string) int {
		if strings.HasPrefix(ip, "192.168.") {
			return 0
		}
		if strings.HasPrefix(ip, "10.") {
			return 1
		}
		return 2
	}
	sort.SliceStable(ips, func(i, j int) bool { return score(ips[i]) < score(ips[j]) })
	return ips
}

func identity(ip string) (tls.Certificate, string, error) {
	key, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		return tls.Certificate{}, "", err
	}
	now := time.Now()
	serial, err := rand.Int(rand.Reader, new(big.Int).Lsh(big.NewInt(1), 127))
	if err != nil {
		return tls.Certificate{}, "", err
	}
	cert := &x509.Certificate{SerialNumber: serial, Subject: pkix.Name{CommonName: "Cloud Relay (LAN)"},
		IPAddresses: []net.IP{net.ParseIP(ip)}, NotBefore: now.Add(-24 * time.Hour), NotAfter: now.Add(30 * 24 * time.Hour),
		KeyUsage: x509.KeyUsageDigitalSignature, ExtKeyUsage: []x509.ExtKeyUsage{x509.ExtKeyUsageServerAuth}}
	der, err := x509.CreateCertificate(rand.Reader, cert, cert, &key.PublicKey, key)
	if err != nil {
		return tls.Certificate{}, "", err
	}
	hash := sha256.Sum256(der)
	return tls.Certificate{Certificate: [][]byte{der}, PrivateKey: key}, hex.EncodeToString(hash[:]), nil
}

func server(handler http.Handler) *http.Server {
	return &http.Server{Handler: handler, ReadHeaderTimeout: 4 * time.Second, ReadTimeout: 6 * time.Second,
		WriteTimeout: 8 * time.Second, IdleTimeout: 20 * time.Second, MaxHeaderBytes: 8192,
		ErrorLog: log.New(io.Discard, "", 0)}
}

var trayLoop func(func() error, chan struct{}) error
var showError = func(err error) { fmt.Fprintln(os.Stderr, err) }

func openDashboard() {
	cmd := exec.Command("rundll32.exe", "url.dll,FileProtocolHandler", "http://"+uiHost+"/")
	if err := cmd.Start(); err != nil {
		showError(errors.New("Open http://" + uiHost + "/ in your browser."))
		return
	}
	go cmd.Wait()
}
func run() error {
	ip := flag.String("lan", "", "IPv4 address of the PC's private LAN adapter")
	noBrowser := flag.Bool("no-browser", false, "do not open the local dashboard")
	loop := flag.Bool("test-loopback", false, "isolated emulator/test mode, bind to localhost only")
	list := flag.Bool("list", false, "list private addresses and exit")
	measure := flag.Bool("measure", false, "opt in to sampling visible diagnostic time strips in the local Browser Source")
	flag.Parse()
	ips := interfaces()
	if *list {
		for _, addr := range ips {
			fmt.Println(addr)
		}
		return nil
	}
	if *loop {
		*ip = "127.0.0.1"
	} else {
		if *ip == "" && len(ips) > 0 {
			*ip = ips[0]
		}
		if !private(*ip) {
			return errors.New("connect to a private IPv4 LAN first, then retry")
		}
	}
	cert, fp, err := identity(*ip)
	if err != nil {
		return err
	}
	ui, err := net.Listen("tcp4", uiHost)
	if err != nil {
		return fmt.Errorf("dashboard: %w", err)
	}
	defer ui.Close()
	phone, err := tls.Listen("tcp4", net.JoinHostPort(*ip, phonePort), &tls.Config{
		MinVersion: tls.VersionTLS12, Certificates: []tls.Certificate{cert},
	})
	if err != nil {
		return fmt.Errorf("phone: %w", err)
	}
	defer phone.Close()
	hub := newHub(*ip, fp, *loop)
	hub.measure = *measure
	errs := make(chan error, 2)
	go func() { errs <- server(hub.local()).Serve(ui) }()
	go func() { errs <- server(hub.mobile()).Serve(phone) }()
	fmt.Printf("Cloud Relay 0.1.0   |   Phone %s:%s\nDashboard   http://%s/\nOBS source  http://%s/obs\nQuit from the dashboard or notification area.\n", *ip, phonePort, uiHost, uiHost)
	if len(ips) > 1 {
		fmt.Println("Available LAN addresses:", strings.Join(ips, ", "), "(select with -lan)")
	}
	if !*noBrowser && runtime.GOOS == "windows" {
		openDashboard()
	}
	interrupt := make(chan os.Signal, 1)
	signal.Notify(interrupt, os.Interrupt)
	defer signal.Stop(interrupt)
	wait := func() error {
		select {
		case err := <-errs:
			return err
		case <-interrupt:
			return nil
		case <-hub.quit:
			return nil
		}
	}
	if trayLoop != nil && !*loop {
		return trayLoop(wait, hub.quit)
	}
	return wait()
}
func main() {
	if err := run(); err != nil {
		if len(os.Args) > 1 {
			fmt.Fprintln(os.Stderr, err)
		} else {
			showError(err)
		}
		os.Exit(1)
	}
}
