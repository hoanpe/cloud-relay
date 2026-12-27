# Cách dùng Cloud Relay trên Android và Windows

[English](install.md) · [Tổng quan](../README.vi.md) · [Bản dựng](build.md)

## Bắt đầu với một avatar

1. Dùng Android 11 trở lên, máy Windows x64 có OBS với nguồn Trình duyệt và một mạng LAN tin cậy. Kết nối PC bằng dây mạng nếu có thể. Wi-Fi khách có thể chặn các thiết bị nhìn thấy nhau.
2. Chọn APK phù hợp với ABI hệ điều hành. Ưu tiên arm64-v8a cho Android 64-bit ARM. Dùng bản đa ABI nếu chưa biết. Đây là APK thử nghiệm ký bằng khóa gỡ lỗi. Đối chiếu SHA-256 trong gói trước khi cài. Nếu cần, chỉ cho phép cài tệp từ nguồn bạn tin cậy trong lúc cài.
3. Mở **Thư viện**, chọn **2D** hoặc **3D**, rồi chạm một mẫu. Có thể thử Sương ở Eco trên máy ít RAM. Cosmic Bot là mẫu 3D nhẹ. Hai mẫu tóc của VRoid có chuyển động mắt và tóc phong phú hơn.
4. Chạm **Bật camera** ở Trang chủ và tự cấp quyền camera. Camera trước xử lý trên máy. Chỉ avatar hiện ra. Khi thấy trạng thái đã nhận khuôn mặt, nhìn thẳng, mở mắt và khép miệng. Trong **Studio → Khuôn mặt**, chọn **Hiệu chỉnh tư thế**. Hiệu chỉnh lại khi đổi tư thế đặt máy hoặc bật lại camera.
5. Chỉnh độ nhạy, làm mượt và thử các nét mặt. Mức làm mượt cao làm chuyển động chậm hơn. Chọn **Tự động** để trả quyền điều khiển biểu cảm cho tracking. Khi mất dấu, nhân vật dần trở về tư thế nghỉ. Bạn vẫn có thể dùng các nút biểu cảm khi tắt camera.
6. Dùng **Góc máy** để điều chỉnh khung. Mẫu 3D có thêm tùy chỉnh ánh sáng và chuyển động phụ. Trong **Phông nền**, chọn màu không trùng tóc hoặc quần áo. Mã mặc định là `#00ED44`, màu lam là `#005AFF`. Có thể nhập màu `#RRGGBB`. Khung cắt ở màn hình xem thử dọc có thể khác khung 16:9 truyền đi. Hãy xem nguồn OBS để chốt bố cục.

## Ghép với PC

1. Giải nén gói Windows và mở `CloudRelay.exe`. Bộ nhận chạy trong khay hệ thống. Nhấn mũi tên cạnh đồng hồ nếu biểu tượng đám mây bị ẩn. Nhấp trái để mở bảng điều khiển hoặc nhấp phải để thoát. Bảng điều khiển dùng [địa chỉ cục bộ](http://127.0.0.1:58641/). Nếu Windows hỏi về tường lửa, chỉ cho phép ứng dụng trên mạng riêng đáng tin cậy. Không mở cổng ra Internet.
2. Trong **Kết nối PC**, nhập IPv4 và mã sáu chữ số đang hiện trên PC. Mã dùng một lần trong 120 giây. Bản này dùng mã số. Không cần quét QR.
3. So sánh đủ năm cặp ký tự trên hai màn hình và kiểm tra thiết bị. Chỉ xác nhận đúng yêu cầu trong 45 giây. Khi có khác biệt, từ chối, kiểm tra mạng và đổi mã. Giữ kín mã và địa chỉ khi chia sẻ màn hình.
4. Có thể dùng cửa sổ xem thử trên PC trước khi thêm nguồn. Mỗi phiên có một người nhận. Nguồn OBS được ưu tiên. Sau khi mất kết nối tạm thời, giữ ứng dụng ở phía trước để thử nối lại. Sau khi ghép hết hạn hoặc khởi động lại bộ nhận, nhập mã mới.

## Đưa vào OBS

- Trong **Nguồn → + → Trình duyệt** trên cùng PC, bỏ chọn tệp cục bộ và dán `http://127.0.0.1:58641/obs`. Đừng đưa trang điều khiển hay màn hình điện thoại vào cảnh phát.
- Bắt đầu với 1280 × 720, 30 FPS và chế độ Balanced. Eco dùng 854 × 480, 30 FPS. Mức 360p dùng 640 × 360. Nguồn kích thước nhỏ có thể giảm tải ghép cảnh nhưng PC vẫn giải mã độ phân giải mà điện thoại gửi.
- Thêm bộ lọc **Chroma Key** vào nguồn. Chọn màu tùy chỉnh đúng mã ở Studio. Bắt đầu với độ tương đồng thấp rồi tăng đến khi phông biến mất. Chỉnh độ mịn và khử viền. Kiểm tra tóc, mắt và quần áo khi cử động. Luồng truyền nền màu đặc. Không có alpha thật.
- Dùng micro PC. Ghi thử một đoạn nói ngắn, kiểm tra khoảng cách giữa âm tiết và cử động miệng. Nếu tiếng đi trước hình, tăng **Độ lệch đồng bộ / Sync Offset** của micro trong **Thuộc tính âm thanh nâng cao** theo số mili giây đo được. Nếu hình đi trước tiếng, giảm độ trễ micro hoặc dùng bộ lọc **Render Delay** trên nguồn hình. Đo lại sau mỗi lần đổi cấu hình. RTT không thay thế phép đo này.
- Chạm chỉ báo FPS để xem số liệu. **Tắt Dải đo khung hình** khi phát thật. Nút kiểm tra khung hình trong Cài đặt đổi video sang mẫu thử. Đừng bật trong khi phát trực tiếp.
- Dùng **Ngắt kết nối** trước khi rời máy và **Thoát** trên PC khi xong. Chuyển ứng dụng Android ra nền sẽ dừng camera và đường truyền. Việc mở bộ chọn tệp cũng có thể ngắt phiên.

## Nhập và quản lý mẫu

Vào Thư viện và chọn nhập từ tệp cục bộ. Dùng [gói ảnh PNG + JSON](formats/sprites.md) hoặc [VRM nhị phân](formats/vrm.md). Giới hạn 64 bản nhập. Chạm menu của một thẻ để đổi tên hoặc xóa bản sao. Tệp gốc vẫn nằm ở nơi đã chọn. Mẫu đi kèm không thể xóa. Thiết lập khung hình, ánh sáng, hiệu ứng và nền được lưu riêng theo mẫu. Độ nhạy, làm mượt và chất lượng video dùng chung.

Không nhập mẫu chưa rõ nguồn gốc hay chưa được cấp quyền trình diễn. Giữ tệp gốc bên ngoài ứng dụng. Việc gỡ ứng dụng sẽ mất bản sao và thiết lập nội bộ. Khi Android báo chữ ký khác, hãy sao lưu dữ liệu trước, rồi dùng bản cập nhật ký cùng khóa nếu có.

## Khi gặp trục trặc

| Hiện tượng | Việc nên thử |
|---|---|
| Mã sai hoặc không tới PC | Xem mã mới. Sau 5 lần sai, chờ 30 giây. Mở `CloudRelay.exe -list` rồi chạy `CloudRelay.exe -lan <IPv4>` nếu PC có nhiều card mạng. Dùng IPv4 riêng, không dùng tên miền. |
| Đã ghép nhưng chưa thấy hình | Mở nguồn `/obs` trên đúng PC. Kiểm tra nguồn có đang hiển thị và có nguồn thứ hai giữ phiên không. Không dùng URL bảng điều khiển. |
| Khung đen hoặc giật | Giảm độ phân giải và FPS ở cả hai bên. Trên Intel HD đời cũ, thử tắt tăng tốc phần cứng cho Browser Source trong OBS và khởi động lại khi đã ngừng ghi/phát. |
| CPU cao, FPS nhận thấp, hàng đợi tăng | Chọn Auto hoặc giảm xuống Balanced/Eco. Giảm bitrate khi mạng yếu. Kiểm tra số khung giải mã, số khung bị bỏ và mục Thống kê của OBS. |
| Không nhận mặt | Kiểm tra quyền, công tắc riêng tư của Android, ánh sáng, khoảng cách và ứng dụng khác đang dùng camera. Thử tắt ưu tiên độ trễ thấp rồi bật lại tracking. |
| Mẫu bị từ chối | Thử Eco, giảm texture, kiểm tra xương bắt buộc và tài nguyên nhúng. Chỉ dùng định dạng được hỗ trợ. |
| Android nóng hoặc pin giảm nhanh | Để máy thoáng, giảm sáng và FPS, tắt chuyển động phụ, ngừng thử nếu nhiệt tiếp tục tăng. Nhiệt độ hiển thị là nhiệt pin khi hệ điều hành có số liệu. |

[Xem hướng dẫn báo lỗi](../CONTRIBUTING.md) và [quyền riêng tư](privacy.md).
