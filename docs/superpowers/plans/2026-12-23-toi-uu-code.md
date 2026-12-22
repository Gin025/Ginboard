# Ginboard Phần 1 – Tối ưu code: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dọn code Ginboard và thêm kiểm tra tự động trong CI, hành vi gõ không đổi.

**Architecture:** Bộ kiểm tra JVM thuần (javac, không Gradle) chạy `VietEngine.java` trên `vi.txt` và chặn build khi có lỗi mới. Logic phím xóa thuần được chuyển vào `VietEngine.deleteStep` để GinIME và bộ kiểm tra cùng dùng. Cài đặt đọc qua bộ nhớ đệm trong `P`, bị xóa ở mọi lần ghi. Các file lớn được tách theo lớp, không đổi thân hàm.

**Tech Stack:** Kotlin 1.9.24, AGP 8.5.2, Gradle 8.9, Java 17 (javac cho kiểm tra), GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-23-toi-uu-code-design.md`

## Global Constraints
- Không đổi hành vi gõ, giao diện, chữ hiển thị hay mục cài đặt nào.
- Tên file SharedPreferences `"ginboard"`, mọi tên khóa và định dạng JSON `clips` giữ nguyên.
- Ký bằng `app/debug.keystore`. `applicationId` là `com.gin.ginboard`. Bản phát hành cuối: `versionCode = 48`, `versionName = "1.47"`.
- Không nâng targetSdk/compileSdk (34), AGP, Kotlin, Gradle.
- Không dùng XML layout. Không thêm thư viện.
- Commit với `git -c user.name="Claude" -c user.email="noreply@anthropic.com"`.
- Làm trên nhánh `toi-uu-code`. Chỉ nhánh `main` mới tạo bản phát hành.

## Review Focus
1. **Mục mới chép không hiện trong bộ nhớ tạm sau khi có bộ nhớ đệm cài đặt.** `ClipStore.save` ghi thẳng vào prefs còn `load` đọc qua `P.s`, nên `load` phải đọc thẳng prefs (Task 3). Test: `test/audit-prefs.sh`.
2. **Đổi cài đặt ngay trong bàn phím** (một tay, thanh công cụ, đổi ngôn ngữ ghi `"vi"`) phải có tác dụng ngay. Mọi lần ghi khóa đọc qua `P` phải xóa bộ nhớ đệm (Task 3). Test: `test/audit-prefs.sh`.
3. **Danh sách lỗi đã biết che mất lỗi mới.** Mục trong danh sách phải khớp đúng kết quả sai hiện tại. Nếu kết quả khác thì cũng tính là thất bại (Task 1). Test: chạy với một mục sửa tay → FAIL.
4. **Phím xóa ở chế độ gạch chân (`direct = false`)** phải đi đúng nhánh như cũ (Task 2). Test: `DelTest` gồm cả ca LITERAL.
5. **Cài đè giữ dữ liệu.** Không đổi tên khóa nào. Kiểm tra bằng `git diff main -- '*.kt' | grep -E '"[a-zA-Z]+"'`, so các chuỗi khóa trước và sau (Task 5).

---

### Task 1: Bộ kiểm tra JVM và chạy trong CI

**Files:**
- Modify: `test/T.java` (thêm `System.exit(fail == 0 ? 0 : 1)` cuối `main`)
- Create: `test/Sim.java`, `test/known-failures.txt`, `test/run.sh`
- Modify: `.github/workflows/build.yml`

**Interfaces:**
- Produces: `test/run.sh`, trả mã 0 nếu mọi kiểm tra đạt. Task 2 thêm `DelTest` vào script này.

- [ ] **Step 1:** Viết `test/Sim.java`, nhận đối số `<vi.txt> <known-failures.txt> [strict]`. Chỉ lấy từ một chữ, có ký tự ngoài ASCII. Với mỗi từ, sinh phím Telex (dấu cuối và dấu giữa; ba kiểu chữ: thường, hoa đầu, hoa hết) và VNI. Gõ qua giả lập (phím chữ nối vào raw rồi `process`, phím khác thì chốt từ). Từ được tính là đúng nếu khớp kết quả với `modern` false **hoặc** true. Mỗi ca sai ghi thành một dòng `kiểu\tchế-độ\ttừ\tphím\tkết-quả`. In `NEW <dòng>` cho dòng không có trong danh sách, `CHANGED <từ>` cho từ có trong danh sách nhưng kết quả khác. Thoát mã 1 nếu có ít nhất một dòng NEW hoặc CHANGED.
- [ ] **Step 2:** Chạy `Sim` với tham số sinh danh sách (`--write`) để tạo `test/known-failures.txt` cho cả hai chế độ (khoảng 40 và khoảng 46 từ, toàn tên nước ngoài như "kitô"). Đọc lại file: không có từ thuần Việt nào.
- [ ] **Step 3:** Viết `test/run.sh` (`set -e`): javac `VietEngine.java` + `test/*.java` vào `build/jvmtest`, rồi chạy `T`, `Sim` (thường) và `Sim` (strict).
  Run: `bash test/run.sh` → Expected: "ALL OK", mã thoát 0.
- [ ] **Step 4:** Kiểm tra tính năng chặn: sửa tay một dòng trong `known-failures.txt` rồi chạy lại. Expected: mã thoát 1, có dòng `CHANGED`. Hoàn tác.
- [ ] **Step 5:** Thêm bước `Tests` (`bash test/run.sh`) vào workflow, đặt trước bước `Build`. Workflow chạy cho mọi nhánh (`on.push.branches: ['**']`). Bước `softprops/action-gh-release` chỉ chạy khi `github.ref == 'refs/heads/main'`.
- [ ] **Step 6:** Commit, push nhánh `toi-uu-code`. Expected: GitHub Actions xanh, không tạo release.

### Task 2: Tách logic phím xóa thành hàm thuần

**Files:**
- Modify: `app/src/main/java/com/gin/ginboard/VietEngine.java`, `GinIME.kt` (`sendDel`)
- Create: `test/DelTest.java`. Modify: `test/run.sh`

**Interfaces:**
- Produces trong `VietEngine`:
  - `public static final int DEL_CLEAR = 0, DEL_REPROCESS = 1, DEL_LITERAL = 2;`
  - `public static final class Del { public final int kind; public final String raw; public final String text; }`
  - `public static Del deleteStep(String raw, String composing, int mode, boolean modern, boolean strict)`

  Ánh xạ đúng như `sendDel` hiện tại:
  - `composing.length() <= 1` → `DEL_CLEAR`.
  - `process(target) == target` → `DEL_REPROCESS`, raw là `target`.
  - `process(pop) == target` → `DEL_REPROCESS`, raw là `pop`.
  - Còn lại → `DEL_LITERAL`, text là `target`.

  Trong đó `target` là `composing` bỏ ký tự cuối, `pop` là `raw` bỏ ký tự cuối.

- [ ] **Step 1:** Viết `test/DelTest.java`:
  - `deleteStep("Oojj","Ôj",T,false,false)` → `REPROCESS`, raw `"Oojj"` (pop).
  - `deleteStep("tieengs","tiếng",…)` → `REPROCESS`, raw `"tiến"`.
  - `deleteStep("a","a",…)` → `CLEAR`.
  - Thêm một ca `LITERAL` tìm được bằng cách duyệt `vi.txt` (assert kind == LITERAL, text == target).
  - Thoát mã 1 nếu sai.
- [ ] **Step 2:** `bash test/run.sh` → Expected: lỗi biên dịch vì chưa có `deleteStep`.
- [ ] **Step 3:** Cài `deleteStep`. Sửa `sendDel`: gọi `deleteStep` rồi `when(kind)`, mỗi nhánh giữ nguyên các lệnh với `InputConnection`/`replaceShown`/`bar` như cũ.
- [ ] **Step 4:** Thêm `Sim` cho xóa: với mỗi từ, xóa dần từng ký tự qua `deleteStep`, so với tiền tố mong đợi. Xóa phụ âm cuối rồi gõ lại phải ra lại từ cũ. `bash test/run.sh` → ALL OK.
- [ ] **Step 5:** Commit, push. CI xanh.

### Task 3: Bộ nhớ đệm cài đặt trong `P`

**Files:**
- Modify: `Ui.kt` (`object P`), `Panels.kt` (`ClipStore.load`), `GinIME.kt` (ghi `"vi"` dòng ~603), `Ui.kt` dòng ~120/249/259 (các lần ghi thẳng)

**Interfaces:**
- Produces:
  - `P.s/b/i` đọc từ `HashMap<String, Any?>` đệm.
  - `P.put` và `fun P.putRaw(c: Context, k: String, v: Any)` (ghi, xóa mục đệm, **không** tăng `ver`) xóa mục đệm.
  - `fun P.invalidate()` xóa toàn bộ đệm.
- Quy tắc: mọi lần ghi vào prefs `"ginboard"` cho một khóa đọc qua `P.s/b/i` phải đi qua `P.put` hoặc `P.putRaw`. Khóa chỉ đọc thẳng prefs (`clips`, `clipSeen`, `lastClip`, `lastClipTime`) thì `ClipStore.load` cũng phải đọc thẳng prefs.

- [ ] **Step 1:** Viết `test/audit-prefs.sh` để làm phép kiểm tra cho quy tắc trên (không thêm thư viện test). Script rà `grep -n 'getSharedPreferences("ginboard"' app/src/main/java/**/*.kt` cùng các lệnh `.put*("<khóa>"` đi kèm. Nếu một khóa vừa bị ghi thẳng vừa được đọc qua `P.s/b/i`, script in khóa đó và thoát mã 1. Thêm vào `run.sh`. Chạy trước khi sửa → Expected: FAIL, chỉ ra `clips` và `vi` (Review Focus 1, 2).
- [ ] **Step 2:** Cài bộ nhớ đệm. Đổi các lần ghi thẳng ở `Ui.kt` và GinIME (`"vi"`) sang `P.putRaw`. Sửa `ClipStore.load` để đọc thẳng prefs.
- [ ] **Step 3:** `bash test/run.sh` (gồm cả audit) và CI build → xanh.
- [ ] **Step 4:** Commit, push.

### Task 4: Tách file lớn, bỏ code thừa

**Files:**
- Tách `Panels.kt` thành: `ClipStore.kt` (ClipItem, ClipStore), `EmojiPanel.kt`, `ClipPanel.kt` (CheckDot, ClipPanel), `Smartbar.kt`, `ToolsPanel.kt`, `EditPanel.kt`. Xóa `Panels.kt`.
- Từ `GinIME.kt`, tách `readClip`, `pasteImage`, `fieldEmpty`, `updateClipChip`, `clipExpire` sang `GinClip.kt`, và `startVoice`/`stopVoice` sang `GinVoice.kt`, dạng hàm mở rộng `internal fun GinIME.xxx()`. Các trường dùng chung đổi từ `private` sang `internal`.
- Bỏ `noCompose`: biến này luôn false, nên điều kiện `!noCompose && (...)` thành `(...)`.

- [ ] **Step 1:** Chuyển nguyên văn từng lớp/hàm, mỗi file mới chép phần import của file gốc. Không sửa thân hàm.
- [ ] **Step 2:** Kiểm tra thân hàm không đổi: với mỗi lớp/hàm, so text giữa `git show main:<file>` và file mới. Chỉ khác ở `private`→`internal` và tiền tố `GinIME.`.
- [ ] **Step 3:** CI build xanh. `bash test/run.sh` xanh.
- [ ] **Step 4:** Commit, push.

### Task 5: Kiểm tra cuối, gộp và phát hành

- [ ] **Step 1:** Rà khóa cài đặt: tập chuỗi khóa trong `P.*`/prefs ở `main` và nhánh phải bằng nhau.
- [ ] **Step 2:** Tăng `versionCode = 48`, `versionName = "1.47"`. Gộp `toi-uu-code` vào `main` (fast-forward). Push.
- [ ] **Step 3:** Chờ CI: các bước Tests, Build, release đều xanh. Lấy link `releases/latest`.
