# VRM interoperability in 0.1.0

Cloud Relay reads a single local binary glTF 2 file with one embedded buffer and exactly one of the [VRMC_vrm 1.0](https://github.com/vrm-c/vrm-specification/blob/master/specification/VRMC_vrm-1.0/README.md) or [VRM 0.x](https://github.com/vrm-c/vrm-specification/blob/master/specification/0.0/README.md) extensions. It implements the subset below in Java and GLES 2.0. There is no Unity installation, export service, shader loader, script runtime or asset download on import.

| Part | Behavior |
|---|---|
| Geometry | TRS or affine nodes, active scene, triangle lists, indexed and non-indexed, interleaved streams, sparse accessors, position, normals, two UV sets, color, four joint influences. Batches remap at most 28 joints at a time. |
| Skeleton | Validates required [humanoid bones](https://github.com/vrm-c/vrm-specification/blob/master/specification/VRMC_vrm-1.0/humanoid.md) and ancestry. Supports inverse binds, neutral arm drop, upper body, head, neck and eye rotations. The [forward axis changes between VRM versions](https://vrm.dev/en/vrm1/changed/). |
| Face | Position targets for blink, per-eye blink, aa, smiles, surprise, relaxed and gaze presets when available. Legacy A, Blink_L/R, Fun, Joy and Surprised are mapped. Binary and common suppression flags are supported. |
| Motion | Damped length-constrained spring segments for hair and accessories. Optional effects switch. Simplified model-space gravity and damping. |
| Surface | Embedded PNG and JPEG, base color, alpha cutout and blend, culling, UV transform and adjustable directional toon shading. Lighting is an approximation. |
| Limits | No Draco, meshopt, external URL, file references, KTX, animation playback, tangent-space normal map, MToon-specific passes, outline, dynamic UV, material morphs, custom constraints, collision, arbitrary expressions or full retargeting. Transparent order follows the file within its alpha class. Some rigs will clip, darken, or move differently than in the author's viewer. |

## Import limits

Size is capped at a quarter of the heap class, with a 20 MiB floor, 28 MiB ceiling on small heaps and 64 MiB ceiling otherwise. JSON is capped at 3 MiB, depth 40 and 250,000 structural tokens. The importer rejects invalid bounds, duplicate parents, cycles and missing required bones. Source limits include 1,024 nodes, 96 levels, 64 meshes, 1,024 primitives, 64 skins, 256 joints per skin, 128 materials and 96 embedded images. An image can be at most 4096 on either side and 16 MiB encoded. A sampler never loads a URL. Limit displayed metadata names to 48 code points.

| Resource | Low RAM / heap ≤160 MiB | Standard |
|---|---:|---:|
| Triangles | 90,000 | 200,000 |
| Vertices after splitting | 100,000 | 235,000 |
| Expanded expression vertices | 300,000 | 850,000 |
| Largest texture | 1024 | 2048 |
| Total decoded base-color pixels | 3 million | 5 to 19 million by quality |

These are protective upper bounds, not guaranteed capacities. A driver can reject a smaller model. The app may downsample the largest textures further. For best results use a single VRM with modest triangle counts, 1K base textures and well-defined facial morphs. Use only models you have rights to use. Model permission metadata is not an automatic grant for a performance or redistribution.

## Tiếng Việt

Vào Thư viện, chọn Nhập rồi chọn **một tệp .vrm** có hình ảnh PNG hoặc JPEG nhúng sẵn. Máy tạo bản sao riêng, không cần lưu quyền truy cập bộ nhớ. Cần đủ xương humanoid và thông tin phiên bản. Nếu ứng dụng từ chối, hãy thử xuất lại ở dạng glTF nhị phân không nén hình học, giảm số tam giác và dùng texture 1K. Khi thiếu dữ liệu biểu cảm, avatar chỉ thực hiện được các chuyển động đã có trong tệp. Vật lý tóc, chuyển động mắt và ánh sáng là bản rút gọn. Chưa hỗ trợ va chạm, material morph, UV động hay đầy đủ MToon. Kiểm tra điều khoản của từng avatar trước khi phát sóng hoặc chia sẻ.
