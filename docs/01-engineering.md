# Engineering decision record · 2026-12-26

## Constraints and initial evidence

The Android app owns capture, tracking, avatar state, drawing and video encoding. A PC never needs a VRM loader, face packets or a 3D renderer. The only media track is the rendered video. The receiver coordinates pairing. A local Chromium or OBS Browser Source peer decodes the video. No microphone, user account, TURN service or Internet signalling endpoint is required.

The initial workspace was an empty Git repository without a remote. The build host reported Windows 10 Pro 22H2 x64, i5-2400, Intel HD Graphics driver 9.17.10.4459, about 8 GiB system RAM and 67 GiB free disk. Firmware virtualization and a running hypervisor both reported false. An existing third-party Android emulator was left untouched. No device appeared in `adb devices -l`. Unity, Android build tools and OBS were absent from the initial tool path. JDK, Git, Node and ADB were available. These observations are a development baseline, not supported-device specifications.

## Chosen stack

| Component | Pin or decision | Rationale |
|---|---|---|
| Android Java | Temurin 17.0.21.1+2, Java 17 source | Already installed. Android framework UI and Camera2, no extra UI runtime. |
| Android SDK | min 30, compile and target 36, Build Tools 36.0.0 | Android 11 baseline. No maxSdk. Review policy again immediately before Play submission. |
| Gradle / Android Gradle Plugin | 8.13 / 8.13.2 | Compatible with JDK 17 and API 36. |
| Unity / UniVRM / NDK | Not used | No Unity editor or licensed setup on host. No project-owned native compilation. JNI code comes from versioned AARs. |
| WebRTC | io.github.webrtc-sdk:android:150.7871.10 | Maintained Android distribution, hardware factory, software fallback, shared EGL textures, per-stream statistics. |
| MediaPipe | com.google.mediapipe:tasks-vision and tasks-core 0.10.35, Face Landmarker float16 v1 | Four ABI directories in core, no separate LiteRT runtime dependency. Version 1.5.0 dropped x86 and added LiteRT artifacts. Disable usage logging at build time. |
| Windows | Go 1.26.12 windows/amd64 | Single executable. Embed the local UI. No video transcoder or runtime install on the PC. |
| Development tools | Node 26.15.0, ADB 37.0.3 | Asset generation, protocol and manufacturing checks. No Node dependency at runtime. |

The [AGP compatibility table](https://developer.android.com/build/releases/agp-8-13-0-release-notes) supports this toolchain. The [Play target level page](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en) lists API 36 for new phone apps from 31 August 2026. Revisit [local network permissions](https://developer.android.com/privacy-and-security/local-network-permission) before moving to target 37. Current target 36 uses INTERNET. [16 KiB page support](https://developer.android.com/guide/practices/page-sizes) needs both ELF and APK checks.

## Why one native pipeline

A single GLES render surface, shared through WebRTC's SurfaceTextureHelper, gives a direct texture path to the phone preview and compatible MediaCodec encoders. Software encoding can still convert to I420. Camera2 data is only an input to the tracker. There is no screen recording API in the design. The lightweight path can draw a few textured quads without allocating the 3D rig or loading the tracker at startup. This choice reduces the number of mandatory runtimes and avoids a separate 32-bit app. It does not establish a CPU, RAM, battery or frame-rate advantage without measurements.

[UniVRM](https://github.com/vrm-c/UniVRM) is an established MIT Unity implementation. A native app instead requires a deliberately limited, documented implementation of [VRM](https://github.com/vrm-c/vrm-specification) over glTF. Scope interoperability claims to actual fixtures. No Cubism SDK, proprietary model, native asset script, external URI loader or downloaded shader is needed. [MediaPipe Face Landmarker](https://ai.google.dev/edge/mediapipe/solutions/vision/face_landmarker/android) provides common face parameters. Its [metrics notice](https://developers.google.com/edge/mediapipe/solutions/privacy) warrants removing the remote transport and selecting its bundled dummy logger. Audit each upgrade for changed behavior.

## Native libraries inspected before implementation

Measured with `node tools/check-elf.mjs <unpacked-aar>/jni`. Entries are uncompressed bytes / minimum PT_LOAD alignment in bytes.

| ABI | WebRTC | MediaPipe core |
|---|---:|---:|
| armeabi-v7a | 6,825,452 / 4096 | 7,405,024 / 16384 |
| arm64-v8a | 12,328,304 / 16384 | 10,533,656 / 16384 |
| x86 | 12,849,704 / 4096 | 14,961,392 / 16384 |
| x86_64 | 16,206,864 / 16384 | 13,032,744 / 16384 |

These are packaging facts. Runtime compatibility also depends on driver, CPU features, heap, camera, codec and OS. Keep 2D and 3D selectable and allow manual overrides regardless of SoC. Never infer hardware encoding from the advertised list alone.

## Gates

1. Build and exercise a numbered, moving test pattern through video encoding, signalling and a real receiver. Isolate any missing physical-device evidence.
2. Verify layered drawing, local import and face mapping independently and together.
3. Check model validation, skeletal rendering and expressions on both downloaded CC0 VRMs.
4. Integrate the bilingual controls and measure actual stats. Exercise link failure, recovery and resource release.
5. Audit release inputs, licenses and reproducibility. Publish nothing without owner approval. A blocked device run remains open even when software checks pass.

The test transport should work in an [OBS Browser Source](https://obsproject.com/kb/browser-source). Use an [OBS Chroma Key filter](https://obsproject.com/kb/chroma-key-filter) for removal. There is no claim of encoded alpha.
