# Ảnh nền bàn phím — thiết kế (Phần 3)

## Mục đích
Người dùng muốn đặt ảnh của mình làm nền bàn phím, có thể bật/tắt. Ảnh phủ vùng phím và thanh công cụ (lựa chọn 1 của người dùng). Bảng emoji và bộ nhớ tạm giữ nền màu như cũ.

## Yêu cầu
- Nhóm mới "Tính năng thêm" trong Cài đặt, có 4 mục:
  - "Ảnh nền bàn phím": công tắc, khóa `bgImg`, mặc định tắt.
  - "Chọn ảnh": mở trình chọn ảnh của hệ thống (`GetContent "image/*"`). Không thêm quyền nào.
  - "Làm mờ": thanh kéo 0–25, khóa `bgBlur`, mặc định 0.
  - "Làm tối": thanh kéo 0–80 %, khóa `bgDim`, mặc định 30.
- Ảnh được cắt giữa cho vừa khung, không méo. Phím vẫn giữ màu chủ đề.
- Bật công tắc mà chưa có ảnh, hoặc đọc ảnh lỗi: bàn phím như cũ, không crash.
- Làm mờ/tối chỉ tính khi đổi ảnh, đổi cài đặt hoặc đổi kích thước. Lúc gõ không tính.
- Không thay đổi gì khác. Không thêm quyền Internet.

## Không làm
Không có ảnh nền cho emoji/bộ nhớ tạm, không có bộ ảnh mẫu, không đổi màu phím tự động theo ảnh.

## Cách làm (đã chọn)
- Phần tính toán thuần Java (`BgImage.java`: cắt giữa, làm mờ hộp, làm tối) để kiểm thử được trên JVM.
- Phần Android (`KbBg.kt`): lưu ảnh đã thu nhỏ vào `filesDir/kb_bg.jpg`, dựng Bitmap nền có bộ nhớ đệm.
- GinIME: khi có ảnh, đặt ảnh làm nền gốc. KeyboardView và Smartbar để nền trong suốt.

Các cách khác đã cân nhắc:
- `RenderEffect`: chỉ có từ Android 12, mà minSdk là 26.
- Làm mờ mỗi lần vẽ: tốn pin.
