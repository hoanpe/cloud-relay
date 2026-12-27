# Cloud Relay

[Tải bản thử nghiệm cho Android ARM64 và Windows x64](https://github.com/hoanpe/cloud-relay/releases/tag/v0.1.0-alpha.2). APK dùng chữ ký gỡ lỗi. Kiểm tra SHA-256 trước khi cài.

[English](README.md) · [Hướng dẫn](docs/install.vi.md) · [Biên dịch](docs/build.md) · [Quyền riêng tư](docs/privacy.md)

Điện thoại Android theo dõi khuôn mặt và dựng avatar 2D hoặc 3D. Máy Windows nhận video qua mạng nội bộ để đưa vào OBS. Bạn không cần thuê máy chủ hay mở trang web công khai.

## Bắt đầu

1. [Biên dịch ứng dụng và bộ nhận](docs/build.md). Dùng Android 11 trở lên và Windows x64 trên cùng mạng nội bộ tin cậy.
2. Chọn một mẫu trong Thư viện và bật camera trước.
3. Chạy **CloudRelay.exe** trên PC, mở [bảng điều khiển](http://127.0.0.1:58641/) và tìm biểu tượng đám mây ở khay hệ thống. Nhấp trái để mở lại bảng điều khiển, nhấp phải để thoát.
4. Nhập địa chỉ và mã dùng một lần trên điện thoại. So sánh chuỗi xác minh trên hai máy trước khi chấp nhận.
5. Thêm nguồn Trình duyệt trong OBS với địa chỉ `http://127.0.0.1:58641/obs`. Bắt đầu ở 1280 × 720, 30 FPS. Dùng Chroma Key để xóa màu nền đã chọn trong Studio.

## Nhập mẫu

Chọn **Thư viện → Nhập tệp**. Ứng dụng đọc gói 2D .vstage, VRM 0.x và 1.0, hoặc ZIP tối đa 512 MiB. Khi nhập ZIP, ứng dụng ưu tiên VRM rồi đến FBX có bộ xương người. Một số gói Unity có một FBX nhị phân cũng đọc được. Giữ ứng dụng mở trong lúc chuyển đổi.

Chuyển FBX vẫn đang thử nghiệm. Tên ảnh ảnh hưởng đến việc ghép màu. Hiệu ứng Unity, mã lệnh, đoạn hoạt ảnh và tệp Blender độc lập chưa được hỗ trợ. Model vẫn phải đáp ứng giới hạn bộ nhớ và độ phức tạp của máy.

Xem [giấy phép MIT](LICENSE) và [nguồn tài nguyên](THIRD_PARTY_NOTICES.md). Khi báo lỗi công khai, hãy bỏ mã ghép nối, ảnh cá nhân và model bạn không được phép chia sẻ.
