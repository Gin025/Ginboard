# Tìm emoji bằng chữ — thiết kế (Phần 5)
Người dùng cho phép Claude tự duyệt phần này ("Lần này bạn tự duyệt ik").

## Yêu cầu
- Mục mới "Tìm emoji" (khóa `emojiSearch`, mặc định tắt) trong "Tính năng thêm".
- Khi bật: thanh dưới bảng emoji có thêm nút kính lúp.
- Bấm nút kính lúp:
  - Bàn phím chữ hiện lại.
  - Thanh công cụ được thay bằng thanh tìm gồm: chữ đang gõ, một hàng emoji khớp, và nút ✕.
  - Phím gõ vào ô tìm, không gõ vào ô nhập của ứng dụng.
- Gõ trong ô tìm:
  - Xóa: bỏ chữ cuối của ô tìm.
  - Cách: thêm dấu cách.
  - Enter hoặc ✕: đóng ô tìm, quay về bảng emoji.
- Chạm một emoji: chèn vào ô nhập, thêm vào "gần đây", ô tìm vẫn mở.
- Khi ô tìm trống thì hiện các emoji gần đây.
- Từ khóa:
  - Tiếng Việt cho khoảng 150 emoji phổ biến (soạn tay).
  - Tên tiếng Anh của Unicode cho mọi emoji (dùng `Character.getName`).
  - Gõ không dấu vẫn khớp. Nhiều từ thì phải khớp tất cả.
  - Kết quả khớp tiếng Việt xếp trước.
- Tắt thì giống hệt hiện tại. Không thêm quyền, không dùng mạng.

## Không làm
Không gõ Telex trong ô tìm (chữ được bỏ dấu khi so, nên không cần). Không có bộ từ khóa tải về.
