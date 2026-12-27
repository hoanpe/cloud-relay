# Cloud Relay

[Download the experimental Android ARM64 APK and Windows x64 receiver](https://github.com/hoanpe/cloud-relay/releases/tag/v0.1.0-alpha.1). The APK uses a debug signature. Verify the checksums before installing.

[Tiếng Việt](README.vi.md) · [Setup](docs/install.md) · [Build](docs/build.md) · [Privacy](docs/privacy.md)

Render a VTuber avatar on Android and send the video to OBS on Windows over a local network. The phone tracks your face and renders the avatar. The Windows receiver pairs the devices and serves a local OBS Browser Source. No hosted website or streaming account is required.

## Try it

1. [Build the Android app and Windows receiver](docs/build.md). Use Android 11 or newer and a Windows x64 PC on the same trusted LAN.
2. Open the avatar library and choose a bundled sample. Enable the front camera for tracking.
3. Run **CloudRelay.exe** on Windows. Keep it running and open the [local dashboard](http://127.0.0.1:58641/).
4. Enter the displayed address and one-time code on the phone. Compare both verification strings before approving the connection.
5. In OBS add a Browser Source with `http://127.0.0.1:58641/obs`. Start at 1280 × 720 and 30 FPS. Match the Chroma Key filter to the background color in Studio.

Keep the pairing dashboard out of your stream. The [setup guide](docs/install.md) covers permissions, calibration and reconnecting.

## Bring your own avatar

- **2D** supports layered PNG packs in the [VStage format](docs/formats/).
- **3D** supports self-contained VRM 0.x and 1.0 avatars. A VRM is preferred when available.
- **ZIP** supports archives up to 512 MiB. The importer looks for VRM first, then rigged humanoid FBX. It can also find a single binary FBX inside some Unity packages. Keep the app open during local conversion.

FBX import is experimental. Texture matching depends on filenames. Unity shaders, scripts, animation clips and standalone Blender projects are unsupported. A ZIP may fit the archive limit and still exceed the device’s texture, geometry or memory limits.

## Development

The Android client lives in [android](android/) and the Go receiver in [receiver](receiver/). Run the [tests](docs/testing.md) before submitting changes. For import issues, include the phone model, Android version, file format and exact error. Keep pairing codes, private footage and third-party models out of public issues.

Original code is available under the [MIT license](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) for attribution and sample licenses. The Android application ID remains `dev.mayrelay` for upgrade compatibility.
