# Verification guide

This is a developer workflow. The streaming quick start is in [English](install.md) and [Vietnamese](install.vi.md). Work on a dedicated test device with USB debugging authorized by its owner. Confirm the target before any install. Leave ordinary OBS profiles and other people's devices alone.

## Checks without a user session

Run from the repository root in PowerShell with the [pinned tools](build.md).

```powershell
npm ci
node tests/verify-samples.mjs
node tests/timing.mjs
Push-Location receiver
go test ./...
go vet ./...
Pop-Location
Push-Location android
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
Pop-Location
$apk = 'android/app/build/outputs/apk/debug/app-debug.apk'
node tools/audit-apk.mjs $apk
apksigner.bat verify --verbose $apk
```

For the optional external VRM 1.0 CPU checks, set `MAY_VRM_SPEC_SAMPLES` to the absolute samples directory of [VRM Consortium revision 94e82dd](https://github.com/vrm-c/vrm-specification/tree/94e82dd346fa6cf0337c4421728640e5252dd38e/samples) before running the unit suite. The normal checkout excludes these fixtures. The independent three-vrm structural test creates no PC GL context, replaces texture loading with empty objects and evaluates no avatar animation. Android exercises real textures.

The APK audit checks final DEX exclusions, the pinned task model, ABI pairs, 64-bit native alignment, SDK values, manifest permissions and APK alignment. Verify the signature separately. Run `node tests/dashboard.mjs` with Chrome installed and an idle local receiver. It checks both languages at desktop and narrow widths and masks sensitive fields in its own output.

## Device checks

```powershell
adb -d install -r -t android/app/build/outputs/apk/debug/app-debug.apk
adb -d install -r -t android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w -e graphics yes dev.mayrelay.test/dev.mayrelay.model.DeviceTest
```

The runner uses its own test directory and preferences. It verifies packaged previews, actual imports and low-resolution reopening, renaming, isolation of settings, deletion, rollback and cleanup. The graphics option renders to a pbuffer on the device, compares pixels of the idle and moved sample and checks GL errors. It does not validate the appearance of every expression. If an independently permitted VRM 1.0 fixture has been staged at `cache/may-test-vrm1.vrm` **inside the debug app**, add `-e vrm1 yes` to include one static GPU test. The separate `-e graphics yes -e thumbnail yes` run writes the packaged CC0 robot's idle preview to private cache and exits before ordinary import checks. That mode does not save a camera frame.

Manually verify camera consent and denial, neutral calibration, blink, turn, mouth and lost/recovered tracking, live 2D/3D switching, document picker, wrong/expired codes, stopping, orientation, process lifecycle and reconnect. Record what was actually done. Skip unavailable tests explicitly.

## Short controlled signaling outage

Stop the regular receiver first. From `receiver`, with OBS or the local preview ready, run the test server in the foreground.

```powershell
$env:MAY_MANUAL_RECOVERY = 'yes'
try { go test -count=1 -timeout=240s -run '^TestManualNetworkRecovery$' -v . }
finally { Remove-Item Env:MAY_MANUAL_RECOVERY }
```

Open the dashboard in the same PC, pair and approve a test phone. The test interrupts its own real HTTPS polls for 12 seconds, then checks whether the same approved session negotiates a new media peer with advancing decode counts. It uses neither a firewall rule nor a Wi-Fi toggle. It cannot demonstrate recovery from every radio outage or IP change. The fault code is in a Go test file excluded from normal builds.

## Local frame and timing audit

1. Use an isolated OBS scene with a single visible Browser Source, no other input and audio disabled. An optional helper targets a fresh extracted OBS zip folder. Run `node tools/obs-lab.mjs <fresh-obs-directory> 720 30 off`, review the settings and Lua script, and start that copy in portable mode with the MayLab profile and collection. The last argument controls browser acceleration. Keep its files separate from a normal install.
2. For a live avatar leave Frame test off. Start the receiver with `-measure`, enable the diagnostic strip in phone Stats, pair and verify the device. The strip becomes part of the video. Keep the stream private. Frame test instead uses a visually distinct moving pattern and counter.
3. Record locally. In the lab profile only, a file named `record.txt` containing the number of seconds from 1 to 180 under `may-lab` requests a bounded recording. Confirm the active source is the intended avatar before writing it. The Lua script logs aggregate OBS ticks. Preserve any rendering lag and encoding skip lines.
4. Run `node tools/frame-audit.mjs recording.mkv out/frames.csv` with ffprobe and FFmpeg on PATH. Counts come from the visible phone-rendered counter. A repeated value is a duplicate. A forward gap counts skipped IDs. An unreadable code, reset, packet loss, OBS lag and a decoder drop have separate meanings. Different source and output rates will skip IDs even without network loss. A new ID can appear over an idle avatar.
5. In parallel run `node tools/measure.mjs 45 out/timing` for a short observation. For longer tests use `node tools/soak.mjs 1200 out/phone-session --stop-test` with an unused output prefix and a single USB phone. This reads debug-only numeric cache files and loopback viewer statistics. It writes relative times. With the explicit flag it stops only the same test app PID at exit. Keep the phone visible and monitor temperature, charge and the camera indicator. The tool stops early on missing measurements, sustained receiver backlog, high thermal pressure, low charge or lost video. Those guard thresholds are test choices, not safe operating limits. End the pairing in the PC dashboard when finished.
6. Disable the strip and restart the ordinary receiver after testing. For sharing, export video-only copies, remove paths and metadata, inspect the frames, remove private information and get the owner's approval.

### Method and uncertainty

The central row carries the low 24 bits of the frame ID, four checksum bits and framing bits. The other rows encode the render timestamp and timing quality. Android samples a local HTTPS poll using elapsed realtime and a PC wall-clock timestamp. It selects the least round-trip time in a rolling window, maps the render clock to a midpoint estimate and rejects stale clock data. Browser code compares the strip to the WebRTC video's [expected display time](https://developer.mozilla.org/en-US/docs/Web/API/HTMLVideoElement/requestVideoFrameCallback). The half-width estimate is half the selected round trip rounded up plus 2 ms for rounding. Timer jitter, hardware pipeline uncertainty, clock drift and physical display latency remain outside this estimate.

For camera input with an Android REALTIME sensor timestamp, the sampler adds the age of the latest pose source at render time. With other timestamp sources it reports acquisition-to-browser separately. Missing or invalid ages are excluded from camera figures. Long pose holds and sampling phase influence the numbers. First-observed estimates group adjacent samples within 2 ms of the same estimated source timestamp. Reading probes less often than the video frame rate can miss the first displayed frame. The measurement omits the physical display, motion onset, smoothing response, OBS final composition, stream encoding and viewer playback. An optical camera observing both the originating motion and visible output would be needed to measure that entire path. Never substitute RTP RTT for that test.

The optional browser strip reader performs sparse readback, capped more aggressively above 720p. This costs PC resources. Readback is off in a normal run. Report the configuration. WebRTC processing time is a delta of totalProcessingDelay divided by decoded frames. Buffer time uses jitterBufferDelay and jitterBufferEmittedCount deltas. These can overlap. [WebRTC statistics definitions](https://www.w3.org/TR/webrtc-stats/) describe the counters.

## Reporting

Separate physical devices, emulators and simulations. State model, OS, ABI, build, avatar, input state, encoder identity, media dimensions, receiver and OBS settings. Include wall duration and counter spans. Phone snapshots occur about every five seconds. The PC poll can repeat statistics between updates. Prefer deltas over elapsed time to estimate average throughput, and disclose resets and gaps. The first and last samples need not coincide. Device thermal status and battery temperature are different signals. USB power invalidates an unplugged energy estimate.

Game A/B/C benchmarking was deferred at the owner's request. No result here proves PC savings or game FPS impact.
