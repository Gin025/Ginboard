# Gõ tắt — thiết kế (Phần 4)

## Mục đích
Người dùng tự đặt các cặp gõ tắt (vd "ko → không"). Bật/tắt được. Người dùng chọn "cả 2" cách thay. Vì vậy có thêm lựa chọn "Cách thay" gồm 3 mức:
- Tự thay khi bấm cách
- Chỉ hiện gợi ý để chọn
- Cả hai (mặc định)

## Yêu cầu
- Nhóm "Tính năng thêm" có thêm 3 mục:
  - "Gõ tắt": công tắc, khóa `shortcut`, mặc định tắt.
  - "Cách thay": lựa chọn, khóa `shortcutMode`, giá trị `space` / `suggest` / `both`, mặc định `both`.
  - "Danh sách gõ tắt": mở trang để thêm, sửa, xóa từng cặp. Danh sách ban đầu trống.
- So khớp với từ đang gõ (bản đã qua Telex/VNI). Nếu bản đó không khớp thì thử chuỗi phím gốc. Không phân biệt hoa thường.
- Chữ hoa: cả từ viết hoa (từ 2 chữ trở lên) thì kết quả viết hoa hết. Chỉ chữ đầu hoa thì viết hoa chữ đầu. Còn lại giữ nguyên như đã đặt.
- Thay khi bấm cách: nếu khớp, từ được thay bằng bản đầy đủ rồi thêm dấu cách.
- Gợi ý: bản đầy đủ đứng đầu thanh gợi ý. Bấm vào thì chèn như bấm một gợi ý bình thường. Phần này vẫn chạy khi "Gợi ý từ" đang tắt.
- Không áp dụng ở ô mật khẩu, số và email.
- Không thay đổi gì khác. Không có danh sách mẫu.

## Không làm
- Không tự hoàn tác khi bấm xóa ngay sau khi thay.
- Không nhập/xuất danh sách.
- Không gõ tắt nhiều từ ở phía nhập.

## Cách làm
- `Shortcuts.java` thuần Java: `parse`/`serialize` danh sách (JSON qua org.json không dùng được trên JVM, nên dùng định dạng dòng có thoát ký tự), `find`, `matchCase`. Có test JVM.
- Danh sách lưu bằng `P.putRaw("shortcuts", ...)`.
- Trang sửa danh sách là một Activity mới `ShortcutActivity`, cùng kiểu với ToolbarActivity và dùng Palette.
