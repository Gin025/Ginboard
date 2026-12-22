# Ginboard – Phần 2: Giao diện Cài đặt mới (thiết kế ngắn)

**Mục đích:** Người dùng thấy trang Cài đặt "sắp xếp hơi lộn xộn" và "nhìn không biết là app xịn". Phần này làm cho trang gọn, dễ tìm và trông chuyên nghiệp. Bàn phím không đổi gì.

**Cách đã chọn:** A, danh sách nhóm kiểu Samsung (B là màn hình xem trước bàn phím + ô lưới, không chọn).
- Trang đầu gồm: tiêu đề Ginboard, khung Bắt đầu (3 bước + ô Gõ thử, giữ nguyên chức năng), ô Tìm cài đặt, danh sách 7 nhóm có biểu tượng.
- Chạm vào một nhóm thì mở trang riêng của nhóm (có nút quay lại). Nút Back của hệ thống cũng quay về trang đầu.

**Xếp nhóm (đã duyệt; đủ 43 mục, không thêm, không bớt):**
1. Kiểu gõ: Kiểu gõ, Đặt dấu, Gợi ý từ, Gạch chân chữ đang gõ, Trả lại phím gốc khi gõ sai từ, Tự viết hoa đầu câu, Nhấn cách 2 lần để thêm dấu chấm.
2. Giao diện: Phong cách, Chế độ màu, Màu nhấn, Bàn phím tương phản cao, Cỡ font, Bo góc phím, Khoảng cách giữa các phím, Hiện nền phím (phong cách 1), Bóng đổ dưới phím.
3. Bố cục phím: Chế độ, Chiều cao bàn phím, Hàng số, Ký tự phụ trên phím, Phím emoji ở hàng dưới.
4. Thanh công cụ: Thanh công cụ bàn phím, Cỡ thanh công cụ, Tùy chỉnh thanh công cụ.
5. Chạm và phản hồi: Rung, Âm thanh khi gõ, Phóng to phím khi bấm, Vuốt trên phím cách, Nhấn giữ phím cách để đổi ngôn ngữ.
6. Bộ nhớ tạm: Lưu lịch sử sao chép, Lưu cả mật khẩu/mục nhạy cảm, Che mục nhạy cảm, Xóa mục nhạy cảm, Xóa toàn bộ lịch sử.
7. Khác: Ngôn ngữ ứng dụng, Khôi phục cài đặt mặc định, Phiên bản, Kiểm tra bản mới.

Nhóm "Tính năng thêm" chỉ làm khi có tính năng đầu tiên (phần 3).

**Trình bày:**
- Trang Cài đặt (và trang Tùy chỉnh thanh công cụ) đổi màu theo chế độ sáng/tối của máy.
- Thẻ bo góc, biểu tượng cho từng nhóm, mỗi mục hiện giá trị đang chọn dưới tên mục.
- Màu nhấn lấy theo "Màu nhấn" đang chọn, như hiện nay.

**Tìm cài đặt** (người dùng để "tùy bạn"; người viết quyết định giữ):
- Gõ vào ô thì danh sách nhóm được thay bằng các mục có tên khớp. Mỗi mục kèm tên nhóm của nó và dùng được ngay tại chỗ, như ở trang nhóm.
- So khớp không phân biệt hoa thường và không cần dấu: "rung" ra Rung, "bo nho" ra các mục Bộ nhớ tạm.
- Xóa hết chữ trong ô thì danh sách nhóm hiện lại.

**Không làm:**
- Không đổi tên khóa cài đặt, giá trị mặc định hay hành vi của mục nào.
- Không đổi bàn phím.
- Không thêm thư viện, không dùng XML layout.
- Không nâng targetSdk.

**Các cách đã cân nhắc:**
- A (đã chọn): danh sách nhóm, quen mắt, gọn.
- B: xem trước bàn phím + ô lưới. Trông nổi hơn nhưng tốn công, người dùng không chọn.
- Giữ một trang dài và chỉ xếp lại nhóm. Không giải quyết được chuyện khó tìm khi thêm 10–15 mục mới.

**Quyết định của người viết:**
- Cả hai trang Cài đặt và Tùy chỉnh thanh công cụ đều theo chế độ sáng/tối, để hai trang trông đồng bộ.
- Tìm kiếm dùng một hàm Java thuần để kiểm tra được trên JVM.
- "Chạm và phản hồi" chưa có biểu tượng phù hợp, nên vẽ thêm một biểu tượng rung cùng kiểu với các biểu tượng hiện có.

**Để người làm tự quyết:**
- Kích thước, khoảng cách và màu cụ thể của chế độ sáng.
- Cách chuyển trang trong cùng một Activity.
