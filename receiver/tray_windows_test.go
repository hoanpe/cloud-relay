package main

import (
	"testing"
	"time"
)

func TestWindowsTrayLifecycle(t *testing.T) {
	quit := make(chan struct{}, 1)
	started := make(chan struct{})
	done := make(chan error, 1)
	go func() {
		done <- trayLoop(func() error { close(started); <-quit; return nil }, quit)
	}()
	select {
	case <-started:
		quit <- struct{}{}
	case <-time.After(10 * time.Second):
		t.Fatal("tray did not start")
	}
	select {
	case err := <-done:
		if err != nil {
			t.Fatal(err)
		}
	case <-time.After(10 * time.Second):
		t.Fatal("tray did not quit")
	}
}
