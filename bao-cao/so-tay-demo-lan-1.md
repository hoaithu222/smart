# Sổ tay demo Lần 1: Thẻ sinh viên sử dụng Smart Card

> Nhóm 1, lớp L02. Soạn ngày 05/12/2026 để đọc ngay trước buổi demo. Bản đầy đủ hơn (phân tích từng chức năng, 70 câu hỏi) ở [lan-1.md](lan-1.md). Số dòng mã trỏ vào bản hiện tại.

**Đọc theo thứ tự:** mục 0 (chuẩn bị) → 1 (nói mở đầu) → 4 (kịch bản demo) → 6 (câu hỏi). Mục 2, 3, 5 để hiểu và tra khi bị hỏi.

---

## 0. Chuẩn bị trước khi demo (5 phút)

Cô chấm **Lần 1** bốn ý: ① giao diện phần mềm, ② mô tả bài toán và chức năng, ③ tạo / đổi / kiểm tra PIN, **giới hạn số lần sai**, ④ **lưu thông tin lên thẻ**.

### 0.1 Mở máy (nếu chưa mở)

Chạy lần lượt trong PowerShell:

```powershell
cd D:\sbc\smart
```

```powershell
powershell -ExecutionPolicy Bypass -File .\kiem-tra-moi-truong.ps1
```

Cần **0 lỗi** (1 cảnh báo "JCIDE chưa chạy thẻ ảo" lúc này là bình thường).

```powershell
powershell -ExecutionPolicy Bypass -File .\bao-cao\cong-cu\jcide-thesinhvien.ps1 -Mo
```

Trong JCIDE, **đúng thứ tự**:

1. `Tool → IDE Options` → đánh dấu **Enable PCSC Interface** → OK (mỗi lần mở JCIDE phải làm lại).
2. **F7** (Build) → Output có `conversion completed with 0 errors and 0 warnings`.
3. **Ctrl+F8** (Run) → đợi Debug Shell in `You can send apdu with PC/SC interface now`.

Rồi quay lại PowerShell:

```powershell
.\bao-cao\cong-cu\kiem-the-ao.cmd
```

Phải thấy `KET QUA: DAT` và `THE TRANG`.

```powershell
.\code\host\chay-phan-mem.cmd
```

### 0.2 Trạng thái cần đạt trước khi cô tới

- [ ] Phần mềm đã đăng nhập `admin / admin@123`, cửa sổ phóng to.
- [ ] Bấm nút **⌨** (góc phải trên) để hiện khung **Nhật ký APDU**.
- [ ] Bấm **Kết nối thẻ** → chip vàng **"Thẻ trắng – chưa phát hành"**.
- [ ] JCIDE vẫn mở phía sau; **không bấm X** cửa sổ `solution:TheSinhVien` (đó là cầu nối thẻ).
- [ ] Giấy bút để **ghi mã PUK** (cần ở bước 12).
- [ ] Không mở PyApduTool cùng lúc (hai chương trình giành thẻ).

**Cần thẻ trắng lại** (demo lần nữa): trong phần mềm bấm **Rút thẻ** → JCIDE **Shift+F5** rồi **Ctrl+F8** → phần mềm **Kết nối thẻ**.

---

## 1. Nói mở đầu (khoảng 3–4 phút)

### 1.1 Bài toán

"Thẻ sinh viên giấy hoặc thẻ từ có 5 vấn đề, nhóm giải bằng thẻ thông minh:"

| Vấn đề | Nhóm giải bằng |
|---|---|
| Thông tin trên thẻ dễ bị đọc trộm | Mã hóa trên thẻ + PIN |
| Làm thẻ giả | Mỗi thẻ có cặp khóa RSA riêng |
| Thanh toán trong trường không an toàn | PIN từng giao dịch + biên nhận có chữ ký |
| Điểm danh hộ | Thẻ ký khi điểm danh |
| Mất thẻ, quên PIN | Khóa thẻ; PUK đặt lại PIN không mất dữ liệu |

### 1.2 Tác nhân và chức năng

Tác nhân: **sinh viên**, **phòng Đào tạo** (admin), **thu ngân**, **giảng viên**.

| Mã | Chức năng | Mốc |
|---|---|---|
| F1 | Phát hành thẻ | **Lần 1** |
| F2 | Xác thực PIN, khóa sau 3 lần sai | **Lần 1** |
| F3 | Đổi PIN | **Lần 1** |
| F4 | Mở khóa PIN bằng PUK | **Lần 1** |
| F5 | Xem thông tin và ảnh | **Lần 1** |
| F6 | Cập nhật thông tin | **Lần 1** |
| F7 | Xác thực thẻ thật bằng RSA | Lần 2 |
| F8 | Ví: nạp, thanh toán, lịch sử | Lần 3 |
| F9 | Điểm danh | Lần 3 |
| F10 | Khóa / mở khóa thẻ | Lần 3 |
| F11 | Quản lý và thống kê trên CSDL | Lần 3 |

Mã hiện tại đã làm cả Lần 2 và 3. Khi bị hỏi, nói: "phần mã hóa AES và RSA đã cài, nhóm trình bày chi tiết ở Lần 2". **Đừng nói "chưa mã hóa"**.

### 1.3 Kiến trúc

```text
┌────────────────────┐   APDU qua PC/SC    ┌──────────────────────────┐
│ Phần mềm máy tính  │ ──────────────────▶ │ Thẻ (thẻ ảo JCIDE)       │
│ Java Swing         │ ◀────────────────── │ applet StudentCard       │
│ code\host          │    dữ liệu + SW     │ code\applet              │
└─────────┬──────────┘                     └──────────────────────────┘
          │ JDBC (SQL)
┌─────────▼──────────┐
│ SQL Server         │  database the_sinh_vien (5 bảng)
└────────────────────┘
```

Một câu để nhớ: **thẻ quyết định, máy tính chỉ hiển thị và ghi sổ.** Kiểm PIN, đếm số lần sai, mã hóa đều nằm trên thẻ.

---

## 2. Kiến thức nền cần nắm

### 2.1 Thẻ thông minh và Java Card

| Khái niệm | Hiểu thế nào |
|---|---|
| Thẻ thông minh | Thẻ có vi xử lý và bộ nhớ riêng, tự tính toán được; khác thẻ từ chỉ lưu dữ liệu |
| Bộ nhớ | **ROM** (hệ điều hành), **EEPROM** (bền, mất điện vẫn còn), **RAM** (tạm, rất nhỏ) |
| Java Card | Nền tảng chạy chương trình Java thu gọn trên thẻ (nhóm dùng 2.2.2) |
| Applet | Chương trình nằm trên thẻ; của nhóm là `sinhvien.StudentCard` |
| JCRE | Môi trường chạy trên thẻ: quản lý applet, tường lửa, giao dịch |
| Hạn chế ngôn ngữ | Không có `String`, thường không có `int`; dùng `byte`, `short`, phép tính phải ép `(short)` |

**Vòng đời applet:** `install` (cài, cấp phát bộ nhớ, `register`) → `select` (được chọn) → `process` (xử lý từng lệnh) → `deselect` (bỏ chọn, xóa phiên).

Trong mã: [install](../code/applet/src/sinhvien/StudentCard.java#L134), [deselect](../code/applet/src/sinhvien/StudentCard.java#L250), [process](../code/applet/src/sinhvien/StudentCard.java#L259).

### 2.2 APDU: cách máy tính nói chuyện với thẻ

```text
Lệnh:     CLA  INS  P1  P2  [Lc  Data]  [Le]
Trả lời:  [Data]  SW1 SW2
```

| Byte | Nghĩa | Của nhóm |
|---|---|---|
| CLA | Lớp lệnh | `B0` cho lệnh của applet; `00` cho SELECT |
| INS | Mã lệnh | xem bảng 3.1 |
| P1, P2 | Tham số | số ô dữ liệu, số khối |
| Lc / Data | Độ dài và dữ liệu gửi xuống | |
| Le | Độ dài mong nhận | |
| SW1 SW2 | Trạng thái | `90 00` = thành công |

- **AID** là tên của applet (5–16 byte). Package `4B 4D 41 53 56 01` ("KMASV" + 01), applet `4B 4D 41 53 56 01 01`.
- **SELECT**: `00 A4 04 00 07 4B 4D 41 53 56 01 01`.
- **PC/SC** là chuẩn của Windows để chương trình nói chuyện với đầu đọc thẻ. JCIDE tạo đầu đọc ảo `JAVACOS Virtual Contact Reader 0`. Phần mềm nối bằng giao thức **T=0**.
- Nhóm dùng **APDU thường** (Lc ≤ 255), dữ liệu dài chia **khối 240 byte**.

### 2.3 Đối tượng bền và tạm

| | Bền (persistent, EEPROM) | Tạm (transient, RAM) |
|---|---|---|
| Rút thẻ | còn | mất |
| Tốc độ / số lần ghi | chậm, có giới hạn | nhanh, không giới hạn |
| Nhóm dùng cho | thông tin đã mã hóa, băm PIN, bộ đếm sai, số dư, khóa RSA | bộ đệm tính toán `tmp`, khóa AES đang dùng, cờ đã nhập PIN |

### 2.4 PIN

- Lưu trong đối tượng **`OwnerPIN`** của Java Card: tự đếm số lần sai, tự khóa.
- **Không lưu PIN rõ**: lưu `SHA-256('P' ‖ salt ‖ PIN)`. `salt` 16 byte ngẫu nhiên riêng từng thẻ, nên hai thẻ cùng PIN có giá trị khác nhau. ([hashSecret](../code/applet/src/sinhvien/StudentCard.java#L749))

| Mã bí mật | Số lần sai | Hết lượt | Mở lại |
|---|---|---|---|
| PIN sinh viên (6 số) | 3 | khóa PIN (`69 83`) | PUK (`UNBLOCK_PIN`) |
| PUK (8 số) | 5 | **thẻ bị khóa** | phòng Đào tạo (`SET_LOCK 00`) |
| PIN quản trị (`87654321`) | 5 | khóa thao tác quản trị | PUK quản trị, nếu lúc cài có nạp. Dự án JCIDE hiện tại **không** nạp: bị khóa thì Run lại (thẻ trắng) |

- Bộ đếm **giảm trước khi so sánh** và nằm ở bộ nhớ bền: rút thẻ đúng lúc biết sai cũng không né được.
- **PIN quản trị** được nạp từ tham số cài đặt `38 37 36 35 34 33 32 31` (chuỗi `87654321`).
- **Phiên PIN** (đã nhập đúng) mất khi rút thẻ, chọn lại applet, đổi PIN hoặc mở khóa.

### 2.5 Giao dịch (transaction)

`JCSystem.beginTransaction()` … `commitTransaction()`: các thay đổi bộ nhớ bền ở giữa **hoặc cùng xảy ra, hoặc không gì xảy ra**, kể cả khi rút thẻ giữa chừng. Đổi PIN dùng giao dịch ([dòng 436–439](../code/applet/src/sinhvien/StudentCard.java#L436)): băm PIN mới và khóa dữ liệu bọc lại phải đổi cùng nhau.

### 2.6 Lưu thông tin lên thẻ

```text
Máy tính: các trường → TLV [tag][độ dài][UTF-8] → đệm 80 00… cho bội 16 → khối 240 byte → WRITE_OBJ
Thẻ:      kiểm PIN → mã hóa AES → ghi vào EEPROM
Đọc lại:  READ_OBJ → thẻ giải mã (chỉ khi đã nhập PIN) → máy tính bỏ đệm, tách TLV
```

| Ô | Mã | Dung lượng | Ai ghi | Trường |
|---|---|---|---|---|
| INFO | `01` | 480 B | phòng Đào tạo (cần PIN quản trị) | mã SV, họ tên, ngày sinh, giới tính, lớp, khoa, khóa học, hạn thẻ |
| CONTACT | `02` | 240 B | sinh viên (cần PIN) | quê quán, số điện thoại, email |
| PHOTO | `03` | 7 680 B | phòng Đào tạo | ảnh JPEG |
| `cardId` | — | 16 B, **không mã hóa** | lúc phát hành | mã SV (cần để tra khóa công khai trước khi có PIN) |

### 2.7 AES và RSA (đủ để trả lời, chi tiết ở Lần 2)

- **AES-128** (khóa bí mật): dữ liệu mã bằng khóa ngẫu nhiên **DEK**. DEK được "bọc" bằng khóa sinh từ PIN (`SHA-256('K' ‖ salt ‖ PIN)`) và một bản nữa bằng khóa từ PUK. Nhờ vậy đổi PIN không phải mã lại dữ liệu, quên PIN vẫn cứu được bằng PUK.
- **RSA-1024** (khóa công khai): thẻ tự sinh cặp khóa khi phát hành; khóa bí mật không bao giờ ra khỏi thẻ; khóa công khai lưu vào CSDL. Mỗi lần cắm thẻ, phần mềm gửi số ngẫu nhiên, thẻ ký, phần mềm kiểm chữ ký → chip **"Thẻ thật"**.

### 2.8 CSDL

| Bảng | Lưu gì |
|---|---|
| `sinh_vien` | hồ sơ, ảnh |
| `the` | khóa công khai của từng thẻ, trạng thái ACTIVE / LOCKED / REVOKED |
| `giao_dich` | biên nhận nạp, trả, điểm danh |
| `nguoi_dung` | tài khoản đăng nhập (mật khẩu băm + salt) |
| `phong` | phòng điểm danh |

Lần 1 vẫn cần CSDL: để đăng nhập, lưu hồ sơ khi phát hành, và lấy khóa công khai khi cắm thẻ.

---

## 3. Bảng lệnh và mã trạng thái

### 3.1 Lệnh APDU của Lần 1 (CLA = `B0`)

| INS | Lệnh | Dữ liệu | Cần |
|---|---|---|---|
| `10` | GET_STATUS | — | không |
| `20` | VERIFY_ADMIN | PIN quản trị | không |
| `30` | INIT_CARD | `[len][mã SV][len][PIN][len][PUK]` | PIN quản trị, thẻ trắng |
| `31` | GET_PUBKEY | — | không |
| `32` | AUTH_CARD | số ngẫu nhiên | không |
| `21` | VERIFY_PIN | PIN | thẻ đã phát hành |
| `22` | CHANGE_PIN | `[len][PIN cũ][len][PIN mới]` | PIN cũ trong lệnh |
| `23` | UNBLOCK_PIN | `[len][PUK][len][PIN mới]` | PUK trong lệnh |
| `40` | WRITE_OBJ | P1 = ô, P2 = khối | PIN (INFO, PHOTO thêm PIN quản trị) |
| `41` | READ_OBJ | P1 = ô, P2 = khối | PIN |

`GET_STATUS` trả: trạng thái (0 trắng, 1 hoạt động, 2 khóa) · lượt PIN · lượt PUK · cờ · độ dài 3 ô · mã SV. Thẻ trắng: `00 03 05 00 00 00 00 00 00 00 00` + `90 00`.

### 3.2 Mã trạng thái (SW) hay bị hỏi

| SW | Nghĩa |
|---|---|
| `90 00` | thành công |
| `63 Cx` | sai PIN/PUK, còn **x** lần |
| `69 83` | đã bị khóa |
| `69 82` | chưa xác thực (chưa nhập PIN) |
| `69 85` | sai trạng thái (ví dụ phát hành thẻ đã phát hành) |
| `67 00` | sai độ dài |
| `6B 00` | sai P1/P2 |
| `6A 82` | không tìm thấy applet |
| `6D 00` / `6E 00` | không hỗ trợ INS / CLA |
| `64 00` | thẻ bị khóa |

---

## 4. Kịch bản demo 13 bước (khoảng 5–7 phút)

Xem trước: [video/lan1.mp4](video/lan1.mp4). Mở sẵn khung Nhật ký APDU để cô thấy lệnh thật; PIN trong đó được che `**`.

| # | Bấm gì | Màn hình hiện | Nói gì / APDU |
|---|---|---|---|
| 1 | Chỉ thanh bên (đã đăng nhập) | 10 màn hình | "Giao diện Java Swing, phân quyền theo tài khoản" |
| 2 | **Kết nối thẻ** | chip vàng "Thẻ trắng – chưa phát hành", PIN 3/3 | SELECT, `B0 10` → `00 03 05 …` |
| 3 | **Phát hành thẻ** → xem 3.A bên dưới | 7 bước có tick, hộp thoại **PUK** + modulus. **Ghi PUK ra giấy** | "Khởi tạo thẻ, tạo PIN, lưu thông tin" · `B0 20`, `B0 30`, `B0 31`, `B0 21`, `B0 40` |
| 4 | **Rút thẻ** → **Kết nối thẻ** | chip xanh "CT070254 · Thẻ thật" | "Rút ra cắm lại, thẻ vẫn giữ dữ liệu" |
| 5 | **Thông tin thẻ** → **Đọc thẻ** → PIN **000000** | "Sai mã, còn 2 lần thử" | `B0 21` → `63 C2` |
| 6 | **Đọc thẻ** → PIN `123456` | họ tên, lớp, quê quán, ảnh; chip thêm "Đã nhập PIN" | `B0 21` → `90 00`, `B0 41` |
| 7 | Sửa **Quê quán** → **Lưu thay đổi** → Rút → Kết nối → Đọc (`123456`) | giá trị mới | "Thay đổi thông tin cá nhân" · `B0 40 02` |
| 8 | **Mã PIN** → PIN hiện tại `123456`, mới `654321` (2 ô) → **Đổi PIN** | "Đổi PIN thành công. Thông tin trên thẻ vẫn đọc được bằng PIN mới." | `B0 22` → `90 00` |
| 9 | Rút → Kết nối → **Thông tin thẻ** → Đọc bằng `654321` | đọc được | "Đổi PIN không mất dữ liệu" |
| 10 | Rút → Kết nối → Đọc, nhập `000000` **3 lần** | "còn 2" → "còn 1" → "Mã đã bị khóa do nhập sai quá số lần" | `63 C2`, `63 C1`, `69 83` · **giới hạn số lần sai** |
| 11 | Đọc, nhập **đúng** `654321` | vẫn "đã bị khóa" | "Khóa thật trên thẻ, không phải phần mềm đếm" |
| 12 | **Mã PIN** → khung **Quên PIN**: PUK đã ghi, PIN mới `123456` (2 ô) → **Mở khóa và đặt PIN mới** | "PIN mới đã được đặt, bộ đếm sai về 3. Dữ liệu trên thẻ còn nguyên." PIN 3/3 | `B0 23` → `90 00` |
| 13 | **Thông tin thẻ** → Đọc bằng `123456` | thông tin còn nguyên | kết thúc: "đủ 4 yêu cầu Lần 1" |

**3.A Điền màn Phát hành thẻ**

1. Mã sinh viên: `CT070254` → bấm **Lấy từ CSDL (phát hành lại)** (hồ sơ và ảnh tự điền). Nút **Điền dữ liệu mẫu** cũng được, nhưng nó quay vòng 3 hồ sơ và hồ sơ `CT070254` mẫu có số điện thoại, email thật: cân nhắc khi chiếu lên màn hình lớn.
2. PIN ban đầu: `123456`.
3. Bấm **Sinh PUK**.
4. PIN quản trị: `87654321`.
5. Bấm **Phát hành thẻ**, đợi vài giây (thẻ đang sinh khóa RSA).

Màn Tổng quan có sẵn giao dịch thử từ ngày 02/12. Nếu cô hỏi: "dữ liệu chạy thử của nhóm".

### Dự phòng: phần mềm trục trặc thì gửi APDU trực tiếp

Cần **thẻ trắng**: phần mềm bấm Rút thẻ (hoặc đóng), JCIDE Shift+F5 rồi Ctrl+F8. Chạy cả 38 lệnh Lần 1 (khi công cụ dừng chờ, bấm Enter):

```powershell
cd D:\sbc\smart\thuc-hanh
```

```powershell
.\chay.cmd --pcsc=JAVACOS ..\bao-cao\kich-ban\lan1-jcide.apdu
```

Mong đợi `38 đạt, 0 sai`. Hoặc gõ tay trong Debug Shell của JCIDE:

```text
/select 4B4D4153560101
/send B010000000
```

Danh sách 38 lệnh kèm giải thích: [lan-1 mục 6](lan-1.md#6-kịch-bản-dự-phòng-bằng-apdu).

---

## 5. Các file cần biết

### 5.1 Applet trên thẻ (một file duy nhất)

[code/applet/src/sinhvien/StudentCard.java](../code/applet/src/sinhvien/StudentCard.java) (861 dòng). Đang mở sẵn trong JCIDE. **Cô bảo "chỉ dòng mã" thì tra bảng này:**

| Cô hỏi | Dòng |
|---|---|
| Danh sách mã lệnh INS | [25–41](../code/applet/src/sinhvien/StudentCard.java#L25) |
| Giới hạn số lần sai (hằng số) | [60](../code/applet/src/sinhvien/StudentCard.java#L60) |
| Cài applet, đọc tham số | [134](../code/applet/src/sinhvien/StudentCard.java#L134) |
| Tạo 3 `OwnerPIN` | [193–195](../code/applet/src/sinhvien/StudentCard.java#L193) |
| Bỏ chọn applet, xóa phiên | [250](../code/applet/src/sinhvien/StudentCard.java#L250) |
| Phân phối lệnh (`process`, `switch`) | [259–300](../code/applet/src/sinhvien/StudentCard.java#L259) |
| Kiểm PIN (`VERIFY_PIN`) | [371](../code/applet/src/sinhvien/StudentCard.java#L371) |
| Đổi PIN | [387](../code/applet/src/sinhvien/StudentCard.java#L387), giao dịch [436–439](../code/applet/src/sinhvien/StudentCard.java#L436) |
| Mở khóa bằng PUK | [409](../code/applet/src/sinhvien/StudentCard.java#L409) |
| Khởi tạo thẻ (`INIT_CARD`) | [447](../code/applet/src/sinhvien/StudentCard.java#L447); sinh RSA [480](../code/applet/src/sinhvien/StudentCard.java#L480); chuyển ACTIVE [492](../code/applet/src/sinhvien/StudentCard.java#L492) |
| Ghi thông tin | [553](../code/applet/src/sinhvien/StudentCard.java#L553); chặn sinh viên ghi INFO [559–560](../code/applet/src/sinhvien/StudentCard.java#L559) |
| Đọc thông tin | [588](../code/applet/src/sinhvien/StudentCard.java#L588) |
| Băm PIN | [749](../code/applet/src/sinhvien/StudentCard.java#L749); lưu [759](../code/applet/src/sinhvien/StudentCard.java#L759); so khớp [770](../code/applet/src/sinhvien/StudentCard.java#L770) |
| Trả "còn x lần" | [775](../code/applet/src/sinhvien/StudentCard.java#L775) |
| Bắt buộc đã nhập PIN | [856](../code/applet/src/sinhvien/StudentCard.java#L856) |

### 5.2 Phần mềm máy tính (`code/host`)

| File | Làm gì |
|---|---|
| [ui/App.java](../code/host/src/sinhvien/ui/App.java) | điểm bắt đầu chạy |
| [ui/IssueCardPage.java](../code/host/src/sinhvien/ui/IssueCardPage.java#L304) | màn Phát hành; `issueOnCard` gọi 7 bước |
| [ui/MyInfoPage.java](../code/host/src/sinhvien/ui/MyInfoPage.java) | màn Thông tin thẻ (đọc, sửa) |
| [ui/PinPage.java](../code/host/src/sinhvien/ui/PinPage.java) | màn Mã PIN (đổi, mở khóa) |
| [ui/Page.java](../code/host/src/sinhvien/ui/Page.java#L82) | `withPin`: hỏi PIN trước thao tác cần PIN |
| [ui/CardSession.java](../code/host/src/sinhvien/ui/CardSession.java#L111) | cắm thẻ: đọc trạng thái, xác thực RSA, chặn thẻ giả |
| [host/CardClient.java](../code/host/src/sinhvien/host/CardClient.java) | **mỗi lệnh APDU là một hàm** (`verifyPin`, `changePin`, `writeObject`…) |
| [host/PcscChannel.java](../code/host/src/sinhvien/host/PcscChannel.java) | nối đầu đọc qua PC/SC |
| [host/LoggingChannel.java](../code/host/src/sinhvien/host/LoggingChannel.java) | Nhật ký APDU, che PIN |
| [host/ProfileTlv.java](../code/host/src/sinhvien/host/ProfileTlv.java) | đóng gói thông tin thành TLV |
| [host/CardRepository.java](../code/host/src/sinhvien/host/CardRepository.java) | các câu SQL |
| [host/db/schema-sqlserver.sql](../code/host/src/sinhvien/host/db/schema-sqlserver.sql) | cấu trúc 5 bảng |
| `app.local.properties` | cấu hình máy này (`card.mode=pcsc`, SQL). **Có mật khẩu `sa`: không mở khi đang chiếu** |

### 5.3 Tài liệu

| File | Dùng khi |
|---|---|
| [lan-1.md](lan-1.md) | phân tích đầy đủ Lần 1 và 70 câu hỏi |
| [luong.md](luong.md) | đường đi một APDU, từng luồng đến mức byte |
| [../01-de-tai.md](../01-de-tai.md) | bài toán, tác nhân, chức năng (làm slide) |
| [../03-thiet-ke.md](../03-thiet-ke.md) | thiết kế dữ liệu, bảng lệnh, máy trạng thái |
| [../05-on-tap-van-dap.md](../05-on-tap-van-dap.md) | câu hỏi lý thuyết chung |
| [../th/](../th/) | giải thích từng bài thực hành áp vào đề tài |
| [cai-dat-cau-hinh.md](cai-dat-cau-hinh.md) | cài đặt, cấu hình, lỗi thường gặp |
| [../images/giao-dien/](../images/giao-dien/) | ảnh màn hình cho slide |

---

## 6. Câu hỏi hay bị hỏi (vấn đáp 4 điểm: phần quan trọng nhất)

| # | Câu hỏi | Trả lời ngắn |
|---|---|---|
| 1 | Bài toán của nhóm là gì? | Thẻ sinh viên vừa định danh, vừa ví, vừa điểm danh; giải 5 vấn đề ở mục 1.1 |
| 2 | Cấu trúc APDU? | `CLA INS P1 P2 [Lc Data] [Le]`, trả `[Data] SW1 SW2` |
| 3 | Sao CLA là `B0`, SELECT là `00`? | `B0` là lớp lệnh của applet; SELECT là lệnh chuẩn ISO do JCRE xử lý |
| 4 | APDU thường hay mở rộng? | Thường (Lc ≤ 255), dữ liệu dài chia khối 240 byte, T=0 |
| 5 | AID là gì? | Tên định danh applet 5–16 byte; của nhóm `4B 4D 41 53 56 01 01` |
| 6 | `install` làm gì? | Đọc tham số (PIN quản trị), cấp phát toàn bộ bộ nhớ, `register` |
| 7 | Quên nhập tham số cài đặt? | Applet từ chối cài (`6A 80`), không có PIN mặc định |
| 8 | PIN tạo lúc nào? | Trong `INIT_CARD` khi phát hành; PUK sinh ngẫu nhiên đưa sinh viên |
| 9 | PIN lưu thế nào, đọc ra được không? | Bản băm `SHA-256('P'‖salt‖PIN)` trong `OwnerPIN`; không có lệnh nào đọc |
| 10 | Salt để làm gì? | Hai thẻ cùng PIN có băm khác nhau; không dùng được bảng băm tính sẵn |
| 11 | Giới hạn 3 lần làm thế nào? | `new OwnerPIN(3, …)`; dòng 60 và 193 |
| 12 | Rút thẻ thì bộ đếm sai có reset không? | Không: nằm ở bộ nhớ bền, và giảm **trước** khi so |
| 13 | Sai 3 lần rồi nhập đúng? | Vẫn `69 83` |
| 14 | Quên PIN? Mất dữ liệu không? | PUK + PIN mới; không mất vì khóa dữ liệu còn một bản bọc bằng PUK |
| 15 | Sai PUK 5 lần? | Thẻ chuyển khóa; phòng Đào tạo mở bằng PIN quản trị, dữ liệu còn |
| 16 | Đổi PIN có mất dữ liệu? | Không: dữ liệu mã bằng DEK, chỉ lớp bọc DEK đổi |
| 17 | Vì sao đổi PIN phải gửi PIN cũ? | Người nhặt được thẻ đang mở phiên cũng không đổi được |
| 18 | Phiên PIN mất khi nào? | Rút thẻ, chọn lại applet, đổi PIN, mở khóa |
| 19 | Dữ liệu ghi xuống thẻ dạng gì? | TLV, đệm `80 00…` cho bội 16, khối 240 byte |
| 20 | Vì sao phải bội 16? | AES xử lý khối 16 byte, thẻ không tự đệm |
| 21 | Sinh viên tự sửa họ tên được không? | Không: ô INFO cần PIN quản trị (`69 82`); sinh viên chỉ sửa ô CONTACT |
| 22 | Chứng minh dữ liệu đã mã hóa? | Chưa nhập PIN thì đọc trả `69 82`; chỉ dòng mã hóa trong `writeObj`; bộ test soi bộ nhớ không thấy chữ rõ |
| 23 | Dữ liệu truyền từ máy tính xuống thẻ có mã hóa không? | **Không**; mã hóa khi lưu trên thẻ. Đường truyền chưa có kênh bảo mật (hạn chế, nói thẳng) |
| 24 | Bền và tạm khác nhau? Nhóm dùng ở đâu? | Bảng mục 2.3 |
| 25 | Vì sao dùng giao dịch khi đổi PIN? | Để không có trạng thái "PIN cũ để kiểm nhưng khóa đã bọc bằng PIN mới" |
| 26 | Phần mềm nói chuyện với thẻ bằng gì? | `javax.smartcardio` qua PC/SC, đầu đọc ảo của JCIDE |
| 27 | Dùng CSDL làm gì? | Đăng nhập, hồ sơ, khóa công khai, biên nhận |
| 28 | Vì sao mã SV không mã hóa? | In sẵn trên mặt thẻ; cần để tra khóa công khai trước khi có PIN |
| 29 | Muốn cho sai 5 lần thì sửa đâu? | `PIN_TRY_LIMIT` (dòng 60), build, cài lại applet |
| 30 | Nhóm kiểm thử thế nào? | SimTest 49 kịch bản, kịch bản APDU Lần 1 38/38 chạy trên thẻ ảo JCIDE |

Thêm 40 câu nữa: [lan-1 mục 9](lan-1.md#9-câu-hỏi-lần-1-và-trả-lời).

**Ai trả lời phần nào** (đề xuất, nhóm tự chốt): Thu: phần mềm, giao diện, CSDL · Ngọc: applet nền (PIN, bền/tạm, install, phát hành) · Thảo: băm PIN, AES, RSA, ảnh, kiểm thử. Cô có thể hỏi bất kỳ ai, nên ai cũng đọc mục 2 và 6.

**Gặp câu không biết:** nói phần mình chắc, rồi "phần đó em chưa kiểm chứng". Đừng đoán.

---

## 7. Sự cố giữa buổi

| Thấy gì | Làm gì |
|---|---|
| "Không tạo được kết nối thẻ", không thấy đầu đọc | JCIDE chưa Run hoặc quên **Enable PCSC Interface**: Shift+F5, đánh dấu lại, Ctrl+F8 |
| Applet cài thành công nhưng **không dùng được thẻ**; dòng cuối Debug Shell là `Socket server 0.0.0.0 8007 start…` (thiếu dòng `You can send apdu with PC/SC interface now`) | Lượt Run này không bật PC/SC. **Đánh dấu sau khi đã Run không có tác dụng**: Shift+F5, kiểm ô **Enable PCSC Interface**, rồi Ctrl+F8 lại |
| Chip đỏ "Không xác thực được" | Vừa Run lại JCIDE (thẻ mới, khóa mới): phát hành lại thẻ |
| "Thẻ đã phát hành" khi bấm Phát hành | Thẻ chưa trắng: Run lại JCIDE |
| Không đăng nhập được / lỗi CSDL | SQL Server dừng: mở `services.msc`, Start "SQL Server (SQLEXPRESS)" và "SQL Server Browser" |
| Quên ghi PUK | Dùng thẻ mới: Run lại JCIDE, phát hành lại |
| **Phím tắt không ăn** (F7, Ctrl+F8, Shift+F5) | Máy Huawei: giữ thêm phím **Fn** (ví dụ Fn+Ctrl+F8) hoặc nhấn Fn một lần để đổi chế độ hàng phím F. Không cần phím: menu **Build → Build All Projects**, **Debug → Run**, **Debug → Terminate** (menu ghi Shift+F8), hoặc nút ▶ xanh / ■ đỏ trên thanh công cụ. Khi thẻ đã dừng thì lệnh dừng bị mờ, bấm không có gì xảy ra |
| Hộp **"JCIDE Register"** hiện ra | Đóng bằng X (JCIDE nhắc đăng ký, có đếm ngược) |
| Bấm Phát hành phải chờ | Bình thường, thẻ đang sinh khóa RSA |

## 8. Hạn chế nên biết (nói thẳng khi bị hỏi)

- Băm PIN một lần SHA-256: nếu đọc trộm được **toàn bộ bộ nhớ thẻ** thì dò PIN 6 số rất nhanh. Qua đầu đọc thì không dò được vì 3 lần sai là khóa.
- Chưa có kênh bảo mật giữa máy tính và thẻ.
- Thẻ không chặn PIN yếu như `000000`.
- Chạy trên **thẻ ảo** JCIDE, chưa thử trên thẻ vật lý.
