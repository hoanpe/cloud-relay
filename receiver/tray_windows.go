package main

import (
	_ "embed"
	"syscall"
	"unsafe"

	"github.com/energye/systray"
)

//go:embed cloud.ico
var cloudIcon []byte

func init() {
	showError = func(err error) {
		caption, _ := syscall.UTF16PtrFromString("Cloud Relay")
		message, _ := syscall.UTF16PtrFromString(err.Error())
		syscall.NewLazyDLL("user32.dll").NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(message)), uintptr(unsafe.Pointer(caption)), 0x10)
	}
	trayLoop = func(wait func() error, quit chan struct{}) error {
		result := make(chan error, 1)
		systray.Run(func() {
			systray.SetIcon(cloudIcon)
			systray.SetTooltip("Cloud Relay - Click to open, right-click to quit")
			systray.AddMenuItem("Open dashboard", "").Click(openDashboard)
			systray.AddMenuItem("Quit Cloud Relay", "").Click(func() {
				select {
				case quit <- struct{}{}:
				default:
				}
			})
			systray.SetOnClick(func(systray.IMenu) { openDashboard() })
			systray.SetOnRClick(func(m systray.IMenu) { _ = m.ShowMenu() })
			go func() {
				result <- wait()
				systray.Quit()
			}()
		}, func() {})
		select {
		case err := <-result:
			return err
		default:
			return nil
		}
	}
}
