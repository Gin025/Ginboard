# Ginboard – Phần 1: Tối ưu code (thiết kế)

## Bối cảnh và mục đích
Ginboard (bàn phím Android tiếng Việt, kho Gin025/Ginboard) sắp được nâng cấp theo nhiều đợt:
1. Tối ưu code (tài liệu này)
2. Giao diện Cài đặt mới
3–8. Sáu tính năng mới, mỗi tính năng có công tắc riêng, mặc định tắt: hình nền bàn phím, gõ tắt, tìm emoji bằng chữ, bảng kaomoji/ký hiệu, tự sửa lỗi gõ, đổi màu phím/màu chữ.

Mỗi đợt ra một bản APK riêng. Phần 1 dọn code để các đợt sau dễ thêm tính năng, ít lỗi hơn và kiểm tra được tự động. Người dùng chỉ muốn đúng những gì đã yêu cầu, không thêm hành vi tự động khác.

## Mục tiêu
- **Kiểm tra tự động trong GitHub Actions:** chạy bộ kiểm tra bộ gõ trước khi build APK. Bộ kiểm tra gồm:
  - các ca Telex/VNI có sẵn (`test/T.java`);
  - giả lập gõ toàn bộ từ có dấu trong `app/src/main/assets/vi.txt`, theo Telex (dấu ở cuối và ở giữa từ, chữ thường, hoa đầu, hoa toàn bộ) và VNI;
  - giả lập phím xóa: xóa từng ký tự rồi gõ lại.
  Kiểm tra thất bại thì không build và không phát hành APK.
- **Chia nhỏ file lớn,** không đổi logic:
  - `Panels.kt` (~1000 dòng) tách thành `ClipStore.kt`, `ClipPanel.kt`, `EmojiPanel.kt`, `Smartbar.kt`, `ToolsPanel.kt`, `EditPanel.kt`;
  - `GinIME.kt` (~950 dòng) tách phần đọc bộ nhớ tạm và phần giọng nói ra file riêng.
- **Bỏ code thừa không còn tác dụng:**
  - biến `noCompose`, vì nó luôn là false;
  - các nhánh code không bao giờ chạy.
- **Đọc cài đặt một lần cho mỗi lần mở bàn phím,** thay vì đọc SharedPreferences ở mỗi lần bấm phím (hiện có khoảng 29 chỗ `P.xxx(this)` trong GinIME). Khi cài đặt đổi (số `ver` tăng), đọc lại.

## Không làm (non-goals)
- Không thêm tính năng.
- Không đổi giao diện, chữ hiển thị hay mục cài đặt nào. Công tắc "Gạch chân chữ đang gõ" vẫn giữ.
- Không nâng targetSdk lên 35/36. Lý do: Android 15+ bắt màn hình tràn viền, làm thay đổi bố cục trang Cài đặt. Việc này để dành cho phần 2.
- Không nâng AGP/Kotlin/Gradle. Không có lợi ích cho người dùng mà lại dễ làm hỏng build.

## Điều tuyệt đối tránh (anti-goals)
- Bất kỳ thay đổi nào trong cách gõ: kết quả Telex/VNI, phím xóa, di chuyển con trỏ, bộ nhớ tạm, rung, âm thanh.
- Mất cài đặt hoặc lịch sử bộ nhớ tạm của người dùng. Tên khóa SharedPreferences, file "ginboard" và định dạng JSON của bộ nhớ tạm giữ nguyên.
- Đổi chữ ký APK. Vẫn dùng `app/debug.keystore` để cài đè được.

## Ràng buộc
- Người làm không có máy Android để thử. Chỉ kiểm tra được bằng:
  - bộ kiểm tra JVM cho `VietEngine.java`;
  - build thành công trên GitHub Actions.
  Người dùng tự cài và thử APK.
- Code dựng giao diện bằng lệnh (không dùng XML layout). Giữ nguyên cách này.
- Tên gói `com.gin.ginboard`, versionCode tăng như các bản trước.

## Các cách đã cân nhắc (cho phần này)
- **A. Dọn code + thêm kiểm tra tự động trong cùng một bản (đã chọn).** Kiểm tra chạy trước nên bắt được ngay nếu việc dọn code làm hỏng bộ gõ.
- **B. Chỉ thêm kiểm tra tự động, chưa dọn code.** An toàn hơn nhưng các phần sau vẫn phải làm trên file 1000 dòng.
- **C. Viết lại bằng Jetpack Compose.** Bị loại: thay đổi quá lớn, dễ đổi hành vi, trái với yêu cầu giữ nguyên.

Người dùng chọn cách triển khai từng phần, mỗi phần một APK, bắt đầu bằng tối ưu code.

## Quyết định của người viết (đánh dấu để người dùng kiểm tra)
- **Từ mà bộ gõ hiện đã gõ sai:** chỉ kiểm tra các từ có dấu trong `vi.txt` (khoảng 4.156 từ). Khoảng 40 từ hiện gõ sai là tên nước ngoài viết liền như "kitô" hay "phaolô" (giới hạn đã biết, giống Unikey). Các từ này được ghi vào một danh sách "lỗi đã biết". Kiểm tra chỉ thất bại khi có từ sai **mới**, hoặc khi một từ trong danh sách lỗi đã biết bỗng gõ ra kết quả khác.
- **Kiểu đặt dấu cũ/mới:** một từ được tính là đúng nếu khớp với một trong hai kiểu đặt dấu ("hòa" hoặc "hoà"). Toàn bộ bộ kiểm tra chạy hai lần: một lần với "Trả lại phím gốc khi gõ sai từ" tắt, một lần bật.
- **Phím xóa:** tách phần tính toán thuần của phím xóa trong `GinIME.sendDel` ra thành một hàm riêng, không đụng tới Android, để kiểm tra được trên JVM. Cả GinIME lẫn bộ kiểm tra cùng gọi hàm này, logic giữ nguyên từng dòng. Kết quả mong đợi: xóa ký tự cuối thì màn hình còn đúng phần trước đó. Xóa một phụ âm cuối rồi gõ lại phụ âm đó thì ra lại đúng từ ban đầu.
- **Độ mới của cài đặt:** giá trị đọc ra được lưu trong bộ nhớ và bị xóa ngay mỗi khi `P.put` chạy. Trang Cài đặt và bàn phím chạy cùng một tiến trình, nên mọi thay đổi vẫn có tác dụng ngay, kể cả thay đổi từ bên trong bàn phím như chế độ một tay hay thanh công cụ. Khi mở bàn phím vẫn kiểm tra số `ver` như hiện tại. Kết quả là hành vi người dùng thấy không đổi.

## Để người làm tự quyết
- Tên và ranh giới chính xác của các file sau khi tách.
- Cách tổ chức bộ kiểm tra trong CI: thư mục `test/`, chạy `javac` trực tiếp hay dùng unit test của Gradle, miễn chạy được trên GitHub Actions và làm build thất bại khi có lỗi.
- Cách lưu cài đặt đã đọc (một lớp `Settings` chụp lại giá trị, hoặc biến trong GinIME).
