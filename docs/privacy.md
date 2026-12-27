# Data flow, privacy and trust

Cloud Relay needs no account. Use it only with a trusted PC and a private network. The phone and the local browser are the two WebRTC peers.

## Phone

- The app asks for CAMERA on explicit tracking activation. It also declares INTERNET and ACCESS_NETWORK_STATE. There is no microphone, screen projection, photo library, contacts, location or broad storage permission. No audio track is created.
- Camera2 provides YUV frames to the tracking worker. Local MediaPipe inference outputs a transient pose. The tracking adapter smooths it and supplies 2D or 3D parameters. The camera image never becomes a GLES avatar texture or a WebRTC capture source. The outgoing texture is the avatar, opaque backdrop and any deliberately selected diagnostics.
- Camera image buffers and pose data live in process memory. No feature writes face photos, a face video or a landmark file. The diagnostic strip can expose sample age and whether a recent tracking timestamp was available. Disable it outside testing. Avatar animation itself can convey a person's actions or expressions.
- Selected content URIs are read locally into bounded internal copies. The file picker asks providers for local files. The external provider controls how a selection is supplied. Imports use random internal names and do not persist document permissions. The app stores private images of rendered imported avatars for previews, model files and preferences. Removing an imported copy leaves its source untouched. Automatic app backup is disabled.
- Turning on the strip enables a private, rotating cache file, `may-timing.csv`. It contains relative times, model format, performance, battery readings and tracking status, with no face pixels, coordinates, PIN, peer address or avatar name. It can persist after turning the strip off. Clear app cache to remove it. Debug logs can include hardware and connection state. Do not share unreviewed logs.
- Leaving the app stops the camera and media link. A camera permission grant alone never starts the camera after relaunch. The prototype is debug-signed. Use trusted ADB hosts only, disable debugging when finished, and keep private avatars off untrusted devices.
- The build requests pinned external artifacts and a model during first compilation. Remote logging and transport classes are removed from the packaged Java dependency. A static APK audit cannot establish all native behavior. No independent network trace or full third-party binary audit is claimed.

## Local control and transport

| Endpoint | Scope | Purpose |
|---|---|---|
| `http://127.0.0.1:58641/` | Loopback | Dashboard and local POST control |
| `/obs`, `/monitor` | Same loopback origin | OBS and fallback video peers |
| `https://<private-ip>:58642/v1/pair` | Selected LAN adapter | One-time code and device label |
| `/v1/poll` | Same HTTPS connection scope | Ticket, session state, filtered SDP, clock and aggregate receive feedback |
| WebRTC UDP | Direct LAN host candidates, dynamic ports | DTLS-SRTP video and normal media feedback |

The PC makes a new self-signed identity at launch. Manual pairing pins the first certificate presented for the entered LAN IP within that session. The phone receives and checks the certificate before the two displayed codes are compared by the operator. A short numeric code is valid for two minutes. Five incorrect attempts cause a 30-second pause. Approve a pending request within 45 seconds, after comparing the device label and the ten displayed hexadecimal fingerprint characters. This is manual verification with first-contact trust. It does not replace a previously authenticated identity or a trusted LAN. Reject a mismatch and do not share the PIN.

The local control endpoint requires the loopback host and a custom header and restricts browser origins. Other programs running on the PC can still access local controls. LAN peers see the device's network address and the receiver sees the phone's manufacturer and model. Do not use a public network, open firewall ports globally, set up port forwarding, or share a dashboard screenshot. There is no STUN server, TURN relay, account service or cloud upload. WebRTC still performs direct ICE connectivity checks. The private IPv4 checks do not guarantee the physical location of a routed, tunneled or bridged peer.

A session has one phone and one viewer. The peer generation changes on reset or viewer handoff. An unresponsive viewer lease expires after 12 seconds. The released sender lease expires after 75 seconds without a poll. Android retries HTTP outages for roughly a minute and can rebuild a peer. Backgrounding, deliberate disconnection, PC process restart or lease expiration requires a new code. A remote disconnect cannot retract already recorded media.

The optional `-measure` mode samples a small numeric code inside the **received** video. The ordinary receiver uses standard WebRTC statistics. The Windows dashboard and receiver never accept a face mesh, rig or avatar file. OBS can save or publish what its operator configures. The OBS scene and PC microphone remain under the operator's control.

## Reporting

Do not post a secret, identifying screenshot, imported avatar or unreviewed diagnostic archive in a public issue. Use the private route described in [SECURITY.md](../SECURITY.md). See [license review](../THIRD_PARTY_NOTICES.md) and [testing](testing.md).
