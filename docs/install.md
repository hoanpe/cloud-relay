# First session on Android and Windows

[Tiếng Việt](install.vi.md) · [Overview](../README.md) · [Build](build.md)

## Prepare the avatar

1. Pick an Android 11 or newer phone and a Windows x64 PC with OBS Browser Source. Join the same trusted private IPv4 LAN. An Ethernet connection to the PC can help. Guest networks often isolate clients.
2. Verify the supplied SHA-256 checksums. Use the arm64-v8a APK on 64-bit ARM Android, or the universal APK if uncertain. The test APK uses a debug signature. Allow installation only from a source you trust. Android requires the same signing key for updates. Preserve originals before uninstalling, which removes the app's private copies.
3. Open Library, choose a 2D or 3D avatar and return to Home. Try Sương in Eco on a low-memory phone. Cosmic Bot is the lightweight 3D sample. The two hair samples have eye bones and secondary movement.
4. Turn on the camera and grant camera permission yourself. Face the front camera in even light. When the status shows a face, open Studio → Face, keep eyes open and mouth closed and calibrate the neutral pose. Recalibrate after repositioning the phone or restarting tracking.
5. Adjust sensitivity and smoothing. Higher smoothing trades speed for stability. Try the manual expressions, then select Auto for normal tracking. The avatar eases back to rest on loss. The camera may stay off for button-driven expressions.
6. Frame the subject in Studio → Camera. Adjust lighting and secondary motion on 3D models. In Backdrop, choose a color absent from the avatar. Default green is `#00ED44`, blue is `#005AFF` and the custom field accepts `#RRGGBB`. The portrait preview can be cropped. Check the outgoing 16:9 composition in OBS.

## Start the video

1. Unzip the Windows package. Run `CloudRelay.exe`. Click the cloud icon in the system tray to reopen the dashboard. Right-click it to quit. Check the overflow menu by the clock if the icon is hidden. The local [dashboard](http://127.0.0.1:58641/) opens in your browser. If Windows prompts, allow the app only on a trusted private network. Do not forward ports or expose it to the Internet.
2. In Connect on the phone, enter the PC's displayed address and six-digit code. It expires in 120 seconds and is consumed on use. This version uses a number for pairing.
3. Compare all five pairs of characters on the two displays and verify the device. Approve the corresponding pending request within 45 seconds. Decline if anything differs. Keep the dashboard and code out of stream captures.
4. Open the PC preview or add the OBS source below. Only one consumer receives the video and OBS has priority. Keep the Android app visible for automatic retry after short interruptions. Pair again after restarting the PC receiver or when the session expires.

## Set up OBS

- Add a [Browser Source](https://obsproject.com/kb/browser-source) on the same PC. Leave Local file off. Paste `http://127.0.0.1:58641/obs`. Keep the dashboard and the phone screen out of your scene.
- Start at 1280 × 720, 30 FPS with Balanced. Eco sends 854 × 480 at 30 FPS and 360p uses 640 × 360. Start with the game's normal canvas and adjust the **source** size. A smaller source can reduce composition cost while still requiring full-resolution video decode.
- Add [Chroma Key](https://obsproject.com/kb/chroma-key-filter) to the source. Use the exact custom color from Studio. Increase similarity just enough to remove the backdrop, then adjust smoothness and spill. Look for cutouts around eyes, hair and clothing in motion. Video has an opaque background. No alpha channel is sent.
- Use your PC microphone. Record a short spoken sample and compare mouth movement to sound. When audio leads, increase the mic's **Sync Offset** in **Advanced Audio Properties** by the measured difference in milliseconds. If video leads, reduce an existing audio delay or use a Render Delay filter on the video. Recheck after changing quality. RTT is a round trip and cannot set this offset.
- Tap the FPS badge on Android to inspect statistics. Leave the diagnostic strip **off** for regular use. The frame test in Settings replaces avatar video with a moving pattern.
- Disconnect on Android, then Quit in the Windows dashboard. Backgrounding Android stops tracking and transmission. Opening the document picker can end a session.

## Library and support

Import a local [PNG and JSON pack](formats/sprites.md) or [binary VRM](formats/vrm.md). The library holds up to 64 imports. Use each card's menu to rename it or remove an imported copy. Packaged samples are protected. Frame, lighting, effects and background settings belong to each model. Sensitivity, smoothing and video quality are shared. Keep your originals elsewhere and check the creator's terms before streaming.

| Symptom | Action |
|---|---|
| PIN rejected or receiver unreachable | Use the latest code. Five wrong attempts trigger a 30-second pause. Run `CloudRelay.exe -list` then `CloudRelay.exe -lan <IPv4>` to choose the right interface. Use a private IPv4 address. |
| Paired but blank | Check source visibility, URL, and whether another source owns the session. Open the same PC's preview before opening OBS to isolate a source issue. |
| Black or slow Browser Source | Lower phone quality and OBS dimensions. On older Intel HD drivers, try disabling browser hardware acceleration and restarting OBS after stopping any live output. |
| Slow decode or accumulating lag | Select Auto or try Balanced or Eco. Reduce bitrate on weak Wi-Fi. Inspect incoming FPS, decode delay and OBS Stats separately. |
| No face | Check permission, Android camera privacy toggle, lighting, distance and other camera apps. Try disabling Prefer low latency and restarting tracking. |
| Rejected import | Try Eco and a smaller texture set. Check required bones and embedded resources. A validator pass alone cannot ensure rendering compatibility. |
| Heat or fast battery drain | Reduce screen brightness and FPS. Disable secondary motion and stop testing if heat continues to rise. The reported temperature is the battery sensor when available. |

See [privacy and networking](privacy.md) and [reporting issues](../CONTRIBUTING.md).
