# 01 – Phân quyền: ai được làm gì

> Tính năng này trả lời yêu cầu **R1** của cô (tóm tắt từ ghi chú tay và buổi học 16/12/2026): phân quyền rõ ràng, ai làm được gì; admin phải ở web/desktop, không chấp nhận admin chỉ có trên app điện thoại.
> Đọc xong thư mục này bạn phải nói được: (1) có mấy tầng quyền và vì sao, (2) ai làm được việc gì, (3) quyền được kiểm ở đâu trong code, (4) nếu cô bắt **thêm một vai trò / một chức năng / đổi quyền** thì sửa file nào, hàm nào, test nào.

Mục lục: [0. Tóm tắt 1 phút](#0-tóm-tắt-1-phút) · [1. Cô yêu cầu gì](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. Hai tầng quyền](#2-ý-tưởng-hai-tầng-quyền) · [3. Bốn vai trò](#3-bốn-vai-trò) · [4. Ma trận](#4-ma-trận-16-chức-năng--4-vai-trò) · [5. Màn hình](#5-mỗi-vai-trò-thấy-màn-hình-nào) · [6. Admin ở desktop](#6-vì-sao-admin-ở-máy-tính-để-bàn-không-ở-điện-thoại) · [7. Thực thi trong code](#7-quyền-được-thực-thi-ở-đâu-trong-code) · [8. Đăng nhập](#8-đăng-nhập-và-chế-độ-sinh-viên) · [9. Chuyện kể](#9-chuyện-kể-vòng-đời-một-tấm-thẻ) · [10. Cô hỏi](#10-câu-hỏi-cô-hay-hỏi--trả-lời-mẫu) · [11. Cô bắt sửa](#11-cô-bắt-sửa-code-ngay-tại-chỗ) · [12. Demo](#12-kịch-bản-demo-3-phút) · [13. Bẫy](#13-bẫy-khi-demo--khi-bị-hỏi) · [14. Tự kiểm tra](#14-tự-kiểm-tra) · [15. Bản đồ code](#15-bản-đồ-code)

---

## 0. Tóm tắt 1 phút

- Có **bốn vai trò**: Quản trị (Phòng Đào tạo), Thu ngân, Giảng viên, Sinh viên. Ba vai trò đầu **đăng nhập** bằng tài khoản trong CSDL; sinh viên **không đăng nhập**, chỉ dùng thẻ + PIN.
- Có **hai tầng quyền** và chúng **độc lập**:
  1. **Tầng phần mềm** – vai trò đăng nhập quyết định *màn hình nào hiện, nút nào bấm được*.
  2. **Tầng thẻ** – chính con chip tự đòi *bí mật* (PIN quản trị, PIN sinh viên, PUK, khóa khôi phục). Thiếu thì chip từ chối, bất kể phần mềm nói gì.
- **Một nguồn sự thật duy nhất**: `Permissions.java` (4 vai trò × 16 chức năng × 11 màn hình). Giao diện thanh bên, màn "Bảo mật thẻ", test và tài liệu này đều đọc từ đó.
- **Admin chỉ ở máy tính để bàn**: phần mềm của nhóm là Java Swing chạy trên PC cùng đầu đọc thẻ; quy tắc `Platform.MOBILE` bị từ chối cho ADMIN còn nằm sẵn trong code và có test.

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu (R1) | Mình làm |
|---|---|
| Phân quyền rõ: ai làm được gì | Bảng ma trận 16 chức năng × 4 vai trò trong `Permissions.java`; màn "Bảo mật thẻ" hiển thị đúng bảng đó (cột của bạn có chữ "(bạn)") |
| Mỗi vai trò chỉ thấy phần việc của mình | `MainView.pagesFor` chỉ dựng những màn hình trong `Permissions.screens(role)` (ADMIN 11 · THU_NGAN 3 · GIANG_VIEN 2 · SINH_VIEN 4) |
| Quyền không chỉ là "ẩn nút" | Thẻ tự từ chối (SW `6982`, `6986`, `63Cx`, `6983`…) nếu thiếu bí mật, dù phần mềm bị sửa |
| Admin phải ở web/desktop, không chấp nhận chỉ app điện thoại | Phần mềm là ứng dụng Java Swing cho máy tính để bàn; `Permissions.allowed(ADMIN, f, MOBILE)` luôn `false`; có test `FeatureTest` |
| (Kiểm chứng được) | Mục "Ma trận phân quyền" của `FeatureTest`: 11 phép kiểm, tất cả đạt (cả bộ: 126/126 SQLite, 127/127 SQL Server) |

---

## 2. Ý tưởng: hai tầng quyền

**Kể bằng chuyện đời thường.** Trường có tòa nhà văn phòng. Bác bảo vệ cho bạn vào tòa nhà vì bạn là *nhân viên kế toán* (thẻ nhân viên = vai trò đăng nhập). Nhưng trong phòng kế toán có một **két sắt**, mở két cần **chìa riêng** (bí mật trên thẻ). Có thẻ nhân viên **không** có nghĩa là có chìa két. Ngược lại, kẻ trộm lẻn được vào phòng (qua mặt bác bảo vệ) vẫn không mở được két.

![Hai tầng quyền](hinh/h01-hai-tang-quyen.svg)

| | Tầng 1 – phần mềm | Tầng 2 – thẻ |
|---|---|---|
| Câu hỏi | Bạn **là ai** (vai trò)? | Bạn **biết bí mật nào**? |
| Ai kiểm | Phần mềm Java trên máy tính | Applet `StudentCard` chạy trong chip |
| Dựa vào | Tài khoản trong bảng `nguoi_dung` (hoặc chế độ sinh viên) | PIN quản trị · PIN sinh viên · PUK · khóa khôi phục |
| Kết quả khi không đạt | Màn hình / nút **không hiện** | Thẻ trả mã lỗi SW: `6982`, `6986`, `63C2`, `6983`, `6400`… |
| Qua mặt được không? | Sửa file `.jar` thì có thể | **Không**: bí mật nằm trong chip, chip tự kiểm |
| Chip có biết vai trò? | – | **Không**. Chip chỉ biết "người này đưa đúng PIN chưa" |

**Hệ quả quan trọng (nên nói chủ động):** vì chip không biết vai trò, việc "thu ngân nạp tiền" ở tầng 2 chỉ cần **PIN sinh viên** (sinh viên đọc PIN cho thu ngân gõ, hoặc tự gõ). Đây là điểm yếu **F-03** đã thừa nhận; hướng mở rộng là cho thu ngân một PIN riêng trên thẻ. Tương tự **F-04**: `CHECK_IN` (điểm danh) không cần PIN.

---

## 3. Bốn vai trò

| Vai trò (enum) | Nhãn trong code | Đăng nhập thế nào | Tài khoản mẫu | Người thật |
|---|---|---|---|---|
| `ADMIN` | Quản trị (Phòng Đào tạo) | Tài khoản trong `nguoi_dung` | `admin` / `admin@123` | Cán bộ phòng Đào tạo: phát hành thẻ, khóa/mở thẻ, cấp lại PIN |
| `THU_NGAN` | Thu ngân | Tài khoản trong `nguoi_dung` | `thungan` / `thungan@123` | Nhân viên căng tin: nạp tiền, thanh toán |
| `GIANG_VIEN` | Giảng viên | Tài khoản trong `nguoi_dung` | `gv` / `gv@123` | Điểm danh sinh viên ở phòng học |
| `SINH_VIEN` | Sinh viên (không đăng nhập) | Nút **"Sinh viên – dùng thẻ và mã PIN"** ở hộp thoại đăng nhập | không có | Chủ thẻ: xem thông tin, đổi PIN, xem ví |

> Mật khẩu `admin@123`… là **tài khoản phần mềm**. Chúng **khác hẳn** *PIN quản trị của thẻ* (`87654321`, nạp vào chip lúc cài applet). Tên cùng chữ "admin" nhưng là hai bí mật ở hai tầng khác nhau – đây là chỗ dễ nhầm nhất khi trả lời.

---

## 4. Ma trận 16 chức năng × 4 vai trò

Lấy nguyên văn từ `Permissions.java` (enum `Function`, bốn tập `*_FUNCTIONS`). Cột cuối là `Function.cardSecret` – **tầng 2**.

![Ma trận phân quyền](hinh/h02-ma-tran-phan-quyen.svg)

| Chức năng (`Function`) | Quản trị | Thu ngân | Giảng viên | Sinh viên | Bí mật trên thẻ cần |
|---|:-:|:-:|:-:|:-:|---|
| Phát hành thẻ – INIT_CARD, sinh RSA, ghi dữ liệu (`ISSUE_CARD`) | ✔ | — | — | — | PIN quản trị thẻ |
| Cấp thẻ hàng loạt (`BATCH_ISSUE`) | ✔ | — | — | — | PIN quản trị thẻ |
| Thêm / nhập / sửa hồ sơ sinh viên trong CSDL (`MANAGE_STUDENTS`) | ✔ | — | — | — | — |
| Sửa thông tin học vụ + ảnh trên thẻ (`EDIT_ACADEMIC_INFO`) | ✔ | — | — | — | PIN quản trị thẻ + PIN sinh viên |
| Khóa (báo mất) / mở khóa thẻ (`LOCK_UNLOCK_CARD`) | ✔ | — | — | — | PIN quản trị thẻ |
| Cấp lại PIN bằng khóa khôi phục (`RESET_PIN_ESCROW`) | ✔ | — | — | — | PIN quản trị thẻ + khóa khôi phục |
| Xem tổng quan, thống kê, báo cáo (`VIEW_DASHBOARD_STATS`) | ✔ | — | — | — | — |
| Nạp tiền vào thẻ (`TOPUP`) | ✔ | ✔ | — | — | PIN sinh viên |
| Thanh toán tại quầy (`PAY`) | ✔ | ✔ | — | — | PIN sinh viên |
| Xem số dư, lịch sử giao dịch của thẻ (`VIEW_WALLET`) | ✔ | ✔ | — | ✔ | PIN sinh viên |
| Điểm danh bằng thẻ (`CHECK_IN`) | ✔ | — | ✔ | — | — |
| Đọc thông tin đã mã hóa trên thẻ (`READ_CARD_INFO`) | ✔ | — | — | ✔ | PIN sinh viên |
| Sửa thông tin liên lạc của chính mình (`EDIT_CONTACT`) | ✔ | — | — | ✔ | PIN sinh viên |
| Đổi PIN, kể cả đổi PIN lần đầu (`CHANGE_PIN`) | ✔ | — | — | ✔ | PIN sinh viên hiện tại |
| Quên PIN: mở khóa bằng PUK (`UNBLOCK_PIN_PUK`) | ✔ | — | — | ✔ | PUK |
| Xem khóa công khai, xác thực thẻ – challenge–response (`SECURITY_DEMO`) | ✔ | ✔ | ✔ | ✔ | — |
| **Tổng số chức năng** | **16** | **4** | **2** | **6** | |

Đọc ma trận theo **ba nhóm** (cũng là ba màu thanh bên trái ở hình trên):

1. **Chỉ ADMIN (7 việc đầu)** – mọi thứ đụng tới *phát hành / khóa / hồ sơ / thống kê*. Ba vai trò còn lại **không có** việc nào trong nhóm này (có test: `FeatureTest` kiểm `ISSUE_CARD`, `BATCH_ISSUE`, `RESET_PIN_ESCROW`, `LOCK_UNLOCK_CARD`, `MANAGE_STUDENTS` đều bị từ chối).
2. **Quầy và ví** – thu ngân nạp/trả, giảng viên điểm danh, sinh viên chỉ **xem** ví. Sinh viên **không** có `TOPUP`/`PAY`/`CHECK_IN`: quầy thu ngân không nằm trong tay sinh viên (có test).
3. **Chủ thẻ** – đọc thông tin, sửa liên lạc, đổi PIN, mở khóa bằng PUK: dành cho `SINH_VIEN`; ADMIN cũng có để hỗ trợ tại quầy nhưng **vẫn phải có PIN/PUK của sinh viên** vì tầng 2 không nhường.

Ba điều rút ra mà cô hay hỏi:

- **ADMIN không "vạn năng"**: `EnumSet.allOf(Function.class)` cho ADMIN mọi quyền *ở tầng 1*, nhưng đọc thông tin trong thẻ vẫn cần PIN sinh viên; ghi học vụ cần **cả hai** PIN (quản trị + sinh viên); cấp lại PIN bằng escrow cần PIN quản trị **và** file `escrow.key`.
- **Thu ngân không đọc được hồ sơ** (không có `READ_CARD_INFO`): màn Thu ngân chỉ hiện họ tên + lớp lấy từ CSDL cho biết "đang phục vụ ai".
- **Giảng viên làm đúng một việc** (`CHECK_IN`) + màn "Bảo mật thẻ" ai cũng xem được (`SECURITY_DEMO`, chỉ xem khóa công khai và thử xác thực, không sửa gì).

---

## 5. Mỗi vai trò thấy màn hình nào

`Permissions.screens(role)` trả danh sách màn (thứ tự = thứ tự thanh bên). Hình dưới vẽ cả 11 ô cho mỗi vai trò; ô nét đứt là màn **bị ẩn**.

![Màn hình theo vai trò](hinh/h03-man-hinh-theo-vai-tro.svg)

| Màn hình (`Screen`) | Quản trị | Thu ngân | Giảng viên | Sinh viên |
|---|:-:|:-:|:-:|:-:|
| Tổng quan (`DASHBOARD`) | ✔ | — | — | — |
| Phát hành thẻ (`ISSUE_CARD`) | ✔ | — | — | — |
| Cấp thẻ hàng loạt (`BATCH_ISSUE`) | ✔ | — | — | — |
| Sinh viên & thẻ (`STUDENTS`) | ✔ | — | — | — |
| Thông tin thẻ (`MY_INFO`) | ✔ | — | — | ✔ |
| Mã PIN (`PIN`) | ✔ | — | — | ✔ |
| Ví & lịch sử (`WALLET`) | ✔ | ✔ | — | ✔ |
| Thu ngân (`CASHIER`) | ✔ | ✔ | — | — |
| Điểm danh (`ATTENDANCE`) | ✔ | — | ✔ | — |
| Bảo mật thẻ (`SECURITY`) | ✔ | ✔ | ✔ | ✔ |
| Thống kê (`STATS`) | ✔ | — | — | — |
| **Số màn** | **11** | **3** | **2** | **4** |

Lưu ý: thứ tự trong thanh bên của từng vai trò là thứ tự trong danh sách `screens()` (thu ngân: Thu ngân → Ví → Bảo mật; sinh viên: Thông tin thẻ → Mã PIN → Ví → Bảo mật).

**Cùng một màn, nội dung khác nhau theo vai trò** (do `ctx.isAdmin()` trong từng trang):

| Màn | Sinh viên thấy | Quản trị thấy thêm |
|---|---|---|
| Thông tin thẻ (`MyInfoPage`) | Đọc thẻ (nhập PIN); **chỉ sửa được** quê quán, SĐT, email (nút "Lưu thay đổi") | Sửa cả học vụ + đổi ảnh (nút "Lưu thông tin học vụ (PIN quản trị)"); khung **"Thông tin chỉ lưu trong CSDL"** hiện số CCCD, thường trú |
| Mã PIN (`PinPage`) | 2 thẻ: Đổi PIN · Quên PIN – mở khóa bằng PUK | Thẻ thứ 3 **"Quản trị: cấp lại PIN (escrow)"** |

---

## 6. Vì sao admin ở máy tính để bàn, không ở điện thoại

![Admin desktop, không mobile](hinh/h04-admin-desktop-khong-mobile.svg)

**Cách code diễn đạt:** `enum Platform { DESKTOP, MOBILE }` và

```java
public static boolean allowed(Role role, Function f, Platform platform) {
    if (role == Role.ADMIN && platform != Platform.DESKTOP) {
        return false;                  // quản trị: chỉ máy để bàn
    }
    return allowed(role, f);
}
```

`FeatureTest` kiểm: với **mọi** chức năng, `allowed(ADMIN, f, MOBILE) == false` và `allowed(ADMIN, f, DESKTOP) == true`.

**Sự thật cần nói thẳng khi cô hỏi "chứng minh đi":**

1. Phần mềm của nhóm là **một ứng dụng Java Swing** (`sinhvien.ui.App`) chạy trên máy tính, nói chuyện với thẻ qua đầu đọc PC/SC. **Không có bản điện thoại nào** (đề tài cũng ghi rõ không làm NFC/app điện thoại – `01-de-tai.md`). Vì vậy không tồn tại đường nào đưa chức năng quản trị lên điện thoại.
2. Quy tắc `Platform.MOBILE` là **hàng rào dự phòng + bằng chứng bằng test**: nếu sau này ai viết app điện thoại, họ phải gọi `allowed(role, f, Platform.MOBILE)` và ADMIN sẽ bị từ chối. Hiện giao diện Swing không cần gọi nó (nó luôn là DESKTOP) – đừng nói là "UI gọi hàm này mỗi lần bấm nút", vì không đúng.
3. Dòng "Quản trị chỉ trên máy tính để bàn, không có trên ứng dụng điện thoại" còn hiện ngay trong màn **Bảo mật thẻ** (tiêu đề khung "Phân quyền: ai được làm gì").

---

## 7. Quyền được thực thi ở đâu trong code

![Năm chốt thực thi](hinh/h06-lop-thuc-thi-trong-code.svg)

Luồng lệnh đi **từ trên xuống**: càng xuống dưới càng khó qua mặt.

### Chốt 1 – Đăng nhập (`LoginDialog` → `CardRepository.login`)
`doLogin()` gọi `repo.login(tên, mật khẩu)`. Hàm này lấy `mat_khau_bam, salt, vai_tro, ho_ten` từ bảng `nguoi_dung`, băm `SHA-256(salt + mật khẩu)` rồi so với `mat_khau_bam` bằng `MessageDigest.isEqual` (so sánh thời gian không đổi). Đúng thì trả `UserAccount{username, role, fullName}`; sai trả `null` và hiện "Sai tên đăng nhập hoặc mật khẩu".

### Chốt 2 – Đổi chuỗi vai trò thành enum (`Page.Ctx`, `Permissions.Role.of`)
`Ctx.role()` trả `"SINH_VIEN"` nếu `user == null`, ngược lại `user.role`. `Role.of(chuỗi)` đổi sang enum; **chuỗi lạ hoặc null → `SINH_VIEN`** – lỗi gõ sai vai trò chỉ làm người đó *mất* quyền chứ không bao giờ *được thêm* quyền (có test "HACKER" và `null`).

### Chốt 3 – Màn hình (`MainView.pagesFor`)
```java
for (Permissions.Screen sc : Permissions.screens(Permissions.Role.of(ctx.role()))) {
    l.add(create(sc, ctx));      // chỉ dựng những màn hình được phép
}
```
Thanh bên (`buildSidebar`) vẽ đúng các `Page` đó; vai trò không được phép thì **chưa từng có** màn hình, nên không có nút nào để bấm.

### Chốt 4 – Nút bên trong một màn (`ctx.isAdmin()`)
Một số màn dùng chung cho nhiều vai trò hoặc có thao tác nhạy cảm nên kiểm thêm:

| Tệp (hàm) | Việc kiểm |
|---|---|
| `StudentForm.ask` | "Chỉ quản trị viên được thêm sinh viên" |
| `BatchIssuePage.start` · `issueCurrent` | "Chỉ quản trị viên được cấp thẻ" |
| `ExportUi.exportStudents` | "Chỉ quản trị viên được xuất danh sách" |
| `MyInfoPage.applyRole` · `load` | Chỉ admin mới sửa học vụ/ảnh, thấy khung CCCD + thường trú |
| `PinPage` (hàm dựng) | Chỉ admin mới có thẻ thứ 3 "Cấp lại PIN (escrow)" |

> **Quan trọng, để khỏi nói sai:** hàm `Permissions.allowed(role, function)` được dùng cho **bảng ma trận trên màn Bảo mật thẻ** (`Permissions.matrix()`), cho **test** và làm **tài liệu**. Việc *chặn thật* ở tầng 1 là do **màn hình có hiện hay không** (chốt 3) cộng các `ctx.isAdmin()` ở chốt 4. Hai thứ này phải được giữ khớp nhau bằng tay (xem mục 11, kèm cách giảm rủi ro).

### Chốt 5 – Thẻ (`StudentCard.java`)
Mọi lệnh APDU đi qua `process()`; mỗi lệnh gọi các "cổng":

| Cổng | Ý nghĩa | Lệnh dùng | SW khi không đạt |
|---|---|---|---|
| `requireState(...)` | thẻ phải BLANK (INIT_CARD) hoặc ACTIVE | hầu hết lệnh | `6985` |
| `requireAdmin()` | phải `VERIFY_ADMIN` đúng PIN quản trị | INIT_CARD, SET_LOCK, RESET_PIN_ESCROW, WRITE_OBJ của INFO và ảnh | `6982` |
| `requireSession()` | phải `VERIFY_PIN` đúng (DEK đã mở); còn PIN ban đầu thì chỉ phiên có admin được qua | READ_OBJ, WRITE_OBJ, GET_BALANCE, GET_LOG | `6982`, hoặc `6986` nếu chưa đổi PIN ban đầu |
| `requireActivated()` | đã đổi PIN lần đầu | TOPUP, PAY, CHECK_IN | `6986` |
| `OwnerPIN` | đếm lần sai: PIN 3, PUK 5, PIN quản trị 5 | VERIFY_PIN/ADMIN, UNBLOCK_PIN | `63Cx` (còn x lần) rồi `6983` |
| Trạng thái LOCKED | chỉ còn GET_STATUS, VERIFY_ADMIN, UNBLOCK_ADMIN, SET_LOCK | mọi lệnh khác | `6400` |

Ghi chú: `WRITE_OBJ` cho **CONTACT** chỉ cần PIN sinh viên (`obj != OBJ_CONTACT` mới gọi `requireAdmin`), nên sinh viên tự sửa được liên lạc nhưng **không** tự sửa được học vụ/ảnh – khớp với dòng `EDIT_CONTACT` / `EDIT_ACADEMIC_INFO` trong ma trận.

Phía phần mềm, `CardClient.describe(sw)` đổi các mã trên thành câu tiếng Việt ("Chưa xác thực (cần nhập PIN / PIN quản trị)", "Thẻ chưa kích hoạt…").

---

## 8. Đăng nhập và chế độ sinh viên

**Luồng từng bước**

1. `App.main` đọc `app.properties`, mở CSDL (`DatabaseBootstrap.open`), tạo `CardSession`, rồi gọi `login()`.
2. Hộp thoại `LoginDialog` có hai đường: (a) gõ tài khoản + mật khẩu → `doLogin()`; (b) bấm **"Sinh viên – dùng thẻ và mã PIN"** → `studentMode = true`, `result = null`.
3. `new Page.Ctx(cfg, repo, session, d.result)` – `user == null` nghĩa là sinh viên.
4. `new MainView(ctx)` → `pagesFor(ctx)` → thanh bên theo vai trò (chốt 3).
5. Chân thanh bên hiện "Họ tên" + "Vai trò · tên đăng nhập" (hoặc "Sinh viên – Dùng thẻ + PIN"); nút **Đăng xuất** rút thẻ (`session.disconnect()`), đóng cửa sổ và mở lại hộp thoại đăng nhập.

**Dữ liệu nằm ở đâu**

| Thứ | Nằm ở | Ghi chú |
|---|---|---|
| Tài khoản, vai trò | bảng `nguoi_dung` (cả SQLite lẫn SQL Server) | cột `ten_dang_nhap` (khóa chính), `mat_khau_bam`, `salt`, `vai_tro` (VARCHAR(12)), `ho_ten` |
| Ma trận quyền | **trong code** `Permissions.java` | không lưu DB: ít vai trò, ít đổi, test được; đổi quyền = sửa code + build lại |
| Bí mật của thẻ | **trong chip** (băm/khóa) | PIN quản trị nạp lúc cài applet; PIN, PUK nạp lúc `INIT_CARD` |

**Tài khoản mẫu** (do `schema-*.sql` tự thêm nếu chưa có): `admin / admin@123`, `thungan / thungan@123`, `gv / gv@123`. Mật khẩu lưu dạng `SHA-256(salt + mật khẩu)`; ví dụ `admin` → `b253d3ff…607c09` (tự tính lại bằng Node, khớp với file SQL).

**Thêm một tài khoản mới** (không cần sửa code):

```powershell
$salt = 'a1b2c3d4e5f60718a1b2c3d4e5f60718'   # chuỗi hex dạng CHỮ, nối thẳng với mật khẩu
$pw   = 'matkhau@moi'
$h = [Security.Cryptography.SHA256]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($salt + $pw))
-join ($h | ForEach-Object { $_.ToString('x2') })      # dán kết quả vào câu INSERT
```
```sql
INSERT INTO nguoi_dung (ten_dang_nhap, mat_khau_bam, salt, vai_tro, ho_ten)
VALUES ('thungan2', '<chuỗi hex vừa tính>', 'a1b2c3d4e5f60718a1b2c3d4e5f60718', 'THU_NGAN', 'Căng tin B2');
```
(Trên SQL Server đặt `N'…'` trước chuỗi tiếng Việt.) Cũng có thể gọi `CardRepository.sha256Hex(salt + mật khẩu)` bằng Java.

**Nói thật về giới hạn của phần đăng nhập** (không nằm trong danh sách F-xx, nhưng nên biết để khỏi bị bất ngờ):
băm **một lần** SHA-256 có salt (không kéo dài như PBKDF2); ba tài khoản mẫu **dùng chung một salt**; **không khóa tài khoản** sau nhiều lần sai; hộp thoại còn in sẵn tài khoản mẫu. Đây là mức của bản demo; sản phẩm thật nên dùng PBKDF2/bcrypt, salt riêng, và gỡ dòng gợi ý.

**Chế độ sinh viên không đăng nhập – có an toàn không?** Ai cũng bấm được nút đó, nhưng chế độ này chỉ có 4 màn (Thông tin thẻ, Mã PIN, Ví, Bảo mật) và **mọi thao tác trên thẻ đều đòi PIN sinh viên**. Sinh viên không có bất kỳ chức năng nào trong nhóm "chỉ ADMIN". Bảo vệ ở đây là *thẻ + PIN*, không phải *mật khẩu phần mềm*.

---

## 9. Chuyện kể: vòng đời một tấm thẻ

Nhân vật: sinh viên **Vũ Thị Hoài Thu** (mã SV `CT070254`). Mỗi bước tự hỏi *hai câu*: vai trò nào được làm (tầng 1) và cần bí mật nào (tầng 2, chữ hồng trong hình).

![Vòng đời thẻ qua nhiều vai](hinh/h05-vong-doi-the-nhieu-vai.svg)

1. **Admin phát hành.** Đăng nhập `admin` → màn *Phát hành thẻ* → điền hồ sơ, ảnh → nhập **PIN quản trị thẻ**. Phần mềm `VERIFY_ADMIN`, `INIT_CARD` (thẻ BLANK → ACTIVE, bật cờ "chưa đổi PIN" vì chế độ PIN mặc định `111111`), ghi 3 đối tượng đã mã hóa, rồi ghi bảng `the` (số thẻ dạng `KMA-yyyyMMdd-NNNNNN`, `ngay_kich_hoat = NULL`).
2. **Sinh viên đổi PIN lần đầu.** Bấm "Sinh viên – dùng thẻ", cắm thẻ, làm một việc cần PIN (vd *Ví & lịch sử*): `Page.withPin` nhập `111111` → thẻ cho biết còn PIN ban đầu → `forceFirstPinChange` mở `FirstPinDialog` bắt đặt PIN riêng → `CHANGE_PIN` → `CardSession.changePin` gọi `repo.markActivated`. Từ đây thẻ hết trả `6986`.
3. **Thu ngân nạp tiền.** Đăng nhập `thungan` → màn *Thu ngân* → sinh viên đọc PIN cho thu ngân gõ → thẻ cộng số dư và **ký biên nhận RSA**; phần mềm kiểm chữ ký bằng khóa công khai trong DB rồi ghi `giao_dich`.
4. **Giảng viên điểm danh.** Đăng nhập `gv` → *Điểm danh* → quẹt thẻ: `CHECK_IN` **không cần PIN**, thẻ ký biên nhận loại `CHECKIN` kèm mã phòng.
5. **Quên PIN → quên cả PUK.** Quên PIN: sinh viên tự dùng **PUK** (màn *Mã PIN*). Quên cả PUK: đến quầy; **admin** dùng *Cấp lại PIN bằng khóa khôi phục* (cần PIN quản trị + file `escrow.key`); dữ liệu cũ vẫn đọc được, thẻ lại bắt đổi PIN tạm, `ngay_kich_hoat` về `NULL`.
6. **Mất thẻ.** Admin ở màn *Sinh viên & thẻ*: "Báo mất (khóa trong CSDL)" và/hoặc "Khóa thẻ đang cắm" (cần PIN quản trị, đặt `state = LOCKED`, mọi lệnh sau đó trả `6400`). Cấp thẻ mới thì thẻ cũ thành `REVOKED`.

Điểm cần thấy: **không vai trò nào làm trọn vẹn một mình** – phát hành và khóa là việc của admin, nạp/trả của thu ngân, điểm danh của giảng viên, đổi PIN của chính sinh viên. Đó chính là "phân quyền rõ".

---

## 10. Câu hỏi cô hay hỏi → trả lời mẫu

**Q1. "Tại sao admin không để trên điện thoại?"**
> Thưa cô, mật mã trên thẻ thì giống nhau, cái khác là *môi trường chạy*. (1) PIN quản trị là **chìa vạn năng** cho cả lô thẻ; điện thoại cá nhân dễ mất, dễ bị cài mã độc, chụp màn hình, sao lưu lên đám mây. (2) Điện thoại **không có đầu đọc thẻ tiếp xúc chuẩn**; đề tài của nhóm không làm thẻ NFC. (3) **Khóa trường `escrow.key` và CSDL** do nhà trường giữ ở máy được kiểm soát và sao lưu; đưa lên điện thoại là phân tán rủi ro ra ngoài tầm kiểm soát. (4) Máy cố định ở phòng Đào tạo **dễ giám sát**: mỗi thẻ ghi người phát hành (`the.nguoi_phat_hanh`). Vì vậy nhóm chọn: quản trị chỉ ở máy tính để bàn, và có test để chứng minh.

**Q2. "Nếu có app điện thoại cho sinh viên thì nó nên làm gì?"**
> Chỉ những việc của vai trò `SINH_VIEN`: **xem** thông tin trên thẻ (sau khi nhập PIN), **xem** số dư và lịch sử, **đổi PIN**, **mở khóa bằng PUK** (qua NFC nếu có thẻ không tiếp xúc). Tuyệt đối **không** có phát hành, nạp tiền, khóa/mở khóa, cấp lại PIN bằng escrow. Số CCCD và thường trú không có trên thẻ nên app cũng không thể hiện. Trong code, đó là `Permissions.functions(SINH_VIEN)` (6 việc); app chỉ cần gọi cùng ma trận này.

**Q3. "Em chắc chắn sinh viên không phát hành thẻ được chứ?"**
> Có hai lớp: sinh viên **không có màn "Phát hành thẻ"** (tầng 1), và dù ai đó sửa phần mềm để hiện nó, `INIT_CARD` vẫn trả `6982` vì không có PIN quản trị (tầng 2). Test `FeatureTest` kiểm tầng 1; tầng 2 được `DeepTest`/`DeepTest2` kiểm trên thẻ giả lập (ví dụ "Thẻ BLANK: SET_LOCK khi chưa admin → 6982", "Phiên mới: chưa nhập PIN thì đọc/ghi → 6982").

**Q4. "Thẻ có biết người cầm là admin hay thu ngân không?"**
> Không. Thẻ chỉ biết **bí mật**. Vì thế thu ngân nạp tiền chỉ cần PIN sinh viên (F-03). Hướng cải tiến: thêm PIN thu ngân trên thẻ. Nhóm giữ nguyên vì cô cho rằng nạp tiền thuộc admin/thu ngân qua phần mềm.

**Q5. "Quyền lưu ở DB hay trong code? Sao không để admin chỉnh quyền?"**
> Vai trò của *từng người* lưu ở DB (`nguoi_dung.vai_tro`); ma trận quyền của *từng vai trò* nằm trong code, một chỗ duy nhất, có test. Lý do: chỉ 4 vai trò, ít đổi, và quyền là ràng buộc an ninh nên không nên sửa được qua giao diện. Muốn linh hoạt hơn thì thêm bảng `quyen_vai_tro` và nạp vào `Permissions` lúc khởi động.

**Q6. "Sai PIN quản trị thì sao?"**
> `OwnerPIN` cho sai 5 lần rồi khóa (`6983`). Mở lại bằng **PUK quản trị** (≥ 12 ký tự, không đếm lần sai) qua lệnh `UNBLOCK_ADMIN 0x24`. Lệnh và `CardClient.unblockAdmin` có sẵn, nhưng **chưa có màn hình** để nhập PUK quản trị (chỉ dùng trong test/công cụ).

**Q7. "Thu ngân có xem được CCCD không?"**
> Không: CCCD chỉ nằm trong CSDL, chỉ hiện ở khung "Thông tin chỉ lưu trong CSDL" của màn *Thông tin thẻ* khi `ctx.isAdmin()`, không có trên thẻ và không có trong file xuất CSV. Thu ngân còn không có màn *Thông tin thẻ*. Chi tiết xem [02-du-lieu-the-va-csdl](../02-du-lieu-the-va-csdl/README.md).

---

## 11. Cô bắt sửa code ngay tại chỗ

Quy tắc vàng: **sửa ma trận ở `Permissions.java` trước**, rồi sửa nơi *thực thi* (màn hình / nút), rồi sửa **test**, rồi chạy `code\run-feature-test.cmd`.

### 11.1 Đổi quyền của THU_NGAN (ví dụ: thu ngân chỉ được nạp, không được thanh toán)

| Bước | Tệp · chỗ sửa |
|---|---|
| 1 | `Permissions.java`: `CASHIER_FUNCTIONS = EnumSet.of(Function.TOPUP, Function.VIEW_WALLET, Function.SECURITY_DEMO)` (bỏ `Function.PAY`). Ma trận trên màn Bảo mật thẻ **tự cập nhật** vì `matrix()` đọc từ `allowed()` |
| 2 | `CashierPage.java` (dòng ≈ 49): nút **"Thanh toán"** vẫn hiện nếu bạn không ẩn. Thêm sau khi tạo nút: `pay.setVisible(Permissions.allowed(Permissions.Role.of(ctx.role()), Permissions.Function.PAY));` và `import sinhvien.host.Permissions;` |
| 3 | `FeatureTest.permissions()` (≈ dòng 586–591): phép kiểm *"Thu ngân nạp tiền / thanh toán được…"* sẽ **đỏ**; sửa thành `!allowed(THU_NGAN, PAY)`. Số "THU_NGAN 4 chức năng" trong tài liệu/hình đổi thành 3 |
| 4 | Chạy `code\run-feature-test.cmd`: mục "Ma trận phân quyền" vẫn 11 phép kiểm, phải đạt hết |
| Nói với cô | Đổi này chỉ chặn ở **tầng 1**. Thẻ vẫn nhận `PAY` nếu có PIN sinh viên (F-03). Muốn chặn cứng cần PIN thu ngân trên thẻ |

### 11.2 Thêm MỘT chức năng mới (ví dụ `EXPORT_STUDENTS` – xuất danh sách CSV)

Đây là một chỗ **lệch có thật** để mình lấy làm ví dụ: nút xuất danh sách hiện chỉ được chặn bằng `ctx.isAdmin()` (`ExportUi`), **chưa có dòng nào trong ma trận**.

1. `Permissions.Function`: thêm `EXPORT_STUDENTS("Xuất danh sách sinh viên (CSV)", "—"),`. ADMIN có ngay vì dùng `EnumSet.allOf`.
2. Ai khác được dùng thì thêm vào tập tương ứng (`CASHIER_FUNCTIONS`…); không ai thì thôi.
3. `ExportUi.exportStudents` (dòng ≈ 83): đổi `if (!ctx.isAdmin())` thành `if (!Permissions.allowed(Permissions.Role.of(ctx.role()), Permissions.Function.EXPORT_STUDENTS))`.
4. `matrix()` **tự thêm dòng** (nó lặp qua `Function.values()`), màn Bảo mật thẻ hiện thêm một hàng. `FeatureTest` phép kiểm *"Ma trận … đủ một dòng cho mỗi chức năng"* tự đúng; thêm một phép `check(...)` cho chức năng mới.
5. Cập nhật con số "16 chức năng" trong tài liệu/hình thành 17.

> **Mẹo giảm rủi ro lệch:** thêm vào `Page.Ctx` một hàm gọn
> `public boolean can(Permissions.Function f) { return Permissions.allowed(Permissions.Role.of(role()), f, Permissions.Platform.DESKTOP); }`
> rồi mọi chỗ kiểm quyền gọi `ctx.can(Function.X)` thay vì `ctx.isAdmin()`. Khi đó đổi ma trận là đổi cả giao diện.

### 11.3 Thêm MỘT vai trò mới (ví dụ `THU_VIEN` – nhân viên thư viện, chỉ điểm danh)

| # | Tệp · hàm | Việc |
|---|---|---|
| 1 | `Permissions.Role` | thêm `THU_VIEN("Thư viện")`. **Tên enum phải trùng chuỗi `vai_tro` trong DB và dài ≤ 12 ký tự** (cột `VARCHAR(12)`) |
| 2 | `Permissions` (đầu lớp) | `LIBRARY_FUNCTIONS = EnumSet.of(Function.CHECK_IN, Function.SECURITY_DEMO)` và thêm `case THU_VIEN:` vào `functions()` |
| 3 | `Permissions.screens()` | thêm `case THU_VIEN:` trả `Screen.ATTENDANCE, Screen.SECURITY`. Quên bước này thì vai trò rơi vào nhánh `default` và **thấy màn của sinh viên** |
| 4 | `MainView.roleName()` | thêm nhãn "Thư viện"; quên thì chân thanh bên ghi "Sinh viên" |
| 5 | `Permissions.matrix()` + `SecurityPage.permissionCard()` | cả hai đang **cố định 4 cột vai trò** (mảng `roles`, `head`, `Ui.widths`). Muốn bảng trên màn hình có cột mới phải thêm một cột ở cả hai chỗ |
| 6 | `schema-sqlite.sql` **và** `schema-sqlserver.sql` | thêm dòng `INSERT` tài khoản mẫu (băm như mục 8) – nhớ sửa **cả hai tệp** |
| 7 | `FeatureTest.permissions()` | thêm phép kiểm cho vai trò mới; mọi con số "11 / 3 / 2 / 4 màn" vẫn đúng với bốn vai trò cũ |
| 8 | Chạy | `code\run-feature-test.cmd`; nếu cô muốn xem giao diện: đăng nhập tài khoản mới, kiểm thanh bên |

### 11.4 Thêm một màn hình mới (nếu cô hỏi thêm)
`Permissions.Screen` (thứ tự khai báo = thứ tự thanh bên của ADMIN, vì `screens(ADMIN) = Arrays.asList(Screen.values())`) → viết lớp `XxxPage extends Page` → thêm `case` vào `MainView.create` → thêm màn vào danh sách của từng vai trò trong `screens()` → sửa số đếm trong `FeatureTest` ("quản trị 11…").

### Test nào đụng tới phân quyền?
Chỉ `FeatureTest.permissions()` (≈ dòng 568–606), 11 phép kiểm. Nó biên dịch cùng `host/*.java` và **không** dựng giao diện, nên **không** bắt được lỗi "quên `setVisible`" hay "quên `case` trong `create()`" – phải bấm thử bằng tay (hoặc chạy `run-test.cmd` để `UiShots` chụp ảnh các màn).

---

## 12. Kịch bản demo 3 phút

1. **Giảng viên** (`gv`/`gv@123`): thanh bên chỉ có *Điểm danh* và *Bảo mật thẻ*. Vào *Bảo mật thẻ*, kéo xuống bảng "Phân quyền: ai được làm gì": cột *Giảng viên (bạn)* chỉ có hai dấu ✔.
2. **Thu ngân** (`thungan`/`thungan@123`): 3 màn. Cắm một thẻ **đã đổi PIN lần đầu**, *Thu ngân* → nạp 100 với PIN **sai** → thẻ trả *"Sai mã, còn 2 lần thử"* (tầng 2 chặn dù tầng 1 đã cho phép). Nếu dùng thẻ mới phát hành còn PIN ban đầu thì sẽ gặp `6986` trước (thẻ chưa kích hoạt).
3. **Quản trị** (`admin`/`admin@123`): 11 màn. *Phát hành thẻ* cần ô **PIN quản trị thẻ**; nhập sai thì thẻ từ chối.
4. **Chế độ sinh viên**: 4 màn; *Thông tin thẻ* chỉ sửa được quê quán/SĐT/email; *Mã PIN* chỉ có 2 thẻ (không có thẻ escrow).
5. (Nếu còn thời gian) chạy `code\run-feature-test.cmd` và chỉ vào mục **"Ma trận phân quyền"** – 11 dòng `OK`.

---

## 13. Bẫy khi demo / khi bị hỏi

- **Hai thứ cùng tên "admin"**: tài khoản `admin/admin@123` (phần mềm) ≠ PIN quản trị `87654321` (chip). Đừng nói "mật khẩu admin là 87654321".
- **Ma trận ≠ nút bấm 100%**: `Permissions.allowed()` không được gọi ở từng nút; chặn thật là *màn hình có hiện không* + `ctx.isAdmin()` + thẻ. Đừng khẳng định "mọi nút đều tra ma trận".
- **`Platform.MOBILE` chưa nối vào giao diện** (vì không có bản điện thoại); nó là quy tắc + test. Nói đúng như vậy.
- **Admin không vạn năng**: có đủ 16 quyền nhưng vẫn cần PIN sinh viên để đọc thẻ, cần cả hai PIN để ghi học vụ.
- **Thẻ không biết vai trò** (F-03, F-04) – tự nói trước cô sẽ được điểm trung thực.
- **Chuỗi vai trò lạ = sinh viên**, không phải lỗi mà là chủ ý "không bao giờ nâng quyền".
- **`vai_tro` tối đa 12 ký tự**; thêm vai trò mới mà quên `case` trong `screens()`/`roleName()` thì hiển thị như sinh viên.
- **Bản demo đăng nhập còn yếu** (một lần SHA-256, chung salt, không khóa sau nhiều lần sai, hộp thoại in sẵn mật khẩu mẫu) – đừng quảng cáo nó là "an toàn như ngân hàng".
- **PUK quản trị chưa có màn hình**: nếu bị hỏi "PIN quản trị bị khóa thì sao?" trả lời bằng lệnh `0x24` chứ đừng hứa có nút bấm.
- Màn *Bảo mật thẻ* hiện cho **cả bốn vai trò** (có thể chỉ xem khóa công khai và thử xác thực); đừng nhầm nó là màn "chỉ admin".

---

## 14. Tự kiểm tra

1. **Có mấy tầng quyền, thẻ có biết vai trò không?** → Hai: vai trò đăng nhập (phần mềm) và bí mật nạp vào chip (thẻ). Thẻ **không** biết vai trò, chỉ biết bí mật.
2. **Số màn hình và số chức năng của từng vai trò?** → ADMIN 11 màn/16 việc · THU_NGAN 3/4 · GIANG_VIEN 2/2 · SINH_VIEN 4/6.
3. **Ai phát hành thẻ, cần bí mật nào?** → Chỉ ADMIN, cần PIN quản trị của thẻ (`6982` nếu thiếu).
4. **Muốn thu ngân chỉ được nạp, không được thanh toán – sửa ở đâu?** → `CASHIER_FUNCTIONS` bỏ `PAY` + ẩn nút ở `CashierPage` + sửa phép kiểm trong `FeatureTest.permissions()`.
5. **Quản trị trên điện thoại có được không và code nào nói điều đó?** → Không. `Permissions.allowed(role, f, Platform)` trả `false` cho ADMIN + `MOBILE`; test "Quản trị KHÔNG được dùng trên ứng dụng điện thoại".
6. **Chuỗi vai trò `"HACKER"` trong DB thì sao?** → `Role.of` trả `SINH_VIEN`: không bao giờ nâng quyền.

---

## 15. Bản đồ code

| Việc | Tệp (đường dẫn dưới `code\`) | Hàm / vị trí (số dòng gần đúng) |
|---|---|---|
| Ma trận một nguồn | `host/src/sinhvien/host/Permissions.java` | `Role` 26 · `Platform` 49 · `Screen` 54 · `Function` 61 · các tập 88–93 · `functions` 98 · `allowed` 111/116 · `screens` 124 · `matrix` 138 |
| Dựng màn theo vai trò | `host/src/sinhvien/ui/MainView.java` | `pagesFor` 118 · `create` 126 · `roleName` 434 |
| Ngữ cảnh người dùng | `host/src/sinhvien/ui/Page.java` | `Ctx` 36 · `role()` 50 · `isAdmin()` 54 · `withPin` 86 · `forceFirstPinChange` 116 · `askAdminPin` 141 |
| Đăng nhập | `host/src/sinhvien/ui/LoginDialog.java` · `host/CardRepository.java` | `doLogin` 126 · `login` 142 · `sha256Hex` 804 |
| Kiểm `ctx.isAdmin()` | `ui/StudentForm.java` 67 · `ui/BatchIssuePage.java` 349, 511 · `ui/ExportUi.java` 83 · `ui/MyInfoPage.java` 112–113, 170 · `ui/PinPage.java` 71–76 | |
| Hiện ma trận cho người dùng | `host/src/sinhvien/ui/SecurityPage.java` | `permissionCard` 93 |
| Cổng của thẻ | `applet/src/sinhvien/StudentCard.java` | `process` 345 · `setLock` 732 · `writeObj` 753 · `requireState` 1124 · `requireAdmin` 1130 · `requireSession` 1136 · `requireActivated` 1147 |
| Bảng tài khoản | `host/src/sinhvien/host/db/schema-sqlite.sql` (dòng 62) · `schema-sqlserver.sql` (dòng 127) | `nguoi_dung` + 3 tài khoản mẫu |
| Test | `test/src/FeatureTest.java` | `permissions()` 568–606 (mục "Ma trận phân quyền", 11 phép kiểm) · chạy `run-feature-test.cmd` |

Xem thêm: [Khóa, mã hóa, KDF](../03-khoa-ma-hoa-kdf/README.md) (các bí mật của tầng 2 sinh ra thế nào) · [Demo và vấn đáp](../07-demo-va-van-dap/README.md) · hình nền tảng [vòng đời thẻ](../../kien-thuc/hinh/h03-vong-doi-the.svg).
