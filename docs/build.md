# Build from source

[English](../README.md) · [Tiếng Việt](../README.vi.md) · [Tests](testing.md)

Use a clean checkout on Windows x64. The app and receiver are separate builds. End users do not need these tools. See [architecture choices](01-engineering.md) and [input hashes](../tools/pins.json).

## Android

Install Node.js 22+ with npm for the offline FBX converter. Use JDK 17, Android SDK Platform 36, Build Tools 36.0.0 and platform-tools. The recorded environment used Temurin 17.0.21.1+2, ADB 37.0.3, Android Gradle Plugin 8.13.2 and Gradle 8.13. No Unity, UniVRM, CMake or project-side NDK compilation is required. Install the SDK under its own terms and set `ANDROID_HOME` to the SDK root. Make JDK 17 the current `JAVA_HOME`. From the repository root in PowerShell run

```powershell
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\build-tools\36.0.0;$env:Path"
npm ci
Push-Location android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
Pop-Location
```

The default file `android/app/build/outputs/apk/debug/app-debug.apk` contains armeabi-v7a, arm64-v8a, x86 and x86_64. For a smaller arm64 test APK run the following from `android`. Copy each output before staging another variant, since they share the same filename.

```powershell
.\gradlew.bat :app:assembleDebug -PmayAbis=arm64-v8a
```

The first build needs HTTPS access to Gradle, Google Maven, Maven Central and the [pinned Face Landmarker asset](../tools/pins.json). The model is checked and cached under Gradle user home, outside the repo. The build fails on a model hash mismatch or unexpected class list. Later builds can use `--offline` when Gradle, plugins, dependencies and the model are cached. The source archive includes the licensed artwork. It contains neither an APK signing key nor a prebuilt MediaPipe or WebRTC archive. Newly generated local debug keys can change the APK signature and checksum. The procedure is for a rebuildable project. No byte-for-byte deterministic APK guarantee is given.

```powershell
adb -d install -r -t android/app/build/outputs/apk/debug/app-debug.apk
adb -d shell am start -n dev.mayrelay/.MainActivity
```

Use a single authorized USB device or explicitly select a test device. Confirm any OS install prompts locally. The camera permission belongs to the person operating the phone.

## Windows receiver

Use the Go 1.26.12 toolchain on Windows x64. The executable embeds its HTML, JavaScript, styles and icons. Go downloads the pinned systray dependency on first build. Omit -H=windowsgui for a console build with diagnostic output.

```powershell
New-Item -ItemType Directory -Force out | Out-Null
Push-Location receiver
go test ./...
go vet ./...
go build -trimpath -ldflags "-s -w -H=windowsgui" -o ..\out\CloudRelay.exe .
Pop-Location
.\out\CloudRelay.exe
```

Use `-list` for candidate adapters and `-lan <private IPv4>` to choose one. `-no-browser` disables opening the dashboard. The optional `-measure` and `-test-loopback` flags are for controlled developer tests. The latter selects loopback and the official emulator host alias. That path cannot substitute for physical LAN testing.

## Development and verification

Install Node 26.15.0 and run `npm ci` at the root for the test, evidence and preparation tools. The independent format loader parses metadata and rig structure without a display context. FFmpeg and ffprobe are required for video audits. A browser test uses Playwright Core with an installed Chrome browser. The test OBS profile requires a separate portable OBS distribution with obs-browser and Lua.

- [Device, browser and performance tests](testing.md)
- [Layer pack format](formats/sprites.md) and [VRM limits](formats/vrm.md)
- [Artwork origins](../assets/samples/3d/LICENSE.txt) and [component notices](../THIRD_PARTY_NOTICES.md)
- [Play target policy](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en) reviewed 26 December 2026. API 36 meets the currently stated phone-app target for new submissions. Recheck immediately before any submission, including [local network permissions](https://developer.android.com/privacy-and-security/local-network-permission) for a future change to target 37. This private test build is not a Play submission.

## Tóm tắt tiếng Việt

Cài JDK 17, Android SDK 36 và Build Tools 36.0.0, đặt biến môi trường rồi chạy các lệnh PowerShell ở trên. Lần dựng đầu cần mạng để lấy Gradle, thư viện và gói nhận diện đã ghim mã băm. APK thử nghiệm nằm trong thư mục debug. Tùy chọn `-PmayAbis=arm64-v8a` giảm dung lượng cho điện thoại ARM 64-bit. Mỗi máy dựng có thể tạo khóa debug khác nhau. Đừng gỡ ứng dụng cũ khi chưa sao lưu tệp gốc.

Phần Windows dùng Go 1.26.12 và đóng gói giao diện vào một tệp exe. Node chỉ phục vụ quy trình phát triển. Xem [cách cài và dùng OBS](install.vi.md) trước khi bắt đầu.
