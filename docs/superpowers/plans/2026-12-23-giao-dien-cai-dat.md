# Ginboard Phần 2 – Giao diện Cài đặt mới: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Trang Cài đặt có trang đầu dạng danh sách 7 nhóm kèm ô tìm kiếm. Mỗi nhóm mở thành trang riêng. Màu đổi theo chế độ sáng/tối của máy.

**Architecture:** Vẫn một `SettingsActivity`. Các mục được khai báo một lần dưới dạng `Group(title, icon, items)`, trong đó `items` là danh sách `Item(title, build)`. `build` gọi các hàm `toggle/choice/slider/link` có sẵn. Mở trang đầu, trang nhóm và kết quả tìm kiếm đều là xóa `body` rồi dựng lại từ cùng danh sách đó. Bảng màu sáng/tối là `Palette` trong `Ui.kt`, dùng cho cả `ToolbarActivity`.

**Tech Stack:** Kotlin, AppCompat sẵn có (`onBackPressedDispatcher`), javac cho kiểm tra.

**Spec:** `docs/superpowers/specs/2026-12-23-giao-dien-cai-dat-design.md`

## Global Constraints
- Đủ đúng 43 mục cài đặt, giữ nguyên tên hiển thị (tr vi/en), khóa, giá trị mặc định và callback `after`.
- Không đổi bàn phím. Không thêm thư viện. Không dùng XML layout. Không nâng targetSdk.
- Tên nhóm (vi / en): Kiểu gõ / Typing · Giao diện / Appearance · Bố cục phím / Layout · Thanh công cụ / Toolbar · Chạm và phản hồi / Touch & feedback · Bộ nhớ tạm / Clipboard · Khác / Other.
- Phát hành cuối: `versionCode = 49`, `versionName = "1.48"`.
- Làm trên nhánh `cai-dat-moi`. `bash test/run.sh` phải xanh.

## Review Focus
1. **Back ở trang nhóm hoặc khi đang tìm kiếm** phải về trang đầu, không thoát app. Back ở trang đầu thì thoát (Task 2, kiểm bằng tay theo checklist).
2. **`refreshers` không bị chồng chất hoặc trỏ tới view cũ khi chuyển trang.** Mỗi lần dựng lại trang phải `refreshers.clear()` (Task 2, test bằng grep: trong hàm dựng trang có `refreshers.clear()`).
3. **Tìm kiếm có dấu và chữ đ:** "Đặt" khớp với "dat" và "đặt"; "bộ nhớ" khớp với "bo nho" (Task 1, `SearchTest`).
4. **Callback giữ nguyên:** "Đặt dấu" vẫn ghi `modern`; "Ngôn ngữ ứng dụng" vẫn `recreate()`. Sau `recreate()` thì về trang đầu (Task 2, `audit-settings.sh` so callback).
5. **Chế độ sáng:** hộp thoại `AlertDialog` và công tắc đọc được trên nền sáng. Dùng theme DayNight của AppCompat cho Activity (Task 3, kiểm bằng `grep` theme trong manifest).

---

### Task 1: So khớp tìm kiếm không dấu

**Files:** Create `app/src/main/java/com/gin/ginboard/SearchText.java`, `test/SearchTest.java`. Modify `test/run.sh`.

**Interfaces:** Produces `public static boolean SearchText.matches(String title, String query)`. Bỏ dấu bằng NFD, bỏ ký tự kết hợp, đổi đ/Đ→d, chữ thường, cắt khoảng trắng hai đầu. Query rỗng → false. So khớp kiểu chứa chuỗi.

- [ ] **Step 1:** Viết `test/SearchTest.java`, thoát mã 1 nếu sai:
  - `matches("Đặt dấu","dat")` → true
  - `matches("Đặt dấu","đặt")` → true
  - `matches("Bộ nhớ tạm","bo nho")` → true
  - `matches("Rung","RUNG")` → true
  - `matches("Rung","ru ng")` → false
  - `matches("Rung","")` → false
- [ ] **Step 2:** Thêm `$J SearchTest` vào `run.sh` (javac biên dịch thêm `SearchText.java`). `bash test/run.sh` → Expected: lỗi biên dịch, chưa có `SearchText`.
- [ ] **Step 3:** Cài `SearchText.matches`.
- [ ] **Step 4:** `bash test/run.sh` → Expected: `SearchTest: ALL OK`, exit 0.
- [ ] **Step 5:** Commit.

### Task 2: Trang đầu, trang nhóm, tìm kiếm

**Files:** Modify `SettingsActivity.kt`. Create `test/audit-settings.sh`. Modify `test/run.sh`.

**Interfaces:**
- Consumes: `SearchText.matches`.
- Produces trong `SettingsActivity`:
  - `private class Item(val title: String, val build: (LinearLayout) -> Unit)`
  - `private class Group(val title: String, val icon: Int, val items: List<Item>)`
  - `private fun groups(): List<Group>`
  - `private fun showHome()`, `private fun showGroup(g: Group)`, `private fun showSearch(q: String)`
  - `private var page: Group? = null` (null = trang đầu)

- [ ] **Step 1:** Viết `test/audit-settings.sh`. Script lấy danh sách `(loại hàm, tiêu đề vi, khóa)` của mọi lệnh `toggle/choice/slider/link/status` trong `SettingsActivity.kt`, ở `main` và ở bản đang làm, rồi so: hai danh sách phải giống hệt nhau sau khi sắp xếp. Đồng thời các chuỗi `P.put(this, "modern"` và `recreate()` phải vẫn còn. Script cũng kiểm hàm `show*` nào cũng có `refreshers.clear()` (Review Focus 2). Thêm vào `run.sh`. Chạy ngay → Expected: ALL OK (chưa sửa gì), rồi thử xóa một dòng `toggle` → Expected: FAIL; hoàn tác.
- [ ] **Step 2:** Chuyển nội dung `build()` thành `groups()`, theo đúng thứ tự và cách xếp nhóm trong spec. Mỗi `Item` gọi lại đúng lệnh cũ. Khung Bắt đầu và ô Gõ thử nằm ở `showHome()`, không thuộc nhóm nào.
- [ ] **Step 3:** Dựng các trang:
  - `showHome()`: tiêu đề, khung Bắt đầu, ô tìm kiếm (`EditText` có biểu tượng `Icon.SEARCH`), thẻ chứa 7 dòng nhóm (biểu tượng, tên, mũi tên `›`).
  - `showGroup(g)`: dòng đầu có nút `Icon.BACK` và tên nhóm, sau đó một thẻ chứa các mục.
  - `showSearch(q)`: giữ nguyên ô tìm kiếm. Bên dưới là các mục khớp (`SearchText.matches(item.title, q)`), mỗi mục kèm tên nhóm nhỏ phía trên. Không có mục nào khớp thì hiện "Không tìm thấy" / "No results".
  - `onBackPressedDispatcher`: nếu đang ở trang nhóm hoặc trang tìm kiếm thì `showHome()`, còn không thì `finish()`.
- [ ] **Step 4:** `bash test/run.sh` → ALL OK. Push → CI build xanh.
- [ ] **Step 5:** Commit.

### Task 3: Màu sáng/tối và biểu tượng

**Files:** Modify `Ui.kt` (thêm `Palette`, `Icon.VIBRATE`, `Activity.systemBars`), `SettingsActivity.kt`, `ToolbarActivity.kt`, `AndroidManifest.xml` (nếu cần theme DayNight).

**Interfaces:**
- Produces:
  - `class Palette(val dark: Boolean, val bg: Int, val card: Int, val text: Int, val sub: Int, val field: Int)`
  - `fun Palette.Companion.of(c: Context): Palette`, theo `Configuration.UI_MODE_NIGHT_MASK`
  - `fun Activity.systemBars(p: Palette)`, thay cho `darkBars`. Khi nền sáng thì bật biểu tượng tối cho thanh trạng thái và thanh điều hướng.
  - `Icon.VIBRATE = 30`, vẽ cùng kiểu nét với các biểu tượng hiện có (điện thoại nhỏ có vạch rung hai bên).
- Biểu tượng nhóm: Kiểu gõ `KEYBOARD`, Giao diện `THEME`, Bố cục phím `ONEHAND`, Thanh công cụ `MORE`, Chạm và phản hồi `VIBRATE`, Bộ nhớ tạm `CLIP`, Khác `SETTINGS`.

- [ ] **Step 1:** Grep kiểm tra: sau khi sửa, `SettingsActivity.kt` và `ToolbarActivity.kt` không còn mã màu `0xFF` nào ngoài `green`/`red` trạng thái. Chạy ngay → Expected: còn màu cố định (đỏ).
- [ ] **Step 2:** Thay mọi màu cố định bằng `Palette`. Theme Activity dùng `Theme.AppCompat.DayNight.NoActionBar` để `AlertDialog` và công tắc theo chế độ máy.
- [ ] **Step 3:** Chạy lại grep → xanh. `bash test/run.sh` → ALL OK. CI build xanh.
- [ ] **Step 4:** Commit.

### Task 4: Phát hành
- [ ] Tăng `versionCode = 49`, `versionName = "1.48"`. Review cuối cả nhánh. Gộp `cai-dat-moi` vào `main` (fast-forward), push. CI: Tests, Build, release đều xanh. Lấy link `releases/latest`.
