# Layered 2D avatars · Gói avatar 2D

A **.vstage** is a ZIP with a UTF-8 [model.json](example-model.json) and flat PNG files at its root. Rename an ordinary .zip after creation. Choose all the files inside your folder when archiving. Do not add the parent folder, .DS_Store, thumbnail or license file to the ZIP. You can include author and license strings in the manifest. The examples under [assets/samples/2d](../../assets/samples/2d) are working archives. Extract either as a template or run `npm ci` then `node tools/make-sprites.mjs` in the repository root to rebuild both.

**Tiếng Việt.** Giải nén mẫu Sương hoặc Nắng, giữ tên các lớp và thay ảnh bằng PNG có kênh trong suốt. Sửa vị trí, kích thước và tên trong model.json. Chọn các tệp bên trong thư mục, nén ZIP rồi đổi phần mở rộng thành .vstage. Vào Thư viện, chọn Nhập và chọn tệp. Ứng dụng tạo bản sao trong bộ nhớ riêng. Xóa bản sao trên ứng dụng vẫn giữ tệp gốc. Cả hai mẫu được phép sửa và chia sẻ theo MIT, kèm thông báo bản quyền.

## Coordinates

- `format` must equal `mayrelay.sprite/1`. `name` is 1–48 Unicode code points after trimming. Avoid control and format characters.
- `size` is [width, height] in pixels. `pivot` is [x, y] in the same units. Start at the top left. Down and right are positive. At unit zoom the full canvas height fits the video. The neck is a useful pivot.
- The `layers` array draws back to front. Each entry has a `file`, a required `group`, a `rect` [left, top, width, height] inside the canvas and an optional `when` defaulting to `always`. PNG dimensions must equal the last two values. Export tightly cropped layers to save RAM.
- Mỗi lớp nằm trong khung hình, vẽ theo thứ tự từ sau ra trước. Gốc ở góc trên bên trái. `pivot` nên đặt gần cổ. `rect` lần lượt là trái, trên, rộng và cao. Rộng và cao phải trùng kích thước ảnh. L, R tính theo bên trái, phải **trên màn hình**.

| Group | Movement / Chuyển động |
|---|---|
| body | Shoulders and breath / Vai và nhịp thở |
| head, backHair, hair, pendant | Head, trailing hair and small accessories / Đầu, tóc sau, tóc trước và trang sức |
| face, brow | Face parallax and eyebrow height / Khuôn mặt và chân mày |
| eyeL, eyeR, pupilL, pupilR | Eyelids and gaze / Mắt và con ngươi |
| mouth | Height responds to jaw in talk state / Miệng mở theo hàm |

| when | Display / Hiển thị |
|---|---|
| always | Every frame / Luôn hiện |
| openL, openR, blinkL, blinkR | Open or closed, per eye / Mở hoặc nhắm từng mắt |
| neutral, smile, talk, blush | Closed mouth, smile, speaking or blush / Nghỉ, cười, nói hoặc ửng má |

## Limits / Giới hạn

Maximum archive 16 MiB, sum of expanded entries 24 MiB, manifest 64 KiB and each PNG 8 MiB. Use 1–48 layers. A filename is 1–64 letters A–Z, a–z, digits, underscore or hyphen followed by .png. No paths, duplicate entries, missing references or unused PNGs. Each dimension is 1–2048. Sum width × height over every layer, including repeated images. The bound is 6 million pixels on low-memory devices and 14 million otherwise. The quality profile may downsample textures during decode. Invalid data is refused. Model code, arbitrary shader programs, tracking data, audio and network URLs have no execution or fetch mechanism.

Tên ảnh dùng chữ Latin không dấu, số, gạch ngang hoặc gạch dưới, đuôi .png viết thường. Tối đa 48 lớp, 2048 pixel mỗi chiều. Tổng diện tích lớp tối đa 6 triệu pixel trên máy ít RAM và 14 triệu trên máy khác. Không thêm tệp thừa, đường dẫn hay mã chạy. Tệp nén tối đa 16 MiB, giải nén tối đa 24 MiB.
