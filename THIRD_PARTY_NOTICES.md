# Cloud Relay 0.1.0 · Credits and redistribution notes

Mã nguồn và hai bộ ảnh 2D gốc của dự án dùng giấy phép MIT. Mỗi thành phần bên dưới có điều khoản riêng. Hai mẫu VRoid được tải về theo CC0. Không có quyền nào đối với avatar của người dùng được chuyển cho dự án.

The repository's [MIT license](LICENSE) covers original code and original artwork. Preserve the upstream notices with redistributed copies. Full texts live in [licenses](licenses/) and the avatar folders. In the Android app, go to Settings → About and licenses → Read licenses. The offline reader includes the mobile and sample terms. The Windows archive includes its own notices. External links below are references, never fetched at runtime.

## Artwork

- [Sương and Nắng](assets/samples/2d/LICENSE.txt) are original Cloud Relay layered sprites and previews, MIT. The app icon and interface symbols are also project artwork. Text uses system fonts.
- [HairSample_Female and HairSample_Male](assets/samples/3d/LICENSE.txt) are by VRoid Project, pixiv Inc. See [publisher statement](https://vroid.pixiv.help/hc/en-us/articles/4402614652569-Do-VRoid-Studio-s-sample-models-come-with-conditions-of-use), [CC0 1.0 text](assets/samples/3d/CC0-1.0.txt) and [file hashes](assets/samples/3d/sources.json). Only joint bookkeeping has been normalized. VRoid and VRM names identify the source and file format. No endorsement is implied.
- [Cosmic Bot](assets/samples/3d/cosmic-bot.json), number 237 from [100Avatars R3](https://github.com/ToxSam/open-source-avatars/blob/main/data/projects.json), CC0 1.0. The packaged version adds one missing GLB alignment byte and updates lengths. [Artist and download details](assets/samples/3d/LICENSE.txt).
- The external VRM Consortium fixtures, user imports and manual test files are excluded from distributions. A license for one sample gives no rights to any other avatar.

## Android dependencies

| Component | Version and credits | Terms |
|---|---|---|
| WebRTC for Android | io.github.webrtc-sdk:android:150.7871.10. The WebRTC project authors and additional contributors | [WebRTC 3-clause BSD and component notices](licenses/webrtc-notices.md) from [the release tag](https://github.com/webrtc-sdk/android/blob/v150.7871.10/Licenses/WEBRTC.md). The [packaging repository](licenses/webrtc-sdk.txt) has separate MIT terms. |
| MediaPipe Tasks Core and Vision | 0.10.35, Google and the MediaPipe Authors | [Apache 2.0 and upstream UTF notices](licenses/apache-2.0.txt), [source](https://github.com/google-ai-edge/mediapipe/tree/v0.10.35) |
| MediaPipe Face Landmarker | Google, float16 bundle v1, detector, landmarks, blendshapes and geometry data | [Apache 2.0](licenses/apache-2.0.txt). [Specific model response](https://github.com/google-ai-edge/mediapipe-samples/issues/407) and [redistribution guidance](https://github.com/google-ai-edge/mediapipe/issues/6434). [Pinned URL and hash](tools/pins.json). We ship the unmodified bundle inside the test APK. |
| Guava, failureaccess, listenablefuture empty compatibility artifact | Google, 27.0.1-android, 1.0.1, 9999.0-empty-to-avoid-conflict-with-guava | [Apache 2.0](licenses/apache-2.0.txt) |
| Flogger and System Backend | Google, 0.6 | [Apache 2.0](licenses/apache-2.0.txt) |
| AndroidX annotations | Android Open Source Project, 1.1.0 | [Apache 2.0](licenses/apache-2.0.txt) |
| JSR 305, Error Prone and J2ObjC annotations | FindBugs contributors and Google, 3.0.2, 2.2.0, 1.1 | [Apache 2.0](licenses/apache-2.0.txt) |
| Checker Framework compatibility annotations | 2.5.3 annotations only | [MIT option](licenses/checker-qual.txt) |
| Animal Sniffer annotations | Kohsuke Kawaguchi and codehaus.org, 1.17 | [MIT](licenses/animal-sniffer.txt) |
| Protocol Buffers Java Lite | Google, 4.26.1 | [BSD 3-clause](licenses/protobuf.txt) |

The build modifies two Android archives locally. It removes the WebRTC screen capturer and its nested callback. It removes the MediaPipe logging factory and remote logging classes and supplies a local factory selecting the upstream no-op logger. Google DataTransport is excluded. The native libraries, task data and other Java classes are retained. The exact changes are in [offline-tracking.gradle](android/app/offline-tracking.gradle). The third-party archives retain their own terms.

## Native library review

The WebRTC file is the complete upstream vendor notice bundle for the selected package. The [MediaPipe maintainer response](https://github.com/google-ai-edge/mediapipe/issues/6434) says that a release-specific component list and consolidated notices for earlier prebuilts are unavailable. We reviewed the [pinned workspace](https://github.com/google-ai-edge/mediapipe/blob/v0.10.35/WORKSPACE), Maven metadata, packaged classes and native library identifiers. The resulting additional notice set intentionally covers possible transitive components. Presence in this set does not prove a particular library is linked, nor does a version string embedded in JNI establish its exact build configuration.

- Google and contributors, [TensorFlow including Lite runtime notices](licenses/tensorflow.txt), [XNNPACK](licenses/XNNPACK.txt), [pthreadpool](licenses/pthreadpool.txt), [cpuinfo](licenses/cpuinfo.txt), [glog](licenses/glog.txt), [ruy](licenses/lite-ruy.txt), [FFT2D](licenses/lite-fft.txt), [FlatBuffers](licenses/flatbuffers.txt), Protocol Buffers, SentencePiece and Abseil. Apache 2.0 where applicable. Arm Ltd and contributors, [KleidiAI](licenses/kleidiai.txt) and Apache 2.0.
- Eigen contributors, [terms](licenses/eigen-readme.txt), [MPL 2.0](licenses/eigen-mpl.txt), [BSD](licenses/eigen-bsd.txt), [MINPACK](licenses/eigen-minpack.txt). [Upstream source](https://gitlab.com/libeigen/eigen). No project changes to Eigen source are distributed.
- OpenCV team and contributors, [OpenCV](licenses/opencv.txt). Additional notices for [PNG](licenses/libpng.txt), [WebP](licenses/libwebp.txt), [OpenJPEG](licenses/openjpeg.txt), [TIFF](licenses/libtiff.txt), and the JPEG, zlib and libc++ entries in the WebRTC bundle.
- [Notice provenance and hashes](licenses/sources.json) accompany the texts. The audit is incomplete for the exact native transitive set. Review that gap, source availability and codec licensing for the intended distribution before a public binary release. No patent rights beyond the applicable licenses are asserted.

## Windows and development

- The Windows tray uses [energye/systray v1.0.3](https://github.com/energye/systray) under [Apache 2.0](licenses/systray.txt).
- The receiver uses the Go 1.26.12 standard library and its vendored Go packages, including applicable x/crypto, x/net, x/sys and x/text components. Their license texts match [the Go license](licenses/go.txt). See also the [Go patent grant](licenses/go-patents.txt). The browser or OBS provides its own media engine.
- The repository includes the Gradle 8.13 wrapper, [license](licenses/gradle-license.txt) and [distribution notice](licenses/gradle-notice.txt). Build tools are installed separately. The project does not redistribute the Android SDK, JDK, OBS, FFmpeg, Chrome, the npm installation, the development Go toolchain or a Unity or Live2D runtime.
- Exact JavaScript development dependencies, versions, integrity hashes and package license identifiers are in [package-lock.json](package-lock.json). The Android offline FBX converter bundles parts of [Three.js 0.188.0](licenses/three-js.txt) and [fflate 0.8.4](licenses/fflate.txt), both MIT. Other JavaScript tools run during development only. Independent three-vrm validation is CPU-side and creates no PC avatar rendering path in the product.
