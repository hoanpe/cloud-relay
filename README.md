# Cloud Relay

[Download the experimental Android ARM64 APK and Windows x64 receiver](https://github.com/hoanpe/cloud-relay/releases/tag/v0.1.0-alpha.2). The APK uses a debug signature. Verify the checksums before installing.

[Tiếng Việt](README.vi.md) · [Setup](docs/install.md) · [Build](docs/build.md) · [Privacy](docs/privacy.md)

Render a VTuber avatar on Android and send the video to OBS on Windows over a local network. The phone tracks your face and renders the avatar. The Windows receiver pairs the devices and serves a local OBS Browser Source. No hosted website or streaming account is required.

## Try it

1. **Install Cloud Relay.** [Download the APK and Windows ZIP](https://github.com/hoanpe/cloud-relay/releases/tag/v0.1.0-alpha.2). Install the APK on an ARM64 phone running Android 11 or newer. Unzip the receiver on a Windows x64 PC with OBS Studio. Connect both devices to the same trusted network.
2. **Start the receiver.** Run **CloudRelay.exe**. It runs in the system tray without a console. Click the cloud icon to reopen the dashboard or right-click it to quit. If the dashboard doesn’t open automatically, visit [127.0.0.1:58641](http://127.0.0.1:58641/) on that PC.
3. **Test tracking.** On your phone, open **Library**, pick a sample avatar and enable the front camera. Grant camera access, then blink or turn your head to check that the avatar follows you.
4. **Pair the devices.** In **Connect** on the phone, enter the PC address and six-digit code shown on the dashboard. Approve on the PC only if the verification strings match. Keep the phone app open.
5. **Show the avatar in OBS.** On the same PC, choose **Sources → + → Browser**. Leave **Local file** unchecked, paste `http://127.0.0.1:58641/obs` into **URL**, set the size to **1280 × 720** and click **OK**.
6. **Remove the background.** In the OBS **Sources** panel, right-click the **Browser** source you added in step 5. Choose **Filters → Effect Filters → + → Chroma Key** and match the background color set in **Studio** on your phone.

Keep the pairing dashboard out of your stream. For calibration or connection issues, see the [setup guide](docs/install.md).

## Bring your own avatar

- **2D** supports layered PNG packs in the [VStage format](docs/formats/).
- **3D** supports self-contained VRM 0.x and 1.0 avatars. A VRM is preferred when available.
- **ZIP** supports archives up to 512 MiB. The importer looks for VRM first, then rigged humanoid FBX. It can also find a single binary FBX inside some Unity packages. Keep the app open during local conversion.

FBX import is experimental. Texture matching depends on filenames. Unity shaders, scripts, animation clips and standalone Blender projects are unsupported. A ZIP may fit the archive limit and still exceed the device’s texture, geometry or memory limits.

## Development

The Android client lives in [android](android/) and the Go receiver in [receiver](receiver/). Run the [tests](docs/testing.md) before submitting changes. For import issues, include the phone model, Android version, file format and exact error. Keep pairing codes, private footage and third-party models out of public issues.

Original code is available under the [MIT license](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) for attribution and sample licenses. The Android application ID remains `dev.mayrelay` for upgrade compatibility.
